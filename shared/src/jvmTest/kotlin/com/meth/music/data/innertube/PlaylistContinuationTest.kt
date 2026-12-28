package com.meth.music.data.innertube

import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/**
 * Playlist continuation responses can include suggestion shelves and appended
 * actions. Only a real continuation command belongs to the playlist page; a
 * reload token or a sibling shelf token makes the next browse request 400.
 */
class PlaylistContinuationTest {

    private fun row(videoId: String, setVideoId: String) = """
        { "musicResponsiveListItemRenderer": {
          "playlistItemData": { "videoId": "$videoId", "playlistSetVideoId": "$setVideoId" },
          "flexColumns": [
            { "musicResponsiveListItemFlexColumnRenderer": { "text": { "runs": [ { "text": "Song $videoId" } ] } } },
            { "musicResponsiveListItemFlexColumnRenderer": { "text": { "runs": [ { "text": "Artist" } ] } } }
          ]
        } }"""

    private val appendedPage = Json.parseToJsonElement(
        """
        { "onResponseReceivedActions": [ { "appendContinuationItemsAction": { "continuationItems": [
          ${row("aaaaaaaaaaa", "SET1")},
          ${row("bbbbbbbbbbb", "SET2")},
          { "continuationItemRenderer": { "continuationEndpoint": { "continuationCommand": { "token": "PAGE3" } } } }
        ] } } ] }
        """,
    )

    @Test
    fun `an appended continuation page reads as the playlist's next rows`() {
        val page = assertNotNull(InnertubeParser.parsePlaylistShelf(appendedPage))
        assertEquals(listOf("SET1", "SET2"), page.songs.map { it.setVideoId })
        assertEquals("PAGE3", page.continuation)
    }

    @Test
    fun `exhausted playlist ignores suggestion reload token`() {
        val page = Json.parseToJsonElement(
            """
            { "contents": { "twoColumnBrowseResultsRenderer": { "secondaryContents": {
              "musicPlaylistShelfRenderer": {
                "contents": [ ${row("aaaaaaaaaaa", "SET1")} ]
              },
              "musicShelfRenderer": {
                "title": { "runs": [ { "text": "Suggestions" } ] },
                "contents": [ { "continuationItemRenderer": { "continuationEndpoint": {
                  "continuationCommand": { "token": "SUGGESTIONS" }
                } } } ]
              }
            } } } }
            """,
        )
        val shelf = assertNotNull(InnertubeParser.parsePlaylistShelf(page))
        assertEquals(listOf("aaaaaaaaaaa"), shelf.songs.map { it.videoId })
        assertNull(shelf.continuation)
    }

    @Test
    fun `playlist token wins over earlier suggestion token`() {
        val page = Json.parseToJsonElement(
            """
            { "contents": { "twoColumnBrowseResultsRenderer": { "secondaryContents": {
              "musicPlaylistShelfRenderer": {
                "contents": [
                  ${row("aaaaaaaaaaa", "SET1")},
                  { "continuationItemRenderer": { "continuationEndpoint": {
                    "continuationCommand": { "token": "PAGE2" }
                  } } }
                ]
              },
              "musicShelfRenderer": {
                "title": { "runs": [ { "text": "Suggestions" } ] },
                "contents": [ { "continuationItemRenderer": { "continuationEndpoint": {
                  "continuationCommand": { "token": "SUGGEST" }
                } } } ]
              }
            } } } }
            """,
        )
        assertEquals("PAGE2", assertNotNull(InnertubeParser.parsePlaylistShelf(page)).continuation)
    }

    @Test
    fun `reload-only renderer is skipped for a real continuation`() {
        val page = Json.parseToJsonElement(
            """
            { "contents": [
              { "continuationItemRenderer": { "continuationEndpoint": {
                "reloadContinuationData": { "continuation": "RELOAD" }
              } } },
              { "continuationItemRenderer": { "continuationEndpoint": {
                "continuationCommand": { "token": "NEXT" }
              } } }
            ] }
            """,
        )
        assertEquals("NEXT", InnertubeParser.continuationToken(page))
    }
}
