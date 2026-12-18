package com.meth.music.playback.audio

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import kotlin.math.sqrt

/** METH: the AI engine's short FFT must give the song back whole when it takes nothing out. */
class VocalProcessorAiTest {

    @After
    fun restore() {
        VocalProcessor.vocals = 1f
        VocalProcessor.engine = VocalProcessor.Engine.SMART
    }

    private fun run(left: (Int) -> Float, right: (Int) -> Float, frames: Int, vocals: Float): Pair<FloatArray, FloatArray> {
        val processor = VocalProcessor()
        processor.configure(44_100, 2)
        VocalProcessor.engine = VocalProcessor.Engine.AI
        VocalProcessor.vocals = vocals
        val block = AudioBlock(2, 256)
        val outL = FloatArray(frames)
        val outR = FloatArray(frames)
        var at = 0
        while (at < frames) {
            val n = minOf(256, frames - at)
            block.reset(n)
            for (i in 0 until n) {
                block.samples[i * 2] = left(at + i)
                block.samples[i * 2 + 1] = right(at + i)
            }
            processor.process(block)
            for (i in 0 until n) {
                outL[at + i] = block.samples[i * 2]
                outR[at + i] = block.samples[i * 2 + 1]
            }
            at += n
        }
        return outL to outR
    }

    @Test
    fun `nearly full voice gives the input back, a fixed 2048 samples late`() {
        val left = { i: Int -> (0.4 * sin(2 * PI * 440 * i / 44_100.0)).toFloat() }
        val right = { i: Int -> (0.3 * sin(2 * PI * 1250 * i / 44_100.0 + 1.0)).toFloat() }
        val (l, r) = run(left, right, 20_000, vocals = 0.9999f)
        val lag = 2048
        var worst = 0f
        for (i in 6_000 until 20_000) {
            worst = maxOf(worst, abs(l[i] - left(i - lag)), abs(r[i] - right(i - lag)))
        }
        assertTrue("worst error $worst", worst < 2e-3f)
    }

    @Test
    fun `no voice takes a centred tone down and leaves a one-sided one`() {
        val centred = { i: Int -> (0.4 * sin(2 * PI * 1000 * i / 44_100.0)).toFloat() }
        val (l, _) = run(centred, centred, 30_000, vocals = 0f)
        val (sideL, _) = run(centred, { 0f }, 30_000, vocals = 0f)
        fun rms(x: FloatArray) = sqrt(x.drop(15_000).sumOf { (it * it).toDouble() } / (x.size - 15_000)).toFloat()
        val input = 0.4f / sqrt(2f)
        assertTrue("centred kept ${rms(l) / input}", rms(l) < input * 0.35f)
        assertEquals(input, rms(sideL), input * 0.1f)
    }
}
