package com.meth.music.ui.spicy

import com.meth.music.ui.spicy.animation.LyricsAnimator
import com.meth.music.ui.spicy.canvas.ScrollPolicyController
import com.meth.music.ui.spicy.models.Line
import com.meth.music.ui.spicy.models.LineRole
import com.meth.music.ui.spicy.models.Word
import org.junit.Assert.assertEquals
import org.junit.Test
import kotlin.random.Random

class ScrollPolicyControllerTest {

    @Test
    fun staleTargetFromLongerSongIsNeverReturnedForShorterSongInGap() {
        val controller = ScrollPolicyController()
        val longLines = (0 until 121).map { i ->
            Line(emptyList(), i * 1_000L, i * 1_000L + 400L, role = LineRole.LEAD, groupId = i)
        }
        assertEquals(120, controller.decide(longLines, timeMs = 120_200L).targetIndex)

        val shortLines = (0 until 45).map { i ->
            Line(emptyList(), i * 1_000L, i * 1_000L + 500L, role = LineRole.LEAD, groupId = i)
        }
        val decision = controller.decide(shortLines, timeMs = 120_500L)
        val target = decision.targetIndex
        assertEquals(true, target == null || target in shortLines.indices)
        if (target != null) shortLines[target]
    }

    @Test
    fun targetMatchesTheListBasedReference() {
        val random = Random(7)
        repeat(60) {
            val count = 1 + random.nextInt(18)
            val lines = ArrayList<Line>(count)
            var t = 0L
            repeat(count) { i ->
                val role = when (random.nextInt(6)) {
                    0 -> LineRole.INTERLUDE
                    1 -> LineRole.BACKGROUND
                    else -> LineRole.LEAD
                }
                val duration = when (role) {
                    LineRole.INTERLUDE -> 3_000L + random.nextInt(12_000)
                    else -> 500L + random.nextInt(4_000)
                }
                val start = if (role == LineRole.BACKGROUND) (t - 400L).coerceAtLeast(0L) else t
                val words = if (role == LineRole.LEAD && random.nextBoolean()) {
                    listOf(Word("x", start + 100L, start + 300L))
                } else emptyList()
                lines += Line(words, start, start + duration, role = role, groupId = i)
                t += 400L + random.nextInt(3_500) + if (role == LineRole.INTERLUDE) 3_000L else 0L
            }
            val end = t + 2_000L
            var time = 0L
            while (time <= end) {
                assertEquals(
                    "time $time lines $lines",
                    referenceTarget(lines, time),
                    ScrollPolicyController.selectTargetIndex(lines, time),
                )
                time += 170L
            }
        }
    }

    private fun referenceTarget(lines: List<Line>, timeMs: Long): Int? {
        val active = lines.indices.filter { timeMs in lines[it].startMs..lines[it].endMs }
        if (active.isEmpty()) return null
        active.firstOrNull { lines[it].role == LineRole.INTERLUDE }?.let { index ->
            val interlude = lines[index]
            if (timeMs > interlude.endMs - LyricsAnimator.PRE_HIDDEN_DOT_LINE_MS) {
                val next = (index + 1 until lines.size).firstOrNull { lines[it].role == LineRole.LEAD }
                if (next != null) return next
            }
        }
        fun isBg(i: Int) = lines[i].role == LineRole.BACKGROUND
        fun leadOf(i: Int): Int {
            var j = i
            while (j > 0 && isBg(j)) j--
            return j
        }
        val frontLead = active.maxOf(::leadOf)
        val activeLeads = active.filterNot { isBg(it) && leadOf(it) < frontLead }.map(::leadOf).distinct()
        val anchor = activeLeads.first()
        val lookahead = (anchor + 1 until lines.size).filterNot(::isBg).drop(1).firstOrNull()
        var groupEnd = lines[anchor].endMs
        var k = anchor + 1
        while (k < lines.size && isBg(k)) groupEnd = maxOf(groupEnd, lines[k++].endMs)
        if (lookahead == null || groupEnd <= sungFrom(lines[lookahead])) return anchor
        val first = activeLeads.first()
        val last = activeLeads.last()
        val adjacent = (first + 1 until last).none { !isBg(it) }
        return if (adjacent) first else last
    }

    private fun sungFrom(line: Line): Long =
        line.words.firstOrNull { it.text.isNotBlank() }?.startMs?.coerceAtLeast(line.startMs) ?: line.startMs
}
