package com.meth.music.playback.audio

import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

class VocalProcessorTest {

    @After
    fun tearDown() {
        VocalProcessor.vocals = 1f
        VocalProcessor.engine = VocalProcessor.Engine.SMART
    }

    private fun block(frames: Int, left: (Int) -> Float, right: (Int) -> Float) = AudioBlock(2, frames).apply {
        reset(frames)
        for (i in 0 until frames) {
            samples[i * 2] = left(i)
            samples[i * 2 + 1] = right(i)
        }
    }

    private fun tone(hz: Double, i: Int) = (0.5 * sin(2 * PI * hz * i / 48_000)).toFloat()

    @Test
    fun fullVocalsLeavesSamplesUntouched() {
        val p = VocalProcessor().apply { configure(48_000, 2) }
        val b = block(1024, { tone(440.0, it) }, { tone(330.0, it) })
        val before = b.samples.copyOf()
        p.process(b)
        assertArrayEquals(before, b.samples, 0f)
    }

    @Test
    fun classicKaraokeRemovesACentredVoiceAndKeepsTheSides() {
        VocalProcessor.vocals = 0f
        VocalProcessor.engine = VocalProcessor.Engine.CLASSIC
        val p = VocalProcessor().apply { configure(48_000, 2) }
        // Centred "voice": same in both ears. Settle the glide first.
        repeat(4) { n -> p.process(block(4096, { tone(440.0, it + n * 4096) }, { tone(440.0, it + n * 4096) })) }
        val centred = block(4096, { tone(440.0, it + 4 * 4096) }, { tone(440.0, it + 4 * 4096) })
        p.process(centred)
        assertTrue(centred.samples.maxOf { abs(it) } < 0.01f)
        // A wide sound (left only) keeps its side part.
        val wide = block(4096, { tone(440.0, it) }, { 0f })
        p.process(wide)
        assertTrue(wide.samples.maxOf { abs(it) } > 0.2f)
    }

    @Test
    fun bandKaraokeKeepsCentredBass() {
        VocalProcessor.vocals = 0f
        VocalProcessor.engine = VocalProcessor.Engine.BAND
        val p = VocalProcessor().apply { configure(48_000, 2) }
        repeat(4) { n -> p.process(block(4096, { tone(40.0, it + n * 4096) }, { tone(40.0, it + n * 4096) })) }
        val bass = block(4096, { tone(40.0, it + 4 * 4096) }, { tone(40.0, it + 4 * 4096) })
        p.process(bass)
        assertTrue(bass.samples.maxOf { abs(it) } > 0.35f)
        // One continuous tone, as music is: a restart at every block would be a click of its own.
        repeat(3) { n -> p.process(block(4096, { tone(1000.0, it + n * 4096) }, { tone(1000.0, it + n * 4096) })) }
        val voice = block(4096, { tone(1000.0, it + 3 * 4096) }, { tone(1000.0, it + 3 * 4096) })
        p.process(voice)
        assertTrue(voice.samples.maxOf { abs(it) } < 0.12f)
    }
}
