package com.meth.music.playback.audio

/**
 * METH: the room for "slowed + reverb". A small Freeverb (Jezar's public-domain design): four
 * damped comb filters and two all-pass filters a channel, the right side spread a little from
 * the left. [amount] is shared by both players (so a crossfade keeps the same room) and set by
 * [com.meth.music.playback.SongSound]. At 0 it returns before touching a sample, so a song
 * without it stays bit-for-bit as it was.
 */
class ReverbProcessor : FloatAudioProcessor {

    private class Comb(size: Int) {
        val buffer = FloatArray(size.coerceAtLeast(1))
        var index = 0
        var store = 0f
        fun process(input: Float, feedback: Float, damp: Float): Float {
            val output = buffer[index]
            store = output * (1 - damp) + store * damp
            buffer[index] = input + store * feedback
            if (++index >= buffer.size) index = 0
            return output
        }
        fun clear() { buffer.fill(0f); store = 0f; index = 0 }
    }

    private class AllPass(size: Int) {
        val buffer = FloatArray(size.coerceAtLeast(1))
        var index = 0
        fun process(input: Float): Float {
            val buffered = buffer[index]
            val output = buffered - input
            buffer[index] = input + buffered * ALLPASS_FEEDBACK
            if (++index >= buffer.size) index = 0
            return output
        }
        fun clear() { buffer.fill(0f); index = 0 }
    }

    private var combs: Array<Array<Comb>> = emptyArray()
    private var allPasses: Array<Array<AllPass>> = emptyArray()
    private var channels = 0

    override fun configure(sampleRate: Int, channelCount: Int) {
        channels = channelCount
        if (sampleRate <= 0 || channelCount !in 1..2) {
            combs = emptyArray()
            allPasses = emptyArray()
            return
        }
        val scale = sampleRate / 44_100f
        combs = Array(channelCount) { ch ->
            Array(COMB_TUNING.size) { Comb(((COMB_TUNING[it] + ch * STEREO_SPREAD) * scale).toInt()) }
        }
        allPasses = Array(channelCount) { ch ->
            Array(ALLPASS_TUNING.size) { AllPass(((ALLPASS_TUNING[it] + ch * STEREO_SPREAD) * scale).toInt()) }
        }
    }

    override fun process(block: AudioBlock) {
        val wet = amount
        if (wet <= 0f || block.frameCount == 0 || combs.isEmpty() || block.channelCount != channels) return
        val dry = 1f - DRY_DUCK * wet
        val wetGain = WET_SCALE * wet
        val samples = block.samples
        val stride = block.channelCount
        for (frame in 0 until block.frameCount) {
            val base = frame * stride
            // Both sides hear the same mono feed, as Freeverb does; the spread makes them differ.
            var mono = 0f
            for (ch in 0 until stride) mono += samples[base + ch]
            val input = mono / stride * INPUT_GAIN
            for (ch in 0 until stride) {
                var out = 0f
                for (comb in combs[ch]) out += comb.process(input, ROOM_FEEDBACK, DAMPING)
                for (pass in allPasses[ch]) out = pass.process(out)
                samples[base + ch] = samples[base + ch] * dry + out * wetGain
            }
        }
    }

    override fun flush() {
        combs.forEach { side -> side.forEach { it.clear() } }
        allPasses.forEach { side -> side.forEach { it.clear() } }
    }

    override fun reset() {
        combs = emptyArray()
        allPasses = emptyArray()
        channels = 0
    }

    val isActive: Boolean get() = amount > 0f

    companion object {
        /** 0 = off, 1 = a big wet room. */
        @Volatile
        var amount: Float = 0f

        private val COMB_TUNING = intArrayOf(1116, 1188, 1277, 1356)
        private val ALLPASS_TUNING = intArrayOf(556, 441)
        private const val STEREO_SPREAD = 23
        private const val ALLPASS_FEEDBACK = 0.5f
        private const val ROOM_FEEDBACK = 0.86f
        private const val DAMPING = 0.3f
        private const val INPUT_GAIN = 0.015f
        private const val WET_SCALE = 2.4f
        private const val DRY_DUCK = 0.35f
    }
}
