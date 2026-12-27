package app.kilex.extension.spotify

import com.meth.music.data.canvas.SpotifyToken
import com.meth.music.data.spotify.SpotifyLibrary
import com.meth.music.data.spotify.SpotifyTrack
import com.meth.music.extension.CardKind
import com.meth.music.extension.ExtCard
import com.meth.music.extension.ExtMood
import com.meth.music.extension.ExtSearch
import com.meth.music.extension.SearchKind
import app.myspoti.api.best
import app.myspoti.spotify.list
import app.myspoti.spotify.str
import app.myspoti.api.MediaKind
import app.myspoti.api.RecentEntry
import com.meth.music.extension.ExtPage
import com.meth.music.extension.ExtRow
import com.meth.music.extension.ExtSong
import com.meth.music.extension.ExtensionFeature
import com.meth.music.extension.ExtensionInfo
import com.meth.music.extension.ExtensionService
import com.meth.music.extension.ExtensionStatus
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.serialization.json.add
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject

/**
 * Kilex Music's Spotify extension: what it answers when the app asks. The app loads it from
 * spotify.kxt (Settings → Extensions) and creates it with this no-argument constructor.
 *
 * It signs in to nothing itself: it uses the Spotify account already connected in METH's
 * own Settings → Accounts, through METH's Spotify reader ([SpotifyLibrary]: playlists,
 * their songs, Liked Songs) and Myspoti's (Home, albums, single songs).
 */
class SpotifyExtension : ExtensionService {

    override suspend fun info() = ExtensionInfo(
        id = EXTENSION_ID,
        name = "Spotify",
        version = BuildConfig.VERSION_NAME,
        features = setOf(
            ExtensionFeature.HOME, ExtensionFeature.LIBRARY, ExtensionFeature.PAGES,
            ExtensionFeature.MOODS, ExtensionFeature.SEARCH,
            ExtensionFeature.EDIT, ExtensionFeature.RADIO, ExtensionFeature.LISTENS, ExtensionFeature.AUDIO,
        ),
    )

    override suspend fun status() =
        if (SpotifyToken.hasCookie()) ExtensionStatus(connected = true)
        else ExtensionStatus(connected = false, hint = "Sign in to Spotify in Settings → Accounts")

    override suspend fun home(): List<ExtRow> {
        if (!SpotifyToken.hasCookie()) return emptyList()
        val feed = SpotifyGql.home.feed("", ITEMS_PER_ROW)
        return SpotifyRows.rows(feed, shortcutsTitle = "Jump back in", likedTitle = LIKED_SONGS)
    }

    override suspend fun library(): List<ExtCard> {
        if (!SpotifyToken.hasCookie()) return emptyList()
        val playlists = SpotifyLibrary.playlists()
        // Which ones the account made, by its username, not by guessing from names.
        val me = SpotifyEdits.account()
        // METH: saved albums and followed artists too, so the Library's chips work for Spotify.
        // Either can fail on its own without losing the playlists.
        val saved = coroutineScope {
            (
                listOf(false, true).map { artists -> async { runCatching { SpotifyLibrary.saved(artists) }.getOrDefault(emptyList()) } } +
                    // METH: and the podcasts followed, for the Library's Podcasts chip.
                    async { runCatching { SpotifyLibrary.savedShows() }.getOrDefault(emptyList()) }
                ).awaitAll().flatten()
        }
        val savedCards = saved.map { item ->
            ExtCard(
                id = item.uri,
                kind = when {
                    item.isShow -> CardKind.SHOW
                    item.isArtist -> CardKind.ARTIST
                    else -> CardKind.ALBUM
                },
                title = item.name,
                subtitle = item.subtitle,
                imageUrl = item.imageUrl,
            )
        }
        return playlists.map { playlist ->
            ExtCard(
                id = playlist.id,
                // METH: "Your Episodes" opens as a show, so its episodes play in METH.
                kind = if (SpotifyPodcasts.isSaved(playlist.id)) CardKind.SHOW else CardKind.PLAYLIST,
                title = if (playlist.id == SpotifyLibrary.LIKED_ID) LIKED_SONGS else playlist.name,
                subtitle = playlist.owner.orEmpty(),
                imageUrl = playlist.imageUrl,
                mine = me != null && playlist.id != SpotifyLibrary.LIKED_ID && playlist.ownerId.equals(me, ignoreCase = true),
            )
        } + savedCards
    }

    override suspend fun page(card: ExtCard, cursor: String?): ExtPage? = when (card.kind) {
        CardKind.PLAYLIST -> if (SpotifyPodcasts.isSaved(card.id)) savedEpisodesPage(card, cursor) else playlistPage(card, cursor)
        CardKind.ALBUM -> albumPage(card, cursor)
        CardKind.SHOW -> if (SpotifyPodcasts.isSaved(card.id)) savedEpisodesPage(card, cursor) else showPage(card, cursor)
        else -> null
    }

    /** METH: a podcast's episodes, newest first, a slice at a time. */
    private suspend fun showPage(card: ExtCard, cursor: String?): ExtPage {
        val (episodes, next) = SpotifyPodcasts.episodes(card.id, cursor?.toIntOrNull() ?: 0, EPISODES_PER_SLICE)
        return ExtPage(title = card.title, subtitle = card.subtitle, imageUrl = card.imageUrl, songs = episodes, next = next?.toString())
    }

    /** METH: "Your Episodes", a slice at a time, each episode with its own art and show. */
    private suspend fun savedEpisodesPage(card: ExtCard, cursor: String?): ExtPage {
        val (episodes, next) = SpotifyPodcasts.saved(cursor?.toIntOrNull() ?: 0, EPISODES_PER_SLICE)
        return ExtPage(title = card.title, subtitle = card.subtitle, imageUrl = card.imageUrl, songs = episodes, next = next?.toString())
    }

    override suspend fun audioUrl(songId: String): String? =
        if (songId.startsWith("spotify:episode:")) SpotifyPodcasts.audioUrl(songId) else null

    /**
     * A playlist in slices of [SONGS_PER_SLICE], so a long one (Liked Songs can hold thousands)
     * starts drawing before it has all come. The whole list is read once, on the first slice,
     * and the rest come from memory.
     */
    private suspend fun playlistPage(card: ExtCard, cursor: String?): ExtPage {
        val from = cursor?.toIntOrNull() ?: 0
        if (from == 0) {
            // The first page is answered the moment Spotify sends it; the rest keeps loading behind
            // it, so even a playlist never opened before starts drawing at once.
            val firstPage = kotlinx.coroutines.CompletableDeferred<List<ExtSong>>()
            val whole = loadScope.async {
                SpotifyLibrary.tracks(card.id) { running -> if (!firstPage.isCompleted) firstPage.complete(running.map(::song)) }
                    .map(::song).also { firstPage.complete(it) }
            }
            whole.invokeOnCompletion { failure -> if (failure != null) firstPage.completeExceptionally(failure) }
            loading = card.id to whole
            val first = firstPage.await()
            val done = whole.isCompleted && !whole.isCancelled
            val all = if (done) whole.await() else first
            return ExtPage(
                title = card.title,
                subtitle = card.subtitle,
                imageUrl = runCatching { SpotifyLibrary.cover(card.id) }.getOrNull() ?: card.imageUrl,
                songs = all,
                next = if (done) null else all.size.toString(),
            )
        }
        val all = loading?.takeIf { it.first == card.id }?.second?.await()
            ?: SpotifyLibrary.tracks(card.id).map(::song)
        val until = minOf(from + SONGS_PER_SLICE, all.size)
        return ExtPage(
            title = card.title,
            subtitle = card.subtitle,
            imageUrl = if (from == 0) runCatching { SpotifyLibrary.cover(card.id) }.getOrNull() ?: card.imageUrl else card.imageUrl,
            songs = all.subList(from.coerceAtMost(until), until),
            next = until.takeIf { it < all.size }?.toString(),
        )
    }

    /** The playlist being handed over in slices, still loading after its first page. */
    @Volatile private var loading: Pair<String, kotlinx.coroutines.Deferred<List<ExtSong>>>? = null
    private val loadScope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.IO)

    // ---- Kilex: changing the account, the way Spotify's own apps send it (SpotifyEdits) ----

    override suspend fun like(songIds: List<String>, liked: Boolean): Boolean =
        SpotifyToken.hasCookie() && SpotifyEdits.like(songIds, liked)

    override suspend fun liked(songIds: List<String>): List<Boolean> {
        if (!SpotifyToken.hasCookie() || songIds.isEmpty()) return emptyList()
        return SpotifyEdits.liked(songIds).orEmpty()
    }

    override suspend fun likedSongIds(): List<String>? =
        if (SpotifyToken.hasCookie()) SpotifyEdits.likedIds() else null

    override suspend fun save(card: ExtCard, saved: Boolean): Boolean {
        val uri = when {
            card.id.startsWith("spotify:") -> card.id
            card.kind == CardKind.ALBUM -> SpotifyRows.ALBUM_PREFIX + card.id
            card.kind == CardKind.ARTIST -> "spotify:artist:" + card.id
            else -> "spotify:playlist:" + card.id
        }
        return SpotifyToken.hasCookie() && SpotifyEdits.save(uri, saved)
    }

    override suspend fun addToPlaylist(playlistId: String, songIds: List<String>): Boolean =
        SpotifyToken.hasCookie() && SpotifyEdits.addToPlaylist(playlistId, songIds)

    override suspend fun removeFromPlaylist(playlistId: String, songIds: List<String>): Boolean =
        SpotifyToken.hasCookie() && SpotifyEdits.removeFromPlaylist(playlistId, songIds)

    override suspend fun renamePlaylist(playlistId: String, name: String): Boolean =
        SpotifyToken.hasCookie() && SpotifyEdits.rename(playlistId, name)

    override suspend fun setPlaylistCover(playlistId: String, jpegBase64: String): Boolean =
        SpotifyToken.hasCookie() && SpotifyEdits.cover(playlistId, jpegBase64)

    override suspend fun createPlaylist(name: String, songIds: List<String>): ExtCard? {
        if (!SpotifyToken.hasCookie()) return null
        val id = SpotifyEdits.create(name, songIds) ?: return null
        return ExtCard(id = id, kind = CardKind.PLAYLIST, title = name.trim(), mine = true)
    }

    override suspend fun deletePlaylist(playlistId: String): Boolean =
        SpotifyToken.hasCookie() && SpotifyEdits.delete(playlistId)

    override suspend fun invite(kind: com.meth.music.extension.InviteKind, name: String): String? {
        if (!SpotifyToken.hasCookie()) return null
        return when (kind) {
            com.meth.music.extension.InviteKind.SHARED_PLAYLIST -> SpotifyEdits.sharedPlaylistInvite(name)
            com.meth.music.extension.InviteKind.BLEND -> SpotifyEdits.blendInvite()
            com.meth.music.extension.InviteKind.EXISTING_PLAYLIST -> SpotifyEdits.playlistInvite(name)
        }
    }

    /**
     * Spotify's own radio for a song, as Spotify's apps ask for it (and Melo and Myspoti): the
     * song's station playlist, then its songs. Each failure is logged, so a radio that falls back
     * to YouTube Music says why.
     */
    override suspend fun playlistSuggestions(playlistId: String, skipIds: List<String>, limit: Int): List<ExtSong> {
        if (!SpotifyToken.hasCookie()) return emptyList()
        // METH: a long skip list (a big playlist) sometimes gets nothing back; the newest
        // few hundred are asked again, which Spotify answers.
        return SpotifyEdits.suggestions(playlistId, skipIds, limit).ifEmpty {
            if (skipIds.size > SUGGEST_SKIP_MAX) SpotifyEdits.suggestions(playlistId, skipIds.takeLast(SUGGEST_SKIP_MAX), limit) else emptyList()
        }
    }

    override suspend fun playlistFaces(playlistId: String): List<String> {
        if (!SpotifyToken.hasCookie()) return emptyList()
        return SpotifyEdits.faces(playlistId)
    }

    override suspend fun radio(songId: String): List<ExtSong> {
        if (!SpotifyToken.hasCookie()) return emptyList()
        val station = SpotifyGql.getJson("https://spclient.wg.spotify.com/inspiredby-mix/v2/seed_to_playlist/" + SpotifyRows.TRACK_PREFIX + songId + "?response-format=json")
            ?.jsonObject?.get("mediaItems")?.jsonArray?.firstOrNull()
            ?.jsonObject?.get("uri")?.jsonPrimitive?.contentOrNull
        if (station == null) {
            com.meth.music.data.TrackLog.w(SpotifyEdits.TAG, "Spotify radio: Spotify gave no station for $songId")
            return emptyList()
        }
        val id = station.substringAfterLast(':')
        val songs = runCatching { SpotifyLibrary.tracks(id).map(::song) }
            .onFailure { com.meth.music.data.TrackLog.w(SpotifyEdits.TAG, "Spotify radio: station $id didn't load: ${it.message}") }
            .getOrDefault(emptyList())
            .filterNot { it.id == songId }
        if (songs.isEmpty()) com.meth.music.data.TrackLog.w(SpotifyEdits.TAG, "Spotify radio: station $id is empty")
        return songs
    }

    /** One album page at a time; [cursor] is where the next one starts. */
    private suspend fun albumPage(card: ExtCard, cursor: String?): ExtPage {
        val offset = cursor?.toIntOrNull() ?: 0
        val page = SpotifyGql.catalog.albumTracks(card.id, offset, ALBUM_PAGE_SIZE)
        return ExtPage(
            title = card.title,
            subtitle = card.subtitle,
            imageUrl = card.imageUrl,
            songs = page.items.map(SpotifyRows::song),
            next = page.nextOffset?.toString(),
        )
    }

    /** Spotify's Browse categories that are music (podcasts, audiobooks and the like left out). */
    override suspend fun moods(): List<ExtMood> {
        if (!SpotifyToken.hasCookie()) return emptyList()
        return SpotifyGql.home.categories()
            .filterNot { category -> NOT_MUSIC.any { category.title.contains(it, ignoreCase = true) } }
            .map { ExtMood(it.uri, it.title, it.images.best(CARD_PX)?.url, it.color) } +
            // METH: a Podcasts chip of its own (your shows), which joins YouTube Music's.
            ExtMood(PODCASTS_MOOD, "Podcasts")
    }

    /**
     * METH: the Podcasts chip's rows: the shows you follow, then Spotify Home's own Podcasts tab
     * (what the Spotify app shows there), then its podcast category as a last resort. Each is
     * asked at once and given its own time, so a slow one never empties the chip.
     */
    private suspend fun podcastRows(): List<ExtRow> = coroutineScope {
        suspend fun <T> quick(block: suspend () -> T): T? =
            kotlinx.coroutines.withTimeoutOrNull(PODCAST_PART_MS) { runCatching { block() }.getOrNull() }
        fun showsOnly(rows: List<ExtRow>) = rows
            .map { row -> row.copy(cards = row.cards.filter { it.kind == CardKind.SHOW }) }
            .filter { it.cards.size >= 2 }
        val saved = async { quick { SpotifyLibrary.savedShows() }.orEmpty() }
        val home = async {
            quick { showsOnly(SpotifyRows.shelfRows(SpotifyGql.home.feed(app.myspoti.api.HomeFilter.PODCASTS.facet, ITEMS_PER_ROW).shelves)) }.orEmpty()
        }
        val browse = async {
            quick {
                val category = SpotifyGql.home.categories().firstOrNull { it.title.contains("podcast", ignoreCase = true) }
                category?.let { showsOnly(SpotifyRows.shelfRows(SpotifyGql.home.category(it.uri).shelves)) }
            }.orEmpty()
        }
        val shows = saved.await()
        val yours = if (shows.isEmpty()) emptyList() else listOf(
            ExtRow(
                id = "your-podcasts",
                title = "Your podcasts",
                cards = shows.map { ExtCard(it.uri, CardKind.SHOW, it.name, it.subtitle, it.imageUrl) },
            ),
        )
        val fromHome = home.await()
        val rows = yours + fromHome.ifEmpty { browse.await() }
        if (rows.isEmpty()) com.meth.music.data.TrackLog.w(SpotifyEdits.TAG, "Podcasts: Spotify gave no shows")
        rows.distinctBy { it.title.lowercase() }
    }

    override suspend fun mood(id: String): List<ExtRow> {
        if (!SpotifyToken.hasCookie()) return emptyList()
        if (id == PODCASTS_MOOD) return podcastRows()
        return SpotifyRows.shelfRows(SpotifyGql.home.category(id).shelves)
    }

    override suspend fun suggestions(query: String): List<String> {
        if (!SpotifyToken.hasCookie() || query.isBlank()) return emptyList()
        return runCatching { SpotifyGql.search.suggestions(query, SUGGEST_LIMIT) }
            .getOrDefault(emptyList())
            .map { it.trim() }.filter { it.isNotEmpty() }.distinctBy { it.lowercase() }
    }

    override suspend fun search(query: String, kind: SearchKind?): ExtSearch? {
        if (!SpotifyToken.hasCookie() || query.isBlank()) return null
        val search = SpotifyGql.search
        return when (kind) {
            SearchKind.SONGS -> ExtSearch(songs = search.tracks(query, 0, SEARCH_LIMIT).items.map(SpotifyRows::song))
            SearchKind.ALBUMS -> ExtSearch(cards = search.albums(query, 0, SEARCH_LIMIT).items.map(SpotifyRows::albumCard))
            SearchKind.ARTISTS -> ExtSearch(cards = search.artists(query, 0, SEARCH_LIMIT).items.map(SpotifyRows::artistCard))
            SearchKind.PLAYLISTS -> ExtSearch(cards = search.playlists(query, 0, SEARCH_LIMIT).items.map(SpotifyRows::playlistCard))
            SearchKind.PROFILES -> ExtSearch(cards = SpotifyPeople.searchPeople(query, SEARCH_LIMIT))
            null -> kotlinx.coroutines.coroutineScope {
                // METH: people too, so a profile isn't hidden behind the Profiles chip.
                val people = async { runCatching { SpotifyPeople.searchPeople(query, 2) }.getOrDefault(emptyList()) }
                val all = search.all(query, SEARCH_PREVIEW)
                ExtSearch(
                    songs = all.tracks.items.map(SpotifyRows::song),
                    cards = all.artists.items.take(3).map(SpotifyRows::artistCard) +
                        people.await() +
                        all.albums.items.map(SpotifyRows::albumCard) +
                        all.playlists.items.map(SpotifyRows::playlistCard),
                )
            }
        }
    }

    // ---- METH: artists, play counts, people, Spotify's radio and links (SpotifyPeople) ----

    override suspend fun artist(id: String): com.meth.music.extension.ExtArtist? {
        if (!SpotifyToken.hasCookie()) return null
        return SpotifyPeople.artist(id)?.also { SpotifyPeople.remember(it.topSongs.map(ExtSong::id), it.plays) }
    }

    override suspend fun plays(songIds: List<String>): List<Long> =
        if (SpotifyToken.hasCookie()) SpotifyPeople.plays(songIds.map { it.removePrefix(SpotifyRows.TRACK_PREFIX) }) else emptyList()

    override suspend fun profile(userId: String?): com.meth.music.extension.ExtProfile? =
        if (SpotifyToken.hasCookie()) SpotifyPeople.profile(userId) else null

    override suspend fun people(userId: String, followers: Boolean): List<ExtCard> =
        if (SpotifyToken.hasCookie()) SpotifyPeople.people(userId, followers) else emptyList()

    override suspend fun follow(card: ExtCard, follow: Boolean): Boolean =
        SpotifyToken.hasCookie() && SpotifyPeople.follow(card, follow)

    override suspend fun block(userId: String, blocked: Boolean): Boolean =
        SpotifyToken.hasCookie() && SpotifyPeople.block(userId, blocked)

    override suspend fun radioCard(kind: CardKind, id: String): ExtCard? {
        if (!SpotifyToken.hasCookie()) return null
        val title = runCatching {
            if (kind == CardKind.ARTIST) SpotifyGql.catalog.artist(if (id.startsWith("spotify:")) id else "spotify:artist:$id").name
            else song(id.removePrefix(SpotifyRows.TRACK_PREFIX))?.title
        }.getOrNull().orEmpty()
        return SpotifyPeople.radioCard(kind, id.removePrefix(SpotifyRows.TRACK_PREFIX), title)
    }

    override suspend fun link(kind: CardKind, id: String): String? = SpotifyPeople.link(kind, id)

    override suspend fun listen(state: com.meth.music.extension.ListenState?) {
        if (state != null && !SpotifyToken.hasCookie()) return
        app.kilex.extension.spotify.mirror.SpotifyMirror.update(state)
    }

    override suspend fun listenStatus(): String? = app.kilex.extension.spotify.mirror.SpotifyMirror.status

    /** METH: the account's real Spotify "Recently played" tracks, newest first. */
    override suspend fun history(): List<ExtSong>? {
        if (!SpotifyToken.hasCookie()) return null
        val entries = buildList {
            var offset: Int? = 0
            var pages = 0
            while (offset != null && pages < 2) {
                val p = runCatching { SpotifyGql.recents.recentEntries(offset, HISTORY_LIMIT) }.getOrNull()
                if (p == null) {
                    // A failed Spotify request is not an empty history: let the app fall back.
                    if (pages == 0) return null
                    break
                }
                addAll(p.items)
                offset = p.nextOffset?.takeIf { it != offset && it > 0 }
                pages++
            }
        }
        val songs = historySongsFromEntries(entries, HISTORY_IMAGE_PX)
        if (songs.isNotEmpty()) return songs
        // Quackify's Recently played data: the context rail also names the last track each
        // context played, which keeps History useful when the grouped recents page is empty.
        return recentlyPlayedTracks()
    }

    private suspend fun recentlyPlayedTracks(): List<ExtSong>? {
        val me = runCatching { SpotifyEdits.account() }.getOrNull() ?: return null
        val encoded = java.net.URLEncoder.encode(me, "UTF-8").replace("+", "%20")
        val root = runCatching {
            SpotifyGql.getJson(
                "https://spclient.wg.spotify.com/recently-played/v3/user/$encoded/recently-played" +
                    "?format=json&offset=0&limit=50&filter=default%2Ccollection-new-episodes&market=from_token",
            )
        }.getOrNull() ?: return null
        val uris = root.list("playContexts")
            .mapNotNull { it.str("lastPlayedTrackUri") }
            .filter { it.startsWith(SpotifyRows.TRACK_PREFIX) }
            .distinct()
        return uris.mapNotNull { uri ->
            runCatching { SpotifyRows.song(SpotifyGql.catalog.track(uri)) }.getOrNull()
        }.distinctBy { it.id }
    }

    /** METH: the account's Friend Activity, read from the desktop web player's buddylist (Quackify). */
    override suspend fun friendActivity(): List<com.meth.music.extension.ExtFriendActivity>? {
        if (!SpotifyToken.hasCookie()) return null
        val root = runCatching {
            SpotifyGql.getJson("https://spclient.wg.spotify.com/presence-view/v1/buddylist")
        }.getOrNull() ?: return null
        return friendActivitiesFrom(root)
    }

    // METH: Spotify-only songs heard in METH, through the same hidden "METH" device (SpotifyMirror).
    override suspend fun drmAudio(songId: String): com.meth.music.extension.ExtAudio? {
        if (!SpotifyToken.hasCookie()) return null
        return app.kilex.extension.spotify.mirror.SpotifyMirror.audio(songId)
    }

    override suspend fun drmFile(songId: String): com.meth.music.extension.ExtAudio? {
        if (!SpotifyToken.hasCookie()) return null
        return app.kilex.extension.spotify.mirror.SpotifyMirror.file(songId)
    }

    override suspend fun drmPrepare(songId: String) {
        if (!SpotifyToken.hasCookie()) return
        app.kilex.extension.spotify.mirror.SpotifyMirror.prepare(songId)
    }

    override suspend fun premium(): Boolean? =
        if (!SpotifyToken.hasCookie()) null else SpotifyEdits.premium()

    override suspend fun drmLicence(challenge: ByteArray): ByteArray? =
        app.kilex.extension.spotify.mirror.SpotifyMirror.licence(challenge)

    override suspend fun drmCertificate(): ByteArray? =
        app.kilex.extension.spotify.mirror.SpotifyMirror.certificate()

    override suspend fun song(id: String): ExtSong? =
        runCatching { SpotifyRows.song(SpotifyGql.catalog.track(SpotifyRows.TRACK_PREFIX + id)) }.getOrNull()

    private fun song(track: SpotifyTrack) = ExtSong(
        id = track.id,
        title = track.title,
        artist = track.artist,
        album = track.album,
        durationMs = track.durationMs,
        imageUrl = track.imageUrl,
    )

    companion object {
        const val EXTENSION_ID = "app.kilex.extension.spotify"
        private const val PODCASTS_MOOD = "kilex:podcasts"
        /** METH: each of the Podcasts chip's three asks gets this long (the app waits 15 s in all). */
        private const val PODCAST_PART_MS = 9_000L
        private const val EPISODES_PER_SLICE = 50
        private const val LIKED_SONGS = "Liked Songs"
        private const val ITEMS_PER_ROW = 12
        private const val ALBUM_PAGE_SIZE = 50
        private const val SONGS_PER_SLICE = 300
        private const val SEARCH_LIMIT = 30
        private const val SUGGEST_LIMIT = 8
        private const val SUGGEST_SKIP_MAX = 200
        private const val SEARCH_PREVIEW = 10
        private const val HISTORY_LIMIT = 50
        private const val HISTORY_IMAGE_PX = 300
        private const val CARD_PX = 300
        /** Browse categories that aren't music. */
        private val NOT_MUSIC = listOf("podcast", "audiobook", "episode", "show", "comedy", "documentar", "book")
    }
}

/** Maps a desktop buddylist answer into the app's Friend Activity rows. */
internal fun friendActivitiesFrom(root: kotlinx.serialization.json.JsonElement?): List<com.meth.music.extension.ExtFriendActivity> =
    app.myspoti.spotify.buddyList(root).map { activity ->
        val uri = activity.track?.uri.orEmpty()
        com.meth.music.extension.ExtFriendActivity(
            userId = activity.user.uri,
            userName = activity.user.name,
            userImageUrl = activity.user.imageUrl,
            trackId = uri.takeIf { it.startsWith("spotify:track:") }?.removePrefix("spotify:track:")
                ?: uri.takeIf { it.isNotBlank() },
            trackTitle = activity.track?.name.orEmpty(),
            artist = activity.track?.artists.orEmpty().joinToString(", ") { it.name },
            trackImageUrl = activity.trackImageUrl,
            contextName = activity.contextName,
            timestampMs = activity.timestampMs,
        )
    }.filter { it.userName.isNotBlank() && it.trackTitle.isNotBlank() }


/** Keeps Spotify's own newest-first play order; grouping by playlist interleaves older plays wrongly. */
internal fun historySongsFromEntries(entries: List<RecentEntry>, imagePx: Int = 300): List<ExtSong> =
    entries.asSequence()
        .filter { !it.saved && it.music && it.item.kind == MediaKind.TRACK }
        .mapNotNull { entry ->
            val item = entry.item
            val id = item.uri.removePrefix(SpotifyRows.TRACK_PREFIX)
            if (id == item.uri) return@mapNotNull null
            ExtSong(
                id = id,
                title = item.title,
                artist = item.subtitle.orEmpty(),
                durationMs = item.durationMs.toInt(),
                imageUrl = item.images.best(imagePx)?.url,
            )
        }
        .distinctBy { it.id }
        .toList()
