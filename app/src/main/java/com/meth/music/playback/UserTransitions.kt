package com.meth.music.playback

import android.content.Context
import com.meth.music.playback.smart.FilterTransitionVariant
import com.meth.music.playback.smart.TransitionPlan
import com.meth.music.playback.smart.TransitionStyle
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json

/**
 * METH: Edit AutoMix. The listener's own transition between two songs (after Mochy's Mix It,
 * GPL-3.0, see THIRD_PARTY_NOTICES.md): where song 1 starts to leave, how long the two play
 * together, where song 2 comes in, the shape of each fader and an effect on each side. Saved per
 * pair of songs (by id, so it follows the pair in any list) and used by AutoMix whenever that pair
 * plays one after the other ([applyTo]). Pairs not edited keep AutoMix's own plan.
 */
object UserTransitions {
    /**
     * An effect on one side. [out]/[into]: which side it can go on. [fx]: the [TransitionFx] code
     * when the effect is one of those; the filter and echo use AutoMix's own filters instead.
     */
    enum class Effect(val out: Boolean, val into: Boolean, val fx: Int = TransitionFx.NONE) {
        FADE(true, true),
        FILTER(true, true),
        ECHO(true, false),
        REVERB(true, true, TransitionFx.REVERB),
        LOFI(true, true, TransitionFx.LOFI),
        ORBIT(true, true, TransitionFx.ORBIT),
        TAPE_STOP(true, false, TransitionFx.TAPE_STOP),
        BACKSPIN(true, false, TransitionFx.BACKSPIN),
        LOOP_ROLL(true, false, TransitionFx.LOOP_ROLL),
        CUT(true, false),
        ;

        companion object {
            fun of(name: String?): Effect = entries.firstOrNull { it.name == name } ?: FADE
        }
    }

    @Serializable
    data class Transition(
        /** Where song 1 starts to leave, in ms from its start. */
        val outStartMs: Long,
        /** How long the two play together, in ms. */
        val lengthMs: Long,
        /** Where song 2 comes in, in ms from its start. */
        val inStartMs: Long,
        /** Song 1's effect ([Effect] name). Kept under its first name so older saves still read. */
        val effect: String = Effect.FADE.name,
        /** Song 2's effect. */
        val inEffect: String = Effect.FADE.name,
        /** Song 1's fader: whole until [outFrom], gone at [outTo] (fractions of the mix). */
        val outFrom: Float = 0f,
        val outTo: Float = 1f,
        /** Song 2's fader: silent until [inFrom], whole at [inTo]. */
        val inFrom: Float = 0f,
        val inTo: Float = 1f,
        /** The low end changes hands on a beat, at [swapAt] of the mix. */
        val bassSwap: Boolean = false,
        val swapAt: Float = 0.5f,
        /** The preset it started from, for its name in lists; null when shaped by hand. */
        val preset: String? = null,
    ) {
        val effectKind: Effect get() = Effect.of(effect)
        val inEffectKind: Effect get() = Effect.of(inEffect)
    }

    /**
     * A ready-made transition: its length in beats, both effects and both fader shapes (Mochy's
     * DJ presets). [SMART] is AutoMix's own pick, which is the same as no edit.
     */
    enum class Preset(
        val beats: Int,
        val out: Effect,
        val into: Effect,
        val outFrom: Float,
        val outTo: Float,
        val inFrom: Float,
        val inTo: Float,
        val bassSwap: Boolean,
        val swapAt: Float,
    ) {
        SMOOTH_BLEND(12, Effect.FADE, Effect.FADE, 0.20f, 0.95f, 0.05f, 0.80f, true, 0.50f),
        CLUB_BASS_SWAP(16, Effect.FADE, Effect.FILTER, 0.52f, 0.98f, 0.02f, 0.48f, true, 0.50f),
        ECHO_DROP(8, Effect.ECHO, Effect.FADE, 0.55f, 0.82f, 0.72f, 0.92f, false, 0.78f),
        FILTER_RIDE(16, Effect.FILTER, Effect.FILTER, 0.35f, 0.98f, 0.05f, 0.65f, true, 0.50f),
        DREAMY_REVERB(16, Effect.REVERB, Effect.REVERB, 0.15f, 0.88f, 0.25f, 0.92f, true, 0.55f),
        VINYL_BACKSPIN(6, Effect.BACKSPIN, Effect.FADE, 0.75f, 0.88f, 0.82f, 0.92f, false, 0.85f),
        TAPE_STOP(6, Effect.TAPE_STOP, Effect.FADE, 0.72f, 0.88f, 0.84f, 0.93f, false, 0.86f),
        HYPE_LOOP_ROLL(8, Effect.LOOP_ROLL, Effect.FADE, 0.82f, 0.94f, 0.88f, 0.95f, false, 0.90f),
        LOFI_MELT(12, Effect.LOFI, Effect.LOFI, 0.22f, 0.95f, 0.12f, 0.82f, true, 0.50f),
        ORBIT(16, Effect.ORBIT, Effect.ORBIT, 0.25f, 0.95f, 0.10f, 0.80f, true, 0.50f),
        ;

        /** [base] reshaped by this preset; [beatMs] sets its length (500 ms a beat when unknown). */
        fun applyTo(base: Transition, beatMs: Double): Transition = base.copy(
            lengthMs = (beats * beatMs.takeIf { it > 50.0 }.let { it ?: 500.0 }).toLong().coerceIn(MIN_LENGTH_MS, MAX_LENGTH_MS),
            effect = out.name,
            inEffect = into.name,
            outFrom = outFrom,
            outTo = outTo,
            inFrom = inFrom,
            inTo = inTo,
            bassSwap = bassSwap,
            swapAt = swapAt,
            preset = name,
        )
    }

    /** The pair AutoMix is planning now, with its own plan: what the editor opens on. */
    data class NextPair(
        val fromId: String,
        val toId: String,
        val fromTitle: String,
        val toTitle: String,
        val fromDurationMs: Long,
        val toDurationMs: Long,
        /** AutoMix's own plan for the pair (before any edit). */
        val planned: Transition,
        /** One beat of song 1 in ms; 0 when its beat is not known. */
        val beatMs: Double = 0.0,
        /** AutoMix's own style, for the list ("Filter Ride", "Smooth Blend"…). */
        val plannedLabel: String = "",
    )

    const val MIN_LENGTH_MS = 500L
    const val MAX_LENGTH_MS = 28_000L
    private const val CUT_MS = 300L
    /** The echo's repeat when the songs' beat is not known: a dotted eighth at 120 bpm. */
    private const val ECHO_SECONDS = 0.375
    private const val PREFS = "meth_user_transitions"
    private const val KEY = "pairs"
    private val json = Json { ignoreUnknownKeys = true }
    private val serializer = MapSerializer(String.serializer(), Transition.serializer())

    private var context: Context? = null
    private val _saved = MutableStateFlow<Map<String, Transition>>(emptyMap())
    val saved: StateFlow<Map<String, Transition>> = _saved

    private val _next = MutableStateFlow<NextPair?>(null)
    val next: StateFlow<NextPair?> = _next

    /**
     * "Hear it": the editor asks the player to jump to just before the mix of the pair now
     * playing ([PlaybackService] seeks song 1 there, in ms). Cleared once done.
     */
    val hearAt = MutableStateFlow<Long?>(null)

    /**
     * Preview from the Mix page: once the song with this id is the one playing (the page has just
     * started the playlist from it), jump to this moment of it, in ms. Cleared once done.
     */
    val hearSongAt = MutableStateFlow<Pair<String, Long>?>(null)

    /**
     * A whole song's waveform for the editor (bass, mids and highs, 0..1), [from]..[to] seconds of
     * the song. Decoded by [PlaybackService] for the songs the editor asks for in [waveWanted], so
     * any pair can be shaped with its waves, wherever its mix sits, not only the one AutoMix plans next.
     */
    class SongWave(val from: Double, val to: Double, val low: FloatArray, val mid: FloatArray, val high: FloatArray)

    /** Songs the editor wants waves for: (song id, the song, its length in ms). */
    val waveWanted = MutableStateFlow<List<Triple<String, com.meth.music.data.model.Song, Long>>>(emptyList())

    private val _waves = MutableStateFlow<Map<String, SongWave>>(emptyMap())
    /** Waves decoded so far, by song id; the last [WAVES_KEPT] are kept. */
    val waves: StateFlow<Map<String, SongWave>> = _waves

    private val _waveLoading = MutableStateFlow<Set<String>>(emptySet())
    /** Songs whose waves are being decoded now. */
    val waveLoading: StateFlow<Set<String>> = _waveLoading

    /** Song ids whose decode found nothing (no audio to read), so the editor stops waiting. */
    private val _waveFailed = MutableStateFlow<Set<String>>(emptySet())
    val waveFailed: StateFlow<Set<String>> = _waveFailed

    fun waveStarted(id: String) { _waveLoading.value = _waveLoading.value + id }

    fun waveDone(id: String, wave: SongWave?) {
        _waveLoading.value = _waveLoading.value - id
        if (wave == null) {
            _waveFailed.value = _waveFailed.value + id
            return
        }
        _waveFailed.value = _waveFailed.value - id
        val kept = (_waves.value - id).entries.toList().takeLast(WAVES_KEPT - 1).associate { it.key to it.value }
        _waves.value = kept + (id to wave)
    }

    /**
     * METH: waves are kept on the phone (small: one byte per band per bin), so a song is read
     * once, not each time the editor opens. Reading a song's wave means downloading and decoding
     * all of it: that was what made Mix this playlist slow and heavy. Call off the main thread.
     */
    fun loadWave(id: String): SongWave? {
        val file = waveFile(id) ?: return null
        if (!file.exists()) return null
        return runCatching {
            java.io.DataInputStream(file.inputStream().buffered()).use { input ->
                val from = input.readDouble()
                val to = input.readDouble()
                val n = input.readInt()
                require(n in 1..20_000)
                fun band() = FloatArray(n) { (input.readUnsignedByte() / 255f) }
                SongWave(from, to, band(), band(), band())
            }
        }.getOrNull()?.also { file.setLastModified(System.currentTimeMillis()) }
    }

    /** Saves [wave] for [id] and keeps only the newest [WAVES_ON_DISK]. Call off the main thread. */
    fun storeWave(id: String, wave: SongWave) {
        val file = waveFile(id) ?: return
        runCatching {
            file.parentFile?.mkdirs()
            java.io.DataOutputStream(file.outputStream().buffered()).use { out ->
                out.writeDouble(wave.from)
                out.writeDouble(wave.to)
                out.writeInt(wave.low.size)
                for (band in listOf(wave.low, wave.mid, wave.high)) {
                    for (i in 0 until wave.low.size) out.writeByte((band.getOrElse(i) { 0f }.coerceIn(0f, 1f) * 255).toInt())
                }
            }
            val all = file.parentFile?.listFiles().orEmpty()
            if (all.size > WAVES_ON_DISK) all.sortedBy { it.lastModified() }.take(all.size - WAVES_ON_DISK).forEach { it.delete() }
        }
    }

    private fun waveFile(id: String): java.io.File? =
        context?.let { java.io.File(java.io.File(it.cacheDir, "mix_waves"), "${id.hashCode().toUInt()}-${id.length}.wave") }

    private const val WAVES_ON_DISK = 300

    private const val WAVES_KEPT = 8

    fun init(context: Context) {
        this.context = context.applicationContext
        val text = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null) ?: return
        _saved.value = runCatching { json.decodeFromString(serializer, text) }.getOrDefault(emptyMap())
    }

    private fun key(fromId: String, toId: String) = "$fromId>$toId"

    fun get(fromId: String, toId: String): Transition? = _saved.value[key(fromId, toId)]

    fun set(fromId: String, toId: String, transition: Transition?) {
        val k = key(fromId, toId)
        _saved.value = if (transition == null) _saved.value - k else _saved.value + (k to transition)
        context?.getSharedPreferences(PREFS, Context.MODE_PRIVATE)?.edit()
            ?.putString(KEY, json.encodeToString(serializer, _saved.value))?.apply()
    }

    /** Called by AutoMix with each pair it plans (cheap: only a changed pair is published). */
    fun planning(pair: NextPair) {
        if (_next.value != pair) _next.value = pair
    }

    /**
     * A transition for a pair AutoMix has not planned yet (further down the queue): a smooth
     * blend over the last seconds of song 1, song 2 from its start.
     */
    fun draftFor(fromDurationMs: Long): Transition {
        val base = Transition(outStartMs = 0L, lengthMs = 8_000L, inStartMs = 0L)
        val shaped = Preset.SMOOTH_BLEND.applyTo(base, 0.0).copy(preset = null)
        return shaped.copy(outStartMs = (fromDurationMs - shaped.lengthMs - 2_000L).coerceAtLeast(0L))
    }

    /**
     * [plan] with the listener's transition for [fromId] → [toId] put in, when there is one;
     * else [plan] as it is. [durationSec] is song 1's length, [nextDurationSec] song 2's.
     */
    fun applyTo(plan: TransitionPlan, fromId: String, toId: String, durationSec: Double, nextDurationSec: Double, nowSec: Double): TransitionPlan {
        val t = get(fromId, toId) ?: return plan
        if (durationSec <= 1.0) return plan
        val out = t.effectKind
        val into = t.inEffectKind
        val cut = out == Effect.CUT
        val lengthSec = (if (cut) CUT_MS else t.lengthMs.coerceIn(MIN_LENGTH_MS, MAX_LENGTH_MS)) / 1000.0
        val start = (t.outStartMs / 1000.0).coerceIn(0.0, (durationSec - lengthSec).coerceAtLeast(0.0))
        val end = (start + lengthSec).coerceAtMost(durationSec)
        val cue = (t.inStartMs / 1000.0).coerceIn(0.0, (nextDurationSec - 1.0).coerceAtLeast(0.0))
        val filter = out == Effect.FILTER || into == Effect.FILTER
        val echo = out == Effect.ECHO
        val outFrom = t.outFrom.coerceIn(0f, 0.97f)
        val inFrom = t.inFrom.coerceIn(0f, 0.97f)
        return plan.copy(
            shouldStart = nowSec >= start,
            markerVisible = true,
            blocked = false,
            reason = "your transition",
            transitionStart = start,
            transitionEnd = end,
            fadeSeconds = end - start,
            transitionStyle = when {
                cut -> TransitionStyle.EQUAL_POWER
                filter || echo -> TransitionStyle.DJ_FILTER
                t.bassSwap -> TransitionStyle.DJ_BLEND
                else -> TransitionStyle.EQUAL_POWER
            },
            filterVariant = if (echo) FilterTransitionVariant.ECHO_RIDE else FilterTransitionVariant.SWEEP,
            filterSweep = if (filter || echo) 1.0 else 0.0,
            echoSeconds = if (echo) plan.echoSeconds.takeIf { it > 0.0 } ?: ECHO_SECONDS else 0.0,
            bassSwap = t.bassSwap && !cut,
            bassSwapFraction = t.swapAt.toDouble().coerceIn(0.1, 0.95),
            incomingCueTime = cue,
            incomingHandoffTime = cue,
            incomingPlaybackRate = 1.0,
            outgoingPlaybackRate = 1.0,
            phaseLock = false,
            userOutFrom = if (cut) 0f else outFrom,
            userOutTo = if (cut) 1f else t.outTo.coerceIn(outFrom + 0.03f, 1f),
            userInFrom = if (cut) 0f else inFrom,
            userInTo = if (cut) 1f else t.inTo.coerceIn(inFrom + 0.03f, 1f),
            outFx = out.fx,
            inFx = if (into.into) into.fx else TransitionFx.NONE,
        )
    }
}
