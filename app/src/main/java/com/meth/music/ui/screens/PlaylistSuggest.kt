package com.meth.music.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.meth.music.R
import com.meth.music.data.model.DetailPage
import com.meth.music.data.model.Provider
import com.meth.music.ui.MainViewModel
import com.meth.music.ui.components.PAGE_GUTTER
import com.meth.music.ui.components.SourceMark
import com.meth.music.ui.theme.ArtworkPalette

/**
 * METH: the suggestions under one of your own playlists, as Myspoti offers them: songs that fit
 * it, from YouTube Music or from Spotify (the listener picks), a Refresh for others, and a + on
 * each to add it. The songs are the page's one list of suggestions ([DetailPage.suggestedSongs]).
 */
@Stable
class PlaylistSuggest(
    /** The services to choose between; one means no choice is shown. */
    val sources: List<Provider>,
    val onPick: (Provider) -> Unit,
    val onRefresh: () -> Unit,
    /** METH: both services' suggestions together. */
    val onBoth: () -> Unit = {},
)

/** The suggestions' controls for [page], or null when it isn't one of your own playlists. */
@Composable
fun rememberPlaylistSuggest(viewModel: MainViewModel, page: DetailPage): PlaylistSuggest? {
    val sources = remember(page.browseId, page.songs is com.meth.music.data.model.UiState.Success) { viewModel.suggestSources(page.browseId) }
    LaunchedEffect(page.browseId, sources) { if (sources.isNotEmpty()) viewModel.startSuggestions(page.browseId) }
    if (sources.isEmpty()) return null
    return remember(page.browseId, sources) {
        PlaylistSuggest(
            sources = sources,
            onPick = { viewModel.loadSuggestions(page.browseId, it) },
            onRefresh = { viewModel.loadSuggestions(page.browseId, null) },
            onBoth = { viewModel.loadSuggestions(page.browseId, null, both = true) },
        )
    }
}

/** Under the "Suggested" heading: whose suggestions, Refresh, and a word while they come. */
@Composable
internal fun SuggestControls(suggest: PlaylistSuggest, page: DetailPage, palette: ArtworkPalette, empty: Boolean) {
    val current = page.suggestedFrom ?: if (page.provider == Provider.EXTENSION) Provider.EXTENSION else Provider.YOUTUBE_MUSIC
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth().padding(start = PAGE_GUTTER, end = PAGE_GUTTER, bottom = 8.dp),
    ) {
        // METH: Radio's own switch (Both, YouTube, Spotify), made smaller for this spot.
        if (suggest.sources.size > 1) {
            androidx.compose.foundation.layout.Box(Modifier.weight(1f)) {
                com.meth.music.ui.components.ServiceSwitch(
                    extensionName = "Spotify",
                    onExtension = current == Provider.EXTENSION,
                    onChange = { toSpotify ->
                        val pick = if (toSpotify) Provider.EXTENSION else Provider.YOUTUBE_MUSIC
                        if (pick != current || page.suggestedBoth) suggest.onPick(pick)
                    },
                    both = page.suggestedBoth,
                    onBoth = { if (!page.suggestedBoth) suggest.onBoth() },
                    bothLabel = stringResource(R.string.meth_both),
                    height = 36.dp,
                    gutter = 0.dp,
                    bottomGap = 0.dp,
                )
            }
        } else {
            Spacer(Modifier.weight(1f))
        }
        if (page.suggestedLoading) {
            CircularProgressIndicator(strokeWidth = 2.dp, color = palette.accent, modifier = Modifier.size(18.dp))
        } else {
            Text(
                stringResource(R.string.meth_suggest_refresh),
                style = MaterialTheme.typography.titleSmall,
                color = palette.accent,
                modifier = Modifier.clip(CircleShape).clickable(onClick = suggest.onRefresh).padding(horizontal = 8.dp, vertical = 4.dp),
            )
        }
    }
    if (empty && !page.suggestedLoading) {
        Text(
            stringResource(R.string.meth_suggest_none),
            style = MaterialTheme.typography.bodyMedium,
            color = palette.onBackgroundVariant,
            modifier = Modifier.padding(start = PAGE_GUTTER, end = PAGE_GUTTER, bottom = 12.dp),
        )
    }
}
