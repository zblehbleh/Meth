package com.meth.music.playback

import com.meth.music.playback.audio.VocalProcessor
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * METH: "Sing" (karaoke). How much of the singer is heard, and which engine takes it out;
 * [VocalProcessor] does the work in both players. Kept for this run of the app only, so the
 * voice is never missing from a song by surprise the next day.
 */
object SingMode {

    enum class Preset(val vocals: Float) { KARAOKE(0f), DUET(0.5f), ORIGINAL(1f) }

    private val _vocals = MutableStateFlow(1f)
    /** 1 = the whole voice, 0 = none. */
    val vocals: StateFlow<Float> = _vocals

    private val _engine = MutableStateFlow(VocalProcessor.Engine.SMART)
    val engine: StateFlow<VocalProcessor.Engine> = _engine

    private val _sheetOpen = MutableStateFlow(false)
    val sheetOpen: StateFlow<Boolean> = _sheetOpen

    fun openSheet() { _sheetOpen.value = true }
    fun closeSheet() { _sheetOpen.value = false }

    fun setVocals(value: Float) {
        val v = value.coerceIn(0f, 1f)
        _vocals.value = v
        VocalProcessor.vocals = v
    }

    fun setEngine(engine: VocalProcessor.Engine) {
        _engine.value = engine
        VocalProcessor.engine = engine
    }

    fun presetOf(vocals: Float): Preset? = Preset.entries.firstOrNull { kotlin.math.abs(it.vocals - vocals) < 0.005f }
}
