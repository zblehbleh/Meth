package com.meth.music.ui.screens

import com.meth.music.data.model.HomeShelf
import com.meth.music.data.model.ShelfItem
import com.meth.music.data.settings.LibrarySort
import kotlin.test.Test
import kotlin.test.assertEquals

/** Kilex Music's one-list Library: what goes in it, in what order. */
class LibraryEntriesTest {
    private fun item(id: String, title: String = id) = ShelfItem(title, "", null, null, id)

    private val shelves = listOf(
        HomeShelf("Albums", listOf(item("MPRE1", "Zed"))),
        HomeShelf("Playlists", listOf(item("VL1", "Gym"), item("VL2", "Road"), item("VL3", "Chill"))),
        HomeShelf("Artists", listOf(item("UC1", "Asake"))),
    )

    @Test
    fun playlistsLeadWithPinnedOnesFirstThenAlbumsArtistsAndDownloads() {
        val entries = libraryEntries(shelves, listOf(item("dl:1", "Offline")), pinned = listOf("VL3"))
        assertEquals(listOf("Chill", "Gym", "Road", "Zed", "Asake", "Offline"), entries.map { it.item.title })
        assertEquals(
            listOf(LibraryKind.PLAYLISTS, LibraryKind.PLAYLISTS, LibraryKind.PLAYLISTS, LibraryKind.ALBUMS, LibraryKind.ARTISTS, LibraryKind.DOWNLOADED),
            entries.map { it.kind },
        )
        assertEquals(true, entries.first { it.kind == LibraryKind.ARTISTS }.round)
    }

    @Test
    fun aCardOnTwoShelvesShowsOnce() {
        val twice = listOf(HomeShelf("Playlists", listOf(item("VL1"))), HomeShelf("Albums", listOf(item("VL1"))))
        assertEquals(1, libraryEntries(twice, emptyList(), emptyList()).size)
    }

    @Test
    fun sortingIsByTitleIgnoringCase() {
        val entries = libraryEntries(listOf(HomeShelf("Playlists", listOf(item("1", "beta"), item("2", "Alpha")))), emptyList(), emptyList())
        assertEquals(listOf("Alpha", "beta"), entries.sortedFor(LibrarySort.TITLE_ASC).map { it.item.title })
        assertEquals(listOf("beta", "Alpha"), entries.sortedFor(LibrarySort.TITLE_DESC).map { it.item.title })
        assertEquals(listOf("beta", "Alpha"), entries.sortedFor(LibrarySort.DEFAULT).map { it.item.title })
    }

    @Test
    fun recentlyOpenedPutsTheLatestFirstAndKeepsTheRestInOrder() {
        val entries = libraryEntries(shelves, emptyList(), emptyList())
        val opened = mapOf("VL2" to 200L, "UC1" to 100L)
        assertEquals(listOf("Road", "Asake", "Gym", "Chill", "Zed"), entries.sortedFor(LibrarySort.RECENTLY_OPENED, opened).map { it.item.title })
    }

    @Test
    fun creatorSortsByWhoMadeItThenTitle() {
        val made = listOf(
            HomeShelf("Playlists", listOf(ShelfItem("B", "Zuchu", null, null, "1"), ShelfItem("A", "Zuchu", null, null, "2"), ShelfItem("C", "Diamond", null, null, "3"))),
        )
        assertEquals(listOf("C", "A", "B"), libraryEntries(made, emptyList(), emptyList()).sortedFor(LibrarySort.CREATOR).map { it.item.title })
    }
}
