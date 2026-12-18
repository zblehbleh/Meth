package com.meth.music.data.sources

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** METH: reading Monochrome's answers, and telling a FLAC file from anything else. */
class MonochromeSourceTest {

    private fun flacHead(b10: Int, b11: Int, b12: Int, b13: Int): ByteArray {
        val bytes = ByteArray(42)
        "fLaC".forEachIndexed { i, c -> bytes[i] = c.code.toByte() }
        bytes[4] = 0x80.toByte(); bytes[7] = 0x22
        bytes[8 + 10] = b10.toByte(); bytes[8 + 11] = b11.toByte()
        bytes[8 + 12] = b12.toByte(); bytes[8 + 13] = b13.toByte()
        return bytes
    }

    @Test
    fun cdQualityFlac() {
        val info = MonochromeSource.flacInfo(flacHead(0x0A, 0xC4, 0x42, 0xF0))
        assertEquals(44_100, info?.sampleRate)
        assertEquals(16, info?.bitsPerSample)
    }

    @Test
    fun hiResFlac() {
        val info = MonochromeSource.flacInfo(flacHead(0x17, 0x70, 0x03, 0x70))
        assertEquals(96_000, info?.sampleRate)
        assertEquals(24, info?.bitsPerSample)
    }

    @Test
    fun aacIsNotFlac() {
        // An MP4/AAC file starts with a box size and "ftyp".
        val mp4 = byteArrayOf(0, 0, 0, 0x20) + "ftypM4A ".encodeToByteArray()
        assertNull(MonochromeSource.flacInfo(mp4))
        assertNull(MonochromeSource.flacInfo(ByteArray(0)))
    }

    @Test
    fun searchAnswer() {
        val found = MonochromeSource.tracksIn(
            """{"tracks":[
                {"trackId":"123","title":"Song","artistNames":["A","B"],"albumTitle":"Album","duration":215000,"artwork":"https://x/a.jpg"},
                {"trackId":"9","title":"Locked","artistNames":["C"],"playable":false},
                {"title":"No id"}
            ]}""",
        )
        assertEquals(1, found.size)
        assertEquals("123", found[0].id)
        assertEquals("A, B", found[0].artist)
        assertEquals("Album", found[0].album)
        assertEquals(215, found[0].durationSec)
        assertEquals(emptyList<Any>(), MonochromeSource.tracksIn("not json"))
    }
}
