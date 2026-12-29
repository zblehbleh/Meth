// Myspoti (https://github.com/kota-zo/myspoti), GPL-3.0.
// Reuse requires credit to Myspoti, these notices kept, and your full source published under GPL-3.0.
// Ported into METH's Spotify extension (GPL-3.0) for the listen mirror; see THIRD_PARTY_NOTICES.md.
package app.kilex.extension.spotify.mirror


/** The file of a track the engine plays, picked from its manifest. */
class ChosenFile(val fileId: String, val format: Int, val bitrate: Int, val audioQuality: String, val gainDb: Double?)

/**
 * Track -> playable media: picks the file from the state machine's manifest, then asks
 * storage-resolve for CDN URLs and the seektable for the fragment layout and PSSH. Results are
 * cached per file until their CDN token expires (24 h measured), which is what makes a preloaded
 * skip free of network round trips.
 */
internal class Resolver(
    private val sp: SpClient,
    private val config: EngineConfig,
    private val env: Environment,
) {
    private val cache = java.util.Collections.synchronizedMap(
        object : LinkedHashMap<String, PlayableMedia>(16, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, PlayableMedia>?): Boolean =
                size > 64
        },
    )
    var spclient: String = ""

    fun cached(fileId: String): PlayableMedia? = synchronized(cache) {
        val media = cache[fileId] ?: return@synchronized null
        if (media.expiresAtMs - 60_000 > env.nowMs()) media else {
            cache.remove(fileId)
            null
        }
    }

    suspend fun resolve(track: SmTrack, filter: Long, lowest: Boolean = false): PlayableMedia {
        val file = chooseFile(track, filter, lowest)
            ?: throw EngineException.Protocol("no playable file for ${track.metadata.uri}")
        cached(file.fileId)?.let { return it }
        val sr = EngineJson.decodeFromString(
            StorageResolveResponse.serializer(),
            sp.send("GET", storageResolveUrl(spclient, file), HeaderProfile.AUTH).text(),
        )
        if (sr.result != "CDN" || sr.cdnUrls.isEmpty()) throw EngineException.Protocol("storage-resolve ${sr.result} for ${file.fileId}")
        val st = EngineJson.decodeFromString(
            SeektableResponse.serializer(),
            sp.send("GET", EngineConfig.SEEKTABLES + file.fileId, HeaderProfile.NONE).text(),
        )
        val media = toMedia(track, file, sr, st, config, env.nowMs())
        cache[file.fileId] = media
        return media
    }

    /** `track-playback/v1/media/{uri}`: a track's manifest outside any state machine. */
    suspend fun lookup(uri: String): SmTrack? {
        val q = EngineConfig.MANIFEST_FORMATS.joinToString("&") { "manifestFileFormat=$it" }
        val r = sp.send("GET", "$spclient/track-playback/v1/media/$uri?$q", HeaderProfile.PLAYER)
        val media = EngineJson.decodeFromString(MediaResponse.serializer(), r.text()).media
        // METH: a song Spotify relinks (another release of it plays in this country) comes back
        // under the other song's id; it is still this song, so it is taken. An empty answer means
        // Spotify has no copy to play here.
        media[uri]?.let { return it.item }
        val other = media.entries.firstOrNull()
        com.meth.music.data.TrackLog.i(
            "KilexSpotify",
            if (other != null) "lookup: $uri plays as ${other.key} (relinked)" else "lookup: Spotify has no playable copy of $uri here",
        )
        return other?.value?.item
    }

    companion object {
        /** Lists tried in order; the Web Player played `file_ids_mp4` when both lists were allowed. */
        private val LISTS = listOf("file_ids_mp4", "file_ids_mp4_dual")
        private const val UNKNOWN_CDN_TTL_SECONDS = 120L

        /**
         * The best audio file the account may play: in [LISTS] order, the highest bitrate whose
         * format bit is set in the register answer's `file_format_filter` (5160 on free: formats
         * 3, 5, 10, 12, so AAC 128 kbit/s although the manifest also lists 256 kbit/s files).
         */
        /** The best file the account may play, or the smallest one when [lowest] (a listen mirror, never heard). */
        fun chooseFile(track: SmTrack, filter: Long, lowest: Boolean = false): ChosenFile? {
            for (list in LISTS) {
                val best = track.manifest[list].orEmpty()
                    .filter { it.fileId != null && it.trackType != "VIDEO" }
                    .mapNotNull { f -> f.format?.toIntOrNull()?.let { f to it } }
                    .filter { (_, fmt) -> filter == 0L || fmt in 0..62 && (filter shr fmt) and 1L == 1L }
                    .let { files -> if (lowest) files.minByOrNull { (f, _) -> f.bitrate?.takeIf { it > 0 } ?: Int.MAX_VALUE } else files.maxByOrNull { (f, _) -> f.bitrate ?: 0 } }
                if (best != null) {
                    val (f, fmt) = best
                    return ChosenFile(f.fileId!!, fmt, f.bitrate ?: 0, f.audioQuality ?: "HIGH", f.gainDb)
                }
            }
            return null
        }

        /** Query string constants measured on every storage-resolve call (Firefox and Chrome). */
        fun storageResolveUrl(spclient: String, file: ChosenFile) =
            "$spclient/storage-resolve/v2/files/audio/interactive/${file.format}/${file.fileId}?version=10000000&product=9&platform=39&alt=json"

        fun toMedia(track: SmTrack, file: ChosenFile, sr: StorageResolveResponse, st: SeektableResponse, config: EngineConfig, now: Long): PlayableMedia {
            var offset = st.offset
            var time = 0L
            val segments = st.segments.map { s ->
                val seg = PlayableMedia.Segment(offset until offset + s.size, time, s.duration)
                offset += s.size
                time += s.duration
                seg
            }
            val init = st.initRange?.let { it.start..it.end } ?: (0L until st.offset)
            // Rounded, not truncated: the Web Player's file duration for this seektable (150.2266 s)
            // was 150227 in `ms_file_duration` and the finalized PUT (end-of-track, 2026-11-10).
            val durationMs = if (st.timescale > 0) (time * 1000 + st.timescale / 2) / st.timescale else track.metadata.duration
            return PlayableMedia(
                trackUri = track.metadata.uri,
                fileId = file.fileId,
                format = file.format,
                codec = "mp4a.40.2",
                bitrate = file.bitrate,
                cdnUrls = sr.cdnUrls,
                cdnHeaders = browserHeaders(sr.cdnUrls.first(), config),
                initRange = init,
                firstSegmentOffset = st.offset,
                timescale = st.timescale,
                segments = segments,
                widevinePssh = st.pssh["widevine"]?.takeIf { it.isNotEmpty() }?.let { java.util.Base64.getDecoder().decode(it) },
                durationMs = durationMs,
                gainDb = file.gainDb,
                expiresAtMs = cdnExpiry(sr.cdnUrls.first())
                    ?: (now + (sr.ttl.takeIf { it > 0 } ?: UNKNOWN_CDN_TTL_SECONDS) * 1000),
            )
        }

        /** The CDN token starts with its expiry in epoch seconds: `?1794354467_...`, `exp=1794354467~`. */
        fun cdnExpiry(url: String): Long? {
            val q = url.substringAfter('?', "")
            val s = Regex("""^(\d{9,11})_""").find(q)?.groupValues?.get(1)
                ?: Regex("""exp=(\d{9,11})""").find(q)?.groupValues?.get(1)
            return s?.toLongOrNull()?.times(1000)
        }
    }
}

/**
 * Widevine transport: the service certificate (fetched once: the Web Player asked for it three
 * times in one page load, always the same 702 bytes), the licence URL from melody (valid until
 * its `expires`, 24 h measured) and the licence POST itself. Challenge and licence are opaque CDM
 * messages; the core only carries them, with the headers the browser used (no content-type).
 */
internal class Licences(
    private val sp: SpClient,
    private val env: Environment,
    private val sdkVersion: String,
    /** Shared by every licence ask of the process; a test passes its own. */
    private val gate: LicenceGate = licenceGate,
) {
    private var certificate: ByteArray? = null
    private var licenceUrl: String? = null
    private var licenceUrlExpiresMs = 0L
    var spclient: String = ""
    var lastLicenceLatencyMs = 0L
        private set

    suspend fun certificate(): ByteArray = certificate ?: sp.send(
        "GET", "${EngineConfig.SPCLIENT_WG}/widevine-license/v1/application-certificate", HeaderProfile.CLIENT_TOKEN,
    ).body.also { certificate = it }

    suspend fun licenceUrl(): String {
        licenceUrl?.takeIf { licenceUrlExpiresMs - 60_000 > env.nowMs() }?.let { return it }
        val r = sp.send(
            "GET",
            "$spclient/melody/v1/license_url?keysystem=com.widevine.alpha&mediatype=audio&sdk_name=harmony&sdk_version=$sdkVersion",
            HeaderProfile.AUTH,
        )
        val l = EngineJson.decodeFromString(LicenseUrlResponse.serializer(), r.text())
        val url = if (l.uri.startsWith("http")) l.uri else "$spclient/${l.uri.trimStart('/')}"
        licenceUrl = url
        licenceUrlExpiresMs = if (l.expires > 0) l.expires * 1000 else env.nowMs() + 3_600_000
        return url
    }

    suspend fun licence(challenge: ByteArray): ByteArray = gate.request {
        // The gate first: a refusal lasts longer than one request's retries, and every ask inside
        // that window is another POST that pushes it further out.
        if (!gate.await(GATE_WAIT_MS)) throw EngineException.RateLimited(spclient, gate.remainingMs())
        val url = licenceUrl()
        val t0 = env.nowMs()
        val r = try {
            // One attempt, no ladder: SpClient's 429 back-off belongs to the ordinary API, where a
            // retry costs nothing. Here it would spend four POSTs on an endpoint that refuses in
            // bursts, and the gate above is what waits instead.
            sp.sendOnce("POST", url, HeaderProfile.AUTH, body = challenge)
        } catch (refused: EngineException.RateLimited) {
            gate.refused(refused.retryAfterMs)
            lastRefusalMs = env.nowMs()
            throw refused
        }
        lastLicenceLatencyMs = env.nowMs() - t0
        gate.allowed()
        r.body
    }

    /** When the endpoint last refused this process a licence; the app reports the wait, not a dead track. */
    var lastRefusalMs: Long = 0L
        private set

    fun channel(): LicenceChannel = object : LicenceChannel {
        override suspend fun serviceCertificate() = certificate()
        override suspend fun licence(challenge: ByteArray) = this@Licences.licence(challenge)
    }

    private companion object {
        /** Long enough to wait out a 12 s ladder step with jitter, short enough not to hold the player. */
        const val GATE_WAIT_MS = 30_000L
    }
}
