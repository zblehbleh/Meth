package com.meth.music.ui.spicy.canvas

import org.junit.Assert.assertEquals
import org.junit.Test

class LyricsTimingTest {
    @Test
    fun normalPanelUsesItsOwnInterval() {
        assertEquals(1f / 120f, effectiveFrameIntervalS(120f, minGapNanos = 0L), 0.00001f)
        assertEquals(1f / 60f, effectiveFrameIntervalS(null, minGapNanos = 0L), 0.00001f)
    }

    @Test
    fun lowEndSkipKeepsRealTimeOnFastPanels() {
        val interval = effectiveFrameIntervalS(120f, minGapNanos = 33_000_000L)
        assertEquals(0.033f, interval, 0.00001f)
        // A 120 Hz panel draws every fourth callback; that 33.3 ms gap must not be clipped to
        // two panel frames (16.7 ms), or the lyrics run at half speed.
        val delta = frameDeltaSeconds(
            frameTimeNanos = 1_033_333_333L,
            lastFrameTimeNanos = 1_000_000_000L,
            nominalIntervalS = interval,
            resumed = false,
        )
        assertEquals(0.033333332f, delta, 0.00001f)
    }
}
