package com.meth.music.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.input.pointer.positionChange
import kotlin.math.abs
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

internal val CardShape = RoundedCornerShape(24.dp)
internal val TileShape = RoundedCornerShape(16.dp)
internal val WELL_SIZE = 34.dp

/** The fill behind a card's rows. */
@Composable
internal fun cardColor(): Color = MaterialTheme.colorScheme.surfaceVariant

/** The soft circle every row icon sits in. */
@Composable
internal fun wellColor(): Color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.08f)

/** The dashed line between two rows of a card. */
@Composable
internal fun DashedDivider(modifier: Modifier = Modifier) {
    val color = MaterialTheme.colorScheme.outline
    Canvas(modifier.fillMaxWidth().height(1.dp)) {
        val dash = 4.dp.toPx()
        drawLine(
            color = color,
            start = Offset(0f, size.height / 2),
            end = Offset(size.width, size.height / 2),
            strokeWidth = 1.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(dash, dash)),
        )
    }
}

/** A row's icon in its round well. */
@Composable
internal fun IconWell(
    icon: ImageVector? = null,
    painter: Painter? = null,
    modifier: Modifier = Modifier,
    tint: Color = MaterialTheme.colorScheme.onBackground,
    background: Color = wellColor(),
    size: Dp = WELL_SIZE,
) {
    Box(
        modifier.size(size).clip(CircleShape).background(background),
        contentAlignment = Alignment.Center,
    ) {
        val glyph = Modifier.size(size * 0.53f)
        when {
            painter != null -> Icon(painter, contentDescription = null, tint = tint, modifier = glyph)
            icon != null -> Icon(icon, contentDescription = null, tint = tint, modifier = glyph)
        }
    }
}

/** One choice on a [TilePicker]: its words, and a glyph or a small drawing above them. */
internal class TileOption(
    val label: String,
    val icon: ImageVector? = null,
    val caption: String? = null,
    val art: (@Composable (selected: Boolean) -> Unit)? = null,
)

/**
 * A few choices as tiles side by side, the picked one lit in the accent. Wraps onto a second row
 * past [columns] rather than scrolling sideways (the owner never wants sideways scrolling).
 */
@Composable
internal fun TilePicker(
    options: List<TileOption>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    disabled: Set<Int> = emptySet(),
    columns: Int = when {
        options.size <= 4 -> options.size
        options.size == 6 -> 3
        else -> 3
    },
    /** METH: a short last row shares the whole width instead of leaving a gap. */
    fillLastRow: Boolean = false,
) {
    val haptics = LocalHapticFeedback.current
    Column(modifier.alpha(if (enabled) 1f else 0.45f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        options.chunked(columns.coerceAtLeast(1)).forEachIndexed { rowIndex, row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEachIndexed { i, option ->
                    val index = rowIndex * columns + i
                    val selected = index == selectedIndex
                    val usable = enabled && index !in disabled
                    val fill by animateColorAsState(
                        if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                        else MaterialTheme.colorScheme.onBackground.copy(alpha = 0.05f),
                        label = "tileFill",
                    )
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 64.dp)
                            .clip(TileShape)
                            .background(fill)
                            .then(
                                if (selected) Modifier.border(2.dp, MaterialTheme.colorScheme.primary, TileShape)
                                else Modifier,
                            )
                            .clickable(enabled = usable) {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSelect(index)
                            }
                            .alpha(if (usable) 1f else 0.4f)
                            .padding(horizontal = 6.dp, vertical = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        val tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        when {
                            option.art != null -> {
                                option.art.invoke(selected)
                                Spacer(Modifier.height(6.dp))
                            }
                            option.icon != null -> {
                                Icon(option.icon, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
                                Spacer(Modifier.height(4.dp))
                            }
                        }
                        Text(
                            text = option.label,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        option.caption?.let {
                            Text(
                                text = it,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                maxLines = 3,
                            )
                        }
                    }
                }
                if (!fillLastRow) repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

/** [TilePicker] with words only. */
@Composable
internal fun TilePicker(
    labels: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    disabled: Set<Int> = emptySet(),
) = TilePicker(labels.map { TileOption(it) }, selectedIndex, onSelect, modifier, enabled, disabled)

/**
 * METH: a level picked on a meter, the new slider for every Settings page. A row of bars rising
 * from left to right (the Sound page's own picture), lit up to a fader cap that follows the finger
 * the whole way, snaps to the nearest level with a click each time it passes one, and settles on a
 * spring when let go. Tap anywhere to jump there.
 *
 * Built on the finger, not on the picked level: the gesture is keyed on [count] alone, so a pick
 * made mid-drag never restarts it (the old dot slider stopped after one step for that reason).
 */
@Composable
internal fun StepSlider(
    count: Int,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    if (count < 2) return
    MeterSlider(
        fraction = selectedIndex.coerceIn(0, count - 1) / (count - 1f),
        stops = count,
        onChange = { f -> onSelect((f * (count - 1)).roundToInt().coerceIn(0, count - 1)) },
        modifier = modifier,
        enabled = enabled,
    )
}

/**
 * The meter itself. [fraction] 0..1 is the value; [stops] the number of levels it snaps to (0 for
 * a smooth one); [onChange] gets each new value (snapped) while the finger moves, [onFinished]
 * once it lifts.
 */
@Composable
internal fun MeterSlider(
    fraction: Float,
    stops: Int,
    onChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onFinished: () -> Unit = {},
) {
    val haptics = LocalHapticFeedback.current
    val latestChange = rememberUpdatedState(onChange)
    val latestFinished = rememberUpdatedState(onFinished)
    val latestValue = rememberUpdatedState(fraction)
    // Where the finger is (null when it is not down): the cap follows it, not the snapped value.
    var finger by remember { mutableStateOf<Float?>(null) }
    val settled by animateFloatAsState(
        fraction.coerceIn(0f, 1f),
        spring(dampingRatio = 0.62f, stiffness = 520f),
        label = "meter",
    )
    val lit = MaterialTheme.colorScheme.onBackground
    val idle = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.13f)
    val pressed by remember { derivedStateOf { finger != null } }
    val capHeight by animateDpAsState(if (pressed) 40.dp else 34.dp, spring(dampingRatio = 0.55f, stiffness = 700f), label = "cap")
    fun snap(f: Float): Float = if (stops >= 2) ((f * (stops - 1)).roundToInt() / (stops - 1f)) else f
    Box(
        modifier
            .fillMaxWidth()
            .height(48.dp)
            .alpha(if (enabled) 1f else 0.4f)
            .semantics {
                progressBarRangeInfo = ProgressBarRangeInfo(
                    fraction.coerceIn(0f, 1f), 0f..1f, (stops - 2).coerceAtLeast(0),
                )
                if (!enabled) disabled()
                else setProgress { target ->
                    val next = snap(target.coerceIn(0f, 1f))
                    if (abs(next - latestValue.value) > 0.0001f) {
                        latestChange.value(next)
                        latestFinished.value()
                        true
                    } else {
                        false
                    }
                }
            }
            .then(
                if (!enabled) Modifier else Modifier.pointerInput(stops) {
                    fun at(x: Float): Float {
                        val pad = 14.dp.toPx()
                        return ((x - pad) / (size.width - 2 * pad).coerceAtLeast(1f)).coerceIn(0f, 1f)
                    }
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        var lastSent = latestValue.value
                        fun move(fraction: Float) {
                            finger = fraction
                            val snapped = snap(fraction)
                            if (abs(snapped - lastSent) <= 0.0001f) return
                            lastSent = snapped
                            if (stops >= 2) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            latestChange.value(snapped)
                        }
                        try {
                            move(at(down.position.x))
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                if (!change.pressed) break
                                if (change.positionChange() != Offset.Zero) {
                                    change.consume()
                                    move(at(change.position.x))
                                }
                            }
                            latestFinished.value()
                        } finally {
                            finger = null
                        }
                    }
                },
            ),
        contentAlignment = Alignment.CenterStart,
    ) {
        Canvas(Modifier.fillMaxWidth().height(48.dp)) {
            val pad = 14.dp.toPx()
            val width = size.width - 2 * pad
            val bars = BAR_COUNT
            val gap = width / bars
            val barWidth = gap * 0.55f
            val capX = pad + width * (finger ?: settled)
            val maxH = size.height * 0.62f
            for (i in 0 until bars) {
                val x = pad + gap * (i + 0.5f)
                // Rising from a third to full height: the level reads at a glance.
                val h = maxH * (0.3f + 0.7f * (i + 0.5f) / bars)
                val on = x <= capX
                drawRoundRect(
                    color = if (on) lit.copy(alpha = 0.35f + 0.65f * ((i + 0.5f) / bars)) else idle,
                    topLeft = Offset(x - barWidth / 2, size.height / 2 + maxH / 2 - h),
                    size = androidx.compose.ui.geometry.Size(barWidth, h),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(barWidth / 2),
                )
            }
            // A tick under each level, so the steps can be seen before touching.
            if (stops >= 2) for (k in 0 until stops) {
                val x = pad + width * k / (stops - 1f)
                drawCircle(if (x <= capX) lit else idle.copy(alpha = 0.5f), radius = 2.dp.toPx(), center = Offset(x, size.height / 2 + maxH / 2 + 6.dp.toPx()))
            }
            // The fader cap: a white capsule with a line across it, and a soft shadow.
            val capW = 14.dp.toPx()
            val capH = capHeight.toPx()
            val top = size.height / 2 - capH / 2 - 2.dp.toPx()
            drawRoundRect(Color.Black.copy(alpha = 0.25f), Offset(capX - capW / 2, top + 2.dp.toPx()), androidx.compose.ui.geometry.Size(capW, capH), androidx.compose.ui.geometry.CornerRadius(capW / 2))
            drawRoundRect(Color.White, Offset(capX - capW / 2, top), androidx.compose.ui.geometry.Size(capW, capH), androidx.compose.ui.geometry.CornerRadius(capW / 2))
            drawLine(Color.Black.copy(alpha = 0.35f), Offset(capX - capW * 0.28f, top + capH / 2), Offset(capX + capW * 0.28f, top + capH / 2), strokeWidth = 2.dp.toPx())
        }
    }
}

private const val BAR_COUNT = 28

/** A setting picked on a [StepSlider]: its name and the picked level's name above the dots. */
@Composable
internal fun StepSliderRow(
    icon: ImageVector,
    title: String,
    labels: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    subtitle: String? = null,
    badge: String? = null,
    enabled: Boolean = true,
) {
    Column(Modifier.padding(start = ROW_INSET, end = ROW_INSET, top = 12.dp, bottom = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconWell(icon)
            Spacer(Modifier.size(ICON_GAP))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(title, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onBackground)
                    if (badge != null) {
                        Spacer(Modifier.size(8.dp))
                        Badge(badge)
                    }
                }
                subtitle?.let {
                    Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Text(
                labels.getOrNull(selectedIndex).orEmpty(),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        Spacer(Modifier.height(6.dp))
        StepSlider(labels.size, selectedIndex, onSelect, enabled = enabled)
        // Every level's name under it, the picked one bright.
        Row(Modifier.fillMaxWidth().padding(horizontal = 2.dp)) {
            labels.forEachIndexed { i, label ->
                Text(
                    label,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (i == selectedIndex) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = if (i == selectedIndex) androidx.compose.ui.text.font.FontWeight.Bold else null,
                    textAlign = when (i) {
                        0 -> TextAlign.Start
                        labels.lastIndex -> TextAlign.End
                        else -> TextAlign.Center
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

/** A short page description under a page's big title. */
@Composable
internal fun PageLead(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 20.dp, end = 20.dp, bottom = 14.dp),
    )
}

/** The big drawing card a page opens with. */
@Composable
internal fun HeroCard(
    modifier: Modifier = Modifier,
    background: Color = cardColor(),
    content: @Composable () -> Unit,
) {
    Box(
        modifier
            .fillMaxWidth()
            .padding(start = GROUP_INSET, end = GROUP_INSET, bottom = 14.dp)
            .clip(CardShape)
            .background(background)
            .padding(16.dp),
    ) { content() }
}

/** Rounds a 0..1 fraction to a percent, for screen readers and labels. */
internal fun percent(fraction: Float): Int = (fraction * 100).roundToInt()

/** METH: brand colours for other apps' rows (their icon circle), so they stand apart from METH's own grey ones. */
internal object BrandColors {
    val Discord = Color(0xFF5865F2)
    val LastFm = Color(0xFFD51007)
    val ListenBrainz = Color(0xFFEB743B)
    val Spotify = Color(0xFF1ED760)
    val YouTube = Color(0xFFFF0033)
}

/**
 * METH: one on/off setting as a row with METH's switch, reading and writing [value] itself. Kept
 * out of the settings page's own body, which is near the size a single method may have.
 */
@androidx.compose.runtime.Composable
internal fun MethSettingSwitch(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    @androidx.annotation.StringRes subtitle: Int,
    value: kotlinx.coroutines.flow.StateFlow<Boolean>,
    onChange: (Boolean) -> Unit,
) {
    val on by value.collectAsStateWithLifecycle()
    SettingsRow(
        icon = icon,
        title = title,
        subtitle = androidx.compose.ui.res.stringResource(subtitle),
        trailing = { com.meth.music.ui.components.IosSwitch(checked = on, onCheckedChange = onChange) },
        onClick = { onChange(!on) },
    )
}

/** METH: AutoMix's "Only on Wi-Fi", under its switch. On mobile data songs crossfade plainly. */
@androidx.compose.runtime.Composable
internal fun AutomixWifiOnlyRow() {
    val on by com.meth.music.data.settings.AppSettings.automixWifiOnly.collectAsStateWithLifecycle()
    SettingsSubRow(
        title = androidx.compose.ui.res.stringResource(com.meth.music.R.string.meth_automix_wifi_only),
        subtitle = androidx.compose.ui.res.stringResource(com.meth.music.R.string.meth_automix_wifi_only_sub),
        checked = on,
        onCheckedChange = com.meth.music.data.settings.AppSettings::setAutomixWifiOnly,
        subtitleEndPadding = 12.dp,
    )
}
