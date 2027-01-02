package com.meth.music.ui.spicy.canvas

import com.meth.music.ui.spicy.RenderConfig
import com.meth.music.ui.spicy.animation.LineAnimState

/** A line as it is drawn: its animation state and where it sits. */
internal data class DrawnLine(val index: Int, val anim: LineAnimState, val scrollOffset: Float, val dynamicY: Float)

/** Everything a set of still lines is drawn from. Layouts compare by identity: a re-measure is new. */
internal class StillSet(
    private val layouts: List<LineLayout>,
    private val config: RenderConfig,
    private val width: Float,
    private val height: Float,
    val lines: List<DrawnLine>,
) {
    /** Same drawings at a different vertical scroll offset can reuse the layer translated. */
    fun sameContent(other: StillSet?): Boolean =
        other != null && layouts === other.layouts && width == other.width && height == other.height &&
            config == other.config && lines.size == other.lines.size && lines.indices.all { i ->
                val a = lines[i]
                val b = other.lines[i]
                a.index == b.index && a.anim == b.anim && a.dynamicY == b.dynamicY
            }

    override fun equals(other: Any?) = other is StillSet && layouts === other.layouts && width == other.width &&
        height == other.height && config == other.config && lines == other.lines
    override fun hashCode() = lines.hashCode()
}

/**
 * Most lines don't change between line changes, yet every line was drawn again each frame. Lines
 * whose state didn't change since the last frame go into one offscreen layer, which is reused while
 * they stay the same; only the lines still moving are drawn each frame. A set of still lines is
 * recorded only once it has held for two frames, so a scroll or a line change, where everything
 * moves, draws directly instead of recording every frame.
 *
 * For the normal (non-Bloom) renderer the whole still layer also moves as one block when the view
 * scrolls. Recording it with a little extra room above and below lets a glide reuse the layer by
 * translating it, instead of redrawing every visible line on every scroll frame.
 */
internal class StaticLines {
    enum class Plan { Direct, Record, Replay }

    private var previousStates: List<LineAnimState>? = null
    private var previousSet: StillSet? = null
    private var recorded: StillSet? = null

    /** Scroll offset and margin the current layer was recorded with. */
    var recordedScroll: Float = 0f
        private set
    var recordedMargin: Float = 0f
        private set

    /** Whether a line has to be drawn this frame: the active line, or one that changed since the last. */
    fun isLive(index: Int, anim: LineAnimState): Boolean =
        anim.isActive || previousStates?.getOrNull(index) != anim

    /**
     * How to draw this frame's still lines; [recordedAs] must follow a [Plan.Record].
     * With [translate] the layer may be reused while only its vertical scroll offset changes, as
     * long as it stays within the margin it was recorded with.
     */
    fun plan(set: StillSet, scrollOffset: Float = 0f, translate: Boolean = false): Plan {
        if (translate && recorded != null &&
            kotlin.math.abs(scrollOffset - recordedScroll) > recordedMargin) {
            recorded = null
        }
        val plan = when {
            set.lines.isEmpty() -> Plan.Direct
            translate && set.sameContent(recorded) &&
                kotlin.math.abs(scrollOffset - recordedScroll) <= recordedMargin -> Plan.Replay
            !translate && set == recorded -> Plan.Replay
            translate && set.sameContent(previousSet) -> Plan.Record
            !translate && set == previousSet -> Plan.Record
            else -> Plan.Direct
        }
        previousSet = set
        return plan
    }

    fun recordedAs(set: StillSet, scrollOffset: Float = 0f, margin: Float = 0f) {
        recorded = set
        recordedScroll = scrollOffset
        recordedMargin = margin
    }

    fun endFrame(states: List<LineAnimState>) {
        previousStates = states
    }
}
