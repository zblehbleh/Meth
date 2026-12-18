package com.meth.music.ui.player

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.geometry.Offset
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.meth.music.data.model.Song
import com.meth.music.playback.PlaybackPosition
import com.meth.music.sharedui.resources.Res
import com.meth.music.sharedui.resources.meth_comments
import com.meth.music.sharedui.resources.meth_comments_hide_replies
import com.meth.music.sharedui.resources.meth_comments_moments
import com.meth.music.sharedui.resources.meth_comments_more
import com.meth.music.sharedui.resources.meth_comments_newest
import com.meth.music.sharedui.resources.meth_comments_none
import com.meth.music.sharedui.resources.meth_comments_replies
import com.meth.music.sharedui.resources.meth_comments_top
import com.meth.music.ui.haptics.Haptic
import com.meth.music.ui.haptics.rememberHaptics
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

/** The talk of the song playing, read once per song and shared by the chip, the bubble and the marks. */
private object NowTalk {
    var shown by mutableStateOf<Pair<String, SongTalk>?>(null)

    /** METH: the moment whose bubble is up now, so the seek bar can ripple its dot and the cover glow. */
    var active by mutableStateOf<TalkComment?>(null)

    /** METH: moments liked with a double tap (kept on the phone, for this run of the app). */
    val liked = mutableStateMapOf<String, Boolean>()
}

/** Reads [song]'s talk a moment after it starts (a skipped song isn't worth asking about). */
@Composable
private fun rememberTalk(song: Song): SongTalk? {
    val on by PlayerSettings.showComments.collectAsStateWithLifecycle()
    LaunchedEffect(song.videoId, on) {
        if (!on || NowTalk.shown?.first == song.videoId) return@LaunchedEffect
        // The last song's moments go at once, not after the wait.
        NowTalk.shown = null
        delay(SETTLE_MS)
        val talk = runCatching { PlayerPlatform.host.songTalk(song, 0) }.getOrNull()
        NowTalk.shown = talk?.let { song.videoId to it }
    }
    return NowTalk.shown?.takeIf { on && it.first == song.videoId }?.second
}

/**
 * The foot of the sleeve, Meth's way: the moment bubble rising over the art when the song
 * reaches a time someone wrote about, and under it the Best Part pill beside a small comments
 * chip. The chip is quiet — a speech bubble and a count, on the same glass as the pill.
 */
@Composable
internal fun SleeveTalk(
    song: Song,
    position: PlaybackPosition,
    onSeek: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val talk = rememberTalk(song)
    var open by remember { mutableStateOf(false) }
    // METH: only a moment's bubble on the cover now; the comments button is the faint one in
    // the player's top-right corner (CommentsCornerButton).
    Column(horizontalAlignment = Alignment.Start, modifier = modifier) {
        MomentBubble(talk?.moments.orEmpty(), position, onOpen = { open = true })
    }
    if (open && talk != null) CommentsSheet(talk, onSeek = { onSeek(it); open = false }, onDismiss = { open = false })
}

/**
 * METH: the comments button, in the player's top-right corner beside "Playing from". Barely
 * there (most people won't notice it), but it works for whoever taps it. It pops in with a
 * small bounce once the song's comments have come.
 */
@Composable
internal fun CommentsCornerButton(song: Song, onSeek: (Long) -> Unit, modifier: Modifier = Modifier) {
    val on by PlayerSettings.showComments.collectAsStateWithLifecycle()
    val talk = NowTalk.shown?.takeIf { on && it.first == song.videoId }?.second
    var open by remember { mutableStateOf(false) }
    val haptics = rememberHaptics()
    AnimatedVisibility(
        visible = talk != null && talk.commentCount > 0,
        enter = fadeIn(tween(FADE_MS)) + scaleIn(spring(dampingRatio = Spring.DampingRatioMediumBouncy), initialScale = 0.6f),
        exit = fadeOut(tween(FADE_MS)) + scaleOut(tween(FADE_MS), targetScale = 0.8f),
        modifier = modifier,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .graphicsLayer { alpha = CORNER_ALPHA }
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.22f))
                .clickable(role = Role.Button) { haptics.play(Haptic.Tap); open = true }
                .padding(horizontal = 8.dp, vertical = 6.dp),
        ) {
            Icon(Icons.Outlined.ChatBubbleOutline, contentDescription = stringResource(Res.string.meth_comments), tint = Color.White, modifier = Modifier.size(14.dp))
            talk?.let {
                Spacer(Modifier.width(4.dp))
                Text((it.count ?: it.commentCount.toString()).substringBefore(" "), color = Color.White, fontSize = 11.sp, maxLines = 1)
            }
        }
    }
    if (open && talk != null) CommentsSheet(talk, onSeek = { onSeek(it); open = false }, onDismiss = { open = false })
}

/** Quiet, but readable over a bright cover (like the "Playing from" text beside it). */
private const val CORNER_ALPHA = 0.8f


/**
 * The comment about this moment: when the playhead reaches a time someone wrote about ("1:12
 * this drop"), their words pop up on the art as a chat bubble with their picture, for a few
 * seconds. Dark frosted glass with a white rim, so it reads over the brightest cover.
 */
@Composable
private fun MomentBubble(moments: List<TalkComment>, position: PlaybackPosition, onOpen: () -> Unit) {
    val current by remember(moments) {
        derivedStateOf {
            val pos = position.positionMs
            moments.lastOrNull { pos >= it.atMs!! - LEAD_MS && pos < it.atMs + SHOW_MS }
        }
    }
    // METH: the seek bar's dot ripples and the cover glows while this bubble is up.
    LaunchedEffect(current?.id) { NowTalk.active = current }
    androidx.compose.runtime.DisposableEffect(Unit) { onDispose { NowTalk.active = null } }
    AnimatedContent(
        targetState = current,
        transitionSpec = {
            // METH: it pops up out of the seek bar's dot below: rising from under, growing from its tail.
            (fadeIn(tween(FADE_MS)) +
                scaleIn(spring(dampingRatio = Spring.DampingRatioMediumBouncy), initialScale = 0.4f, transformOrigin = TransformOrigin(0f, 1f)) +
                slideInVertically(spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMediumLow)) { it * 2 }) togetherWith
                (fadeOut(tween(FADE_MS)) + slideOutVertically(tween(FADE_MS)) { -it / 4 })
        },
        contentKey = { it?.id },
        label = "moment",
    ) { c ->
        if (c != null) Row {
            Bubble(c, onOpen)
            // METH: others who wrote about the same few seconds float up beside it, like a live chat.
            val crowd = remember(c.id, moments) {
                moments.filter { it.id != c.id && kotlin.math.abs(it.atMs!! - c.atMs!!) <= CROWD_MS }.take(CROWD_MAX)
            }
            if (crowd.isNotEmpty()) CrowdFloat(crowd)
        }
    }
}

/** METH: small faces rising and fading, one after another, for the others at this moment. */
@Composable
private fun CrowdFloat(crowd: List<TalkComment>, modifier: Modifier = Modifier) {
    val still by PlayerSettings.reduceAnimation.collectAsStateWithLifecycle()
    if (still) return
    // Starts under the bubble's foot and rises past its top, all inside its own column.
    Box(modifier.size(width = 34.dp, height = 104.dp)) {
        crowd.forEachIndexed { i, c ->
            val rise = remember(c.id) { Animatable(0f) }
            LaunchedEffect(c.id) {
                delay(450L + i * 600L)
                rise.animateTo(1f, tween(2600, easing = LinearEasing))
            }
            val sway = if (i % 2 == 0) 1f else -1f
            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .graphicsLayer {
                        val t = rise.value
                        translationY = -t * 80.dp.toPx()
                        translationX = sway * kotlin.math.sin(t * 6.28f) * 6.dp.toPx()
                        alpha = if (t <= 0f) 0f else if (t < 0.15f) t / 0.15f else 1f - (t - 0.15f) / 0.85f
                        val s = 0.6f + 0.4f * kotlin.math.min(1f, t * 4f)
                        scaleX = s; scaleY = s
                    },
            ) { Avatar(c, 22) }
        }
    }
}

/**
 * METH: a soft glow around the cover while a "drop" moment is up ("this drop", "the beat",
 * "chills", 🔥…). Placed over the whole cover; draws nothing the rest of the time.
 */
@Composable
internal fun MomentGlow(modifier: Modifier = Modifier) {
    val on by PlayerSettings.showComments.collectAsStateWithLifecycle()
    val still by PlayerSettings.reduceAnimation.collectAsStateWithLifecycle()
    val active = NowTalk.active
    val drop = on && !still && active != null && DROP_WORDS.containsMatchIn(active.text.lowercase())
    val glow = remember { Animatable(0f) }
    LaunchedEffect(active?.id, drop) {
        if (!drop) { glow.animateTo(0f, tween(FADE_MS)); return@LaunchedEffect }
        // Two beats of light, then a gentle fade, like the drop landing.
        glow.animateTo(1f, keyframes { durationMillis = 2400; 1f at 160; 0.45f at 600; 1f at 820; 0.6f at 1500; 0f at 2400 })
    }
    if (glow.value <= 0f) return
    val accent = MaterialTheme.colorScheme.primary
    Canvas(modifier) {
        val a = glow.value
        val w = 26.dp.toPx() * (0.6f + 0.4f * a)
        val r = androidx.compose.ui.geometry.CornerRadius(14.dp.toPx())
        // Rings that fade inward, so the edges shine and the art in the middle stays clear.
        for (k in 0 until 6) {
            val inset = w * k / 6f
            drawRoundRect(
                color = accent.copy(alpha = a * 0.34f * (1f - k / 6f)),
                topLeft = Offset(inset, inset),
                size = androidx.compose.ui.geometry.Size(size.width - inset * 2, size.height - inset * 2),
                cornerRadius = r,
                style = Stroke(width = w / 6f + 1f),
            )
        }
        drawRoundRect(Color.White.copy(alpha = a * 0.5f), cornerRadius = r, style = Stroke(width = 1.5.dp.toPx()))
    }
}

@Composable
private fun Bubble(c: TalkComment, onOpen: () -> Unit) {
    var expanded by remember(c.id) { mutableStateOf(false) }
    val haptics = rememberHaptics()
    val liked = NowTalk.liked[c.id] == true
    // METH: each double tap sends a burst of hearts; the number is how many bursts so far.
    var bursts by remember(c.id) { mutableStateOf(0) }
    Box {
    Row(
        verticalAlignment = Alignment.Bottom,
        modifier = Modifier.padding(vertical = 2.dp).widthIn(max = 260.dp),
    ) {
        Avatar(c, 30)
        Spacer(Modifier.width(7.dp))
        Column(
            Modifier
                .shadow(10.dp, BUBBLE_SHAPE, ambientColor = Color.Black, spotColor = Color.Black)
                .clip(BUBBLE_SHAPE)
                .background(Brush.verticalGradient(listOf(Color(0xE6202024), Color(0xF0141416))))
                .border(1.dp, Color.White.copy(alpha = 0.16f), BUBBLE_SHAPE)
                .pointerInput(c.id) {
                    detectTapGestures(
                        onTap = { if (expanded) onOpen() else expanded = true },
                        onDoubleTap = {
                            haptics.play(Haptic.Tap)
                            NowTalk.liked[c.id] = true
                            bursts++
                        },
                    )
                }
                .animateContentSize(tween(FADE_MS))
                .padding(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 9.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    c.author.removePrefix("@"),
                    color = Color.White.copy(alpha = 0.72f),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (c.byArtist) {
                    Spacer(Modifier.width(3.dp))
                    Icon(Icons.Rounded.Verified, null, tint = Color.White.copy(alpha = 0.8f), modifier = Modifier.size(12.dp))
                }
                Spacer(Modifier.width(6.dp))
                TimeTag(c.atMs ?: 0)
            }
            Spacer(Modifier.height(3.dp))
            Text(
                c.text,
                color = Color.White,
                fontSize = 14.sp,
                lineHeight = 19.sp,
                maxLines = if (expanded) 10 else 3,
                overflow = TextOverflow.Ellipsis,
            )
            if (liked) Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 5.dp)) {
                Text("❤️", fontSize = 12.sp)
                Spacer(Modifier.width(4.dp))
                Text(
                    if (c.likeCount > 0 && c.likes.isBlank()) (c.likeCount + 1).toString() else c.likes.ifBlank { "1" },
                    color = Color.White.copy(alpha = 0.8f),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            } else if (expanded && c.likeCount > 0) Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 6.dp)) {
                Icon(Icons.Outlined.ThumbUp, null, tint = Color.White.copy(alpha = 0.65f), modifier = Modifier.size(13.dp))
                Spacer(Modifier.width(4.dp))
                Text(c.likes.ifBlank { c.likeCount.toString() }, color = Color.White.copy(alpha = 0.65f), fontSize = 12.sp)
            }
        }
    }
    if (bursts > 0) HeartBurst(bursts, Modifier.align(Alignment.Center))
    }
}

/** METH: hearts that spring out of a double-tapped bubble and drift up as they fade. */
@Composable
private fun HeartBurst(key: Int, modifier: Modifier = Modifier) {
    val t = remember(key) { Animatable(0f) }
    LaunchedEffect(key) { t.animateTo(1f, tween(1100, easing = FastOutSlowInEasing)) }
    if (t.value >= 1f) return
    Box(modifier.size(1.dp)) {
        HEART_PATHS.forEachIndexed { i, (dx, dy) ->
            Text(
                "❤️",
                fontSize = if (i == 0) 30.sp else 16.sp,
                modifier = Modifier.graphicsLayer {
                    val v = t.value
                    val pop = if (v < 0.25f) v / 0.25f else 1f
                    translationX = dx * v * 40.dp.toPx()
                    translationY = (dy * v - v * 0.8f) * 40.dp.toPx()
                    scaleX = pop * (1.2f - 0.4f * v); scaleY = scaleX
                    alpha = if (v < 0.6f) 1f else 1f - (v - 0.6f) / 0.4f
                },
            )
        }
    }
}

@Composable
private fun TimeTag(ms: Long, onClick: (() -> Unit)? = null) {
    val accent = MaterialTheme.colorScheme.primary
    Text(
        clock(ms),
        color = Color.White,
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold,
        modifier = Modifier
            .clip(CircleShape)
            .background(accent.copy(alpha = 0.55f))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 7.dp, vertical = 1.dp),
    )
}

@Composable
private fun Avatar(c: TalkComment, size: Int) {
    Box(
        Modifier.size(size.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.18f)).border(1.dp, Color.White.copy(alpha = 0.3f), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        if (!c.avatar.isNullOrBlank()) {
            AsyncImage(c.avatar, null, contentScale = ContentScale.Crop, modifier = Modifier.size(size.dp))
        } else {
            Text(c.author.removePrefix("@").take(1).uppercase(), color = Color.White, fontSize = (size / 2.4f).sp, fontWeight = FontWeight.Bold)
        }
    }
}

/**
 * Small dots on the seek bar where people wrote about a moment of the song. METH: the dot whose
 * bubble is up sends out waves, and the most-liked moments wear a small 🔥.
 */
@Composable
internal fun MomentMarks(durationMs: Long, modifier: Modifier = Modifier) {
    val on by PlayerSettings.showComments.collectAsStateWithLifecycle()
    val still by PlayerSettings.reduceAnimation.collectAsStateWithLifecycle()
    val moments = NowTalk.shown?.second?.moments.orEmpty().takeIf { on }.orEmpty()
    if (moments.isEmpty() || durationMs <= 0) return
    val hot = remember(moments) { hotMoments(moments) }
    val active = NowTalk.active
    val waves = rememberInfiniteTransition(label = "moment waves")
    val wave by waves.animateFloat(0f, 1f, infiniteRepeatable(tween(1400, easing = LinearEasing), RepeatMode.Restart), label = "wave")
    val measurer = rememberTextMeasurer()
    val fire = remember(measurer) { measurer.measure("🔥", TextStyle(fontSize = 11.sp)) }
    val accent = MaterialTheme.colorScheme.primary
    Canvas(modifier) {
        val y = size.height / 2f
        moments.forEach { m ->
            val at = m.atMs ?: return@forEach
            if (at > durationMs) return@forEach
            val x = size.width * (at.toFloat() / durationMs)
            val c = Offset(x, y)
            if (m.id == active?.id && !still) {
                // Two rings a half-beat apart, growing and fading.
                listOf(wave, (wave + 0.5f) % 1f).forEach { w ->
                    drawCircle(accent.copy(alpha = (1f - w) * 0.8f), radius = 3.dp.toPx() + w * 12.dp.toPx(), center = c, style = Stroke(width = 1.6.dp.toPx()))
                }
            }
            drawCircle(Color.Black.copy(alpha = 0.35f), radius = 4.dp.toPx(), center = c)
            drawCircle(if (m.id == active?.id) accent else Color.White, radius = 2.6.dp.toPx(), center = c)
            if (m.id in hot) {
                drawText(fire, topLeft = Offset(x - fire.size.width / 2f, y - 6.dp.toPx() - fire.size.height))
            }
        }
    }
}

/** METH: the moments people loved most: up to three, and only those with a real crowd behind them. */
private fun hotMoments(moments: List<TalkComment>): Set<String> =
    moments.filter { it.likeCount >= HOT_LIKES }.sortedByDescending { it.likeCount }.take(HOT_MAX).map { it.id }.toSet()

/** The song's comments: Top or Newest, moments first as tappable times, threads that open to their replies. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CommentsSheet(talk: SongTalk, onSeek: (Long) -> Unit, onDismiss: () -> Unit) {
    val scope = rememberCoroutineScope()
    var newest by remember { mutableStateOf(false) }
    // METH: the third tab, the times people wrote about, in song order.
    var momentsTab by remember { mutableStateOf(false) }
    val comments = remember { mutableStateListOf<TalkComment>().apply { addAll(talk.top.comments) } }
    var next by remember { mutableStateOf(talk.top.next) }
    var loading by remember { mutableStateOf(false) }
    val replies = remember { mutableStateMapOf<String, List<TalkComment>>() }

    fun load(token: String?, reset: Boolean) {
        if (token == null || loading) return
        loading = true
        scope.launch {
            val page = runCatching { PlayerPlatform.host.talkPage(token, 0) }.getOrNull()
            if (reset) comments.clear()
            page?.let { comments.addAll(it.comments.filter { c -> comments.none { it.id == c.id } }); next = it.next }
            loading = false
        }
    }

    com.meth.music.ui.components.MethModalSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(Modifier.fillMaxWidth().fillMaxHeight(0.85f).navigationBarsPadding()) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 20.dp)) {
                Text(stringResource(Res.string.meth_comments), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground)
                Spacer(Modifier.width(8.dp))
                Text(talk.count?.substringBefore(" ").orEmpty(), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.weight(1f))
                SortChip(stringResource(Res.string.meth_comments_top), !newest && !momentsTab) {
                    momentsTab = false
                    if (newest) { newest = false; comments.clear(); comments.addAll(talk.top.comments); next = talk.top.next }
                }
                Spacer(Modifier.width(6.dp))
                if (talk.newestToken != null) SortChip(stringResource(Res.string.meth_comments_newest), newest && !momentsTab) {
                    momentsTab = false
                    if (!newest) { newest = true; load(talk.newestToken, reset = true) }
                }
                if (talk.moments.isNotEmpty()) {
                    Spacer(Modifier.width(6.dp))
                    SortChip(stringResource(Res.string.meth_comments_moments), momentsTab) { momentsTab = true }
                }
            }
            if (momentsTab) {
                MomentsList(talk.moments, onSeek, Modifier.weight(1f))
                return@Column
            }
            LazyColumn(contentPadding = PaddingValues(bottom = 24.dp), modifier = Modifier.weight(1f)) {
                if (comments.isEmpty() && !loading) item(key = "none") {
                    Text(stringResource(Res.string.meth_comments_none), color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(20.dp))
                }
                items(comments, key = { it.id }) { c ->
                    CommentRow(c, onSeek, depth = 0)
                    val shown = replies[c.id]
                    if (c.replies > 0 && c.repliesToken != null) {
                        Text(
                            if (shown == null) stringResource(Res.string.meth_comments_replies, c.replies.toString()) else stringResource(Res.string.meth_comments_hide_replies),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .padding(start = 66.dp, bottom = 6.dp)
                                .clip(CircleShape)
                                .clickable {
                                    if (shown != null) replies.remove(c.id) else scope.launch {
                                        val page = runCatching { PlayerPlatform.host.talkPage(c.repliesToken, 0) }.getOrNull()
                                        replies[c.id] = page?.comments.orEmpty()
                                    }
                                }
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                    AnimatedVisibility(shown != null) {
                        Column { shown.orEmpty().forEach { CommentRow(it, onSeek, depth = 1) } }
                    }
                }
                if (next != null || loading) item(key = "more") {
                    Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                        if (loading) CircularProgressIndicator(Modifier.size(24.dp)) else Text(
                            stringResource(Res.string.meth_comments_more),
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.clip(CircleShape).clickable { load(next, reset = false) }.padding(horizontal = 14.dp, vertical = 8.dp),
                        )
                    }
                }
            }
        }
    }
}

/**
 * METH: the Moments tab: every time people wrote about, in the song's order, on a line down
 * the side like a timeline. A tap plays the song from that moment.
 */
@Composable
private fun MomentsList(moments: List<TalkComment>, onSeek: (Long) -> Unit, modifier: Modifier = Modifier) {
    val accent = MaterialTheme.colorScheme.primary
    val sorted = remember(moments) { moments.sortedBy { it.atMs ?: 0 } }
    LazyColumn(contentPadding = PaddingValues(top = 10.dp, bottom = 24.dp), modifier = modifier) {
        items(sorted, key = { it.id }) { m ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .clickable { onSeek(m.atMs ?: 0) }
                    .padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 8.dp),
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(52.dp)) {
                    TimeTag(m.atMs ?: 0) { onSeek(m.atMs ?: 0) }
                    Spacer(Modifier.height(4.dp))
                    Box(Modifier.width(2.dp).height(36.dp).background(accent.copy(alpha = 0.3f), CircleShape))
                }
                Spacer(Modifier.width(10.dp))
                Avatar(m, 30)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(m.author.removePrefix("@"), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Spacer(Modifier.height(2.dp))
                    Text(m.text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onBackground)
                }
            }
        }
    }
}

@Composable
private fun SortChip(label: String, on: Boolean, onClick: () -> Unit) {
    Text(
        label,
        style = MaterialTheme.typography.labelLarge,
        color = if (on) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.clip(CircleShape)
            .background(if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
    )
}

@Composable
private fun CommentRow(c: TalkComment, onSeek: (Long) -> Unit, depth: Int) {
    Row(Modifier.fillMaxWidth().padding(start = (20 + depth * 46).dp, end = 20.dp, top = 10.dp, bottom = 6.dp)) {
        Avatar(c, if (depth == 0) 34 else 26)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(c.author.removePrefix("@"), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                if (c.byArtist) {
                    Spacer(Modifier.width(3.dp))
                    Icon(Icons.Rounded.Verified, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(13.dp))
                }
                if (c.published.isNotBlank()) Text(" · ${c.published}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            }
            Spacer(Modifier.height(2.dp))
            Text(c.text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onBackground)
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 6.dp)) {
                if (c.atMs != null) {
                    // A time in the comment plays the song from there.
                    TimeTag(c.atMs) { onSeek(c.atMs) }
                    Spacer(Modifier.width(12.dp))
                }
                if (c.likeCount > 0) {
                    Icon(Icons.Outlined.ThumbUp, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(c.likes.ifBlank { c.likeCount.toString() }, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

private fun clock(ms: Long): String {
    val s = ms / 1000
    return "${s / 60}:${(s % 60).toString().padStart(2, '0')}"
}

private val BUBBLE_SHAPE = RoundedCornerShape(18.dp, 18.dp, 18.dp, 5.dp)

/** A moment shows from a little before its time ... */
private const val LEAD_MS = 600L

/** METH: others within this many ms of a moment float up beside its bubble (at most [CROWD_MAX]). */
private const val CROWD_MS = 3_000L
private const val CROWD_MAX = 4

/** METH: a moment needs this many likes to wear 🔥 on the seek bar; at most [HOT_MAX] do. */
private const val HOT_LIKES = 50L
private const val HOT_MAX = 3

/** METH: words that mean "the drop" — the cover glows when such a moment comes up. */
private val DROP_WORDS = Regex(
    """\b(drops?|beat|bass|chills|goosebumps?|banger|this part|best part|fire|vibes?|hits? different|kicks? in|beat switch|switch up)\b|🔥|🤯|😮""",
)

/** METH: where the hearts of a burst fly, as (x, y) steps; the first is the big one in the middle. */
private val HEART_PATHS = listOf(0f to -0.4f, -1f to -0.9f, 1f to -1f, -0.6f to -1.6f, 0.7f to -1.7f, 0f to -2f)
/** ... for this long. */
private const val SHOW_MS = 6_000L
private const val FADE_MS = 320
/** Past a skip: the talk is asked for once a song has played this long. */
private const val SETTLE_MS = 1_500L
