package app.kilex.extension.spotify

import app.myspoti.api.best
import app.myspoti.spotify.at
import app.myspoti.spotify.list
import app.myspoti.spotify.long
import app.myspoti.spotify.entity
import app.myspoti.spotify.episode
import app.myspoti.spotify.page
import app.myspoti.spotify.str
import app.myspoti.spotify.vars
import com.meth.music.data.Http
import com.meth.music.data.TrackLog
import com.meth.music.data.spotify.SpotifyLibrary
import com.meth.music.extension.ExtSong
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.Request

/**
 * METH: Spotify's podcasts for Kilex. A show's episodes come from the Web Player's own query, and
 * an episode's audio is the publisher's own file (clear MP3 or M4A), which Spotify's soundfinder
 * hands out. Spotify-only shows have no such file (their only copy is DRM-locked), so they have
 * no audio here.
 *
 * Adapted from Myspoti / Orpheon's `SpotifyPodcasts` (GPL-3.0, kota-zo).
 */
internal object SpotifyPodcasts {

    private const val TAG = "KilexSpotify"
    private const val COVER_PX = 300
    private const val SOUNDFINDER = "https://spclient.wg.spotify.com/soundfinder/v1/unauth/episode/"
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    /** One slice of [showUri]'s episodes, newest first, and where the next slice starts. */
    suspend fun episodes(showUri: String, offset: Int, limit: Int): Pair<List<ExtSong>, Int?> {
        val node = SpotifyGql.query(
            "queryPodcastEpisodes",
            vars("uri" to showUri, "offset" to offset, "limit" to limit, "includeEpisodeContentRatingsV2" to true),
        ).entity("data.podcastUnionV2", "queryPodcastEpisodes").at("episodesV2")
        val found = page(node, offset) { episode(it.at("entity.data")) }
        val songs = found.items.filter { it.playable }.map { e ->
            ExtSong(
                id = e.uri,
                title = e.name,
                artist = e.show?.name.orEmpty(),
                durationMs = e.durationMs.toInt(),
                imageUrl = e.images.best(COVER_PX)?.url ?: e.show?.images?.best(COVER_PX)?.url,
            )
        }
        return songs to found.nextOffset
    }

    /** Spotify's id for the listener's "Your Episodes" collection in the library list. */
    fun isSaved(cardId: String): Boolean = cardId.endsWith("your-episodes")

    /**
     * One slice of the listener's saved episodes ("Your Episodes"), newest saved first, with each
     * episode's own art and its show's name, as Spotify's own page shows them.
     */
    suspend fun saved(offset: Int, limit: Int): Pair<List<ExtSong>, Int?> {
        val root = SpotifyEdits.getJson("https://api.spotify.com/v1/me/episodes?limit=$limit&offset=$offset", "saved episodes")
            ?: throw IllegalStateException("Spotify did not send your episodes")
        val items = root.list("items")
        val songs = items.mapNotNull { item ->
            val e = item.at("episode") ?: return@mapNotNull null
            val uri = e.str("uri") ?: return@mapNotNull null
            if (e.at("is_playable").let { it != null && it.toString() == "false" }) return@mapNotNull null
            ExtSong(
                id = uri,
                title = e.str("name").orEmpty(),
                artist = e.str("show.name").orEmpty(),
                durationMs = e.long("duration_ms")?.toInt() ?: 0,
                imageUrl = webImage(e.list("images")) ?: webImage(e.list("show.images")),
            )
        }
        val next = (offset + items.size).takeIf { items.isNotEmpty() && root.str("next") != null }
        return songs to next
    }

    /** The Web API's image closest to [COVER_PX] wide. */
    private fun webImage(images: List<kotlinx.serialization.json.JsonElement>): String? =
        images.minByOrNull { kotlin.math.abs((it.long("width") ?: COVER_PX.toLong()) - COVER_PX) }?.str("url")

    /** The publisher's file for [episodeUri], or null when Spotify has none to give. */
    suspend fun audioUrl(episodeUri: String): String? = withContext(Dispatchers.IO) {
        val id = episodeUri.substringAfterLast(':')
        val headers = runCatching { SpotifyLibrary.authHeaders() }.getOrDefault(emptyMap())
        val request = Request.Builder().url("$SOUNDFINDER$id/com.widevine.alpha")
            .apply { headers.forEach { (key, value) -> header(key, value) } }
            .build()
        runCatching {
            Http.client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@use null
                val answer = json.parseToJsonElement(response.body?.string().orEmpty())
                val passthrough = answer.str("passthrough")?.uppercase().orEmpty()
                answer.str("passthroughUrl")?.takeIf { it.isNotBlank() && passthrough != "NONE" }
            }
        }.onFailure { TrackLog.w(TAG, "episode audio: ${it.message}") }.getOrNull()
    }
}
