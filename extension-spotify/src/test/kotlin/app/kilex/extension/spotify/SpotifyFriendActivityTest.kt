package app.kilex.extension.spotify

import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SpotifyFriendActivityTest {
    @Test
    fun `buddylist rows map to app friend activity newest first`() {
        val root = Json.parseToJsonElement(
            """
            {"friends":[
              {"timestamp":1000,"user":{"uri":"spotify:user:old","name":"Old Friend","imageUrl":""},
               "track":{"uri":"spotify:track:1111111111111111111111","name":"Older Song","imageUrl":"https://i.scdn.co/image/old",
                 "album":{"uri":"spotify:album:aaaaaaaaaaaaaaaaaaaaaa","name":"Old Album"},
                 "artist":{"uri":"spotify:artist:aaaaaaaaaaaaaaaaaaaaaa","name":"Old Artist"},
                 "context":{"uri":"spotify:playlist:bbbbbbbbbbbbbbbbbbbbbb","name":"Old Mix"}}},
              {"timestamp":5000,"user":{"uri":"spotify:user:new","name":"New Friend","imageUrl":"https://i.scdn.co/image/u1"},
               "track":{"uri":"spotify:track:2222222222222222222222","name":"New Song","imageUrl":"https://i.scdn.co/image/t2",
                 "artists":[{"uri":"spotify:artist:cccccccccccccccccccccc","name":"One"},{"uri":"spotify:artist:dddddddddddddddddddddd","name":"Two"}]}}
            ]}
            """.trimIndent(),
        )
        val rows = friendActivitiesFrom(root)
        assertEquals(listOf("New Friend", "Old Friend"), rows.map { it.userName })
        val first = rows.first()
        assertEquals("spotify:user:new", first.userId)
        assertEquals("https://i.scdn.co/image/u1", first.userImageUrl)
        assertEquals("2222222222222222222222", first.trackId)
        assertEquals("New Song", first.trackTitle)
        assertEquals("One, Two", first.artist)
        assertEquals(5000L, first.timestampMs)
        assertEquals("Old Mix", rows[1].contextName)
    }

    @Test
    fun `empty or missing buddylist maps to no rows`() {
        assertTrue(friendActivitiesFrom(null).isEmpty())
        assertTrue(friendActivitiesFrom(Json.parseToJsonElement("""{"friends":[]}""")).isEmpty())
    }
}
