package app.kilex.extension.spotify.mirror

import android.media.MediaDrm
import com.meth.music.data.TrackLog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.util.UUID

/**
 * METH: the listen mirror's player. It does what a muted player does for Spotify, without
 * playing anything: it fetches the song's header and its fragments from the CDN as the playback
 * position reaches them (one fragment per range request, as the Web Player), gets the song's
 * Widevine licence through Android's own MediaDrm, and moves the position at play speed. Nothing
 * is decrypted, decoded or sent to a speaker, so it costs a few network requests a minute and no
 * audio work (the same idea as Myspoti's SilentAudioRenderer, without Media3).
 *
 * Events go to the engine as a real player's would: Loaded, Playing, Position every 500 ms,
 * Paused, Seeked, Ended.
 */
internal class SilentPlayer(private val http: Http, private val scope: CoroutineScope) : DrmPlayer {
    private var listener: (PlayerEvent) -> Unit = {}
    private var job: Job? = null
    private val wake = Channel<Unit>(Channel.CONFLATED)

    // The item's clock, guarded by `this`.
    private var media: PlayableMedia? = null
    private var playing = false
    private var anchorPositionMs = 0L
    private var anchorAtMs = 0L

    // Metrics of the current item.
    @Volatile private var totalBytes = 0L
    @Volatile private var fetchMs = 0L
    @Volatile private var firstBytesMs = 0L
    @Volatile private var segmentsFetched = 0

    override fun setListener(listener: (PlayerEvent) -> Unit) { this.listener = listener }

    /**
     * METH: songs METH plays aloud itself (Spotify-only songs). For these the file's links and the
     * licence go to METH's player ([relayed]); this fetches nothing and only keeps the song's
     * clock for Spotify's reports, moved by METH's play, pause and seek.
     */
    val heard: MutableSet<String> = java.util.concurrent.ConcurrentHashMap.newKeySet()

    private val _relayed = kotlinx.coroutines.flow.MutableStateFlow<PlayableMedia?>(null)
    /** The last heard song loaded, with its CDN links. */
    val relayed: kotlinx.coroutines.flow.StateFlow<PlayableMedia?> = _relayed

    @Synchronized private fun position(): Long =
        if (playing) anchorPositionMs + (System.currentTimeMillis() - anchorAtMs) else anchorPositionMs

    @Synchronized private fun setClock(positionMs: Long, play: Boolean) {
        anchorPositionMs = positionMs
        anchorAtMs = System.currentTimeMillis()
        playing = play
    }

    override fun load(media: PlayableMedia, positionMs: Long, playWhenReady: Boolean, licence: LicenceChannel) {
        stop()
        synchronized(this) { this.media = media }
        setClock(positionMs, false)
        totalBytes = 0; fetchMs = 0; firstBytesMs = 0; segmentsFetched = 0
        job = scope.launch {
            if (isAd(media)) runAd(media, positionMs, playWhenReady) else run(media, positionMs, playWhenReady, licence)
        }
    }

    /** METH: the ad playing aloud now ([runAd]); null for a song. */
    @Volatile private var adPlayer: android.media.MediaPlayer? = null

    /** A Free account's ad (NativeEngine.loadAd): a plain MP3, played aloud. */
    private fun isAd(media: PlayableMedia) = media.trackUri.startsWith("spotify:ad:") && media.codec == "mp3"

    /**
     * METH: plays a Spotify ad aloud, in full, whatever the mirror's mute says: a Free account
     * hears Spotify's ads, as in Spotify's own app. Its events go to the engine like a song's, so
     * the ad is reported as played; Ended comes only when the audio really ends.
     */
    private suspend fun runAd(media: PlayableMedia, startMs: Long, playWhenReady: Boolean) {
        val mp = android.media.MediaPlayer()
        adPlayer = mp
        val done = java.util.concurrent.atomic.AtomicBoolean(false)
        try {
            mp.setAudioAttributes(
                android.media.AudioAttributes.Builder()
                    .setUsage(android.media.AudioAttributes.USAGE_MEDIA)
                    .setContentType(android.media.AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build(),
            )
            mp.setOnCompletionListener { done.set(true) }
            val t0 = System.currentTimeMillis()
            mp.setDataSource(media.cdnUrls.first())
            kotlinx.coroutines.runInterruptible { mp.prepare() }
            firstBytesMs = System.currentTimeMillis() - t0
            val duration = mp.duration.toLong().takeIf { it > 0 } ?: media.durationMs
            TrackLog.i(TAG, "ad: playing aloud (${duration / 1000} s), the song comes after it")
            listener(PlayerEvent.Loaded(duration))
            if (startMs > 0) mp.seekTo(startMs.toInt())
            if (playWhenReady) {
                mp.start()
                setClock(startMs, true)
                listener(PlayerEvent.Playing(startMs))
            }
            while (!done.get()) {
                withTimeoutOrNull(500) { wake.receive() }
                val pos = runCatching { mp.currentPosition.toLong() }.getOrDefault(position())
                if (runCatching { mp.isPlaying }.getOrDefault(false)) listener(PlayerEvent.Position(pos))
            }
            setClock(duration, false)
            listener(PlayerEvent.Ended(duration))
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Throwable) {
            TrackLog.w(TAG, "ad player: ${e.message}")
            listener(PlayerEvent.Error(e.message ?: e.javaClass.simpleName, position()))
        } finally {
            if (adPlayer === mp) adPlayer = null
            runCatching { mp.release() }
        }
    }

    private suspend fun run(media: PlayableMedia, startMs: Long, playWhenReady: Boolean, licence: LicenceChannel) {
        val fetched = HashSet<Long>()
        var drm: MediaDrm? = null
        var session: ByteArray? = null
        if (media.trackUri in heard) {
            _relayed.value = media
            listener(PlayerEvent.Loaded(media.durationMs))
            if (playWhenReady) {
                setClock(startMs, true)
                listener(PlayerEvent.Playing(startMs))
            }
            tick(media) {}
            return
        }
        try {
            val t0 = System.currentTimeMillis()
            val init = fetch(media, media.initRange.first..media.initRange.last)
            firstBytesMs = System.currentTimeMillis() - t0
            // The licence, as a browser's CDM asks for it once the header is read.
            val pssh = widevinePssh(init) ?: media.widevinePssh ?: error("no Widevine data in ${media.fileId}")
            drm = MediaDrm(WIDEVINE)
            session = license(drm, pssh, licence)
            listener(PlayerEvent.Loaded(media.durationMs))
            ensureBuffered(media, startMs, fetched)
            if (playWhenReady) {
                setClock(startMs, true)
                listener(PlayerEvent.Playing(startMs))
            }
            tick(media) { pos -> ensureBuffered(media, pos, fetched) }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Throwable) {
            TrackLog.w(TAG, "mirror player: ${e.message}")
            listener(PlayerEvent.Error(e.message ?: e.javaClass.simpleName, position()))
        } finally {
            runCatching { session?.let { drm?.closeSession(it) } }
            runCatching { drm?.close() }
        }
    }

    /** The song's clock at play speed: a position every 500 ms while playing, Ended at its end. */
    private suspend fun tick(media: PlayableMedia, each: suspend (Long) -> Unit) {
        while (true) {
            val pos = position()
            if (pos >= media.durationMs) {
                setClock(media.durationMs, false)
                listener(PlayerEvent.Ended(media.durationMs))
                break
            }
            each(pos)
            if (synchronized(this) { playing }) listener(PlayerEvent.Position(position()))
            withTimeoutOrNull(500) { wake.receive() }
        }
    }

    /** Fetches the fragments from [positionMs] up to [AHEAD_MS] past it that aren't here yet. */
    private suspend fun ensureBuffered(media: PlayableMedia, positionMs: Long, fetched: MutableSet<Long>) {
        val until = positionMs + AHEAD_MS
        for (segment in media.segments) {
            val startMs = segment.startTime * 1000 / media.timescale.coerceAtLeast(1)
            val endMs = (segment.startTime + segment.duration) * 1000 / media.timescale.coerceAtLeast(1)
            if (endMs <= positionMs || startMs > until) continue
            if (!fetched.add(segment.byteRange.first)) continue
            fetch(media, segment.byteRange)
            segmentsFetched++
        }
    }

    /** One range from the CDN, trying storage-resolve's URLs in order. */
    private suspend fun fetch(media: PlayableMedia, range: LongRange): ByteArray {
        var last: Throwable? = null
        for (url in media.cdnUrls) {
            val t0 = System.currentTimeMillis()
            val r = runCatching {
                http.request(HttpRequest("GET", url, media.cdnHeaders + ("range" to "bytes=${range.first}-${range.last}")))
            }.onFailure { last = it }.getOrNull() ?: continue
            if (r.status == 206 || r.status == 200) {
                fetchMs += System.currentTimeMillis() - t0
                totalBytes += r.body.size
                return r.body
            }
            last = IllegalStateException("CDN ${r.status}")
        }
        delay(1_000)
        throw last ?: IllegalStateException("no CDN URL")
    }

    /** Opens a Widevine session in privacy mode and gets its licence; Android provisions the CDM first if it must. */
    private suspend fun license(drm: MediaDrm, pssh: ByteArray, licence: LicenceChannel): ByteArray {
        runCatching { drm.setPropertyByteArray("serviceCertificate", licence.serviceCertificate()) }
        val session = try {
            drm.openSession()
        } catch (e: android.media.NotProvisionedException) {
            provision(drm)
            drm.openSession()
        }
        val request = drm.getKeyRequest(session, pssh, "audio/mp4", MediaDrm.KEY_TYPE_STREAMING, null)
        drm.provideKeyResponse(session, licence.licence(request.data))
        return session
    }

    private suspend fun provision(drm: MediaDrm) {
        val request = drm.provisionRequest
        val url = request.defaultUrl + "&signedRequest=" + String(request.data)
        val r = http.request(HttpRequest("POST", url, emptyMap(), ByteArray(0)))
        drm.provideProvisionResponse(r.body)
    }

    override fun preload(media: PlayableMedia, licence: LicenceChannel) {}

    override fun pause() {
        val ad = adPlayer
        val pos = ad?.let { runCatching { it.pause(); it.currentPosition.toLong() }.getOrNull() } ?: position()
        setClock(pos, false)
        listener(PlayerEvent.Paused(pos))
    }

    override fun resume() {
        val ad = adPlayer
        val pos = ad?.let { runCatching { it.start(); it.currentPosition.toLong() }.getOrNull() } ?: position()
        setClock(pos, true)
        listener(PlayerEvent.Playing(pos))
        wake.trySend(Unit)
    }

    override fun seekTo(positionMs: Long) {
        val play = synchronized(this) { playing }
        setClock(positionMs, play)
        listener(PlayerEvent.Seeked(positionMs))
        if (play) listener(PlayerEvent.Playing(positionMs))
        wake.trySend(Unit)
    }

    override fun stop() {
        adPlayer?.let { runCatching { it.pause() } }
        job?.cancel()
        job = null
        setClock(position(), false)
    }

    override fun setVolume(volume: Int) {}

    override fun metrics(): PlaybackMetrics = PlaybackMetrics(
        totalBytes = totalBytes,
        firstBytesLatencyMs = firstBytesMs,
        bandwidthAvgBps = if (fetchMs > 0) totalBytes * 8_000 / fetchMs else 0,
        segmentsFetched = segmentsFetched,
    )

    companion object {
        private const val TAG = "KilexSpotify"
        private const val AHEAD_MS = 20_000L
        private val WIDEVINE: UUID = UUID.fromString("edef8ba9-79d6-4ace-a3c8-27dcd51d21ed")
        private val WIDEVINE_ID = byteArrayOf(
            0xed.toByte(), 0xef.toByte(), 0x8b.toByte(), 0xa9.toByte(), 0x79, 0xd6.toByte(), 0x4a, 0xce.toByte(),
            0xa3.toByte(), 0xc8.toByte(), 0x27, 0xdc.toByte(), 0xd5.toByte(), 0x1d, 0x21, 0xed.toByte(),
        )

        /** The Widevine `pssh` box in the file's header (moov), whole, as a browser hands it to its CDM. */
        fun widevinePssh(init: ByteArray): ByteArray? {
            var i = 4
            while (i + 28 <= init.size) {
                if (init[i] == 'p'.code.toByte() && init[i + 1] == 's'.code.toByte() &&
                    init[i + 2] == 's'.code.toByte() && init[i + 3] == 'h'.code.toByte()
                ) {
                    val start = i - 4
                    val size = ((init[start].toInt() and 0xff) shl 24) or ((init[start + 1].toInt() and 0xff) shl 16) or
                        ((init[start + 2].toInt() and 0xff) shl 8) or (init[start + 3].toInt() and 0xff)
                    val system = init.copyOfRange(i + 8, i + 24)
                    if (size > 0 && start + size <= init.size && system.contentEquals(WIDEVINE_ID)) {
                        return init.copyOfRange(start, start + size)
                    }
                }
                i++
            }
            return null
        }
    }
}
