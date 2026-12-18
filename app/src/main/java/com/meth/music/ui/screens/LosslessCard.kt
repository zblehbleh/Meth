package com.meth.music.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.SignalCellularAlt
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.meth.music.R
import com.meth.music.data.settings.AppSettings
import com.meth.music.data.settings.AudioQuality
import com.meth.music.data.settings.DownloadQuality
import com.meth.music.data.sources.SourceConfig
import com.meth.music.data.sources.SourceHealth
import com.meth.music.ui.icons.SfIcons

/**
 * METH: the top of Settings → Sources. Says in one place whether lossless FLAC (from the
 * built-in Monochrome source) is on, whether it answers, and where it is used: Wi-Fi,
 * mobile data and downloads, each one tap to change. The settings are the app's own
 * ([AppSettings.audioQualityWifi], [AppSettings.audioQualityCellular],
 * [AppSettings.downloadQuality]); the card only puts them side by side. The source's own
 * on/off switch stays on its row in the list below, so there is one switch.
 */
@Composable
internal fun LosslessCard(config: SourceConfig?, health: SourceHealth?) {
    val wifi by AppSettings.audioQualityWifi.collectAsStateWithLifecycle()
    val cellular by AppSettings.audioQualityCellular.collectAsStateWithLifecycle()
    val download by AppSettings.downloadQuality.collectAsStateWithLifecycle()
    val on = config?.enabled == true
    val accent = MaterialTheme.colorScheme.primary
    var pageOpen by remember { mutableStateOf(false) }
    if (pageOpen) MonochromeSheet(onDismiss = { pageOpen = false })
    val setOn: (Boolean) -> Unit = { v -> config?.let { com.meth.music.data.sources.SourceRegistry.setEnabled(it.id, v) } }

    // METH (round 3): one clear card. Top: Monochrome, its state and its switch. While on: the
    // three places as ordinary Settings rows, each with a small Lossless | High switch. Bottom:
    // Manage servers as a normal row.
    SettingsGroup(
        header = stringResource(R.string.meth_lossless_header),
        footer = stringResource(R.string.meth_lossless_footer),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .background(Brush.verticalGradient(listOf(accent.copy(alpha = if (on) 0.14f else 0.06f), Color.Transparent)))
                .clickable(enabled = config != null) { setOn(!on) }
                .padding(horizontal = 14.dp, vertical = 16.dp),
        ) {
            Box(
                Modifier.size(48.dp).clip(CircleShape).background(accent.copy(alpha = if (on) 0.22f else 0.1f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    SfIcons.GraphicEq,
                    contentDescription = null,
                    tint = if (on) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(26.dp),
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    stringResource(R.string.meth_lossless_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                val (status, dot) = when {
                    !on -> stringResource(R.string.meth_lossless_off_now) to MaterialTheme.colorScheme.onSurfaceVariant
                    health is SourceHealth.Ok -> stringResource(R.string.meth_lossless_ready) to Color(0xFF34C759)
                    health is SourceHealth.Unreachable || health is SourceHealth.Rejected ->
                        stringResource(R.string.meth_lossless_down) to Color(0xFFF59E0B)
                    else -> stringResource(R.string.checking) to MaterialTheme.colorScheme.onSurfaceVariant
                }
                Spacer(Modifier.height(2.dp))
                Row(verticalAlignment = Alignment.Top) {
                    Box(Modifier.padding(top = 7.dp).size(7.dp).clip(CircleShape).background(dot))
                    Spacer(Modifier.width(6.dp))
                    Text(status, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Spacer(Modifier.width(10.dp))
            if (config != null) {
                com.meth.music.ui.components.IosSwitch(checked = on, onCheckedChange = setOn)
            }
        }
        if (on) {
            RowDivider()
            SettingsRow(
                icon = SfIcons.Wifi,
                title = stringResource(R.string.meth_lossless_wifi),
                trailing = {
                    QualitySwitch(wifi == AudioQuality.LOSSLESS) {
                        AppSettings.setAudioQualityWifi(if (it) AudioQuality.LOSSLESS else AudioQuality.HIGH)
                    }
                },
            )
            RowDivider()
            SettingsRow(
                icon = androidx.compose.material.icons.Icons.Rounded.SignalCellularAlt,
                title = stringResource(R.string.meth_lossless_cellular),
                trailing = {
                    QualitySwitch(cellular == AudioQuality.LOSSLESS) {
                        AppSettings.setAudioQualityCellular(if (it) AudioQuality.LOSSLESS else AudioQuality.HIGH)
                    }
                },
            )
            RowDivider()
            SettingsRow(
                icon = SfIcons.Download,
                title = stringResource(R.string.meth_lossless_downloads),
                trailing = {
                    QualitySwitch(download.keepsLossless) {
                        AppSettings.setDownloadQuality(if (it) DownloadQuality.LOSSLESS else DownloadQuality.HIGH)
                    }
                },
            )
        }
        RowDivider()
        SettingsRow(
            icon = androidx.compose.material.icons.Icons.Rounded.Dns,
            title = stringResource(R.string.meth_mono_manage_row),
            subtitle = stringResource(R.string.meth_mono_manage_sub),
            onClick = { pageOpen = true },
            trailing = { Chevron() },
        )
    }
}

/** METH: "Lossless | High" as a small sliding switch; the lit half moves to the pick. */
@Composable
private fun QualitySwitch(lossless: Boolean, onPick: (Boolean) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val haptics = androidx.compose.ui.platform.LocalHapticFeedback.current
    val segment = 76.dp
    val thumbX by androidx.compose.animation.core.animateDpAsState(
        if (lossless) 0.dp else segment,
        androidx.compose.animation.core.spring(dampingRatio = 0.8f, stiffness = 500f),
        label = "qualityThumb",
    )
    Box(
        Modifier
            .clip(CircleShape)
            .background(colors.onBackground.copy(alpha = 0.08f))
            .padding(3.dp),
    ) {
        Box(
            Modifier
                .offset(x = thumbX)
                .width(segment)
                .height(32.dp)
                .clip(CircleShape)
                .background(colors.primary),
        )
        Row {
            listOf(true to stringResource(R.string.lossless), false to stringResource(R.string.high)).forEach { (value, label) ->
                val picked = value == lossless
                Box(
                    Modifier
                        .width(segment)
                        .height(32.dp)
                        .clip(CircleShape)
                        .clickable(enabled = !picked) {
                            haptics.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                            onPick(value)
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        label,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (picked) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (picked) colors.onPrimary else colors.onSurface,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}
