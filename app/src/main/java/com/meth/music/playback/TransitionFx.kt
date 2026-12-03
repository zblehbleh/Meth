package com.meth.music.playback

import com.meth.music.playback.audio.AudioBlock
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * METH Edit AutoMix: the sound effects a listener can put on either side of a transition
 * (after Mochy's Mix It, GPL-3.0, see THIRD_PARTY_NOTICES.md): a reverb wash, lo-fi crush,
 * a 3D orbit, a tape stop, a vinyl backspin and a loop roll.
 *
 * One per sink, inside [TransitionFilterProcessor], on the Float32 route. Idle until [set] is
 * called with a mode: not a sample is touched, and nothing is allocated, before that. The
 * controller drives [set] with the effect's amount 0..1 on every fade tick; this glides it over
 * the block. Effects that play back what was just heard (tape stop, backspin, loop roll) record
 * into a ring from the moment the mode is set, which the controller does at the blend's start.
 */
class TransitionFx {
    @Volatile private var mode = NONE
    @Volatile private var targetAmount = 0f
    @Volatile private var beatSeconds = 0.5f
    @Volatile private var generation = 0
    @Volatile private var pendingRing: FloatArray? = null

    private var seenGeneration = 0
    private var amount = 0f
    private var rate = 0
    private var channels = 0

    // History, for tape stop, backspin and loop roll.
    private var ring = FloatArray(0)
    private var ringFrames = 0
    private var write = 0
    private var recorded = 0
    private var readPos = 0.0
    private var loopStart = 0
    private var loopPhase = 0.0

    // Reverb: four combs and two all-passes per channel (a small Freeverb).
    private var combs = Array(0) { FloatArray(0) }
    private var combPos = IntArray(0)
    private var combStore = FloatArray(0)
    private var allpasses = Array(0) { FloatArray(0) }
    private var allpassPos = IntArray(0)

    // Lo-fi hold, orbit phase.
    private var hold = FloatArray(0)
    private var holdCount = 0
    private var orbitPhase = 0.0

    val isActive: Boolean get() = mode != NONE

    fun configure(sampleRate: Int, channelCount: Int) {
        rate = sampleRate
        channels = channelCount
        hold = FloatArray(channelCount)
        val scale = sampleRate / 44_100.0
        combs = Array(COMB_TUNING.size * channelCount) { i ->
            FloatArray(((COMB_TUNING[i % COMB_TUNING.size] + (i / COMB_TUNING.size) * STEREO_SPREAD) * scale).toInt().coerceAtLeast(1))
        }
        combPos = IntArray(combs.size)
        combStore = FloatArray(combs.size)
        allpasses = Array(ALLPASS_TUNING.size * channelCount) { i ->
            FloatArray(((ALLPASS_TUNING[i % ALLPASS_TUNING.size] + (i / ALLPASS_TUNING.size) * STEREO_SPREAD) * scale).toInt().coerceAtLeast(1))
        }
        allpassPos = IntArray(allpasses.size)
        seenGeneration = generation - 1
    }

    /**
     * Sets the effect: [mode] one of the codes below, [amount] how far into it (0 none, 1 all
     * the way: the tape stopped, the reverb all wet). A new mode starts it fresh. Called off the
     * audio thread; the ring for the effects that need one is allocated here.
     */
    fun set(mode: Int, amount: Float, beatSeconds: Float) {
        if (mode != this.mode) {
            if (mode in NEEDS_RING && rate > 0 && channels > 0) {
                val needed = RING_SECONDS * rate * channels
                if (ring.size < needed) pendingRing = FloatArray(needed)
            }
            this.mode = mode
            generation++
        }
        targetAmount = amount.coerceIn(0f, 1f)
        if (beatSeconds > 0.05f) this.beatSeconds = beatSeconds.coerceAtMost(2f)
    }

    fun park() {
        mode = NONE
        targetAmount = 0f
    }

    fun process(block: AudioBlock) {
        val m = mode
        if (m == NONE || channels < 1 || rate <= 0) return
        val frames = block.frameCount
        if (frames == 0) return
        if (seenGeneration != generation) start()
        val from = amount
        val to = targetAmount
        val step = (to - from) / frames
        val s = block.samples
        when (m) {
            REVERB -> reverb(s, frames, from, step)
            LOFI -> lofi(s, frames, from, step)
            ORBIT -> orbit(s, frames, from, step)
            TAPE_STOP, BACKSPIN, LOOP_ROLL -> fromHistory(m, s, frames, from, step)
        }
        amount = to
    }

    private fun start() {
        seenGeneration = generation
        pendingRing?.let { ring = it; pendingRing = null }
        ringFrames = if (channels > 0) ring.size / channels else 0
        write = 0
        recorded = 0
        readPos = 0.0
        loopStart = 0
        loopPhase = 0.0
        amount = 0f
        combStore.fill(0f)
        combs.forEach { it.fill(0f) }
        allpasses.forEach { it.fill(0f) }
        holdCount = 0
        orbitPhase = 0.0
    }

    // ---- Reverb ----------------------------------------------------------------

    private fun reverb(s: FloatArray, frames: Int, from: Float, step: Float) {
        val ch = channels
        val combsPer = COMB_TUNING.size
        val allPer = ALLPASS_TUNING.size
        var a = from
        for (f in 0 until frames) {
            a += step
            // Wetter and longer as it goes; the dry side drops under it so it reads as a wash.
            val wet = 0.9f * a
            val dry = 1f - 0.6f * a
            val feedback = 0.72f + 0.2f * a
            for (c in 0 until ch) {
                val i = f * ch + c
                val input = s[i] * 0.3f
                var out = 0f
                for (k in 0 until combsPer) {
                    val idx = c * combsPer + k
                    val buf = combs[idx]
                    val p = combPos[idx]
                    val y = buf[p]
                    combStore[idx] = y * 0.8f + combStore[idx] * 0.2f
                    buf[p] = input + combStore[idx] * feedback
                    combPos[idx] = if (p + 1 >= buf.size) 0 else p + 1
                    out += y
                }
                for (k in 0 until allPer) {
                    val idx = c * allPer + k
                    val buf = allpasses[idx]
                    val p = allpassPos[idx]
                    val b = buf[p]
                    buf[p] = out + b * 0.5f
                    out = b - out
                    allpassPos[idx] = if (p + 1 >= buf.size) 0 else p + 1
                }
                s[i] = s[i] * dry + out * wet
            }
        }
    }

    // ---- Lo-fi -----------------------------------------------------------------

    private fun lofi(s: FloatArray, frames: Int, from: Float, step: Float) {
        val ch = channels
        var a = from
        for (f in 0 until frames) {
            a += step
            val bits = 16f - 11f * a
            val levels = (1 shl bits.toInt().coerceIn(4, 16)).toFloat()
            val every = 1 + (a * 7f).toInt()
            val refresh = holdCount <= 0
            if (refresh) holdCount = every
            holdCount--
            for (c in 0 until ch) {
                val i = f * ch + c
                if (refresh) hold[c] = floor(s[i] * levels) / levels
                s[i] = s[i] * (1f - a) + hold[c] * a * 0.9f
            }
        }
    }

    // ---- 3D orbit --------------------------------------------------------------

    private fun orbit(s: FloatArray, frames: Int, from: Float, step: Float) {
        if (channels < 2) return
        val ch = channels
        var a = from
        for (f in 0 until frames) {
            a += step
            // Speeds up as it goes, from one turn every two beats to two a beat.
            val hz = (0.5 + 3.5 * a) / (beatSeconds * 2.0)
            orbitPhase += 2 * PI * hz / rate
            if (orbitPhase > 2 * PI) orbitPhase -= 2 * PI
            val pan = sin(orbitPhase).toFloat() * a
            val left = sqrt((1f - pan) / 2f) * 1.414f
            val right = sqrt((1f + pan) / 2f) * 1.414f
            val i = f * ch
            val mid = (s[i] + s[i + 1]) * 0.5f
            val l = s[i] * (1f - a) + mid * a
            val r = s[i + 1] * (1f - a) + mid * a
            s[i] = l * left
            s[i + 1] = r * right
        }
    }

    // ---- Tape stop, backspin, loop roll ----------------------------------------

    private fun fromHistory(m: Int, s: FloatArray, frames: Int, from: Float, step: Float) {
        val ch = channels
        val size = ringFrames
        if (size == 0) return
        var a = from
        for (f in 0 until frames) {
            a += step
            // Record what the track plays, whatever is heard.
            val w = write
            for (c in 0 until ch) ring[w * ch + c] = s[f * ch + c]
            write = if (w + 1 >= size) 0 else w + 1
            if (recorded < size) recorded++
            if (a <= 0f) {
                // Not started yet: the read head follows the write head.
                readPos = write.toDouble()
                loopStart = write
                loopPhase = 0.0
                continue
            }
            val gain: Float
            when (m) {
                TAPE_STOP -> {
                    val speed = (1.0 - a).coerceAtLeast(0.0)
                    readPos += speed
                    gain = sqrt(speed.toFloat())
                }
                BACKSPIN -> {
                    // A quick hand on the record: forward, then back ever faster.
                    val speed = 1.0 - 4.0 * min(1.0, a * 2.5)
                    readPos += speed
                    gain = (1f - a * a).coerceAtLeast(0f)
                }
                else -> {
                    // A beat, then a half, a quarter and an eighth of one, over and over.
                    val division = when {
                        a < 0.3f -> 1.0
                        a < 0.55f -> 0.5
                        a < 0.8f -> 0.25
                        else -> 0.125
                    }
                    val length = max(1.0, beatSeconds * division * rate)
                    loopPhase += 1.0
                    if (loopPhase >= length) loopPhase -= length
                    readPos = loopStart + loopPhase
                    gain = 1f
                }
            }
            // Never read what has not been recorded, nor wrap onto audio still being written.
            val behind = ((write - readPos) % size + size) % size
            if (behind > recorded) readPos = write - recorded.toDouble() + 1
            val p = ((readPos % size) + size) % size
            val i0 = p.toInt()
            val i1 = if (i0 + 1 >= size) 0 else i0 + 1
            val frac = (p - i0).toFloat()
            for (c in 0 until ch) {
                val v = ring[i0 * ch + c] * (1f - frac) + ring[i1 * ch + c] * frac
                s[f * ch + c] = v * gain
            }
        }
        if (abs(readPos) > 1e12) readPos %= size
    }

    companion object {
        const val NONE = 0
        const val REVERB = 1
        const val LOFI = 2
        const val ORBIT = 3
        const val TAPE_STOP = 4
        const val BACKSPIN = 5
        const val LOOP_ROLL = 6

        /** Effects that only make sense as a song leaves (the rest work both ways). */
        val OUT_ONLY = setOf(TAPE_STOP, BACKSPIN, LOOP_ROLL)
        private val NEEDS_RING = setOf(TAPE_STOP, BACKSPIN, LOOP_ROLL)
        private const val RING_SECONDS = 12
        private val COMB_TUNING = intArrayOf(1116, 1188, 1277, 1356)
        private val ALLPASS_TUNING = intArrayOf(556, 441)
        private const val STEREO_SPREAD = 23
    }
}
