package com.meth.music.data.lyrics

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StreamedLyricsTest {

    @Test
    fun `keeps word timings through a round trip`() {
        val lines = listOf(
            LyricLine(0L, "hello", words = listOf(LyricWord(0L, 900L, "hello"))),
            LyricLine(2_000L, "world", words = listOf(LyricWord(2_000L, 2_900L, "world"))),
        )
        val text = StreamedLyrics.format(lines)
        val back = StreamedLyrics.parse(text)
        assertEquals(listOf("hello", "world"), back?.map { it.text })
        assertTrue(back!!.all { it.isWordSynced })
    }

    @Test
    fun `plain lyrics come back as plain lines`() {
        val text = StreamedLyrics.format(listOf(LyricLine(0L, "one"), LyricLine(0L, "two")))
        assertEquals(listOf("one", "two"), StreamedLyrics.parse(text)?.map { it.text })
    }

    @Test
    fun `nothing worth keeping formats as empty`() {
        assertEquals("", StreamedLyrics.format(emptyList()))
    }

    @Test
    fun `an empty answer parses as null rather than a blank page`() {
        assertEquals(null, StreamedLyrics.parse("   \n\n "))
        assertEquals(null, StreamedLyrics.parse("[ar:Someone]"))
    }
}
