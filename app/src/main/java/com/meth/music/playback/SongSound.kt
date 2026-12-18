package com.meth.music.playback

import com.meth.music.data.settings.AppSettings
import com.meth.music.playback.audio.ReverbProcessor
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.util.Locale
import kotlin.math.ln
import kotlin.math.pow

/**
 * METH: speed, pitch and reverb for the song playing ("slowed + reverb", "sped up").
 *
 * A change lasts for this song only, unless the listener keeps it for the song: then it comes
 * back every time that song plays. Moving on to a song with nothing kept goes back to normal
 * (the app's own speed from Settings, true pitch, no reverb). Speed goes through
 * [AppSettings.playbackSpeed], which the player and crossfades already follow; pitch is applied
 * by [PlaybackService]; the room is [ReverbProcessor].
 */
object SongSound {

    data class Sound(
        val speed: Float = 1f,
        /** Pitch as a factor (1 = true pitch); with [linked] it follows [speed], like a record. */
        val pitch: Float = 1f,
        val linked: Boolean = false,
        /** 0..1. */
        val reverb: Float = 0f,
    ) {
        val semitones: Float get() = (12 * ln(pitch.toDouble()) / ln(2.0)).toFloat()
        fun encode() = String.format(Locale.ROOT, "%.3f|%.4f|%d|%.2f", speed, pitch, if (linked) 1 else 0, reverb)

        companion object {
            fun decode(text: String?): Sound? = runCatching {
                val p = text!!.split('|')
                Sound(p[0].toFloat(), p[1].toFloat(), p[2] == "1", p[3].toFloat())
            }.getOrNull()

            fun pitchOf(semitones: Float): Float = 2.0.pow(semitones / 12.0).toFloat()
        }
    }

    enum class Preset(val sound: Sound) {
        NORMAL(Sound()),
        SLOWED_REVERB(Sound(speed = 0.85f, pitch = 0.85f, linked = true, reverb = 0.45f)),
        SPED_UP(Sound(speed = 1.2f, pitch = 1.2f, linked = true)),
        NIGHTCORE(Sound(speed = 1.3f, pitch = 1.3f, linked = true, reverb = 0.1f)),
    }

    private val _current = MutableStateFlow(Sound())
    /** What the playing song sounds like now. */
    val current: StateFlow<Sound> = _current

    private val _kept = MutableStateFlow(false)
    /** Whether [current] is kept for the playing song. */
    val kept: StateFlow<Boolean> = _kept

    @Volatile
    private var songId: String? = null

    private val _sheetOpen = MutableStateFlow(false)
    /** Whether the Speed & pitch sheet is up (drawn by `SongSoundSheetHost`). */
    val sheetOpen: StateFlow<Boolean> = _sheetOpen

    fun openSheet() { _sheetOpen.value = true }
    fun closeSheet() { _sheetOpen.value = false }

    /** The player moved to [videoId]: its kept sound, or back to normal. */
    fun onTrack(videoId: String?) {
        if (videoId == songId) return
        songId = videoId
        val saved = videoId?.let { Sound.decode(AppSettings.songSound(it)) }
        _kept.value = saved != null
        val normal = Sound(speed = AppSettings.savedPlaybackSpeed())
        when {
            saved != null -> apply(saved)
            _current.value != normal || AppSettings.playbackSpeed.value != normal.speed -> apply(normal)
        }
    }

    /** The listener changed the sound of the playing song. */
    fun set(sound: Sound) {
        val fixed = sound.copy(
            speed = sound.speed.coerceIn(MIN_SPEED, MAX_SPEED),
            pitch = (if (sound.linked) sound.speed else sound.pitch).coerceIn(MIN_PITCH, MAX_PITCH),
            reverb = sound.reverb.coerceIn(0f, 1f),
        )
        apply(fixed)
        if (_kept.value) songId?.let { AppSettings.setSongSound(it, fixed.encode()) }
    }

    /** Keep (or stop keeping) the current sound for the playing song. */
    fun keep(on: Boolean) {
        val id = songId ?: return
        _kept.value = on
        AppSettings.setSongSound(id, if (on) _current.value.encode() else null)
    }

    private fun apply(sound: Sound) {
        _current.value = sound
        ReverbProcessor.amount = sound.reverb
        AppSettings.setSongPlaybackSpeed(sound.speed)
    }

    const val MIN_SPEED = 0.5f
    const val MAX_SPEED = 2f
    private const val MIN_PITCH = 0.5f
    private const val MAX_PITCH = 2f
}
