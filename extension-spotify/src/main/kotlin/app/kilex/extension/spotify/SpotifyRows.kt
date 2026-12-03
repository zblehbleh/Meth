package app.kilex.extension.spotify

import app.myspoti.api.Album
import app.myspoti.api.Artist
import app.myspoti.api.HomeFeed
import app.myspoti.api.Playlist
import app.myspoti.api.Shelf
import app.myspoti.api.MediaCard
import app.myspoti.api.MediaKind
import app.myspoti.api.Track
import app.myspoti.api.best
import com.meth.music.data.spotify.SPOTIFY_PAGE_PREFIX
import com.meth.music.data.spotify.SpotifyLibrary
import com.meth.music.extension.CardKind
import com.meth.music.extension.ExtCard
import com.meth.music.extension.ExtRow
import com.meth.music.extension.ExtSong
import com.meth.music.extension.RowStyle

/**
 * The Spotify account's Home, as rows for the app's Home.
 *
 * Only what the app can open makes it onto a card: playlists, albums, artists, songs and Liked
 * Songs. Podcasts and audiobooks wait for their pages; Spotify's DJ, which only Spotify itself
 * can play, never comes.
 */
internal object SpotifyRows {
    const val TRACK_PREFIX = "spotify:track:"
    const val ALBUM_PREFIX = "spotify:album:"

    /** Liked Songs, as a card id: BitChord's own Spotify reader opens it by this. */
    val LIKED_ID: String = SpotifyLibrary.LIKED_ID

    fun rows(feed: HomeFeed, shortcutsTitle: String, likedTitle: String): List<ExtRow> =
        feed.shelves.mapIndexedNotNull { index, shelf ->
            val cards = shelf.items.mapNotNull(::card)
            val untitled = shelf.title.isNullOrBlank()
            if (index == 0 && untitled) {
                // Spotify's untitled lead section is its shortcut grid. Liked Songs leads it, as
                // it does there, even on the days Spotify leaves it out.
                val liked = cards.firstOrNull { it.id == LIKED_ID } ?: likedCard(likedTitle)
                val tiles = (listOf(liked) + cards.filterNot { it.id == LIKED_ID }).take(MAX_TILES)
                return@mapIndexedNotNull ExtRow(shelf.uri ?: SHORTCUTS_ID, shortcutsTitle, RowStyle.TILES, tiles)
            }
            if (cards.isEmpty() || untitled) return@mapIndexedNotNull null
            ExtRow(
                id = shelf.uri ?: shelf.title!!.trim().lowercase(),
                title = shelf.title!!.trim(),
                style = if (cards.all { it.kind == CardKind.ARTIST }) RowStyle.ROUND else RowStyle.CARDS,
                cards = cards,
            )
        }

    /** A Browse page's shelves (a mood, a genre) as rows: titled rows of cards the app can open. */
    fun shelfRows(shelves: List<Shelf>): List<ExtRow> = shelves.mapNotNull { shelf ->
        val cards = shelf.items.mapNotNull(::card)
        val title = shelf.title?.trim()
        if (cards.isEmpty() || title.isNullOrBlank()) return@mapNotNull null
        ExtRow(
            id = shelf.uri ?: title.lowercase(),
            title = title,
            style = if (cards.all { it.kind == CardKind.ARTIST }) RowStyle.ROUND else RowStyle.CARDS,
            cards = cards,
        )
    }

    fun albumCard(album: Album) = ExtCard(
        id = album.uri,
        kind = CardKind.ALBUM,
        title = album.name,
        subtitle = album.artists.joinToString(", ") { it.name },
        imageUrl = album.images.best(CARD_PX)?.url,
    )

    /** METH: a release on an artist's page: its year and kind under the name ("2023 · Album"), as Spotify shows it. */
    fun releaseCard(album: Album) = albumCard(album).copy(
        subtitle = listOfNotNull(
            album.releaseDate?.take(4)?.takeIf { it.length == 4 && it.all(Char::isDigit) },
            when (album.type.uppercase()) {
                "SINGLE" -> "Single"
                "EP" -> "EP"
                "COMPILATION" -> "Compilation"
                else -> "Album"
            },
        ).joinToString(" · "),
    )

    fun artistCard(artist: Artist) = ExtCard(
        id = artist.uri,
        kind = CardKind.ARTIST,
        title = artist.name,
        imageUrl = artist.images.best(CARD_PX)?.url,
    )

    fun playlistCard(playlist: Playlist) = ExtCard(
        id = playlist.uri.removePrefix(SPOTIFY_PAGE_PREFIX),
        kind = CardKind.PLAYLIST,
        title = playlist.name,
        subtitle = playlist.owner.orEmpty(),
        imageUrl = playlist.images.best(CARD_PX)?.url,
    )

    /** One Spotify card, or null for a kind the app can't open. */
    fun card(card: MediaCard): ExtCard? {
        val (kind, id) = when (card.kind) {
            MediaKind.PLAYLIST -> {
                val id = card.uri.removePrefix(SPOTIFY_PAGE_PREFIX)
                if (id == DJ_PLAYLIST_ID || card.title.trim().equals("DJ", ignoreCase = true)) return null
                CardKind.PLAYLIST to id
            }
            MediaKind.COLLECTION -> {
                if (!card.uri.endsWith(":collection") && !card.uri.endsWith(":collection:tracks")) return null
                CardKind.PLAYLIST to LIKED_ID
            }
            MediaKind.ALBUM -> CardKind.ALBUM to card.uri
            MediaKind.ARTIST -> CardKind.ARTIST to card.uri
            MediaKind.TRACK -> CardKind.SONG to card.uri.removePrefix(TRACK_PREFIX)
            // METH: a podcast opens to its episodes (they play the publisher's own audio).
            MediaKind.SHOW -> CardKind.SHOW to card.uri
            else -> return null
        }
        return ExtCard(
            id = id,
            kind = kind,
            title = card.title,
            subtitle = card.subtitle.orEmpty(),
            imageUrl = card.images.best(CARD_PX)?.url ?: if (id == LIKED_ID) SpotifyLibrary.LIKED_COVER else null,
        )
    }

    fun likedCard(title: String) =
        ExtCard(LIKED_ID, CardKind.PLAYLIST, title, imageUrl = SpotifyLibrary.LIKED_COVER)

    fun song(track: Track) = ExtSong(
        id = track.uri.removePrefix(TRACK_PREFIX),
        title = track.name,
        artist = track.artists.joinToString(", ") { it.name },
        album = track.album?.name,
        durationMs = track.durationMs.toInt(),
        imageUrl = track.images.ifEmpty { track.album?.images.orEmpty() }.best(CARD_PX)?.url,
    )

    private const val SHORTCUTS_ID = "spotify:shortcuts"
    private const val DJ_PLAYLIST_ID = "37i9dQZF1EYkqdzj48dyYq"
    private const val MAX_TILES = 8
    private const val CARD_PX = 300
}
