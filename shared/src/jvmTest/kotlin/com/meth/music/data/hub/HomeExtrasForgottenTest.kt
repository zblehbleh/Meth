package com.meth.music.data.hub

import com.meth.music.data.model.HomeShelf
import com.meth.music.data.model.ShelfItem
import com.meth.music.data.model.ShelfLayout
import com.meth.music.data.model.Song
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeExtrasForgottenTest {

    private fun song(id: String) = Song(videoId = id, title = "Song $id", artist = "Artist $id", thumbnailUrl = null)

    @Test
    fun `too few memories makes no shelf`() {
        assertNull(HomeExtras.forgotten(listOf(song("1"), song("2"), song("3"))))
    }

    @Test
    fun `a shelf builds from four songs and lands after the service's rows`() {
        val shelf = HomeExtras.forgotten((1..5).map { song("s$it") })
        assertEquals(HomeExtras.FORGOTTEN_ID, shelf?.id)
        assertEquals(ShelfLayout.LIST, shelf?.layout)

        val rows = listOf(
            HomeShelf("Recents", listOf(ShelfItem("A", "a", null, "a", null))),
            HomeShelf("Made for you", listOf(ShelfItem("B", "b", null, "b", null))),
        )
        val placed = HomeExtras.place(rows, speedDial = null, quickPicks = null, recentsTitle = "Recents", forgotten = shelf)
        assertEquals(listOf("Recents", "Made for you", HomeExtras.FORGOTTEN_TITLE), placed.map { it.title })
    }

    @Test
    fun `no duplicate song in the shelf`() {
        val shelf = HomeExtras.forgotten(listOf(song("1"), song("1"), song("2"), song("3"), song("4")))
        assertEquals(4, shelf?.items?.size)
        assertTrue(shelf!!.items.all { it.videoId != null })
    }
}
