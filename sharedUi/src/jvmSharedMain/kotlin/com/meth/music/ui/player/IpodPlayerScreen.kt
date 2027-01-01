package com.meth.music.ui.player

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.meth.music.data.model.Song
import com.meth.music.data.settings.IpodColor
import com.meth.music.data.settings.IpodSticker
import com.meth.music.data.settings.PlayerTheme
import com.meth.music.sharedui.resources.Res
import com.meth.music.sharedui.resources.ic_player_next
import com.meth.music.sharedui.resources.ic_player_pause
import com.meth.music.sharedui.resources.ic_player_play
import com.meth.music.sharedui.resources.ic_player_previous
import org.jetbrains.compose.resources.vectorResource
import kotlin.math.atan2

private const val WHEEL_TICK_DEGREES = 18f
private const val WHEEL_TICK_MS = 120L

/**
 * METH: the iPod Classic player screen (after Classipod) for [PlayerTheme.IPOD]:
 * an LCD over a click wheel. The body colour and a placed sticker come from
 * Settings; the wheel both taps (MENU, transport, centre) and turns — dragging
 * around the ring scrolls the volume in ticks, as the original's wheel does.
 */
@Composable
internal fun IpodPlayerScreen(
    song: Song,
    isPlaying: Boolean,
    isLoading: Boolean,
    positionMs: () -> Long,
    durationMs: Long,
    hasPrevious: Boolean,
    hasNext: Boolean,
    currentLyric: (@Composable () -> Unit)?,
    hasLyric: Boolean,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onSeek: (Long) -> Unit,
    onOpenLyrics: () -> Unit,
    onOpenQueue: () -> Unit,
    onClose: () -> Unit,
    onWheelRotate: (Float) -> Unit,
    color: IpodColor,
    sticker: IpodSticker,
    onStickerMoved: (Float, Float) -> Unit,
    art: @Composable (Modifier) -> Unit,
) {
    var screenSize by remember { mutableStateOf(IntSize.Zero) }
    val lightBody = IpodPalette.lightBody(color)
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(IpodPalette.bodyBrush(color)),
        contentAlignment = Alignment.Center,
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .widthIn(max = 520.dp)
                .fillMaxSize()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 10.dp)
                .onSizeChanged { screenSize = it },
        ) {
            val wheel = (minOf(maxWidth * 0.66f, maxHeight * 0.38f)).coerceIn(150.dp, 260.dp).value
            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                IpodLcd(
                    song = song,
                    isPlaying = isPlaying,
                    isLoading = isLoading,
                    positionMs = positionMs,
                    durationMs = durationMs,
                    currentLyric = currentLyric,
                    hasLyric = hasLyric,
                    onSeek = onSeek,
                    onOpenLyrics = onOpenLyrics,
                    art = art,
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                )
                Spacer(Modifier.height(16.dp))
                IpodWheel(
                    isPlaying = isPlaying,
                    isLoading = isLoading,
                    hasPrevious = hasPrevious,
                    hasNext = hasNext,
                    onPlayPause = onPlayPause,
                    onNext = onNext,
                    onPrevious = onPrevious,
                    onOpenQueue = onOpenQueue,
                    onClose = onClose,
                    onWheelRotate = onWheelRotate,
                    color = color,
                    light = lightBody,
                    size = wheel.dp,
                )
            }
            // The sticker floats over the whole iPod (screen and wheel), placed by
            // dragging it; its position is a fraction of this box's size and sticks
            // across restarts.
            val path = sticker.path
            if (path != null && screenSize.width > 0 && screenSize.height > 0) {
                val side = minOf(screenSize.width, screenSize.height) * sticker.size
                val px = screenSize.width * sticker.x - side / 2f
                val py = screenSize.height * sticker.y - side / 2f
                var drag by remember(sticker.path) { mutableStateOf(Offset.Zero) }
                AsyncImage(
                    model = path,
                    contentDescription = "Sticker",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .size(with(LocalDensity.current) { side.toDp() })
                        .offset { IntOffset((px + drag.x).toInt(), (py + drag.y).toInt()) }
                        .pointerInput(path, screenSize) {
                            detectDragGestures(
                                onDragEnd = {
                                    val nx = ((px + drag.x + side / 2f) / screenSize.width).coerceIn(0f, 1f)
                                    val ny = ((py + drag.y + side / 2f) / screenSize.height).coerceIn(0f, 1f)
                                    onStickerMoved(nx, ny)
                                    drag = Offset.Zero
                                },
                                onDrag = { change, amount ->
                                    change.consume()
                                    drag += amount
                                },
                            )
                        },
                )
            }
        }
    }
}

@Composable
private fun IpodLcd(
    song: Song,
    isPlaying: Boolean,
    isLoading: Boolean,
    positionMs: () -> Long,
    durationMs: Long,
    currentLyric: (@Composable () -> Unit)?,
    hasLyric: Boolean,
    onSeek: (Long) -> Unit,
    onOpenLyrics: () -> Unit,
    art: @Composable (Modifier) -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(IpodPalette.lcdBrush())
            .border(7.dp, IpodPalette.lcdBorder, shape),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "METH",
                color = IpodPalette.lcdText,
                fontSize = 11.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 1.2.sp,
            )
            Spacer(Modifier.weight(1f))
            Text(
                text = when {
                    isLoading -> "Loading…"
                    isPlaying -> "▶ Playing"
                    else -> "❚❚ Paused"
                },
                color = IpodPalette.lcdMuted,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(IpodPalette.lcdText.copy(alpha = 0.12f)))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(84.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color(0xFF9AA7B8)),
            ) {
                art(Modifier.fillMaxSize())
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = song.title,
                    color = IpodPalette.lcdText,
                    fontSize = 17.sp,
                    lineHeight = 19.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = song.artist,
                    color = IpodPalette.lcdMuted,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!song.albumName.isNullOrBlank()) {
                    Text(
                        text = song.albumName.orEmpty(),
                        color = IpodPalette.lcdMuted,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(34.dp)
                .clickable(onClick = onOpenLyrics)
                .padding(horizontal = 12.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            if (currentLyric != null && hasLyric) {
                // The shared lyric strip draws in the player's white ink; on the
                // light LCD it sits on the Classic's black lyric bar instead.
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(24.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(Color(0xFF1B1B1F))
                        .padding(horizontal = 6.dp),
                    contentAlignment = Alignment.CenterStart,
                ) { currentLyric() }
            } else {
                Text(
                    text = "Tap for lyrics",
                    color = IpodPalette.lcdMuted,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val total = durationMs.coerceAtLeast(1L)
            val elapsed = positionMs().coerceIn(0L, total)
            Text(
                text = formatIpodTime(elapsed),
                color = IpodPalette.lcdText,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.width(34.dp),
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(16.dp)
                    .background(IpodPalette.barTrack)
                    .pointerInput(total) {
                        detectTapGestures { offset ->
                            val fraction = (offset.x / size.width).coerceIn(0f, 1f)
                            onSeek((fraction * total).toLong())
                        }
                    },
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(elapsed.toFloat() / total.toFloat())
                        .background(IpodPalette.barFillBrush()),
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(7.dp)
                        .align(Alignment.TopCenter)
                        .background(IpodPalette.barGloss),
                )
            }
            Text(
                text = "-" + formatIpodTime((total - elapsed).coerceAtLeast(0L)),
                color = IpodPalette.lcdText,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.width(44.dp),
                textAlign = TextAlign.End,
            )
        }
    }
}

/**
 * The click wheel: a metal ring with MENU, ⏮ ▶❚❚ ⏭ and the select button where
 * the Classic puts them. Each label is a tap target; dragging around the ring
 * (outside the centre) turns the wheel and sends volume ticks, one per 18°.
 */
@Composable
private fun IpodWheel(
    isPlaying: Boolean,
    isLoading: Boolean,
    hasPrevious: Boolean,
    hasNext: Boolean,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onOpenQueue: () -> Unit,
    onClose: () -> Unit,
    onWheelRotate: (Float) -> Unit,
    color: IpodColor,
    light: Boolean,
    size: Dp,
) {
    val fg = if (light) IpodPalette.labelDark else IpodPalette.labelBright
    val fgDim = fg.copy(alpha = 0.35f)
    var lastAngle by remember { mutableStateOf<Float?>(null) }
    var accumulated by remember { mutableStateOf(0f) }
    var lastTickAt by remember { mutableStateOf(0L) }
    val wheelPx = with(LocalDensity.current) { size.toPx() }
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(IpodPalette.wheelBrush(color))
            .border(1.dp, IpodPalette.wheelRim.copy(alpha = 0.55f), CircleShape)
            .pointerInput(size) {
                detectDragGestures(
                    onDragStart = { start ->
                        val c = Offset(size.toPx() / 2f, size.toPx() / 2f)
                        val d = start - c
                        // Only the ring turns the wheel, as the centre is the select button.
                        if (d.getDistance() > wheelPx * 0.24f && d.getDistance() <= wheelPx / 2f) {
                            lastAngle = atan2(d.y, d.x)
                            accumulated = 0f
                        } else {
                            lastAngle = null
                        }
                    },
                    onDragEnd = {
                        lastAngle = null
                        accumulated = 0f
                    },
                    onDragCancel = {
                        lastAngle = null
                        accumulated = 0f
                    },
                    onDrag = { change, _ ->
                        val previous = lastAngle ?: return@detectDragGestures
                        change.consume()
                        val c = Offset(size.toPx() / 2f, size.toPx() / 2f)
                        val d = change.position - c
                        val angle = atan2(d.y, d.x)
                        var delta = Math.toDegrees((angle - previous).toDouble()).toFloat()
                        if (delta > 180f) delta -= 360f
                        if (delta < -180f) delta += 360f
                        lastAngle = angle
                        accumulated += delta
                        val now = System.currentTimeMillis()
                        if (Math.abs(accumulated) >= WHEEL_TICK_DEGREES && now - lastTickAt >= WHEEL_TICK_MS) {
                            val ticks = (accumulated / WHEEL_TICK_DEGREES).toInt()
                            accumulated -= ticks * WHEEL_TICK_DEGREES
                            lastTickAt = now
                            onWheelRotate(ticks.toFloat())
                        }
                    },
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        IpodWheelButton(
            label = "MENU",
            modifier = Modifier.align(Alignment.TopCenter).padding(top = 16.dp),
            tint = fg,
            onClick = onClose,
        )
        IpodWheelButton(
            modifier = Modifier.align(Alignment.CenterEnd).padding(end = 14.dp),
            tint = fg,
            enabled = hasNext,
            onClick = onNext,
        ) {
            Icon(
                imageVector = vectorResource(Res.drawable.ic_player_next),
                contentDescription = "Next",
                tint = if (hasNext) fg else fgDim,
                modifier = Modifier.size(30.dp),
            )
        }
        IpodWheelButton(
            modifier = Modifier.align(Alignment.CenterStart).padding(start = 14.dp),
            tint = fg,
            enabled = hasPrevious,
            onClick = onPrevious,
        ) {
            Icon(
                imageVector = vectorResource(Res.drawable.ic_player_previous),
                contentDescription = "Previous",
                tint = if (hasPrevious) fg else fgDim,
                modifier = Modifier.size(30.dp),
            )
        }
        IpodWheelButton(
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 14.dp),
            tint = fg,
            enabled = !isLoading,
            onClick = onPlayPause,
        ) {
            Icon(
                imageVector = vectorResource(
                    if (isPlaying) Res.drawable.ic_player_pause else Res.drawable.ic_player_play,
                ),
                contentDescription = if (isPlaying) "Pause" else "Play",
                tint = fg,
                modifier = Modifier.size(28.dp),
            )
        }
        // The select button in the middle: opens the queue.
        Box(
            modifier = Modifier
                .size(size * 0.42f)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        listOf(IpodPalette.wheelInner.copy(alpha = 0.95f), IpodPalette.wheelInner),
                    ),
                )
                .border(1.dp, IpodPalette.wheelRim.copy(alpha = 0.5f), CircleShape)
                .clickable(onClick = onOpenQueue),
        )
    }
}

@Composable
private fun IpodWheelButton(
    modifier: Modifier = Modifier,
    label: String? = null,
    tint: Color,
    enabled: Boolean = true,
    onClick: () -> Unit,
    content: @Composable () -> Unit = {},
) {
    Box(
        modifier = modifier
            .size(52.dp)
            .clip(CircleShape)
            .then(if (enabled) Modifier.clickable(onClick = onClick) else Modifier)
            .alpha(if (enabled) 1f else 0.5f),
        contentAlignment = Alignment.Center,
    ) {
        if (label != null) {
            Text(
                text = label,
                color = tint,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.8.sp,
            )
        } else {
            content()
        }
    }
}

internal fun formatIpodTime(ms: Long): String {
    val total = (ms.coerceAtLeast(0L) / 1000L)
    val hours = total / 3600
    val minutes = (total % 3600) / 60
    val seconds = total % 60
    return if (hours > 0) String.format(java.util.Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    else String.format(java.util.Locale.US, "%d:%02d", minutes, seconds)
}
