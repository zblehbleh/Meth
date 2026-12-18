package com.meth.music.ui.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.meth.music.R
import com.meth.music.data.settings.AppSettings
import com.meth.music.data.settings.HomeSource
import com.meth.music.ui.components.IosSwitch
import com.meth.music.ui.icons.SfIcons

/**
 * METH: Customise Library, next to Customise Home. Three questions: which chip the Library opens
 * on, which service it opens with, and what the main list shows (artists, the Downloads and
 * Local music rows, the song cache). Saved the moment it's changed, like Customise Home.
 *
 * The song cache switch is the same setting as Storage's "Show cache folder", so the two agree.
 */
@Composable
internal fun CustomiseLibraryContent() {
    val startKind by AppSettings.libraryStartKind.collectAsStateWithLifecycle()
    val startSource by AppSettings.libraryStartSource.collectAsStateWithLifecycle()
    val hidden by AppSettings.libraryHidden.collectAsStateWithLifecycle()
    val showCache by AppSettings.showCacheFolder.collectAsStateWithLifecycle()

    // The chip names match the Library's own chips (kept in the shared UI).
    val kinds = listOf(
        "" to TileOption(stringResource(R.string.meth_lib_all), SfIcons.Home),
        "PLAYLISTS" to TileOption(stringResource(R.string.meth_lib_playlists), SfIcons.PlaylistPlay),
        "MIXES" to TileOption(stringResource(R.string.meth_lib_mixes), SfIcons.Shuffle),
        "ALBUMS" to TileOption(stringResource(R.string.meth_lib_albums), SfIcons.Album),
        "ARTISTS" to TileOption(stringResource(R.string.meth_lib_artists), SfIcons.Groups),
        "SONGS" to TileOption(stringResource(R.string.meth_lib_songs), SfIcons.Waveform),
        "DOWNLOADED" to TileOption(stringResource(R.string.meth_lib_downloads), SfIcons.Download),
    )
    val sources = listOf(
        "both" to HomeSource.BOTH,
        "youtube" to HomeSource.YOUTUBE_MUSIC,
        "spotify" to HomeSource.EXTENSIONS,
    )
    val sourceLabels = listOf(
        stringResource(R.string.kilex_service_both),
        stringResource(R.string.kilex_service_youtube),
        stringResource(R.string.spotify),
    )

    fun toggle(key: String, show: Boolean) {
        AppSettings.setLibraryHidden(if (show) hidden - key else hidden + key)
    }

    val opensOn = stringResource(R.string.meth_lib_opens_on)
    val opensWith = stringResource(R.string.meth_lib_opens_with)
    Column {
        Box(Modifier.jumpHighlight(opensOn)) { Column {
        SettingsGroup(header = opensOn) {
            TilePicker(
                options = kinds.map { it.second },
                selectedIndex = kinds.indexOfFirst { it.first == startKind }.coerceAtLeast(0),
                onSelect = { AppSettings.setLibraryStartKind(kinds[it].first) },
                columns = 4,
                fillLastRow = true,
                modifier = Modifier.padding(start = ROW_INSET, end = ROW_INSET, top = 4.dp, bottom = 14.dp),
            )
        }

        } }
        Box(Modifier.jumpHighlight(opensWith)) { Column {
        SettingsGroup(
            header = opensWith,
            footer = stringResource(R.string.meth_lib_opens_with_footer),
        ) {
            TilePicker(
                options = sources.mapIndexed { i, (_, source) ->
                    TileOption(sourceLabels[i], art = { HomeSourceArt(source, "Spotify") })
                },
                selectedIndex = sources.indexOfFirst { it.first == startSource }.coerceAtLeast(0),
                onSelect = { AppSettings.setLibraryStartSource(sources[it].first) },
                modifier = Modifier.padding(start = ROW_INSET, end = ROW_INSET, top = 4.dp, bottom = 14.dp),
            )
        }

        } }
        SettingsGroup(
            header = stringResource(R.string.meth_lib_shows),
            footer = stringResource(R.string.meth_lib_shows_footer),
        ) {
            LibraryShowRow(SfIcons.Groups, stringResource(R.string.meth_lib_artists), stringResource(R.string.meth_lib_artists_sub), "artists" !in hidden) { toggle("artists", it) }
            RowDivider()
            LibraryShowRow(SfIcons.Download, stringResource(R.string.downloads), stringResource(R.string.meth_lib_downloads_sub), "downloads" !in hidden) { toggle("downloads", it) }
            RowDivider()
            LibraryShowRow(SfIcons.Folder, stringResource(R.string.local_music), stringResource(R.string.meth_lib_local_sub), "local" !in hidden) { toggle("local", it) }
            RowDivider()
            LibraryShowRow(SfIcons.Waveform, stringResource(R.string.cached_songs), stringResource(R.string.meth_lib_cache_sub), showCache) { AppSettings.setShowCacheFolder(it) }
        }
        Spacer(Modifier.height(32.dp))
    }
}

@Composable
private fun LibraryShowRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    on: Boolean,
    onChange: (Boolean) -> Unit,
) {
    Box(Modifier.jumpHighlight(title)) {
        SettingsRow(
            icon = icon,
            title = title,
            subtitle = subtitle,
            trailing = { IosSwitch(checked = on, onCheckedChange = onChange) },
            onClick = { onChange(!on) },
        )
    }
}
