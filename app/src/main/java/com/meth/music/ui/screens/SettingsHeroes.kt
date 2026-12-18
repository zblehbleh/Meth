package com.meth.music.ui.screens

import android.content.Context
import android.os.StatFs
import android.text.format.Formatter
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.SingletonImageLoader
import com.meth.music.R
import com.meth.music.data.settings.AppSettings
import com.meth.music.download.Downloads
import com.meth.music.extension.ExtensionHost
import com.meth.music.playback.AudioCache
import com.meth.music.ui.icons.SfIcons
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/*
 * METH: the drawings Settings pages open with, and the new main page's cards (owner-approved
 * mock, 2026-11-28). Each drawing shows the page's settings as they are now, so changing a
 * switch below changes the drawing above it.
 */

/** The one line under each page's big title. */
internal val SettingsCategory.lead: Int
    get() = when (this) {
        SettingsCategory.SOUND -> R.string.meth_lead_sound
        SettingsCategory.PLAYBACK -> R.string.meth_lead_playback
        SettingsCategory.PLAYER -> R.string.meth_lead_player
        SettingsCategory.LYRICS -> R.string.meth_lead_lyrics
        SettingsCategory.SERVICES -> R.string.meth_lead_services
        SettingsCategory.STORAGE -> R.string.meth_lead_storage
        SettingsCategory.LOCAL_MUSIC -> R.string.meth_lead_local
        SettingsCategory.CONNECTED -> R.string.meth_lead_connected
        SettingsCategory.BACKUP -> R.string.meth_lead_backup
        SettingsCategory.LOOK -> R.string.meth_lead_look
        SettingsCategory.BETA -> R.string.meth_lead_beta
        SettingsCategory.LIBRARY -> R.string.meth_customise_library_lead
        SettingsCategory.NAV_BAR -> R.string.meth_navbar_lead
    }

/** The drawing a page opens with, or nothing for pages that have none. */
@Composable
internal fun SettingsPageHero(section: SettingsCategory) {
    when (section) {
        SettingsCategory.SOUND -> SoundHero()
        SettingsCategory.PLAYBACK -> PlaybackHero()
        SettingsCategory.PLAYER -> PlayerHero()
        SettingsCategory.LYRICS -> LyricsHero()
        SettingsCategory.SERVICES -> ServicesHero()
        SettingsCategory.STORAGE -> StorageOverview(rememberStorageUse())
        SettingsCategory.LOCAL_MUSIC -> LocalMusicHero()
        else -> return
    }
}

// ---- Sound ------------------------------------------------------------------

@Composable
private fun SoundHero() {
    val wifi by AppSettings.audioQualityWifi.collectAsStateWithLifecycle()
    val cellular by AppSettings.audioQualityCellular.collectAsStateWithLifecycle()
    val accent = MaterialTheme.colorScheme.primary
    val wave = rememberInfiniteTransition(label = "soundHero")
    val phase by wave.animateFloat(
        0f, 1f,
        infiniteRepeatable(tween(2400, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "soundPhase",
    )
    HeroCard {
        Column {
            Row(
                Modifier.fillMaxWidth().height(56.dp),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.Bottom,
            ) {
                // A loudness curve that sways: low and high ends down, the middle up.
                val shape = listOf(0.35f, 0.6f, 0.9f, 1f, 0.8f, 0.65f, 0.75f, 0.55f, 0.4f, 0.3f)
                shape.forEachIndexed { i, h ->
                    val sway = if (i % 2 == 0) phase else 1f - phase
                    val height = (h * (0.75f + 0.25f * sway)).coerceIn(0.15f, 1f)
                    Box(
                        Modifier
                            .weight(1f)
                            .fillMaxHeight(height)
                            .clip(RoundedCornerShape(4.dp))
                            .background(accent.copy(alpha = 0.35f + 0.6f * h)),
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(
                stringResource(R.string.meth_hero_sound, wifi.label, cellular.label),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

// ---- Playback ---------------------------------------------------------------

@Composable
private fun PlaybackHero() {
    val crossfade by AppSettings.crossfadeSeconds.collectAsStateWithLifecycle()
    val automix by AppSettings.smartFadeEnabled.collectAsStateWithLifecycle()
    val accent = MaterialTheme.colorScheme.primary
    val second = MaterialTheme.colorScheme.tertiary
    // How much of the bar the two songs share: none, the crossfade, or Automix's long blend.
    val overlap = when {
        automix -> 0.5f
        else -> (crossfade / 12f).coerceIn(0f, 0.45f)
    }
    HeroCard {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(40.dp).clip(RoundedCornerShape(10.dp)).background(accent.copy(alpha = 0.7f)))
                Spacer(Modifier.width(10.dp))
                Canvas(Modifier.weight(1f).height(14.dp)) {
                    val w = size.width
                    val h = size.height
                    val first = w * (0.5f + overlap / 2)
                    val start = w * (0.5f - overlap / 2)
                    drawRoundRect(accent, Offset(0f, 0f), Size(first, h), cornerRadius = androidx.compose.ui.geometry.CornerRadius(h / 2))
                    drawRoundRect(second.copy(alpha = 0.85f), Offset(start, 0f), Size(w - start, h), cornerRadius = androidx.compose.ui.geometry.CornerRadius(h / 2))
                }
                Spacer(Modifier.width(10.dp))
                Box(Modifier.size(40.dp).clip(RoundedCornerShape(10.dp)).background(second.copy(alpha = 0.7f)))
            }
            Spacer(Modifier.height(10.dp))
            Text(
                when {
                    automix -> stringResource(R.string.meth_hero_playback_automix)
                    crossfade > 0 -> stringResource(R.string.meth_hero_playback_fade, crossfade)
                    else -> stringResource(R.string.meth_hero_playback_none)
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

// ---- Player screen ----------------------------------------------------------

@Composable
private fun PlayerHero() {
    val canvasOff by AppSettings.disableSpotifyCanvas.collectAsStateWithLifecycle()
    val moving by AppSettings.animatedCanvas.collectAsStateWithLifecycle()
    val noLyricsLine by AppSettings.hideLyricsPreview.collectAsStateWithLifecycle()
    val noVolume by AppSettings.hideVolumeBar.collectAsStateWithLifecycle()
    val accent = MaterialTheme.colorScheme.primary
    val dim = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.14f)
    HeroCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            // A tiny player: cover, title lines, progress, the lyrics line and the volume bar.
            Column(
                Modifier
                    .width(112.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.background)
                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp))
                    .padding(8.dp),
            ) {
                val coverLit = !canvasOff || moving
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(80.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(accent.copy(alpha = 0.45f))
                        .then(if (coverLit) Modifier.border(2.dp, accent, RoundedCornerShape(10.dp)) else Modifier),
                    contentAlignment = Alignment.BottomStart,
                ) {
                    if (coverLit) {
                        Icon(SfIcons.MotionPhotosOn, null, tint = Color.White, modifier = Modifier.padding(5.dp).size(14.dp))
                    }
                }
                Spacer(Modifier.height(7.dp))
                Box(Modifier.fillMaxWidth(0.7f).height(5.dp).clip(CircleShape).background(dim.copy(alpha = 0.5f)))
                Spacer(Modifier.height(3.dp))
                Box(Modifier.fillMaxWidth(0.45f).height(4.dp).clip(CircleShape).background(dim))
                Spacer(Modifier.height(7.dp))
                Box(Modifier.fillMaxWidth().height(3.dp).clip(CircleShape).background(dim)) {
                    Box(Modifier.fillMaxWidth(0.4f).fillMaxHeight().background(accent))
                }
                Spacer(Modifier.height(6.dp))
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(12.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(if (noLyricsLine) Color.Transparent else accent.copy(alpha = 0.25f)),
                )
                Spacer(Modifier.height(5.dp))
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .clip(CircleShape)
                        .background(if (noVolume) Color.Transparent else accent.copy(alpha = 0.6f)),
                )
            }
            Spacer(Modifier.width(14.dp))
            Text(
                stringResource(R.string.meth_hero_player),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

// ---- Lyrics -----------------------------------------------------------------

@Composable
private fun LyricsHero() {
    val translate by AppSettings.translationLanguage.collectAsStateWithLifecycle()
    val synced by AppSettings.syncedLyrics.collectAsStateWithLifecycle()
    val quiet = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
    HeroCard {
        Column {
            Text(stringResource(R.string.meth_hero_lyric_1), style = MaterialTheme.typography.bodyLarge, color = quiet)
            Text(
                stringResource(R.string.meth_hero_lyric_2),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                color = if (synced) MaterialTheme.colorScheme.onBackground else quiet,
            )
            if (translate.isNotBlank()) {
                Text(
                    stringResource(R.string.meth_hero_lyric_2_translated),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            Text(stringResource(R.string.meth_hero_lyric_3), style = MaterialTheme.typography.bodyLarge, color = quiet)
        }
    }
}

// ---- YouTube and Spotify ----------------------------------------------------

/** YouTube Music's mark: a red disc, a ring and the play triangle. */
@Composable
internal fun YouTubeMusicMark(size: Dp = 22.dp) {
    Canvas(Modifier.size(size)) {
        val r = this.size.minDimension / 2
        drawCircle(Color(0xFFFF0000))
        drawCircle(Color.White, radius = r * 0.6f, style = Stroke(width = r * 0.1f))
        val p = Path().apply {
            moveTo(center.x - r * 0.2f, center.y - r * 0.3f)
            lineTo(center.x + r * 0.32f, center.y)
            lineTo(center.x - r * 0.2f, center.y + r * 0.3f)
            close()
        }
        drawPath(p, Color.White)
    }
}

/** Spotify's mark: a green disc with three arcs. */
@Composable
internal fun SpotifyMark(size: Dp = 22.dp) {
    Canvas(Modifier.size(size)) {
        val r = this.size.minDimension / 2
        drawCircle(Color(0xFF1ED760))
        val ink = Color(0xFF121212)
        listOf(Triple(-0.28f, 1.0f, 0.13f), Triple(0.02f, 0.82f, 0.11f), Triple(0.3f, 0.64f, 0.09f)).forEach { (dy, wide, stroke) ->
            val w = r * wide * 1.3f
            val y = center.y + r * dy
            val p = Path().apply {
                moveTo(center.x - w / 2, y)
                quadraticTo(center.x, y - r * 0.28f, center.x + w / 2, y + r * 0.06f)
            }
            drawPath(p, ink, style = Stroke(width = r * stroke * 1.6f, cap = StrokeCap.Round))
        }
    }
}

/** Both marks, overlapped, for "Both". */
@Composable
internal fun BothMarks(size: Dp = 22.dp) {
    Box {
        YouTubeMusicMark(size)
        Box(Modifier.offset(x = size * 0.62f).clip(CircleShape).border(2.dp, cardColor(), CircleShape)) { SpotifyMark(size) }
    }
    Spacer(Modifier.width(size * 0.62f))
}

@Composable
private fun ServicesHero() {
    HeroCard {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Row { BothMarks(48.dp) }
            Spacer(Modifier.height(10.dp))
            Text(
                stringResource(R.string.meth_hero_services),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
                stringResource(R.string.meth_hero_services_sub),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

// ---- Storage ----------------------------------------------------------------

/** What METH keeps on the phone, read off the disk. */
internal class StorageUse(val downloads: Long, val songs: Long, val pictures: Long, val free: Long) {
    val total get() = downloads + songs + pictures
}

@Composable
internal fun rememberStorageUse(): StorageUse? {
    val context = LocalContext.current
    val cacheChanges by AudioCache.contentsChanged.collectAsStateWithLifecycle()
    val saved by Downloads.saved.collectAsStateWithLifecycle()
    val use by produceState<StorageUse?>(null, cacheChanges, saved.size) {
        value = withContext(Dispatchers.IO) { readStorageUse(context) }
    }
    return use
}

private suspend fun readStorageUse(context: Context): StorageUse = StorageUse(
    downloads = runCatching { Downloads.usedBytes(context) }.getOrDefault(0L),
    songs = runCatching { AudioCache.usedBytes() }.getOrDefault(0L),
    pictures = runCatching { SingletonImageLoader.get(context).diskCache?.size ?: 0L }.getOrDefault(0L),
    free = runCatching { StatFs(context.filesDir.path).availableBytes }.getOrDefault(0L),
)

@Composable
private fun storageColors() = listOf(
    MaterialTheme.colorScheme.primary,
    Color(0xFF5DCAA5),
    Color(0xFFEF9F27),
)

/** The coloured bar: downloads, song cache and pictures, each as wide as the room it takes. */
@Composable
internal fun StorageBar(use: StorageUse?, height: Dp, modifier: Modifier = Modifier) {
    val colors = storageColors()
    val parts = listOf(use?.downloads ?: 0L, use?.songs ?: 0L, use?.pictures ?: 0L)
    // The bar is measured against METH's use plus the free room, with a floor so a tiny
    // cache still shows as a sliver.
    val whole = ((use?.total ?: 0L) + (use?.free ?: 0L)).coerceAtLeast(1L).toFloat()
    Row(
        modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(height / 2))
            .background(MaterialTheme.colorScheme.onBackground.copy(alpha = 0.10f)),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        parts.forEachIndexed { i, bytes ->
            if (bytes > 0) {
                val share = (bytes / whole).coerceAtLeast(0.02f)
                Box(Modifier.fillMaxHeight().weight(share).background(colors[i]))
            }
        }
        val used = parts.sumOf { (it / whole).toDouble().coerceAtLeast(if (it > 0) 0.02 else 0.0) }.toFloat()
        if (used < 1f) Spacer(Modifier.weight(1f - used))
    }
}

@Composable
private fun StorageOverview(use: StorageUse?) {
    val context = LocalContext.current
    fun size(bytes: Long) = Formatter.formatShortFileSize(context, bytes)
    val colors = storageColors()
    HeroCard {
        Column {
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    use?.let { size(it.total) } ?: "…",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.weight(1f),
                )
                if (use != null) {
                    Text(
                        stringResource(R.string.meth_storage_free, size(use.free)),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            StorageBar(use, 14.dp)
            Spacer(Modifier.height(12.dp))
            val names = listOf(R.string.downloads, R.string.meth_storage_song_cache, R.string.meth_storage_pictures)
            val sizes = listOf(use?.downloads, use?.songs, use?.pictures)
            names.forEachIndexed { i, name ->
                Row(Modifier.padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(10.dp).clip(CircleShape).background(colors[i]))
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(name), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onBackground, modifier = Modifier.weight(1f))
                    Text(sizes[i]?.let { size(it) } ?: "…", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

// ---- Music on this phone ----------------------------------------------------

@Composable
private fun LocalMusicHero() {
    val folder by AppSettings.localMusicFolderUri.collectAsStateWithLifecycle()
    val accent = MaterialTheme.colorScheme.primary
    HeroCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(width = 70.dp, height = 58.dp)) {
                Box(Modifier.offset(x = 0.dp, y = 8.dp).rotate(-8f).size(44.dp).clip(RoundedCornerShape(10.dp)).background(accent.copy(alpha = 0.3f)))
                Box(Modifier.offset(x = 13.dp, y = 3.dp).rotate(4f).size(44.dp).clip(RoundedCornerShape(10.dp)).background(accent.copy(alpha = 0.55f)))
                Box(
                    Modifier.offset(x = 26.dp, y = 10.dp).size(42.dp).clip(RoundedCornerShape(10.dp)).background(accent),
                    contentAlignment = Alignment.Center,
                ) { Icon(SfIcons.LibraryMusic, null, tint = Color.White, modifier = Modifier.size(20.dp)) }
            }
            Spacer(Modifier.width(14.dp))
            Column {
                Text(
                    com.meth.music.data.LocalMediaRepository.selectedFolderLabel(folder) ?: stringResource(R.string.all_audio_folders),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    stringResource(R.string.meth_hero_local),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

// ---- Main page --------------------------------------------------------------

/** Who you are signed in as, as a big card at the top of Settings. */
@Composable
internal fun MainAccountCard(
    avatar: (@Composable () -> Unit)?,
    initial: String,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    Spacer(Modifier.height(10.dp))
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = GROUP_INSET)
            .clip(CardShape)
            .background(cardColor())
            .clickable(onClick = onClick)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(52.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
            contentAlignment = Alignment.Center,
        ) {
            if (avatar != null) avatar() else Text(initial, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onBackground)
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Chevron()
    }
}

/** Extensions, straight under the account: the most important setting, lit in the accent. */
@Composable
internal fun ExtensionsCard(onClick: () -> Unit) {
    val extensions by ExtensionHost.extensions.collectAsStateWithLifecycle()
    val accent = MaterialTheme.colorScheme.primary
    Spacer(Modifier.height(10.dp))
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = GROUP_INSET)
            .clip(CardShape)
            .background(accent.copy(alpha = 0.14f))
            .border(1.dp, accent.copy(alpha = 0.45f), CardShape)
            .clickable(onClick = onClick)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconWell(SfIcons.Puzzle, tint = MaterialTheme.colorScheme.onPrimary, background = accent)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.kilex_extensions), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground)
            Text(
                if (extensions.isEmpty()) {
                    stringResource(R.string.meth_ext_card_none)
                } else {
                    extensions.joinToString(" · ") { "${it.name} ${it.info.version}" }
                },
                style = MaterialTheme.typography.bodyMedium,
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (extensions.isNotEmpty()) {
            Text(
                stringResource(R.string.meth_ext_card_on, extensions.count { it.connected }),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.width(4.dp))
        }
        Chevron()
    }
}

/** The four Listening pages as big tiles, each saying what is set now. */
@Composable
internal fun SettingsHomeTiles(title: String, rows: List<SettingsHomeRow>) {
    Spacer(Modifier.height(18.dp))
    Text(
        title,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = GROUP_INSET + 6.dp, bottom = 8.dp),
    )
    Column(Modifier.padding(horizontal = GROUP_INSET), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        rows.chunked(2).forEach { pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                pair.forEach { row ->
                    Column(
                        Modifier
                            .weight(1f)
                            .clip(CardShape)
                            .background(cardColor())
                            .clickable(onClick = row.onClick)
                            .padding(14.dp),
                    ) {
                        // METH: every square the same size: same icon slot, two lines kept for the words.
                        Box(Modifier.height(TILE_ICON_SLOT), contentAlignment = Alignment.CenterStart) { IconWell(row.icon) }
                        Spacer(Modifier.height(16.dp))
                        Text(row.title, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onBackground, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            row.subtitle.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            minLines = 2,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

// ---- Tile drawings ----------------------------------------------------------

/** A tiny phone in the theme's colours: light, dark, or half of each for System. */
@Composable
internal fun ThemeArt(mode: com.meth.music.data.settings.ThemeMode) {
    val light = Color(0xFFECECF1)
    val dark = Color(0xFF0E0E12)
    val accent = MaterialTheme.colorScheme.primary
    Box(
        Modifier
            .size(width = 40.dp, height = 56.dp)
            .clip(RoundedCornerShape(9.dp))
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(9.dp)),
    ) {
        Row(Modifier.fillMaxWidth().fillMaxHeight()) {
            when (mode) {
                com.meth.music.data.settings.ThemeMode.SYSTEM -> {
                    Box(Modifier.weight(1f).fillMaxHeight().background(light))
                    Box(Modifier.weight(1f).fillMaxHeight().background(dark))
                }
                com.meth.music.data.settings.ThemeMode.LIGHT -> Box(Modifier.fillMaxWidth().fillMaxHeight().background(light))
                com.meth.music.data.settings.ThemeMode.DARK -> Box(Modifier.fillMaxWidth().fillMaxHeight().background(dark))
            }
        }
        Column(Modifier.padding(6.dp)) {
            Box(Modifier.fillMaxWidth().height(16.dp).clip(RoundedCornerShape(4.dp)).background(accent.copy(alpha = 0.7f)))
            Spacer(Modifier.height(4.dp))
            Box(Modifier.fillMaxWidth(0.7f).height(4.dp).clip(CircleShape).background(Color.Gray.copy(alpha = 0.6f)))
        }
    }
}

/** How each player background looks, in a thumbnail. */
@Composable
internal fun PlayerThemeArt(theme: com.meth.music.data.settings.PlayerTheme) {
    // METH: a tiny Now Playing screen: the style's own background, a cover, two lines for the
    // song, a progress bar and the three buttons, so each tile shows what you will get.
    val coverA = Color(0xFFFF6B6B)
    val coverB = Color(0xFF7C3AED)
    androidx.compose.foundation.Canvas(
        Modifier.size(width = 44.dp, height = 64.dp).clip(RoundedCornerShape(9.dp)),
    ) {
        val w = size.width
        val h = size.height
        drawRect(Color(0xFF0E0E12))
        when (theme) {
            // The cover's colours flowing down from the top.
            com.meth.music.data.settings.PlayerTheme.DEFAULT -> drawRect(
                androidx.compose.ui.graphics.Brush.verticalGradient(
                    listOf(coverA.copy(alpha = 0.9f), coverB.copy(alpha = 0.55f), Color(0xFF0E0E12)),
                ),
            )
            // Soft moving blobs of the cover's colours.
            com.meth.music.data.settings.PlayerTheme.LEGACY -> {
                drawCircle(coverA.copy(alpha = 0.75f), radius = w * 0.5f, center = androidx.compose.ui.geometry.Offset(w * 0.15f, h * 0.18f))
                drawCircle(coverB.copy(alpha = 0.75f), radius = w * 0.48f, center = androidx.compose.ui.geometry.Offset(w * 0.95f, h * 0.45f))
                drawCircle(Color(0xFFF59E0B).copy(alpha = 0.55f), radius = w * 0.42f, center = androidx.compose.ui.geometry.Offset(w * 0.2f, h * 0.85f))
            }
            // One calm wash of the cover, blurred.
            com.meth.music.data.settings.PlayerTheme.SIMPLE -> drawRect(
                androidx.compose.ui.graphics.Brush.radialGradient(
                    listOf(coverA.copy(alpha = 0.55f), coverB.copy(alpha = 0.35f)),
                    center = androidx.compose.ui.geometry.Offset(w / 2, h * 0.35f),
                    radius = h * 0.8f,
                ),
            )
        }
        val pad = w * 0.16f
        val cover = w - pad * 2
        // Cover.
        drawRoundRect(
            androidx.compose.ui.graphics.Brush.linearGradient(
                listOf(coverA, coverB),
                start = androidx.compose.ui.geometry.Offset(pad, pad),
                end = androidx.compose.ui.geometry.Offset(pad + cover, pad + cover),
            ),
            topLeft = androidx.compose.ui.geometry.Offset(pad, pad),
            size = androidx.compose.ui.geometry.Size(cover, cover),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(3.dp.toPx()),
        )
        val line = 2.dp.toPx()
        var y = pad + cover + 4.dp.toPx()
        // Title and artist.
        drawRoundRect(Color.White.copy(alpha = 0.9f), androidx.compose.ui.geometry.Offset(pad, y), androidx.compose.ui.geometry.Size(cover * 0.7f, line), androidx.compose.ui.geometry.CornerRadius(line))
        y += line + 2.dp.toPx()
        drawRoundRect(Color.White.copy(alpha = 0.45f), androidx.compose.ui.geometry.Offset(pad, y), androidx.compose.ui.geometry.Size(cover * 0.45f, line), androidx.compose.ui.geometry.CornerRadius(line))
        // Progress bar.
        y += line + 4.dp.toPx()
        drawRoundRect(Color.White.copy(alpha = 0.25f), androidx.compose.ui.geometry.Offset(pad, y), androidx.compose.ui.geometry.Size(cover, 1.5.dp.toPx()), androidx.compose.ui.geometry.CornerRadius(line))
        drawRoundRect(Color.White, androidx.compose.ui.geometry.Offset(pad, y), androidx.compose.ui.geometry.Size(cover * 0.4f, 1.5.dp.toPx()), androidx.compose.ui.geometry.CornerRadius(line))
        // Back, play, next.
        val cy = (y + h) / 2 + 1.dp.toPx()
        drawCircle(Color.White.copy(alpha = 0.6f), radius = 1.6.dp.toPx(), center = androidx.compose.ui.geometry.Offset(w * 0.28f, cy))
        drawCircle(Color.White, radius = 3.6.dp.toPx(), center = androidx.compose.ui.geometry.Offset(w / 2, cy))
        drawCircle(Color.White.copy(alpha = 0.6f), radius = 1.6.dp.toPx(), center = androidx.compose.ui.geometry.Offset(w * 0.72f, cy))
    }
}

/** "Aa" in each font's own cut. */
@Composable
internal fun FontArt(font: com.meth.music.data.settings.AppFont) {
    Text(
        "Aa",
        style = MaterialTheme.typography.headlineSmall,
        fontWeight = if (font == com.meth.music.data.settings.AppFont.DEFAULT) FontWeight.Normal else FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onBackground,
    )
}

/** METH: a tiny Home page with the METH DJ card lit where it would sit (0 top, 1 after row 1, 2 bottom). */
@Composable
internal fun DjPlaceArt(place: Int) {
    val accent = MaterialTheme.colorScheme.primary
    val row = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.22f)
    Column(
        Modifier
            .size(width = 40.dp, height = 56.dp)
            .clip(RoundedCornerShape(9.dp))
            .background(MaterialTheme.colorScheme.onBackground.copy(alpha = 0.06f))
            .padding(5.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        repeat(4) { slot ->
            val isCard = when (place) {
                0 -> slot == 0
                1 -> slot == 1
                else -> slot == 3
            }
            Box(
                Modifier
                    .fillMaxWidth(if (isCard) 1f else 0.8f)
                    .height(if (isCard) 13.dp else 7.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(if (isCard) accent else row),
            )
        }
    }
}

/** METH: a service's own logo (or both overlapped) for the Home source tiles. */
@Composable
internal fun HomeSourceArt(source: com.meth.music.data.settings.HomeSource, extensionName: String?) {
    when (source) {
        com.meth.music.data.settings.HomeSource.YOUTUBE_MUSIC ->
            com.meth.music.ui.components.SourceMark(com.meth.music.data.model.Provider.YOUTUBE_MUSIC, size = 30.dp)
        com.meth.music.data.settings.HomeSource.EXTENSIONS ->
            com.meth.music.ui.components.SourceMark(com.meth.music.data.model.Provider.EXTENSION, extensionName, size = 30.dp)
        com.meth.music.data.settings.HomeSource.BOTH -> Box(Modifier.width(48.dp)) {
            com.meth.music.ui.components.SourceMark(com.meth.music.data.model.Provider.YOUTUBE_MUSIC, size = 30.dp)
            Box(
                Modifier
                    .padding(start = 18.dp)
                    .clip(CircleShape)
                    .border(2.dp, MaterialTheme.colorScheme.surfaceVariant, CircleShape),
            ) { com.meth.music.ui.components.SourceMark(com.meth.music.data.model.Provider.EXTENSION, extensionName, size = 30.dp) }
        }
    }
}

/** METH: the Spotify card's head on the Accounts page: logo, name, connected dot, what it gives. */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
internal fun SpotifyProfileHead(connected: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Column(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            com.meth.music.ui.components.SourceMark(com.meth.music.data.model.Provider.EXTENSION, "Spotify", size = 46.dp)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.spotify), style = MaterialTheme.typography.titleLarge, color = colors.onBackground)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(if (connected) Color(0xFF1ED760) else colors.onSurfaceVariant.copy(alpha = 0.5f)),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        stringResource(if (connected) R.string.connected else R.string.tap_to_connect),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant,
                    )
                }
            }
            Icon(SfIcons.ChevronRight, contentDescription = null, tint = colors.onSurfaceVariant, modifier = Modifier.size(16.dp))
        }
        if (connected) {
            Spacer(Modifier.height(12.dp))
            androidx.compose.foundation.layout.FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                listOf(
                    R.string.meth_sp_gives_library,
                    R.string.meth_sp_gives_extension,
                    R.string.meth_sp_gives_canvas,
                    R.string.meth_sp_gives_listens,
                ).forEach { label ->
                    Text(
                        stringResource(label),
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.onBackground,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(wellColor())
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                    )
                }
            }
        }
    }
}

/**
 * METH: the accent colour, as a grid of circles. The picked one has a ring; "Song" is a
 * rainbow circle (it takes the playing cover's colour), "White" is the app's old plain look.
 */
@Composable
internal fun AccentPicker() {
    val key by AppSettings.accentColor.collectAsStateWithLifecycle()
    val picked = com.meth.music.ui.theme.AccentChoice.of(key)
    val haptics = androidx.compose.ui.platform.LocalHapticFeedback.current
    val ring = MaterialTheme.colorScheme.onBackground
    val choices = com.meth.music.ui.theme.AccentChoice.entries
    Column(Modifier.fillMaxWidth().padding(start = ROW_INSET, end = ROW_INSET, bottom = 14.dp)) {
        choices.chunked(4).forEach { row ->
            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                row.forEach { choice ->
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable {
                                haptics.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                                AppSettings.setAccentColor(choice.key)
                            }
                            .padding(vertical = 6.dp),
                    ) {
                        val on = choice == picked
                        Box(
                            Modifier
                                .size(40.dp)
                                .border(2.dp, if (on) ring else Color.Transparent, CircleShape)
                                .padding(5.dp)
                                .clip(CircleShape)
                                .background(
                                    when (choice) {
                                        com.meth.music.ui.theme.AccentChoice.WHITE -> androidx.compose.ui.graphics.SolidColor(MaterialTheme.colorScheme.onBackground)
                                        com.meth.music.ui.theme.AccentChoice.SONG -> androidx.compose.ui.graphics.Brush.sweepGradient(
                                            listOf(Color(0xFFFF5A5F), Color(0xFFF59E0B), Color(0xFF1ED760), Color(0xFF3B82F6), Color(0xFFA78BFA), Color(0xFFFF5A5F)),
                                        )
                                        else -> androidx.compose.ui.graphics.SolidColor(choice.color!!)
                                    },
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (on) {
                                Icon(
                                    SfIcons.Check,
                                    contentDescription = null,
                                    tint = if (choice == com.meth.music.ui.theme.AccentChoice.WHITE) MaterialTheme.colorScheme.background else Color.White,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            stringResource(
                                when (choice) {
                                    com.meth.music.ui.theme.AccentChoice.BLUE -> R.string.meth_accent_blue
                                    com.meth.music.ui.theme.AccentChoice.GREEN -> R.string.meth_accent_green
                                    com.meth.music.ui.theme.AccentChoice.PURPLE -> R.string.meth_accent_purple
                                    com.meth.music.ui.theme.AccentChoice.RED -> R.string.meth_accent_red
                                    com.meth.music.ui.theme.AccentChoice.AMBER -> R.string.meth_accent_amber
                                    com.meth.music.ui.theme.AccentChoice.PINK -> R.string.meth_accent_pink
                                    com.meth.music.ui.theme.AccentChoice.WHITE -> R.string.meth_accent_white
                                    com.meth.music.ui.theme.AccentChoice.SONG -> R.string.meth_accent_song
                                },
                            ),
                            style = MaterialTheme.typography.labelMedium,
                            color = if (on) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

/** METH: a small accent label over a part of the main Settings page. */
@Composable
internal fun MainPageLabel(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = GROUP_INSET + 6.dp, top = 10.dp, bottom = 8.dp),
    )
}

/**
 * METH: "Who does what" and "Sources" as two cards right under Extensions: the settings people
 * need most were too far down. They open the same pages as their rows lower on the page.
 */
/** METH: height of the icon line on the main page squares. */
private val TILE_ICON_SLOT = 40.dp

@Composable
internal fun ServicesShortcuts(onServices: () -> Unit, onSources: () -> Unit) {
    val sources by AppSettings.sourceSettings.collectAsStateWithLifecycle()
    Spacer(Modifier.height(10.dp))
    Row(
        Modifier.fillMaxWidth().padding(horizontal = GROUP_INSET),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        ShortcutCard(
            icon = { BothMarks(26.dp) },
            title = stringResource(R.string.meth_short_who),
            subtitle = stringResource(
                R.string.meth_short_who_sub,
                stringResource(
                    when (sources.home) {
                        com.meth.music.data.settings.HomeSource.YOUTUBE_MUSIC -> R.string.kilex_service_youtube
                        com.meth.music.data.settings.HomeSource.EXTENSIONS -> R.string.spotify
                        com.meth.music.data.settings.HomeSource.BOTH -> R.string.kilex_service_both
                    },
                ),
            ),
            onClick = onServices,
            modifier = Modifier.weight(1f),
        )
        ShortcutCard(
            icon = { IconWell(SfIcons.Waveform) },
            title = stringResource(R.string.meth_short_sources),
            subtitle = stringResource(R.string.meth_short_sources_sub),
            onClick = onSources,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun ShortcutCard(
    icon: @Composable () -> Unit,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier
            .clip(CardShape)
            .background(cardColor())
            .clickable(onClick = onClick)
            .padding(14.dp),
    ) {
        // METH: the same slots and type as the Listening squares, so every square matches.
        Box(Modifier.height(TILE_ICON_SLOT), contentAlignment = Alignment.CenterStart) { icon() }
        Spacer(Modifier.height(16.dp))
        Text(title, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onBackground, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(
            subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            minLines = 2,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
