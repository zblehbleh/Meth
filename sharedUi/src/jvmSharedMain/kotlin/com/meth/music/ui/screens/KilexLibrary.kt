package com.meth.music.ui.screens

import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.offset
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.meth.music.data.YtMusicRepository
import com.meth.music.data.model.HomeShelf
import com.meth.music.data.model.ShelfItem
import com.meth.music.data.model.artworkAt
import com.meth.music.data.settings.LibrarySort
import com.meth.music.extension.ExtRef
import com.meth.music.sharedui.resources.Res
import com.meth.music.sharedui.resources.*
import com.meth.music.sharedui.resources.albums
import com.meth.music.sharedui.resources.artists
import com.meth.music.sharedui.resources.library_kind_album
import com.meth.music.sharedui.resources.library_kind_artist
import com.meth.music.sharedui.resources.library_kind_downloaded
import com.meth.music.sharedui.resources.library_kind_playlist
import com.meth.music.sharedui.resources.library_kind_podcast
import com.meth.music.sharedui.resources.library_nothing_here
import com.meth.music.sharedui.resources.library_show_grid
import com.meth.music.sharedui.resources.library_show_list
import com.meth.music.sharedui.resources.library_sort_az
import com.meth.music.sharedui.resources.library_sort_recent
import com.meth.music.sharedui.resources.library_sort_za
import com.meth.music.sharedui.resources.downloaded
import com.meth.music.sharedui.resources.library_sort_creator
import com.meth.music.sharedui.resources.library_sort_opened
import com.meth.music.sharedui.resources.playlists
import com.meth.music.sharedui.resources.podcasts_library
import com.meth.music.ui.components.PAGE_GUTTER
import com.meth.music.ui.components.contextClick
import com.meth.music.ui.components.label
import com.meth.music.ui.components.longPressMenuClickable
import com.meth.music.ui.components.thumbnailBorder
import com.meth.music.ui.icons.BitChordIcons
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/*
 * Kilex Music: the Library as one list.
 *
 * It used to be a stack of sideways rows, each stopped at five cards with a "Show all" page
 * behind it: finding a playlist meant guessing its row, opening that row's page and coming
 * back. Now every saved thing — playlists from every account, albums, artists, downloads —
 * is one list down the page, narrowed with the chips over it, sorted with one tap and shown
 * as rows or as a grid. The chips, the rows and the cards are BitChord's own shapes and
 * colours; only the arrangement is new.
 */

/** What a Library entry is, for its chip and the word before its subtitle. */
internal enum class LibraryKind(val chip: StringResource, val noun: StringResource) {
    PLAYLISTS(Res.string.playlists, Res.string.library_kind_playlist),
    MIXES(Res.string.library_chip_mixes, Res.string.library_kind_mix),
    ALBUMS(Res.string.albums, Res.string.library_kind_album),
    ARTISTS(Res.string.artists, Res.string.library_kind_artist),
    PROFILES(Res.string.library_chip_profiles, Res.string.library_kind_profile),
    PODCASTS(Res.string.podcasts_library, Res.string.library_kind_podcast),
    SONGS(Res.string.library_chip_songs, Res.string.library_kind_song),
    DOWNLOADED(Res.string.library_chip_downloads, Res.string.library_kind_downloaded),
    /** METH: the phone's own folders (Local music and the rest); a chip, never an entry. */
    DEVICE_FILES(Res.string.library_chip_device, Res.string.library_kind_folder),
    ;

    companion object {
        /** The kind of every card on a library shelf, read off the shelf's (fixed, English) title. */
        fun of(shelfTitle: String): LibraryKind = when (shelfTitle) {
            YtMusicRepository.PLAYLISTS_SHELF -> PLAYLISTS
            "Albums" -> ALBUMS
            "Artists", "Subscriptions" -> ARTISTS
            "Profiles" -> PROFILES
            "Podcasts" -> PODCASTS
            SONGS_SHELF -> SONGS
            else -> PLAYLISTS
        }

        /** The chips in the order YouTube Music lays them out, Mixes beside Playlists. */
        val CHIP_ORDER = listOf(DOWNLOADED, PLAYLISTS, MIXES, PODCASTS, SONGS, ALBUMS, ARTISTS, PROFILES, DEVICE_FILES)

        /** The made-up shelf the Library's songs travel on. */
        const val SONGS_SHELF = "meth:songs"
    }
}

/**
 * METH: a saved playlist that is really a mix: YouTube Music's own (RD ids, "Mix" under it),
 * ours from Make a mix, and Spotify's made-for-you lists (Daily Mix, Discover Weekly, daylist...).
 */
internal fun isMix(item: ShelfItem): Boolean {
    val id = item.browseId.orEmpty().removePrefix("VL")
    if (id.startsWith("RD")) return true
    if (item.subtitle.startsWith("Mix")) return true
    val bySpotify = item.provider == com.meth.music.data.model.Provider.EXTENSION && item.subtitle.equals("Spotify", ignoreCase = true)
    return bySpotify && SPOTIFY_MIX_WORDS.any { item.title.contains(it, ignoreCase = true) }
}

private val SPOTIFY_MIX_WORDS = listOf("Mix", "Discover Weekly", "Release Radar", "daylist", "Radio", "On Repeat", "Repeat Rewind", "Time Capsule", "Blend")

/** One thing in the Library list. */
internal data class LibraryEntry(val item: ShelfItem, val kind: LibraryKind) {
    val key: String get() = "${kind.name}:" + (item.browseId ?: item.videoId ?: item.title)
    val round: Boolean get() = kind == LibraryKind.ARTISTS || ExtRef.isArtist(item.browseId)
}

/**
 * Every shelf's cards as one list, in the order a library reads best: playlists (pinned
 * ones first), then albums, artists, podcasts, then what's downloaded. A card on two shelves
 * shows once.
 */
internal fun libraryEntries(
    shelves: List<HomeShelf>,
    deviceItems: List<ShelfItem>,
    pinned: List<String>,
): List<LibraryEntry> {
    val byKind = shelves.flatMap { shelf ->
        shelf.items.map { item ->
            val kind = LibraryKind.of(shelf.title)
            LibraryEntry(item, if (kind == LibraryKind.PLAYLISTS && isMix(item)) LibraryKind.MIXES else kind)
        }
    } +
        deviceItems.map { LibraryEntry(it, LibraryKind.DOWNLOADED) }
    val seen = HashSet<String>()
    val ordered = LibraryKind.entries.flatMap { kind ->
        val ofKind = byKind.filter { it.kind == kind }
        if (kind != LibraryKind.PLAYLISTS || pinned.isEmpty()) ofKind
        else {
            val pinnedSet = pinned.toSet()
            ofKind.filter { it.item.browseId in pinnedSet }.sortedBy { pinned.indexOf(it.item.browseId) } +
                ofKind.filterNot { it.item.browseId in pinnedSet }
        }
    }
    return ordered.filter { entry -> seen.add(entry.item.browseId ?: entry.key) }
}

internal fun List<LibraryEntry>.sortedFor(
    sort: LibrarySort,
    opened: Map<String, Long> = emptyMap(),
    order: List<String> = emptyList(),
): List<LibraryEntry> = when (sort) {
    // Placed ones in the order set by hand; anything new since keeps its place after them.
    LibrarySort.CUSTOM -> {
        val at = order.withIndex().associate { it.value to it.index }
        sortedBy { entry -> entry.item.browseId?.let(at::get) ?: Int.MAX_VALUE }
    }
    LibrarySort.DEFAULT -> this
    LibrarySort.TITLE_ASC -> sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.item.title })
    LibrarySort.TITLE_DESC -> sortedWith(compareByDescending(String.CASE_INSENSITIVE_ORDER) { it.item.title })
    // Never opened keeps the service's own order, after the opened ones (sortedBy is stable).
    LibrarySort.RECENTLY_OPENED -> sortedByDescending { entry -> entry.item.browseId?.let(opened::get) ?: 0L }
    LibrarySort.CREATOR -> sortedWith(
        compareBy<LibraryEntry, String>(String.CASE_INSENSITIVE_ORDER) { it.item.subtitle.ifBlank { "\uFFFF" } }
            .thenBy(String.CASE_INSENSITIVE_ORDER) { it.item.title },
    )
}

/** The kind chips: tap one to see only that, tap it again to see everything. */
@Composable
internal fun LibraryKindChips(
    kinds: List<LibraryKind>,
    selected: LibraryKind?,
    onSelect: (LibraryKind?) -> Unit,
    modifier: Modifier = Modifier,
    /** METH: the chosen chip's own filters (Downloads: Playlists, Podcasts, Songs, Albums). */
    subKinds: List<LibraryKind> = emptyList(),
    sub: LibraryKind? = null,
    onSub: (LibraryKind?) -> Unit = {},
) {
    val scroll = rememberScrollState()
    // METH: a pick brings the row back to its start, so the chosen chip (now first) is in view.
    androidx.compose.runtime.LaunchedEffect(selected, sub) { scroll.animateScrollTo(0) }
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(scroll)
            .padding(horizontal = PAGE_GUTTER),
    ) {
        // METH: as YouTube Music does it: once one is chosen, an X to clear it comes first,
        // then the chosen chip, then the rest.
        if (selected != null) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .clickable { onSelect(null) },
            ) {
                Icon(
                    androidx.compose.material.icons.Icons.Rounded.Close,
                    contentDescription = stringResource(Res.string.library_clear_filter),
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
        if (selected != null && subKinds.isNotEmpty()) {
            // As YouTube Music's Downloads: the chosen chip, then only its own filters; once one
            // of those is picked, just that one stays beside it.
            KilexChip(text = stringResource(selected.chip), selected = true, onClick = { onSelect(null) })
            (if (sub == null) subKinds else listOf(sub)).forEach { kind ->
                KilexChip(
                    text = stringResource(kind.chip),
                    selected = kind == sub,
                    onClick = { onSub(if (kind == sub) null else kind) },
                )
            }
            return@Row
        }
        val ordered = if (selected == null) kinds else listOf(selected) + (kinds - selected)
        ordered.forEach { kind ->
            KilexChip(
                text = stringResource(kind.chip),
                selected = kind == selected,
                onClick = { onSelect(if (kind == selected) null else kind) },
            )
        }
    }
}

/** Kilex's chip — the Library's kinds and Home's moods. Filled when chosen. */
@Composable
fun KilexChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    leading: (@Composable () -> Unit)? = null,
    /** METH: the unselected fill, for a chip sitting on a card that is itself surfaceVariant. */
    container: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.surfaceVariant,
) {
    val colors = MaterialTheme.colorScheme
    val fill by animateColorAsState(if (selected) colors.primary else container, label = "chip-fill")
    val ink by animateColorAsState(if (selected) colors.onPrimary else colors.onSurface, label = "chip-ink")
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            // METH: an unpicked chip wears the chosen look (glass while Liquid Glass is on).
            .then(if (selected) Modifier.clip(CircleShape).background(fill) else com.meth.music.ui.AppUi.host.controlSurface(CircleShape, fill))
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .heightIn(min = 34.dp)
            .padding(start = if (leading != null) 8.dp else 16.dp, end = 16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (leading != null) {
                leading()
                Spacer(Modifier.width(6.dp))
            }
            Text(text, style = MaterialTheme.typography.labelLarge, color = ink, maxLines = 1)
        }
    }
}

/** Sort on the left ("Recents ▾"), rows or grid on the right. */
@Composable
internal fun LibraryToolbar(
    sort: LibrarySort,
    onSort: (LibrarySort) -> Unit,
    grid: Boolean,
    onGrid: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    /** METH: opens Edit order; null hides the button. */
    onEdit: (() -> Unit)? = null,
) {
    var menu by remember { mutableStateOf(false) }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier.fillMaxWidth().padding(start = PAGE_GUTTER - 8.dp, end = PAGE_GUTTER - 8.dp),
    ) {
        Box {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { menu = true }
                    .padding(horizontal = 8.dp, vertical = 8.dp),
            ) {
                Icon(
                    BitChordIcons.ListView,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    sortLabel(sort),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onBackground,
                )
            }
            // METH: the app's own menu look: rounded, raised, in the theme's colours.
            com.meth.music.ui.components.MethDropdownMenu(
                expanded = menu,
                onDismissRequest = { menu = false },
            ) {
                LibrarySort.entries.forEach { option ->
                    DropdownMenuItem(
                        text = {
                            Text(
                                sortLabel(option),
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = if (option == sort) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (option == sort) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                            )
                        },
                        trailingIcon = if (option == sort) {
                            { Icon(BitChordIcons.Check, contentDescription = null, modifier = Modifier.size(18.dp)) }
                        } else {
                            null
                        },
                        onClick = {
                            onSort(option)
                            menu = false
                        },
                    )
                }
            }
        }
        Spacer(Modifier.weight(1f))
        if (onEdit != null) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onEdit),
            ) {
                Icon(
                    androidx.compose.material.icons.Icons.Rounded.SwapVert,
                    contentDescription = stringResource(Res.string.library_edit_order),
                    tint = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.size(22.dp),
                )
            }
        }
        val showGrid = stringResource(Res.string.library_show_grid)
        val showList = stringResource(Res.string.library_show_list)
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .clickable { onGrid(!grid) },
        ) {
            Icon(
                imageVector = if (grid) BitChordIcons.ListView else BitChordIcons.GridView,
                contentDescription = if (grid) showList else showGrid,
                tint = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun sortLabel(sort: LibrarySort): String = stringResource(
    when (sort) {
        LibrarySort.DEFAULT -> Res.string.library_sort_recent
        LibrarySort.TITLE_ASC -> Res.string.library_sort_az
        LibrarySort.TITLE_DESC -> Res.string.library_sort_za
        LibrarySort.RECENTLY_OPENED -> Res.string.library_sort_opened
        LibrarySort.CREATOR -> Res.string.library_sort_creator
        LibrarySort.CUSTOM -> Res.string.library_sort_custom
    },
)

/**
 * One Library entry as a row: artwork (round for an artist), title, and "Playlist · who"
 * under it — with the service's name when the Library holds more than one.
 */
@Composable
internal fun LibraryEntryRow(
    entry: LibraryEntry,
    showSource: Boolean,
    pinned: Boolean,
    onClick: () -> Unit,
    onLongPress: () -> Unit,
    /** METH: kept on the phone (the whole playlist or album, or the song). */
    downloaded: Boolean = false,
    /** METH: the three dots (the same menu a hold used to open). */
    onMore: () -> Unit = onLongPress,
    /** METH: while picking, whether this one is picked; null when not picking. */
    picked: Boolean? = null,
) {
    val item = entry.item
    val shape: Shape = if (entry.round) CircleShape else RoundedCornerShape(8.dp)
    val noun = stringResource(entry.kind.noun)
    val detail = listOfNotNull(noun, item.subtitle.takeIf { it.isNotBlank() && it != noun }).joinToString(" · ")
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .longPressMenuClickable(onClick = onClick, onLongClick = onLongPress)
            .contextClick(onLongPress)
            .padding(horizontal = PAGE_GUTTER, vertical = 6.dp),
    ) {
        Box {
            Artwork(item.thumbnailUrl, shape, Modifier.size(ROW_ART))
            if (picked != null) PickMark(picked, shape, Modifier.size(ROW_ART))
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(
                item.title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (downloaded) {
                    Icon(
                        androidx.compose.material.icons.Icons.Rounded.DownloadDone,
                        contentDescription = stringResource(Res.string.library_downloaded_mark),
                        tint = DOWNLOADED_GREEN,
                        modifier = Modifier.size(14.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                }
                if (pinned) {
                    Icon(
                        BitChordIcons.Pin,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(12.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                }
                // Kilex: whose it is, as the service's logo rather than its name.
                if (showSource) {
                    com.meth.music.ui.components.SourceMark(item.provider, item.sourceName, size = 14.dp)
                    Spacer(Modifier.width(6.dp))
                }
                Text(
                    detail,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        // METH: the three dots, as YouTube Music has them: the same menu a hold opens.
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .clickable(onClick = onMore),
        ) {
            Icon(
                androidx.compose.material.icons.Icons.Rounded.MoreVert,
                contentDescription = stringResource(Res.string.library_more),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

/** METH: the download mark's green. */
private val DOWNLOADED_GREEN = androidx.compose.ui.graphics.Color(0xFF1DB954)

/**
 * METH: Edit order: the Library's list with its covers, to rearrange (slide a row's handle)
 * and to clear out (tap rows to pick them, or Select all, then Delete). Done keeps the order
 * and sorts the Library by it.
 */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
internal fun EditOrderSheet(
    entries: List<LibraryEntry>,
    onDone: (List<String>) -> Unit,
    onDismiss: () -> Unit,
    onRemove: ((List<ShelfItem>) -> Unit)? = null,
    /** METH: the picked ones downloaded whole / their songs liked; null hides the button. */
    onDownload: ((List<ShelfItem>) -> Unit)? = null,
    onLike: ((List<ShelfItem>) -> Unit)? = null,
) {
    var order by remember { mutableStateOf<List<String>?>(null) }
    var dragging by remember { mutableStateOf(false) }
    var gone by remember { mutableStateOf(emptySet<String>()) }
    var picked by remember { mutableStateOf(emptySet<String>()) }
    var confirm by remember { mutableStateOf(false) }
    val sheetState = androidx.compose.material3.rememberModalBottomSheetState(
        skipPartiallyExpanded = true,
        confirmValueChange = { it != androidx.compose.material3.SheetValue.Hidden || !dragging },
    )
    val byId = remember(entries) { entries.filter { it.item.browseId != null }.associateBy { it.item.browseId!! } }
    val rows = remember(entries, gone) {
        val listed = entries.mapNotNull { entry -> entry.item.browseId?.takeIf { it !in gone }?.let { it to entry.item.title } }.distinctBy { it.first }
        // After a delete the list keeps the order already slid into place.
        order?.let { slid -> listed.sortedBy { slid.indexOf(it.first).let { i -> if (i < 0) Int.MAX_VALUE else i } } } ?: listed
    }
    if (confirm) {
        com.meth.music.ui.components.MethAlertDialog(
            onDismissRequest = { confirm = false },
            title = { Text(stringResource(Res.string.library_delete_title, picked.size.toString())) },
            text = { Text(stringResource(Res.string.library_delete_body)) },
            confirmButton = {
                androidx.compose.material3.TextButton(onClick = {
                    onRemove?.invoke(picked.mapNotNull { byId[it]?.item })
                    gone = gone + picked
                    order = order?.filterNot { it in picked }
                    picked = emptySet()
                    confirm = false
                }) { Text(stringResource(Res.string.library_delete), color = androidx.compose.ui.graphics.Color(0xFFE5484D)) }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(onClick = { confirm = false }) { Text(stringResource(Res.string.cancel)) }
            },
        )
    }
    com.meth.music.ui.components.MethModalSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = PAGE_GUTTER)) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Text(
                    if (picked.isEmpty()) stringResource(Res.string.library_edit_order)
                    else stringResource(Res.string.library_picked, picked.size.toString()),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.weight(1f),
                )
                KilexChip(
                    text = stringResource(Res.string.library_done),
                    selected = true,
                    onClick = { onDone((order ?: rows.map { it.first }).filterNot { it in gone }) },
                )
            }
            Text(
                stringResource(Res.string.library_edit_order_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp, bottom = 10.dp),
            )
            // METH: one slim line that slides sideways when the buttons don't fit (it used to squeeze
            // Delete into a tall red bar).
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(bottom = 12.dp),
            ) {
                val all = picked.size == rows.size && rows.isNotEmpty()
                KilexChip(
                    text = stringResource(if (all) Res.string.library_select_none else Res.string.library_select_all),
                    selected = all,
                    onClick = { picked = if (all) emptySet() else rows.mapTo(HashSet()) { it.first } },
                )
                if (picked.isNotEmpty()) {
                    onDownload?.let { act ->
                        PickAction(androidx.compose.material.icons.Icons.Rounded.Download, stringResource(Res.string.library_pick_download)) {
                            act(picked.mapNotNull { byId[it]?.item })
                            picked = emptySet()
                        }
                    }
                    onLike?.let { act ->
                        PickAction(androidx.compose.material.icons.Icons.Rounded.Favorite, stringResource(Res.string.library_pick_like)) {
                            act(picked.mapNotNull { byId[it]?.item })
                            picked = emptySet()
                        }
                    }
                }
                if (onRemove != null && picked.isNotEmpty()) {
                    PickAction(
                        androidx.compose.material.icons.Icons.Rounded.Delete,
                        stringResource(Res.string.library_delete),
                        tint = androidx.compose.ui.graphics.Color(0xFFE5484D),
                    ) { confirm = true }
                }
            }
            val listScroll = rememberScrollState()
            Box(Modifier.fillMaxWidth().heightIn(max = 560.dp).verticalScroll(listScroll, enabled = !dragging)) {
                DragList(
                    rows,
                    scroll = listScroll,
                    onHeld = { dragging = it },
                    leading = { id ->
                        val entry = byId[id]
                        Box(contentAlignment = Alignment.Center) {
                            Artwork(
                                entry?.item?.thumbnailUrl,
                                if (entry?.round == true) CircleShape else RoundedCornerShape(8.dp),
                                Modifier.size(48.dp),
                            )
                            // METH: whose it is, YouTube Music or Spotify, on the cover's corner.
                            entry?.item?.let { item ->
                                Box(
                                    Modifier.size(48.dp),
                                    contentAlignment = Alignment.BottomEnd,
                                ) {
                                    Box(
                                        Modifier.offset(x = 4.dp, y = 4.dp).clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.background).padding(2.dp),
                                    ) {
                                        com.meth.music.ui.components.SourceMark(item.provider, item.sourceName, size = 14.dp)
                                    }
                                }
                            }
                            if (id in picked) Box(
                                Modifier.size(48.dp).clip(RoundedCornerShape(8.dp))
                                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(androidx.compose.material.icons.Icons.Rounded.Check, null, tint = androidx.compose.ui.graphics.Color.White)
                            }
                        }
                    },
                    picked = picked,
                    onTap = { id -> picked = if (id in picked) picked - id else picked + id },
                    rowHeight = 64.dp,
                    onOrder = { order = it },
                )
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

/** METH: the tick over a picked cover, or a faint ring over one that can be picked. */
@Composable
private fun PickMark(picked: Boolean, shape: Shape, modifier: Modifier) {
    val accent = MaterialTheme.colorScheme.primary
    Box(
        modifier = modifier.clip(shape).background(if (picked) accent.copy(alpha = 0.55f) else androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.18f)),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.size(24.dp).clip(CircleShape)
                .background(if (picked) accent else androidx.compose.ui.graphics.Color.Transparent)
                .border(2.dp, androidx.compose.ui.graphics.Color.White, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            if (picked) Icon(androidx.compose.material.icons.Icons.Rounded.Check, null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(16.dp))
        }
    }
}

/** METH: a round action in the pick bar and in Edit order: icon and word, in the theme's chip colours. */
@Composable
private fun PickAction(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tint: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurface,
    fill: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.surfaceVariant,
    onClick: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(CircleShape)
            .background(fill)
            .clickable(onClick = onClick)
            .heightIn(min = 34.dp)
            .padding(horizontal = 12.dp, vertical = 7.dp),
    ) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(5.dp))
        Text(label, style = MaterialTheme.typography.labelLarge, color = tint, maxLines = 1, softWrap = false)
    }
}

/**
 * METH: the Library's bar while picking (a hold on a playlist starts it): how many, Select
 * all, then Download, Add to Liked and Delete, each for everything picked at once.
 */
@Composable
internal fun LibraryPickBar(
    count: Int,
    all: Boolean,
    onAll: (Boolean) -> Unit,
    onDownload: (() -> Unit)?,
    onLike: (() -> Unit)?,
    onDelete: (() -> Unit)?,
    onClose: () -> Unit,
) {
    Column(Modifier.fillMaxWidth().padding(horizontal = PAGE_GUTTER, vertical = 4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(36.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant).clickable(onClick = onClose),
            ) {
                Icon(androidx.compose.material.icons.Icons.Rounded.Close, stringResource(Res.string.library_done), tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(18.dp))
            }
            Spacer(Modifier.width(12.dp))
            Text(
                stringResource(Res.string.library_picked, count.toString()),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.weight(1f),
            )
            KilexChip(
                text = stringResource(if (all) Res.string.library_select_none else Res.string.library_select_all),
                selected = all,
                onClick = { onAll(all) },
            )
        }
        if (count > 0) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(top = 10.dp, bottom = 6.dp),
            ) {
                onDownload?.let { PickAction(androidx.compose.material.icons.Icons.Rounded.Download, stringResource(Res.string.library_pick_download), onClick = it) }
                onLike?.let { PickAction(androidx.compose.material.icons.Icons.Rounded.Favorite, stringResource(Res.string.library_pick_like), onClick = it) }
                onDelete?.let {
                    PickAction(
                        androidx.compose.material.icons.Icons.Rounded.Delete,
                        stringResource(Res.string.library_delete),
                        tint = androidx.compose.ui.graphics.Color(0xFFE5484D),
                        onClick = it,
                    )
                }
            }
        } else {
            Text(
                stringResource(Res.string.library_pick_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp, bottom = 6.dp),
            )
        }
    }
}

/** One line of the grid: [entries] side by side, [columns] wide, empty slots kept so the cards stay one size. */
@Composable
internal fun LibraryGridLine(
    entries: List<LibraryEntry>,
    columns: Int,
    showSource: Boolean,
    onClick: (ShelfItem) -> Unit,
    onLongPress: (ShelfItem) -> Unit,
    picked: Set<String>? = null,
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(com.meth.music.ui.components.LIBRARY_GRID_SPACING),
        modifier = Modifier.fillMaxWidth().padding(horizontal = PAGE_GUTTER, vertical = 8.dp),
    ) {
        entries.forEach { entry ->
            val item = entry.item
            Column(
                horizontalAlignment = if (entry.round) Alignment.CenterHorizontally else Alignment.Start,
                modifier = Modifier
                    .weight(1f)
                    .longPressMenuClickable(onClick = { onClick(item) }, onLongClick = { onLongPress(item) })
                    .contextClick { onLongPress(item) },
            ) {
                Box {
                    val shape = if (entry.round) CircleShape else RoundedCornerShape(10.dp)
                    Artwork(item.thumbnailUrl, shape, Modifier.fillMaxWidth().aspectRatio(1f))
                    if (picked != null && item.browseId != null) PickMark(entry.key in picked, shape, Modifier.fillMaxWidth().aspectRatio(1f))
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    item.title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val noun = stringResource(entry.kind.noun)
                Row(verticalAlignment = Alignment.CenterVertically) {
                if (showSource) {
                    com.meth.music.ui.components.SourceMark(item.provider, item.sourceName, size = 13.dp)
                    Spacer(Modifier.width(5.dp))
                }
                Text(
                    noun,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                }
            }
        }
        repeat(columns - entries.size) { Spacer(Modifier.weight(1f)) }
    }
}

/** A quiet line for a filter that has nothing in it. */
@Composable
internal fun LibraryNothingHere() {
    Text(
        stringResource(Res.string.library_nothing_here),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.fillMaxWidth().padding(horizontal = PAGE_GUTTER, vertical = 32.dp),
    )
}

@Composable
private fun Artwork(url: String?, shape: Shape, modifier: Modifier) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .clip(shape)
            .thumbnailBorder(shape)
            .background(MaterialTheme.colorScheme.surfaceVariant),
    ) {
        if (url == null) {
            Icon(
                BitChordIcons.MusicNote,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                modifier = Modifier.size(22.dp),
            )
        } else {
            AsyncImage(
                model = url.artworkAt(ART_PX),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

private val ROW_ART = 56.dp
private const val ART_PX = 300
