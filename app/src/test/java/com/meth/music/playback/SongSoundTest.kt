package com.meth.music.playback

import com.meth.music.playback.audio.AudioBlock
import com.meth.music.playback.audio.ReverbProcessor
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** METH: a song's kept sound reads back the same, and an idle reverb leaves the audio alone. */
class SongSoundTest {

    @Test
    fun keptSoundReadsBack() {
        val sound = SongSound.Preset.SLOWED_REVERB.sound
        assertEquals(sound, SongSound.Sound.decode(sound.encode()))
        assertNull(SongSound.Sound.decode("nonsense"))
        assertNull(SongSound.Sound.decode(null))
    }

    @Test
    fun semitones() {
        assertEquals(0f, SongSound.Sound().semitones, 0.001f)
        assertEquals(12f, SongSound.Sound(pitch = 2f).semitones, 0.001f)
        assertEquals(-3f, SongSound.Sound(pitch = SongSound.Sound.pitchOf(-3f)).semitones, 0.001f)
    }

    @Test
    fun reverbOffLeavesSamplesAlone() {
        val reverb = ReverbProcessor()
        reverb.configure(44_100, 2)
        val block = AudioBlock(channelCount = 2, capacityFrames = 64)
        block.setFrameCount(64)
        for (i in block.samples.indices) block.samples[i] = ((i % 7) - 3) / 10f
        val before = block.samples.copyOf()
        ReverbProcessor.amount = 0f
        reverb.process(block)
        assertArrayEquals(before, block.samples, 0f)
        ReverbProcessor.amount = 0.5f
        repeat(40) { reverb.process(block) }
        ReverbProcessor.amount = 0f
        assertTrue(block.samples.any { it.isFinite() })
    }
}
