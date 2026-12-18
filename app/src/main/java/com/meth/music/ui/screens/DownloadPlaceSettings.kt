package com.meth.music.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.meth.music.R
import com.meth.music.data.settings.AppSettings
import com.meth.music.download.DownloadMover
import com.meth.music.download.Downloads
import com.meth.music.ui.icons.SfIcons
import com.meth.music.ui.theme.methAccent
import com.meth.music.ui.theme.onAccent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * METH: "Save downloads to", Inside METH or the Music folder, as two tiles. It is the same
 * setting the old "Also save to the Music folder" switch was ([AppSettings.exportDownloads]);
 * under it, when older songs are in the other place, a card offers to move them (or Not now).
 */
@Composable
internal fun DownloadPlaceSetting(title: String) {
    val toPublic by AppSettings.exportDownloads.collectAsStateWithLifecycle()
    Column {
        SettingsRow(icon = SfIcons.Folder, title = title)
        TilePicker(
            options = listOf(
                TileOption(stringResource(R.string.meth_save_inside), SfIcons.Lock, stringResource(R.string.meth_save_inside_sub)),
                TileOption(stringResource(R.string.meth_save_music), SfIcons.Folder, stringResource(R.string.meth_save_music_sub)),
            ),
            selectedIndex = if (toPublic) 1 else 0,
            onSelect = { index ->
                val want = index == 1
                if (want != toPublic) {
                    AppSettings.setExportDownloads(want)
                    // Picking a place again offers the move again.
                    AppSettings.setDownloadMoveDismissed("")
                }
            },
            modifier = Modifier.padding(start = ROW_INSET, end = ROW_INSET, bottom = 14.dp),
        )
        DownloadMoveCard(toPublic)
    }
}

@Composable
private fun DownloadMoveCard(toPublic: Boolean) {
    val context = LocalContext.current
    val saved by Downloads.saved.collectAsStateWithLifecycle()
    val progress by DownloadMover.progress.collectAsStateWithLifecycle()
    val dismissed by AppSettings.downloadMoveDismissed.collectAsStateWithLifecycle()
    val place = if (toPublic) "public" else "private"
    // Reads the saved list of downloads only; no file is opened.
    val waiting by produceState(0, saved, toPublic, progress) {
        value = withContext(Dispatchers.Default) { DownloadMover.waiting(context).size }
    }
    val moving = progress
    if (moving == null && (waiting == 0 || dismissed == place)) return
    val accent = methAccent()
    Column(
        Modifier
            .fillMaxWidth()
            .padding(start = ROW_INSET, end = ROW_INSET, bottom = 14.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.onBackground.copy(alpha = 0.05f))
            .padding(14.dp),
    ) {
        if (moving != null) {
            Text(
                stringResource(R.string.meth_move_progress, moving.done, moving.total),
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Spacer(Modifier.height(8.dp))
            LinearProgressIndicator(
                progress = { if (moving.total == 0) 0f else moving.done / moving.total.toFloat() },
                color = accent,
                trackColor = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.1f),
                modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
            )
            Spacer(Modifier.height(8.dp))
            Text(
                stringResource(R.string.meth_move_progress_sub),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            return@Column
        }
        Text(
            stringResource(if (toPublic) R.string.meth_move_title_public else R.string.meth_move_title_private, waiting),
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            stringResource(if (toPublic) R.string.meth_move_sub_public else R.string.meth_move_sub_private),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(
                Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(50))
                    .background(MaterialTheme.colorScheme.onBackground.copy(alpha = 0.08f))
                    .clickable { AppSettings.setDownloadMoveDismissed(place) }
                    .padding(vertical = 11.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(stringResource(R.string.meth_move_not_now), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onBackground)
            }
            Box(
                Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(50))
                    .background(accent)
                    .clickable { DownloadMover.start(context) }
                    .padding(vertical = 11.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    stringResource(R.string.meth_move_button, waiting),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = onAccent(accent),
                )
            }
        }
    }
}

/**
 * METH: under "Download liked songs" while it is on and Spotify is added: whose likes,
 * Both, YouTube Music or Spotify ([AppSettings.downloadLikedFrom]).
 */
@Composable
internal fun LikedFromPicker() {
    val from by AppSettings.downloadLikedFrom.collectAsStateWithLifecycle()
    val keys = listOf("both", "youtube", "spotify")
    TilePicker(
        labels = listOf(stringResource(R.string.meth_liked_from_both), "YouTube Music", "Spotify"),
        selectedIndex = keys.indexOf(from).coerceAtLeast(0),
        onSelect = { AppSettings.setDownloadLikedFrom(keys[it]) },
        modifier = Modifier.padding(start = TEXT_INSET, end = ROW_INSET, bottom = 14.dp),
    )
}
