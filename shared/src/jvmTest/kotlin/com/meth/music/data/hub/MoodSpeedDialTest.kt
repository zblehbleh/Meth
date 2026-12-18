package com.meth.music.data.hub

import com.meth.music.data.model.HomeShelf
import com.meth.music.data.model.ShelfItem
import com.meth.music.data.model.ShelfLayout
import kotlin.test.Test
import kotlin.test.assertEquals

/** Kilex: Speed dial follows the chosen mood. */
class MoodSpeedDialTest {
    private fun card(id: String, title: String = id) = ShelfItem(title, "", null, null, id)

    @Test
    fun moodPicksMixRowsAndPutYourMatchingPlaylistsFirst() {
        val dial = HomeShelf("Speed dial", listOf(card("a", "Road trip"), card("b", "Workout mix")), layout = ShelfLayout.SPEED_DIAL)
        val youtube = HomeShelf("YT", listOf(card("y1"), card("y2"), card("y3")))
        val spotify = HomeShelf("SP", listOf(card("s1"), card("s2")))
        val tuned = HomeExtras.moodSpeedDial(listOf(youtube, spotify), dial, "Workout")!!
        assertEquals(listOf("b", "y1", "s1", "y2", "s2", "y3"), tuned.items.map { it.browseId })
    }

    @Test
    fun tooLittleKeepsTheUsualSpeedDial() {
        val dial = HomeShelf("Speed dial", listOf(card("a")), layout = ShelfLayout.SPEED_DIAL)
        assertEquals(dial, HomeExtras.moodSpeedDial(listOf(HomeShelf("YT", listOf(card("y1")))), dial, "Chill"))
    }
}
