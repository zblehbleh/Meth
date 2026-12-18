package com.meth.music.ui.screens

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.lazy.LazyListItemInfo
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.withFrameNanos
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.toMutableStateList
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.zIndex
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.rounded.Tune
import com.meth.music.sharedui.resources.home_customise
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.meth.music.data.model.CARD_ART_PX
import com.meth.music.data.model.HomeMood
import com.meth.music.data.model.HomeShelf
import com.meth.music.data.model.ShelfItem
import com.meth.music.data.model.artworkAt
import com.meth.music.ui.components.LocalSourceBadges
import com.meth.music.ui.components.PAGE_GUTTER
import com.meth.music.ui.components.SourceBadge
import com.meth.music.ui.components.contextClick
import com.meth.music.ui.components.longPressMenuClickable
import com.meth.music.ui.components.thumbnailBorder

/*
 * Kilex Music: the mood Home — chips that turn the whole page into one mood, the picture
 * behind it, and Speed dial. Drawn with BitChord's own chips, type, corners and touch handling.
 */

/** How tall the picture behind Home is; the feed's first rows sit over its fading end. */
private val BACKDROP_HEIGHT = 460.dp

/**
 * The mood chips: tap one and Home becomes that mood; tap it again for all of Home. METH: hold
 * one and drag it along the row to move it; [onReorder] gets the new order (by
 * [HomeMood.orderKey]) when it is let go.
 */
@Composable
internal fun HomeMoodChips(
    moods: List<HomeMood>,
    selected: HomeMood?,
    onSelect: (HomeMood?) -> Unit,
    modifier: Modifier = Modifier,
    onReorder: (List<String>) -> Unit = {},
    /** METH: a round Customise button ahead of the chips (like Radio's), always in sight. */
    onCustomise: (() -> Unit)? = null,
) {
    val row = remember(moods) { moods.toMutableStateList() }
    val state = rememberLazyListState()
    val haptics = LocalHapticFeedback.current
    val drag = remember(state) { ChipDrag(state) }
    // While a chip is held near either edge, the row scrolls under it, so a chip can be carried
    // from one end to the other in one go.
    LaunchedEffect(drag.key) {
        if (drag.key == null) return@LaunchedEffect
        while (true) {
            val speed = drag.edgeSpeed()
            if (speed != 0f) {
                state.scrollBy(speed)
                drag.swapIfOver(row) { haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove) }
            }
            withFrameNanos { }
        }
    }
    LaunchedEffect(selected?.key) { if (selected != null) state.animateScrollToItem(0) }
    // METH: when other chips arrive (switching Both / YouTube Music / Spotify, or a service's moods
    // loading late), the row starts again at its first chip. A list keeps its first visible chip in
    // view by itself, so without this a row that grew in front of it opened at its ninth chip.
    // Only a new set of chips counts; a drag only reorders them and keeps the place.
    val chipSet = remember(moods) { moods.mapTo(HashSet()) { it.key } }
    LaunchedEffect(chipSet) { if (drag.key == null) state.scrollToItem(0) }
    Row(modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
    if (onCustomise != null) {
        // Outside the row of chips, so dragging a chip never counts it.
        Box(
            modifier = Modifier
                .padding(start = PAGE_GUTTER)
                .size(34.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.8f))
                .clickable(role = androidx.compose.ui.semantics.Role.Button, onClick = onCustomise),
            contentAlignment = Alignment.Center,
        ) {
            androidx.compose.material3.Icon(
                androidx.compose.material.icons.Icons.Rounded.Tune,
                contentDescription = org.jetbrains.compose.resources.stringResource(com.meth.music.sharedui.resources.Res.string.home_customise),
                tint = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.size(18.dp),
            )
        }
    }
    LazyRow(
        state = state,
        horizontalArrangement = Arrangement.spacedBy(CHIP_GAP),
        contentPadding = PaddingValues(start = if (onCustomise != null) CHIP_GAP else PAGE_GUTTER, end = PAGE_GUTTER),
        modifier = Modifier.weight(1f),
    ) {
        // Kilex: on a Home with both services, each chip shows whose mood it is — both marks,
        // overlapped, for a mood that opens both at once.
        val mixed = row.any { it.extensionId != null }
        // METH: the chosen chip comes first (as in the Library), and goes back to its own place
        // when it is cleared, so it is always easy to see and to tap off. Dragging is for an
        // unfiltered row only, since the order shown then is the saved one.
        val chosen = selected?.let { s -> row.firstOrNull { it.key == s.key } }
        val shown = if (chosen == null) row else listOf(chosen) + row.filter { it.key != chosen.key }
        items(shown, key = { it.key }) { mood ->
            val held = mood.key == drag.key
            val lift by animateFloatAsState(if (held) HELD_SCALE else 1f, label = "chipLift")
            Box(
                Modifier
                    .then(
                        if (held) Modifier.zIndex(1f).graphicsLayer {
                            translationX = drag.shift()
                            scaleX = lift
                            scaleY = lift
                        } else Modifier.animateItem(fadeInSpec = null, fadeOutSpec = null),
                    )
                    .pointerInput(mood.key, chosen == null) {
                        if (chosen != null) return@pointerInput
                        detectDragGesturesAfterLongPress(
                            onDragStart = {
                                drag.start(mood.key)
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            },
                            onDrag = { change, amount ->
                                change.consume()
                                drag.by(amount.x)
                                drag.swapIfOver(row) { haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove) }
                            },
                            onDragEnd = { if (drag.stop()) onReorder(row.map { it.orderKey }) },
                            onDragCancel = { if (drag.stop()) onReorder(row.map { it.orderKey }) },
                        )
                    },
            ) {
                KilexChip(
                    text = mood.title,
                    selected = mood.key == chosen?.key,
                    onClick = { onSelect(if (mood.key == chosen?.key) null else mood) },
                    leading = if (!mixed) null else { { MoodMarks(mood) } },
                )
            }
        }
    }
    }
}

/**
 * A held chip. Where it is drawn is worked out from where the row has laid it out now, not from
 * the swaps so far: the start offset plus the finger's travel, less where the chip sits today.
 * So a swap, a scroll or a late layout never makes it jump away from the finger.
 */
private class ChipDrag(private val state: LazyListState) {
    var key by mutableStateOf<Any?>(null)
        private set
    private var startOffset = 0
    private var travel by mutableFloatStateOf(0f)
    /** The index the chip was just moved to; nothing more is swapped until the row shows it there. */
    private var pendingIndex = -1
    private var moved = false

    private fun me(): LazyListItemInfo? = state.layoutInfo.visibleItemsInfo.firstOrNull { it.key == key }

    fun start(k: Any) {
        key = k
        travel = 0f
        moved = false
        pendingIndex = -1
        startOffset = me()?.offset ?: 0
    }

    fun by(dx: Float) { travel += dx }

    /** How far the chip is drawn from where the row put it. */
    fun shift(): Float {
        val now = me() ?: return 0f
        return startOffset + travel - now.offset
    }

    /** Moves the held chip over the one its middle now covers. */
    fun swapIfOver(row: MutableList<HomeMood>, onSwap: () -> Unit) {
        val now = me() ?: return
        if (pendingIndex != -1 && now.index != pendingIndex) return
        pendingIndex = -1
        val centre = now.offset + shift() + now.size / 2f
        val target = state.layoutInfo.visibleItemsInfo.firstOrNull {
            it.key != key && centre > it.offset && centre < it.offset + it.size
        } ?: return
        // Only past the target's middle, in the direction of travel: no flicker at the boundary.
        val past = if (target.index > now.index) centre > target.offset + target.size / 2f else centre < target.offset + target.size / 2f
        if (!past || target.index !in row.indices || now.index !in row.indices) return
        // The row moves with its first item if that is the one moving, so keep it in view.
        val first = state.firstVisibleItemIndex
        val firstOffset = state.firstVisibleItemScrollOffset
        row.add(target.index, row.removeAt(now.index))
        if (now.index == first || target.index == first) state.requestScrollToItem(first, firstOffset)
        pendingIndex = target.index
        moved = true
        onSwap()
    }

    /** Scroll speed while the chip is held against an edge, in pixels a frame. */
    fun edgeSpeed(): Float {
        val now = me() ?: return 0f
        val info = state.layoutInfo
        val left = now.offset + shift()
        val right = left + now.size
        val zone = now.size * 0.6f
        return when {
            left < info.viewportStartOffset + zone && state.canScrollBackward -> -EDGE_SPEED
            right > info.viewportEndOffset - zone && state.canScrollForward -> EDGE_SPEED
            else -> 0f
        }
    }

    /** Lets go; true when the order changed. */
    fun stop(): Boolean {
        val changed = moved
        key = null
        travel = 0f
        moved = false
        pendingIndex = -1
        return changed
    }
}

private const val EDGE_SPEED = 14f

private val CHIP_GAP = 8.dp

/** How much a held chip lifts. */
private const val HELD_SCALE = 1.08f

/** The chosen mood's name, large over its picture. */
@Composable
internal fun HomeMoodTitle(mood: HomeMood) {
    Text(
        text = mood.title,
        style = MaterialTheme.typography.displaySmall,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onBackground,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.padding(start = PAGE_GUTTER, end = PAGE_GUTTER, top = 40.dp, bottom = 18.dp),
    )
}

/**
 * The picture behind the top of Home. A new one fades in over the old; scrolling lifts it a
 * little slower than the page and fades it out. [blurred] is for a song's artwork standing in
 * when the service sent no picture — softened, so it reads as a mood, not a cover.
 *
 * The scroll is read inside the layer, so scrolling redraws the picture without recomposing it.
 */
@Composable
internal fun HomeBackdrop(url: String?, blurred: Boolean, listState: LazyListState) {
    val background = MaterialTheme.colorScheme.background
    Box(
        Modifier
            .fillMaxWidth()
            .height(BACKDROP_HEIGHT)
            .graphicsLayer {
                val scrolled = if (listState.firstVisibleItemIndex == 0) listState.firstVisibleItemScrollOffset.toFloat() else size.height
                translationY = -scrolled * 0.4f
                alpha = (1f - scrolled / size.height).coerceIn(0f, 1f)
            },
    ) {
        Crossfade(targetState = url to blurred, animationSpec = tween(600), label = "home-backdrop") { (picture, soft) ->
            if (picture != null) {
                if (soft) {
                    SoftArtwork(picture, Modifier.fillMaxSize())
                } else {
                    AsyncImage(model = picture, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                }
            }
        }
        // Washed toward the page's own colour, so the title reads in light and dark alike,
        // and gone into it at the foot, so the rows below sit on plain page.
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to background.copy(alpha = if (blurred) 0.55f else 0.35f),
                        0.55f to background.copy(alpha = 0.6f),
                        1f to background,
                    ),
                ),
        )
    }
}

/**
 * A picture blurred deep, for a backdrop a page scrolls over. Blurred once as it loads
 * ([rememberBlurredPicture]), not by a blur effect: an effect is worked out again on every frame
 * the screen draws (while a page scrolls over it, that's every frame) and made scrolling stutter.
 */
@Composable
internal fun SoftArtwork(url: String?, modifier: Modifier = Modifier) {
    AsyncImage(
        model = com.meth.music.ui.components.rememberBlurredPicture(url),
        contentDescription = null,
        contentScale = ContentScale.Crop,
        filterQuality = androidx.compose.ui.graphics.FilterQuality.High,
        modifier = modifier,
    )
}

private val DialShape = RoundedCornerShape(14.dp)
/** Three rows a page. A phone fits three columns; a tablet or a phone on its side fits more. */
private const val DIAL_ROWS = 3
private const val DIAL_MIN_COLUMNS = 3
private const val DIAL_MAX_COLUMNS = 8
/** A tile is never drawn narrower than this, so a wide screen gets more columns, not giant tiles. */
private val DIAL_TILE_MIN = 140.dp

/**
 * Speed dial: the places you go back to, as a grid of tiles a page at a time. The first page
 * leads with one large tile — the first pinned playlist, or the one played most lately.
 */
@Composable
internal fun SpeedDialShelf(
    shelf: HomeShelf,
    onItemClick: (ShelfItem) -> Unit,
    onItemLongPress: ((ShelfItem) -> Unit)?,
) {
    Column(Modifier.padding(bottom = 26.dp)) {
        SectionHeader(title = localizeShelfTitle(shelf.title), subtitle = localizeShelfSubtitle(shelf.subtitle))
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val gap = 10.dp
            val inner = maxWidth - PAGE_GUTTER * 2
            val columns = ((inner + gap) / (DIAL_TILE_MIN + gap)).toInt().coerceIn(DIAL_MIN_COLUMNS, DIAL_MAX_COLUMNS)
            val tile = (inner - gap * (columns - 1)) / columns
            // The lead page holds the large tile (2 × 2 places), the small ones beside it on its
            // two rows, and one full row under it. On a phone (3 columns) that is 1 + 2 + 3.
            val beside = columns - 2
            val leadCount = 1 + beside * 2 + columns
            val pages = remember(shelf.items, columns) {
                listOf(shelf.items.take(leadCount)) + shelf.items.drop(leadCount).chunked(columns * DIAL_ROWS)
            }
            val pager = rememberPagerState { pages.size }
            Column {
            HorizontalPager(
                state = pager,
                contentPadding = PaddingValues(horizontal = PAGE_GUTTER),
                pageSpacing = PAGE_GUTTER,
                verticalAlignment = Alignment.Top,
            ) { page ->
                val items = pages[page]
                Column(verticalArrangement = Arrangement.spacedBy(gap)) {
                    if (page == 0) {
                        Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                            items.firstOrNull()?.let { DialTile(it, tile * 2 + gap, large = true, onItemClick, onItemLongPress) }
                            Column(verticalArrangement = Arrangement.spacedBy(gap)) {
                                items.drop(1).take(beside * 2).chunked(beside).forEach {
                                    DialRow(it, tile, gap, onItemClick, onItemLongPress)
                                }
                            }
                        }
                        DialRow(items.drop(1 + beside * 2), tile, gap, onItemClick, onItemLongPress)
                    } else {
                        items.chunked(columns).forEach { DialRow(it, tile, gap, onItemClick, onItemLongPress) }
                    }
                }
            }
            if (pages.size > 1) PageDots(count = pages.size, current = pager.currentPage)
            }
        }
    }
}

@Composable
private fun DialRow(items: List<ShelfItem>, tile: Dp, gap: Dp, onClick: (ShelfItem) -> Unit, onLongPress: ((ShelfItem) -> Unit)?) {
    if (items.isEmpty()) return
    Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
        items.forEach { DialTile(it, tile, large = false, onClick, onLongPress) }
    }
}

@Composable
private fun DialTile(
    item: ShelfItem,
    size: Dp,
    large: Boolean,
    onClick: (ShelfItem) -> Unit,
    onLongPress: ((ShelfItem) -> Unit)?,
) {
    val longPress = onLongPress?.let { { it(item) } }
    Box(
        Modifier
            .size(size)
            .clip(DialShape)
            .thumbnailBorder(DialShape)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .longPressMenuClickable(onClick = { onClick(item) }, onLongClick = longPress)
            .contextClick(longPress),
    ) {
        AsyncImage(
            model = item.thumbnailUrl.artworkAt(CARD_ART_PX),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        // The name over the foot of the picture, on a shade that keeps it readable on any cover.
        Box(
            Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(0.45f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.72f))),
        )
        Text(
            text = item.title,
            style = if (large) MaterialTheme.typography.titleMedium else MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = Color.White,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.align(Alignment.BottomStart).padding(if (large) 12.dp else 8.dp),
        )
        if (LocalSourceBadges.current) {
            SourceBadge(
                provider = item.provider,
                modifier = Modifier.align(Alignment.TopEnd).padding(6.dp),
                sourceName = item.sourceName,
            )
        }
    }
}

/** Which page of a pager is showing: the current dot stretches into a pill. */
@Composable
private fun PageDots(count: Int, current: Int) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
    ) {
        repeat(count) { index ->
            val on = index == current
            val width by animateDpAsState(if (on) 18.dp else 6.dp, label = "dot-width")
            val colour by animateColorAsState(
                if (on) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                label = "dot-colour",
            )
            Box(Modifier.width(width).height(6.dp).clip(CircleShape).background(colour))
        }
    }
}

/** A mood chip's service marks: YouTube Music's, the extension's, or both overlapped. */
@Composable
private fun MoodMarks(mood: HomeMood) {
    val size = 16.dp
    Row(horizontalArrangement = Arrangement.spacedBy(-5.dp)) {
        if (mood.params.isNotBlank()) {
            com.meth.music.ui.components.SourceMark(com.meth.music.data.model.Provider.YOUTUBE_MUSIC, size = size)
        }
        if (mood.extensionId != null) {
            com.meth.music.ui.components.SourceMark(com.meth.music.data.model.Provider.EXTENSION, mood.extensionName, size = size)
        }
    }
}
