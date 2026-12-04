package com.meth.music.ui.automix

import android.view.HapticFeedbackConstants
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.meth.music.R
import com.meth.music.data.model.Song
import com.meth.music.data.model.artworkAt
import com.meth.music.data.model.durationMillis
import com.meth.music.data.settings.AppSettings
import com.meth.music.data.settings.MixDeck
import com.meth.music.playback.UpNext
import com.meth.music.playback.UserTransitions
import com.meth.music.playback.UserTransitions.Effect
import com.meth.music.playback.UserTransitions.Preset
import com.meth.music.playback.UserTransitions.Transition
import com.meth.music.ui.components.IosSwitch
import com.meth.music.ui.components.MethGroup
import com.meth.music.ui.components.MethNote
import com.meth.music.ui.components.MethRoundButton
import com.meth.music.ui.components.MethRow
import com.meth.music.ui.components.MethTitleHeader
import com.meth.music.ui.components.methSheetColors
import com.meth.music.ui.icons.SfIcons
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToLong

/**
 * METH: one place for AutoMix (the player menu's AutoMix row). The coming mixes in the queue,
 * each one opening the [TransitionEditorPage]; the next mix can also be watched live (the mix
 * popup). Replaces the menu's two rows "Automix overview" and "Edit transition".
 */

/** Two songs one after the other in the queue: what a mix is between. */
data class MixPair(
    val fromId: String,
    val toId: String,
    val fromTitle: String,
    val fromArtist: String,
    val fromArt: String?,
    val toTitle: String,
    val toArtist: String,
    val toArt: String?,
    val fromDurationMs: Long,
    val toDurationMs: Long,
    /** The pair playing now into the next song: AutoMix has planned it. */
    val isNext: Boolean,
    /** The songs themselves, so the editor can read their waves; null when only ids are known. */
    val fromSong: Song? = null,
    val toSong: Song? = null,
)

private const val ART_PX = 120
private const val PAIRS_SHOWN = 5

@Composable
fun AutoMixPage(onBack: () -> Unit, onWatch: (() -> Unit)?, onEdit: (MixPair) -> Unit) {
    val colors = methSheetColors()
    val automix by AppSettings.smartFadeEnabled.collectAsStateWithLifecycle()
    val upNext by UpNext.queue.collectAsStateWithLifecycle()
    val next by UserTransitions.next.collectAsStateWithLifecycle()
    val saved by UserTransitions.saved.collectAsStateWithLifecycle()
    Row(Modifier.fillMaxWidth().padding(top = 2.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        MethRoundButton(SfIcons.ArrowBack, stringResource(R.string.back), onBack)
        Spacer(Modifier.width(12.dp))
        Text(stringResource(R.string.meth_automix), color = colors.label, fontSize = 22.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
        IosSwitch(checked = automix, onCheckedChange = { AppSettings.setSmartFadeEnabled(it) })
    }
    MethNote(stringResource(if (automix) R.string.meth_automix_lead else R.string.meth_automix_off))
    if (!automix) return
    val (queue, index) = upNext
    val pairs = remember(queue, index, next) {
        (index until minOf(queue.size - 1, index + PAIRS_SHOWN)).mapNotNull { i ->
            if (i < 0) return@mapNotNull null
            val from = queue[i]
            val to = queue[i + 1]
            val planned = next?.takeIf { it.fromId == from.videoId && it.toId == to.videoId }
            MixPair(
                fromId = from.videoId,
                toId = to.videoId,
                fromTitle = from.title,
                fromArtist = from.artist,
                fromArt = from.artworkAt(ART_PX),
                toTitle = to.title,
                toArtist = to.artist,
                toArt = to.artworkAt(ART_PX),
                fromDurationMs = planned?.fromDurationMs ?: from.durationMillis(),
                toDurationMs = planned?.toDurationMs ?: to.durationMillis(),
                isNext = i == index,
                fromSong = from,
                toSong = to,
            )
        }
    }
    SectionLabel(stringResource(R.string.meth_coming_up))
    if (pairs.isEmpty()) {
        MethNote(stringResource(R.string.meth_queue_empty_mix))
    } else {
        MethGroup {
            pairs.forEach { pair ->
                val mine = saved["${pair.fromId}>${pair.toId}"]
                val chip = when {
                    mine != null -> stringResource(R.string.meth_mix_yours, mine.preset?.let { presetTitle(it) } ?: stringResource(R.string.meth_mix_custom))
                    pair.isNext && next?.fromId == pair.fromId -> plannedLabel(next?.plannedLabel.orEmpty())
                    else -> stringResource(R.string.meth_mix_automix_picks)
                }
                PairRow(pair, chip, lit = mine != null) { onEdit(pair) }
            }
        }
    }
    if (onWatch != null) MethGroup {
        MethRow(SfIcons.Waveform, stringResource(R.string.meth_watch_next_mix), onClick = onWatch, description = stringResource(R.string.meth_watch_next_mix_sub))
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(text, color = methSheetColors().sub, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 8.dp, top = 8.dp, bottom = 7.dp))
}

@Composable
private fun PairRow(pair: MixPair, chip: String, lit: Boolean, onClick: () -> Unit) {
    val colors = methSheetColors()
    val view = LocalView.current
    Row(
        Modifier
            .fillMaxWidth()
            .clickable { view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP); onClick() }
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AsyncImage(pair.fromArt, null, contentScale = ContentScale.Crop, modifier = Modifier.size(42.dp).clip(RoundedCornerShape(9.dp)).background(colors.line))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(pair.fromTitle, color = colors.label, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(stringResource(R.string.meth_into, pair.toTitle), color = colors.sub, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Spacer(Modifier.width(8.dp))
        Text(
            chip,
            color = if (lit) colors.onText else colors.label,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .background(if (lit) colors.on else colors.line)
                .padding(horizontal = 8.dp, vertical = 4.dp),
        )
        Icon(SfIcons.ChevronRight, null, tint = colors.sub, modifier = Modifier.padding(start = 6.dp).size(16.dp))
    }
}

// ---- Names ---------------------------------------------------------------------

@Composable
fun effectName(effect: Effect): String = stringResource(
    when (effect) {
        Effect.FADE -> R.string.meth_effect_fade
        Effect.FILTER -> R.string.meth_effect_filter
        Effect.ECHO -> R.string.meth_effect_echo
        Effect.REVERB -> R.string.meth_effect_reverb
        Effect.LOFI -> R.string.meth_effect_lofi
        Effect.ORBIT -> R.string.meth_effect_orbit
        Effect.TAPE_STOP -> R.string.meth_effect_tape_stop
        Effect.BACKSPIN -> R.string.meth_effect_backspin
        Effect.LOOP_ROLL -> R.string.meth_effect_loop_roll
        Effect.CUT -> R.string.meth_effect_cut
    },
)

private fun presetRes(preset: Preset): Pair<Int, Int> = when (preset) {
    Preset.SMOOTH_BLEND -> R.string.meth_preset_smooth_blend to R.string.meth_preset_smooth_blend_sub
    Preset.CLUB_BASS_SWAP -> R.string.meth_preset_club_bass_swap to R.string.meth_preset_club_bass_swap_sub
    Preset.ECHO_DROP -> R.string.meth_preset_echo_drop to R.string.meth_preset_echo_drop_sub
    Preset.FILTER_RIDE -> R.string.meth_preset_filter_ride to R.string.meth_preset_filter_ride_sub
    Preset.DREAMY_REVERB -> R.string.meth_preset_dreamy_reverb to R.string.meth_preset_dreamy_reverb_sub
    Preset.VINYL_BACKSPIN -> R.string.meth_preset_vinyl_backspin to R.string.meth_preset_vinyl_backspin_sub
    Preset.TAPE_STOP -> R.string.meth_preset_tape_stop to R.string.meth_preset_tape_stop_sub
    Preset.HYPE_LOOP_ROLL -> R.string.meth_preset_hype_loop_roll to R.string.meth_preset_hype_loop_roll_sub
    Preset.LOFI_MELT -> R.string.meth_preset_lofi_melt to R.string.meth_preset_lofi_melt_sub
    Preset.ORBIT -> R.string.meth_preset_orbit to R.string.meth_preset_orbit_sub
}

@Composable
internal fun presetTitle(name: String): String =
    Preset.entries.firstOrNull { it.name == name }?.let { stringResource(presetRes(it).first) } ?: stringResource(R.string.meth_mix_custom)

/** AutoMix's own style for the next pair, named like the preset closest to it. */
@Composable
fun plannedLabel(code: String): String {
    val parts = code.split('/')
    val style = parts.getOrNull(0)
    val variant = parts.getOrNull(1)
    val swap = parts.getOrNull(2) == "true"
    return stringResource(
        when {
            style == "DJ_FILTER" && variant == "ECHO_RIDE" -> R.string.meth_preset_echo_drop
            style == "DJ_FILTER" && variant == "BASS_HANDOFF" -> R.string.meth_preset_club_bass_swap
            style == "DJ_FILTER" -> R.string.meth_preset_filter_ride
            style == "DJ_BLEND" && swap -> R.string.meth_preset_smooth_blend
            style == "GAPLESS" -> R.string.meth_style_gapless
            else -> R.string.meth_style_crossfade
        },
    )
}

private fun clock(ms: Long): String {
    val s = (ms / 1000).coerceAtLeast(0)
    return "%d:%02d".format(s / 60, s % 60)
}

// ---- The editor ----------------------------------------------------------------

private enum class EditorStep { EDIT, PRESETS, FX_OUT, FX_IN }

/**
 * METH: the Transition editor (after Mochy's Mix It). Two decks, song 1 over song 2, with the
 * mix as a box between them: the top curve is where song 1 leaves, the bottom one where song 2
 * comes in. Round handles shape each fade; the box moves the mix; its right edge sets the length.
 * Fx picks an effect for each side, Presets a ready-made DJ move. Save keeps it for this pair
 * ([UserTransitions]); Reset goes back to AutoMix's own.
 */
@Composable
fun TransitionEditorPage(
    pair: MixPair,
    onBack: () -> Unit,
    /** Plays this pair from just before its mix when it is not the one playing (the Mix page). */
    onHear: ((Transition) -> Unit)? = null,
) {
    val colors = methSheetColors()
    val next by UserTransitions.next.collectAsStateWithLifecycle()
    val saved by UserTransitions.saved.collectAsStateWithLifecycle()
    val planned = next?.takeIf { it.fromId == pair.fromId && it.toId == pair.toId }
    val mine = saved["${pair.fromId}>${pair.toId}"]
    val automixOwn = remember(planned?.planned, pair) { planned?.planned ?: UserTransitions.draftFor(pair.fromDurationMs) }
    var draft by remember(pair.fromId, pair.toId) { mutableStateOf(mine ?: automixOwn) }
    var step by remember { mutableStateOf(EditorStep.EDIT) }
    var snap by remember { mutableStateOf(true) }
    val beatMs = planned?.beatMs ?: 0.0
    // Each song's whole waveform, read for this editor: any pair, wherever its mix sits.
    DisposableEffect(pair.fromId, pair.toId) {
        UserTransitions.waveWanted.value = listOfNotNull(
            pair.fromSong?.let { Triple(pair.fromId, it, planned?.fromDurationMs ?: pair.fromDurationMs) },
            pair.toSong?.let { Triple(pair.toId, it, planned?.toDurationMs ?: pair.toDurationMs) },
        )
        onDispose { UserTransitions.waveWanted.value = emptyList() }
    }
    val waves by UserTransitions.waves.collectAsStateWithLifecycle()
    val waveLoading by UserTransitions.waveLoading.collectAsStateWithLifecycle()
    val waveFailed by UserTransitions.waveFailed.collectAsStateWithLifecycle()
    // A song's length: AutoMix's plan, else the list's, else what its audio said when its waves were read.
    fun lengthOf(planned: Long?, listed: Long, id: String): Long =
        planned?.takeIf { it > 1_000L } ?: listed.takeIf { it > 1_000L } ?: waves[id]?.let { (it.to * 1000).toLong() } ?: 0L
    val fromDuration = lengthOf(planned?.fromDurationMs, pair.fromDurationMs, pair.fromId).coerceAtLeast(draft.outStartMs + draft.lengthMs)
    val toDuration = lengthOf(planned?.toDurationMs, pair.toDurationMs, pair.toId).coerceAtLeast(draft.inStartMs + 1_000L)

    // The waveforms come with the mix preview, which AutoMix only lays out while someone looks.
    if (pair.isNext) {
        DisposableEffect(Unit) {
            AppSettings.mixViewOpen.value = true
            onDispose { AppSettings.mixViewOpen.value = false }
        }
    }
    val preview by AppSettings.smartMixPreview.collectAsStateWithLifecycle()
    val view = preview.takeIf { pair.isNext }

    val outWave = waves[pair.fromId]?.let { Wave(it.from, it.to, it.low, it.mid, it.high) } ?: view?.outgoing?.toWave()
    val inWave = waves[pair.toId]?.let { Wave(it.from, it.to, it.low, it.mid, it.high) } ?: view?.incoming?.toWave()

    // The playing line: which of the two songs plays now (1, 2, or 0 for neither) and where.
    val upNext by UpNext.queue.collectAsStateWithLifecycle()
    val nowId = upNext.first.getOrNull(upNext.second)?.videoId
    val side = when (nowId) {
        pair.fromId -> 1
        pair.toId -> 2
        else -> 0
    }
    val position = UpNext.position
    val frame = remember { mutableLongStateOf(0L) }
    if (side != 0 && position != null && position.isPlaying != false) {
        // A frame clock, read only by the drawing: the line glides between the player's readings.
        // METH: only while playing; paused, the line stands still and the screen can rest.
        LaunchedEffect(side) { while (true) withFrameNanos { frame.longValue = it } }
    }
    // Runs on between the player's readings (twice a second) and never steps back for a reading
    // that is only a little late, so the line glides instead of jumping.
    val shown = remember(side) { longArrayOf(-1L) }
    val ownTime: () -> Long? = remember(side, position) {
        {
            if (side == 0 || position == null) {
                null
            } else {
                frame.longValue
                val playing = position.isPlaying != false
                val ahead = if (playing) ((System.nanoTime() - position.sampledAtNanos) / 1_000_000L).coerceIn(0L, 1_500L) else 0L
                val now = position.positionMs + ahead
                val last = shown[0]
                val smooth = if (playing && last >= 0L && now < last && last - now < 600L) last else now
                shown[0] = smooth
                smooth
            }
        }
    }
    val currentDraft by rememberUpdatedState(draft)
    // In song 1's time, which is the deck's: song 2's time sits [inStartMs - outStartMs] ahead of it.
    val deckTime: () -> Long? = remember(side, ownTime) {
        { ownTime()?.let { if (side == 1) it else it - currentDraft.inStartMs + currentDraft.outStartMs } }
    }

    when (step) {
        EditorStep.PRESETS -> {
            PresetsPage(
                onBack = { step = EditorStep.EDIT },
                onSmart = { draft = automixOwn; step = EditorStep.EDIT },
                onPick = { preset -> draft = preset.applyTo(draft, beatMs); step = EditorStep.EDIT },
            )
            return
        }
        EditorStep.FX_OUT, EditorStep.FX_IN -> {
            val out = step == EditorStep.FX_OUT
            EffectsPage(
                title = stringResource(R.string.meth_effect_on, if (out) pair.fromTitle else pair.toTitle),
                effects = Effect.entries.filter { if (out) it.out else it.into },
                current = if (out) draft.effectKind else draft.inEffectKind,
                onBack = { step = EditorStep.EDIT },
                onPick = { e ->
                    draft = if (out) draft.copy(effect = e.name, preset = null) else draft.copy(inEffect = e.name, preset = null)
                    step = EditorStep.EDIT
                },
            )
            return
        }
        EditorStep.EDIT -> Unit
    }

    // Header: name, Presets, and Hear it (for the pair playing now).
    val playingFrom = side == 1
    Row(Modifier.fillMaxWidth().padding(top = 2.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        MethRoundButton(SfIcons.ArrowBack, stringResource(R.string.back), onBack)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.meth_transition_editor), color = colors.label, fontSize = 20.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            Text(
                stringResource(R.string.meth_beta).uppercase(),
                color = colors.label,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 3.dp).border(1.dp, colors.label, RoundedCornerShape(8.dp)).padding(horizontal = 7.dp, vertical = 1.dp),
            )
        }
        Pill(stringResource(R.string.meth_presets), lit = false) { step = EditorStep.PRESETS }
        if (playingFrom || onHear != null) {
            Spacer(Modifier.width(8.dp))
            MethRoundButton(SfIcons.Play, stringResource(R.string.meth_hear_it), lit = true, onClick = {
                UserTransitions.set(pair.fromId, pair.toId, draft)
                if (playingFrom) {
                    UserTransitions.hearAt.value = (draft.outStartMs - HEAR_LEAD_MS).coerceAtLeast(0L)
                } else {
                    onHear?.invoke(draft)
                }
            })
        }
    }

    SongLine(pair.fromArt, pair.fromTitle, stringResource(R.string.meth_fx_line, pair.fromArtist, effectName(draft.effectKind)), alignEnd = false)

    // Snap and bass swap.
    Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (beatMs > 50.0) Pill(stringResource(R.string.meth_snap_beat), lit = snap, modifier = Modifier.weight(1f)) { snap = !snap }
        Pill(stringResource(R.string.meth_bass_swap), lit = draft.bassSwap, modifier = Modifier.weight(1f)) {
            draft = draft.copy(bassSwap = !draft.bassSwap, preset = null)
        }
    }

    // Song 1's whole length: where the mix starts.
    Overview(
        position = draft.outStartMs,
        duration = fromDuration,
        span = draft.lengthMs,
        wave = outWave,
        playhead = if (side == 1) ownTime else NO_TIME,
        onMove = { ms -> draft = draft.copy(outStartMs = ms.coerceIn(0L, (fromDuration - draft.lengthMs).coerceAtLeast(0L)), preset = draft.preset) },
    )
    Deck(
        draft = draft,
        beatMs = if (snap) beatMs else 0.0,
        fromDuration = fromDuration,
        outgoing = outWave,
        incoming = inWave,
        playhead = deckTime,
        onSeek = if (side == 0) null else { songOneMs ->
            // A tap on the deck jumps the song playing now to that moment.
            val ms = if (side == 1) songOneMs else songOneMs + currentDraft.inStartMs - currentDraft.outStartMs
            if (ms >= 0L) UserTransitions.hearAt.value = ms
        },
        onChange = { draft = it },
        onFxOut = { step = EditorStep.FX_OUT },
        onFxIn = { step = EditorStep.FX_IN },
    )
    if (side != 0) NowPlayingLine(side, ownTime)
    // Song 2's whole length: where it comes in.
    Overview(
        position = draft.inStartMs,
        duration = toDuration,
        span = draft.lengthMs,
        wave = inWave,
        playhead = if (side == 2) ownTime else NO_TIME,
        onMove = { ms -> draft = draft.copy(inStartMs = ms.coerceIn(0L, (toDuration - 1_000L).coerceAtLeast(0L))) },
    )
    SongLine(pair.toArt, pair.toTitle, stringResource(R.string.meth_fx_line, stringResource(R.string.meth_comes_in_at, clock(draft.inStartMs)), effectName(draft.inEffectKind)), alignEnd = true)

    val waveNote = when {
        outWave != null && inWave != null -> null
        pair.fromId in waveLoading || pair.toId in waveLoading -> R.string.meth_waves_loading
        (outWave == null && pair.fromId in waveFailed) || (inWave == null && pair.toId in waveFailed) -> R.string.meth_waves_none
        else -> R.string.meth_waves_loading
    }
    waveNote?.let { MethNote(stringResource(it)) }
    MethNote(stringResource(R.string.meth_editor_hint))

    Row(Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 6.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        BigPill(stringResource(R.string.meth_reset), lit = false, modifier = Modifier.weight(1f)) {
            UserTransitions.set(pair.fromId, pair.toId, null)
            draft = automixOwn
        }
        BigPill(stringResource(R.string.meth_save), lit = true, modifier = Modifier.weight(1f)) {
            UserTransitions.set(pair.fromId, pair.toId, draft)
            onBack()
        }
    }
}

/** "Hear it" starts this far before the mix, so the ear has song 1 before it changes. */
internal const val HEAR_LEAD_MS = 6_000L

private val NO_TIME: () -> Long? = { null }

/** The bright line that shows where the song is now. */
private val PLAYHEAD = Color(0xFFFF4D5E)

/** A song's waveform, [from]..[to] seconds of it: bass, mids and highs, 0..1. */
private class Wave(val from: Double, val to: Double, val low: FloatArray, val mid: FloatArray, val high: FloatArray) {
    val usable get() = mid.size >= 2 && to > from

    /** The loudest band at [seconds] of the song, or -1 outside the wave. */
    fun level(seconds: Double): Float {
        if (seconds < from || seconds > to) return -1f
        val n = mid.size
        val i = ((seconds - from) / (to - from) * (n - 1)).toInt().coerceIn(0, n - 1)
        return maxOf(low.getOrElse(i) { 0f }, mid[i], high.getOrElse(i) { 0f }).coerceIn(0.04f, 1f)
    }
}

private fun MixDeck.toWave(): Wave? = Wave(waveStart, waveEnd, low, mid, high).takeIf { it.usable }

/** "Now 1:42 · song 1": where the playing line is, in words. Reads the clock on its own. */
@Composable
private fun NowPlayingLine(side: Int, ownTime: () -> Long?) {
    val colors = methSheetColors()
    val ms = ownTime() ?: return
    Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(PLAYHEAD))
        Spacer(Modifier.width(6.dp))
        Text(stringResource(R.string.meth_now_at, clock(ms), side), color = colors.sub, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun SongLine(art: String?, title: String, line: String, alignEnd: Boolean) {
    val colors = methSheetColors()
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = if (alignEnd) Arrangement.End else Arrangement.Start) {
        if (!alignEnd) {
            AsyncImage(art, null, contentScale = ContentScale.Crop, modifier = Modifier.size(42.dp).clip(RoundedCornerShape(9.dp)).background(colors.line))
            Spacer(Modifier.width(12.dp))
        }
        Column(Modifier.weight(1f, fill = false), horizontalAlignment = if (alignEnd) Alignment.End else Alignment.Start) {
            Text(title, color = colors.label, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(line, color = colors.sub, fontSize = 12.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (alignEnd) {
            Spacer(Modifier.width(12.dp))
            AsyncImage(art, null, contentScale = ContentScale.Crop, modifier = Modifier.size(42.dp).clip(RoundedCornerShape(9.dp)).background(colors.line))
        }
    }
}

@Composable
private fun Pill(text: String, lit: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val colors = methSheetColors()
    val view = LocalView.current
    Box(
        modifier
            .height(38.dp)
            .clip(RoundedCornerShape(19.dp))
            .background(if (lit) colors.on else colors.card)
            .clickable { view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP); onClick() }
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = if (lit) colors.onText else colors.label, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

@Composable
private fun BigPill(text: String, lit: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val colors = methSheetColors()
    Box(
        modifier
            .height(52.dp)
            .clip(RoundedCornerShape(26.dp))
            .background(if (lit) colors.on else colors.card)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = if (lit) colors.onText else colors.label, fontSize = 16.sp, fontWeight = FontWeight.Bold)
    }
}

/** A song's whole length as a thin bar, with the mix marked on it: drag or tap to move it. */
@Composable
private fun Overview(position: Long, duration: Long, span: Long, wave: Wave?, playhead: () -> Long?, onMove: (Long) -> Unit) {
    val colors = methSheetColors()
    val move by rememberUpdatedState(onMove)
    val total = duration.coerceAtLeast(1L)
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(clock(position), color = colors.label, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.width(40.dp))
        Canvas(
            Modifier
                .weight(1f)
                .height(28.dp)
                .pointerInput(total) {
                    fun at(x: Float) = ((x / size.width).coerceIn(0f, 1f) * total).toLong()
                    detectTapGestures { move(at(it.x)) }
                }
                .pointerInput(total) {
                    fun at(x: Float) = ((x / size.width).coerceIn(0f, 1f) * total).toLong()
                    detectDragGestures { change, _ -> change.consume(); move(at(change.position.x)) }
                },
        ) {
            drawRoundRect(colors.card, size = size, cornerRadius = CornerRadius(size.height / 2))
            // The whole song's wave when it is read, else tick marks; then the mix's place.
            if (wave != null && wave.usable) {
                val step = 2.5.dp.toPx()
                var x = step
                while (x < size.width - step) {
                    val level = wave.level(total * (x / size.width) / 1000.0)
                    if (level >= 0f) {
                        val half = size.height * 0.4f * level
                        drawLine(colors.sub.copy(alpha = 0.6f), Offset(x, size.height / 2 - half), Offset(x, size.height / 2 + half), strokeWidth = 1.5.dp.toPx(), cap = StrokeCap.Round)
                    }
                    x += step
                }
            } else {
                val ticks = 48
                for (i in 1 until ticks) {
                    val x = size.width * i / ticks
                    drawLine(colors.sub.copy(alpha = 0.35f), Offset(x, size.height * 0.36f), Offset(x, size.height * 0.64f), strokeWidth = 1.5f)
                }
            }
            val from = size.width * (position.toFloat() / total)
            val width = max(size.width * (span.toFloat() / total), 10.dp.toPx())
            drawRoundRect(colors.label.copy(alpha = 0.85f), topLeft = Offset(from.coerceAtMost(size.width - width), 2.dp.toPx()), size = Size(width, size.height - 4.dp.toPx()), cornerRadius = CornerRadius(6.dp.toPx()))
            // Where the song is now.
            playhead()?.let { now ->
                val x = (size.width * (now.toFloat() / total)).coerceIn(0f, size.width)
                drawLine(PLAYHEAD, Offset(x, 0f), Offset(x, size.height), strokeWidth = 2.5.dp.toPx(), cap = StrokeCap.Round)
            }
        }
        Text(clock(duration), color = colors.sub, fontSize = 12.sp, modifier = Modifier.padding(start = 8.dp))
    }
}

private enum class Grab { NONE, OUT_FROM, OUT_TO, IN_FROM, IN_TO, MOVE, LENGTH }

/**
 * The two decks and the mix between them. The view is twice the mix wide, the mix in its middle
 * half, so moving the mix scrolls the songs under it. All drags read the view as it was when the
 * finger went down, so the picture does not move away from the finger.
 */
@Composable
private fun Deck(
    draft: Transition,
    beatMs: Double,
    fromDuration: Long,
    outgoing: Wave?,
    incoming: Wave?,
    /** Where the song playing now is, in song 1's time; null when neither plays. */
    playhead: () -> Long?,
    /** A tap on the deck, in song 1's time; null when neither song plays. */
    onSeek: ((Long) -> Unit)?,
    onChange: (Transition) -> Unit,
    onFxOut: () -> Unit,
    onFxIn: () -> Unit,
) {
    val colors = methSheetColors()
    val change by rememberUpdatedState(onChange)
    val current by rememberUpdatedState(draft)
    val view = LocalView.current
    val seek by rememberUpdatedState(onSeek)
    Box(Modifier.fillMaxWidth().height(260.dp).clip(RoundedCornerShape(20.dp)).background(colors.card)) {
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(260.dp)
                .pointerInput(Unit) {
                    detectTapGestures { at ->
                        val o = current
                        val ms = o.outStartMs - o.lengthMs / 2.0 + o.lengthMs * 2.0 * (at.x / size.width)
                        seek?.invoke(ms.roundToLong().coerceAtLeast(0L))
                    }
                }
                .pointerInput(beatMs, fromDuration) {
                    var grab = Grab.NONE
                    var origin = current
                    var startX = 0f
                    var spanMs = 1.0
                    detectDragGestures(
                        onDragStart = { at ->
                            origin = current
                            startX = at.x
                            spanMs = origin.lengthMs * 2.0
                            val w = size.width.toFloat()
                            val h = size.height.toFloat()
                            val left = w * 0.25f
                            val boxW = w * 0.5f
                            val hit = 28.dp.toPx()
                            val handles = listOf(
                                Grab.OUT_FROM to Offset(left + boxW * origin.outFrom, h * TOP_HIGH),
                                Grab.OUT_TO to Offset(left + boxW * origin.outTo, h * TOP_LOW),
                                Grab.IN_FROM to Offset(left + boxW * origin.inFrom, h * BOT_LOW),
                                Grab.IN_TO to Offset(left + boxW * origin.inTo, h * BOT_HIGH),
                            )
                            val near = handles.minByOrNull { (it.second - at).getDistance() }
                            grab = when {
                                near != null && (near.second - at).getDistance() < hit -> near.first
                                abs(at.x - (left + boxW)) < 18.dp.toPx() -> Grab.LENGTH
                                at.x in left..(left + boxW) -> Grab.MOVE
                                else -> Grab.NONE
                            }
                            if (grab != Grab.NONE) view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                        },
                        onDrag = { pointer, _ ->
                            if (grab == Grab.NONE) return@detectDragGestures
                            pointer.consume()
                            val w = size.width.toFloat()
                            val dx = pointer.position.x - startX
                            val frac = dx / (w * 0.5f)
                            val o = origin
                            fun f(v: Float) = v.coerceIn(0f, 1f)
                            val next = when (grab) {
                                Grab.OUT_FROM -> o.copy(outFrom = f(o.outFrom + frac).coerceAtMost(o.outTo - 0.04f), preset = null)
                                Grab.OUT_TO -> o.copy(outTo = f(o.outTo + frac).coerceAtLeast(o.outFrom + 0.04f), preset = null)
                                Grab.IN_FROM -> o.copy(inFrom = f(o.inFrom + frac).coerceAtMost(o.inTo - 0.04f), preset = null)
                                Grab.IN_TO -> o.copy(inTo = f(o.inTo + frac).coerceAtLeast(o.inFrom + 0.04f), preset = null)
                                Grab.MOVE -> {
                                    // Moving the mix later in song 1: the songs slide left under it.
                                    val ms = o.outStartMs - (dx / w * spanMs).roundToLong()
                                    o.copy(outStartMs = ms.coerceIn(0L, (fromDuration - o.lengthMs).coerceAtLeast(0L)))
                                }
                                Grab.LENGTH -> {
                                    var length = (o.lengthMs + dx / w * spanMs).roundToLong()
                                    if (beatMs > 50.0) length = (Math.round(length / beatMs).coerceAtLeast(1) * beatMs).roundToLong()
                                    o.copy(lengthMs = length.coerceIn(UserTransitions.MIN_LENGTH_MS, UserTransitions.MAX_LENGTH_MS), preset = null)
                                }
                                Grab.NONE -> o
                            }
                            if (next != current) change(next)
                        },
                        onDragEnd = { grab = Grab.NONE },
                        onDragCancel = { grab = Grab.NONE },
                    )
                },
        ) {
            val w = size.width
            val h = size.height
            val spanMs = draft.lengthMs * 2.0
            val viewStart = draft.outStartMs - draft.lengthMs / 2.0
            // Song 1 over the top half, song 2 over the bottom; the x axis is song 1's time.
            drawWave(outgoing, viewStart, spanMs, top = h * 0.08f, bottom = h * 0.46f, untilX = w * (0.25f + 0.5f * draft.outTo).coerceAtMost(1f), fromX = 0f, color = colors.sub)
            val inOffset = draft.inStartMs - draft.outStartMs
            drawWave(incoming, viewStart + inOffset, spanMs, top = h * 0.54f, bottom = h * 0.92f, untilX = w, fromX = w * (0.25f + 0.5f * draft.inFrom), color = colors.sub)
            // The mix.
            val left = w * 0.25f
            val boxW = w * 0.5f
            drawRoundRect(colors.label.copy(alpha = 0.08f), topLeft = Offset(left, h * 0.04f), size = Size(boxW, h * 0.92f), cornerRadius = CornerRadius(16.dp.toPx()))
            drawRoundRect(colors.label.copy(alpha = 0.5f), topLeft = Offset(left, h * 0.04f), size = Size(boxW, h * 0.92f), cornerRadius = CornerRadius(16.dp.toPx()), style = Stroke(1.5.dp.toPx()))
            // Its right edge: the length handle.
            drawRoundRect(colors.label, topLeft = Offset(left + boxW - 2.dp.toPx(), h * 0.42f), size = Size(4.dp.toPx(), h * 0.16f), cornerRadius = CornerRadius(2.dp.toPx()))
            // Beat lines inside the mix.
            if (beatMs > 50.0) {
                var t = beatMs
                while (t < draft.lengthMs) {
                    val x = left + boxW * (t / draft.lengthMs).toFloat()
                    drawLine(colors.label.copy(alpha = 0.12f), Offset(x, h * 0.06f), Offset(x, h * 0.94f), strokeWidth = 1f)
                    t += beatMs
                }
            }
            // The two faders.
            val stroke = Stroke(3.dp.toPx(), cap = StrokeCap.Round)
            val ofx = left + boxW * draft.outFrom
            val otx = left + boxW * draft.outTo
            drawPath(curve(0f, h * TOP_HIGH, ofx, otx, h * TOP_HIGH, h * TOP_LOW, w), colors.label, style = stroke)
            val ifx = left + boxW * draft.inFrom
            val itx = left + boxW * draft.inTo
            drawPath(curve(0f, h * BOT_LOW, ifx, itx, h * BOT_LOW, h * BOT_HIGH, w), colors.label, style = stroke)
            listOf(Offset(ofx, h * TOP_HIGH), Offset(otx, h * TOP_LOW), Offset(ifx, h * BOT_LOW), Offset(itx, h * BOT_HIGH)).forEach {
                drawCircle(colors.card, radius = 12.dp.toPx(), center = it)
                drawCircle(colors.label, radius = 9.dp.toPx(), center = it)
            }
            // The playing line, over everything: where the music is now.
            playhead()?.let { now ->
                val x = ((now - viewStart) / spanMs * w).toFloat()
                if (x in 0f..w) {
                    drawLine(PLAYHEAD, Offset(x, h * 0.02f), Offset(x, h * 0.98f), strokeWidth = 2.5.dp.toPx(), cap = StrokeCap.Round)
                    drawCircle(PLAYHEAD, radius = 5.dp.toPx(), center = Offset(x, h * 0.02f + 5.dp.toPx()))
                } else {
                    // Off the view: a small arrow at the edge it is beyond.
                    val edge = if (x < 0f) 8.dp.toPx() else w - 8.dp.toPx()
                    val dir = if (x < 0f) -1f else 1f
                    val path = Path().apply {
                        moveTo(edge + dir * 5.dp.toPx(), h / 2)
                        lineTo(edge - dir * 3.dp.toPx(), h / 2 - 7.dp.toPx())
                        lineTo(edge - dir * 3.dp.toPx(), h / 2 + 7.dp.toPx())
                        close()
                    }
                    drawPath(path, PLAYHEAD)
                }
            }
        }
        // Fx for each side.
        FxButton(Modifier.align(Alignment.TopEnd).padding(10.dp), onFxOut)
        FxButton(Modifier.align(Alignment.BottomStart).padding(10.dp), onFxIn)
    }
}

private const val TOP_HIGH = 0.12f
private const val TOP_LOW = 0.42f
private const val BOT_LOW = 0.88f
private const val BOT_HIGH = 0.58f

/** A flat line to [fromX], an S-curve from [fromX] to [toX], and flat again to [w]. */
private fun curve(x0: Float, yStart: Float, fromX: Float, toX: Float, y0: Float, y1: Float, w: Float): Path = Path().apply {
    moveTo(x0, yStart)
    lineTo(fromX, y0)
    val mid = (toX - fromX)
    cubicTo(fromX + mid * 0.5f, y0, toX - mid * 0.5f, y1, toX, y1)
    lineTo(w, y1)
}

/** [deck]'s waveform between [top] and [bottom], over [spanMs] from [viewStartMs] of its own time. */
private fun DrawScope.drawWave(deck: Wave?, viewStartMs: Double, spanMs: Double, top: Float, bottom: Float, untilX: Float, fromX: Float, color: Color) {
    val mid = (top + bottom) / 2
    val half = (bottom - top) / 2
    val step = 3.dp.toPx()
    val bar = 1.6.dp.toPx()
    if (deck == null || !deck.usable) {
        // Nothing decoded: a quiet centre line where the song is.
        drawLine(color.copy(alpha = 0.3f), Offset(fromX, mid), Offset(untilX, mid), strokeWidth = 1.5f)
        return
    }
    var x = fromX
    while (x < untilX) {
        val t = (viewStartMs + spanMs * (x / size.width)) / 1000.0
        val level = deck.level(t)
        if (level >= 0f) {
            drawLine(color, Offset(x, mid - half * level), Offset(x, mid + half * level), strokeWidth = bar, cap = StrokeCap.Round)
        } else {
            drawLine(color.copy(alpha = 0.3f), Offset(x, mid - 1f), Offset(x, mid + 1f), strokeWidth = bar)
        }
        x += step
    }
}

@Composable
private fun FxButton(modifier: Modifier, onClick: () -> Unit) {
    val colors = methSheetColors()
    Box(
        modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(colors.on)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(stringResource(R.string.meth_fx), color = colors.onText, fontSize = 13.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun PresetsPage(onBack: () -> Unit, onSmart: () -> Unit, onPick: (Preset) -> Unit) {
    val colors = methSheetColors()
    MethTitleHeader(title = stringResource(R.string.meth_dj_presets), onBack = onBack)
    Row(
        Modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(colors.on)
            .clickable(onClick = onSmart)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(SfIcons.Sparkles, null, tint = colors.onText, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(12.dp))
        Column {
            Text(stringResource(R.string.meth_preset_smart), color = colors.onText, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            Text(stringResource(R.string.meth_preset_smart_sub), color = colors.onText.copy(alpha = 0.65f), fontSize = 12.5.sp)
        }
    }
    Preset.entries.forEach { preset ->
        val (title, sub) = presetRes(preset)
        Row(
            Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(colors.card)
                .clickable { onPick(preset) }
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(title), color = colors.label, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                Text(stringResource(sub), color = colors.sub, fontSize = 12.5.sp)
            }
            Text(
                stringResource(R.string.meth_beats, preset.beats),
                color = colors.label,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(colors.line).padding(horizontal = 9.dp, vertical = 4.dp),
            )
        }
    }
}

@Composable
private fun EffectsPage(title: String, effects: List<Effect>, current: Effect, onBack: () -> Unit, onPick: (Effect) -> Unit) {
    MethTitleHeader(title = title, onBack = onBack)
    MethGroup {
        effects.forEach { effect ->
            MethRow(
                icon = if (effect == current) SfIcons.Check else SfIcons.Waveform,
                label = effectName(effect),
                onClick = { onPick(effect) },
            )
        }
    }
}

/** For callers holding a [Song] pair rather than ids (kept small: the menu's own row). */
fun mixPairOf(from: Song, to: Song, isNext: Boolean) = MixPair(
    fromId = from.videoId,
    toId = to.videoId,
    fromTitle = from.title,
    fromArtist = from.artist,
    fromArt = from.artworkAt(ART_PX),
    toTitle = to.title,
    toArtist = to.artist,
    toArt = to.artworkAt(ART_PX),
    fromDurationMs = from.durationMillis(),
    toDurationMs = to.durationMillis(),
    isNext = isNext,
    fromSong = from,
    toSong = to,
)
