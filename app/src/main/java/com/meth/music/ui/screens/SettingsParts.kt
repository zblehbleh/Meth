package com.meth.music.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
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

/*
 * METH: the parts of the new Settings look (owner-approved mock, 2026-11-28). Soft cards with the
 * title inside, dashed lines between rows, a round well behind every icon, picture tiles where
 * there are a few choices, and a step slider whose dots grow with the level. The square "key"
 * toggle is IosSwitch itself, so every switch in the app changes with it.
 */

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
 * A level picked on a row of dots that grow from left to right: tap a dot or slide along it.
 * The dots up to the picked one are lit, the picked one is the big white knob.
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
    val haptics = LocalHapticFeedback.current
    val accent = MaterialTheme.colorScheme.primary
    val idle = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
    fun pick(x: Float, width: Int) {
        val index = ((x / width.coerceAtLeast(1)) * count).toInt().coerceIn(0, count - 1)
        if (index != selectedIndex) {
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onSelect(index)
        }
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(32.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.onBackground.copy(alpha = 0.08f))
            .alpha(if (enabled) 1f else 0.45f)
            .then(
                if (enabled) {
                    Modifier
                        .pointerInput(count, selectedIndex) { detectTapGestures { pick(it.x, size.width) } }
                        .pointerInput(count, selectedIndex) {
                            detectHorizontalDragGestures { change, _ -> pick(change.position.x, size.width) }
                        }
                } else Modifier,
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        repeat(count) { index ->
            val base = 6f + 10f * index / (count - 1)
            val dot by animateDpAsState(
                (if (index == selectedIndex) base + 6f else base).dp,
                spring(dampingRatio = 0.6f, stiffness = 600f),
                label = "stepDot",
            )
            val color = when {
                index == selectedIndex -> Color.White
                index < selectedIndex -> accent
                else -> idle
            }
            Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                Box(
                    Modifier
                        .size(dot)
                        .clip(if (index == selectedIndex) RoundedCornerShape(6.dp) else CircleShape)
                        .background(color)
                        .then(
                            if (index == selectedIndex) Modifier.border(2.dp, accent, RoundedCornerShape(6.dp))
                            else Modifier,
                        ),
                )
            }
        }
    }
}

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
        Spacer(Modifier.height(10.dp))
        StepSlider(labels.size, selectedIndex, onSelect, enabled = enabled)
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
