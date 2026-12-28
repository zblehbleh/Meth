package com.my.kizzy.rpc

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DiscordSpotifyConnectionTest {

    @Test
    fun readsSpotifyConnectionAndItsActivityFlag() {
        val parsed = parseSpotifyConnection(
            """[
                {"id":"steam-1","type":"steam","show_activity":true},
                {"id":"spotify-123","type":"spotify","show_activity":true}
            ]""",
        )
        assertEquals("spotify-123", parsed?.id)
        assertEquals(true, parsed?.showsActivity)
    }

    @Test
    fun readsFalseActivityAndMissingSpotifyConnection() {
        assertFalse(parseSpotifyConnection("""[{"id":"s","type":"spotify","show_activity":false}]""")!!.showsActivity!!)
        assertNull(parseSpotifyConnection("""[{"id":"x","type":"github"}]"""))
        assertNull(parseSpotifyConnection("not json"))
    }

    @Test
    fun missingShowActivityStaysUnknown() {
        val parsed = parseSpotifyConnection("""[{"id":"s","type":"spotify"}]""")!!
        assertEquals("s", parsed.id)
        assertTrue(parsed.showsActivity == null)
    }
}

class DiscordSpotifyActivityTest {

    @Test
    fun patchResponseAcceptsConnectionObjectOrArray() {
        val one = """{"id":"spotify-123","type":"spotify","show_activity":false}"""
        assertEquals(false, DiscordSpotifyActivity.parseUpdated(one)?.showsActivity)
        assertEquals(false, DiscordSpotifyActivity.parseUpdated("[$one]")?.showsActivity)
        assertNull(DiscordSpotifyActivity.parseUpdated(""))
        assertNull(DiscordSpotifyActivity.parseUpdated("""{"type":"github","id":"x"}"""))
    }
}
