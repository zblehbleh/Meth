package com.meth.music.ui.spicy.canvas

import com.meth.music.ui.spicy.RenderConfig
import com.meth.music.ui.spicy.animation.LineAnimState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The still-line cache must not keep showing an old scroll offset, and must not record on every
 * frame of a normal glide. These checks cover the plan state machine without a graphics device.
 */
class StaticLinesTest {
    private fun state(active: Boolean = false) = LineAnimState(
        opacity = 1f,
        blur = 0f,
        scale = 1f,
        isActive = active,
        wordStates = emptyList(),
        isBackground = false,
        isSongwriter = false,
    )

    private fun set(lines: List<DrawnLine>, config: RenderConfig = RenderConfig.FULL) =
        StillSet(emptyList(), config, 720f, 1280f, lines)

    private fun drawn(index: Int, scroll: Float, active: Boolean = false) =
        DrawnLine(index, state(active), scroll, index * 100f)

    @Test
    fun staticLayerReplaysTranslatedWithinMargin() {
        val cache = StaticLines()
        val first = set(listOf(drawn(0, 0f), drawn(1, 0f)))
        assertEquals(StaticLines.Plan.Direct, cache.plan(first, scrollOffset = 0f, translate = true))
        cache.endFrame(first.lines.map { it.anim })

        assertEquals(StaticLines.Plan.Record, cache.plan(first, scrollOffset = 0f, translate = true))
        cache.recordedAs(first, scrollOffset = 0f, margin = 200f)
        cache.endFrame(first.lines.map { it.anim })

        val scrolled = set(listOf(drawn(0, -120f), drawn(1, -120f)))
        assertEquals(StaticLines.Plan.Replay, cache.plan(scrolled, scrollOffset = -120f, translate = true))
        cache.endFrame(scrolled.lines.map { it.anim })
    }

    @Test
    fun staticLayerReRecordsPastMargin() {
        val cache = StaticLines()
        val first = set(listOf(drawn(0, 0f), drawn(1, 0f)))
        cache.plan(first, scrollOffset = 0f, translate = true)
        cache.recordedAs(first, scrollOffset = 0f, margin = 100f)
        cache.endFrame(first.lines.map { it.anim })

        val far = set(listOf(drawn(0, -300f), drawn(1, -300f)))
        assertEquals(StaticLines.Plan.Record, cache.plan(far, scrollOffset = -300f, translate = true))
        cache.recordedAs(far, scrollOffset = -300f, margin = 100f)
        cache.endFrame(far.lines.map { it.anim })

        val moved = set(listOf(drawn(0, -450f), drawn(1, -450f)))
        assertEquals(StaticLines.Plan.Record, cache.plan(moved, scrollOffset = -450f, translate = true))
        cache.recordedAs(moved, scrollOffset = -450f, margin = 100f)
        cache.endFrame(moved.lines.map { it.anim })

        assertEquals(StaticLines.Plan.Replay, cache.plan(moved, scrollOffset = -450f, translate = true))
    }

    @Test
    fun changedLineContentIsNotReused() {
        val cache = StaticLines()
        val first = set(listOf(drawn(0, 0f), drawn(1, 0f)))
        cache.plan(first, scrollOffset = 0f, translate = true)
        cache.recordedAs(first, scrollOffset = 0f, margin = 300f)
        cache.endFrame(first.lines.map { it.anim })

        val changed = set(listOf(drawn(0, 0f, active = true), drawn(1, 0f)))
        assertEquals(StaticLines.Plan.Direct, cache.plan(changed, scrollOffset = 0f, translate = true))
    }

    @Test
    fun activeLineIsAlwaysLive() {
        val cache = StaticLines()
        val lines = listOf(drawn(0, 0f), drawn(1, 0f, active = true))
        cache.endFrame(lines.map { it.anim })
        assertFalse(cache.isLive(0, lines[0].anim))
        assertTrue(cache.isLive(1, lines[1].anim))
    }
}
