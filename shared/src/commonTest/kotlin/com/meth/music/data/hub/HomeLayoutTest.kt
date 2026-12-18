package com.meth.music.data.hub

import com.meth.music.data.model.HomeShelf
import com.meth.music.data.model.Provider
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class HomeLayoutTest {
    private fun yt(title: String) = HomeShelf(title, emptyList())
    private fun sp(title: String) = HomeShelf(title, emptyList(), provider = Provider.EXTENSION, id = "spotify:section:$title")
    private fun List<HomeShelf>.titles() = map { it.title }

    private val feed = listOf(yt("Quick picks"), yt("Mixes"), yt("Charts"))

    @Test
    fun noLayoutKeepsTheServicesOrder() {
        assertEquals(feed, HomeLayout().apply(feed))
        assertTrue(HomeLayout().isDefault)
    }

    @Test
    fun movedRowsKeepTheirPlace() {
        val layout = HomeLayout().reordered(listOf(feed[2], feed[0], feed[1]).map { it.layoutKey })
        assertEquals(listOf("Charts", "Quick picks", "Mixes"), layout.apply(feed).titles())
    }

    @Test
    fun aNewRowStaysAfterTheRowItFollowed() {
        val layout = HomeLayout().reordered(listOf(feed[2], feed[0], feed[1]).map { it.layoutKey })
        val tomorrow = listOf(yt("Quick picks"), yt("New for you"), yt("Mixes"), yt("Charts"))
        assertEquals(listOf("Charts", "Quick picks", "New for you", "Mixes"), layout.apply(tomorrow).titles())
    }

    @Test
    fun hiddenRowsLeaveHomeButStayInTheList() {
        val layout = HomeLayout().toggled(feed[1].layoutKey)
        assertEquals(listOf("Quick picks", "Charts"), layout.apply(feed).titles())
        assertEquals(feed, layout.arrange(feed))
        assertEquals(feed, layout.toggled(feed[1].layoutKey).apply(feed))
    }

    @Test
    fun theSameTitleOnTwoServicesIsTwoRows() {
        assertTrue(yt("Mixes").layoutKey != sp("Mixes").layoutKey)
        // A Spotify row is known by its section id, so a renamed row keeps its place.
        assertEquals(sp("Mixes").layoutKey, sp("Mixes").copy(title = "Your mixes").layoutKey)
    }

    @Test
    fun bothServicesTakeTurnsMainFirst() {
        val spotify = listOf(sp("Jump back in"), sp("Made for you"))
        val youtube = listOf(yt("Quick picks"), yt("Mixes"), yt("Charts"))
        val mixed = HomeMix.mix(
            mapOf(Provider.EXTENSION to spotify, Provider.YOUTUBE_MUSIC to youtube),
            listOf(Provider.EXTENSION, Provider.YOUTUBE_MUSIC),
        )
        assertEquals(listOf("Jump back in", "Quick picks", "Made for you", "Mixes", "Charts"), mixed.titles())
    }

    @Test
    fun aServiceStillLoadingAddsNothingYet() {
        val youtube = listOf(yt("Quick picks"))
        val mixed = HomeMix.mix(
            mapOf(Provider.EXTENSION to null, Provider.YOUTUBE_MUSIC to youtube),
            listOf(Provider.EXTENSION, Provider.YOUTUBE_MUSIC),
        )
        assertEquals(youtube, mixed)
    }
}
