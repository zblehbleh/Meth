package com.meth.music.ui.player

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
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
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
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
import com.meth.music.sharedui.resources.ipod_battery
import com.meth.music.sharedui.resources.ipod_skin_black
import com.meth.music.sharedui.resources.ipod_skin_gold
import com.meth.music.sharedui.resources.ipod_skin_graphite
import com.meth.music.sharedui.resources.ipod_skin_purple
import com.meth.music.sharedui.resources.ipod_skin_red
import com.meth.music.sharedui.resources.ipod_skin_silver
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.vectorResource
import kotlin.math.atan2

private const val WHEEL_TICK_DEGREES = 18f
private const val WHEEL_TICK_MS = 120L

/** The Retro body textures, one per [IpodColor] (retromp3/retro, MIT). */
private fun skinOf(color: IpodColor): DrawableResource = when (color) {
    IpodColor.GRAPHITE -> Res.drawable.ipod_skin_graphite
    IpodColor.SILVER -> Res.drawable.ipod_skin_silver
    IpodColor.BLACK -> Res.drawable.ipod_skin_black
    IpodColor.PURPLE -> Res.drawable.ipod_skin_purple
    IpodColor.GOLD -> Res.drawable.ipod_skin_gold
    IpodColor.PRODUCT_RED -> Res.drawable.ipod_skin_red
}

/** Which iPod page the screen shows. */
private enum class IpodPage { NOW_PLAYING, MENU }

/** One row of the Classic's menu: a page, or a submenu, or an action. */
private class IpodEntry(
    val label: String,
    val submenu: IpodMenu? = null,
    val action: (() -> Unit)? = null,
)

private class IpodMenu(val title: String, val entries: List<IpodEntry>)

/**
 * METH: the iPod Classic player, drawn after Retro (retromp3/retro), MIT License,
 * Copyright (c) 2020-2022 Sakun Acharige.
 *
 * The body is Retro's skin texture, a dark bezel holds the white screen, and the click
 * wheel sits below it. MENU opens the classic list (with the sleeve beside it, as Retro
 * shows the cover flow); selecting Now Playing returns to the player, and MENU at the
 * root closes it. Turning the wheel steps the volume on Now Playing and the highlight on
 * the menu.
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
    hasArt: Boolean,
    art: @Composable (Modifier) -> Unit,
) {
    var page by remember { mutableStateOf(IpodPage.NOW_PLAYING) }
    var trail by remember { mutableStateOf<List<IpodEntry>>(emptyList()) }
    var picked by remember { mutableStateOf(0) }
    var screenSize by remember { mutableStateOf(IntSize.Zero) }

    val root = IpodMenu(
        title = "METH",
        entries = listOf(
            IpodEntry("Now Playing", action = { page = IpodPage.NOW_PLAYING }),
            IpodEntry("Lyrics", action = onOpenLyrics),
            IpodEntry("Queue", action = onOpenQueue),
            IpodEntry(
                "Settings",
                submenu = IpodMenu(
                    title = "Settings",
                    entries = listOf(
                        IpodEntry("Lyrics", action = onOpenLyrics),
                        IpodEntry("Queue", action = onOpenQueue),
                        IpodEntry("Close Player", action = onClose),
                    ),
                ),
            ),
            IpodEntry("Close", action = onClose),
        ),
    )
    val menu = trail.lastOrNull()?.submenu ?: root

    fun open(entry: IpodEntry) {
        if (entry.submenu != null) {
            trail = trail + entry
            picked = 0
        } else {
            entry.action?.invoke()
        }
    }

    // The wheel's turn is the volume on Now Playing and the highlight on the menu,
    // as on the device and in Retro.
    fun turn(ticks: Float) {
        if (page == IpodPage.MENU) {
            picked = (picked + ticks.toInt()).coerceIn(0, menu.entries.lastIndex)
        } else {
            onWheelRotate(ticks)
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Image(
            painter = painterResource(skinOf(color)),
            contentDescription = null,
            contentScale = ContentScale.FillBounds,
            modifier = Modifier.fillMaxSize(),
        )
        BoxWithConstraints(
            modifier = Modifier
                .widthIn(max = 460.dp)
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 8.dp)
                .onSizeChanged { screenSize = it },
            contentAlignment = Alignment.Center,
        ) {
            // Retro's screen: nearly the body's width, at most 320 tall.
            // Retro: the wheel is 0.77 of the body's width, the screen at most 320 tall.
            // A short canvas spends the spare height on the screen, so it keeps Retro's
            // near-square shape instead of being squeezed into a letterbox by the wheel.
            val wheelSize = (maxWidth * 0.77f).coerceAtMost(maxHeight * 0.40f).coerceAtLeast(150.dp)
            val screenHeight = minOf(maxHeight * 0.85f, 300.dp, maxHeight - wheelSize - 40.dp)
                .coerceAtLeast(190.dp)

            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Spacer(Modifier.height(25.dp))
                IpodScreen(
                    height = screenHeight,
                    page = page,
                    menu = menu,
                    picked = picked,
                    onPick = { picked = it },
                    onChoose = { picked = it; menu.entries.getOrNull(it)?.let(::open) },
                    song = song,
                    isPlaying = isPlaying,
                    isLoading = isLoading,
                    positionMs = positionMs,
                    durationMs = durationMs,
                    currentLyric = currentLyric,
                    hasLyric = hasLyric,
                    onSeek = onSeek,
                    hasArt = hasArt,
                    art = art,
                )
                Spacer(Modifier.weight(1f))
                IpodWheel(
                    isPlaying = isPlaying,
                    isLoading = isLoading,
                    hasPrevious = hasPrevious,
                    hasNext = hasNext,
                    onPlayPause = onPlayPause,
                    onNext = onNext,
                    onPrevious = onPrevious,
                    onMenu = {
                        if (page == IpodPage.MENU) {
                            if (trail.isEmpty()) onClose() else {
                                trail = trail.dropLast(1)
                                picked = 0
                            }
                        } else {
                            page = IpodPage.MENU
                            picked = 0
                            trail = emptyList()
                        }
                    },
                    onSelect = {
                        if (page == IpodPage.MENU) {
                            menu.entries.getOrNull(picked)?.let(::open)
                        } else {
                            onPlayPause()
                        }
                    },
                    onTurn = ::turn,
                    color = color,
                    size = wheelSize,
                )
                Spacer(Modifier.weight(1f))
            }

            // The sticker floats over the whole iPod, placed by dragging it; its
            // position is a fraction of this box's size and sticks across restarts.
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

/** The dark bezel and the white screen inside it, as Retro draws the Classic. */
@Composable
private fun IpodScreen(
    height: Dp,
    page: IpodPage,
    menu: IpodMenu,
    picked: Int,
    onPick: (Int) -> Unit,
    onChoose: (Int) -> Unit,
    song: Song,
    isPlaying: Boolean,
    isLoading: Boolean,
    positionMs: () -> Long,
    durationMs: Long,
    currentLyric: (@Composable () -> Unit)?,
    hasLyric: Boolean,
    onSeek: (Long) -> Unit,
    hasArt: Boolean,
    art: @Composable (Modifier) -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(8.dp))
            .background(IpodPalette.screenBezel)
            .padding(5.8.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(IpodPalette.screenWhite),
        ) {
            IpodStatusBar(
                title = menu.title,
                withSystemIcons = page == IpodPage.NOW_PLAYING,
                withPlayerIcons = page == IpodPage.MENU,
            )
            if (page == IpodPage.MENU) {
                Row(Modifier.fillMaxSize()) {
                    IpodMenuList(
                        menu = menu,
                        picked = picked,
                        onPick = onPick,
                        onChoose = onChoose,
                        modifier = Modifier.weight(0.5f),
                    )
                    IpodCoverPanel(
                        hasArt = hasArt,
                        art = art,
                        modifier = Modifier.weight(0.5f).fillMaxHeight(),
                    )
                }
            } else {
                IpodNowPlaying(
                    song = song,
                    positionMs = positionMs,
                    durationMs = durationMs,
                    currentLyric = currentLyric,
                    hasLyric = hasLyric,
                    onSeek = onSeek,
                    art = art,
                )
            }
        }
    }
}

/** Retro's top strip: the page's own name on the menu, the phone's wifi, clock and battery on the player. */
@Composable
private fun IpodStatusBar(title: String, withSystemIcons: Boolean, withPlayerIcons: Boolean) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(25.dp)
            .background(Brush.verticalGradient(listOf(Color(0xFFFFFFFF), Color(0xFF9A9B9E)))),
    ) {
        if (withSystemIcons) {
            IpodWifi(Modifier.align(Alignment.CenterStart).padding(start = 7.dp))
            Text(
                text = ipodClock(),
                color = Color.Black,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.align(Alignment.Center),
            )
            IpodBattery(Modifier.align(Alignment.CenterEnd).padding(end = 7.dp))
        } else {
            Text(
                text = title,
                color = Color.Black,
                fontSize = 14.5.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.align(Alignment.CenterStart).padding(start = 5.dp),
            )
            if (withPlayerIcons) {
                Row(
                    modifier = Modifier.align(Alignment.CenterEnd).padding(end = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // Retro's blue play mark and green battery.
                    Text("\u25B6", color = Color(0xFF2D8DDC), fontSize = 13.sp)
                    Spacer(Modifier.width(5.dp))
                    Box(
                        modifier = Modifier
                            .size(width = 26.dp, height = 12.dp)
                            .background(
                                Brush.verticalGradient(listOf(Color(0xFFBFE18A), Color(0xFF6E9E3A))),
                                RoundedCornerShape(2.dp),
                            )
                            .border(1.dp, Color(0xFF5D5D5D), RoundedCornerShape(2.dp))
                            .padding(1.5.dp),
                    ) {
                        Box(Modifier.fillMaxSize().background(Color(0xFF4F7A22), RoundedCornerShape(1.dp)))
                    }
                }
            }
        }
    }
}

/** The wifi mark, three arcs and the dot, as the status strip draws it. */
@Composable
private fun IpodWifi(modifier: Modifier = Modifier) {
    androidx.compose.foundation.Canvas(modifier.size(15.dp)) {
        val stroke = 1.6.dp.toPx()
        val cx = size.width / 2f
        val cy = size.height * 0.86f
        for (i in 0..2) {
            val radius = size.width * (0.22f + 0.22f * i)
            drawArc(
                color = Color.Black,
                startAngle = 210f,
                sweepAngle = 120f,
                useCenter = false,
                topLeft = Offset(cx - radius, cy - radius),
                size = androidx.compose.ui.geometry.Size(radius * 2, radius * 2),
                style = androidx.compose.ui.graphics.drawscope.Stroke(width = stroke),
            )
        }
        drawCircle(Color.Black, radius = stroke, center = Offset(cx, cy))
    }
}

@Composable
private fun IpodBattery(modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(width = 20.dp, height = 9.dp)
                .border(1.dp, Color.Black, RoundedCornerShape(1.5.dp)),
            contentAlignment = Alignment.CenterStart,
        ) {
            Box(Modifier.fillMaxHeight().fillMaxWidth(0.7f).padding(1.dp).background(Color.Black))
        }
        Box(Modifier.width(1.5.dp).height(3.dp).background(Color.Black))
    }
}

/** The player's clock, in the phone's own 12- or 24-hour form. */
@Composable
private fun ipodClock(): String {
    var now by remember { mutableStateOf(java.util.Calendar.getInstance()) }
    androidx.compose.runtime.LaunchedEffect(Unit) {
        while (true) {
            now = java.util.Calendar.getInstance()
            kotlinx.coroutines.delay(15_000L)
        }
    }
    val format = if (android.text.format.DateFormat.is24HourFormat(
            androidx.compose.ui.platform.LocalContext.current,
        )
    ) "HH:mm" else "h:mm a"
    return java.text.SimpleDateFormat(format, java.util.Locale.getDefault()).format(now.time)
}

/** Retro's cover panel: the sleeve, or its blue-grey "No Music" card. */
@Composable
private fun IpodCoverPanel(
    hasArt: Boolean,
    art: @Composable (Modifier) -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(modifier.background(Brush.verticalGradient(listOf(Color(0xFF8D94A7), Color(0xFF494E62))))) {
        // The card sits under the sleeve, so a cover that never arrives still reads as Retro's.
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                text = "\u266B",
                color = Color(0xFFD9DCE4),
                fontSize = 74.sp,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "No Music",
                color = Color.White,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
            )
        }
        if (hasArt) art(Modifier.fillMaxSize())
    }
}

/** The classic list: one blue selection bar, the rest black text on white. */
@Composable
private fun IpodMenuList(
    menu: IpodMenu,
    picked: Int,
    onPick: (Int) -> Unit,
    onChoose: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxHeight().padding(top = 4.dp)) {
        menu.entries.forEachIndexed { index, entry ->
            val selected = index == picked
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(32.dp)
                    .then(
                        if (selected) {
                            Modifier.background(
                                Brush.verticalGradient(listOf(Color(0xFF3BB3EF), Color(0xFF1F7BC4))),
                            )
                        } else {
                            Modifier
                        },
                    )
                    .clickable {
                        onPick(index)
                        onChoose(index)
                    }
                    .padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = entry.label,
                    color = if (selected) Color.White else Color.Black,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.weight(1f))
                if (entry.submenu != null) {
                    Text(
                        text = "›",
                        color = if (selected) Color.White else Color.Black,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}
/** Now Playing, as Retro shows it: the tilted sleeve and reflection, the song beside it, the progress bar below. */
@Composable
private fun IpodNowPlaying(
    song: Song,
    positionMs: () -> Long,
    durationMs: Long,
    currentLyric: (@Composable () -> Unit)?,
    hasLyric: Boolean,
    onSeek: (Long) -> Unit,
    art: @Composable (Modifier) -> Unit,
) {
    val total = durationMs.coerceAtLeast(1L)
    val elapsed = if (durationMs <= 0L) 0L else positionMs().coerceIn(0L, total)
    BoxWithConstraints(Modifier.fillMaxSize()) {
        // Retro sizes the sleeve at a 1/2.3 of the body's width.
        val sleeve = maxWidth * 0.43f

        Spacer(Modifier.height(20.dp))
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    modifier = Modifier
                        .size(sleeve)
                        // The layer comes first so the backing tilts with the art.
                        .graphicsLayer {
                            rotationY = -17f
                            scaleX = 0.9f
                            scaleY = 0.9f
                            cameraDistance = 9 * density
                        }
                        .background(Color(0xFFE3E3E3)),
                ) { art(Modifier.fillMaxSize()) }
                // The mirrored cover, faded into the white screen.
                Box(
                    modifier = Modifier
                        .offset(y = (-3).dp)
                        .size(sleeve, sleeve * 0.3f)
                        .background(Color(0xFFE3E3E3))
                        .clipToBounds(),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer { scaleY = -1f; alpha = 0.4f; transformOrigin = TransformOrigin(0.5f, 0f) },
                    ) { art(Modifier.fillMaxSize()) }
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Brush.verticalGradient(listOf(Color.Transparent, Color.White))),
                    )
                }
            }
            Spacer(Modifier.width(8.dp))
            // Retro starts the song a little below the sleeve's top.
            Column(Modifier.weight(1f).padding(top = 30.dp)) {
                Text(
                    text = song.title,
                    color = Color.Black,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(5.dp))
                Text(
                    text = song.artist,
                    color = Color(0xFF6A6A6A),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!song.albumName.isNullOrBlank()) {
                    Spacer(Modifier.height(5.dp))
                    Text(
                        text = song.albumName.orEmpty(),
                        color = Color(0xFF6A6A6A),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        // Retro lays the bar at 230 from the top of the screen, over the page.
        val barY = (maxHeight - 48.dp).coerceAtMost(230.dp)
        Column(
            modifier = Modifier
                .align(Alignment.TopStart)
                .offset(y = barY)
                .fillMaxWidth()
                .padding(horizontal = 14.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = formatIpodTime(elapsed),
                    color = Color.Black,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.width(40.dp),
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(17.dp)
                        .background(
                            Brush.verticalGradient(
                                listOf(Color(0xFFFFFFFF), Color(0xFFEFEFEF), Color(0xFFD0D0D0)),
                            ),
                        )
                        .border(0.5.dp, Color(0xFFC7C7C7))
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
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color(0xFF91B7F1), Color(0xFF3388FF), Color(0xFF96DFFC)),
                                ),
                            ),
                    )
                }
                Text(
                    text = "-" + formatIpodTime((total - elapsed).coerceAtLeast(0L)),
                    color = Color.Black,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.width(44.dp),
                    textAlign = TextAlign.End,
                )
            }
            // Retro's soft copy of the bar under itself.
            Box(
                modifier = Modifier
                    .padding(start = 40.dp, end = 44.dp)
                    .fillMaxWidth()
                    .height(8.dp)
                    .alpha(0.12f)
                    .background(Color(0xFF3388FF)),
            )
        }

        if (currentLyric != null && hasLyric) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .padding(start = 10.dp, end = 10.dp, bottom = 6.dp)
                    .height(22.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(Color(0xFF1B1B1F))
                    .padding(horizontal = 6.dp),
                contentAlignment = Alignment.CenterStart,
            ) { currentLyric() }
        }
    }
}

/**
 * The click wheel: MENU, ⏮ ▶❚❚ ⏭ and the select button. Dragging the ring turns it,
 * one tick per 18°, which the caller routes to volume or menu selection.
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
    onMenu: () -> Unit,
    onSelect: () -> Unit,
    onTurn: (Float) -> Unit,
    color: IpodColor,
    size: Dp,
) {
    val fg = IpodPalette.wheelLabel(color)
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
                            onTurn(ticks.toFloat())
                        }
                    },
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        IpodWheelButton(
            label = "MENU",
            modifier = Modifier.align(Alignment.TopCenter).padding(top = 14.dp),
            tint = fg,
            onClick = onMenu,
        )
        IpodWheelButton(
            modifier = Modifier.align(Alignment.CenterEnd).padding(end = 12.dp),
            tint = fg,
            enabled = hasNext,
            onClick = onNext,
        ) {
            Icon(
                imageVector = vectorResource(Res.drawable.ic_player_next),
                contentDescription = "Next",
                tint = fg,
                modifier = Modifier.size(30.dp),
            )
        }
        IpodWheelButton(
            modifier = Modifier.align(Alignment.CenterStart).padding(start = 12.dp),
            tint = fg,
            enabled = hasPrevious,
            onClick = onPrevious,
        ) {
            Icon(
                imageVector = vectorResource(Res.drawable.ic_player_previous),
                contentDescription = "Previous",
                tint = fg,
                modifier = Modifier.size(30.dp),
            )
        }
        IpodWheelButton(
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 12.dp),
            tint = fg,
            enabled = !isLoading,
            onClick = onPlayPause,
        ) {
            // Retro draws the play/pause mark as one glyph, whichever way it is now.
            Text(
                text = if (isPlaying) "\u275A\u275A" else "\u25B6\u275A\u275A",
                color = fg,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
            )
        }
        // The select button: chooses the highlighted row on the menu, plays on the
        // now-playing page.
        // Retro's select button is the body's own texture in a circle, shaded at the edge.
        Box(
            modifier = Modifier
                .size(size * 0.35f)
                .clip(CircleShape)
                .border(1.dp, IpodPalette.wheelRim.copy(alpha = 0.5f), CircleShape)
                .clickable(onClick = onSelect),
        ) {
            Image(
                painter = painterResource(skinOf(color)),
                contentDescription = null,
                contentScale = ContentScale.None,
                modifier = Modifier.fillMaxSize(),
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(IpodPalette.selectButton(color)),
            )
        }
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
            .then(
                if (label != null) Modifier.width(104.dp).height(44.dp)
                else Modifier.size(50.dp),
            )
            .clip(CircleShape)
            .then(if (enabled) Modifier.clickable(onClick = onClick) else Modifier)
            .alpha(if (enabled) 1f else 0.5f),
        contentAlignment = Alignment.Center,
    ) {
        if (label != null) {
            Text(
                text = label,
                color = tint,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.5.sp,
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
