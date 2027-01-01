package com.meth.music.data.sources

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MonochromeSessionTest {

    private val token = "1800000000.AbbuiW-VZLYQ.aaAoIGYNXNCvRPpJQ6CBsOg0Qi6R1NvmYTZSMndzKss"

    @Test
    fun `keeps a valid token and its seconds expiry`() {
        assertEquals(token to 1_800_000_000L, MonochromeSession.parse(token, "1800000000", nowSec = 1_799_990_000L))
    }

    @Test
    fun `normalises a millisecond expiry`() {
        assertEquals(token to 1_800_000_000L, MonochromeSession.parse(token, "1800000000000", nowSec = 1_799_990_000L))
    }

    @Test
    fun `adds the session to a stream URL`() {
        assertEquals(
            "https://tracks.monochrome.st/track/1?s=$token",
            MonochromeSession.append("https://tracks.monochrome.st/track/1", token),
        )
        assertEquals(
            "https://tracks.monochrome.st/track/1?q=lossless&s=$token",
            MonochromeSession.append("https://tracks.monochrome.st/track/1?q=lossless", token),
        )
    }

    @Test
    fun `drops an expired or malformed token`() {
        assertNull(MonochromeSession.parse(token, "1700000000", nowSec = 1_799_990_000L))
        assertNull(MonochromeSession.parse("not-a-token", "1800000000", nowSec = 1_799_990_000L))
    }
}
