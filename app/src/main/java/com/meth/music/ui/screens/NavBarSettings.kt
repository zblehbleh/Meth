package com.meth.music.ui.screens

import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.meth.music.R
import com.meth.music.data.settings.AppSettings
import com.meth.music.ui.components.IosSwitch
import com.meth.music.ui.components.NavTabs
import com.meth.music.ui.haptics.Haptic
import com.meth.music.ui.haptics.rememberHaptics
import com.meth.music.ui.icons.BitChordIcons
import com.meth.music.ui.icons.SfIcons

/**
 * METH: Settings → Nav bar. Every tab as a row: a switch to show it (Home and Library always
 * show) and a handle to drag it into a new place. Search stays at the end. Saved at once.
 * The bar itself reads the same settings through [com.meth.music.ui.components.rememberShownTabs].
 */
@Composable
internal fun NavBarSettingsContent() {
    val order by AppSettings.navTabOrder.collectAsStateWithLifecycle()
    val hidden by AppSettings.navTabHidden.collectAsStateWithLifecycle()
    val haptics = rememberHaptics()
    // The order while a finger moves a row; saved when it lets go.
    var list by remember(order) { mutableStateOf(NavTabs.ordered(order)) }
    var held by remember { mutableStateOf<String?>(null) }
    var offset by remember { mutableFloatStateOf(0f) }
    var rowHeight by remember { mutableIntStateOf(1) }

    fun drop() {
        if (held == null) return
        held = null
        offset = 0f
        if (list != NavTabs.ordered(order)) AppSettings.setNavTabOrder(list)
    }

    Column {
        SettingsGroup(
            header = stringResource(R.string.meth_navbar_tabs),
            footer = stringResource(R.string.meth_navbar_tabs_footer),
        ) {
            list.forEach { tab ->
                key(tab) {
                    val lifted = held == tab
                    val fixed = tab in NavTabs.FIXED
                    val on = fixed || tab !in hidden
                    val (icon, title) = navTabLook(tab)
                    Box(
                        Modifier
                            .zIndex(if (lifted) 1f else 0f)
                            .graphicsLayer { translationY = if (lifted) offset else 0f }
                            .onSizeChanged { rowHeight = it.height.coerceAtLeast(1) },
                    ) {
                        Column {
                            SettingsRow(
                                icon = icon,
                                title = title,
                                subtitle = if (fixed) stringResource(R.string.meth_navbar_always) else null,
                                onClick = if (fixed) null else {
                                    { AppSettings.setNavTabHidden(if (on) hidden + tab else hidden - tab) }
                                },
                                trailing = {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        if (!fixed) {
                                            IosSwitch(
                                                checked = on,
                                                onCheckedChange = { show ->
                                                    AppSettings.setNavTabHidden(if (show) hidden - tab else hidden + tab)
                                                },
                                            )
                                            Spacer(Modifier.width(10.dp))
                                        }
                                        Icon(
                                            SfIcons.DragHandle,
                                            contentDescription = stringResource(R.string.drag_to_reorder),
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier
                                                .size(22.dp)
                                                .pointerInput(tab) {
                                                    detectDragGestures(
                                                        onDragStart = {
                                                            haptics.play(Haptic.Select)
                                                            held = tab
                                                            offset = 0f
                                                        },
                                                        onDrag = { change, amount ->
                                                            change.consume()
                                                            offset += amount.y
                                                            val at = list.indexOf(tab)
                                                            val to = when {
                                                                offset > rowHeight / 2f && at < list.lastIndex -> at + 1
                                                                offset < -rowHeight / 2f && at > 0 -> at - 1
                                                                else -> at
                                                            }
                                                            if (to != at) {
                                                                list = list.toMutableList().apply { add(to, removeAt(at)) }
                                                                offset -= (to - at) * rowHeight
                                                                haptics.play(Haptic.Tick)
                                                            }
                                                        },
                                                        onDragEnd = { drop() },
                                                        onDragCancel = { drop() },
                                                    )
                                                },
                                        )
                                    }
                                },
                            )
                            RowDivider()
                        }
                    }
                }
            }
            // Search: always there, always last (the glass bar draws it as its own circle).
            SettingsRow(
                icon = BitChordIcons.TabSearch,
                title = stringResource(R.string.search),
                subtitle = stringResource(R.string.meth_navbar_search_last),
            )
        }
        Spacer(Modifier.height(32.dp))
    }
}

/** A tab's icon (the bar's own) and name. */
@Composable
private fun navTabLook(tab: String): Pair<ImageVector, String> = when (tab) {
    "explore" -> BitChordIcons.TabExplore to stringResource(R.string.explore)
    "radio" -> BitChordIcons.TabRadio to stringResource(R.string.radio)
    "library" -> BitChordIcons.TabLibrary to stringResource(R.string.library)
    else -> BitChordIcons.Home to stringResource(R.string.home)
}
