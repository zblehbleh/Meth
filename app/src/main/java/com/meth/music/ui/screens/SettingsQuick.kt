package com.meth.music.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.meth.music.R
import com.meth.music.data.settings.AppSettings
import com.meth.music.data.settings.AudioQuality
import com.meth.music.ui.icons.SfIcons
import com.meth.music.ui.theme.methAccent
import com.meth.music.ui.theme.onAccent

/**
 * METH: the Quick tiles at the top of the main Settings page: four small tiles, each one switch
 * people flip often. A tap flips it, exactly as its own row would; holding opens the page it
 * lives on with the setting flashing. Edit picks which four (any of [QUICK_TILE_IDS]).
 * Every tile only calls the setting's own setter, so a tile and its row always agree.
 */
private class QuickTile(
    val icon: ImageVector,
    val title: String,
    val on: Boolean,
    val state: String,
    val category: SettingsCategory,
    /** The row's title on its page, which is what [SettingsJump] flashes. */
    val jumpKey: String,
    val toggle: () -> Unit,
)

/** Every tile there is, in the order Edit lists them. */
internal val QUICK_TILE_IDS = listOf(
    "lossless_mobile", "automix", "lyrics", "wifi_downloads",
    "discord", "skip_silence", "canvas", "direct_source",
)

@Composable
private fun quickTile(id: String): QuickTile? {
    val on = stringResource(R.string.meth_quick_on)
    val off = stringResource(R.string.meth_quick_off)
    return when (id) {
        "lossless_mobile" -> {
            val q by AppSettings.audioQualityCellular.collectAsStateWithLifecycle()
            val lossless = q == AudioQuality.LOSSLESS
            QuickTile(
                SfIcons.Waveform, stringResource(R.string.meth_quick_lossless), lossless,
                if (lossless) stringResource(R.string.meth_quick_on_mobile) else off, SettingsCategory.SOUND,
                stringResource(R.string.on_mobile_data),
            ) {
                // The same two steps as the Lossless card's Mobile data switch.
                AppSettings.setAudioQualityCellular(if (lossless) AudioQuality.HIGH else AudioQuality.LOSSLESS)
            }
        }
        "automix" -> {
            val v by AppSettings.smartFadeEnabled.collectAsStateWithLifecycle()
            QuickTile(SfIcons.Sparkles, stringResource(R.string.automix), v, if (v) on else off, SettingsCategory.PLAYBACK, stringResource(R.string.automix)) {
                AppSettings.setSmartFadeEnabled(!v)
            }
        }
        "lyrics" -> {
            // Same meaning as the Lyrics page's row: hidden while either old switch hides it,
            // and showing it turns the lookup back on too.
            val hidden by AppSettings.hideLyricsPreview.collectAsStateWithLifecycle()
            val synced by AppSettings.syncedLyrics.collectAsStateWithLifecycle()
            val shown = !hidden && synced
            QuickTile(SfIcons.Quote, stringResource(R.string.meth_quick_lyrics), shown, if (shown) on else off, SettingsCategory.LYRICS, stringResource(R.string.meth_set_lyrics_line)) {
                if (shown) {
                    AppSettings.setHideLyricsPreview(true)
                } else {
                    AppSettings.setHideLyricsPreview(false)
                    if (!synced) AppSettings.setSyncedLyrics(true)
                }
            }
        }
        "wifi_downloads" -> {
            val v by AppSettings.wifiOnlyDownloads.collectAsStateWithLifecycle()
            QuickTile(SfIcons.Wifi, stringResource(R.string.meth_quick_wifi_dl), v, if (v) on else off, SettingsCategory.STORAGE, stringResource(R.string.download_wifi_only)) {
                AppSettings.setWifiOnlyDownloads(!v)
            }
        }
        "discord" -> {
            val token by AppSettings.discordToken.collectAsStateWithLifecycle()
            val v by AppSettings.discordRpcEnabled.collectAsStateWithLifecycle()
            val connected = token.isNotBlank()
            QuickTile(
                ImageVector.vectorResource(R.drawable.ic_discord), "Discord", connected && v,
                when {
                    !connected -> stringResource(R.string.meth_quick_connect)
                    v -> on
                    else -> off
                },
                SettingsCategory.CONNECTED, "Discord",
            ) { if (connected) AppSettings.setDiscordRpcEnabled(!v) }
        }
        "skip_silence" -> {
            val v by AppSettings.skipSilence.collectAsStateWithLifecycle()
            QuickTile(SfIcons.VolumeOff, stringResource(R.string.skip_silence), v, if (v) on else off, SettingsCategory.SOUND, stringResource(R.string.skip_silence)) {
                AppSettings.setSkipSilence(!v)
            }
        }
        "canvas" -> {
            val v by AppSettings.animatedCanvas.collectAsStateWithLifecycle()
            QuickTile(SfIcons.Video, stringResource(R.string.meth_quick_canvas), v, if (v) on else off, SettingsCategory.PLAYER, stringResource(R.string.animated_cover_art)) {
                AppSettings.setAnimatedCanvas(!v)
            }
        }
        "direct_source" -> {
            val v by AppSettings.directSourceStream.collectAsStateWithLifecycle()
            QuickTile(SfIcons.Upgrade, stringResource(R.string.meth_quick_best_start), v, if (v) on else off, SettingsCategory.SOUND, stringResource(R.string.direct_source_stream)) {
                AppSettings.setDirectSourceStream(!v)
            }
        }
        else -> null
    }
}

/** The Quick label, the Edit chip and the four tiles. [onJump] opens a page and flashes a row. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun SettingsQuickPanel(onJump: (SettingsCategory, String) -> Unit) {
    val ids by AppSettings.quickTiles.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf(false) }
    val haptics = LocalHapticFeedback.current
    val accent = methAccent()
    Row(
        Modifier.fillMaxWidth().padding(start = GROUP_INSET + 6.dp, end = GROUP_INSET, top = 14.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            stringResource(R.string.meth_quick),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.weight(1f),
        )
        Row(
            Modifier
                .clip(RoundedCornerShape(50))
                .background(cardColor())
                .combinedClickable(onClick = { editing = true })
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(SfIcons.Pencil, null, Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.size(6.dp))
            Text(stringResource(R.string.meth_quick_edit), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    val tiles = ids.mapNotNull { quickTile(it) }
    Row(
        Modifier.fillMaxWidth().padding(horizontal = GROUP_INSET),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        tiles.forEach { tile ->
            val fill by animateColorAsState(if (tile.on) accent else cardColor(), label = "quickFill")
            val ink = if (tile.on) onAccent(accent) else MaterialTheme.colorScheme.onBackground
            Column(
                Modifier
                    .weight(1f)
                    .height(84.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(fill)
                    .combinedClickable(
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            tile.toggle()
                        },
                        onLongClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            onJump(tile.category, tile.jumpKey)
                        },
                    )
                    .padding(horizontal = 4.dp, vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Icon(tile.icon, null, Modifier.size(22.dp), tint = ink)
                Spacer(Modifier.height(6.dp))
                Text(tile.title, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = ink, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
                Text(tile.state, style = MaterialTheme.typography.labelSmall, color = ink.copy(alpha = 0.7f), maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
            }
        }
        // Fewer than four picked: the row keeps its tile size.
        repeat((4 - tiles.size).coerceAtLeast(0)) { Spacer(Modifier.weight(1f)) }
    }
    if (editing) QuickEditSheet(ids) { editing = false }
}

/** Edit: every tile, a tick on the picked ones. Four at most, one at least. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun QuickEditSheet(picked: List<String>, onDismiss: () -> Unit) {
    com.meth.music.ui.components.MethModalSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding().padding(bottom = 16.dp)) {
            Text(
                stringResource(R.string.meth_quick_edit_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.padding(horizontal = 24.dp),
            )
            Text(
                stringResource(R.string.meth_quick_edit_lead, picked.size),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 2.dp),
            )
            SettingsGroup(topSpacing = 14.dp) {
                QUICK_TILE_IDS.forEachIndexed { index, id ->
                    val tile = quickTile(id) ?: return@forEachIndexed
                    val isPicked = id in picked
                    val canAdd = picked.size < 4
                    if (index > 0) RowDivider()
                    SettingsRow(
                        icon = tile.icon,
                        title = tile.title,
                        subtitle = stringResource(tile.category.title),
                        enabled = isPicked || canAdd,
                        onClick = {
                            if (isPicked) {
                                if (picked.size > 1) AppSettings.setQuickTiles(picked - id)
                            } else if (canAdd) {
                                AppSettings.setQuickTiles(picked + id)
                            }
                        },
                        trailing = {
                            com.meth.music.ui.components.IosSwitch(
                                checked = isPicked,
                                onCheckedChange = { want ->
                                    if (!want && picked.size > 1) AppSettings.setQuickTiles(picked - id)
                                    if (want && canAdd) AppSettings.setQuickTiles(picked + id)
                                },
                            )
                        },
                    )
                }
            }
            Text(
                stringResource(R.string.meth_quick_reset),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .padding(start = 24.dp, top = 14.dp)
                    .clip(RoundedCornerShape(50))
                    .combinedClickableCompat { AppSettings.setQuickTiles(AppSettings.DEFAULT_QUICK_TILES) }
                    .padding(horizontal = 8.dp, vertical = 6.dp),
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
private fun Modifier.combinedClickableCompat(onClick: () -> Unit): Modifier = this.then(Modifier.combinedClickable(onClick = onClick))
