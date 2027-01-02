package com.meth.music.playback

import com.meth.music.data.NerdStats
import com.meth.music.data.TrackLog
import com.meth.music.data.YtMusicRepository
import com.meth.music.data.listentogether.ListenTogether
import com.meth.music.data.settings.AppSettings
import com.meth.music.data.sources.SourceResolver
import com.meth.music.data.sources.SourceStream
import com.meth.music.data.sources.StreamFormat
import com.meth.music.data.sources.TrackMatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.ConcurrentHashMap

/**
 * Direct Source Stream: a YouTube-queued track plays from an addon ranked above YouTube from its
 * first note, and nothing is fetched until it is about to play.
 *
 * Without it a track usually starts on YouTube and [QualityUpgrade] swaps mid-song: two resolves,
 * two streams and a seam. With it on:
 *  1. [lookup] asks the addons and the caller waits. YouTube is the fallback only when none answered
 *     in time, and the track is then left to [QualityUpgrade] ([startedOnYouTube]).
 *  2. A track neither playing nor next within [WINDOW_MS] of its transition is held at the resolver
 *     ([awaitOpen]), which covers gapless preparation and read-ahead. A skip interrupts the wait.
 *  3. [PlaybackService] opens the window only while playing and only once the playhead has run past
 *     the last seek, so skipping never triggers a fetch.
 *
 * Automix's `automix_opus` reads bypass this gate and keep measuring the YouTube Opus copy.
 */
object DirectSourceGate {

    private const val TAG = "METH"

    /** How far ahead of a transition the next track may be resolved and read ahead. */
    const val WINDOW_MS = 25_000L

    /**
     * How long playback waits for the addons before falling back to YouTube.
     *
     * Shorter than [WINDOW_MS] on purpose: a lookup started when the window
     * opens is answered or given up on with ten seconds still to go, which is
     * time for the YouTube fallback to resolve and buffer before the blend.
     *
     * A limit on the wait, not on the lookup, which runs on until the addon
     * client answers or gives up: a cold FLAC can take an addon longer than
     * this to produce.
     */
    const val LOOKUP_TIMEOUT_MS = 8_000L

    /**
     * METH: how long a song that is starting *now* (Next, a tap) waits for an add-on it wasn't
     * looked up on ahead of time. Short: past it YouTube plays at once and the FLAC swaps in
     * when it lands, so Next never hangs.
     */
    const val START_WAIT_MS = 1_500L

    /**
     * Whether Direct Source Stream is on *and* has an addon to stream from.
     *
     * Stands down when an installed extension is ranked above YouTube, so the
     * normal priority race can include it in the listener's order.
     *
     * Never during a Listen Together party: a party seeks every member to the
     * host's position and expects the track to be there, and a fetch held
     * until the window opens would leave this phone behind the others.
     */
    fun isActive(): Boolean =
        AppSettings.directSourceStream.value && !ListenTogether.state.value.inParty &&
            !SourceResolver.extensionRankedAboveYouTube() &&
            SourceResolver.directAddons().isNotEmpty()

    private data class Open(val playing: Set<String>, val next: String?)

    private val open = MutableStateFlow(Open(emptySet(), null))

    /**
     * What is audible right now: the session's track and, mid-crossfade, the
     * other player's. Main thread. A change closes the window on whatever was
     * next, so a skip never inherits the previous track's read-ahead.
     *
     * @return whether anything changed.
     */
    fun onPlaying(mediaIds: Set<String>): Boolean {
        val now = open.value
        if (now.playing == mediaIds) return false
        open.value = Open(mediaIds, now.next?.takeIf { it in mediaIds })
        return true
    }

    /** Opens the window on [mediaId]. Returns false when it was already open. */
    fun openNext(mediaId: String): Boolean {
        val now = open.value
        if (now.next == mediaId || mediaId in now.playing) return false
        open.value = now.copy(next = mediaId)
        return true
    }

    private fun Open.admits(mediaId: String) = mediaId in playing || mediaId == next

    /**
     * Blocks a resolve for [mediaId] until it is playing or next inside the
     * window. Returns at once when the gate is off, the track is already
     * admitted, or the calling thread is inside [ungated].
     *
     * Runs on a loader thread under `runBlocking`. A released media period
     * interrupts that thread, which cancels the wait, so a skipped track never
     * leaves a loader parked here.
     */
    suspend fun awaitOpen(mediaId: String) {
        if (bypass.get() == true || !isActive() || open.value.admits(mediaId)) return
        TrackLog.d(TAG, "holding $mediaId until it is within ${WINDOW_MS / 1000}s of playing", about = mediaId)
        combine(open, AppSettings.directSourceStream, ListenTogether.state) { state, on, party ->
            !on || party.inParty || state.admits(mediaId)
        }
            .first { it }
        TrackLog.d(TAG, "released $mediaId", about = mediaId)
    }

    /** How much of the next track has to be on disk before it counts as ready to blend into. */
    private const val READY_BYTES = 512L * 1024

    /** How often [isStreamReady] may look at the cache for a track that isn't ready yet. */
    private const val READY_RECHECK_MS = 1_000L

    /** The last track asked about, whether it was ready, and when the cache was last asked. */
    private var readyCheck: Triple<String, Boolean, Long>? = null

    /**
     * Whether [item]'s audio is on disk far enough to start playing it, for
     * the Automix marker on the seek bar. Main thread.
     *
     * A file on the device is always ready. A streamed track needs its opening
     * [READY_BYTES] cached — written by [AudioCache.prefetchDirect] or by the
     * player's own preparation, or left over from an earlier play.
     *
     * Asked every crossfade tick, so the cache is read at most once a
     * [READY_RECHECK_MS] per track, and a yes is kept: bytes on disk do not
     * stop being there mid-song.
     */
    fun isStreamReady(item: androidx.media3.common.MediaItem): Boolean {
        val uri = item.localConfiguration?.uri ?: return true
        if (uri.scheme != "bitchord") return true
        val now = android.os.SystemClock.elapsedRealtime()
        readyCheck?.let { (id, ready, at) ->
            if (id == item.mediaId && (ready || now - at < READY_RECHECK_MS)) return ready
        }
        // Or the whole file, for a track shorter than the threshold.
        val ready = AudioCache.cachedPrefixBytes(uri) >= READY_BYTES || AudioCache.isFullyCached(uri)
        readyCheck = Triple(item.mediaId, ready, now)
        return ready
    }

    private val bypass = ThreadLocal<Boolean>()

    /**
     * Runs [block] with the gate open, for a resolve made on behalf of
     * something other than this device's player. A Cast receiver is handed
     * URLs for items the phone is not playing.
     */
    fun <T> ungated(block: () -> T): T {
        val was = bypass.get()
        bypass.set(true)
        try {
            return block()
        } finally {
            bypass.set(was)
        }
    }

    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    private class Lookup(val work: Deferred<SourceStream?>, val startedAtMs: Long)

    private val lookups = ConcurrentHashMap<String, Lookup>()

    /**
     * The addon stream for [videoId], shared between whoever asks for it at
     * once. Read-ahead opening the window and the player's own resolve arrive
     * together, and should cost one search, not two.
     *
     * The wait is bounded by [LOOKUP_TIMEOUT_MS] from when the lookup started,
     * however late the caller joined it. Null means no addon had it in time,
     * and the caller falls back to YouTube and says so with [startedOnYouTube].
     */
    suspend fun lookup(
        videoId: String,
        target: TrackMatcher.Target,
        waitMs: Long = LOOKUP_TIMEOUT_MS,
    ): SourceStream? {
        // METH: answered already (by the look-ahead, or an earlier play): no wait at all.
        known(videoId)?.let { return it.stream }
        val lookup = start(videoId, target)
        val waited = android.os.SystemClock.elapsedRealtime() - lookup.startedAtMs
        return withTimeoutOrNull((LOOKUP_TIMEOUT_MS - waited).coerceAtMost(waitMs).coerceAtLeast(1L)) { lookup.work.await() }
    }

    private fun start(videoId: String, target: TrackMatcher.Target): Lookup {
        val fresh = Lookup(
            work = scope.async(TrackLog.about(videoId), start = CoroutineStart.LAZY) {
                note(videoId, target.title, Ahead.CHECKING)
                val failuresBefore = com.meth.music.data.sources.MonochromeSource.failures.get()
                SourceResolver.directStream(target, lengthOf = { youTubeLength(videoId) })
                    .also { stream ->
                        // A miss that came from a slow or failed server isn't an answer: don't
                        // remember it, so the song is asked again instead of "not found" for 30 min.
                        val clean = com.meth.music.data.sources.MonochromeSource.failures.get() == failuresBefore
                        if (stream != null || clean) remember(videoId, stream)
                        note(
                            videoId,
                            target.title,
                            if (stream != null) Ahead.FOUND else if (clean) Ahead.NOT_THERE else Ahead.FAILED,
                            stream?.sourceConfigId,
                        )
                    }
            },
            startedAtMs = android.os.SystemClock.elapsedRealtime(),
        )
        val running = lookups.putIfAbsent(videoId, fresh)
        if (running != null) {
            fresh.work.cancel()
        } else {
            fresh.work.invokeOnCompletion { lookups.remove(videoId, fresh) }
            fresh.work.start()
        }
        return running ?: fresh
    }

    // ---- METH: look-ahead, so a song never waits for its add-on copy, or swaps mid-song ----

    /** An add-on's answer for one song: its stream, or null for "none of them has it". */
    private class Known(val stream: SourceStream?, val atMs: Long)

    private val answers = ConcurrentHashMap<String, Known>()

    private fun remember(videoId: String, stream: SourceStream?) {
        if (answers.size > ANSWERS_KEPT) answers.clear()
        answers[videoId] = Known(stream, android.os.SystemClock.elapsedRealtime())
    }

    /**
     * METH: the stream the look-ahead already found for [videoId], when it came from [configId].
     * "Play from" uses this instead of searching the same source a second time: a source checked
     * ahead of time can answer the first look and miss the second (a short server window, or a
     * stricter query), which read as "not found" for a song the page had just called found.
     */
    fun knownStream(videoId: String, configId: String): SourceStream? =
        known(videoId)?.stream?.takeIf { it.sourceConfigId == configId }

    private fun known(videoId: String): Known? {
        val k = answers[videoId] ?: return null
        val age = android.os.SystemClock.elapsedRealtime() - k.atMs
        // A found stream's link can expire; a "none has it" can change when a server comes back.
        val keep = if (k.stream != null) FOUND_KEEP_MS else MISS_KEEP_MS
        if (age > keep) {
            answers.remove(videoId, k)
            return null
        }
        return k
    }

    /** True when the add-ons were asked about [videoId] lately and none had it: YouTube starts it at once (the second look still runs). */
    fun knownMiss(videoId: String): Boolean = known(videoId)?.let { it.stream == null } == true

    /** A found stream turned out not to play: forget it, so the next play asks again. */
    fun forget(videoId: String) {
        answers.remove(videoId)
    }

    /** METH: a sound setting changed: every answer is asked again under the new one. */
    fun reset() {
        answers.clear()
        scouted = emptyList()
        scoutJob?.cancel()
        ahead.value = emptyList()
    }

    /** METH: what the look-ahead knows about the songs coming up, for the Monochrome page. */
    enum class Ahead { CHECKING, FOUND, NOT_THERE, FAILED }

    data class AheadSong(
        val videoId: String,
        val title: String,
        val state: Ahead,
        val cached: Boolean = false,
        /** The source that answered, so Monochrome's page does not claim another source's find. */
        val sourceConfigId: String? = null,
    )

    val ahead = MutableStateFlow<List<AheadSong>>(emptyList())

    private fun note(videoId: String, title: String, state: Ahead, sourceConfigId: String? = null) {
        val list = ahead.value
        if (list.none { it.videoId == videoId }) return
        ahead.value = list.map {
            if (it.videoId == videoId) {
                it.copy(
                    state = state,
                    title = title.ifBlank { it.title },
                    sourceConfigId = sourceConfigId ?: it.sourceConfigId,
                )
            } else {
                it
            }
        }
    }

    /** METH: the song's opening is on the phone, so it starts at once. */
    fun noteCached(videoId: String) {
        ahead.value = ahead.value.map { if (it.videoId == videoId) it.copy(cached = true) else it }
    }

    private var scoutJob: kotlinx.coroutines.Job? = null
    private var scouted: List<String> = emptyList()

    /**
     * Asks the add-ons now about the songs coming up (only which copy they have; no audio is
     * fetched, that still waits for the window), one after another so the playing song's own
     * reads aren't crowded. By the time Next is pressed or the song ends, the answer is here.
     */
    fun scout(upcoming: List<Pair<String, TrackMatcher.Target>>) {
        if (!isActive()) return
        val ids = upcoming.map { it.first }
        if (ids == scouted) return
        scouted = ids
        ahead.value = upcoming.map { (id, target) ->
            val k = known(id)
            AheadSong(
                videoId = id,
                title = target.title,
                state = when {
                    k == null -> Ahead.CHECKING
                    k.stream != null -> Ahead.FOUND
                    else -> Ahead.NOT_THERE
                },
                cached = ahead.value.firstOrNull { it.videoId == id }?.cached == true,
                sourceConfigId = k?.stream?.sourceConfigId,
            )
        }
        scoutJob?.cancel()
        scoutJob = scope.launch {
            for ((id, target) in upcoming) {
                if (known(id) != null) continue
                runCatching { start(id, target).work.await() }
                    .onFailure { if (it is kotlinx.coroutines.CancellationException) throw it }
            }
        }
    }

    /** How many songs ahead are looked up. */
    const val SCOUT_DEPTH = 3
    private const val ANSWERS_KEPT = 400
    private const val FOUND_KEEP_MS = 15L * 60 * 1000
    private const val MISS_KEEP_MS = 30L * 60 * 1000

    /**
     * YouTube's runtimes for tracks queued without one, looked up for the
     * addon match and kept so playback's decoded-length check measures against
     * the same figure. Bounded: a long session queues a lot of tracks.
     */
    private val lengths = object : LinkedHashMap<String, Int>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Int>?) = size > LENGTHS_KEPT
    }

    /** YouTube's runtime for [videoId], when [youTubeLength] has looked it up. */
    fun knownLength(videoId: String): Int? = synchronized(lengths) { lengths[videoId] }

    /**
     * YouTube's runtime for [videoId], from its watch-queue entry: metadata
     * only, one `next` call, no audio. Asked only for a track whose queue row
     * carried no duration — nearly every row in the app shows one, and that
     * figure rides in the playback URI already — and only alongside the addon
     * search, so it costs no time of its own. See [SourceResolver.directStream].
     */
    private suspend fun youTubeLength(videoId: String): Int? {
        knownLength(videoId)?.let { return it }
        val seconds = withTimeoutOrNull(LENGTH_TIMEOUT_MS) {
            YtMusicRepository.trackLinks(videoId).getOrNull()
                ?.durationText
                ?.let(TrackMatcher::secondsOf)
        }
        if (seconds == null) {
            TrackLog.d(TAG, "no YouTube runtime for $videoId; matching addons on title and artist", about = videoId)
            return null
        }
        synchronized(lengths) { lengths[videoId] = seconds }
        TrackLog.d(TAG, "YouTube runtime for $videoId is ${seconds}s; matching addons against it", about = videoId)
        return seconds
    }

    private const val LENGTHS_KEPT = 256

    /** Well inside an addon search's time, which is what it runs beside. */
    private const val LENGTH_TIMEOUT_MS = 5_000L

    /** The lookup for [videoId] if it is still going, past the point anyone waits for it. */
    fun stillLooking(videoId: String): Deferred<SourceStream?>? = lookups[videoId]?.work

    /**
     * [videoId] is about to play from YouTube because the addons did not
     * answer in time, so it gets the second look it would get with Direct
     * Source Stream off. A lookup still running is handed over and swaps in
     * when it lands; one that came back empty leaves the second look to search
     * for itself.
     *
     * Called only once the YouTube URL is in hand, because that walk is what
     * sets the bitrate a candidate has to beat.
     */
    fun startedOnYouTube(videoId: String, target: TrackMatcher.Target) {
        val pending = QualityUpgrade.settledForLess(
            mediaId = videoId,
            target = target,
            inFlight = stillLooking(videoId),
            playing = NerdStats.pickedBitrateKbps(videoId)?.let { StreamFormat(kbps = it) },
        )
        if (!pending) NerdStats.onLosslessRaceEnd(videoId)
    }
}
