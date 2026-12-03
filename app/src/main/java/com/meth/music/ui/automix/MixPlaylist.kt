package com.meth.music.ui.automix

import android.content.Context
import android.view.HapticFeedbackConstants
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.meth.music.R
import com.meth.music.data.model.Provider
import com.meth.music.data.model.Song
import com.meth.music.data.model.artworkAt
import com.meth.music.data.model.durationMillis
import com.meth.music.data.settings.AppSettings
import com.meth.music.playback.UserTransitions
import com.meth.music.ui.components.IosSwitch
import com.meth.music.ui.components.MethNote
import com.meth.music.ui.components.MethRoundButton
import com.meth.music.ui.components.methSheetColors
import com.meth.music.ui.icons.SfIcons

/**
 * METH: Mix this playlist (after Mochy's Mix It, GPL-3.0, see THIRD_PARTY_NOTICES.md). The
 * playlist as a DJ set: its songs in mix order with the transition between each two, which
 * opens the [TransitionEditorPage] for that pair. Hold a song's handle and drag it to change the
 * order; the play button on a transition plays just that mix; Play mix plays the whole set with
 * AutoMix, through the transitions shaped here.
 *
 * The order is kept per playlist in METH ([MixOrders]). On the listener's own YouTube Music
 * playlist it is also written to the playlist ([onReorder]); a Spotify playlist keeps its own
 * order there, as Spotify's side has no reorder METH can call.
 */
@Composable
fun MixPlaylistDialog(
    browseId: String,
    title: String,
    songs: List<Song>,
    /** Plays [List] from the index (the page's own song tap). */
    onPlayFrom: (List<Song>, Int) -> Unit,
    /** The listener's own YouTube playlist: write the new order to it; null where that can't be done. */
    onReorder: ((original: List<Song>, reordered: List<Song>) -> Unit)?,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    var editing by remember { mutableStateOf<MixPair?>(null) }
    var order by remember(browseId, songs) { mutableStateOf(MixOrders.apply(context, browseId, songs)) }

    fun hear(from: Song, transition: UserTransitions.Transition?) {
        val at = order.indexOfFirst { it.videoId == from.videoId }
        if (at < 0) return
        val t = transition ?: UserTransitions.get(from.videoId, order.getOrNull(at + 1)?.videoId ?: return)
            ?: UserTransitions.draftFor(from.durationMillis())
        onPlayFrom(order, at)
        UserTransitions.hearSongAt.value = from.videoId to (t.outStartMs - HEAR_LEAD_MS).coerceAtLeast(0L)
    }

    Dialog(
        onDismissRequest = { if (editing != null) editing = null else onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        val colors = methSheetColors()
        Box(
            Modifier
                .fillMaxSize()
                .background(colors.sheet)
                .windowInsetsPadding(WindowInsets.statusBars)
                .windowInsetsPadding(WindowInsets.navigationBars),
        ) {
            val pair = editing
            if (pair != null) {
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp)) {
                    TransitionEditorPage(
                        pair = pair,
                        onBack = { editing = null },
                        onHear = { draft -> order.firstOrNull { it.videoId == pair.fromId }?.let { hear(it, draft) } },
                    )
                }
            } else {
                MixList(
                    title = title,
                    order = order,
                    ownPlaylist = onReorder != null,
                    onBack = onDismiss,
                    onPlay = { onPlayFrom(order, 0); onDismiss() },
                    onEdit = { a, b -> editing = mixPairOf(a, b, isNext = false) },
                    onHear = { a -> hear(a, null) },
                    onMoved = { moved ->
                        val before = order
                        order = moved
                        MixOrders.save(context, browseId, moved)
                        onReorder?.invoke(before, moved)
                    },
                )
            }
        }
    }
}

@Composable
private fun MixList(
    title: String,
    order: List<Song>,
    ownPlaylist: Boolean,
    onBack: () -> Unit,
    onPlay: () -> Unit,
    onEdit: (Song, Song) -> Unit,
    onHear: (Song) -> Unit,
    onMoved: (List<Song>) -> Unit,
) {
    val colors = methSheetColors()
    val view = LocalView.current
    val automix by AppSettings.smartFadeEnabled.collectAsStateWithLifecycle()
    val saved by UserTransitions.saved.collectAsStateWithLifecycle()
    // The order while a finger moves a song; handed back when it lets go.
    var list by remember(order) { mutableStateOf(order) }
    var held by remember { mutableStateOf<String?>(null) }
    var offset by remember { mutableFloatStateOf(0f) }
    var blockHeight by remember { mutableIntStateOf(1) }
    fun drop() {
        if (held == null) return
        held = null
        offset = 0f
        if (list.map { it.videoId } != order.map { it.videoId }) onMoved(list)
    }

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Row(Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            MethRoundButton(SfIcons.ArrowBack, stringResource(R.string.back), onBack)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.meth_mix_playlist), color = colors.label, fontSize = 20.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                Text(title, color = colors.sub, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            IosSwitch(checked = automix, onCheckedChange = { AppSettings.setSmartFadeEnabled(it) })
        }
        if (!automix) MethNote(stringResource(R.string.meth_automix_off))
        Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .weight(1f)
                    .height(48.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(colors.on)
                    .clickable { view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP); onPlay() },
                contentAlignment = Alignment.Center,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(SfIcons.Play, null, tint = colors.onText, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.meth_play_mix), color = colors.onText, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
        Text(
            stringResource(if (ownPlaylist) R.string.meth_mix_order_own else R.string.meth_mix_order_kept),
            color = colors.sub,
            fontSize = 12.5.sp,
            modifier = Modifier.padding(start = 6.dp, bottom = 8.dp),
        )
        LazyColumn(Modifier.fillMaxWidth().weight(1f)) {
            itemsIndexed(list, key = { _, song -> song.videoId }) { index, song ->
                val lifted = held == song.videoId
                val next = list.getOrNull(index + 1)
                Column(
                    Modifier
                        .zIndex(if (lifted) 1f else 0f)
                        .graphicsLayer { translationY = if (lifted) offset else 0f }
                        .onSizeChanged { if (next != null) blockHeight = it.height.coerceAtLeast(1) },
                ) {
                    MixSongRow(
                        song = song,
                        number = index + 1,
                        lifted = lifted,
                        handle = Modifier.pointerInput(song.videoId) {
                            detectDragGestures(
                                onDragStart = {
                                    view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                                    held = song.videoId
                                    offset = 0f
                                },
                                onDrag = { change, amount ->
                                    change.consume()
                                    offset += amount.y
                                    val at = list.indexOfFirst { it.videoId == song.videoId }
                                    val to = when {
                                        offset > blockHeight / 2f && at < list.lastIndex -> at + 1
                                        offset < -blockHeight / 2f && at > 0 -> at - 1
                                        else -> at
                                    }
                                    if (to != at && at >= 0) {
                                        list = list.toMutableList().apply { add(to, removeAt(at)) }
                                        offset -= (to - at) * blockHeight
                                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                    }
                                },
                                onDragEnd = { drop() },
                                onDragCancel = { drop() },
                            )
                        },
                    )
                    if (next != null && !lifted) {
                        val mine = saved["${song.videoId}>${next.videoId}"]
                        TransitionChip(
                            label = when {
                                mine != null -> stringResource(R.string.meth_mix_yours, mine.preset?.let { presetTitle(it) } ?: stringResource(R.string.meth_mix_custom))
                                else -> stringResource(R.string.meth_mix_automix_picks)
                            },
                            lit = mine != null,
                            onEdit = { onEdit(song, next) },
                            onHear = { onHear(song) },
                        )
                    }
                }
            }
            item(key = "end") { Spacer(Modifier.height(24.dp)) }
        }
    }
}

@Composable
private fun MixSongRow(song: Song, number: Int, lifted: Boolean, handle: Modifier) {
    val colors = methSheetColors()
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(if (lifted) colors.card else androidx.compose.ui.graphics.Color.Transparent)
            .padding(horizontal = 6.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("$number", color = colors.sub, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.width(26.dp))
        AsyncImage(song.artworkAt(120), null, contentScale = ContentScale.Crop, modifier = Modifier.size(44.dp).clip(RoundedCornerShape(9.dp)).background(colors.line))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(song.title, color = colors.label, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(song.artist, color = colors.sub, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Box(handle.size(40.dp), contentAlignment = Alignment.Center) {
            Icon(SfIcons.DragHandle, stringResource(R.string.drag_to_reorder), tint = colors.sub, modifier = Modifier.size(22.dp))
        }
    }
}

/** The mix between two songs: its name (yours or AutoMix's), tap to shape it, ▶ to hear it. */
@Composable
private fun TransitionChip(label: String, lit: Boolean, onEdit: () -> Unit, onHear: () -> Unit) {
    val colors = methSheetColors()
    val view = LocalView.current
    Row(Modifier.fillMaxWidth().padding(start = 32.dp, top = 2.dp, bottom = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        // The line the set runs down, from one song to the next.
        Box(Modifier.width(2.dp).height(34.dp).background(colors.line))
        Spacer(Modifier.width(14.dp))
        Row(
            Modifier
                .weight(1f)
                .clip(RoundedCornerShape(12.dp))
                .background(if (lit) colors.on else colors.card)
                .clickable { view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP); onEdit() }
                .padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(SfIcons.Waveform, null, tint = if (lit) colors.onText else colors.sub, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(8.dp))
            Text(label, color = if (lit) colors.onText else colors.label, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            Icon(SfIcons.ChevronRight, null, tint = if (lit) colors.onText else colors.sub, modifier = Modifier.size(14.dp))
        }
        Spacer(Modifier.width(8.dp))
        Box(
            Modifier
                .size(32.dp)
                .clip(CircleShape)
                .background(colors.card)
                .clickable { view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP); onHear() },
            contentAlignment = Alignment.Center,
        ) {
            Icon(SfIcons.Play, stringResource(R.string.meth_hear_it), tint = colors.label, modifier = Modifier.size(14.dp))
        }
    }
}

/** A playlist's mix order, kept on the phone by its browse id (song ids, top to bottom). */
object MixOrders {
    private const val PREFS = "meth_mix_orders"

    /** [songs] in the saved order; songs added since go at the end, removed ones drop out. */
    fun apply(context: Context, browseId: String, songs: List<Song>): List<Song> {
        val saved = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(browseId, null)
            ?.split('\n')?.filter { it.isNotBlank() } ?: return songs.distinctBy { it.videoId }
        val byId = songs.associateBy { it.videoId }
        val placed = saved.mapNotNull { byId[it] }
        val placedIds = placed.mapTo(HashSet()) { it.videoId }
        return (placed + songs.filter { it.videoId !in placedIds }).distinctBy { it.videoId }
    }

    fun save(context: Context, browseId: String, order: List<Song>) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(browseId, order.joinToString("\n") { it.videoId }).apply()
    }
}

/**
 * The playlist page's way in: one row under its header, in the page's own colours ([ink] for
 * the name, [soft] for the line under it). Opens [MixPlaylistDialog] over the page.
 */
@Composable
fun MixPlaylistEntry(
    browseId: String,
    title: String,
    songs: List<Song>,
    ink: androidx.compose.ui.graphics.Color,
    soft: androidx.compose.ui.graphics.Color,
    onPlayFrom: (List<Song>, Int) -> Unit,
) {
    val view = LocalView.current
    var open by remember { mutableStateOf(false) }
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(ink.copy(alpha = 0.08f))
            .clickable { view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP); open = true }
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(36.dp).clip(CircleShape).background(ink.copy(alpha = 0.1f)), contentAlignment = Alignment.Center) {
            Icon(SfIcons.Waveform, null, tint = ink, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.meth_mix_playlist), color = ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Text(stringResource(R.string.meth_mix_playlist_sub), color = soft, fontSize = 12.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Icon(SfIcons.ChevronRight, null, tint = soft, modifier = Modifier.size(16.dp))
    }
    if (open) {
        val viewModel: com.meth.music.ui.MainViewModel = androidx.lifecycle.viewmodel.compose.viewModel()
        // The listener's own YouTube playlist takes the new order too (its rows carry their entry ids).
        val own = viewModel.editablePlaylist(browseId)?.takeIf { it.provider == Provider.YOUTUBE_MUSIC }
        MixPlaylistDialog(
            browseId = browseId,
            title = title,
            songs = songs,
            onPlayFrom = onPlayFrom,
            onReorder = own?.takeIf { songs.all { it.setVideoId != null } }?.let { playlist ->
                { original, reordered -> viewModel.reorderPlaylist(playlist, original, reordered) }
            },
            onDismiss = { open = false },
        )
    }
}
