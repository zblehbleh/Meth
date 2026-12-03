package app.kilex.extension.spotify.mirror

import app.kilex.extension.spotify.SpotifyGql
import app.kilex.extension.spotify.SpotifyRows
import com.meth.music.data.TrackLog
import com.meth.music.extension.ExtSong
import com.meth.music.extension.ListenState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import java.text.Normalizer

/**
 * METH: sends what the listener hears in METH to their Spotify history, Wrapped and top artists.
 *
 * While METH plays a song that Spotify has, a hidden Spotify Connect device named "METH" plays the
 * same song at the same place with the [SilentPlayer]: nothing is heard or decoded, but Spotify
 * gets the same requests and reports as from its Web Player, so the listen counts. The device
 * pauses, seeks and changes song with METH, stops at the song's end (never Spotify's autoplay),
 * and leaves Spotify Connect a minute after METH stops.
 *
 * It never takes playback from another device that is playing (the listener's Spotify app), and
 * never skips or blocks an ad: a song Spotify wants to put an ad before is simply not sent.
 */
internal object SpotifyMirror {
    private const val TAG = "KilexSpotify"
    private const val IDLE_MS = 60_000L
    private const val SEEK_SLACK_MS = 3_000L
    private const val RETRY_START_MS = 5 * 60_000L
    /** The name METH shows in Spotify Connect (MirrorPlatform). */
    private const val OWN_DEVICE_NAME = "METH"

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val wanted = MutableStateFlow<ListenState?>(null)
    private var worker: Job? = null
    private var idle: Job? = null

    private var engine: NativeEngine? = null
    private var silent: SilentPlayer? = null
    /** One change of the device at a time: METH's play state, and a song METH asks to hear. */
    private val lock = kotlinx.coroutines.sync.Mutex()
    /** Spotify ids METH asked to hear ([audio]) this session: their states are followed even if another device plays. */
    private val heardIds = java.util.Collections.synchronizedSet(LinkedHashSet<String>())
    private var engineScope: CoroutineScope? = null
    private var startFailedAt = 0L
    /** The Spotify track the device has now, and whether it plays. */
    private var mirrored: String? = null
    private var mirroredPlaying = false
    private var adWaiting: String? = null
    /**
     * Every device id METH has used this run. When Spotify's connection drops, METH comes back as
     * a new device, but Spotify can keep the old one ("METH") as the active player for a while.
     * That old device is us, not someone else listening, so it must never stop listens being sent.
     */
    private val ownDeviceIds = java.util.Collections.synchronizedSet(mutableSetOf<String>())

    /** METH key -> Spotify track id ("" when Spotify has no match). */
    private val matches = object : LinkedHashMap<String, String>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, String>?) = size > 500
    }

    @Volatile var status: String = "Off"
        private set

    fun update(state: ListenState?) {
        wanted.value = state
        if (worker == null) synchronized(this) {
            if (worker == null) worker = scope.launch { wanted.collect { lock.withLock { runCatching { apply(it) }.onFailure { e -> fail(e) } } } }
        }
    }

    private suspend fun apply(state: ListenState?) {
        idle?.cancel()
        if (state == null) {
            pauseMirror()
            idle = scope.launch { delay(IDLE_MS); if (wanted.value == null) closeEngine() }
            return
        }
        val id = spotifyId(state)
        if (id == null) {
            pauseMirror()
            status = "Not on Spotify: ${state.title}"
            return
        }
        val e = engine() ?: return
        val heard = id in heardIds
        // Someone is listening on another device (their Spotify app): leave it alone. Not for a
        // song METH plays aloud from Spotify: the listener chose to hear it here.
        val cluster = e.cluster.value
        val active = cluster?.devices?.firstOrNull { it.id == cluster.activeDeviceId }
        val activeIsUs = cluster?.activeDeviceId in ownDeviceIds || active?.name == OWN_DEVICE_NAME
        if (!heard && cluster != null && cluster.activeDeviceId != null && cluster.activeDeviceId != e.deviceId && !cluster.paused && !activeIsUs) {
            status = "Spotify is playing on ${active?.name ?: "another device"}, so this one isn't sent"
            mirrored = null
            return
        }
        val uri = "spotify:track:$id"
        val position = state.positionMs + if (state.playing) (System.currentTimeMillis() - state.atMs).coerceAtLeast(0) else 0
        // The same song again after it ended here (repeat one, or played twice): a new listen.
        val endedHere = e.now.value?.let { it.uri == uri && !it.playing && !it.buffering && it.positionMs >= it.durationMs - 2_000 } == true
        if (mirrored != uri || e.now.value == null || (endedHere && state.playing && position < SEEK_SLACK_MS)) {
            if (adWaiting == uri) return
            val since = e.clockMs()
            e.lowestQuality = !heard
            if (heard) silent?.heard?.add(uri)
            e.play(uri, uri)
            mirrored = uri
            mirroredPlaying = true
            if (!e.awaitLoaded(uri, since, 15_000)) {
                status = if (adWaiting == uri) "Spotify has an ad waiting; this song isn't sent" else "Spotify didn't start ${state.title}"
                return
            }
            if (position > SEEK_SLACK_MS) e.seekTo(position)
            if (!state.playing) { e.pause(); mirroredPlaying = false }
            status = "Sending your listen: ${state.title}"
            TrackLog.i(TAG, "mirror: $uri at ${position / 1000}s${if (state.playing) "" else " (paused)"}")
            return
        }
        if (state.playing != mirroredPlaying) {
            if (state.playing) e.resume() else e.pause()
            mirroredPlaying = state.playing
        }
        val now = e.now.value
        if (now != null && now.uri == uri) {
            val there = now.positionMs + if (now.playing) e.clockMs() - now.atMs else 0
            if (kotlin.math.abs(there - position) > SEEK_SLACK_MS) e.seekTo(position)
        }
        status = if (state.playing) "Sending: ${state.title}" else "Paused: ${state.title}"
    }

    /**
     * METH plays Spotify song [id] aloud: the device loads it as Spotify's own players do (so an
     * ad Spotify wants first is never skipped: then nothing is returned and the song isn't
     * played), and the file's links go to METH's player. The clock follows METH from [update].
     */
    /** METH: songs being looked up ahead ([prepare]), by Spotify uri. */
    private val preparing = java.util.concurrent.ConcurrentHashMap<String, kotlinx.coroutines.Deferred<PlayableMedia?>>()

    /**
     * METH: gets song [id] ready before it is heard: the device is started, the file looked up
     * and the licence server's certificate fetched. Nothing is played or reported, and no audio
     * is downloaded (three small requests), so it costs almost no data or battery.
     */
    suspend fun prepare(id: String) {
        prepared("spotify:track:$id")
        val e = engine ?: return
        runCatching { e.licenceChannel().serviceCertificate() }
    }

    private suspend fun prepared(uri: String): PlayableMedia? {
        val job = preparing.getOrPut(uri) {
            scope.async {
                val e = engine ?: lock.withLock { engine() } ?: return@async null
                val t0 = System.currentTimeMillis()
                runCatching { e.prepare(uri) }
                    .onSuccess { TrackLog.i(TAG, if (it != null) "prepared $uri in ${System.currentTimeMillis() - t0} ms" else "prepare $uri: no file") }
                    .onFailure { TrackLog.w(TAG, "prepare $uri: ${it.message}") }
                    .getOrNull()
            }
        }
        val media = withTimeoutOrNull(10_000) { job.await() }
        // A failed or expired lookup is tried afresh next time.
        if (media == null || media.expiresAtMs - 60_000 < System.currentTimeMillis()) preparing.remove(uri, job)
        return media
    }

    /**
     * METH: a prepared song is handed to METH's player at once and the device is told to play it
     * alongside (its listen still counts). Free accounts too, as Melo does: the file picked for
     * them is the 128 kbit/s one Spotify allows Free ([Resolver.chooseFile]). Only when the file
     * can't be found does a Free song fall back to [freeAudio].
     */
    private suspend fun premiumStart(id: String): com.meth.music.extension.ExtAudio? {
        val uri = "spotify:track:$id"
        val media = prepared(uri) ?: return null
        heardIds += id
        scope.launch {
            lock.withLock {
                val e = engine() ?: return@withLock
                silent?.heard?.add(uri)
                if (mirrored == uri && e.now.value?.uri == uri) return@withLock
                val since = e.clockMs()
                e.lowestQuality = false
                runCatching { e.play(uri, uri) }.onFailure { TrackLog.w(TAG, "audio: play $uri: ${it.message}") }
                mirrored = uri
                mirroredPlaying = true
                e.awaitLoaded(uri, since, 15_000)
            }
        }
        status = "Playing from Spotify"
        TrackLog.i(TAG, "audio: $uri to METH's player at once (${if (app.kilex.extension.spotify.SpotifyEdits.premium() == true) "Premium" else "Free"}, ${media.format})")
        return com.meth.music.extension.ExtAudio(
            urls = media.cdnUrls,
            headers = media.cdnHeaders,
            durationMs = media.durationMs,
            codec = "aac",
            kbps = media.bitrate.takeIf { it > 0 }?.let { if (it > 1000) it / 1000 else it },
        )
    }

    suspend fun audio(id: String): com.meth.music.extension.ExtAudio? =
        premiumStart(id) ?: freeAudio(id)

    /**
     * METH: Premium only: song [id]'s file for METH's player to load ahead, like any next song,
     * with nothing played or reported here. The device starts it when METH says it is heard
     * ([update] with the song: it is followed then even if another device plays). Free: null,
     * so the full load (and any ad Spotify wants) still comes first.
     */
    suspend fun file(id: String): com.meth.music.extension.ExtAudio? {
        val uri = "spotify:track:$id"
        val media = prepared(uri) ?: return null
        heardIds += id
        TrackLog.i(TAG, "file: $uri to METH ahead (nothing played yet, ${media.format})")
        return com.meth.music.extension.ExtAudio(
            urls = media.cdnUrls,
            headers = media.cdnHeaders,
            durationMs = media.durationMs,
            codec = "aac",
            kbps = media.bitrate.takeIf { it > 0 }?.let { if (it > 1000) it / 1000 else it },
        )
    }

    /**
     * METH: a Free account's song: Spotify starts it on its side first. When Spotify puts an ad
     * before it, the ad plays aloud in full (as in Spotify's own app), then the song is asked for
     * again. If Spotify still holds the ad after it was heard, the device starts afresh (a new
     * device has no ad waiting) and the song plays. An ad is never skipped unheard.
     */
    private suspend fun freeAudio(id: String): com.meth.music.extension.ExtAudio? = lock.withLock {
        heardIds += id
        var e = engine() ?: return@withLock null
        var player = silent ?: return@withLock null
        val uri = "spotify:track:$id"
        player.heard += uri
        val ready = player.relayed.value?.takeIf { it.trackUri == uri && mirrored == uri && e.now.value?.uri == uri }
        val media = ready ?: try {
            var heardAd = false
            var got: PlayableMedia? = null
            for (attempt in 0 until 3) {
                adWaiting = null
                val since = e.clockMs()
                e.lowestQuality = false
                e.playAds = !heardAd
                e.play(uri, uri)
                mirrored = uri
                mirroredPlaying = true
                when (awaitSongOrAd(e, uri, since)) {
                    Start.SONG -> {
                        if (!e.awaitLoaded(uri, since, 15_000)) break
                        got = player.relayed.value?.takeIf { it.trackUri == uri }
                        break
                    }
                    Start.AD -> {
                        val ad = e.adPlaying.value
                        status = "Spotify ad${ad?.advertiser?.takeIf { it.isNotBlank() }?.let { " ($it)" } ?: ""}: your song plays after it"
                        TrackLog.i(TAG, "audio: Spotify plays an ad before $uri (${(ad?.durationMs ?: 0) / 1000} s), heard in full")
                        withTimeoutOrNull((ad?.durationMs ?: 30_000) + 20_000) { e.adPlaying.first { it == null } }
                        heardAd = true
                    }
                    Start.AD_HELD -> {
                        // The ad was heard, but Spotify still has it first: a new device has none waiting.
                        if (!heardAd) break
                        TrackLog.i(TAG, "audio: Spotify kept the heard ad; the device starts afresh for $uri")
                        closeEngine()
                        e = engine() ?: break
                        player = silent ?: break
                        player.heard += uri
                    }
                    Start.NOTHING -> break
                }
            }
            got ?: run {
                status = if (adWaiting == uri) "Spotify has an ad waiting; this song isn't played" else "Spotify didn't start the song"
                TrackLog.i(TAG, "audio: $uri not given ($status)")
                return@withLock null
            }
        } finally {
            e.playAds = false
        }
        status = "Playing from Spotify"
        TrackLog.i(TAG, "audio: $uri to METH's player (${media.format})")
        com.meth.music.extension.ExtAudio(
            urls = media.cdnUrls,
            headers = media.cdnHeaders,
            durationMs = media.durationMs,
            codec = "aac",
            kbps = media.bitrate.takeIf { it > 0 }?.let { if (it > 1000) it / 1000 else it },
        )
    }

    private enum class Start { SONG, AD, AD_HELD, NOTHING }

    /**
     * What Spotify started after a play sent at [since]: the song, an ad played aloud, an ad it
     * holds first that is not played, or nothing within 15 seconds.
     */
    private suspend fun awaitSongOrAd(e: NativeEngine, uri: String, since: Long): Start {
        val until = System.currentTimeMillis() + 15_000
        while (System.currentTimeMillis() < until) {
            val now = e.now.value
            if (now != null && now.uri == uri && now.atMs >= since) return Start.SONG
            if (e.adPlaying.value != null) return Start.AD
            if (adWaiting == uri) return Start.AD_HELD
            delay(100)
        }
        return Start.NOTHING
    }

    /** The Widevine licence for METH's player, through the device's own licence channel. */
    suspend fun licence(challenge: ByteArray): ByteArray? {
        val e = engine ?: lock.withLock { engine() } ?: return null
        return runCatching { e.licenceChannel().licence(challenge) }.onFailure { TrackLog.w(TAG, "audio licence: ${it.message}") }.getOrNull()
    }

    suspend fun certificate(): ByteArray? {
        val e = engine ?: lock.withLock { engine() } ?: return null
        return runCatching { e.licenceChannel().serviceCertificate() }.getOrNull()
    }

    private suspend fun pauseMirror() {
        val e = engine ?: return
        if (mirrored != null && mirroredPlaying) runCatching { e.pause() }
        mirroredPlaying = false
        if (mirrored != null) status = "Paused"
    }

    /** The song's Spotify id: its own when it came from Spotify, else an exact match by title, artist and length. */
    private suspend fun spotifyId(state: ListenState): String? {
        state.serviceId?.let { return it }
        synchronized(matches) { matches[state.key] }?.let { return it.ifEmpty { null } }
        val found = runCatching {
            SpotifyGql.search.tracks("${state.title} ${state.artist}", 0, 5).items.map(SpotifyRows::song)
        }.getOrNull() ?: return null
        val title = plain(state.title)
        val artist = plain(state.artist.substringBefore(',').substringBefore('&'))
        fun sameLength(s: ExtSong) = state.durationMs <= 0 || s.durationMs <= 0 || kotlin.math.abs(s.durationMs - state.durationMs) <= 3_000
        fun sameTitle(s: ExtSong) = title.isNotEmpty() && plain(s.title).let { it == title || it.startsWith("$title ") }
        val match = found.firstOrNull { s -> sameTitle(s) && plain(s.artist).contains(artist) && sameLength(s) }?.id
            // METH: the artist spelled another way (Kessoku Band, 結束バンド): the title alone, at the same length.
            ?: (if (state.durationMs > 0) runCatching {
                SpotifyGql.search.tracks(state.title, 0, 8).items.map(SpotifyRows::song)
            }.getOrNull().orEmpty().firstOrNull { s -> sameTitle(s) && s.durationMs > 0 && sameLength(s) }?.id else null)
        synchronized(matches) { matches[state.key] = match.orEmpty() }
        return match
    }

    private fun plain(text: String) = Normalizer.normalize(text.lowercase(), Normalizer.Form.NFD)
        .replace(Regex("\\p{M}"), "")
        .replace(Regex("\\s*[(\\[].*?[)\\]]"), "")
        .replace(Regex("[^\\p{L}\\p{N} ]"), " ")
        .replace(Regex("\\s+"), " ")
        .trim()

    private suspend fun engine(): NativeEngine? {
        engine?.let { return it }
        if (System.currentTimeMillis() - startFailedAt < RETRY_START_MS) return null
        val s = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val player = SilentPlayer(OkHttpEngineHttp, s)
        val e = NativeEngine(OkHttpEngineHttp, SpotifyTokenSource, OkHttpEngineSockets, player, SystemEnvironment, methEngineConfig(), s)
        e.lowestQuality = true
        e.followAdvance = false
        e.passAds = false
        e.setMuted(true)
        s.launch {
            e.events.collect { ev ->
                when (ev) {
                    is EngineEvent.AdBreak -> { adWaiting = mirrored; TrackLog.i(TAG, "mirror: ad waiting, song not sent") }
                    is EngineEvent.Disconnected -> { TrackLog.w(TAG, "mirror: Spotify connection closed"); dropEngine() }
                    is EngineEvent.Failure -> TrackLog.w(TAG, "mirror: ${ev.message}")
                    is EngineEvent.StateReported -> if (ev.debugSource == "played_threshold_reached") TrackLog.i(TAG, "mirror: listen counted")
                    else -> {}
                }
            }
        }
        val started = withTimeoutOrNull(20_000) { runCatching { e.start() }.onFailure { fail(it) }.isSuccess } == true
        if (!started) {
            startFailedAt = System.currentTimeMillis()
            s.coroutineContext[Job]?.cancel()
            if (status == "Off") status = "Couldn't reach Spotify"
            return null
        }
        TrackLog.i(TAG, "mirror: device METH registered")
        ownDeviceIds += e.deviceId
        engine = e
        engineScope = s
        silent = player
        return e
    }

    private fun dropEngine() {
        engine = null
        silent = null
        mirrored = null
        mirroredPlaying = false
        adWaiting = null
        engineScope?.coroutineContext?.get(Job)?.cancel()
        engineScope = null
    }

    private suspend fun closeEngine() {
        val e = engine ?: return
        withTimeoutOrNull(10_000) { runCatching { e.close() } }
        dropEngine()
        status = "Off"
        TrackLog.i(TAG, "mirror: device METH left")
    }

    private fun fail(e: Throwable) {
        // The listener sees plain words; Spotify's own reason goes to the log only.
        status = if (e is EngineException.Unauthorized) "Sign in to Spotify again to send your listens"
        else "Spotify didn't take that listen; METH tries again with the next song"
        TrackLog.w(TAG, "mirror: ${e.message}")
        if (e is EngineException.Unauthorized) dropEngine()
    }
}
