package com.meth.music.ui

import com.meth.music.ui.components.formatPosition
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeResumeTest {

    @Test
    fun `shows only for a restored queue that has not started`() {
        assertTrue(showResume(dismissed = false, started = false, isPlaying = false, hasSong = true, hasQueue = true))
        assertFalse(showResume(dismissed = true, started = false, isPlaying = false, hasSong = true, hasQueue = true))
        assertFalse(showResume(dismissed = false, started = true, isPlaying = false, hasSong = true, hasQueue = true))
        assertFalse(showResume(dismissed = false, started = false, isPlaying = true, hasSong = true, hasQueue = true))
        assertFalse(showResume(dismissed = false, started = false, isPlaying = false, hasSong = false, hasQueue = true))
        assertFalse(showResume(dismissed = false, started = false, isPlaying = false, hasSong = true, hasQueue = false))
    }

    @Test
    fun `position reads as minutes and seconds, and hours only when there are any`() {
        assertEquals("0:00", formatPosition(0))
        assertEquals("1:42", formatPosition(102_000))
        assertEquals("4:05", formatPosition(245_000))
        assertEquals("1:01:05", formatPosition(3_665_000))
        assertEquals("0:00", formatPosition(-5_000))
    }
}
