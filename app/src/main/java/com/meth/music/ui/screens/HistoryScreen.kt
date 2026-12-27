package com.meth.music.ui.screens

import com.meth.music.ui.motion.methFlingBehavior
import com.meth.music.R

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.meth.music.data.model.Song
import com.meth.music.data.model.UiState
import com.meth.music.data.model.playingRowMatcher
import com.meth.music.ui.HistoryFeed
import com.meth.music.ui.HistoryFilter
import com.meth.music.ui.components.MessageState
import com.meth.music.ui.components.MethDropdownMenu
import com.meth.music.ui.components.PAGE_GUTTER
import com.meth.music.ui.components.ROW_DIVIDER_INSET
import com.meth.music.ui.components.SongRow
import com.meth.music.ui.components.songListSkeleton
import com.meth.music.ui.icons.MethIcons

/**
 * What the account has been listening to, most recent first.
 *
 * A plain list rather than a page with a header: no single cover stands for a
 * history, and borrowing one — the newest track's, say — would claim the page
 * belonged to it.
 *
 * Tapping a row plays it with the rest of the history behind it, so the list
 * doubles as a queue that has already been approved once. That is the useful
 * reading of a history: not a receipt, but everything worth playing again.
 */
@Composable
fun HistoryScreen(
    state: UiState<HistoryFeed>,
    listState: LazyListState,
    onSongClick: (List<Song>, Int) -> Unit,
    onSongLongPress: (Song) -> Unit,
    onSongSwipe: (Song) -> Unit,
    onRetry: () -> Unit,
    contentPadding: PaddingValues,
    currentSong: Song? = null,
    isPlaying: Boolean = false,
    modifier: Modifier = Modifier,
    filter: HistoryFilter = HistoryFilter.BOTH,
    onFilterChange: (HistoryFilter) -> Unit = {},
    /** Kilex: Replay's cards — your listening looked back on — at the head of the history. */
    header: @Composable () -> Unit = {},
) {
    LazyColumn(
        state = listState,
        modifier = modifier.fillMaxSize(),
        contentPadding = contentPadding,
        flingBehavior = methFlingBehavior(),
    ) {
        item(key = "history:header") { header() }
        item(key = "history:filter") { HistoryFilterBar(filter, onFilterChange) }
        when (state) {
            is UiState.Loading -> songListSkeleton(count = 10, keyPrefix = "skeleton:history")

            is UiState.Error -> item(key = "history:message") {
                MessageState(
                    message = state.message,
                    actionLabel = stringResource(R.string.try_again),
                    onAction = onRetry,
                )
            }

            is UiState.Success -> {
                val feed = state.data
                val songs = feed.songs
                val isCurrentRow = playingRowMatcher(songs, currentSong)
                // The videoId alone is not a key here: the feed is deduplicated
                // on it, but a list keyed on something that could repeat is one
                // bad response away from a crash. The index makes it total.
                itemsIndexed(songs) { index, song ->
                    SongRow(
                        song = song,
                        onClick = { onSongClick(songs, index) },
                        onLongPress = { onSongLongPress(song) },
                        onSwipeToQueue = { onSongSwipe(song) },
                        isCurrent = isCurrentRow(song),
                        isPlaying = isCurrentRow(song) && isPlaying,
                        searchPlayingStyle = true,
                    )
                    if (index < songs.lastIndex) {
                        HorizontalDivider(
                            modifier = Modifier.padding(start = ROW_DIVIDER_INSET),
                            thickness = 0.5.dp,
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                        )
                    }
                }
            }
        }
    }
}

/** Compact Online / Offline filter, then YouTube Music, Spotify or Both while online. */
@Composable
private fun HistoryFilterBar(filter: HistoryFilter, onFilterChange: (HistoryFilter) -> Unit) {
    val onlineLabel = stringResource(R.string.history_filter_online)
    val offlineLabel = stringResource(R.string.history_filter_offline)
    val bothLabel = stringResource(R.string.history_filter_both)
    val youtubeLabel = stringResource(R.string.history_filter_youtube)
    val spotifyLabel = stringResource(R.string.history_filter_spotify)
    val sourceLabel = when (filter) {
        HistoryFilter.BOTH -> bothLabel
        HistoryFilter.YOUTUBE -> youtubeLabel
        HistoryFilter.SPOTIFY -> spotifyLabel
        HistoryFilter.OFFLINE -> bothLabel
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().padding(horizontal = PAGE_GUTTER, vertical = 6.dp),
    ) {
        HistoryFilterDropdown(
            label = if (filter.isOnline) onlineLabel else offlineLabel,
            selected = filter.isOnline,
            options = listOf(true to onlineLabel, false to offlineLabel),
            onSelect = { online ->
                if (online) {
                    if (!filter.isOnline) onFilterChange(HistoryFilter.BOTH)
                } else {
                    onFilterChange(HistoryFilter.OFFLINE)
                }
            },
        )
        if (filter.isOnline) {
            Spacer(Modifier.width(8.dp))
            HistoryFilterDropdown(
                label = sourceLabel,
                selected = filter,
                options = listOf(
                    HistoryFilter.BOTH to bothLabel,
                    HistoryFilter.YOUTUBE to youtubeLabel,
                    HistoryFilter.SPOTIFY to spotifyLabel,
                ),
                onSelect = onFilterChange,
            )
        }
    }
}

@Composable
private fun <T> HistoryFilterDropdown(
    label: String,
    selected: T,
    options: List<Pair<T, String>>,
    onSelect: (T) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    Box {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(10.dp))
                .clickable { open = true }
                .padding(horizontal = 12.dp, vertical = 8.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
            )
            Spacer(Modifier.width(4.dp))
            Icon(
                Icons.Rounded.KeyboardArrowDown,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp),
            )
        }
        MethDropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            options.forEach { (value, text) ->
                DropdownMenuItem(
                    text = {
                        Text(
                            text = text,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = if (value == selected) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (value == selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                        )
                    },
                    trailingIcon = if (value == selected) {
                        {
                            Icon(
                                MethIcons.Check,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    } else {
                        null
                    },
                    onClick = {
                        open = false
                        onSelect(value)
                    },
                )
            }
        }
    }
}

/** Keyed on both, for the reason given at the call site. */
private fun androidx.compose.foundation.lazy.LazyListScope.itemsIndexed(
    songs: List<Song>,
    row: @Composable (Int, Song) -> Unit,
) = items(
    count = songs.size,
    key = { "${songs[it].videoId}:$it" },
) { index -> row(index, songs[index]) }
