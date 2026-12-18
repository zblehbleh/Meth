package com.meth.music.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import com.meth.music.ui.components.GLASS_EDGE_COLOR
import com.meth.music.ui.components.GLASS_EDGE_WIDTH
import com.meth.music.ui.components.liquidGlass
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.meth.music.R
import com.meth.music.data.model.Song
import com.meth.music.download.DownloadTarget
import com.meth.music.ui.MainViewModel

/**
 * METH: picking several songs of a playlist or album. Hold a song to start; then a tap adds or
 * drops a song. The bar over the page downloads them, likes them (or, when every one is liked
 * already, unlikes them), or takes them out of the playlist (only on one of your own). Back or the
 * X ends it.
 */
@Stable
class PlaylistSelect(
    val onDownload: (List<Song>) -> Unit,
    val onLike: (List<Song>) -> Unit,
    val onUnlike: (List<Song>) -> Unit,
    /** Null when the playlist isn't yours to change. */
    val onRemove: ((List<Song>) -> Unit)?,
) {
    var selectedIds by mutableStateOf<Set<String>>(emptySet())
        private set

    /** The songs liked now, kept fresh by [rememberPlaylistSelect], so the heart can say "all liked". */
    var likedIds by mutableStateOf<Set<String>>(emptySet())
    val selecting: Boolean get() = selectedIds.isNotEmpty()

    fun toggle(song: Song) {
        selectedIds = if (song.videoId in selectedIds) selectedIds - song.videoId else selectedIds + song.videoId
    }

    fun selectAll(songs: List<Song>) {
        selectedIds = songs.mapTo(linkedSetOf()) { it.videoId }
    }

    fun clear() {
        selectedIds = emptySet()
    }
}

/** The selection for the page [browseId] shows, with its actions wired to the app. */
@Composable
fun rememberPlaylistSelect(
    viewModel: MainViewModel,
    browseId: String,
    title: String,
    thumbnailUrl: String?,
    startDownload: (List<Song>, DownloadTarget?) -> Unit,
): PlaylistSelect {
    val editable = viewModel.editablePlaylist(browseId)
    val likes by viewModel.likeStatuses.collectAsStateWithLifecycle()
    return remember(browseId, editable != null) {
        PlaylistSelect(
            onDownload = { songs -> startDownload(songs, null) },
            onLike = { songs -> viewModel.likeAll(songs) },
            onUnlike = { songs -> viewModel.unlikeAll(songs) },
            onRemove = editable?.let { playlist -> { songs -> songs.forEach { viewModel.removeFromPlaylist(playlist.browseId, it) } } },
        )
    }.also { select ->
        val liked = remember(likes) { likes.filterValues { it == com.meth.music.data.model.LikeStatus.LIKE }.keys }
        androidx.compose.runtime.SideEffect { select.likedIds = liked }
    }
}

/** The bar over the page while songs are picked. */
@Composable
internal fun PlaylistSelectionBar(select: PlaylistSelect, songs: List<Song>, modifier: Modifier = Modifier) {
    val count = select.selectedIds.size
    fun chosen() = songs.filter { it.videoId in select.selectedIds }.also { select.clear() }
    // METH: a pill of the same stuff as the top bar's controls: Liquid Glass when that look is on,
    // otherwise the theme's own surface with the glass hairline, so it never sits as a grey slab.
    val shape = RoundedCornerShape(percent = 50)
    val glass = com.meth.music.ui.components.LocalLiquidGlassEnabled.current && com.meth.music.ui.components.isGlassSupported()
    val ink = MaterialTheme.colorScheme.onSurface
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .height(56.dp)
            .then(
                if (glass) {
                    Modifier.liquidGlass(shape)
                } else {
                    Modifier
                        .shadow(12.dp, shape)
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh, shape)
                        .border(GLASS_EDGE_WIDTH, GLASS_EDGE_COLOR, shape)
                },
            )
            .padding(horizontal = 6.dp),
    ) {
        IconButton(onClick = select::clear) {
            Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.close), tint = ink, modifier = Modifier.size(20.dp))
        }
        Text(
            pluralStringResource(R.plurals.meth_selected_count, count, count),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
            color = ink,
            modifier = Modifier.weight(1f),
        )
        IconButton(onClick = { select.selectAll(songs) }, enabled = count < songs.size) {
            Icon(Icons.Rounded.DoneAll, contentDescription = stringResource(R.string.select_all), tint = if (count < songs.size) ink else ink.copy(alpha = 0.35f), modifier = Modifier.size(22.dp))
        }
        IconButton(onClick = { select.onDownload(chosen()) }) {
            Icon(Icons.Rounded.Download, contentDescription = stringResource(R.string.download), tint = ink, modifier = Modifier.size(22.dp))
        }
        // Full heart when every picked song is liked already: then a tap takes them all out.
        val allLiked = count > 0 && select.selectedIds.all { it in select.likedIds }
        IconButton(onClick = { if (allLiked) select.onUnlike(chosen()) else select.onLike(chosen()) }) {
            Icon(
                if (allLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                contentDescription = stringResource(if (allLiked) R.string.meth_remove_from_liked else R.string.meth_add_to_liked),
                tint = if (allLiked) MaterialTheme.colorScheme.primary else ink,
                modifier = Modifier.size(22.dp),
            )
        }
        select.onRemove?.let { remove ->
            IconButton(onClick = { remove(chosen()) }) {
                Icon(Icons.Rounded.Delete, contentDescription = stringResource(R.string.meth_remove_from_playlist), tint = Color(0xFFE5484D), modifier = Modifier.size(22.dp))
            }
        }
    }
}
