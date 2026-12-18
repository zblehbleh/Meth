package com.meth.music.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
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
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.meth.music.R
import com.meth.music.playback.SingMode
import com.meth.music.playback.audio.VocalProcessor
import com.meth.music.ui.icons.SfIcons
import com.meth.music.ui.player.ThinSlider
import kotlin.math.roundToInt

/** METH: the value on the menu's "Sing" row: null while the song is as it is. */
@Composable
internal fun singValue(vocals: Float): String? = when (SingMode.presetOf(vocals)) {
    SingMode.Preset.ORIGINAL -> null
    SingMode.Preset.KARAOKE -> stringResource(R.string.meth_sing_karaoke)
    SingMode.Preset.DUET -> stringResource(R.string.meth_sing_duet)
    null -> "${(vocals * 100).roundToInt()}%"
}

/**
 * METH: Sing, as a sheet from the bottom (the player menu's "Sing" row opens it). A vocal level
 * that goes all the way to none, three one-tap levels (Karaoke, Duet, Original), and the engine
 * that takes the voice out. Every change is heard at once.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SingSheetHost() {
    val open by SingMode.sheetOpen.collectAsStateWithLifecycle()
    if (!open) return
    com.meth.music.ui.components.MethModalSheet(
        onDismissRequest = { SingMode.closeSheet() },
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        SingSheet()
    }
}

@Composable
private fun SingSheet() {
    val vocals by SingMode.vocals.collectAsStateWithLifecycle()
    val engine by SingMode.engine.collectAsStateWithLifecycle()
    val onSurface = MaterialTheme.colorScheme.onSurface
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val primary = MaterialTheme.colorScheme.primary
    val card = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)

    Column(
        Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(horizontal = 20.dp)
            .padding(bottom = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(stringResource(R.string.meth_sing_title), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = onSurface)
        Text(
            stringResource(R.string.meth_sing_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = muted,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 4.dp),
        )

        // The vocal level.
        Spacer(Modifier.height(20.dp))
        val fill by animateFloatAsState(vocals, label = "vocals")
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(card)
                .padding(horizontal = 18.dp, vertical = 16.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(SfIcons.Mic, contentDescription = null, tint = onSurface, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(10.dp))
                Text(
                    stringResource(
                        when {
                            vocals <= 0.005f -> R.string.meth_sing_level_none
                            vocals >= 0.995f -> R.string.meth_sing_level_full
                            else -> R.string.meth_sing_level_some
                        },
                    ),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = onSurface,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    "${(vocals * 100).roundToInt()}%",
                    style = MaterialTheme.typography.labelLarge,
                    color = onSurface,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(onSurface.copy(alpha = 0.1f))
                        .padding(horizontal = 12.dp, vertical = 5.dp),
                )
            }
            Spacer(Modifier.height(14.dp))
            ThinSlider(
                value = fill,
                onValueChange = { SingMode.setVocals((it * 20).roundToInt() / 20f) },
                activeColor = onSurface,
                inactiveColor = onSurface.copy(alpha = 0.18f),
            )
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(stringResource(R.string.meth_sing_scale_none), style = MaterialTheme.typography.labelSmall, color = muted)
                Text(stringResource(R.string.meth_sing_duet), style = MaterialTheme.typography.labelSmall, color = muted)
                Text(stringResource(R.string.meth_sing_scale_full), style = MaterialTheme.typography.labelSmall, color = muted)
            }
        }

        // One tap levels.
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val picked = SingMode.presetOf(vocals)
            SingMode.Preset.entries.forEach { preset ->
                val on = preset == picked
                val bg by animateColorAsState(if (on) primary else card, label = "preset")
                Text(
                    stringResource(
                        when (preset) {
                            SingMode.Preset.KARAOKE -> R.string.meth_sing_karaoke
                            SingMode.Preset.DUET -> R.string.meth_sing_duet
                            SingMode.Preset.ORIGINAL -> R.string.meth_sing_original
                        },
                    ),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (on) MaterialTheme.colorScheme.onPrimary else onSurface,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .weight(1f)
                        .clip(CircleShape)
                        .background(bg)
                        .clickable { SingMode.setVocals(preset.vocals) }
                        .padding(vertical = 12.dp),
                )
            }
        }

        // The engine.
        Text(
            stringResource(R.string.meth_sing_engine),
            style = MaterialTheme.typography.labelLarge,
            color = muted,
            modifier = Modifier.fillMaxWidth().padding(start = 4.dp, top = 20.dp, bottom = 8.dp),
        )
        Row(
            Modifier.fillMaxWidth().clip(CircleShape).background(card).padding(4.dp),
        ) {
            VocalProcessor.Engine.entries.forEach { e ->
                val on = e == engine
                val bg by animateColorAsState(if (on) primary else Color.Transparent, label = "engine")
                Text(
                    stringResource(
                        when (e) {
                            VocalProcessor.Engine.CLASSIC -> R.string.meth_sing_classic
                            VocalProcessor.Engine.BAND -> R.string.meth_sing_band
                            VocalProcessor.Engine.SMART -> R.string.meth_sing_smart
                            VocalProcessor.Engine.AI -> R.string.meth_sing_ai
                        },
                    ),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (on) MaterialTheme.colorScheme.onPrimary else onSurface,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .weight(1f)
                        .clip(CircleShape)
                        .background(bg)
                        .clickable { SingMode.setEngine(e) }
                        .padding(vertical = 10.dp),
                )
            }
        }

        // What the engine does, and a tip.
        Spacer(Modifier.height(12.dp))
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(card).padding(16.dp),
        ) {
            Row(verticalAlignment = Alignment.Top) {
                Box(Modifier.size(30.dp).clip(CircleShape).background(primary.copy(alpha = 0.18f)), contentAlignment = Alignment.Center) {
                    Icon(SfIcons.GraphicEq, contentDescription = null, tint = primary, modifier = Modifier.size(16.dp))
                }
                Spacer(Modifier.width(12.dp))
                Text(
                    stringResource(
                        when (engine) {
                            VocalProcessor.Engine.CLASSIC -> R.string.meth_sing_classic_about
                            VocalProcessor.Engine.BAND -> R.string.meth_sing_band_about
                            VocalProcessor.Engine.SMART -> R.string.meth_sing_smart_about
                            VocalProcessor.Engine.AI -> R.string.meth_sing_ai_about
                        },
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = onSurface,
                )
            }
            if (engine == VocalProcessor.Engine.AI) AiSingStatus(vocals, primary, muted)
            Box(Modifier.fillMaxWidth().padding(vertical = 12.dp).height(0.5.dp).background(onSurface.copy(alpha = 0.1f)))
            Text(stringResource(R.string.meth_sing_tip), style = MaterialTheme.typography.bodySmall, color = muted)
        }

        // METH: the lyrics mic, off by default while Sing is in beta.
        val onLyrics by com.meth.music.data.settings.AppSettings.singOnLyrics.collectAsStateWithLifecycle()
        Spacer(Modifier.height(12.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(card)
                .clickable { com.meth.music.data.settings.AppSettings.setSingOnLyrics(!onLyrics) }
                .padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.meth_sing_on_lyrics), style = MaterialTheme.typography.bodyLarge, color = onSurface)
                Text(stringResource(R.string.meth_sing_on_lyrics_about), style = MaterialTheme.typography.bodySmall, color = muted)
            }
            Spacer(Modifier.width(12.dp))
            androidx.compose.material3.Switch(
                checked = onLyrics,
                onCheckedChange = { com.meth.music.data.settings.AppSettings.setSingOnLyrics(it) },
            )
        }
        Spacer(Modifier.height(18.dp))
        Text(
            stringResource(R.string.meth_sing_done),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onPrimary,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .clip(CircleShape)
                .background(primary)
                .clickable { SingMode.closeSheet() }
                .padding(vertical = 15.dp),
        )
    }
}

/** METH: where the AI engine is: its one-time download, or how much of this song it has heard. */
@Composable
private fun AiSingStatus(vocals: Float, primary: Color, muted: Color) {
    val state by com.meth.music.playback.AiSing.state.collectAsStateWithLifecycle()
    val model by com.meth.music.playback.smart.AutomixModels.vocalsState.collectAsStateWithLifecycle()
    val needsModel = model !is com.meth.music.playback.smart.AutomixModels.State.Ready &&
        model !is com.meth.music.playback.smart.AutomixModels.State.Downloading
    Spacer(Modifier.height(12.dp))
    if (needsModel) {
        Text(
            stringResource(R.string.meth_sing_ai_download),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onPrimary,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .clip(CircleShape)
                .background(primary)
                .clickable { com.meth.music.playback.AiSing.download() }
                .padding(vertical = 11.dp),
        )
        return
    }
    val line = when (val s = state) {
        is com.meth.music.playback.AiSing.State.Downloading -> stringResource(R.string.meth_sing_ai_downloading, (s.fraction * 100).toInt())
        is com.meth.music.playback.AiSing.State.Working -> stringResource(R.string.meth_sing_ai_working, (s.fraction * 100).toInt())
        com.meth.music.playback.AiSing.State.Ready -> stringResource(R.string.meth_sing_ai_ready)
        com.meth.music.playback.AiSing.State.Waiting -> stringResource(R.string.meth_sing_ai_waiting)
        else -> when (val m = model) {
            is com.meth.music.playback.smart.AutomixModels.State.Downloading -> stringResource(R.string.meth_sing_ai_downloading, (m.fraction * 100).toInt())
            else -> if (vocals >= 1f) stringResource(R.string.meth_sing_ai_idle) else null
        }
    } ?: return
    Text(line, style = MaterialTheme.typography.bodySmall, color = muted)
}
