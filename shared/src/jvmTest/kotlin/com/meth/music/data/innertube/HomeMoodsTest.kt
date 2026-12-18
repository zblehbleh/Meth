package com.meth.music.data.innertube

import com.meth.music.data.hub.HomeExtras
import com.meth.music.data.model.HomeShelf
import com.meth.music.data.model.ShelfItem
import com.meth.music.data.model.ShelfLayout
import com.meth.music.data.model.Song
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Kilex: Home's mood chips, its picture, Speed dial and Quick picks. */
class HomeMoodsTest {

    private fun json(text: String): JsonObject = Json.parseToJsonElement(text).jsonObject

    private fun card(id: String) = """
        { "musicTwoRowItemRenderer": {
            "title": { "runs": [ { "text": "Mix $id" } ] },
            "navigationEndpoint": { "browseEndpoint": { "browseId": "VL$id" } }
        } }"""

    private val home = json(
        """
        {
          "background": { "musicThumbnailRenderer": { "thumbnail": { "thumbnails": [
            { "url": "https://img/small.jpg" }, { "url": "https://img/large.jpg" }
          ] } } },
          "contents": { "singleColumnBrowseResultsRenderer": { "tabs": [ { "tabRenderer": { "content": {
            "sectionListRenderer": {
              "header": { "chipCloudRenderer": { "chips": [
                { "chipCloudChipRenderer": { "text": { "runs": [ { "text": "Relax" } ] },
                  "navigationEndpoint": { "browseEndpoint": { "browseId": "FEmusic_home", "params": "relax-p" } } } },
                { "chipCloudChipRenderer": { "text": { "runs": [ { "text": "Workout" } ] },
                  "navigationEndpoint": { "browseEndpoint": { "browseId": "FEmusic_home", "params": "workout-p" } } } },
                { "chipCloudChipRenderer": { "text": { "runs": [ { "text": "No params" } ] } } }
              ] } },
              "contents": [
                { "musicCarouselShelfRenderer": {
                    "header": { "musicCarouselShelfBasicHeaderRenderer": { "title": { "runs": [ { "text": "Speed dial" } ] } } },
                    "numItemsPerColumn": "3",
                    "contents": [ ${card("a")}, ${card("b")} ]
                } },
                { "musicCarouselShelfRenderer": {
                    "header": { "musicCarouselShelfBasicHeaderRenderer": { "title": { "runs": [ { "text": "Albums" } ] } } },
                    "contents": [ ${card("c")} ]
                } }
              ]
            }
          } } } ] } }
        }""",
    )

    @Test
    fun moodChipsKeepTheirParams() {
        val moods = InnertubeParser.parseHomeMoods(home)
        assertEquals(listOf("Relax" to "relax-p", "Workout" to "workout-p"), moods.map { it.title to it.params })
    }

    @Test
    fun backdropIsTheLargestPicture() {
        assertEquals("https://img/large.jpg", InnertubeParser.parseHomeBackdrop(home))
        assertNull(InnertubeParser.parseHomeBackdrop(json("{}")))
    }

    @Test
    fun stackedCarouselIsSpeedDial() {
        val shelves = InnertubeParser.parseHome(home)
        assertEquals(listOf(ShelfLayout.SPEED_DIAL, ShelfLayout.CARDS), shelves.map { it.layout })
    }

    private fun item(id: String, video: Boolean = false) =
        ShelfItem("t$id", "s", null, videoId = if (video) id else null, browseId = if (video) null else id)

    @Test
    fun speedDialPutsPinnedFirstAndNeedsEnough() {
        val library = listOf(HomeShelf("Playlists", listOf(item("p1"), item("p2"), item("p3"), item("p4"), item("p5"))))
        val dial = HomeExtras.speedDial(library, pinned = listOf("p4", "p2"))!!
        assertEquals(listOf("p4", "p2", "p1", "p3", "p5"), dial.items.map { it.browseId })
        assertNull(HomeExtras.speedDial(listOf(HomeShelf("x", listOf(item("p1")))), emptyList()))
    }

    @Test
    fun quickPicksLeaveOutWhatWasJustPlayed() {
        val songs = (1..8).map { Song(videoId = "v$it", title = "S$it", artist = "A", thumbnailUrl = null, fromAutoplay = false) }
        val picks = HomeExtras.quickPicks(songs, played = setOf("v1", "v2"))!!
        assertEquals((3..8).map { "v$it" }, picks.items.map { it.videoId })
    }

    @Test
    fun placeAddsRowsOnlyWhenTheFeedHasNone() {
        val recents = HomeShelf("Recents", listOf(item("r", video = true)))
        val other = HomeShelf("Albums", listOf(item("a")))
        val dial = HomeShelf(HomeExtras.SPEED_DIAL_TITLE, listOf(item("d")), layout = ShelfLayout.SPEED_DIAL)
        val picks = HomeShelf(HomeExtras.QUICK_PICKS_TITLE, listOf(item("q", video = true)), layout = ShelfLayout.LIST)
        val placed = HomeExtras.place(listOf(recents, other), dial, picks, "Recents")
        assertEquals(listOf("Speed dial", "Recents", "Quick picks", "Albums"), placed.map { it.title })
        // YouTube's own Speed dial and Quick picks win.
        val own = listOf(dial.copy(title = "Speed dial"), picks.copy(title = "Quick picks"))
        assertEquals(own, HomeExtras.place(own, dial, picks, "Recents"))
    }
}
