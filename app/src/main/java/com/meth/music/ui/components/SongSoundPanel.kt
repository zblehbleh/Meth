package com.meth.music.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.meth.music.R
import com.meth.music.playback.SongSound
import com.meth.music.ui.player.ThinSlider
import java.util.Locale
import kotlin.math.roundToInt

/** METH: the value on the menu's "Speed & pitch" row: a preset's name, or the numbers. */
@Composable
internal fun soundValue(sound: SongSound.Sound): String? {
    presetOf(sound)?.let { return if (it == SongSound.Preset.NORMAL) null else stringResource(it.label()) }
    return listOfNotNull(
        speedText(sound.speed),
        semitoneText(sound.semitones).takeIf { !sound.linked && sound.semitones.roundToInt() != 0 },
        "${(sound.reverb * 100).roundToInt()}% reverb".takeIf { sound.reverb > 0f },
    ).joinToString(" · ")
}

private fun presetOf(sound: SongSound.Sound) = SongSound.Preset.entries.firstOrNull { it.sound == sound }

private fun SongSound.Preset.label() = when (this) {
    SongSound.Preset.NORMAL -> R.string.meth_sound_normal
    SongSound.Preset.SLOWED_REVERB -> R.string.meth_sound_slowed_reverb
    SongSound.Preset.SPED_UP -> R.string.meth_sound_sped_up
    SongSound.Preset.NIGHTCORE -> R.string.meth_sound_nightcore
}

private fun speedText(speed: Float) = String.format(Locale.ROOT, "%.2fx", speed).replace(".00x", "x")
private fun semitoneText(semitones: Float): String {
    val n = semitones.roundToInt()
    return if (n > 0) "+$n st" else "$n st"
}

/**
 * METH: Speed & pitch, as a sheet from the bottom (the player menu's row opens it through
 * [SongSound.openSheet]). Presets first, then the dials on the player's own thin slider, then
 * the two switches. Reset puts the song back to normal. Changes are heard as they are made.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SongSoundSheetHost() {
    SingSheetHost()
    val open by SongSound.sheetOpen.collectAsStateWithLifecycle()
    if (!open) return
    com.meth.music.ui.components.MethModalSheet(
        onDismissRequest = { SongSound.closeSheet() },
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        SongSoundSheet()
    }
}

@Composable
private fun SongSoundSheet() {
    val sound by SongSound.current.collectAsStateWithLifecycle()
    val kept by SongSound.kept.collectAsStateWithLifecycle()
    val onSurface = MaterialTheme.colorScheme.onSurface
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val primary = MaterialTheme.colorScheme.primary
    val normal = presetOf(sound) == SongSound.Preset.NORMAL

    Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(bottom = 16.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().padding(start = 22.dp, end = 12.dp),
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    stringResource(R.string.meth_sound_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = onSurface,
                )
                Text(stringResource(R.string.meth_sound_subtitle), style = MaterialTheme.typography.bodyMedium, color = muted)
            }
            Text(
                stringResource(R.string.meth_sound_reset),
                style = MaterialTheme.typography.titleSmall,
                color = if (normal) muted else primary,
                modifier = Modifier
                    .alpha(if (normal) 0.5f else 1f)
                    .clip(CircleShape)
                    .clickable(enabled = !normal) { SongSound.set(SongSound.Preset.NORMAL.sound) }
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            )
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 16.dp),
        ) {
            val picked = presetOf(sound)
            SongSound.Preset.entries.forEach { preset ->
                val on = preset == picked
                val fill by animateColorAsState(if (on) primary else MaterialTheme.colorScheme.surfaceVariant, label = "chip")
                Text(
                    stringResource(preset.label()),
                    style = MaterialTheme.typography.labelLarge,
                    color = if (on) MaterialTheme.colorScheme.onPrimary else onSurface,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(fill)
                        .clickable { SongSound.set(preset.sound) }
                        .padding(horizontal = 16.dp, vertical = 9.dp),
                )
            }
        }

        Dial(
            label = stringResource(R.string.meth_sound_speed),
            value = speedText(sound.speed),
            position = sound.speed,
            min = SongSound.MIN_SPEED,
            max = 1.5f,
            onChange = { SongSound.set(sound.copy(speed = (it * 20).roundToInt() / 20f)) },
        )
        Dial(
            label = stringResource(R.string.meth_sound_pitch),
            value = semitoneText(sound.semitones),
            position = sound.semitones,
            min = -6f,
            max = 6f,
            enabled = !sound.linked,
            onChange = { SongSound.set(sound.copy(pitch = SongSound.Sound.pitchOf(it.roundToInt().toFloat()))) },
        )
        Dial(
            label = stringResource(R.string.meth_sound_reverb),
            value = "${(sound.reverb * 100).roundToInt()}%",
            position = sound.reverb,
            min = 0f,
            max = 1f,
            onChange = { SongSound.set(sound.copy(reverb = (it * 20).roundToInt() / 20f)) },
        )

        Spacer(Modifier.height(8.dp))
        SwitchLine(
            title = stringResource(R.string.meth_sound_linked),
            detail = stringResource(R.string.meth_sound_linked_detail),
            checked = sound.linked,
            onChange = { SongSound.set(sound.copy(linked = it, pitch = if (it) sound.speed else 1f)) },
        )
        SwitchLine(
            title = stringResource(R.string.meth_sound_keep),
            detail = stringResource(R.string.meth_sound_keep_detail),
            checked = kept,
            onChange = { SongSound.keep(it) },
        )
    }
}

/** A label and value over the player's thin slider. [position] runs [min]..[max]. */
@Composable
private fun Dial(
    label: String,
    value: String,
    position: Float,
    min: Float,
    max: Float,
    onChange: (Float) -> Unit,
    enabled: Boolean = true,
) {
    val onSurface = MaterialTheme.colorScheme.onSurface
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Column(
        Modifier
            .fillMaxWidth()
            .alpha(if (enabled) 1f else 0.45f)
            .padding(horizontal = 22.dp, vertical = 8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium, color = onSurface, modifier = Modifier.weight(1f))
            Text(value, style = MaterialTheme.typography.bodyMedium, color = muted)
        }
        Spacer(Modifier.height(10.dp))
        ThinSlider(
            value = ((position - min) / (max - min)).coerceIn(0f, 1f),
            onValueChange = { if (enabled) onChange(min + it * (max - min)) },
            activeColor = onSurface,
            inactiveColor = onSurface.copy(alpha = 0.18f),
        )
    }
}

@Composable
private fun SwitchLine(title: String, detail: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().clickable { onChange(!checked) }.padding(horizontal = 22.dp, vertical = 10.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
            Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(12.dp))
        IosSwitch(checked = checked, onCheckedChange = onChange)
    }
}

