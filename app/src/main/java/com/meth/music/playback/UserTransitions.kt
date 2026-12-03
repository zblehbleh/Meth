package com.meth.music.playback

import android.content.Context
import com.meth.music.playback.smart.FilterTransitionVariant
import com.meth.music.playback.smart.TransitionPlan
import com.meth.music.playback.smart.TransitionStyle
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json

/**
 * METH: Edit AutoMix. The listener's own transition between two songs (after Mochy's Mix It,
 * GPL-3.0, see THIRD_PARTY_NOTICES.md): where song 1 starts to leave, how long the mix lasts, where
 * song 2 comes in, and one effect. Saved per pair of songs (by id, so it follows the pair in any
 * list) and used by AutoMix whenever that pair plays one after the other ([applyTo]). Pairs not
 * edited keep AutoMix's own plan.
 */
object UserTransitions {
    enum class Effect { FADE, FILTER, ECHO, CUT }

    @Serializable
    data class Transition(
        /** Where song 1 starts to leave, in ms from its start. */
        val outStartMs: Long,
        /** How long the two play together, in ms. */
        val lengthMs: Long,
        /** Where song 2 comes in, in ms from its start. */
        val inStartMs: Long,
        val effect: String = Effect.FADE.name,
    ) {
        val effectKind: Effect get() = runCatching { Effect.valueOf(effect) }.getOrDefault(Effect.FADE)
    }

    /** The pair AutoMix is planning now, with its own plan: what the editor opens on. */
    data class NextPair(
        val fromId: String,
        val toId: String,
        val fromTitle: String,
        val toTitle: String,
        val fromDurationMs: Long,
        val toDurationMs: Long,
        /** AutoMix's own plan for the pair (before any edit). */
        val planned: Transition,
    )

    const val MIN_LENGTH_MS = 500L
    const val MAX_LENGTH_MS = 28_000L
    private const val CUT_MS = 300L
    /** The echo's repeat when the songs' beat is not known: a dotted eighth at 120 bpm. */
    private const val ECHO_SECONDS = 0.375
    private const val PREFS = "meth_user_transitions"
    private const val KEY = "pairs"
    private val json = Json { ignoreUnknownKeys = true }
    private val serializer = MapSerializer(String.serializer(), Transition.serializer())

    private var context: Context? = null
    private val _saved = MutableStateFlow<Map<String, Transition>>(emptyMap())
    val saved: StateFlow<Map<String, Transition>> = _saved

    private val _next = MutableStateFlow<NextPair?>(null)
    val next: StateFlow<NextPair?> = _next

    fun init(context: Context) {
        this.context = context.applicationContext
        val text = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null) ?: return
        _saved.value = runCatching { json.decodeFromString(serializer, text) }.getOrDefault(emptyMap())
    }

    private fun key(fromId: String, toId: String) = "$fromId>$toId"

    fun get(fromId: String, toId: String): Transition? = _saved.value[key(fromId, toId)]

    fun set(fromId: String, toId: String, transition: Transition?) {
        val k = key(fromId, toId)
        _saved.value = if (transition == null) _saved.value - k else _saved.value + (k to transition)
        context?.getSharedPreferences(PREFS, Context.MODE_PRIVATE)?.edit()
            ?.putString(KEY, json.encodeToString(serializer, _saved.value))?.apply()
    }

    /** Called by AutoMix with each pair it plans (cheap: only a changed pair is published). */
    fun planning(pair: NextPair) {
        if (_next.value != pair) _next.value = pair
    }

    /**
     * [plan] with the listener's transition for [fromId] → [toId] put in, when there is one;
     * else [plan] as it is. [durationSec] is song 1's length, [nextDurationSec] song 2's.
     */
    fun applyTo(plan: TransitionPlan, fromId: String, toId: String, durationSec: Double, nextDurationSec: Double, nowSec: Double): TransitionPlan {
        val t = get(fromId, toId) ?: return plan
        if (durationSec <= 1.0) return plan
        val effect = t.effectKind
        val lengthSec = (if (effect == Effect.CUT) CUT_MS else t.lengthMs.coerceIn(MIN_LENGTH_MS, MAX_LENGTH_MS)) / 1000.0
        val start = (t.outStartMs / 1000.0).coerceIn(0.0, (durationSec - lengthSec).coerceAtLeast(0.0))
        val end = (start + lengthSec).coerceAtMost(durationSec)
        val cue = (t.inStartMs / 1000.0).coerceIn(0.0, (nextDurationSec - 1.0).coerceAtLeast(0.0))
        return plan.copy(
            shouldStart = nowSec >= start,
            markerVisible = true,
            blocked = false,
            reason = "your transition",
            transitionStart = start,
            transitionEnd = end,
            fadeSeconds = end - start,
            transitionStyle = when (effect) {
                Effect.FILTER, Effect.ECHO -> TransitionStyle.DJ_FILTER
                else -> TransitionStyle.EQUAL_POWER
            },
            filterVariant = if (effect == Effect.ECHO) FilterTransitionVariant.ECHO_RIDE else FilterTransitionVariant.SWEEP,
            filterSweep = if (effect == Effect.FILTER || effect == Effect.ECHO) 1.0 else 0.0,
            echoSeconds = if (effect == Effect.ECHO) plan.echoSeconds.takeIf { it > 0.0 } ?: ECHO_SECONDS else 0.0,
            incomingCueTime = cue,
            incomingHandoffTime = cue,
            incomingPlaybackRate = 1.0,
            outgoingPlaybackRate = 1.0,
            bassSwap = false,
            phaseLock = false,
        )
    }
}
