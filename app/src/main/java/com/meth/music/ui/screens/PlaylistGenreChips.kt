package com.meth.music.ui.screens

import com.meth.music.ui.motion.methFlingBehavior
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.meth.music.R
import com.meth.music.data.model.Song
import com.meth.music.data.stats.PlaylistGenres
import com.meth.music.ui.components.PAGE_GUTTER

/**
 * METH: a playlist's genre chips, as Spotify has them over Liked Songs: pick one and the list keeps
 * only its songs (a tap then plays just those). The chips come from [PlaylistGenres], which looks
 * the artists up while the page is open; they appear and settle as answers come in.
 */
@Stable
class GenreFilter internal constructor(
    val chips: List<String>,
    val selected: String?,
    val revision: Int,
    /** Genres the listener blocked in Settings; songs of theirs are hidden like a held-down chip. */
    val blocked: Set<String> = emptySet(),
    private val onSelect: (String?) -> Unit,
) {
    fun select(chip: String?) = onSelect(chip)
    fun accepts(song: Song): Boolean =
        !PlaylistGenres.blocked(song, blocked) && (selected == null || selected in PlaylistGenres.chipsOf(song))
}

/** The filter for the page [key] over [songs]; [enabled] false (an album) offers none. */
@Composable
fun rememberGenreFilter(key: String, songs: List<Song>, enabled: Boolean): GenreFilter {
    var selected by rememberSaveable(key) { mutableStateOf<String?>(null) }
    val revision by PlaylistGenres.revision.collectAsStateWithLifecycle()
    val blocked by com.meth.music.data.settings.AppSettings.blockedGenres.collectAsStateWithLifecycle()
    if (enabled) {
        LaunchedEffect(key, songs.size) { PlaylistGenres.want(songs) }
        DisposableEffect(key) { onDispose { PlaylistGenres.stop() } }
    }
    // Chips already on screen keep their places while answers come in; new ones join at the end.
    val order = remember(key) { mutableListOf<String>() }
    val chips = remember(songs, revision, enabled) {
        val now = if (enabled) PlaylistGenres.chipsFor(songs) else emptyList()
        val kept = order.filter { it in now }
        (kept + (now - kept.toSet())).also { order.clear(); order.addAll(it) }
    }
    val chosen = selected?.takeIf { it in chips }
    return GenreFilter(chips, chosen, revision, blocked) { selected = it }
}

/** The chip row: the chosen chip first with an X before it, the rest in their own order. */
@Composable
fun GenreChipRow(filter: GenreFilter, modifier: Modifier = Modifier) {
    val state = rememberLazyListState()
    LaunchedEffect(filter.selected) { state.animateScrollToItem(0) }
    val shown = filter.selected?.let { listOf(it) + (filter.chips - it) } ?: filter.chips
    LazyRow(
        state = state,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(horizontal = PAGE_GUTTER),
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier.fillMaxWidth().padding(vertical = 6.dp),
        flingBehavior = methFlingBehavior(),
    ) {
        if (filter.selected != null) {
            item(key = "clear") {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .animateItem()
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .clickable { filter.select(null) },
                ) {
                    Icon(Icons.Rounded.Close, stringResource(R.string.close), tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(18.dp))
                }
            }
        }
        items(shown.distinct(), key = { it }) { chip ->
            Box(Modifier.animateItem()) {
                KilexChip(
                    text = chip,
                    selected = chip == filter.selected,
                    onClick = { filter.select(if (chip == filter.selected) null else chip) },
                )
            }
        }
    }
}
