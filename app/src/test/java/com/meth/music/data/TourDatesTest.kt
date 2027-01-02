package com.meth.music.data

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.OffsetDateTime

class TourDatesTest {

    private fun root(events: String): JsonObject =
        Json.parseToJsonElement("""{"events":$events}""") as JsonObject

    @Test
    fun `parses shows in order and drops the past`() {
        val parsed = TourDatesRepository.parseEvents(
            root(
                """
                [
                  {"title":"Later","venue":"Arena","city":"Berlin","countryCode":"DE","startsAt":"2027-03-02T20:00:00.000Z","ticketUrl":"https://t/2","webUrl":"https://w/2"},
                  {"title":"Past","venue":"Club","city":"Paris","countryCode":"FR","startsAt":"2026-01-01T20:00:00.000Z"},
                  {"title":"Sooner","venue":"Hall","city":"London","countryCode":"GB","startsAt":"2027-02-01T20:00:00.000Z","webUrl":"https://w/1"}
                ]
                """,
            ),
            now = OffsetDateTime.parse("2026-12-31T00:00:00Z"),
        )
        assertEquals(listOf("Sooner", "Later"), parsed.map { it.title })
        assertEquals("https://w/1", parsed.first().webUrl)
        assertEquals(null, parsed.first().ticketUrl)
    }

    @Test
    fun `shows the venue's own clock, not the phone's`() {
        val parsed = TourDatesRepository.parseEvents(
            root(
                """[{"title":"Show","venue":"Sphere","city":"Las Vegas","startsAt":"2027-01-29T04:30:00.000Z","timezone":"America/Los_Angeles"}]""",
            ),
            now = OffsetDateTime.parse("2026-12-31T00:00:00Z"),
        )
        val previous = java.util.Locale.getDefault()
        java.util.Locale.setDefault(java.util.Locale.US)
        try {
            assertEquals("Thu · 8:30 PM", parsed.single().timeLabel())
        } finally {
            java.util.Locale.setDefault(previous)
        }
    }

    @Test
    fun `drops multi-day ticket bundles`() {
        val parsed = TourDatesRepository.parseEvents(
            root(
                """
                [
                  {"title":"Show","venue":"Sphere","city":"Las Vegas","startsAt":"2027-02-01T20:00:00Z"},
                  {"title":"Band 2-Day Ticket (2/1 & 2/3) Cannot Split","venue":"Sphere","city":"Las Vegas","startsAt":"2027-02-02T20:00:00Z"}
                ]
                """,
            ),
            now = OffsetDateTime.parse("2026-12-31T00:00:00Z"),
        )
        assertEquals(listOf("Show"), parsed.map { it.title })
    }

    @Test
    fun `keeps at most three shows`() {
        val events = (1..5).joinToString(",") {
            """{"title":"Show $it","venue":"V","city":"C","startsAt":"2027-02-0${it}T20:00:00Z"}"""
        }
        val parsed = TourDatesRepository.parseEvents(
            root("[$events]"),
            now = OffsetDateTime.parse("2026-12-31T00:00:00Z"),
        )
        assertEquals(3, parsed.size)
        assertTrue(parsed.first().title == "Show 1")
    }
}
