package com.meth.music.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.meth.music.data.model.CARD_ART_PX
import com.meth.music.data.model.HomeShelf
import com.meth.music.data.model.ROW_ART_PX
import com.meth.music.data.model.ShelfItem
import com.meth.music.data.model.Song
import com.meth.music.data.model.artworkAt
import com.meth.music.sharedui.resources.Res
import com.meth.music.sharedui.resources.home_customise
import com.meth.music.ui.components.PAGE_GUTTER
import com.meth.music.ui.components.SHELF_CARD_WIDTH
import com.meth.music.ui.components.SearchPlayingBars
import com.meth.music.ui.components.ShelfRow
import com.meth.music.ui.components.contextClick
import com.meth.music.ui.components.longPressMenuClickable
import com.meth.music.ui.components.thumbnailBorder
import org.jetbrains.compose.resources.stringResource

/*
 * Kilex Music: the row designs Spotify's Home needs and BitChord's didn't have, drawn with
 * BitChord's own type, colours, corners and touch handling, so they sit in its feed as if
 * they had always been there.
 */

private val TileShape = RoundedCornerShape(10.dp)
private const val TILE_COLUMNS = 2
/** METH: a tile is at least this wide, so a tablet fits three or four to a line instead of two long ones. */
private val TILE_MIN_WIDTH = 260.dp

/**
 * Shortcuts to what was played lately: short tiles, two to a line, artwork on the left. Made to
 * be read at a glance and hit with a thumb, so the top of Home is one tap from the usual.
 */
@Composable
internal fun QuickTilesShelf(
    shelf: HomeShelf,
    onItemClick: (ShelfItem) -> Unit,
    onItemLongPress: ((ShelfItem) -> Unit)?,
    currentSong: Song?,
    isPlaying: Boolean,
) {
    val isCurrent = shelf.items.playingItemMatcher(currentSong)
    Column(Modifier.padding(bottom = 26.dp)) {
        SectionHeader(shelf.title, shelf.subtitle)
        androidx.compose.foundation.layout.BoxWithConstraints(Modifier.padding(horizontal = PAGE_GUTTER)) {
        val columns = ((maxWidth + 8.dp) / (TILE_MIN_WIDTH + 8.dp)).toInt().coerceIn(TILE_COLUMNS, 4)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            shelf.items.chunked(columns).forEach { line ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    line.forEach { item ->
                        QuickTile(
                            item = item,
                            current = isCurrent(item),
                            playing = isCurrent(item) && isPlaying,
                            onClick = { onItemClick(item) },
                            onLongPress = onItemLongPress?.let { { it(item) } },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    // An odd last tile keeps its half, rather than stretching across.
                    repeat(columns - line.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun QuickTile(
    item: ShelfItem,
    current: Boolean,
    playing: Boolean,
    onClick: () -> Unit,
    onLongPress: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .height(56.dp)
            .clip(TileShape)
            .thumbnailBorder(TileShape)
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
            .longPressMenuClickable(onClick = onClick, onLongClick = onLongPress)
            .contextClick(onLongPress),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(56.dp).background(MaterialTheme.colorScheme.surfaceVariant)) {
            AsyncImage(
                model = item.thumbnailUrl.artworkAt(ROW_ART_PX),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            if (playing) SearchPlayingBars(Modifier.align(Alignment.Center))
        }
        Text(
            text = item.title,
            style = MaterialTheme.typography.titleSmall,
            color = if (current) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onBackground,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).padding(horizontal = 10.dp),
        )
    }
}

/** A row of artists: round photos, the name centred under each, as an artist is drawn everywhere. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun RoundShelf(
    shelf: HomeShelf,
    onItemClick: (ShelfItem) -> Unit,
    onItemLongPress: ((ShelfItem) -> Unit)?,
) {
    Column(Modifier.padding(bottom = 26.dp)) {
        SectionHeader(shelf.title, shelf.subtitle)
        ShelfRow(
            contentPadding = PaddingValues(horizontal = PAGE_GUTTER),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            items(shelf.items) { item ->
                val longPress = onItemLongPress?.let { { it(item) } }
                Column(
                    modifier = Modifier
                        .width(SHELF_CARD_WIDTH)
                        .longPressMenuClickable(onClick = { onItemClick(item) }, onLongClick = longPress)
                        .contextClick(longPress),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    AsyncImage(
                        model = item.thumbnailUrl.artworkAt(CARD_ART_PX),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(SHELF_CARD_WIDTH)
                            .clip(CircleShape)
                            .thumbnailBorder(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceVariant),
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}

/**
 * The way into Customise Home, at the foot of the feed: where someone who has just scrolled
 * past a row they don't want will be looking.
 */
@Composable
internal fun CustomiseHomeButton(onClick: () -> Unit) {
    Box(
        modifier = Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 20.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            modifier = Modifier
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f))
                .longPressMenuClickable(onClick = onClick, onLongClick = null)
                .padding(horizontal = 18.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Rounded.Tune,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = stringResource(Res.string.home_customise),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onBackground,
            )
        }
    }
}
