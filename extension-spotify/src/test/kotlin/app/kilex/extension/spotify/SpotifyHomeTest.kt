package app.kilex.extension.spotify

import app.myspoti.api.HomeFeed
import app.myspoti.api.Image
import app.myspoti.api.MediaCard
import app.myspoti.api.MediaKind
import app.myspoti.api.Shelf
import com.meth.music.extension.CardKind
import com.meth.music.extension.RowStyle
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SpotifyHomeTest {
    private fun card(uri: String, title: String = uri) =
        MediaCard(uri, MediaKind.of(uri), title, "sub", listOf(Image("https://img/$title", 300, 300)))

    private fun feed(vararg shelves: Shelf) = HomeFeed("Good evening", emptyList(), shelves.toList())

    @Test
    fun theUntitledLeadSectionBecomesTilesWithLikedSongsFirst() {
        val rows = SpotifyRows.rows(
            feed(Shelf("spotify:section:top", null, listOf(card("spotify:playlist:a"), card("spotify:album:b")), 2)),
            shortcutsTitle = "Jump back in",
            likedTitle = "Liked songs",
        )
        val tiles = rows.single()
        assertEquals(RowStyle.TILES, tiles.style)
        assertEquals("Jump back in", tiles.title)
        assertEquals(listOf(SpotifyRows.LIKED_ID, "a", "spotify:album:b"), tiles.cards.map { it.id })
        assertEquals(listOf(CardKind.PLAYLIST, CardKind.PLAYLIST, CardKind.ALBUM), tiles.cards.map { it.kind })
    }

    @Test
    fun aRowOfArtistsIsRound() {
        val rows = SpotifyRows.rows(
            feed(
                Shelf("spotify:section:top", "Made for you", listOf(card("spotify:playlist:a")), 1),
                Shelf("spotify:section:artists", "Your favourite artists", listOf(card("spotify:artist:x"), card("spotify:artist:y")), 2),
            ),
            "Jump back in", "Liked songs",
        )
        assertEquals(listOf(RowStyle.CARDS, RowStyle.ROUND), rows.map { it.style })
        assertEquals("spotify:section:artists", rows[1].id)
    }

    @Test
    fun cardsTheAppCannotOpenAreLeftOut() {
        // Shows open as podcasts since extension 1.11.
        assertEquals(CardKind.SHOW, SpotifyRows.card(card("spotify:show:pod"))?.kind)
        assertNull(SpotifyRows.card(card("spotify:playlist:37i9dQZF1EYkqdzj48dyYq", "DJ")))
        val song = SpotifyRows.card(card("spotify:track:t"))!!
        assertEquals(CardKind.SONG to "t", song.kind to song.id)
        val rows = SpotifyRows.rows(
            feed(
                Shelf("spotify:section:top", "Mixes", listOf(card("spotify:playlist:a")), 1),
                Shelf("spotify:section:pods", "Podcasts", listOf(card("spotify:show:p")), 1),
            ),
            "Jump back in", "Liked songs",
        )
        assertEquals(listOf("Mixes", "Podcasts"), rows.map { it.title })
    }
}
