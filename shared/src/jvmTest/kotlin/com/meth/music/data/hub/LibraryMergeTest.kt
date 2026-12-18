package com.meth.music.data.hub

import com.meth.music.data.YtMusicRepository
import com.meth.music.data.model.HomeShelf
import com.meth.music.data.model.LibraryPage
import com.meth.music.data.model.Provider
import com.meth.music.data.model.ShelfItem
import com.meth.music.data.model.only
import com.meth.music.data.model.providers
import com.meth.music.extension.CardKind
import com.meth.music.extension.ExtCard
import com.meth.music.extension.ExtRef
import com.meth.music.extension.ExtensionContent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class LibraryMergeTest {
    private val playlists = YtMusicRepository.PLAYLISTS_SHELF

    private fun yt(title: String) = ShelfItem(title, "", null, null, "VL$title")
    private val youtubeLibrary = LibraryPage(
        likedSongs = emptyList(),
        librarySongs = emptyList(),
        shelves = listOf(
            HomeShelf(playlists, listOf(yt("Gym"))),
            HomeShelf("Albums", listOf(yt("Album"))),
        ),
    )
    private val extensionCards = listOf(
        ExtensionContent.card("ext.music", "Music+", ExtCard("p1", CardKind.PLAYLIST, "Road", "Mine", "https://img")),
    )

    @Test
    fun anExtensionsCardCarriesItsNameAndAnAddress() {
        val card = extensionCards.single()
        assertEquals("Road", card.title)
        assertEquals("Music+", card.sourceName)
        assertEquals(Provider.EXTENSION, card.provider)
        assertEquals(ExtRef("ext.music", CardKind.PLAYLIST, "p1"), ExtRef.parse(card.browseId))
    }

    @Test
    fun theMainAccountsPlaylistsComeFirst() {
        val extensionFirst = LibraryMerge.merge(youtubeLibrary, extensionCards, Provider.EXTENSION)!!
        assertEquals(listOf("Road", "Gym"), extensionFirst.shelves.first().items.map { it.title })
        val youtubeFirst = LibraryMerge.merge(youtubeLibrary, extensionCards, Provider.YOUTUBE_MUSIC)!!
        assertEquals(listOf("Gym", "Road"), youtubeFirst.shelves.first().items.map { it.title })
        assertEquals("Albums", youtubeFirst.shelves[1].title)
    }

    @Test
    fun anExtensionsPodcastsJoinThePodcastsShelf() {
        val show = ExtensionContent.card("ext.music", "Music+", ExtCard("spotify:show:1", CardKind.SHOW, "Talk", "Host"))
        val page = LibraryMerge.merge(youtubeLibrary, extensionCards + show, Provider.YOUTUBE_MUSIC)!!
        assertEquals(listOf("Talk"), page.shelves.single { it.title == "Podcasts" }.items.map { it.title })
    }

    @Test
    fun anEpisodesIdCarriesItsExtensionAndItsOwnId() {
        val id = com.meth.music.extension.ExtensionAudio.songId("ext.music", "spotify:episode:9")
        assertEquals("ext.music" to "spotify:episode:9", com.meth.music.extension.ExtensionAudio.parse(id))
        assertNull(com.meth.music.extension.ExtensionAudio.parse("dQw4w9WgXcQ"))
    }

    @Test
    fun anExtensionAloneStillMakesALibrary() {
        val page = LibraryMerge.merge(null, extensionCards, Provider.EXTENSION)!!
        assertEquals(playlists, page.shelves.single().title)
        assertEquals(setOf(Provider.EXTENSION), page.providers)
    }

    @Test
    fun withoutExtensionsTheYouTubeLibraryIsUnchanged() {
        assertEquals(youtubeLibrary, LibraryMerge.merge(youtubeLibrary, emptyList(), Provider.EXTENSION))
        assertNull(LibraryMerge.merge(null, emptyList(), Provider.EXTENSION))
    }

    @Test
    fun theFilterKeepsOneSourceAndThePlaylistsRow() {
        val page = LibraryMerge.merge(youtubeLibrary, extensionCards, Provider.EXTENSION)!!
        assertEquals(setOf(Provider.EXTENSION, Provider.YOUTUBE_MUSIC), page.providers)

        val extensionOnly = page.only(Provider.EXTENSION, playlists)
        assertEquals(listOf(playlists), extensionOnly.shelves.map { it.title }) // Albums row had none
        assertEquals(listOf("Road"), extensionOnly.shelves.single().items.map { it.title })

        val youtubeOnly = page.only(Provider.YOUTUBE_MUSIC, playlists)
        assertEquals(listOf("Gym"), youtubeOnly.shelves.first().items.map { it.title })
        assertEquals(page, page.only(null, playlists))
    }

    @Test
    fun cardIdsWithSlashesSurviveTheAddress() {
        val ref = ExtRef("ext.music", CardKind.ALBUM, "spotify:album:a/b%c")
        assertEquals(ref, ExtRef.parse(ref.browseId))
        assertNull(ExtRef.parse("VLLM"))
        assertNull(ExtRef.parse("ext://x/NOPE/1"))
    }

    @Test
    fun extensionAlbumsAndArtistsJoinTheirOwnShelves() {
        val cards = listOf(
            ExtensionContent.card("ext.music", "Music+", ExtCard("a1", CardKind.ALBUM, "Made in Lagos")),
            ExtensionContent.card("ext.music", "Music+", ExtCard("r1", CardKind.ARTIST, "Wizkid")),
        )
        val merged = LibraryMerge.merge(youtubeLibrary, cards, Provider.YOUTUBE_MUSIC)!!
        assertEquals(listOf("Album", "Made in Lagos"), merged.shelves.first { it.title == "Albums" }.items.map { it.title })
        assertEquals(listOf("Wizkid"), merged.shelves.first { it.title == "Artists" }.items.map { it.title })
        assertEquals(listOf("Gym"), merged.shelves.first { it.title == playlists }.items.map { it.title })
    }
}
