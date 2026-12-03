package app.kilex.extension.spotify

import app.myspoti.api.TimeRange
import app.myspoti.api.best
import app.myspoti.spotify.album
import app.myspoti.spotify.artist
import app.myspoti.spotify.at
import app.myspoti.spotify.bool
import app.myspoti.spotify.card
import app.myspoti.spotify.entity
import app.myspoti.spotify.gqlName
import app.myspoti.spotify.images
import app.myspoti.spotify.int
import app.myspoti.spotify.list
import app.myspoti.spotify.long
import app.myspoti.spotify.release
import app.myspoti.spotify.str
import app.myspoti.spotify.topContent
import app.myspoti.spotify.track
import app.myspoti.spotify.vars
import com.meth.music.data.TrackLog
import com.meth.music.extension.CardKind
import com.meth.music.extension.ExtArtist
import com.meth.music.extension.ExtCard
import com.meth.music.extension.ExtProfile
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap

/**
 * METH: Spotify's artists and people, as the Kilex (Myspoti) app shows them: the artist page's
 * verified badge, monthly listeners, "Your #N artist" rank, latest release and discography; songs'
 * play counts; profiles (followers, following, public playlists) with follow and block; and the
 * service's own radio and share links. Ported from Myspoti's SpotifyUsers and TopStats (GPL-3.0).
 */
internal object SpotifyPeople {
    private const val SPCLIENT = "https://spclient.wg.spotify.com"
    private const val TOP_LIMIT = 50
    private const val TOP_TTL_MS = 30 * 60_000L
    private const val PLAYS_TTL_MS = 6 * 60 * 60_000L
    private const val CARD_PX = 300
    private const val DISCOGRAPHY_PAGE = 50
    private const val DISCOGRAPHY_MAX = 150
    /** The page doesn't wait longer for the whole list: the overview's few releases show instead. */
    private const val DISCOGRAPHY_WAIT_MS = 8_000L
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    private fun uri(kind: String, id: String) = if (id.startsWith("spotify:")) id else "spotify:$kind:$id"
    private fun idOf(uri: String) = uri.substringAfterLast(':')

    // ---- Artists ----

    suspend fun artist(id: String): ExtArtist? = coroutineScope {
        val artistUri = uri("artist", id)
        val overview = async {
            SpotifyGql.query("queryArtistOverview", vars("uri" to artistUri, "locale" to "", "preReleaseV2" to false))
                .entity("data.artistUnion", "queryArtistOverview")
        }
        val rank = async { runCatching { rankOf(artistUri) }.getOrNull() }
        val following = async { runCatching { inCollection("artist", listOf(artistUri)).firstOrNull() == true }.getOrDefault(false) }
        // METH: the whole discography, newest first (the overview holds only a few of each).
        val everything = async {
            runCatching { kotlinx.coroutines.withTimeoutOrNull(DISCOGRAPHY_WAIT_MS) { discography(artistUri) } }
                .onFailure { TrackLog.w(SpotifyEdits.TAG, "Spotify discography $id: ${it.message}") }
                .getOrNull()
        }
        val a = runCatching { overview.await() }
            .onFailure { TrackLog.w(SpotifyEdits.TAG, "Spotify artist $id: ${it.message}") }
            .getOrNull() ?: return@coroutineScope null
        val base = artist(a) ?: return@coroutineScope null
        val tops = a.list("discography.topTracks.items").mapNotNull { row ->
            track(row.at("track"), row.str("uid"))?.let { it to (row.long("track.playcount") ?: -1L) }
        }
        fun releases(path: String) = a.list("$path.items").mapNotNull(::release).map(SpotifyRows::releaseCard)
        val all = everything.await().orEmpty()
        fun ofKind(path: String, vararg kinds: String): List<ExtCard> =
            all.filter { it.type.uppercase() in kinds }.map(SpotifyRows::releaseCard).takeIf { it.isNotEmpty() } ?: releases(path)
        val (place, window) = rank.await() ?: (null to null)
        ExtArtist(
            id = artistUri,
            name = base.name,
            imageUrl = images(a.list("headerImage.data.sources")).best(1200)?.url ?: base.images.best(CARD_PX * 2)?.url,
            verified = base.verified || a.bool("onPlatformReputationTrait.verification.isVerified") == true,
            monthlyListeners = base.monthlyListeners,
            followers = base.followers,
            about = a.str("profile.biography.text")?.let(::plainText)?.takeIf { it.isNotBlank() },
            topSongs = tops.map { SpotifyRows.song(it.first) },
            plays = tops.map { it.second },
            latest = album(a.at("discography.latest"))?.let(SpotifyRows::releaseCard),
            albums = ofKind("discography.albums", "ALBUM"),
            singles = ofKind("discography.singles", "SINGLE", "EP"),
            compilations = ofKind("discography.compilations", "COMPILATION"),
            appearsOn = releases("relatedContent.appearsOn"),
            related = a.list("relatedContent.relatedArtists.items").mapNotNull(::artist).map(SpotifyRows::artistCard),
            rank = place,
            rankWindow = window,
            following = following.await(),
        )
    }

    /** METH: every release of the artist, newest first, in pages of [DISCOGRAPHY_PAGE], up to [DISCOGRAPHY_MAX]. */
    private suspend fun discography(artistUri: String): List<app.myspoti.api.Album> {
        val out = mutableListOf<app.myspoti.api.Album>()
        var offset = 0
        while (offset < DISCOGRAPHY_MAX) {
            val items = SpotifyGql.query(
                "queryArtistDiscographyAll",
                vars("uri" to artistUri, "offset" to offset, "limit" to DISCOGRAPHY_PAGE, "order" to "DATE_DESC"),
            ).entity("data.artistUnion", "queryArtistDiscographyAll").list("discography.all.items")
            out += items.mapNotNull(::release)
            if (items.size < DISCOGRAPHY_PAGE) break
            offset += DISCOGRAPHY_PAGE
        }
        return out.distinctBy { it.uri }
    }

    private val topLock = Mutex()
    private val tops = ConcurrentHashMap<TimeRange, Pair<Long, List<String>>>()

    /** The account's top artists over [range], best first, kept for half an hour. */
    private suspend fun topArtists(range: TimeRange): List<String> = topLock.withLock {
        val now = System.currentTimeMillis()
        tops[range]?.takeIf { now - it.first < TOP_TTL_MS }?.second ?: run {
            val input = mapOf("offset" to 0, "limit" to TOP_LIMIT, "sortBy" to "AFFINITY", "timeRange" to range.gqlName)
            val profile = SpotifyGql.query(
                "userTopContent",
                vars("includeTopArtists" to true, "topArtistsInput" to input, "includeTopTracks" to false, "topTracksInput" to input),
            ).at("data.me.profile")
            topContent(profile).artists.map { it.uri }.also { tops[range] = now to it }
        }
    }

    /**
     * Where the artist ranks in the account's top artists, as Kilex's badge says it: the shortest
     * window that has it in its top 10, otherwise its best rank in any window. Window 0 is about
     * the past 4 weeks, 1 the past 6 months, 2 about a year.
     */
    private suspend fun rankOf(artistUri: String): Pair<Int, Int>? = coroutineScope {
        val ranked = TimeRange.entries.map { r -> async { r to runCatching { topArtists(r) }.getOrDefault(emptyList()) } }.awaitAll()
        val ranks = ranked.mapNotNull { (r, list) -> list.indexOf(artistUri).takeIf { it >= 0 }?.let { (it + 1) to r.ordinal } }
        ranks.firstOrNull { it.first <= 10 } ?: ranks.minByOrNull { it.first }
    }

    // ---- Play counts ----

    private val plays = ConcurrentHashMap<String, Pair<Long, Long>>()

    /** Each song's play count (getTrack's playcount), kept for six hours; -1 where Spotify doesn't say. */
    suspend fun plays(songIds: List<String>): List<Long> = coroutineScope {
        val now = System.currentTimeMillis()
        songIds.map { id ->
            async {
                plays[id]?.takeIf { now - it.first < PLAYS_TTL_MS }?.second ?: runCatching {
                    SpotifyGql.query("getTrack", vars("uri" to uri("track", id), "includeVideoAssociationItems" to false))
                        .long("data.trackUnion.playcount")
                }.getOrNull()?.also { plays[id] = now to it } ?: -1L
            }
        }.awaitAll()
    }

    /** Remembers counts that came with a page (an artist's popular songs), so the next ask is free. */
    fun remember(songIds: List<String>, counts: List<Long>) {
        val now = System.currentTimeMillis()
        songIds.zip(counts).forEach { (id, n) -> if (n >= 0) plays[id] = now to n }
    }

    // ---- People ----

    suspend fun profile(userId: String?): ExtProfile? = coroutineScope {
        val me = SpotifyEdits.account() ?: return@coroutineScope null
        val id = userId?.let(::idOf) ?: me
        val mine = id.equals(me, ignoreCase = true)
        val p = SpotifyGql.getJson("$SPCLIENT/user-profile-view/v3/profile/${enc(id)}?playlist_limit=50&artist_limit=10&episode_limit=10&market=from_token")
            ?: return@coroutineScope null
        val followed = if (mine) null else async { runCatching { isFollowing(id) }.getOrDefault(false) }
        val blocked = if (mine) null else async { runCatching { isBlocked(me, id) }.getOrDefault(false) }
        val top = if (mine) async { runCatching { myTop() }.getOrNull() } else null
        val playlists = p.list("public_playlists").mapNotNull { pl ->
            val uri = pl.str("uri") ?: return@mapNotNull null
            ExtCard(idOf(uri), CardKind.PLAYLIST, pl.str("name").orEmpty(), pl.str("owner_name").orEmpty(), pl.str("image_url"))
        }
        val topContent = top?.await()
        ExtProfile(
            id = "spotify:user:$id",
            name = p.str("name") ?: id,
            imageUrl = p.str("image_url"),
            followers = p.int("followers_count"),
            following = p.int("following_count"),
            playlists = playlists,
            topArtists = topContent?.artists.orEmpty().map(SpotifyRows::artistCard),
            topSongs = topContent?.tracks.orEmpty().map(SpotifyRows::song),
            me = mine,
            followed = followed?.await() ?: false,
            blocked = blocked?.await() ?: false,
        )
    }

    private suspend fun myTop() = SpotifyGql.query(
        "userTopContent",
        vars(
            "includeTopArtists" to true,
            "topArtistsInput" to mapOf("offset" to 0, "limit" to 20, "sortBy" to "AFFINITY", "timeRange" to TimeRange.SHORT_TERM.gqlName),
            "includeTopTracks" to true,
            "topTracksInput" to mapOf("offset" to 0, "limit" to 20, "sortBy" to "AFFINITY", "timeRange" to TimeRange.SHORT_TERM.gqlName),
        ),
    ).at("data.me.profile").let(::topContent)

    suspend fun people(userId: String, followers: Boolean): List<ExtCard> {
        val kind = if (followers) "followers" else "following"
        val r = SpotifyGql.getJson("$SPCLIENT/user-profile-view/v3/profile/${enc(idOf(userId))}/$kind?market=from_token") ?: return emptyList()
        return r.list("profiles").mapNotNull { f ->
            val uri = f.str("uri") ?: return@mapNotNull null
            // An artist someone follows is a "profile" here too; it opens as the artist it is.
            val cardKind = if (uri.startsWith("spotify:artist:")) CardKind.ARTIST else CardKind.PROFILE
            ExtCard(uri, cardKind, f.str("name") ?: idOf(uri), "", f.str("image_url"))
        }.distinctBy { it.id }
    }

    suspend fun searchPeople(query: String, limit: Int): List<ExtCard> {
        val r = SpotifyGql.query(
            "searchUsers",
            vars(
                "searchTerm" to query, "offset" to 0, "limit" to limit, "numberOfTopResults" to limit,
                "includeAudiobooks" to true, "includeAuthors" to true, "includePreReleases" to false,
                "includeAlbumPreReleases" to false, "includeEpisodeContentRatingsV2" to true,
            ),
        )
        return r.list("data.searchV2.users.items").mapNotNull { card(it) }.map { c ->
            ExtCard(c.uri, CardKind.PROFILE, c.title, "", c.images.best(CARD_PX)?.url)
        }
    }

    private suspend fun isFollowing(id: String): Boolean {
        val r = SpotifyGql.query("isFollowingUsers", vars("uris" to listOf("spotify:user:$id")))
        return r.list("data.users").firstOrNull()?.bool("following") ?: false
    }

    suspend fun follow(card: ExtCard, follow: Boolean): Boolean = runCatching {
        when (card.kind) {
            CardKind.ARTIST -> SpotifyEdits.save(uri("artist", card.id), follow)
            CardKind.PROFILE -> {
                SpotifyGql.query(if (follow) "followUsers" else "unfollowUsers", vars("usernames" to listOf(idOf(card.id))))
                true
            }
            else -> false
        }
    }.onFailure { TrackLog.w(SpotifyEdits.TAG, "Spotify follow: ${it.message}") }.getOrDefault(false)

    private fun blockUrl(me: String, id: String) = "$SPCLIENT/socialgraph/v4/${enc(me)}/is-blocking/${enc(id)}"

    /** The social graph answers a protobuf `{ bool contains = 1 }`: `08 01` is true, an empty body false. */
    private suspend fun isBlocked(me: String, id: String): Boolean {
        val body = SpotifyEdits.send("GET", blockUrl(me, id), null, "Spotify block state") ?: return false
        return body.length >= 2 && body[0] == '\u0008' && body[1] == '\u0001'
    }

    suspend fun block(userId: String, blocked: Boolean): Boolean {
        val me = SpotifyEdits.account() ?: return false
        return SpotifyEdits.send(if (blocked) "POST" else "DELETE", blockUrl(me, idOf(userId)), null, "Spotify block") != null
    }

    // ---- Radio and links ----

    /** Spotify's radio of a song or an artist: the station playlist, to open. */
    suspend fun radioCard(kind: CardKind, id: String, title: String): ExtCard? {
        val seed = if (kind == CardKind.ARTIST) uri("artist", id) else uri("track", id)
        val station = SpotifyGql.getJson("$SPCLIENT/inspiredby-mix/v2/seed_to_playlist/$seed?response-format=json")
            ?.list("mediaItems")?.firstOrNull()?.str("uri") ?: return null
        return ExtCard(idOf(station), CardKind.PLAYLIST, "$title Radio", "Spotify")
    }

    fun link(kind: CardKind, id: String): String? {
        val path = when (kind) {
            CardKind.SONG -> "track"
            CardKind.ALBUM -> "album"
            CardKind.ARTIST -> "artist"
            CardKind.PLAYLIST -> if (id == SpotifyRows.LIKED_ID) return null else "playlist"
            CardKind.SHOW -> "show"
            CardKind.PROFILE -> "user"
        }
        return "https://open.spotify.com/$path/${idOf(id)}"
    }

    // ---- Helpers ----

    /** Whether each uri is in the account's [set] collection ("artist": followed artists). */
    private suspend fun inCollection(set: String, uris: List<String>): List<Boolean> {
        val me = SpotifyEdits.account() ?: return emptyList()
        val body = buildString {
            append("{\"username\":\"").append(me).append("\",\"set\":\"").append(set).append("\",\"items\":[")
            uris.forEachIndexed { i, u -> if (i > 0) append(','); append("{\"uri\":\"").append(u).append("\"}") }
            append("]}")
        }
        val text = SpotifyEdits.send("POST", "$SPCLIENT/collection/v2/contains?market=from_token", body, "Spotify follows") ?: return emptyList()
        val found: JsonElement = json.parseToJsonElement(text)
        return found.list("found").map { it.toString().trim('"') == "true" }
    }

    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8").replace("+", "%20")

    private fun plainText(html: String) = html.replace(Regex("<[^>]+>"), "")
        .replace("&amp;", "&").replace("&quot;", "\"").replace("&#39;", "'").replace("&lt;", "<").replace("&gt;", ">").trim()
}
