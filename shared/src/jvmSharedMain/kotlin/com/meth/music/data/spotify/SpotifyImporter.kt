package com.meth.music.data.spotify

import com.meth.music.data.Http
import com.meth.music.data.YtMusicRepository
import com.meth.music.data.model.SearchFilter
import com.meth.music.data.model.SearchResult
import com.meth.music.data.model.Song
import com.meth.music.data.sources.TrackMatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Request
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

/** Single track metadata extracted from a Spotify playlist. */
data class SpotifyImportTrack(
    val title: String,
    val artist: String,
)

/** The result of fetching and resolving a Spotify playlist's tracks. */
data class SpotifyImportResult(
    val title: String,
    val description: String,
    val thumbnailUrl: String?,
    val totalTracks: Int,
    val resolvedVideoIds: List<String>,
    val unmatchedTracks: List<SpotifyImportTrack>,
)

object SpotifyImporter {

    private const val USER_AGENT =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36"

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    /** A Spotify playlist id is 22 base-62 characters. */
    private val PLAYLIST_ID = Regex("""[A-Za-z0-9]{22}""")

    private fun isSpotifyHost(host: String) =
        host == "spotify.com" || host.endsWith(".spotify.com")

    /** Parses a raw user string or link into a Spotify playlist ID if valid. */
    fun extractPlaylistId(input: String): String? {
        val trimmed = input.trim()
        if (trimmed.isEmpty()) return null

        if (trimmed.startsWith("spotify:playlist:")) {
            val id = trimmed.removePrefix("spotify:playlist:").substringBefore("?").substringBefore("/")
            return id.takeIf { PLAYLIST_ID.matches(it) }
        }

        val uri = runCatching { java.net.URI(trimmed) }.getOrNull() ?: return null
        if (uri.scheme?.lowercase() !in setOf("http", "https")) return null
        if (!isSpotifyHost(uri.host?.lowercase().orEmpty())) return null
        val segments = uri.path.orEmpty().split('/').filter { it.isNotEmpty() }
        val playlistIdx = segments.indexOf("playlist")
        if (playlistIdx == -1 || playlistIdx + 1 >= segments.size) return null
        return segments[playlistIdx + 1].takeIf { PLAYLIST_ID.matches(it) }
    }

    /**
     * Fetches public Spotify playlist details from Spotify's embed endpoint.
     */
    suspend fun fetchPlaylistTracks(playlistId: String): Pair<String, List<SpotifyImportTrack>> =
        withContext(Dispatchers.IO) {
            val url = "https://open.spotify.com/embed/playlist/$playlistId"
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", USER_AGENT)
                .build()

            val html = Http.client.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful || body.isBlank()) {
                    error("Failed to load Spotify playlist (HTTP ${response.code})")
                }
                body
            }

            // Extract <script id="__NEXT_DATA__" type="application/json">...</script>
            val scriptRegex = Regex("""<script id="__NEXT_DATA__" type="application/json">(.*?)</script>""", RegexOption.DOT_MATCHES_ALL)
            val match = scriptRegex.find(html)
                ?: error("Could not parse Spotify playlist metadata. Make sure the playlist is public.")

            val jsonString = match.groupValues[1]
            val root = json.parseToJsonElement(jsonString).jsonObject

            val props = root["props"]?.jsonObject
                ?.get("pageProps")?.jsonObject
            val stateData = props?.get("state")?.jsonObject
                ?.get("data")?.jsonObject
                ?.get("entity")?.jsonObject
                ?: props?.get("entity")?.jsonObject
                ?: error("Spotify playlist entity missing or private")

            val playlistTitle = stateData["name"]?.jsonPrimitive?.content
                ?: stateData["title"]?.jsonPrimitive?.content
                ?: "Imported Spotify Playlist"

            val trackListJson = stateData["trackList"]?.jsonArray
                ?: stateData["tracks"]?.jsonArray
                ?: JsonArray(emptyList())

            val tracks = mutableListOf<SpotifyImportTrack>()
            for (element in trackListJson) {
                val obj = element.jsonObject
                val title = obj["title"]?.jsonPrimitive?.content
                    ?: obj["name"]?.jsonPrimitive?.content
                    ?: continue
                val subtitle = obj["subtitle"]?.jsonPrimitive?.content
                    ?: obj["artists"]?.jsonArray?.joinToString(", ") {
                        it.jsonObject["name"]?.jsonPrimitive?.content.orEmpty()
                    }
                    ?: ""
                if (title.isNotBlank()) {
                    tracks.add(SpotifyImportTrack(title = title.trim(), artist = subtitle.trim()))
                }
            }

            if (tracks.isEmpty()) {
                error("No tracks found in public Spotify playlist.")
            }

            // The embed page stops at its first 100 tracks. The web player's
            // own query, with the anonymous token the embed hands out, pages
            // through the rest; if it refuses, the 100 already read stand.
            if (tracks.size >= EMBED_TRACK_LIMIT) {
                val token = props?.get("state")?.jsonObject
                    ?.get("settings")?.jsonObject
                    ?.get("session")?.jsonObject
                    ?.get("accessToken")?.jsonPrimitive?.content
                if (token != null) {
                    runCatching { fetchRemainingTracks(playlistId, token, tracks.size) }
                        .getOrNull()
                        ?.let { tracks.addAll(it) }
                }
            }

            Pair(playlistTitle, tracks)
        }

    /** Matches being searched right now, so one track is never searched twice at once. */
    private val inFlight = ConcurrentHashMap<String, Deferred<Song?>>()

    /** Searches outlive the page that asked: a page closed mid-match still saves its answer. */
    private val matchScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /**
     * The YouTube Music song that is [track], or null if there is none.
     *
     * Kilex: answered from [SpotifyMatchCache] when it can (no network at all), and
     * otherwise searched once, with every caller asking for the same track at the
     * same time sharing that one search. The answer is saved, "no match" included.
     *
     * Strict on purpose: only a candidate [TrackMatcher] accepts as the same
     * recording is returned. The old "else take the first search result" fallback
     * is gone — it is how a live version, a remix or a cover used to play in place
     * of the original.
     */
    suspend fun matchTrack(track: SpotifyTrack, retryMissing: Boolean = false): Song? {
        when (val saved = SpotifyMatchCache.lookup(track.id)) {
            is SpotifyMatchCache.Lookup.Found -> return saved.song
            // METH: a download (the listener asked) looks again rather than trusting an old "not there".
            SpotifyMatchCache.Lookup.Missing -> if (retryMissing) SpotifyMatchCache.forget(track.id) else return null
            SpotifyMatchCache.Lookup.Unknown -> Unit
        }
        val search = inFlight.computeIfAbsent(track.id) {
            matchScope.async { searchMatch(track) }
        }
        search.invokeOnCompletion { inFlight.remove(track.id, search) }
        return search.await()
    }

    private suspend fun searchMatch(track: SpotifyTrack): Song? {
        val target = targetOf(track)
        val queries = TrackMatcher.queries(target).take(2).ifEmpty {
            listOf(listOf(track.title, track.artist).filter { it.isNotBlank() }.joinToString(" "))
        }
        var everySearchAnswered = true
        val seen = mutableListOf<Song>()
        // Kilex: YouTube Music's songs first; then its videos, where many songs only are.
        val searches = queries.map { it to SearchFilter.SONGS } + (queries.first() to SearchFilter.VIDEOS)
        for ((query, filter) in searches) {
            val rows = YtMusicRepository.search(query, filter).getOrNull()
            if (rows == null) {
                everySearchAnswered = false
                continue
            }
            val candidates = rows.mapNotNull {
                when (it) {
                    is SearchResult.Track -> it.song
                    is SearchResult.TopTrack -> it.song
                    is SearchResult.Browse -> null
                }
            }
            seen += candidates
            val match = pickMatch(candidates, if (filter == SearchFilter.VIDEOS) target.copy(isVideo = true) else target) ?: continue
            val song = match.copy(externalId = track.id)
            SpotifyMatchCache.rememberMatch(track.id, song)
            return song
        }
        // Kilex: last, a looser look — same artist, the same title inside — before "no match".
        seen.firstOrNull { looseMatch(it, target) }?.let { loose ->
            val song = loose.copy(externalId = track.id)
            SpotifyMatchCache.rememberMatch(track.id, song)
            return song
        }
        // Only a real "not there" is remembered; a failed search is just tried again.
        // METH: and only when the searches found songs at all: empty answers are a hiccup, not a verdict.
        if (everySearchAnswered && seen.isNotEmpty()) SpotifyMatchCache.rememberMissing(track.id)
        return null
    }

    internal fun targetOf(track: SpotifyTrack) = TrackMatcher.Target(
        title = track.title,
        artist = track.artist,
        durationSec = track.durationMs.takeIf { it > 0 }?.div(1000),
        album = track.album,
    )

    /**
     * The candidate that is the same recording as [target], or null.
     *
     * First [TrackMatcher.best] (title, version, artist and length all agree). Then,
     * only if nothing passed, the same check without the length veto, for releases
     * whose YouTube Music copy runs a little long or short. Versions must still
     * agree both ways, so "Song (Live)" never stands in for "Song", nor the reverse.
     *
     * A shared artist is always required. [TrackMatcher.ranked] lets a different
     * artist through when the length is identical (for catalogues that credit one
     * master differently); from Spotify, whose credits are clean, that is a cover.
     */
    /** Kilex: the artist is shared and one title holds the other ("Song" and "Song (Official Video)"). */
    fun looseMatch(candidate: Song, target: TrackMatcher.Target): Boolean {
        if (target.artist.isNotBlank() && !TrackMatcher.sharesArtist(target.artist, candidate.artist)) return false
        val wanted = TrackMatcher.parseTitle(target.title, target.artist).core
        val got = TrackMatcher.parseTitle(candidate.title, candidate.artist).core
        return wanted.length >= 2 && got.length >= 2 && (got.contains(wanted) || wanted.contains(got))
    }

    internal fun pickMatch(candidates: List<Song>, target: TrackMatcher.Target): Song? =
        TrackMatcher.ranked(candidates, target)
            .firstOrNull { target.artist.isBlank() || TrackMatcher.sharesArtist(target.artist, it.artist) }
            ?: TrackMatcher.bestOfficialAudioForVideo(candidates, target)

    /** Tracks the embed page lists before it cuts off. */
    private const val EMBED_TRACK_LIMIT = 100
    private const val PAGE_SIZE = 100
    private const val PATHFINDER_URL = "https://api-partner.spotify.com/pathfinder/v1/query"
    private const val FETCH_PLAYLIST_HASH = "19ff1327c29e99c208c86d7a9d8f1929cfdf3d3202a0ff4253c821f1901aa94d"

    /** Tracks from [start] to the end of the playlist, a page at a time. */
    private fun fetchRemainingTracks(
        playlistId: String,
        token: String,
        start: Int,
    ): List<SpotifyImportTrack> {
        val out = mutableListOf<SpotifyImportTrack>()
        var offset = start
        while (true) {
            val variables = """{"uri":"spotify:playlist:$playlistId","offset":$offset,"limit":$PAGE_SIZE,"enableWatchFeedEntrypoint":false}"""
            val extensions = """{"persistedQuery":{"version":1,"sha256Hash":"$FETCH_PLAYLIST_HASH"}}"""
            val url = PATHFINDER_URL.toHttpUrl().newBuilder()
                .addQueryParameter("operationName", "fetchPlaylist")
                .addQueryParameter("variables", variables)
                .addQueryParameter("extensions", extensions)
                .build()
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", USER_AGENT)
                .header("Authorization", "Bearer $token")
                .header("App-platform", "WebPlayer")
                .header("Accept", "application/json")
                .build()
            val body = Http.client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) error("HTTP ${response.code}")
                response.body?.string().orEmpty()
            }
            val content = json.parseToJsonElement(body).jsonObject["data"]?.jsonObject
                ?.get("playlistV2")?.jsonObject?.get("content")?.jsonObject
                ?: break
            val items = content["items"]?.jsonArray ?: break
            for (item in items) {
                val data = item.jsonObject["itemV2"]?.jsonObject?.get("data")?.jsonObject ?: continue
                val title = data["name"]?.jsonPrimitive?.content?.trim().orEmpty()
                if (title.isEmpty()) continue
                val artist = data["artists"]?.jsonObject?.get("items")?.jsonArray
                    ?.mapNotNull { it.jsonObject["profile"]?.jsonObject?.get("name")?.jsonPrimitive?.content }
                    ?.joinToString(", ")
                    .orEmpty()
                out.add(SpotifyImportTrack(title = title, artist = artist))
            }
            val total = content["totalCount"]?.jsonPrimitive?.content?.toIntOrNull() ?: break
            offset += items.size
            if (items.isEmpty() || offset >= total) break
        }
        return out
    }

    /**
     * Resolves a list of Spotify tracks to full Song objects using Innertube search.
     * Optionally filters or prioritizes matches by specified [language].
     * Reports real-time progress via [onProgress].
     */
    suspend fun resolveToSongs(
        tracks: List<SpotifyImportTrack>,
        language: String? = null,
        onProgress: (completed: Int, total: Int) -> Unit,
    ): Pair<List<Song>, List<SpotifyImportTrack>> = coroutineScope {
        val total = tracks.size
        val completedCount = AtomicInteger(0)
        val semaphore = Semaphore(4) // Bounded concurrency for search queries

        val cleanLang = language?.trim()?.takeIf {
            !it.equals("No Preference", ignoreCase = true) &&
            !it.equals("Multilingual", ignoreCase = true) &&
            it.isNotBlank()
        }

        val knownLanguages = listOf(
            "Tamil", "Telugu", "Kannada", "Malayalam", "Hindi",
            "English", "Punjabi", "Marathi", "Bengali", "Bhojpuri", "Gujarati"
        )

        val deferredResults = tracks.map { track ->
            async(Dispatchers.IO) {
                semaphore.withPermit {
                    val query = if (cleanLang != null) {
                        "${track.title} ${track.artist} $cleanLang".trim()
                    } else {
                        "${track.title} ${track.artist}".trim()
                    }

                    val searchResult = YtMusicRepository.search(query, SearchFilter.SONGS).getOrNull()
                    val candidates = searchResult?.filterIsInstance<SearchResult.Track>()?.map { it.song }.orEmpty()

                    val target = TrackMatcher.Target(
                        title = track.title,
                        artist = track.artist,
                    )
                    val bestMatch = TrackMatcher.best(candidates, target) ?: candidates.firstOrNull()

                    val matchedSong = if (cleanLang != null && candidates.isNotEmpty()) {
                        val conflictingLangs = knownLanguages.filter { !it.equals(cleanLang, ignoreCase = true) }
                        val nonConflictingCandidates = candidates.filter { candidate ->
                            val meta = "${candidate.title} ${candidate.artist} ${candidate.albumName.orEmpty()}".lowercase()
                            !conflictingLangs.any {
                                meta.contains("(${it.lowercase()})") ||
                                meta.contains("${it.lowercase()} version") ||
                                meta.contains("${it.lowercase()} song")
                            }
                        }
                        TrackMatcher.best(nonConflictingCandidates, target)
                            ?: nonConflictingCandidates.firstOrNull()
                            ?: bestMatch
                    } else {
                        bestMatch
                    }

                    val done = completedCount.incrementAndGet()
                    onProgress(done, total)

                    if (matchedSong != null) {
                        Pair(matchedSong, null)
                    } else {
                        Pair(null, track)
                    }
                }
            }
        }

        val results = deferredResults.awaitAll()
        val songs = results.mapNotNull { it.first }
        val unmatched = results.mapNotNull { it.second }

        Pair(songs, unmatched)
    }
}
