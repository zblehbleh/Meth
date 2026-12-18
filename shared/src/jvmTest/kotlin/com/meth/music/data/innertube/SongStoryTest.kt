package com.meth.music.data.innertube

import com.meth.music.data.genius.GeniusMeaning
import com.meth.music.data.model.ShelfLayout
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Kilex: a song's story — its Related page (shapes trimmed from YouTube Music's) and Genius's notes. */
class SongStoryTest {

    private fun json(text: String): JsonObject = Json.parseToJsonElement(text).jsonObject

    @Test
    fun relatedBrowseIdIsTheRelatedTab() {
        val next = json(
            """
            { "contents": { "tabs": [
              { "tabRenderer": { "title": "Lyrics", "endpoint": { "browseEndpoint": { "browseId": "MPLYt_x",
                "browseEndpointContextSupportedConfigs": { "browseEndpointContextMusicConfig": { "pageType": "MUSIC_PAGE_TYPE_TRACK_LYRICS" } } } } } },
              { "tabRenderer": { "title": "Related", "endpoint": { "browseEndpoint": { "browseId": "MPTRt_x",
                "browseEndpointContextSupportedConfigs": { "browseEndpointContextMusicConfig": { "pageType": "MUSIC_PAGE_TYPE_TRACK_RELATED" } } } } } }
            ] } }""",
        )
        assertEquals("MPTRt_x", InnertubeParser.parseRelatedBrowseId(next))
        assertNull(InnertubeParser.parseRelatedBrowseId(json("{}")))
    }

    private fun twoRow(title: String, browseId: String) = """
        { "musicTwoRowItemRenderer": {
            "title": { "runs": [ { "text": "$title" } ] },
            "navigationEndpoint": { "browseEndpoint": { "browseId": "$browseId" } }
        } }"""

    @Test
    fun relatedPageHasItsShelvesAndArtist() {
        val page = InnertubeParser.parseRelated(
            json(
                """
                { "contents": { "sectionListRenderer": { "contents": [
                  { "musicCarouselShelfRenderer": {
                      "header": { "musicCarouselShelfBasicHeaderRenderer": { "title": { "runs": [ { "text": "Recommended playlists" } ] } } },
                      "contents": [ ${twoRow("Chill", "VLPL1")} ] } },
                  { "musicCarouselShelfRenderer": {
                      "header": { "musicCarouselShelfBasicHeaderRenderer": { "title": { "runs": [ { "text": "Similar artists" } ] } } },
                      "contents": [ ${twoRow("Clairo", "UC1")}, ${twoRow("Men I Trust", "UC2")} ] } },
                  { "musicCarouselShelfRenderer": {
                      "header": { "musicCarouselShelfBasicHeaderRenderer": {
                        "strapline": { "runs": [ { "text": "MORE FROM" } ] },
                        "thumbnail": { "musicThumbnailRenderer": { "thumbnail": { "thumbnails": [ { "url": "https://img/artist.jpg" } ] } } },
                        "title": { "runs": [ { "text": "The Marías", "navigationEndpoint": { "browseEndpoint": { "browseId": "UCmarias",
                          "browseEndpointContextSupportedConfigs": { "browseEndpointContextMusicConfig": { "pageType": "MUSIC_PAGE_TYPE_ARTIST" } } } } } ] } } },
                      "contents": [ ${twoRow("CINEMA", "MPREb_1")} ] } },
                  { "musicDescriptionShelfRenderer": {
                      "header": { "runs": [ { "text": "About the artist" } ] },
                      "description": { "runs": [ { "text": "A duo from Los Angeles." } ] } } }
                ] } } }""",
            ),
        )
        assertEquals(listOf("Recommended playlists", "Similar artists", "The Marías"), page.shelves.map { it.title })
        assertEquals(ShelfLayout.ROUND, page.shelves[1].layout)
        assertEquals("The Marías", page.artist?.name)
        assertEquals("UCmarias", page.artist?.browseId)
        assertEquals("https://img/artist.jpg", page.artist?.thumbnailUrl)
        assertEquals("A duo from Los Angeles.", page.artist?.about)
    }

    @Test
    fun notesFindTheirLines() {
        val meaning = GeniusMeaning.Meaning(
            url = "u", title = "t", artist = "a", about = null,
            notes = listOf(
                GeniusMeaning.Note("All I really want is you, my love", "The hook.", votes = 3),
                GeniusMeaning.Note("Ooh", "Too short to match.", votes = 9),
            ),
        )
        val lines = listOf("All I really want is you", "Something else entirely", "Ooh")
        val byLine = GeniusMeaning.notesByLine(meaning, lines)
        assertEquals(setOf(0), byLine.keys)
        assertEquals("The hook.", byLine[0]?.explanation)
    }
}
