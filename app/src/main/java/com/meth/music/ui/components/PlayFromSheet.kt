package com.meth.music.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.meth.music.R
import com.meth.music.data.NerdStats
import com.meth.music.data.sources.SourceConfig
import com.meth.music.data.sources.SourceKind
import com.meth.music.data.sources.SourceRegistry
import com.meth.music.playback.PlayFrom
import java.util.Locale

private val CardColor = Color.White.copy(alpha = 0.06f)
private val Muted = Color.White.copy(alpha = 0.55f)
private val Live = Color(0xFF34C759)
private val Warn = Color(0xFFFF9F0A)

/**
 * METH: "Play from", opened by tapping the quality line under the player. The sources the
 * listener has, which one is playing now, and a tap to switch the song to another (it is looked
 * up there for a few seconds, then swapped in without a break). Under them, what the audio
 * actually is right now, with a way into the full Audio Pipeline.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayFromSheet(onDismiss: () -> Unit, onOpenPipeline: () -> Unit) {
    com.meth.music.ui.components.MethModalSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        dark = true,
    ) {
        PlayFromContent(onOpenPipeline)
    }
}

@Composable
private fun PlayFromContent(onOpenPipeline: () -> Unit) {
    val configs by SourceRegistry.configs.collectAsStateWithLifecycle()
    val stats by NerdStats.current.collectAsStateWithLifecycle()
    val status by PlayFrom.status.collectAsStateWithLifecycle()
    val racing by NerdStats.racingLossless.collectAsStateWithLifecycle()

    // Asked again each time the sheet opens, so a changed plan is known (at most every few minutes).
    androidx.compose.runtime.LaunchedEffect(Unit) {
        com.meth.music.data.sources.ExtensionPlayback.refreshPremium()
    }

    // METH: Spotify is listed for every account, Free and Premium (a Free account hears
    // Spotify's ads, as in Spotify's own app).
    // METH D44: in the order songs try them.
    val sources = SourceRegistry.inPriority(configs).filter { it.enabled && it.isComplete }
    val playingId = sources.firstOrNull { it.kind != SourceKind.YOUTUBE && it.displayName == stats?.sourceName }?.id
        ?: sources.firstOrNull { it.kind == SourceKind.YOUTUBE }?.id
    val busy = stats?.mediaId?.let { it in racing } == true || status.values.any { it == PlayFrom.Status.TRYING }

    Column(
        Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(horizontal = 20.dp)
            .padding(bottom = 20.dp),
    ) {
        Text(stringResource(R.string.meth_play_from), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Text(stringResource(R.string.meth_play_from_subtitle), style = MaterialTheme.typography.bodyMedium, color = Muted)
        Spacer(Modifier.height(16.dp))

        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(CardColor),
        ) {
            sources.forEachIndexed { i, config ->
                if (i > 0) Box(Modifier.fillMaxWidth().padding(start = 64.dp).height(0.5.dp).background(Color.White.copy(alpha = 0.08f)))
                SourceRow(
                    config = config,
                    playing = config.id == playingId,
                    status = status[config.id],
                    allowed = SourceRegistry.permitsForPlayback(config.id),
                    busy = busy,
                )
            }
        }

        // METH D44: the order every song tries the sources in, dragged here or in Settings → Sources.
        val order = sources.filterNot { it.kind == SourceKind.EXTENSION }
        if (order.size > 1) {
            Spacer(Modifier.height(22.dp))
            Text(
                stringResource(R.string.meth_play_from_order).uppercase(Locale.getDefault()),
                style = MaterialTheme.typography.labelMedium,
                color = Muted,
                modifier = Modifier.padding(start = 4.dp),
            )
            Text(
                stringResource(R.string.meth_play_from_order_sub),
                style = MaterialTheme.typography.bodySmall,
                color = Muted,
                modifier = Modifier.padding(start = 4.dp, bottom = 8.dp),
            )
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(CardColor)) {
                com.meth.music.ui.screens.ReorderableAddons(
                    addons = order,
                    onReorder = { list -> SourceRegistry.reorder(list.map { it.id }) },
                ) { position, config, handle -> OrderRow(position, config, handle) }
            }
        }

        Spacer(Modifier.height(22.dp))
        Text(
            stringResource(R.string.meth_play_from_now).uppercase(Locale.getDefault()),
            style = MaterialTheme.typography.labelMedium,
            color = Muted,
            modifier = Modifier.padding(start = 4.dp, bottom = 8.dp),
        )
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(CardColor).padding(vertical = 6.dp)) {
            val s = stats
            InfoLine(stringResource(R.string.meth_pipe_source), s?.sourceName ?: sources.firstOrNull { it.id == playingId }?.displayName ?: "—")
            InfoLine(stringResource(R.string.meth_pipe_format), codecName(s?.container, s?.mimeType) ?: "—")
            InfoLine(
                stringResource(R.string.meth_pipe_resolution),
                listOfNotNull(s?.bitDepth?.let { "$it-bit" }, s?.sampleRateHz?.let(::rateText)).joinToString(" / ").ifBlank { "—" },
            )
            InfoLine(stringResource(R.string.meth_pipe_bitrate), s?.bitrateKbps?.let { "$it kbps" } ?: "—")
            InfoLine(
                stringResource(R.string.meth_pipe_quality),
                when {
                    s == null -> "—"
                    s.isHiRes -> stringResource(R.string.meth_pipe_hires)
                    s.isLossless -> stringResource(R.string.meth_pipe_lossless)
                    else -> stringResource(R.string.meth_pipe_lossy)
                },
            )
        }
        Spacer(Modifier.height(12.dp))
        Text(
            stringResource(R.string.meth_pipe_open_full),
            style = MaterialTheme.typography.titleSmall,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .clip(CircleShape)
                .border(1.dp, Color.White.copy(alpha = 0.18f), CircleShape)
                .clickable(onClick = onOpenPipeline)
                .padding(vertical = 13.dp),
        )
    }
}

/** METH D44: one row of the order: its place, its name, and the grip to drag it. */
@Composable
private fun OrderRow(position: Int, config: SourceConfig, handle: (@Composable () -> Unit)?) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Text("$position", style = MaterialTheme.typography.bodyLarge, color = Muted, modifier = Modifier.width(22.dp))
        Column(Modifier.weight(1f)) {
            Text(
                if (config.kind == SourceKind.YOUTUBE) stringResource(R.string.meth_own_service) else config.displayName,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (config.kind == SourceKind.YOUTUBE) {
                Text(stringResource(R.string.meth_own_service_sub), style = MaterialTheme.typography.bodySmall, color = Muted)
            }
        }
        handle?.invoke()
    }
}

@Composable
private fun SourceRow(config: SourceConfig, playing: Boolean, status: PlayFrom.Status?, allowed: Boolean, busy: Boolean) {
    val trying = status == PlayFrom.Status.TRYING
    val settings by com.meth.music.data.settings.AppSettings.sourceSettings.collectAsStateWithLifecycle()
    // METH: "Play from" is for the song playing now only (D41), so nothing is kept.
    val kept = config.kind == SourceKind.EXTENSION && settings.playFrom == com.meth.music.data.settings.PlayFrom.EXTENSION
    // A picked Spotify can be tapped again for a song that stayed on YouTube.
    val picked = settings.playFrom == com.meth.music.data.settings.PlayFrom.EXTENSION
    // YouTube can be tapped while Spotify is picked, to turn that off (a song Spotify lacked plays here).
    val canTap = (!playing || (config.kind == SourceKind.EXTENSION && !kept) || (config.kind == SourceKind.YOUTUBE && picked)) &&
        !busy && allowed
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = canTap) { PlayFrom.ask(config.id) }
            .padding(horizontal = 14.dp, vertical = 12.dp)
            .alpha(if (allowed || playing) 1f else 0.5f),
    ) {
        SourceLogo(config)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(config.displayName, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            val (line, color) = when {
                playing && kept -> stringResource(R.string.meth_play_from_kept) to Live
                playing -> stringResource(R.string.meth_play_from_playing) to Live
                trying -> stringResource(R.string.meth_play_from_trying) to Muted
                status == PlayFrom.Status.NOT_FOUND -> stringResource(R.string.meth_play_from_not_found) to Warn
                status == PlayFrom.Status.FAILED -> stringResource(R.string.meth_play_from_failed) to Warn
                !allowed -> stringResource(R.string.meth_play_from_needs_lossless) to Muted
                config.kind == SourceKind.YOUTUBE -> stringResource(R.string.meth_play_from_original) to Muted
                config.kind == SourceKind.EXTENSION -> stringResource(R.string.meth_play_from_every_song) to Muted
                else -> stringResource(R.string.meth_play_from_tap_top) to Muted
            }
            Text(line, style = MaterialTheme.typography.bodySmall, color = color, maxLines = 2)
        }
        Spacer(Modifier.width(8.dp))
        when {
            trying -> CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = Color.White)
            playing -> Box(Modifier.size(9.dp).clip(CircleShape).background(Live))
        }
    }
}

/**
 * METH: a source's own logo: YouTube Music's and Spotify's marks, and an add-on's (Monochrome's)
 * site icon over its initial, which shows when the site has none.
 */
@Composable
private fun SourceLogo(config: SourceConfig) {
    val size = 38.dp
    when (config.kind) {
        SourceKind.YOUTUBE -> com.meth.music.ui.components.SourceMark(com.meth.music.data.model.Provider.YOUTUBE_MUSIC, size = size)
        SourceKind.EXTENSION -> com.meth.music.ui.components.SourceMark(com.meth.music.data.model.Provider.EXTENSION, config.displayName, size = size)
        else -> Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(size).clip(CircleShape).background(Color.White.copy(alpha = 0.1f)),
        ) {
            Text(
                config.displayName.take(1).uppercase(Locale.getDefault()),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = Color.White,
            )
            siteIcon(config.baseUrl)?.let { icon ->
                coil3.compose.AsyncImage(
                    model = icon,
                    contentDescription = null,
                    contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                    modifier = Modifier.size(size).clip(CircleShape),
                )
            }
        }
    }
}

/** The site's own icon, from the address the listener gave the source; null without one. */
private fun siteIcon(baseUrl: String): String? {
    val uri = runCatching { android.net.Uri.parse(baseUrl.trim()) }.getOrNull() ?: return null
    val scheme = uri.scheme?.takeIf { it == "https" || it == "http" } ?: return null
    val host = uri.host?.takeIf { it.isNotBlank() } ?: return null
    return "$scheme://$host/favicon.ico"
}

@Composable
private fun InfoLine(label: String, value: String) {
    Row(
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = Muted)
        Spacer(Modifier.width(16.dp))
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

private fun codecName(container: String?, mime: String?): String? {
    container?.let { return it }
    val m = mime?.lowercase(Locale.ROOT) ?: return null
    return when {
        "flac" in m -> "FLAC"
        "opus" in m -> "Opus"
        "vorbis" in m -> "Vorbis"
        "mp4a" in m || "aac" in m -> "AAC (M4A)"
        "alac" in m -> "ALAC"
        "mpeg" in m || "mp3" in m -> "MP3"
        "eac3" in m || "ac3" in m -> "Dolby"
        "wav" in m || "raw" in m -> "WAV"
        else -> m.substringAfter('/').uppercase(Locale.ROOT)
    }
}

private fun rateText(hz: Int): String {
    val khz = hz / 1000.0
    return if (khz % 1.0 == 0.0) "${khz.toInt()} kHz" else String.format(Locale.ROOT, "%.1f kHz", khz)
}
