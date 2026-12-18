package com.meth.music.playback.audio

import androidx.media3.common.C
import com.meth.music.playback.AiSing
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * METH: "Sing". Turns the lead voice down by turning down what sits in the middle of the
 * stereo mix, where the singer almost always is. Not AI: plain filters, cheap and offline.
 *
 * The signal is split into mid (L+R)/2, what both sides share, and side (L-R)/2, what differs.
 * Three engines decide how much of the mid goes:
 * - [Engine.CLASSIC]: all of it. Strongest, but the bass and kick drum (also in the middle)
 *   go with it.
 * - [Engine.BAND]: only the voice's range of the mid (about 150 Hz to 7 kHz), so bass and
 *   cymbals stay.
 * - [Engine.SMART]: the band, but only as far as that band really is centred (a voice) rather
 *   than spread wide (instruments), and some of the band's wide sound is added back so the
 *   music doesn't go thin.
 *
 * [vocals] (1 = all of the voice, 0 = none) is shared by both players, like the reverb, and
 * glides to a new value over a few milliseconds, so a change is heard at once with no click.
 * At 1 it returns before touching a sample, so normal listening stays bit-for-bit.
 * Mono and surround streams are left alone: there is no middle to find.
 *
 * METH: [Engine.AI] works on the sound's pitches instead (a short FFT, 2048 points, about 45 ms
 * late): where [AiSing] has mapped the song, each pitch band is turned down by how much of it
 * the model heard as voice; where it has not yet, by how alike the left and right are there
 * (a centred singer), within the voice's range. It runs only while AI is picked and the voice
 * is turned down.
 */
class VocalProcessor : FloatAudioProcessor {

    enum class Engine { CLASSIC, BAND, SMART, AI }

    /** METH: where in the song the next block starts (µs), set by the sink; [C.TIME_UNSET] when unknown. */
    @Volatile var trackTimeUs: Long = C.TIME_UNSET

    /** METH: the map of the song before a gapless change, never used for the song after it. */
    @Volatile private var staleMask: AiSing.Mask? = null

    fun onStreamBoundary() {
        staleMask = AiSing.current
    }

    // ---- METH: the AI engine's short FFT ----
    private val window = FloatArray(FFT_SIZE) { kotlin.math.sqrt(0.5 - 0.5 * cos(2 * PI * it / FFT_SIZE)).toFloat() }
    private val inL = FloatArray(FFT_SIZE)
    private val inR = FloatArray(FFT_SIZE)
    private val outL = FloatArray(HOP)
    private val outR = FloatArray(HOP)
    private val accL = FloatArray(FFT_SIZE)
    private val accR = FloatArray(FFT_SIZE)
    private val re = FloatArray(FFT_SIZE)
    private val im = FloatArray(FFT_SIZE)
    private val gains = FloatArray(FFT_SIZE / 2 + 1) { 1f }
    private var binBand = IntArray(FFT_SIZE / 2 + 1) { -1 }
    private var binVoice = BooleanArray(FFT_SIZE / 2 + 1)
    private var rover = LATENCY
    private var spectralOn = false
    private var spectralCurrent = 1f

    private fun clearSpectral() {
        inL.fill(0f); inR.fill(0f); outL.fill(0f); outR.fill(0f); accL.fill(0f); accR.fill(0f)
        gains.fill(1f)
        rover = LATENCY
    }

    private fun processSpectral(block: AudioBlock, target: Float) {
        if (!spectralOn) {
            clearSpectral()
            spectralCurrent = current
            spectralOn = true
        }
        val start = trackTimeUs
        if (start != C.TIME_UNSET) AiSing.playheadUs = start
        val samples = block.samples
        for (frame in 0 until block.frameCount) {
            val i = frame * 2
            inL[rover] = samples[i]
            inR[rover] = samples[i + 1]
            samples[i] = outL[rover - LATENCY]
            samples[i + 1] = outR[rover - LATENCY]
            rover++
            if (rover >= FFT_SIZE) {
                rover = LATENCY
                spectralCurrent += (target - spectralCurrent) * FRAME_GLIDE
                val centreUs = if (start == C.TIME_UNSET) C.TIME_UNSET
                else start + ((frame - FFT_SIZE / 2) * 1_000_000L) / sampleRate
                spectralFrame(1f - spectralCurrent, centreUs)
            }
        }
        current = spectralCurrent
    }

    private fun spectralFrame(cut: Float, centreUs: Long) {
        val n = FFT_SIZE
        for (k in 0 until n) {
            re[k] = inL[k] * window[k]
            im[k] = inR[k] * window[k]
        }
        fft(re, im, false)
        val mask = AiSing.current?.takeIf { it !== staleMask }
        var f0 = -1
        var frac = 0f
        if (mask != null && centreUs != C.TIME_UNSET && centreUs >= 0) {
            val at = centreUs / 1_000_000.0 * AiSing.FRAME_RATE
            val base = at.toInt()
            if (base + 1 < mask.frames && mask.known[base] && mask.known[base + 1]) {
                f0 = base
                frac = (at - base).toFloat()
            }
        }
        val half = n / 2
        for (k in 0..half) {
            val band = binBand[k]
            val voice: Float = if (f0 >= 0 && band >= 0 && mask != null) {
                val a = (mask.values[f0 * AiSing.BANDS + band].toInt() and 0xFF) / 255f
                val b = (mask.values[(f0 + 1) * AiSing.BANDS + band].toInt() and 0xFF) / 255f
                (a + (b - a) * frac) * AI_STRENGTH
            } else if (f0 < 0 && binVoice[k]) {
                // Not mapped yet: how alike left and right are here (1: a centred sound).
                val nk = if (k == 0 || k == half) k else n - k
                val lr = (re[k] + re[nk]) * 0.5f; val li = (im[k] - im[nk]) * 0.5f
                val rr = (im[k] + im[nk]) * 0.5f; val ri = -(re[k] - re[nk]) * 0.5f
                val dot = lr * rr + li * ri
                val power = lr * lr + li * li + rr * rr + ri * ri + 1e-12f
                val alike = (2f * dot / power).coerceIn(0f, 1f)
                alike * alike * alike * alike * CENTRE_STRENGTH
            } else 0f
            val wanted = 1f - cut * voice.coerceIn(0f, 1f)
            // A little memory, so a gain doesn't flutter frame to frame.
            gains[k] += (wanted - gains[k]) * GAIN_SMOOTH
        }
        for (k in 0..half) {
            val g = gains[k]
            re[k] *= g; im[k] *= g
            if (k in 1 until half) { re[n - k] *= g; im[n - k] *= g }
        }
        fft(re, im, true)
        val scale = OLA_SCALE / n
        for (k in 0 until n) {
            accL[k] += re[k] * window[k] * scale
            accR[k] += im[k] * window[k] * scale
        }
        System.arraycopy(accL, 0, outL, 0, HOP)
        System.arraycopy(accR, 0, outR, 0, HOP)
        System.arraycopy(accL, HOP, accL, 0, n - HOP)
        System.arraycopy(accR, HOP, accR, 0, n - HOP)
        accL.fill(0f, n - HOP, n)
        accR.fill(0f, n - HOP, n)
        System.arraycopy(inL, HOP, inL, 0, LATENCY)
        System.arraycopy(inR, HOP, inR, 0, LATENCY)
    }

    /** In-place radix-2 FFT; [inverse] leaves the 1/n to the caller. */
    private fun fft(x: FloatArray, y: FloatArray, inverse: Boolean) {
        val n = x.size
        var j = 0
        for (i in 1 until n) {
            var bit = n shr 1
            while (j and bit != 0) { j = j xor bit; bit = bit shr 1 }
            j = j xor bit
            if (i < j) {
                val tx = x[i]; x[i] = x[j]; x[j] = tx
                val ty = y[i]; y[i] = y[j]; y[j] = ty
            }
        }
        var len = 2
        while (len <= n) {
            val step = n / len
            val halfLen = len / 2
            var i = 0
            while (i < n) {
                for (k in 0 until halfLen) {
                    val c = cosTable[k * step]
                    val s = if (inverse) sinTable[k * step] else -sinTable[k * step]
                    val a = i + k; val b = a + halfLen
                    val xr = x[b] * c - y[b] * s
                    val xi = x[b] * s + y[b] * c
                    x[b] = x[a] - xr; y[b] = y[a] - xi
                    x[a] += xr; y[a] += xi
                }
                i += len
            }
            len = len shl 1
        }
    }

    /** A 2nd-order filter (RBJ cookbook), one state per signal it runs on. */
    private class Biquad {
        var b0 = 1f; var b1 = 0f; var b2 = 0f; var a1 = 0f; var a2 = 0f
        private var x1 = 0f; private var x2 = 0f; private var y1 = 0f; private var y2 = 0f

        fun set(highPass: Boolean, hz: Double, sampleRate: Int) {
            val w = 2 * PI * hz.coerceAtMost(sampleRate * 0.45) / sampleRate
            val alpha = sin(w) / (2 * sqrt(0.5))
            val c = cos(w)
            val a0 = 1 + alpha
            if (highPass) {
                b0 = ((1 + c) / 2 / a0).toFloat(); b1 = (-(1 + c) / a0).toFloat(); b2 = b0
            } else {
                b0 = ((1 - c) / 2 / a0).toFloat(); b1 = ((1 - c) / a0).toFloat(); b2 = b0
            }
            a1 = (-2 * c / a0).toFloat(); a2 = ((1 - alpha) / a0).toFloat()
        }

        fun run(x: Float): Float {
            val y = b0 * x + b1 * x1 + b2 * x2 - a1 * y1 - a2 * y2
            x2 = x1; x1 = x; y2 = y1; y1 = y
            return y
        }

        fun clear() { x1 = 0f; x2 = 0f; y1 = 0f; y2 = 0f }
    }

    // For the mid and the side: the bass below the voice (two low-passes) and the air above it
    // (two high-passes). The voice range is what is left of the signal once those two are taken
    // away, so fading it and adding the rest back cancels exactly, with no echo of the voice.
    private val midFilters = Array(4) { Biquad() }
    private val sideFilters = Array(4) { Biquad() }
    private var sampleRate = 0
    private var channels = 0
    private var glide = 0f
    private var envelope = 0f
    private var current = 1f
    private var midEnergy = 0f
    private var sideEnergy = 0f
    private var presence = 0f

    override fun configure(sampleRate: Int, channelCount: Int) {
        this.sampleRate = sampleRate
        channels = channelCount
        if (sampleRate <= 0) return
        for (bank in arrayOf(midFilters, sideFilters)) {
            bank[0].set(false, LOW_HZ, sampleRate)
            bank[1].set(false, LOW_HZ, sampleRate)
            bank[2].set(true, HIGH_HZ, sampleRate)
            bank[3].set(true, HIGH_HZ, sampleRate)
        }
        glide = 1f - exp(-1f / (GLIDE_SECONDS * sampleRate))
        binBand = IntArray(FFT_SIZE / 2 + 1) { AiSing.bandOf(it.toDouble() * sampleRate / FFT_SIZE) }
        binVoice = BooleanArray(FFT_SIZE / 2 + 1) { (it.toDouble() * sampleRate / FFT_SIZE) in LOW_HZ..HIGH_HZ }
        spectralOn = false
        envelope = 1f - exp(-1f / (DETECTOR_SECONDS * sampleRate))
        flush()
    }

    /** The voice range of [x]: [x] without its bass and its air. */
    private fun band(bank: Array<Biquad>, x: Float): Float = x - bank[1].run(bank[0].run(x)) - bank[3].run(bank[2].run(x))

    override fun process(block: AudioBlock) {
        val target = vocals.coerceIn(0f, 1f)
        if (block.frameCount == 0 || block.channelCount != 2 || channels != 2 || sampleRate <= 0) return
        val engine = engine
        if (target >= 1f && current >= 0.9995f) {
            current = 1f
            spectralOn = false
            return
        }
        if (engine == Engine.AI) {
            processSpectral(block, target)
            return
        }
        spectralOn = false
        val samples = block.samples
        for (frame in 0 until block.frameCount) {
            current += (target - current) * glide
            val cut = 1f - current
            val i = frame * 2
            val l = samples[i]
            val r = samples[i + 1]
            val mid = (l + r) * 0.5f
            var side = (l - r) * 0.5f
            val newMid: Float
            when (engine) {
                Engine.CLASSIC -> newMid = mid * current
                Engine.BAND -> newMid = mid - band(midFilters, mid) * cut
                Engine.SMART, Engine.AI -> {
                    val midBand = band(midFilters, mid)
                    val sideBand = band(sideFilters, side)
                    midEnergy += (midBand * midBand - midEnergy) * envelope
                    sideEnergy += (sideBand * sideBand - sideEnergy) * envelope
                    // How centred the voice range is right now: 0 when it is as wide as it is
                    // centred (instruments), 1 when it is clearly in the middle (a singer).
                    val ratio = midEnergy / (sideEnergy + 1e-9f)
                    val wanted = ((ratio - SMART_FLOOR) / (SMART_FULL - SMART_FLOOR)).coerceIn(0f, 1f)
                    presence += (wanted - presence) * envelope
                    val amount = cut * presence
                    newMid = mid - midBand * amount
                    // Side makeup: some of the band's wide sound back, to replace what was taken.
                    side += sideBand * amount * MAKEUP
                }
            }
            samples[i] = newMid + side
            samples[i + 1] = newMid - side
        }
    }

    override fun flush() {
        spectralOn = false
        midFilters.forEach { it.clear() }
        sideFilters.forEach { it.clear() }
        midEnergy = 0f
        sideEnergy = 0f
        presence = 0f
    }

    override fun reset() {
        sampleRate = 0
        channels = 0
        current = 1f
        flush()
    }

    val isActive: Boolean get() = vocals < 1f || current < 1f

    companion object {
        /** 1 = the song as it is; 0 = as little voice as the engine can take out. */
        @Volatile
        var vocals: Float = 1f

        @Volatile
        var engine: Engine = Engine.SMART

        private const val LOW_HZ = 150.0
        private const val HIGH_HZ = 7_000.0
        private const val GLIDE_SECONDS = 0.03f
        private const val DETECTOR_SECONDS = 0.08f
        private const val SMART_FLOOR = 1.2f
        private const val SMART_FULL = 4f
        private const val MAKEUP = 0.6f

        // METH: the AI engine.
        private const val FFT_SIZE = 2048
        private const val HOP = FFT_SIZE / 4
        private const val LATENCY = FFT_SIZE - HOP
        /** sqrt-Hann in and out is a Hann, which at a quarter hop adds up to 2. */
        private const val OLA_SCALE = 0.5f
        private const val FRAME_GLIDE = 0.35f
        private const val GAIN_SMOOTH = 0.6f
        private const val AI_STRENGTH = 1.15f
        private const val CENTRE_STRENGTH = 0.9f
        private val cosTable = FloatArray(FFT_SIZE / 2) { cos(2 * PI * it / FFT_SIZE).toFloat() }
        private val sinTable = FloatArray(FFT_SIZE / 2) { sin(2 * PI * it / FFT_SIZE).toFloat() }
    }
}
