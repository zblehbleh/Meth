package com.meth.music.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.FlingBehavior
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.foundation.MutatePriority
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.stopScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * What a sideways shelf is wrapped in, on top of the row itself.
 *
 * Nothing on the phone, where a finger drags the row. A window's mouse can't
 * swipe sideways, so the desktop wraps each row in the arrows it pages with,
 * the drag that pulls it, and the horizontal wheel.
 */
interface ShelfRowChrome {
    @Composable
    fun Wrap(state: LazyListState, row: @Composable () -> Unit)
}

private object NoShelfRowChrome : ShelfRowChrome {
    @Composable
    override fun Wrap(state: LazyListState, row: @Composable () -> Unit) = row()
}

val LocalShelfRowChrome = staticCompositionLocalOf<ShelfRowChrome> { NoShelfRowChrome }

/** A sideways-scrolling shelf, in whatever the platform wraps one in — see [ShelfRowChrome].
 *
 * Snaps to each cell rather than stopping mid-card: a fling always settles with
 * a column aligned to the leading edge instead of leaving items cut in half.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ShelfRow(
    contentPadding: PaddingValues,
    horizontalArrangement: Arrangement.Horizontal,
    modifier: Modifier = Modifier,
    state: LazyListState = rememberLazyListState(),
    flingBehavior: FlingBehavior = rememberSnapFlingBehavior(lazyListState = state),
    content: LazyListScope.() -> Unit,
) {
    val scope = rememberCoroutineScope()
    LocalShelfRowChrome.current.Wrap(state) {
        LazyRow(
            modifier = modifier.sidewaysOnly(state, flingBehavior, scope),
            state = state,
            contentPadding = contentPadding,
            horizontalArrangement = horizontalArrangement,
            flingBehavior = flingBehavior,
            // The row's own drag would take any swipe with a little sideways in it, so a page
            // scrolled with a thumb on a row got stuck. [sidewaysOnly] drags it instead.
            userScrollEnabled = false,
            content = content,
        )
    }
}

/**
 * Kilex: the row moves only for a swipe that is clearly sideways. Until the finger has moved past
 * touch slop nothing is consumed, so the page under it sees every event; then a swipe that is
 * more up-and-down than across is left wholly to the page, as Android's own lists hand a vertical
 * swipe to their parent. A sideways one is taken (consumed, so the page lets go), dragged, and
 * flung with the row's snapping fling.
 */
private fun Modifier.sidewaysOnly(state: LazyListState, fling: FlingBehavior, scope: CoroutineScope): Modifier =
    pointerInput(state, fling) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            // A finger on a coasting row stops it, as a touch stops any list.
            if (state.isScrollInProgress) scope.launch { state.stopScroll(MutatePriority.UserInput) }
            val tracker = VelocityTracker().apply { addPosition(down.uptimeMillis, down.position) }
            var travel = Offset.Zero
            // Deciding: which way is this swipe going?
            while (true) {
                val event = awaitPointerEvent()
                val change = event.changes.firstOrNull { it.id == down.id } ?: return@awaitEachGesture
                if (!change.pressed || change.isConsumed) return@awaitEachGesture
                travel += change.positionChange()
                tracker.addPosition(change.uptimeMillis, change.position)
                if (travel.getDistance() > viewConfiguration.touchSlop) {
                    if (abs(travel.x) <= abs(travel.y) * SIDEWAYS_RATIO) return@awaitEachGesture
                    change.consume()
                    break
                }
            }
            // Sideways: the row follows the finger.
            while (true) {
                val event = awaitPointerEvent()
                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                if (!change.pressed) break
                val dx = change.positionChange().x
                if (dx != 0f) state.dispatchRawDelta(-dx)
                tracker.addPosition(change.uptimeMillis, change.position)
                change.consume()
            }
            val velocity = -tracker.calculateVelocity().x
            scope.launch { state.scroll(MutatePriority.UserInput) { with(fling) { performFling(velocity) } } }
        }
    }

/** How much more across than up-and-down a swipe must be for the row to take it. */
private const val SIDEWAYS_RATIO = 0.9f
