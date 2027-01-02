package com.meth.music.data.sources

import com.meth.music.data.Http
import com.meth.music.data.TrackLog
import com.meth.music.data.model.Song
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.longOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.URLEncoder
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

/**
 * METH: lossless FLAC from Monochrome's public track streamer, no account needed.
 *
 * Built in, like YouTube: on for everyone, asked only when Audio quality is Lossless (the
 * Wi-Fi and mobile-data choices are separate, so it costs data only where the listener allows).
 * The streamer sends FLAC for much of its catalogue and AAC for the rest. Only a real FLAC
 * file is taken: its first bytes are read, and anything else is a miss, so YouTube plays it
 * as before. A server that doesn't answer is left alone for a while, so a dead one costs one
 * song a short wait, not every song.
 *
 * Adapted from Mochy Music's Monochrome module (GPL-3.0, realidkroo).
 */
class MonochromeSource(
    override val config: SourceConfig,
) : MusicSource, SourceRegistry.ConfigBacked {

    override val configId: String get() = config.id
    override val kind: SourceKind get() = SourceKind.MONOCHROME
    override val displayName: String get() = config.label.ifBlank { SourceKind.MONOCHROME.label }

    /**
     * The streamer asked: the first of the listener's servers that isn't resting after a
     * failure, so a dead one hands over to the next on its own. Monochrome's own is always last.
     */
    private val server: String get() = serversOf(config).let { all -> all.firstOrNull { !isResting(it) } ?: all.first() }

    override suspend fun health(): SourceHealth = withContext(Dispatchers.IO) {
        val answer = get("$server/search/tracks?q=test&limit=1", JSON_HEADERS)
        when {
            answer == null -> SourceHealth.Unreachable("$host didn't answer")
            answer.first !in 200..299 -> SourceHealth.Unreachable("$host answered ${answer.first}")
            tracksIn(answer.second).isEmpty() && !answer.second.contains("\"tracks\"") ->
                SourceHealth.Unreachable("$host isn't a Monochrome streamer")
            else -> {
                cleared(server)
                SourceHealth.Ok("FLAC · no account")
            }
        }
    }

    override suspend fun search(
        query: String,
        limit: Int,
        waitForAll: Boolean,
        request: StreamRequest?,
        target: TrackMatcher.Target?,
    ): List<Song> = withContext(Dispatchers.IO) {
        if (isResting()) return@withContext emptyList()
        val url = "$server/search/tracks?q=${enc(query)}&limit=${limit.coerceIn(1, MAX_LIMIT)}"
        val found = searched[url]?.takeIf { System.currentTimeMillis() - it.first < SEARCH_KEEP_MS }?.second ?: run {
            val answer = get(url, JSON_HEADERS)
            if (answer == null || answer.first !in 200..299) {
                rest("search ${answer?.first ?: "offline"}")
                return@withContext emptyList()
            }
            cleared(server)
            tracksIn(answer.second).also {
                if (searched.size > SEARCH_KEEP_COUNT) searched.clear()
                searched[url] = System.currentTimeMillis() to it
            }
        }
        // The likely match's file is checked now, beside the matching, so the stream is ready
        // the moment it is asked for.
        found.take(WARM_COUNT).forEach { t -> if (!flacKnown.containsKey(t.id)) warm.launch { checkFile(t.id) } }
        found.map { t ->
            Song(
                videoId = SourceRegistry.trackKey(config.id, t.id),
                title = t.title,
                artist = t.artist,
                albumName = t.album,
                thumbnailUrl = t.artwork,
                durationText = t.durationSec?.let { "${it / 60}:${"%02d".format(Locale.ROOT, it % 60)}" },
                sourceQuality = ModuleSource.LOSSLESS,
            )
        }
    }

    /**
     * Only for [StreamRequest.Lossless]: Monochrome's only worth over YouTube is the FLAC. The
     * file's head says whether it is one, and how fine (bit depth, sample rate).
     */
    override suspend fun stream(trackId: String, request: StreamRequest): SourceStream? = withContext(Dispatchers.IO) {
        if (request != StreamRequest.Lossless) return@withContext null
        val info = flacKnown[trackId] ?: checkFile(trackId) ?: return@withContext null
        if (!info.isFlac) return@withContext null
        streamOf(trackId, info)
    }

    /**
     * Reads the file's first 42 bytes: FLAC or not, how fine, and (from the same answer) its
     * size and length, so nothing else has to ask. Null when the server didn't answer.
     */
    private fun checkFile(trackId: String): FlacInfo? {
        flacKnown[trackId]?.let { return it }
        val head = getHead(MonochromeSession.append("$server/track/$trackId")) ?: run {
            rest("stream")
            return null
        }
        cleared(server)
        if (head.code == 401) {
            // The session was revoked or expired before its own clock said so. Drop it so the
            // page asks for a new one instead of retrying a token the server will keep refusing.
            MonochromeSession.clear()
            return null
        }
        val info = head.bytes?.let(::flacInfo)?.copy(bytes = head.size) ?: NOT_FLAC
        flacKnown[trackId] = info
        if (!info.isFlac) TrackLog.i(TAG, "$trackId: not FLAC on $host, YouTube plays it")
        return info
    }

    private fun streamOf(trackId: String, info: FlacInfo) = SourceStream(
        url = MonochromeSession.append("$server/track/$trackId"),
        format = StreamFormat(codec = "flac", sampleRateHz = info.sampleRate, bitDepth = info.bitsPerSample),
        headers = STREAM_HEADERS,
        knownBytes = info.bytes,
        durationSec = info.durationSec,
    )

    // ---- reading the answers ----

    internal data class Found(
        val id: String,
        val title: String,
        val artist: String,
        val album: String?,
        val artwork: String?,
        val durationSec: Int?,
    )

    /** What a FLAC file's STREAMINFO says; [isFlac] false marks a file that isn't one. */
    internal data class FlacInfo(
        val bitsPerSample: Int,
        val sampleRate: Int,
        val isFlac: Boolean = true,
        val totalSamples: Long = 0,
        /** The whole file's size, from the answer's Content-Range. */
        val bytes: Long? = null,
    ) {
        val durationSec: Int? get() = if (totalSamples > 0 && sampleRate > 0) (totalSamples / sampleRate).toInt() else null
    }

    private val host: String get() = server.substringAfter("://").substringBefore('/')

    private fun isResting(): Boolean = isResting(server)

    /**
     * One failure is often just a slow moment, so the server is only rested after
     * [STRIKES_TO_REST] in a row, and only briefly. Every failure is counted in [failures], so
     * a lookup that hit one is not remembered as "Monochrome doesn't have this song".
     */
    private fun rest(why: String) {
        failures.incrementAndGet()
        val strikes = strikesOf.merge(server, 1, Int::plus) ?: 1
        if (strikes < STRIKES_TO_REST) {
            TrackLog.w(TAG, "$host: $why (strike $strikes)")
            return
        }
        strikesOf.remove(server)
        downSince[server] = System.currentTimeMillis()
        TrackLog.w(TAG, "$host: $why; resting ${REST_MS / 1000} s")
    }

    private fun get(url: String, headers: Map<String, String>): Pair<Int, String>? = rawGet(url, headers)

    private fun getHead(url: String): Head? = rawHead(url)

    /** One step of "Test the module", as the page shows it. */
    data class TestStep(val text: String, val ok: Boolean?)

    /** A server's answer to "Check servers": whether it works, how fast, and what it said. */
    data class Ping(val server: String, val ok: Boolean, val ms: Long, val note: String)

    companion object {
        private const val TAG = "Monochrome"
        const val DEFAULT_SERVER = "https://tracks.monochrome.st"

        /** The listener's servers, one per line, then Monochrome's own (always there, always last). */
        fun serversOf(config: SourceConfig?): List<String> =
            (config?.baseUrl.orEmpty().split('\n', ',')
                .map { it.trim().trimEnd('/') }
                .filter { it.startsWith("http://") || it.startsWith("https://") } + DEFAULT_SERVER)
                .distinct()

        /** The text kept in [SourceConfig.baseUrl] for [servers] (Monochrome's own isn't stored). */
        fun storedServers(servers: List<String>): String =
            servers.map { it.trim().trimEnd('/') }.filter { it.isNotBlank() && it != DEFAULT_SERVER }.distinct().joinToString("\n")

        fun hostOf(server: String) = server.substringAfter("://").substringBefore('/')

        /** Network failures so far (any server). A lookup that saw this change didn't get a real answer. */
        val failures = java.util.concurrent.atomic.AtomicLong()

        private val strikesOf = ConcurrentHashMap<String, Int>()
        private const val STRIKES_TO_REST = 3

        private fun cleared(server: String) {
            downSince.remove(server)
            strikesOf.remove(server)
        }

        fun isResting(server: String): Boolean {
            val at = downSince[server] ?: return false
            if (System.currentTimeMillis() - at < REST_MS) return true
            downSince.remove(server)
            return false
        }

        /** "Check servers": one quick search on [server], timed. A working one is no longer rested. */
        suspend fun ping(server: String): Ping = withContext(Dispatchers.IO) {
            val start = System.currentTimeMillis()
            val answer = rawGet("$server/search/tracks?q=test&limit=1", JSON_HEADERS)
            val ms = System.currentTimeMillis() - start
            when {
                answer == null -> Ping(server, false, ms, "No answer")
                answer.first !in 200..299 -> Ping(server, false, ms, "Answered ${answer.first}")
                !answer.second.contains("\"tracks\"") -> Ping(server, false, ms, "Not a Monochrome server")
                else -> {
                    cleared(server)
                    Ping(server, true, ms, "Working")
                }
            }
        }

        /**
         * "Test the module": every step of finding [query] and checking its file, the way a song
         * is played, on the first server that is not resting. [step] gets each line as it happens.
         */
        /**
         * METH: with [chosen] set, the search is skipped and that song (one the listener picked
         * from an earlier test's results, handed back through [results]) is the one checked.
         * Returns the song checked when it would play from Monochrome, else null.
         */
        internal suspend fun test(
            config: SourceConfig?,
            query: String,
            step: (TestStep) -> Unit,
            chosen: Found? = null,
            results: (List<Found>) -> Unit = {},
        ): Found? = withContext(Dispatchers.IO) {
            val all = serversOf(config)
            val server = all.firstOrNull { !isResting(it) } ?: all.first()
            step(TestStep("Server: ${hostOf(server)}", null))
            var start = System.currentTimeMillis()
            var ms: Long
            val best = if (chosen != null) chosen else {
                val answer = rawGet("$server/search/tracks?q=${enc(query)}&limit=5", JSON_HEADERS)
                ms = System.currentTimeMillis() - start
                if (answer == null || answer.first !in 200..299) {
                    step(TestStep("Search failed (${answer?.first ?: "no answer"}) after $ms ms", false))
                    return@withContext null
                }
                val found = tracksIn(answer.second)
                if (found.isEmpty()) {
                    step(TestStep("Search: nothing found in $ms ms. YouTube would play it.", false))
                    return@withContext null
                }
                results(found)
                step(TestStep("Search: ${found.size} songs in $ms ms", true))
                found.first()
            }
            val length = best.durationSec?.let { " (${it / 60}:${"%02d".format(Locale.ROOT, it % 60)})" }.orEmpty()
            step(TestStep((if (chosen != null) "Picked: " else "Best match: ") + "${best.title} - ${best.artist}$length", true))
            start = System.currentTimeMillis()
            val head = rawHead(MonochromeSession.append("$server/track/${best.id}"))
            ms = System.currentTimeMillis() - start
            if (head == null) {
                step(TestStep("File check failed after $ms ms", false))
                return@withContext null
            }
            if (head.code == 401) {
                MonochromeSession.clear()
                step(TestStep("Session required. Connect Monochrome and try again.", false))
                return@withContext null
            }
            val info = head.bytes?.let(::flacInfo)
            if (info == null) {
                step(TestStep("File: not FLAC (likely AAC) in $ms ms. YouTube would play this one.", false))
                return@withContext null
            }
            flacKnown[best.id] = info.copy(bytes = head.size)
            val size = head.size?.let { String.format(Locale.ROOT, ", %.1f MB", it / 1_048_576.0) }.orEmpty()
            val rate = if (info.sampleRate % 1000 == 0) "${info.sampleRate / 1000} kHz" else String.format(Locale.ROOT, "%.1f kHz", info.sampleRate / 1000.0)
            step(TestStep("File: FLAC ${info.bitsPerSample}-bit / $rate$size in $ms ms", true))
            val hiRes = info.bitsPerSample > 16 || info.sampleRate > 48_000
            step(TestStep(if (hiRes) "Ready: this song plays in Hi-Res Lossless" else "Ready: this song plays in Lossless", true))
            best
        }

        private fun rawGet(url: String, headers: Map<String, String>): Pair<Int, String>? = runCatching {
            val request = Request.Builder().url(url).apply { headers.forEach { (k, v) -> header(k, v) } }.build()
            quick.newCall(request).execute().use { it.code to it.body?.string().orEmpty() }
        }.onFailure { TrackLog.w(TAG, "${hostOf(url)}: ${it.message}") }.getOrNull()

    /** A response's first 42 bytes, its code, and the whole file's size when the answer says it. */
    private data class Head(val code: Int, val bytes: ByteArray?, val size: Long?)

    private fun rawHead(url: String): Head? = runCatching {
        val request = Request.Builder().url(url)
            .apply { (STREAM_HEADERS + ("Range" to "bytes=0-41")).forEach { (k, v) -> header(k, v) } }
            .build()
        headClient.newCall(request).execute().use { r ->
            if (!r.isSuccessful) return@use Head(r.code, null, null)
            val size = r.header("Content-Range")?.substringAfterLast('/')?.trim()?.toLongOrNull()
            // A server that ignores the range would send the whole file: read only the head.
            val head = r.body?.byteStream()?.use { s ->
                val buffer = ByteArray(42)
                var read = 0
                while (read < buffer.size) {
                    val n = s.read(buffer, read, buffer.size - read)
                    if (n < 0) break
                    read += n
                }
                buffer.copyOf(read)
            } ?: return@use Head(r.code, null, null)
            Head(r.code, head, size)
        }
    }.onFailure { TrackLog.w(TAG, "${hostOf(url)}: ${it.message}") }.getOrNull()

        private const val MAX_LIMIT = 25
        /** A server that failed is left alone this long. */
        private const val REST_MS = 2L * 60 * 1000
        private const val USER_AGENT =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/128.0.0.0 Safari/537.36"
        private val JSON_HEADERS = mapOf("Accept" to "application/json", "User-Agent" to USER_AGENT)
        private val STREAM_HEADERS = mapOf("User-Agent" to USER_AGENT)
        private val NOT_FLAC = FlacInfo(0, 0, isFlac = false)
        private const val WARM_COUNT = 2
        private const val SEARCH_KEEP_MS = 30L * 60 * 1000
        private const val SEARCH_KEEP_COUNT = 300

        /**
         * Short waits: Monochrome is asked while the song is about to start, and a slow answer
         * is worth less than YouTube's quick one. Shares the app's connections.
         */
        private val quick: OkHttpClient by lazy {
            Http.client.newBuilder()
                .connectTimeout(3, TimeUnit.SECONDS)
                .readTimeout(4, TimeUnit.SECONDS)
                .callTimeout(6, TimeUnit.SECONDS)
                .build()
        }

        /** The file's first bytes: a cold FLAC can take the server a few seconds to start. */
        private val headClient: OkHttpClient by lazy {
            Http.client.newBuilder()
                .connectTimeout(4, TimeUnit.SECONDS)
                .readTimeout(8, TimeUnit.SECONDS)
                .callTimeout(10, TimeUnit.SECONDS)
                .build()
        }

        /** File checks started ahead of time; their answers land in [flacKnown]. */
        private val warm = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        /** Recent searches, so the same song asked again (next, prefetch, download) costs nothing. */
        private val searched = ConcurrentHashMap<String, Pair<Long, List<Found>>>()
        private val json = Json { ignoreUnknownKeys = true }

        /** When each server last failed, shared by every instance (a rebuilt one remembers). */
        private val downSince = ConcurrentHashMap<String, Long>()

        /** Whether each track's file is FLAC, so a song asked twice opens it once. */
        private val flacKnown = ConcurrentHashMap<String, FlacInfo>()

        private fun enc(text: String) = URLEncoder.encode(text, "UTF-8").replace("+", "%20")

        /** The streamer's search answer: `{"tracks":[{trackId, title, artistNames, duration (ms), artwork, playable}]}`. */
        internal fun tracksIn(text: String): List<Found> {
            val root = runCatching { json.parseToJsonElement(text) as? JsonObject }.getOrNull() ?: return emptyList()
            val tracks = root["tracks"] as? JsonArray ?: return emptyList()
            return tracks.mapNotNull { element ->
                val t = element as? JsonObject ?: return@mapNotNull null
                fun str(key: String) = (t[key] as? JsonPrimitive)?.contentOrNull
                if ((t["playable"] as? JsonPrimitive)?.booleanOrNull == false) return@mapNotNull null
                val id = str("trackId") ?: str("id") ?: return@mapNotNull null
                val artists = (t["artistNames"] as? JsonArray)?.mapNotNull { (it as? JsonPrimitive)?.contentOrNull }.orEmpty()
                // Milliseconds now; older answers gave seconds.
                val duration = (t["duration"] as? JsonPrimitive)?.longOrNull?.let { if (it > 10_000) it / 1000 else it }?.toInt()
                Found(
                    id = id,
                    title = str("title") ?: return@mapNotNull null,
                    artist = artists.joinToString(", "),
                    album = str("albumTitle") ?: str("releaseTitle"),
                    artwork = str("artwork"),
                    durationSec = duration,
                )
            }
        }

        /**
         * "fLaC", then the STREAMINFO block: 4 bytes of header, then (after the block and frame
         * sizes, 10 bytes) 20 bits of sample rate, 3 of channels - 1, 5 of bits per sample - 1.
         * Null for anything that isn't FLAC.
         */
        internal fun flacInfo(bytes: ByteArray): FlacInfo? {
            if (bytes.size < 4 || bytes.copyOfRange(0, 4).decodeToString() != "fLaC") return null
            if (bytes.size < 26) return FlacInfo(16, 44_100)
            val b = bytes.copyOfRange(8, 26).map { it.toInt() and 0xff }
            val sampleRate = (b[10] shl 12) or (b[11] shl 4) or (b[12] shr 4)
            val bits = (((b[12] and 0x01) shl 4) or (b[13] shr 4)) + 1
            // 36 bits of total samples follow: the song's length, exactly.
            val total = ((b[13] and 0x0f).toLong() shl 32) or (b[14].toLong() shl 24) or
                (b[15].toLong() shl 16) or (b[16].toLong() shl 8) or b[17].toLong()
            return if (sampleRate in 8_000..768_000 && bits in 8..32) FlacInfo(bits, sampleRate, totalSamples = total) else FlacInfo(16, 44_100)
        }
    }
}
