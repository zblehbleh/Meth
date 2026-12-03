package com.meth.music.ui.screens

import androidx.compose.ui.graphics.vector.ImageVector
import com.meth.music.ui.icons.SfIcons
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import coil3.compose.AsyncImage
import com.meth.music.R
import com.meth.music.data.hub.HomeLayout
import com.meth.music.data.hub.layoutKey
import com.meth.music.data.model.HomeShelf
import com.meth.music.data.model.Provider
import com.meth.music.data.model.ROW_ART_PX
import com.meth.music.data.model.ShelfLayout
import com.meth.music.data.model.UiState
import com.meth.music.data.model.artworkAt
import com.meth.music.data.settings.AppSettings
import com.meth.music.data.settings.HomeSource
import com.meth.music.ui.components.IosSwitch
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.meth.music.ui.components.PAGE_GUTTER
import com.meth.music.ui.components.PillSegmentedControl
import com.meth.music.ui.components.thumbnailBorder

/**
 * Kilex Music: Customise Home.
 *
 * One page, two questions, in the order people ask them: *what* is on Home (an extension's
 * rows, both, or YouTube Music), then *how* it is laid out — every row, in Home's order, to drag into place or
 * hide with the eye. Every change is saved the moment it's made and Home behind this page
 * already shows it, so there is no Save to forget and nothing to lose by going back.
 *
 * A hidden row stays in the list, dimmed, so it can be brought back from the same place.
 */
@Composable
fun CustomiseHomeScreen(
    rows: UiState<List<HomeShelf>>,
    layout: HomeLayout,
    homeSource: HomeSource,
    /** The connected Home extension's name ("Spotify"); null when none is connected. */
    extensionName: String?,
    mainAccount: Provider,
    onHomeSource: (HomeSource) -> Unit,
    onLayout: (HomeLayout) -> Unit,
    contentPadding: PaddingValues,
) {
    val loaded = (rows as? UiState.Success)?.data.orEmpty()
    // Held here while dragging; written back once a drag ends — see [ReorderableRows].
    val order = remember(loaded.map { it.layoutKey }) { mutableStateListOf<HomeShelf>().apply { addAll(loaded) } }
    val listState = rememberLazyListState()
    val drag = remember { RowDrag() }
    val haptics = LocalHapticFeedback.current
    val density = LocalDensity.current
    val edgeZone = with(density) { 64.dp.toPx() }
    val edgeSpeed = with(density) { 900.dp.toPx() }

    fun settle() {
        val key = drag.held ?: return
        val visible = listState.layoutInfo.visibleItemsInfo
        val dragged = visible.firstOrNull { it.key == ROW_PREFIX + key } ?: return
        val top = dragged.offset + drag.offset
        val center = top + dragged.size / 2f
        val target = visible.firstOrNull { item ->
            (item.key as? String)?.startsWith(ROW_PREFIX) == true && item.key != dragged.key &&
                center >= item.offset && center <= item.offset + item.size
        }
        if (target != null) {
            val from = order.indexOfFirst { it.layoutKey == key }
            val to = order.indexOfFirst { ROW_PREFIX + it.layoutKey == target.key }
            if (from >= 0 && to >= 0) {
                val first = listState.firstVisibleItemIndex
                val firstOffset = listState.firstVisibleItemScrollOffset
                order.add(to, order.removeAt(from))
                listState.requestScrollToItem(first, firstOffset)
                drag.offset -= (target.offset - dragged.offset).toFloat()
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
        }
        val viewport = listState.layoutInfo
        drag.autoScroll = when {
            top < viewport.viewportStartOffset + edgeZone && listState.canScrollBackward -> -edgeSpeed
            top + dragged.size > viewport.viewportEndOffset - edgeZone && listState.canScrollForward -> edgeSpeed
            else -> 0f
        }
    }

    fun endDrag() {
        if (drag.held == null) return
        drag.held = null
        drag.offset = 0f
        drag.autoScroll = 0f
        val keys = order.map { it.layoutKey }
        if (keys != loaded.map { it.layoutKey }) onLayout(layout.reordered(keys))
    }

    LaunchedEffect(drag.autoScroll != 0f) {
        if (drag.autoScroll == 0f) return@LaunchedEffect
        var previous = withFrameNanos { it }
        while (drag.held != null && drag.autoScroll != 0f) {
            val now = withFrameNanos { it }
            val seconds = ((now - previous) / 1_000_000_000f).coerceAtMost(1f / 30f)
            previous = now
            val scrolled = listState.scrollBy(drag.autoScroll * seconds)
            if (scrolled == 0f) break
            drag.offset += scrolled
            settle()
        }
    }

    LazyColumn(state = listState, modifier = Modifier.fillMaxSize(), contentPadding = contentPadding) {
        item(key = "source") {
            SourcePicker(homeSource, extensionName, mainAccount, onHomeSource)
        }
        item(key = "on-home") { HomeOptions() }
        item(key = "rows-header") {
            RowsHeader(hiddenCount = loaded.count { it.layoutKey in layout.hidden })
        }
        when (rows) {
            UiState.Loading -> item(key = "rows-loading") {
                Box(Modifier.fillMaxWidth().height(160.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(strokeWidth = 2.5.dp, modifier = Modifier.size(26.dp))
                }
            }
            is UiState.Error -> item(key = "rows-error") { Note(rows.message) }
            is UiState.Success -> if (order.isEmpty()) {
                item(key = "rows-empty") { Note(stringResource(R.string.kilex_home_rows_empty)) }
            } else {
                items(order, key = { ROW_PREFIX + it.layoutKey }) { shelf ->
                    val key = shelf.layoutKey
                    val lifted = drag.held == key
                    HomeRowEntry(
                        shelf = shelf,
                        hidden = key in layout.hidden,
                        lifted = lifted,
                        onToggle = { onLayout(layout.toggled(key)) },
                        onDragStart = {
                            drag.held = key
                            drag.offset = 0f
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        },
                        onDrag = { delta ->
                            drag.offset += delta
                            settle()
                        },
                        onDragEnd = ::endDrag,
                        modifier = Modifier
                            .zIndex(if (lifted) 1f else 0f)
                            .graphicsLayer { translationY = if (lifted) drag.offset else 0f }
                            .then(if (lifted) Modifier else Modifier.animateItem(fadeInSpec = null, fadeOutSpec = null)),
                    )
                }
            }
        }
        if (!layout.isDefault) {
            item(key = "reset") {
                Box(Modifier.fillMaxWidth().padding(vertical = 16.dp), contentAlignment = Alignment.Center) {
                    TextButton(onClick = { onLayout(HomeLayout()) }) {
                        Icon(Icons.Rounded.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.kilex_home_reset))
                    }
                }
            }
        }
        item(key = "footer") { Spacer(Modifier.height(24.dp)) }
    }
}

/** The row being carried, how far it is drawn from its slot, and the edge scroll under it. */
private class RowDrag {
    var held by mutableStateOf<String?>(null)
    var offset by mutableFloatStateOf(0f)
    var autoScroll by mutableFloatStateOf(0f)
}

private const val ROW_PREFIX = "row:"

@Composable
private fun SourcePicker(
    homeSource: HomeSource,
    extensionName: String?,
    mainAccount: Provider,
    onHomeSource: (HomeSource) -> Unit,
) {
    val connected = extensionName != null
    // The main account's side first, so the default reads left to right as "mine, both, other".
    val choices = if (mainAccount == Provider.EXTENSION) {
        listOf(HomeSource.EXTENSIONS, HomeSource.BOTH, HomeSource.YOUTUBE_MUSIC)
    } else {
        listOf(HomeSource.YOUTUBE_MUSIC, HomeSource.BOTH, HomeSource.EXTENSIONS)
    }
    val labels = choices.map {
        when (it) {
            HomeSource.EXTENSIONS -> extensionName ?: stringResource(R.string.kilex_extension_fallback_name)
            HomeSource.BOTH -> stringResource(R.string.kilex_home_both)
            HomeSource.YOUTUBE_MUSIC -> stringResource(R.string.kilex_youtube_music)
        }
    }
    // Without an extension, only YouTube Music can be offered; Home falls back to it anyway.
    val shown = if (connected) homeSource else HomeSource.YOUTUBE_MUSIC
    val needsExtension = choices.indices.filter { choices[it] != HomeSource.YOUTUBE_MUSIC }.toSet()
    Column(Modifier.padding(horizontal = PAGE_GUTTER, vertical = 8.dp)) {
        Label(stringResource(R.string.kilex_home_shows), Modifier.jumpHighlight(stringResource(R.string.kilex_home_shows)))
        Spacer(Modifier.height(10.dp))
        // METH: each source as a tile with its own logo, never a short form.
        TilePicker(
            options = choices.mapIndexed { i, c -> TileOption(labels[i], art = { HomeSourceArt(c, extensionName) }) },
            selectedIndex = choices.indexOf(shown),
            onSelect = { onHomeSource(choices[it]) },
            disabled = if (connected) emptySet() else needsExtension,
            modifier = Modifier.fillMaxWidth(),
        )
        if (!connected) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.kilex_home_connect_extension),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/**
 * What Home has besides its rows — the mood chips, the picture, Top Picks, Find your mood and
 * videos — each a switch. They're the same settings Settings has, not copies.
 */
@Composable
private fun HomeOptions() {
    val hideChips by AppSettings.hideHomeMoodChips.collectAsStateWithLifecycle()
    val hideBackdrop by AppSettings.hideHomeBackdrop.collectAsStateWithLifecycle()
    val hideTopPicks by AppSettings.hideTopPicks.collectAsStateWithLifecycle()
    val hideMoods by AppSettings.hideHomeMoods.collectAsStateWithLifecycle()
    val hideVideos by AppSettings.hideHomeVideos.collectAsStateWithLifecycle()
    val hideRecents by AppSettings.hideRecents.collectAsStateWithLifecycle()
    val hideSignIn by AppSettings.homeSignInHidden.collectAsStateWithLifecycle()
    // METH DJ and where it sits moved to Settings, Beta features (the owner's call); a line says so.
    SettingsGroup(
        header = stringResource(R.string.kilex_home_on_home),
        footer = stringResource(R.string.meth_dj_in_beta),
        topSpacing = 18.dp,
    ) {
        HomeOption(SfIcons.Label, R.string.kilex_home_mood_chips, R.string.kilex_home_mood_chips_sub, !hideChips) { AppSettings.setHideHomeMoodChips(!it) }
        RowDivider()
        HomeOption(SfIcons.Photo, R.string.kilex_home_backdrop, R.string.kilex_home_backdrop_sub, !hideBackdrop, enabled = !hideChips) {
            AppSettings.setHideHomeBackdrop(!it)
        }
        RowDivider()
        HomeOption(SfIcons.History, R.string.kilex_home_recents, null, !hideRecents) { AppSettings.setHideRecents(!it) }
        RowDivider()
        HomeOption(SfIcons.Star, R.string.kilex_home_top_picks, null, !hideTopPicks) { AppSettings.setHideTopPicks(!it) }
        RowDivider()
        HomeOption(SfIcons.Sparkles, R.string.kilex_home_find_mood, null, !hideMoods) { AppSettings.setHideHomeMoods(!it) }
        RowDivider()
        HomeOption(SfIcons.Video, R.string.kilex_home_videos, null, !hideVideos) { AppSettings.setHideHomeVideos(!it) }
        RowDivider()
        HomeOption(SfIcons.Person, R.string.meth_home_sign_in_card, R.string.meth_home_sign_in_card_sub, !hideSignIn) { AppSettings.setHomeSignInHidden(!it) }
    }
}

@Composable
private fun HomeOption(icon: ImageVector, title: Int, subtitle: Int?, on: Boolean, enabled: Boolean = true, onChange: (Boolean) -> Unit) {
    // METH: a search for this option lands here and flashes it.
    Box(Modifier.jumpHighlight(stringResource(title))) {
        SettingsRow(
            icon = icon,
            title = stringResource(title),
            subtitle = subtitle?.let { stringResource(it) },
            enabled = enabled,
            trailing = { IosSwitch(checked = on, onCheckedChange = { if (enabled) onChange(it) }) },
            onClick = { onChange(!on) },
        )
    }
}

@Composable
private fun RowsHeader(hiddenCount: Int) {
    Column(Modifier.padding(start = PAGE_GUTTER, end = PAGE_GUTTER, top = 22.dp, bottom = 6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Label(stringResource(R.string.kilex_home_rows), Modifier.weight(1f))
            if (hiddenCount > 0) {
                Text(
                    text = stringResource(R.string.kilex_home_hidden_count, hiddenCount),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = stringResource(R.string.kilex_home_rows_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(8.dp))
        HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)
    }
}

@Composable
private fun Label(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onBackground,
        modifier = modifier,
    )
}

@Composable
private fun Note(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = PAGE_GUTTER, vertical = 24.dp),
    )
}

/**
 * One Home row: a picture of what's on it, its name and service, the eye, the handle. Holding
 * anywhere on it picks it up too; the handle is there for the people who look for one.
 */
@Composable
private fun HomeRowEntry(
    shelf: HomeShelf,
    hidden: Boolean,
    lifted: Boolean,
    onToggle: () -> Unit,
    onDragStart: () -> Unit,
    onDrag: (Float) -> Unit,
    onDragEnd: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val dim by animateFloatAsState(if (hidden) 0.45f else 1f, label = "row-dim")
    // The gestures outlive a recomposition; they call whatever the latest callbacks are.
    val start by rememberUpdatedState(onDragStart)
    val move by rememberUpdatedState(onDrag)
    val end by rememberUpdatedState(onDragEnd)
    val service = when (shelf.provider) {
        Provider.EXTENSION -> shelf.sourceName ?: stringResource(R.string.kilex_extension_fallback_name)
        else -> stringResource(R.string.kilex_youtube_music)
    }
    val detail = if (hidden) "$service · ${stringResource(R.string.kilex_home_row_hidden)}" else service
    val artShape = if (shelf.layout == ShelfLayout.ROUND) CircleShape else RoundedCornerShape(8.dp)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(if (lifted) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.background.copy(alpha = 0f))
            .pointerInput(Unit) {
                detectDragGesturesAfterLongPress(
                    onDragStart = { start() },
                    onDragEnd = { end() },
                    onDragCancel = { end() },
                    onDrag = { change, amount ->
                        change.consume()
                        move(amount.y)
                    },
                )
            }
            .padding(start = PAGE_GUTTER, end = 4.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AsyncImage(
            model = shelf.items.firstOrNull()?.thumbnailUrl.artworkAt(ROW_ART_PX),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(48.dp)
                .alpha(dim)
                .clip(artShape)
                .thumbnailBorder(artShape)
                .background(MaterialTheme.colorScheme.surfaceVariant),
        )
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f).alpha(dim)) {
            Text(
                text = shelf.title,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = detail,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        IconButton(onClick = onToggle) {
            Icon(
                imageVector = if (hidden) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                contentDescription = stringResource(
                    if (hidden) R.string.kilex_home_show_row else R.string.kilex_home_hide_row,
                    shelf.title,
                ),
                tint = if (hidden) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onBackground,
            )
        }
        Icon(
            imageVector = Icons.Rounded.DragHandle,
            contentDescription = stringResource(R.string.drag_to_reorder),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .size(48.dp)
                .padding(12.dp)
                .pointerInput(Unit) {
                    detectDragGestures(
                        onDragStart = { start() },
                        onDragEnd = { end() },
                        onDragCancel = { end() },
                        onDrag = { change, amount ->
                            change.consume()
                            move(amount.y)
                        },
                    )
                },
        )
    }
}

/** Settings → Customise Home: the full page, as it always was. */
@Composable
fun CustomiseHomePage(
    viewModel: com.meth.music.ui.MainViewModel,
    homeSourceSettings: com.meth.music.data.settings.SourceSettings,
    extensionName: String?,
    contentPadding: PaddingValues,
) {
    val rows by viewModel.homeRows.collectAsStateWithLifecycle()
    val layout by AppSettings.homeLayout.collectAsStateWithLifecycle()
    CustomiseHomeScreen(
        rows = rows,
        layout = layout,
        homeSource = homeSourceSettings.home,
        extensionName = extensionName,
        mainAccount = homeSourceSettings.mainAccount,
        onHomeSource = { source -> AppSettings.setSourceSettings(homeSourceSettings.copy(home = source)) },
        onLayout = viewModel::setHomeLayout,
        contentPadding = contentPadding,
    )
}

/**
 * METH: Customise Home from Home's own button, as a sheet over Home with every control of the
 * page (the same [CustomiseHomeScreen]). Changes show on Home behind at once; ✓ or a swipe keeps
 * them, ✕ puts back everything as it was when the sheet opened.
 */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun CustomiseHomeSheetHost(
    open: Boolean,
    viewModel: com.meth.music.ui.MainViewModel,
    homeSourceSettings: com.meth.music.data.settings.SourceSettings,
    extensionName: String?,
    onDismiss: () -> Unit,
) {
    if (!open) return
    val before = remember { HomeSnapshot.take() }
    com.meth.music.ui.components.MethModalSheet(onDismissRequest = onDismiss) {
        Row(
            Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            com.meth.music.ui.components.MethRoundButton(
                Icons.Rounded.Close,
                stringResource(R.string.meth_cust_cancel),
                onClick = { before.restore(viewModel); onDismiss() },
            )
            Text(
                stringResource(R.string.kilex_customise_home),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                color = com.meth.music.ui.components.methSheetColors().label,
                modifier = Modifier.weight(1f),
            )
            com.meth.music.ui.components.MethRoundButton(
                Icons.Rounded.Check,
                stringResource(R.string.done),
                onClick = onDismiss,
                lit = true,
            )
        }
        Box(Modifier.fillMaxWidth().fillMaxHeight(0.85f)) {
            CustomiseHomePage(viewModel, homeSourceSettings, extensionName, PaddingValues(bottom = 24.dp))
        }
    }
}

/** What Customise Home can change, as it was when the sheet opened, so ✕ can put it back. */
private class HomeSnapshot(
    val layout: HomeLayout,
    val home: HomeSource,
    val flags: List<Boolean>,
) {
    fun restore(viewModel: com.meth.music.ui.MainViewModel) {
        if (AppSettings.homeLayout.value != layout) viewModel.setHomeLayout(layout)
        val sources = AppSettings.sourceSettings.value
        if (sources.home != home) AppSettings.setSourceSettings(sources.copy(home = home))
        AppSettings.setHideHomeMoodChips(flags[0])
        AppSettings.setHideHomeBackdrop(flags[1])
        AppSettings.setHideHomeMoods(flags[2])
        AppSettings.setHideTopPicks(flags[3])
        AppSettings.setHideHomeVideos(flags[4])
        AppSettings.setHideRecents(flags[5])
    }

    companion object {
        fun take() = HomeSnapshot(
            AppSettings.homeLayout.value,
            AppSettings.sourceSettings.value.home,
            listOf(
                AppSettings.hideHomeMoodChips.value, AppSettings.hideHomeBackdrop.value, AppSettings.hideHomeMoods.value,
                AppSettings.hideTopPicks.value, AppSettings.hideHomeVideos.value, AppSettings.hideRecents.value,
            ),
        )
    }
}
