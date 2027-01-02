package com.meth.music.data

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.OffsetDateTime
import java.util.Locale

class GigsTest {

    private val now = OffsetDateTime.parse("2026-12-31T00:00:00Z")

    private fun items(json: String): JsonArray = Json.parseToJsonElement(json) as JsonArray

    @Test
    fun `normalizes credits and splits multiple artists`() {
        assertEquals("the weeknd", GigsRepository.normalize("  The  Weeknd! "))
        val artists = GigsRepository.artistsFrom(
            listOf(
                com.meth.music.data.stats.TrackEntry(id = "1", artist = "Metallica"),
                com.meth.music.data.stats.TrackEntry(id = "2", artist = "Cheema Y & Gur Sidhu"),
            ),
        )
        assertTrue(artists.containsAll(setOf("metallica", "cheema y", "gur sidhu")))
    }

    @Test
    fun `parses events with a lineup and drops ones without or in the past`() {
        val parsed = GigsRepository.parse(
            items(
                """
                [
                  {"title":"Live","venue":"Sphere","city":"Las Vegas","startsAt":"2027-02-01T20:00:00Z","timezone":"America/Los_Angeles","lineup":["Metallica"],"imageUrl":"https://i/1","ticketUrl":"https://t/1","webUrl":"https://w/1"},
                  {"title":"Club night","venue":"Bar","city":"Berlin","startsAt":"2027-02-02T20:00:00Z","lineup":[]},
                  {"title":"Old","venue":"Hall","city":"Berlin","startsAt":"2026-01-02T20:00:00Z","lineup":["Metallica"]}
                ]
                """,
            ),
            now,
        )
        assertEquals(1, parsed.size)
        assertEquals("Metallica", parsed.single().artist)
        assertEquals("https://t/1", parsed.single().ticketUrl)
    }

    @Test
    fun `a shelf needs a city, a ticket link and three shows`() {
        val gigs = (1..3).map { day ->
            Gig(
                artist = "Metallica",
                title = "Show $day",
                venue = "Sphere",
                city = "Las Vegas",
                startsAt = OffsetDateTime.parse("2027-02-0${day}T20:00:00Z"),
                timezone = "America/Los_Angeles",
                imageUrl = "https://i/$day",
                ticketUrl = "https://t/$day",
                webUrl = null,
            )
        }
        assertNull(gigShelf("", gigs, Locale.US))
        assertNull(gigShelf("Las Vegas", gigs.take(2), Locale.US))

        val shelf = gigShelf("Las Vegas", gigs, Locale.US)
        assertNotNull(shelf)
        assertEquals("Near you · Las Vegas", shelf!!.title)
        assertEquals(3, shelf.items.size)
        assertEquals("https://t/1", shelf.items.first().webUrl)
        assertTrue(shelf.items.first().subtitle.contains("Mon, Feb 1"))
    }

    @Test
    fun `shows without any way to open them are not cards`() {
        val gigs = (1..3).map { day ->
            Gig(
                artist = "A",
                title = "Show $day",
                venue = "V",
                city = "C",
                startsAt = OffsetDateTime.parse("2027-02-0${day}T20:00:00Z"),
                timezone = null,
                imageUrl = null,
                ticketUrl = null,
                webUrl = null,
            )
        }
        assertNull(gigShelf("C", gigs, Locale.US))
    }
}
