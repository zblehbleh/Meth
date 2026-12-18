package com.meth.music.ui.components

import android.provider.Settings
import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.meth.music.R
import com.meth.music.data.settings.AppSettings
import com.meth.music.ui.icons.SfIcons
import com.meth.music.ui.player.PlayerBackHandler
import com.meth.music.ui.utils.containSheetGestures
import kotlinx.coroutines.launch

/*
 * METH: the parts every menu sheet is built from (docs/design/meth-app-mock.html, "sheets"):
 * a card that floats 8 dp in from the screen's edges, 34 dp corners, a grab bar, the item on top,
 * three big tiles for what is reached for most, then rounded groups of 54 dp rows. Red rows sit
 * last. One set of parts, so every menu in the app reads as the same thing.
 */

@Composable
private fun reducedMotion(): Boolean {
    val context = LocalContext.current
    val app by AppSettings.reduceAnimation.collectAsStateWithLifecycle()
    val system = remember(context) {
        runCatching {
            Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
        }.getOrDefault(false)
    }
    return app || system
}

/**
 * The sheet itself, drawn in place over whatever it is composed on top of (the page, or the
 * player inside its own window). [item] is non-null while it is wanted; the last one is kept so
 * the sheet can slide away after the caller has let go of it.
 *
 * Pull it down to close: by the grab bar, or by pulling past the top of its list.
 */
@Composable
fun <T : Any> MethSheetOverlay(
    item: T?,
    onDismiss: () -> Unit,
    /** Called once the sheet has fully gone (for [MethSheetDialog]). */
    onGone: () -> Unit = {},
    /** Kept under the list, never scrolled away (the picker's "Add to 2 playlists"). */
    footer: (@Composable ColumnScope.(T) -> Unit)? = null,
    content: @Composable ColumnScope.(T) -> Unit,
) {
    var last by remember { mutableStateOf<T?>(null) }
    if (item != null && item != last) SideEffect { last = item }
    val shown = item ?: last ?: return
    val open = item != null
    val reduceMotion = reducedMotion()
    val colors = methSheetColors()
    val scope = rememberCoroutineScope()

    val progress = remember { Animatable(0f) }
    // How far a finger has pulled the sheet down, in px.
    val drag = remember { Animatable(0f) }
    LaunchedEffect(open) {
        if (open) {
            drag.snapTo(0f)
            progress.animateTo(
                1f,
                if (reduceMotion) tween(140, easing = LinearEasing) else spring(dampingRatio = 0.88f, stiffness = 420f),
            )
        } else {
            progress.animateTo(0f, tween(if (reduceMotion) 110 else 240, easing = FastOutSlowInEasing))
            last = null
            onGone()
        }
    }
    PlayerBackHandler(enabled = open, onBack = onDismiss)
    KeyboardLiftsSheet(open)

    var sheetHeight by remember { mutableStateOf(1f) }
    fun release(velocity: Float) {
        val far = drag.value > sheetHeight * 0.28f || velocity > 1800f
        if (far && open) onDismiss() else scope.launch { drag.animateTo(0f, spring(dampingRatio = 0.9f, stiffness = 500f)) }
    }
    val pull = remember(open) {
        object : NestedScrollConnection {
            // Pushing up while pulled down closes the gap before the list scrolls.
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (available.y < 0f && drag.value > 0f) {
                    val used = maxOf(available.y, -drag.value)
                    scope.launch { drag.snapTo(drag.value + used) }
                    return Offset(0f, used)
                }
                return Offset.Zero
            }

            // Pulling down past the top of the list pulls the sheet.
            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (available.y > 0f && source == NestedScrollSource.UserInput) {
                    scope.launch { drag.snapTo(drag.value + available.y) }
                    return Offset(0f, available.y)
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (drag.value > 0f) {
                    release(available.y)
                    return available
                }
                return Velocity.Zero
            }
        }
    }

    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .containSheetGestures()
            .then(if (open) Modifier else Modifier.pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent().changes.forEach { it.consume() } } }),
    ) {
        val maxSheet = maxHeight * 0.86f
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = progress.value.coerceIn(0f, 1f) * (1f - (drag.value / sheetHeight).coerceIn(0f, 1f) * 0.6f) }
                .background(Color.Black.copy(alpha = if (colors.dark) 0.5f else 0.32f))
                .clickable(remember { MutableInteractionSource() }, indication = null, enabled = open, onClick = onDismiss),
        )
        val shape = RoundedCornerShape(34.dp)
        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .padding(start = 8.dp, end = 8.dp, bottom = 8.dp)
                .widthIn(max = 560.dp)
                .fillMaxWidth()
                .heightIn(max = maxSheet)
                .graphicsLayer {
                    sheetHeight = size.height.coerceAtLeast(1f)
                    val p = progress.value
                    translationY = (1f - p) * (size.height + 24.dp.toPx()) + drag.value.coerceAtLeast(0f)
                    if (reduceMotion) {
                        translationY = drag.value.coerceAtLeast(0f)
                        alpha = p.coerceIn(0f, 1f)
                    }
                }
                .shadow(30.dp, shape, ambientColor = Color.Black.copy(alpha = 0.4f), spotColor = Color.Black.copy(alpha = 0.4f))
                .clip(shape)
                .background(colors.sheet)
                .pointerInput(Unit) {},
        ) {
            // The grab bar, and a strip around it big enough for a thumb to pull.
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(22.dp)
                    .draggable(
                        rememberDraggableState { delta -> scope.launch { drag.snapTo((drag.value + delta).coerceAtLeast(0f)) } },
                        Orientation.Vertical,
                        onDragStopped = { v -> release(v) },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    Modifier
                        .size(width = 38.dp, height = 5.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(colors.sub.copy(alpha = 0.35f)),
                )
            }
            Column(
                Modifier
                    .weight(1f, fill = false)
                    .nestedScroll(pull)
                    .verticalScroll(rememberScrollState())
                    .padding(start = 14.dp, end = 14.dp, bottom = if (footer == null) 18.dp else 4.dp),
            ) {
                content(shown)
            }
            if (footer != null) {
                Column(Modifier.padding(start = 14.dp, end = 14.dp, bottom = 14.dp)) { footer(shown) }
            }
        }
    }
}

/**
 * [MethSheetOverlay] in a window of its own, for a menu opened from inside a page (the artist
 * page's ⋯), where there is no full-screen spot to compose it in.
 */
@Composable
fun MethSheetDialog(
    visible: Boolean,
    onDismiss: () -> Unit,
    footer: (@Composable ColumnScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    var mounted by remember { mutableStateOf(false) }
    if (visible && !mounted) SideEffect { mounted = true }
    if (!visible && !mounted) return
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        val window = (LocalView.current.parent as? DialogWindowProvider)?.window
        SideEffect {
            window?.setDimAmount(0f)
            window?.setWindowAnimations(0)
        }
        MethSheetOverlay(
            item = Unit.takeIf { visible },
            onDismiss = onDismiss,
            onGone = { mounted = false },
            footer = footer?.let { f -> { f() } },
        ) {
            content()
        }
    }
}

/** A round grey button for a sheet's corners: X to close, ‹ to go back. */
@Composable
fun MethRoundButton(icon: ImageVector, contentDescription: String, onClick: () -> Unit, lit: Boolean = false) {
    val colors = methSheetColors()
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.88f else 1f, spring(dampingRatio = 0.6f, stiffness = 700f), label = "round")
    Box(
        Modifier
            .size(38.dp)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(CircleShape)
            .background(if (lit) colors.on else colors.label.copy(alpha = 0.08f))
            .clickable(interaction, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription, tint = if (lit) colors.onText else colors.label, modifier = Modifier.size(17.dp))
    }
}

/** The item a menu is about, on top: its cover, name and line under it, and an X. */
@Composable
fun MethItemHeader(
    artwork: Any?,
    title: String,
    subtitle: String?,
    onClose: () -> Unit,
    round: Boolean = false,
    wide: Boolean = false,
    titleContent: (@Composable () -> Unit)? = null,
) {
    val colors = methSheetColors()
    val artShape = if (round) CircleShape else RoundedCornerShape(10.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .padding(start = 4.dp, top = 2.dp, bottom = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AsyncImage(
            model = artwork,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(width = if (wide) 92.dp else 52.dp, height = 52.dp)
                .clip(artShape)
                .background(colors.card),
        )
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            if (titleContent != null) {
                titleContent()
            } else {
                Text(
                    title,
                    color = colors.label,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (!subtitle.isNullOrBlank()) {
                Text(subtitle, color = colors.sub, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        Spacer(Modifier.width(10.dp))
        MethRoundButton(SfIcons.Close, stringResource(R.string.close), onClose)
    }
}

/** A step's header: ‹ back (or nothing), the title in the middle, X or a lit ✓ on the right. */
@Composable
fun MethTitleHeader(
    title: String,
    onBack: (() -> Unit)?,
    onClose: (() -> Unit)? = null,
    onDone: (() -> Unit)? = null,
    subtitle: String? = null,
) {
    val colors = methSheetColors()
    Row(
        Modifier
            .fillMaxWidth()
            .padding(top = 2.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) MethRoundButton(SfIcons.ArrowBack, stringResource(R.string.back), onBack) else Spacer(Modifier.size(38.dp))
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(title, color = colors.label, fontSize = 17.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (!subtitle.isNullOrBlank()) Text(subtitle, color = colors.sub, fontSize = 13.sp, maxLines = 1)
        }
        when {
            onDone != null -> MethRoundButton(SfIcons.Check, stringResource(R.string.done), onDone, lit = true)
            onClose != null -> MethRoundButton(SfIcons.Close, stringResource(R.string.close), onClose)
            else -> Spacer(Modifier.size(38.dp))
        }
    }
}

/** Up to three big tiles for the actions reached for most. */
@Composable
fun MethTiles(content: @Composable RowScope.() -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(bottom = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        content = content,
    )
}

/** One big tile: the glyph over a short label. [on] lights it (a liked song, a running timer). */
@Composable
fun RowScope.MethTile(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    on: Boolean = false,
    tint: Color? = null,
    enabled: Boolean = true,
) {
    val colors = methSheetColors()
    val view = LocalView.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.93f else 1f, spring(dampingRatio = 0.6f, stiffness = 700f), label = "tile")
    val text = when {
        on -> colors.onText
        enabled -> colors.label
        else -> colors.sub
    }
    Column(
        Modifier
            .weight(1f)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(RoundedCornerShape(16.dp))
            .background(if (on) colors.on else colors.card)
            .clickable(interaction, indication = null, enabled = enabled) {
                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                onClick()
            }
            .padding(start = 4.dp, end = 4.dp, top = 14.dp, bottom = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(icon, null, tint = if (on) colors.onText else tint ?: text, modifier = Modifier.size(22.dp))
        Spacer(Modifier.height(7.dp))
        Text(label, color = text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/**
 * A rounded group of rows with thin lines between them. A group whose rows all turn out to be
 * absent draws nothing at all, gap included, so a menu never shows an empty card.
 */
@Composable
fun MethGroup(content: @Composable () -> Unit) {
    val colors = methSheetColors()
    val gaps = remember { GroupLines() }
    val density = androidx.compose.ui.platform.LocalDensity.current
    val inset = with(density) { 54.dp.toPx() }
    val radius = with(density) { 20.dp.toPx() }
    val line = with(density) { 1.dp.toPx() }
    Layout(
        content = content,
        modifier = Modifier.drawWithContent {
            if (gaps.height <= 0) return@drawWithContent
            val h = gaps.height.toFloat()
            drawRoundRect(colors.card, size = Size(size.width, h), cornerRadius = CornerRadius(radius))
            val clip = Path().apply {
                addRoundRect(androidx.compose.ui.geometry.RoundRect(0f, 0f, size.width, h, CornerRadius(radius)))
            }
            clipPath(clip) { this@drawWithContent.drawContent() }
            gaps.lines.forEach { y ->
                drawRect(colors.line, topLeft = Offset(inset, y - line / 2f), size = Size(size.width - inset, line))
            }
        },
    ) { measurables, constraints ->
        val loose = constraints.copy(minHeight = 0, maxHeight = Constraints.Infinity)
        val placeables = measurables.map { it.measure(loose) }.filter { it.height > 0 }
        val width = constraints.maxWidth
        val total = placeables.sumOf { it.height }
        gaps.height = total
        gaps.lines.clear()
        var y = 0
        placeables.forEachIndexed { i, p ->
            if (i > 0) gaps.lines += y.toFloat()
            y += p.height
        }
        val gap = if (total > 0) 10.dp.roundToPx() else 0
        layout(width, total + gap) {
            var top = 0
            placeables.forEach { p ->
                p.place(0, top)
                top += p.height
            }
        }
    }
}

private class GroupLines {
    var height = 0
    val lines = ArrayList<Float>()
}

/** One 54 dp row of a [MethGroup]: icon, label (and a dim line), then a value or [trailing]. */
@Composable
fun MethRow(
    icon: ImageVector?,
    label: String,
    onClick: (() -> Unit)?,
    description: String? = null,
    value: String? = null,
    valueColor: Color? = null,
    iconTint: Color? = null,
    red: Boolean = false,
    enabled: Boolean = true,
    trailing: (@Composable () -> Unit)? = null,
) {
    val colors = methSheetColors()
    val view = LocalView.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val alpha = if (enabled) 1f else 0.4f
    val text = (if (red) colors.red else colors.label).copy(alpha = alpha)
    Row(
        Modifier
            .fillMaxWidth()
            .background(if (pressed) colors.pressed else Color.Transparent)
            .then(
                if (onClick != null) {
                    Modifier.clickable(interaction, indication = null, enabled = enabled) {
                        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                        onClick()
                    }
                } else {
                    Modifier
                },
            )
            .heightIn(min = 54.dp)
            .padding(start = 14.dp, end = 14.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(26.dp), contentAlignment = Alignment.Center) {
            if (icon != null) {
                Icon(icon, null, tint = (iconTint ?: text).let { it.copy(alpha = it.alpha * alpha) }, modifier = Modifier.size(21.dp))
            }
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(label, color = text, fontSize = 16.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (description != null) {
                Text(description, color = colors.sub.copy(alpha = colors.sub.alpha * alpha), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        if (value != null) {
            Spacer(Modifier.width(10.dp))
            Text(value, color = (valueColor ?: colors.sub).copy(alpha = alpha), fontSize = 14.sp, maxLines = 1)
        }
        if (trailing != null) {
            Spacer(Modifier.width(8.dp))
            trailing()
        }
    }
}

/** A small grey line under a group, saying what a row above it does. */
@Composable
fun MethNote(text: String) {
    Text(
        text,
        color = methSheetColors().sub,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        modifier = Modifier.padding(start = 14.dp, end = 14.dp, top = 0.dp, bottom = 10.dp),
    )
}

/** The main button: a full-width pill, white on dark and black on light. */
@Composable
fun MethPill(label: String, onClick: () -> Unit, enabled: Boolean = true, icon: ImageVector? = null) {
    val colors = methSheetColors()
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.96f else 1f, spring(dampingRatio = 0.6f, stiffness = 700f), label = "pill")
    Row(
        Modifier
            .fillMaxWidth()
            .padding(top = 6.dp)
            .graphicsLayer { scaleX = scale; scaleY = scale; alpha = if (enabled) 1f else 0.4f }
            .height(52.dp)
            .clip(RoundedCornerShape(26.dp))
            .background(colors.on)
            .clickable(interaction, indication = null, enabled = enabled, onClick = onClick),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, null, tint = colors.onText, modifier = Modifier.size(19.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(label, color = colors.onText, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
    }
}

/**
 * While a sheet is up, the keyboard only reports its height and the sheet lifts itself by it
 * (imePadding). Without this the window was also panned up for a field in the sheet, and the two
 * together threw Rename to the very top of the screen.
 */
@Composable
private fun KeyboardLiftsSheet(active: Boolean) {
    val view = LocalView.current
    DisposableEffect(active, view) {
        val window = (view.parent as? DialogWindowProvider)?.window ?: view.context.findWindow()
        if (!active || window == null) return@DisposableEffect onDispose {}
        val before = window.attributes.softInputMode
        val mask = android.view.WindowManager.LayoutParams.SOFT_INPUT_MASK_ADJUST
        @Suppress("DEPRECATION")
        window.setSoftInputMode((before and mask.inv()) or android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        onDispose { window.setSoftInputMode(before) }
    }
}

private tailrec fun android.content.Context.findWindow(): android.view.Window? = when (this) {
    is android.app.Activity -> window
    is android.content.ContextWrapper -> baseContext.findWindow()
    else -> null
}

/**
 * The "Are you sure?" pop-up for something that can't be undone (Delete, Block): a small card in
 * the sheet's colours with the question, what it means, Cancel, and the action in red.
 */
@Composable
fun MethConfirm(
    visible: Boolean,
    title: String,
    message: String?,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    if (!visible) return
    val colors = methSheetColors()
    val view = LocalView.current
    Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .widthIn(max = 320.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(28.dp))
                .background(colors.sheet)
                .padding(start = 20.dp, end = 20.dp, top = 22.dp, bottom = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                title,
                color = colors.label,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
            if (message != null) {
                Spacer(Modifier.height(8.dp))
                Text(
                    message,
                    color = colors.sub,
                    fontSize = 14.sp,
                    lineHeight = 19.sp,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                )
            }
            Spacer(Modifier.height(20.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ConfirmButton(stringResource(com.meth.music.R.string.cancel), colors.card, colors.label, Modifier.weight(1f), onDismiss)
                ConfirmButton(confirmLabel, colors.red, Color.White, Modifier.weight(1f)) {
                    view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                    onDismiss()
                    onConfirm()
                }
            }
        }
    }
}

@Composable
private fun ConfirmButton(label: String, fill: Color, text: Color, modifier: Modifier, onClick: () -> Unit) {
    Box(
        modifier
            .height(48.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(fill)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, color = text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}
