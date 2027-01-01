package com.meth.music.ui.player

import org.junit.Assert.assertEquals
import org.junit.Test

class IpodTimeTest {

    @Test
    fun `elapsed time reads minutes and seconds, adding hours only when there are any`() {
        assertEquals("0:00", formatIpodTime(0))
        assertEquals("0:31", formatIpodTime(31_000))
        assertEquals("1:42", formatIpodTime(102_000))
        assertEquals("1:01:05", formatIpodTime(3_665_000))
        assertEquals("0:00", formatIpodTime(-3_000))
    }
}
