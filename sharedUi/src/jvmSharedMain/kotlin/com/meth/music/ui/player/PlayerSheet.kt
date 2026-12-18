package com.meth.music.ui.player

import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.statusBars
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Velocity
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

/** What a [PlayerSheet] hands its content: where to grab it, and the room for the status bar. */
class PlayerSheetParts(
    /** Put on the sheet's top bar: dragging it moves the sheet. */
    val handle: Modifier,
    /** Put above the top bar: grows into the status bar's height as the sheet reaches the top. */
    val statusInset: Modifier,
)

/**
 * Kilex: a bottom sheet over the player, built the way Android's own is.
 *
 * [expandable]: it opens halfway, so the player still shows above it; pull it (or scroll its
 * list) up for the whole screen, down to close. Otherwise it is as tall as its content.
 *
 * Its list scrolls the sheet first: an upward swipe raises the sheet until it's at the top and
 * only then scrolls the list, and a downward one at the top of the list lowers it. So a swipe
 * never lands on something that won't move. Touching outside closes it, and so does back.
 *
 * Nothing is composed while it's closed, and its position is read only in layout and drawing,
 * so dragging it doesn't recompose what's inside.
 */
@Composable
internal fun PlayerSheet(
    open: Boolean,
    onClose: () -> Unit,
    expandable: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.(PlayerSheetParts) -> Unit,
) {
    PlayerBackHandler(enabled = open, onBack = onClose)
    var visible by remember { mutableStateOf(false) }
    if (!open && !visible) return
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val full = constraints.maxHeight.toFloat()
        val density = LocalDensity.current
        var sheetHeight by remember { mutableFloatStateOf(if (expandable) full else 0f) }
        // Where the sheet's top sits: all the way open, halfway, and gone below the screen.
        val top = (full - sheetHeight).coerceAtLeast(0f)
        val half = if (expandable) full * (1f - HALF_SHOWN) else top
        var y by remember { mutableFloatStateOf(full) }
        val scope = rememberCoroutineScope()
        val running = remember { arrayOfNulls<Job>(1) }

        fun stop() { running[0]?.cancel() }
        fun moveTo(target: Float, velocity: Float = 0f, then: () -> Unit = {}) {
            stop()
            running[0] = scope.launch {
                animate(y, target, velocity, spring(dampingRatio = 1f, stiffness = SHEET_STIFFNESS)) { value, _ -> y = value }
                then()
            }
        }
        // Let go: the next stop the way it was flung, or the nearest one.
        fun settle(velocity: Float) {
            val stops = listOf(top, half, full).distinct().sorted()
            val target = when {
                velocity < -FLING -> stops.lastOrNull { it < y - 1f } ?: top
                velocity > FLING -> stops.firstOrNull { it > y + 1f } ?: full
                else -> stops.minBy { abs(it - y) }
            }
            if (target >= full) onClose() else moveTo(target, velocity)
        }

        LaunchedEffect(open, sheetHeight > 0f) {
            if (open) {
                visible = true
                if (sheetHeight > 0f) moveTo(half)
            } else {
                moveTo(full) { visible = false }
            }
        }

        val connection = remember(top, full) {
            object : NestedScrollConnection {
                override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                    val dy = available.y
                    if (dy >= 0f || y <= top) return Offset.Zero
                    stop()
                    val next = (y + dy).coerceAtLeast(top)
                    val used = next - y
                    y = next
                    return Offset(0f, used)
                }

                override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                    val dy = available.y
                    if (dy <= 0f || source != NestedScrollSource.UserInput) return Offset.Zero
                    stop()
                    val next = (y + dy).coerceAtMost(full)
                    val used = next - y
                    y = next
                    return Offset(0f, used)
                }

                override suspend fun onPreFling(available: Velocity): Velocity {
                    if (y <= top + 0.5f) return Velocity.Zero
                    settle(available.y)
                    return available
                }
            }
        }

        // The dim behind it, deepening as it rises; a tap on it closes the sheet.
        val reach = (full - half).coerceAtLeast(1f)
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = ((full - y) / reach).coerceIn(0f, 1f) }
                .background(Color.Black.copy(alpha = SCRIM))
                .pointerInput(Unit) { detectTapGestures { onClose() } },
        )

        val statusBar = WindowInsets.statusBars.getTop(density).toFloat()
        val statusInset = remember(top, statusBar) {
            Modifier.layout { measurable, constraints ->
                    // Only as much of the status bar as the sheet has reached.
                    val room = (statusBar - (y - top)).coerceIn(0f, statusBar).roundToInt()
                    val placeable = measurable.measure(constraints)
                    layout(placeable.width, placeable.height + room) { placeable.place(0, room) }
            }
        }
        val drag = rememberDraggableState { delta ->
            stop()
            y = (y + delta).coerceIn(top, full)
        }
        val handle = Modifier.draggable(drag, Orientation.Vertical, onDragStopped = { velocity -> settle(velocity) })
        Column(
            Modifier
                .fillMaxWidth()
                .then(
                    if (expandable) {
                        Modifier.fillMaxHeight()
                    } else {
                        Modifier.heightIn(max = with(density) { (full * MAX_CONTENT_HEIGHT).toDp() })
                    },
                )
                .onSizeChanged { if (!expandable) sheetHeight = it.height.toFloat() }
                .offset { IntOffset(0, y.roundToInt()) }
                .nestedScroll(connection)
                // Taps on the sheet stay on it, not on the dim behind.
                .pointerInput(Unit) { detectTapGestures { } }
                .then(modifier),
        ) {
            content(PlayerSheetParts(handle = handle, statusInset = statusInset))
        }
    }
}

/** How much of the screen a half-open sheet covers. */
private const val HALF_SHOWN = 0.62f
/** The tallest a content-sized sheet gets, as a share of the screen. */
private const val MAX_CONTENT_HEIGHT = 0.82f
private const val SCRIM = 0.55f
/** px/s: a flick faster than this goes to the next stop instead of the nearest. */
private const val FLING = 1100f
private const val SHEET_STIFFNESS = 520f
