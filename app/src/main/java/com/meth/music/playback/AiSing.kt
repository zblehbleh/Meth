package com.meth.music.playback

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import android.content.Context
import android.media.MediaDataSource
import android.net.Uri
import android.os.Process
import android.util.Log
import androidx.media3.common.MediaItem
import com.meth.music.playback.audio.VocalProcessor
import com.meth.music.playback.smart.AudioDecoder
import com.meth.music.playback.smart.AutomixModels
import com.meth.music.playback.smart.LocalAudioSource
import com.meth.music.playback.smart.MelSpectrogram
import com.meth.music.playback.smart.VocalSpectrogram
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.Executors
import kotlin.coroutines.coroutineContext
import kotlin.math.ceil
import kotlin.math.ln
import kotlin.math.roundToInt

/**
 * METH: the AI engine of "Sing". Open-unmix's vocals model (the 9 MB one Automix already uses,
 * MIT weights) listens to the song playing and writes down, for every 23 ms and 40 pitch bands,
 * how much of the sound is the voice. [VocalProcessor] reads that map while the song plays and
 * turns down just those parts, so the music around the voice stays.
 *
 * Costs nothing until it is asked for: the model is downloaded only when someone picks the AI
 * engine, and nothing loads or runs unless the AI engine is picked AND the voice is turned
 * down. Then it works on the song playing only, a 20-second piece at a time from where the
 * listener is, on a background-priority thread with two cores at most, and stops the moment
 * Sing is set back. A finished map is kept (small: about 400 KB a song, 40 songs), so a song
 * sung again costs nothing.
 */
object AiSing {

    /** A song's voice map. [values] holds [frames] x [BANDS] bytes (0..255 = none..all voice); [known] says which frames are done. */
    class Mask(val mediaId: String, val frames: Int) {
        val values = ByteArray(frames * BANDS)
        val known = BooleanArray(frames)
        @Volatile var done = 0
    }

    sealed interface State {
        /** AI is not picked, or the voice is not turned down: nothing runs. */
        data object Idle : State
        /** AI picked, but the model is not on the phone yet. */
        data object NeedsModel : State
        data class Downloading(val fraction: Float) : State
        /** Listening to the song: [fraction] of it is mapped. */
        data class Working(val fraction: Float) : State
        data object Ready : State
        /** This song can't be read (not cached yet and no file, or a format the phone can't open). */
        data object Waiting : State
    }

    private val _state = MutableStateFlow<State>(State.Idle)
    val state: StateFlow<State> = _state

    /** The map of the song playing, read by [VocalProcessor] on the audio thread. */
    @Volatile var current: Mask? = null
        private set

    /** Where the audio thread is in the song now (µs), so work starts where the listener is. */
    @Volatile var playheadUs: Long = 0L

    private class Item(val id: String, val uri: Uri, val durationMs: Long)

    private val item = MutableStateFlow<Item?>(null)
    private val thread = Executors.newSingleThreadExecutor { r ->
        Thread({ Process.setThreadPriority(Process.THREAD_PRIORITY_BACKGROUND); r.run() }, "MethAiSing")
    }.asCoroutineDispatcher()
    private val scope = CoroutineScope(SupervisorJob() + thread)
    private var dir: File? = null
    private var session: OrtSession? = null
    private var appContext: Context? = null

    fun init(context: Context) {
        if (dir != null) return
        appContext = context.applicationContext
        dir = File(context.cacheDir, "sing_ai").apply { mkdirs() }
        scope.launch {
            combine(SingMode.engine, SingMode.vocals, item, AutomixModels.vocalsState) { engine, vocals, song, model ->
                Triple(engine == VocalProcessor.Engine.AI && vocals < 1f, song, model)
            }.distinctUntilChanged { a, b -> a.first == b.first && a.second?.id == b.second?.id && a.third == b.third }
                .collectLatest { (wanted, song, model) ->
                    if (!wanted) {
                        release()
                        _state.value = State.Idle
                        return@collectLatest
                    }
                    when (model) {
                        is AutomixModels.State.Downloading -> { _state.value = State.Downloading(model.fraction); return@collectLatest }
                        AutomixModels.State.Ready -> Unit
                        else -> { _state.value = State.NeedsModel; return@collectLatest }
                    }
                    if (song == null) { _state.value = State.Waiting; return@collectLatest }
                    runCatching { work(song) }.onFailure {
                        if (it is kotlinx.coroutines.CancellationException) throw it
                        Log.w(TAG, "AI Sing stopped on ${song.id}", it)
                        _state.value = State.Waiting
                    }
                }
        }
    }

    /** The player moved to [mediaItem]. Cheap: noted, and worked on only if AI Sing is on. */
    fun onSong(mediaItem: MediaItem?) {
        val uri = mediaItem?.localConfiguration?.uri
        val id = mediaItem?.mediaId
        if (uri == null || id.isNullOrBlank()) {
            if (item.value != null) SingMode.setVocals(1f)
            item.value = null
            current = null
            return
        }
        if (item.value?.id == id) return
        // Sing is for one song: the next one starts with the whole voice and nothing working.
        if (item.value != null) SingMode.setVocals(1f)
        current = null
        item.value = Item(id, uri, mediaItem.mediaMetadata.durationMs ?: 0L)
    }

    /** Settings / the Sing sheet's Download: fetches the vocals model alone (9 MB). */
    fun download() = AutomixModels.downloadVocals()

    private fun release() {
        runCatching { session?.close() }
        session = null
        current = null
    }

    private suspend fun work(song: Item) {
        load(song.id)?.let { saved ->
            current = saved
            _state.value = State.Ready
            return
        }
        if (!VocalSpectrogram.available) { _state.value = State.Waiting; return }
        val duration = song.durationMs.takeIf { it > 0 }?.div(1000.0)
            ?: open(song)?.use(AudioDecoder::containerDurationSeconds)
            ?: run { _state.value = State.Waiting; return }
        val frames = ceil(duration * FRAME_RATE).toInt() + 2
        val mask = Mask(song.id, frames)
        current = mask
        val windows = ceil(duration / WINDOW_SECONDS).toInt().coerceAtLeast(1)
        val finished = BooleanArray(windows)
        _state.value = State.Working(0f)
        while (finished.any { !it }) {
            coroutineContext.ensureActive()
            // From where the listener is, then on; what is behind them comes last.
            val here = (playheadUs / 1_000_000.0 / WINDOW_SECONDS).toInt().coerceIn(0, windows - 1)
            val next = (here until windows).firstOrNull { !finished[it] } ?: (0 until here).first { !finished[it] }
            val start = next * WINDOW_SECONDS
            val end = minOf(duration, start + WINDOW_SECONDS)
            if (!readable(song, end)) {
                _state.value = State.Working(finished.count { it } / windows.toFloat())
                delay(WAIT_FOR_CACHE_MS)
                continue
            }
            mapWindow(song, mask, start, end)
            finished[next] = true
            _state.value = State.Working(finished.count { it } / windows.toFloat())
        }
        save(mask)
        runCatching { session?.close() }
        session = null
        _state.value = State.Ready
    }

    /** Whether the audio up to [endSeconds] is on the phone (a local file, or cached that far). */
    private fun readable(song: Item, endSeconds: Double): Boolean {
        if (LocalAudioSource.isLocal(song.uri) || AudioCache.isFullyCached(song.uri)) return true
        val length = AudioCache.contentLengthOf(song.uri)
        if (length <= 0 || song.durationMs <= 0) return false
        val reach = AudioCache.cachedPrefixBytes(song.uri).toDouble() / length * (song.durationMs / 1000.0)
        return reach >= endSeconds + 2
    }

    private fun open(song: Item): MediaDataSource? = when {
        LocalAudioSource.isLocal(song.uri) -> appContext?.let { LocalAudioSource.open(it.contentResolver, song.uri) }
        AudioCache.isFullyCached(song.uri) -> AudioCache.mediaDataSource(song.uri)
        else -> AudioCache.headMediaDataSource(song.uri)
    }

    /** Runs the model over [start, end) and writes that stretch of [mask]. */
    private fun mapWindow(song: Item, mask: Mask, start: Double, end: Double) {
        val (pcm, realStart) = open(song)?.use { AudioDecoder.decodeRegionStereo(it, start, end) } ?: return
        val left = MelSpectrogram.resample(pcm.left, pcm.sampleRate, VocalSpectrogram.sampleRate) ?: return
        val right = MelSpectrogram.resample(pcm.right, pcm.sampleRate, VocalSpectrogram.sampleRate) ?: return
        val maxSamples = (MODEL_FRAMES - 4) * VocalSpectrogram.hop
        val l = if (left.size > maxSamples) left.copyOf(maxSamples) else left
        val r = if (right.size > maxSamples) right.copyOf(maxSamples) else right
        val spectrogram = VocalSpectrogram.compute(l, r) ?: return
        val bins = spectrogram.bins
        val usable = minOf(spectrogram.frames, MODEL_FRAMES)
        val active = session() ?: return
        val backing = ByteBuffer.allocateDirect(2 * bins * MODEL_FRAMES * 4).order(ByteOrder.nativeOrder())
        val into = backing.asFloatBuffer()
        val pad = FloatArray(MODEL_FRAMES - usable)
        for (channel in 0 until 2) for (bin in 0 until bins) {
            into.put(spectrogram.values, (channel * bins + bin) * spectrogram.frames, usable)
            into.put(pad)
        }
        val bandOfBin = IntArray(bins) { bandOf(it * VocalSpectrogram.sampleRate / VocalSpectrogram.fftSize) }
        val shape = longArrayOf(1, 2, bins.toLong(), MODEL_FRAMES.toLong())
        val env = OrtEnvironment.getEnvironment()
        OnnxTensor.createTensor(env, backing.asFloatBuffer(), shape).use { tensor ->
            active.run(mapOf(active.inputNames.first() to tensor)).use { outputs ->
                val voice = (outputs.get(0) as OnnxTensor).floatBuffer
                val mix = backing.asFloatBuffer()
                val sum = FloatArray(BANDS)
                val weight = FloatArray(BANDS)
                val offset = (realStart * FRAME_RATE).roundToInt()
                for (frame in 0 until usable) {
                    val at = offset + frame
                    if (at < 0 || at >= mask.frames) continue
                    // Only this window's own stretch: its first and last frames hear the cut edges.
                    val t = realStart + frame / FRAME_RATE
                    if (t < start - EDGE_SECONDS || t > end + EDGE_SECONDS) continue
                    sum.fill(0f); weight.fill(0f)
                    for (channel in 0 until 2) for (bin in 0 until bins) {
                        val band = bandOfBin[bin]
                        if (band < 0) continue
                        val index = (channel * bins + bin) * MODEL_FRAMES + frame
                        val m = mix.get(index)
                        if (m <= 1e-6f) continue
                        // Weighted by loudness, so a band's few loud bins (the voice's harmonics) decide it.
                        sum[band] += (voice.get(index) / m).coerceIn(0f, 1f) * m
                        weight[band] += m
                    }
                    for (band in 0 until BANDS) {
                        val v = if (weight[band] > 0f) sum[band] / weight[band] else 0f
                        mask.values[at * BANDS + band] = (v * 255f).roundToInt().coerceIn(0, 255).toByte()
                    }
                    if (!mask.known[at]) { mask.known[at] = true; mask.done++ }
                }
            }
        }
    }

    private fun session(): OrtSession? {
        session?.let { return it }
        val path = AutomixModels.vocalsPath() ?: return null
        fun make(level: OrtSession.SessionOptions.OptLevel) = OrtEnvironment.getEnvironment().createSession(
            path,
            OrtSession.SessionOptions().apply {
                setIntraOpNumThreads(THREADS)
                setOptimizationLevel(level)
                setCPUArenaAllocator(false)
                setMemoryPatternOptimization(false)
            },
        )
        return runCatching { make(OrtSession.SessionOptions.OptLevel.ALL_OPT) }
            .recoverCatching { make(OrtSession.SessionOptions.OptLevel.BASIC_OPT) }
            .onFailure { Log.w(TAG, "vocals model would not open", it) }
            .getOrNull()
            ?.also { session = it }
    }

    // ---- The kept maps ----

    private fun fileOf(id: String): File? = dir?.let { File(it, id.hashCode().toUInt().toString(16) + "_" + id.length + ".map") }

    private fun save(mask: Mask) {
        val file = fileOf(mask.mediaId) ?: return
        runCatching {
            DataOutputStream(file.outputStream().buffered()).use { out ->
                out.writeInt(FILE_VERSION); out.writeUTF(mask.mediaId); out.writeInt(mask.frames); out.write(mask.values)
            }
            dir?.listFiles()?.sortedByDescending { it.lastModified() }?.drop(KEEP_MAPS)?.forEach { it.delete() }
        }
    }

    private fun load(id: String): Mask? {
        val file = fileOf(id)?.takeIf { it.exists() } ?: return null
        return runCatching {
            DataInputStream(file.inputStream().buffered()).use { input ->
                if (input.readInt() != FILE_VERSION || input.readUTF() != id) return null
                Mask(id, input.readInt()).also { mask ->
                    input.readFully(mask.values)
                    mask.known.fill(true)
                    mask.done = mask.frames
                }
            }
        }.getOrNull()?.also { file.setLastModified(System.currentTimeMillis()) }
    }

    // ---- Bands (shared with VocalProcessor) ----

    const val BANDS = 40
    private const val LOW_HZ = 80.0
    private const val HIGH_HZ = 12_000.0
    private val logLow = ln(LOW_HZ)
    private val logSpan = ln(HIGH_HZ) - ln(LOW_HZ)

    /** The band [hz] falls in, or -1 below and above the voice's reach. */
    fun bandOf(hz: Double): Int {
        if (hz < LOW_HZ || hz >= HIGH_HZ) return -1
        return ((ln(hz) - logLow) / logSpan * BANDS).toInt().coerceIn(0, BANDS - 1)
    }

    /** Frames of the map per second (open-unmix's hop: 1024 at 44.1 kHz). */
    val FRAME_RATE: Double get() = VocalSpectrogram.frameRate

    private const val TAG = "MethAiSing"
    private const val MODEL_FRAMES = 960
    private const val WINDOW_SECONDS = 20.0
    private const val EDGE_SECONDS = 0.05
    private const val WAIT_FOR_CACHE_MS = 3_000L
    private const val THREADS = 2
    private const val KEEP_MAPS = 40
    private const val FILE_VERSION = 1
}
