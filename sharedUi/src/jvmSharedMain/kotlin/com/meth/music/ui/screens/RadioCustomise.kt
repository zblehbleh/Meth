package com.meth.music.ui.screens

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.toMutableStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.meth.music.sharedui.resources.Res
import com.meth.music.sharedui.resources.meth_both
import com.meth.music.sharedui.resources.meth_radio_customise
import com.meth.music.sharedui.resources.meth_radio_order
import com.meth.music.sharedui.resources.meth_radio_order_hint
import com.meth.music.sharedui.resources.meth_radio_start
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.StateFlow
import org.jetbrains.compose.resources.stringResource

/** Meth: which service Radio opens on. */
enum class RadioStart { BOTH, YOUTUBE, EXTENSION }

/**
 * Meth: Radio's own choices, kept by the app (its settings), drawn here. The order is of section
 * keys as [radioSectionKeys] names them.
 */
interface RadioCustomisation {
    val order: StateFlow<List<String>>
    fun setOrder(keys: List<String>)
    val start: StateFlow<RadioStart>
    fun setStart(start: RadioStart)
    /** The extension's name (Spotify) when one is in, for the "opens on" choice. */
    val extensionName: String?
}

/** Sections in the order kept, the ones never ordered after them in their own order. */
internal fun <T> List<T>.inRadioOrder(order: List<String>, key: (T) -> String): List<T> {
    if (order.isEmpty()) return this
    val rank = order.withIndex().associate { (i, k) -> k to i }
    return withIndex().sortedWith(compareBy({ rank[key(it.value)] ?: Int.MAX_VALUE }, { it.index })).map { it.value }
}

/** Customise Radio: where it opens (Both, YouTube Music, the extension) and the order of its sections. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun RadioCustomiseSheet(
    sections: List<Pair<String, String>>,
    customisation: RadioCustomisation,
    extensionName: String?,
    onDismiss: () -> Unit,
    /** METH: the services each section's mixes come from, drawn as marks at the row's start. */
    marks: Map<String, List<Pair<com.meth.music.data.model.Provider, String?>>> = emptyMap(),
) {
    val start by customisation.start.collectAsStateWithLifecycle()
    // While a row is held the sheet stays put: a drag on the list is for the list.
    var dragging by remember { mutableStateOf(false) }
    val draggingNow = androidx.compose.runtime.rememberUpdatedState(dragging)
    com.meth.music.ui.components.MethModalSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(
            skipPartiallyExpanded = true,
            confirmValueChange = { it != androidx.compose.material3.SheetValue.Hidden || !draggingNow.value },
        ),
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 22.dp)
                .padding(bottom = 24.dp),
        ) {
            Text(
                stringResource(Res.string.meth_radio_customise),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
            )
            if (extensionName != null) {
                Label(stringResource(Res.string.meth_radio_start))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    KilexChip(stringResource(Res.string.meth_both), start == RadioStart.BOTH, { customisation.setStart(RadioStart.BOTH) })
                    KilexChip("YouTube Music", start == RadioStart.YOUTUBE, { customisation.setStart(RadioStart.YOUTUBE) })
                    KilexChip(extensionName, start == RadioStart.EXTENSION, { customisation.setStart(RadioStart.EXTENSION) })
                }
            }
            Label(stringResource(Res.string.meth_radio_order))
            Text(
                stringResource(Res.string.meth_radio_order_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 10.dp),
            )
            DragList(
                sections,
                onHeld = { dragging = it },
                leading = if (marks.isEmpty()) null else { key ->
                    marks[key]?.takeIf { it.isNotEmpty() }?.let { com.meth.music.ui.components.SourceMarks(it) }
                },
            ) { keys -> customisation.setOrder(keys) }
        }
    }
}

@Composable
private fun Label(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 22.dp, bottom = 10.dp),
    )
}

/**
 * Rows (key, title) dragged by their handle: the held row follows the finger, the others step
 * aside as it passes their middle, and the new order is saved when it is let go.
 *
 * Each row is keyed by its section, so a row keeps its own touch handler while it moves; and
 * the list is only re-read from [rows] when the sections themselves change, never mid-drag.
 */
@Composable
fun DragList(
    rows: List<Pair<String, String>>,
    onHeld: (Boolean) -> Unit = {},
    /** METH: drawn at the start of a row (a cover), by its key. */
    leading: (@Composable (String) -> Unit)? = null,
    /** METH: the rows picked (tinted); a tap on a row calls [onTap]. */
    picked: Set<String> = emptySet(),
    onTap: ((String) -> Unit)? = null,
    rowHeight: androidx.compose.ui.unit.Dp = ROW_HEIGHT,
    /** METH: the scroll the list sits in (list at its top), so a row held near an edge scrolls it. */
    scroll: androidx.compose.foundation.ScrollState? = null,
    onOrder: (List<String>) -> Unit,
) {
    val names = rows.map { it.first }.toSet()
    val list = remember(names) { rows.toMutableStateList() }
    var held by remember { mutableStateOf<String?>(null) }
    var dy by remember { mutableFloatStateOf(0f) }
    val haptics = LocalHapticFeedback.current
    val step = with(LocalDensity.current) { (rowHeight + ROW_GAP).toPx() }
    val latest = androidx.compose.runtime.rememberUpdatedState(onOrder)
    val edge = with(LocalDensity.current) { 72.dp.toPx() }
    val rowPx = with(LocalDensity.current) { rowHeight.toPx() }
    fun start(key: String) {
        held = key
        onHeld(true)
        dy = 0f
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
    }
    // Past half a row: the row it covers steps over.
    fun settle(key: String) {
        val from = list.indexOfFirst { it.first == key }
        if (from < 0) return
        val to = when {
            dy > step / 2 && from < list.lastIndex -> from + 1
            dy < -step / 2 && from > 0 -> from - 1
            else -> from
        }
        if (to != from) {
            list.add(to, list.removeAt(from))
            dy -= (to - from) * step
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }
    // METH: held near the top or bottom of the visible part, the list scrolls by itself, faster
    // the closer to the edge, and the row stays under the finger.
    androidx.compose.runtime.LaunchedEffect(held, scroll) {
        val key = held ?: return@LaunchedEffect
        val sc = scroll ?: return@LaunchedEffect
        while (true) {
            androidx.compose.runtime.withFrameNanos { }
            val index = list.indexOfFirst { it.first == key }
            if (index < 0 || held != key) break
            val top = index * step + dy - sc.value
            val bottom = sc.viewportSize.toFloat()
            val speed = when {
                top < edge -> -22f * ((edge - top) / edge).coerceIn(0f, 1f)
                bottom > 0f && top + rowPx > bottom - edge ->
                    22f * ((top + rowPx - (bottom - edge)) / edge).coerceIn(0f, 1f)
                else -> 0f
            }
            if (speed != 0f) {
                val used = sc.dispatchRawDelta(speed)
                if (used != 0f) {
                    dy += used
                    settle(key)
                }
            }
        }
    }
    fun letGo() {
        if (held == null) return
        held = null
        onHeld(false)
        dy = 0f
        val keys = list.map { it.first }
        if (keys != rows.map { it.first }) latest.value(keys)
    }
    Column(verticalArrangement = Arrangement.spacedBy(ROW_GAP)) {
        list.forEach { (key, title) ->
            androidx.compose.runtime.key(key) {
                val isHeld = key == held
                val lift by animateDpAsState(if (isHeld) 8.dp else 0.dp, label = "row-lift")
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .zIndex(if (isHeld) 1f else 0f)
                        .graphicsLayer { translationY = if (isHeld) dy else 0f }
                        .shadow(lift, RoundedCornerShape(14.dp))
                        .fillMaxWidth()
                        .height(rowHeight)
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            if (key in picked) MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)
                            else com.meth.music.ui.components.methSheetColors().card,
                        )
                        // METH: hold anywhere on the row to drag it, not only the handle.
                        .pointerInput(key) {
                            detectDragGesturesAfterLongPress(
                                onDragStart = { start(key) },
                                onDrag = { change, amount ->
                                    change.consume()
                                    dy += amount.y
                                    settle(key)
                                },
                                onDragEnd = { letGo() },
                                onDragCancel = { letGo() },
                            )
                        }
                        .then(if (onTap != null) Modifier.clickable { onTap(key) } else Modifier)
                        .padding(start = if (leading != null) 8.dp else 16.dp, end = 6.dp),
                ) {
                    leading?.let {
                        it(key)
                        Spacer(Modifier.width(12.dp))
                    }
                    Text(
                        title,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Box(
                        Modifier
                            .size(width = 56.dp, height = rowHeight)
                            .pointerInput(key) {
                                detectDragGestures(
                                    onDragStart = { start(key) },
                                    onDrag = { change, amount ->
                                        // Taken here, so the sheet under it never thinks it is being pulled down.
                                        change.consume()
                                        dy += amount.y
                                        settle(key)
                                    },
                                    onDragEnd = { letGo() },
                                    onDragCancel = { letGo() },
                                )
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.DragHandle, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

private val ROW_HEIGHT = 54.dp
private val ROW_GAP = 8.dp
