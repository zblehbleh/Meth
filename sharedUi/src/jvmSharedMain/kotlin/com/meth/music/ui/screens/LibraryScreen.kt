package com.meth.music.ui.screens

import androidx.compose.material.icons.rounded.Tune
import com.meth.music.sharedui.resources.*
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.background
import androidx.compose.foundation.Image
import org.jetbrains.compose.resources.stringResource
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.ScrollableDefaults
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import com.meth.music.ui.components.ShelfRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.meth.music.data.YtMusicRepository
import com.meth.music.data.model.HomeShelf
import com.meth.music.data.model.LibraryPage
import com.meth.music.data.model.Provider
import com.meth.music.data.model.only
import com.meth.music.data.model.providers
import com.meth.music.ui.components.LocalSourceBadges
import com.meth.music.ui.components.PillSegmentedControl
import com.meth.music.ui.components.label
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.meth.music.data.model.ShelfItem
import com.meth.music.data.model.UiState
import com.meth.music.data.settings.LibrarySort
import com.meth.music.ui.AppUi
import com.meth.music.ui.icons.BitChordIcons
import com.meth.music.ui.components.LIBRARY_GRID_SPACING
import com.meth.music.ui.components.MessageState
import com.meth.music.ui.components.PAGE_GUTTER
import com.meth.music.ui.components.PullToRefresh
import com.meth.music.ui.components.SHELF_CARD_WIDTH
import com.meth.music.ui.components.libraryGrid
import com.meth.music.ui.components.librarySkeleton

/**
 * The signed-in library: the saved collections — Kilex Music draws them as one list with
 * chips, sort and a grid switch (see KilexLibrary.kt); BitChord drew them as shelves of cards.
 *
 * Deliberately only the collections. This page used to end with two runs of
 * track rows — "Liked Music" and "Songs" — which are two overlapping answers
 * to the same question and read as one list that couldn't make up its mind: a
 * track that stopped being liked didn't leave the page, it moved down it, into
 * a section most people had taken for more of the same. Liked Music is a
 * playlist, and it is reached the way every other playlist here is, by opening
 * its card.
 *
 * The liked list is still fetched — it is what the rest of the app reads a
 * track's rating off (see MainViewModel's `likeStatuses`); it just isn't a
 * second place to browse it.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(
    signedIn: Boolean,
    state: UiState<LibraryPage>,
    listState: LazyListState,
    onShelfItemClick: (ShelfItem) -> Unit,
    onShelfItemLongPress: (ShelfItem) -> Unit,
    /** Kept for the pages that still open a shelf whole; the Library itself is one list now. */
    @Suppress("UNUSED_PARAMETER") onShowAll: (HomeShelf) -> Unit,
    /**
     * The way in to Replay at the head of the page — the row of Replay cards,
     * their placeholders while the history is read, or nothing at all.
     */
    replay: @Composable () -> Unit,
    onSignIn: () -> Unit,
    onRetry: () -> Unit,
    refreshing: Boolean,
    onRefresh: () -> Unit,
    pullState: PullToRefreshState,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues,
    /**
     * The device's folders — downloads, local files, the remote libraries this
     * build supports — drawn as a list under the Replay cards. Built by the
     * app, since which of those exist is the platform's business.
     */
    links: List<LibraryLink>,
    /** The releases kept on this device whole; they join the list as "Downloaded". */
    deviceItems: List<ShelfItem>,
    /** The big "Library" heading; the desktop's pages carry none. */
    showTitle: Boolean = true,
    /** Kilex: the list's order changed from its sort button. */
    onSortChange: (LibrarySort) -> Unit = {},
    /** METH: "Connect Spotify", when its add-on is in but no account is; null hides it. */
    connectCard: (@Composable () -> Unit)? = null,
    /** METH: the floating New button (New playlist, Blend, Import…), bottom right. */
    newButton: (@Composable () -> Unit)? = null,
    /** METH: plays a song of the Songs chip, with the rest of that list after it. */
    onPlaySongs: ((List<com.meth.music.data.model.Song>, Int) -> Unit)? = null,
    /** METH: cards taken out of the Library (Edit order's Delete); null hides Delete. */
    onRemoveItems: ((List<ShelfItem>) -> Unit)? = null,
    /** METH: picked cards downloaded whole; null hides Download. */
    onDownloadItems: ((List<ShelfItem>) -> Unit)? = null,
    /** METH: every song of the picked cards added to Liked; null hides it. */
    onLikeItems: ((List<ShelfItem>) -> Unit)? = null,
) {
    val pinnedPlaylists by AppUi.host.pinnedPlaylists.collectAsStateWithLifecycle()
    val librarySort by AppUi.host.librarySort.collectAsStateWithLifecycle()
    // Kilex: the source filter, offered only when the library holds two services.
    val page = (state as? UiState.Success)?.data
    // METH: just Both, YouTube Music and Spotify. What is on the phone is under the Downloaded
    // chip and the Downloads / Local music rows in every one of them.
    val choices: List<Provider?> = remember(page) {
        val held = page?.providers.orEmpty()
        val services = listOf(Provider.EXTENSION, Provider.YOUTUBE_MUSIC).filter { it in held }
        if (services.size < 2) emptyList() else listOf<Provider?>(null) + services
    }
    // METH (Customise Library): until a source is tapped, the Library opens on the chosen one.
    val startSource = remember { AppUi.host.libraryStartSource.value }
    val startIndex = when (startSource) {
        "youtube" -> choices.indexOf(Provider.YOUTUBE_MUSIC)
        "spotify" -> choices.indexOf(Provider.EXTENSION)
        else -> 0
    }.coerceAtLeast(0)
    var filterIndex by rememberSaveable { mutableIntStateOf(-1) }
    val filter: Provider? = choices.getOrNull(if (filterIndex < 0) startIndex else filterIndex)
    // An extension's filter chip carries its own name ("Spotify"), read off its cards.
    val extensionName = page?.shelves?.firstNotNullOfOrNull { shelf -> shelf.items.firstNotNullOfOrNull { it.sourceName } }
    val showSource = choices.isNotEmpty() && filter == null
    // METH: the service switch and the chips can arrive after the list is shown (Spotify's part
    // loads a moment later). A list keeps its first visible row in place, so the rows that appeared
    // above it were left out of sight and Library opened scrolled. While the listener is still near
    // the top, it goes back to the very top whenever those rows appear.
    androidx.compose.runtime.LaunchedEffect(choices.size, page?.shelves?.size, page == null) {
        if (listState.firstVisibleItemIndex <= 3 && !listState.isScrollInProgress) listState.scrollToItem(0)
    }

    // Kilex: everything saved, as one list — see KilexLibrary.kt.
    // METH (Customise Library): opens on the chip the listener chose (All when none).
    var kind by rememberSaveable {
        mutableStateOf(LibraryKind.entries.firstOrNull { it.name == AppUi.host.libraryStartKind.value })
    }
    val libraryHidden by AppUi.host.libraryHidden.collectAsStateWithLifecycle()
    // METH: under Downloads, YouTube Music's own second chip (Playlists, Podcasts, Songs, Albums).
    var downloadsSub by rememberSaveable { mutableStateOf<LibraryKind?>(null) }
    // METH: grid or list is saved (AppUi.host), so it stays after changing tabs (a listener's report).
    val savedGrid = AppUi.host.libraryGrid?.collectAsStateWithLifecycle()
    var localGrid by rememberSaveable { mutableStateOf(false) }
    val grid = savedGrid?.value ?: localGrid
    val setGrid: (Boolean) -> Unit = { if (savedGrid != null) AppUi.host.setLibraryGrid(it) else localGrid = it }
    // METH: hold a card to pick several (null: not picking), by entry key.
    var picking by remember { mutableStateOf<Set<String>?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }
    // METH: the YouTube Music library's songs (liked and added), for the Songs chip.
    val songs = remember(page, filter) {
        if (page == null || filter == Provider.EXTENSION) emptyList()
        else (page.likedSongs + page.librarySongs).distinctBy { it.videoId }
    }
    val entries: List<LibraryEntry> = remember(page, deviceItems, pinnedPlaylists, filter, songs) {
        val songShelf = HomeShelf(
            LibraryKind.SONGS_SHELF,
            songs.map { ShelfItem(it.title, it.artist, it.thumbnailUrl, it.videoId, null) },
        )
        when {
            page == null -> emptyList()
            // METH: each service keeps every kind it has (albums, artists… not only playlists),
            // and the downloads, so the chips are the same whichever source is picked.
            filter != null -> libraryEntries(page.only(filter, PLAYLISTS).shelves + songShelf, deviceItems, pinnedPlaylists)
            else -> libraryEntries(page.shelves + songShelf, deviceItems, pinnedPlaylists)
        }
    }
    // METH: the phone's folders (Local music, the Downloads folder…) under their own chips.
    val downloadLinks = remember(links) { links.filter { it.item.browseId == DOWNLOADS_FOLDER } }
    val deviceLinks = remember(links) { links.filter { it.item.browseId != DOWNLOADS_FOLDER } }
    val opened by AppUi.host.libraryOpened.collectAsStateWithLifecycle()
    val order by AppUi.host.libraryOrder.collectAsStateWithLifecycle()
    // What's downloaded whole, so its playlist or album carries the mark; a downloaded copy
    // whose original is in the list shows once, as that original with the mark.
    val keptWhole = AppUi.host.downloadedCollectionIds()
    val keptSongs = AppUi.host.downloadedIds()
    fun isKept(item: ShelfItem): Boolean {
        item.videoId?.let { if (it in keptSongs) return true }
        val id = item.browseId ?: return false
        return id in keptWhole || id.removePrefix("VL") in keptWhole || "VL$id" in keptWhole
    }
    // METH: the Downloads chip: everything downloaded, whichever service it came from (a
    // Spotify playlist too), and the downloaded copies of things no longer in the list.
    val downloadedEntries = remember(entries, keptWhole) {
        val listed = entries.mapNotNullTo(HashSet()) { entry -> entry.item.browseId?.takeIf { entry.kind != LibraryKind.DOWNLOADED } }
        entries.filter { entry ->
            when (entry.kind) {
                LibraryKind.SONGS -> false
                LibraryKind.DOWNLOADED -> entry.item.browseId?.let(AppUi.host::downloadedRecordOf)
                    ?.let { it in listed || "VL$it" in listed || it.removePrefix("VL") in listed } != true
                else -> entry.item.browseId?.let { id -> id in keptWhole || id.removePrefix("VL") in keptWhole || "VL$id" in keptWhole } == true
            }
        }
    }
    val kinds = remember(entries, deviceLinks, downloadLinks, downloadedEntries) {
        LibraryKind.CHIP_ORDER.filter { k ->
            when (k) {
                LibraryKind.DEVICE_FILES -> deviceLinks.isNotEmpty()
                LibraryKind.DOWNLOADED -> downloadLinks.isNotEmpty() || downloadedEntries.isNotEmpty()
                else -> entries.any { it.kind == k }
            }
        }
    }
    val activeKind = kind?.takeIf { it in kinds }
    // Every downloaded song, read off the phone when the Downloads chip is opened.
    val downloadedSongs by androidx.compose.runtime.produceState(emptyList<com.meth.music.data.model.Song>(), activeKind, keptSongs.size) {
        value = if (activeKind == LibraryKind.DOWNLOADED) AppUi.host.downloadedSongs() else emptyList()
    }
    val subKinds = remember(downloadedEntries, downloadedSongs) {
        DOWNLOAD_SUBS.filter { sub ->
            if (sub == LibraryKind.SONGS) downloadedSongs.isNotEmpty() else downloadedEntries.any { downloadSubOf(it.kind) == sub }
        }
    }
    val activeSub = downloadsSub?.takeIf { activeKind == LibraryKind.DOWNLOADED && it in subKinds }
    val shownEntries = remember(entries, activeKind, activeSub, librarySort, opened, order, downloadedEntries, downloadedSongs, libraryHidden) {
        val copies = downloadedEntries.filterTo(HashSet()) { it.kind == LibraryKind.DOWNLOADED }
        val picked = when (activeKind) {
            null -> entries.filter { entry ->
                // Songs live under their chip; a downloaded copy of something listed is marked there instead.
                entry.kind != LibraryKind.SONGS && (entry.kind != LibraryKind.DOWNLOADED || entry in copies) &&
                    // METH (Customise Library): artists can be left out of the main list (their chip stays).
                    !(entry.kind == LibraryKind.ARTISTS && "artists" in libraryHidden)
            }
            LibraryKind.DEVICE_FILES -> emptyList()
            LibraryKind.DOWNLOADED -> when (activeSub) {
                null -> downloadedEntries
                // METH: once each; a song listed twice would share a row key and close the app.
                LibraryKind.SONGS -> downloadedSongs.distinctBy { it.videoId }.map {
                    LibraryEntry(ShelfItem(it.title, it.artist, it.thumbnailUrl, it.videoId, null), LibraryKind.SONGS)
                }
                else -> downloadedEntries.filter { downloadSubOf(it.kind) == activeSub }
            }
            else -> entries.filter { it.kind == activeKind }
        }
        picked.sortedFor(librarySort, opened, order)
    }
    val pickable = remember(shownEntries) { shownEntries.filter { it.item.browseId != null && it.kind != LibraryKind.SONGS } }
    val pickedItems = picking?.let { keys -> pickable.filter { it.key in keys }.map { it.item } }.orEmpty()
    if (confirmDelete && onRemoveItems != null) {
        com.meth.music.ui.components.MethAlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(stringResource(Res.string.library_delete_title, pickedItems.size.toString())) },
            text = { Text(stringResource(Res.string.library_delete_body)) },
            confirmButton = {
                androidx.compose.material3.TextButton(onClick = {
                    onRemoveItems(pickedItems)
                    confirmDelete = false
                    picking = null
                }) { Text(stringResource(Res.string.library_delete), color = Color(0xFFE5484D)) }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(onClick = { confirmDelete = false }) { Text(stringResource(Res.string.cancel)) }
            },
        )
    }
    val canCreate = activeKind == null || activeKind == LibraryKind.PLAYLISTS
    var editing by remember { mutableStateOf(false) }
    if (editing) {
        EditOrderSheet(
            entries = shownEntries.filter { it.kind != LibraryKind.SONGS },
            onDone = { ids ->
                AppUi.host.setLibraryOrder(ids)
                onSortChange(LibrarySort.CUSTOM)
                editing = false
            },
            onRemove = onRemoveItems,
            onDownload = onDownloadItems,
            onLike = onLikeItems,
            onDismiss = { editing = false },
        )
    }
    // METH: an open from here is remembered, for the "Recently opened" sort; a song plays.
    // METH: Library search (the top bar's magnifier). Searches everything the Library holds,
    // whichever service or chip is picked: every kind, the library songs, downloads, folders.
    val searchOpen by LibrarySearch.open.collectAsStateWithLifecycle()
    val searchQuery by LibrarySearch.query.collectAsStateWithLifecycle()
    val allSongs = remember(page) {
        if (page == null) emptyList() else (page.likedSongs + page.librarySongs).distinctBy { it.videoId }
    }
    val searchEntries = remember(page, deviceItems, pinnedPlaylists, allSongs, searchQuery, searchOpen) {
        if (!searchOpen || page == null || searchQuery.isBlank()) emptyList()
        else {
            val songShelf = HomeShelf(
                LibraryKind.SONGS_SHELF,
                allSongs.map { ShelfItem(it.title, it.artist, it.thumbnailUrl, it.videoId, null) },
            )
            libraryEntries(page.shelves + songShelf, deviceItems, pinnedPlaylists)
                .filter { it.item.matchesLibrarySearch(searchQuery) }
        }
    }
    val searchLinks = remember(links, searchQuery, searchOpen) {
        if (!searchOpen || searchQuery.isBlank()) emptyList() else links.filter { it.item.matchesLibrarySearch(searchQuery) }
    }

    val openEntry: (ShelfItem) -> Unit = { item ->
        val playable = if (activeSub == LibraryKind.SONGS) downloadedSongs else songs
        val songIndex = item.videoId?.let { id -> playable.indexOfFirst { it.videoId == id } } ?: -1
        if (item.browseId == null && songIndex >= 0 && onPlaySongs != null) {
            onPlaySongs(playable, songIndex)
        } else {
            item.browseId?.let(AppUi.host::noteLibraryOpened)
            onShelfItemClick(item)
        }
    }

    PullToRefresh(
        refreshing = refreshing,
        onRefresh = onRefresh,
        state = pullState,
        modifier = modifier,
    ) {
      CompositionLocalProvider(LocalSourceBadges provides showSource) {
       BoxWithConstraints(Modifier.fillMaxSize()) {
        // METH: three across on a phone (six on a wide screen), the size Radio's mixes are.
        val columns = if (maxWidth >= 600.dp) 6 else 3
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = contentPadding,
        ) {
            if (showTitle && !AppUi.host.titlesInTopBar) {
                item {
                    Text(
                        text = stringResource(Res.string.library),
                        style = MaterialTheme.typography.displayLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.padding(horizontal = PAGE_GUTTER, vertical = 8.dp),
                    )
                }
            }
            if (searchOpen) {
                item(key = "meth:library-search") {
                    LibrarySearchBar(searchQuery, onQuery = { LibrarySearch.query.value = it })
                }
                if (searchLinks.isNotEmpty()) {
                    item(key = "meth:search-links") { LibraryLinkList(links = searchLinks, onClick = onShelfItemClick) }
                }
                if (searchEntries.isNotEmpty()) {
                    entryItems(
                        entries = searchEntries,
                        grid = false,
                        columns = columns,
                        showSource = choices.isNotEmpty(),
                        pinned = pinnedPlaylists,
                        onClick = { item ->
                            // A library song plays with the other found songs after it.
                            val found = searchEntries.filter { it.kind == LibraryKind.SONGS }
                                .mapNotNull { e -> allSongs.firstOrNull { it.videoId == e.item.videoId } }
                            val at = item.videoId?.let { id -> found.indexOfFirst { it.videoId == id } } ?: -1
                            if (item.browseId == null && at >= 0 && onPlaySongs != null) onPlaySongs(found, at)
                            else {
                                item.browseId?.let(AppUi.host::noteLibraryOpened)
                                onShelfItemClick(item)
                            }
                        },
                        onLongPress = onShelfItemLongPress,
                        kept = { isKept(it) },
                    )
                } else if (searchQuery.isNotBlank() && searchLinks.isEmpty()) {
                    item(key = "meth:search-none") { LibraryNothingHere() }
                }
                return@LazyColumn
            }
            if (choices.isNotEmpty()) {
                item(key = "kilex:source-filter") {
                    // METH: the very switch Radio has — Both (both logos), YouTube, Spotify —
                    // with Customise (Edit order) beside it, as on Radio and Explore.
                    androidx.compose.foundation.layout.Row(verticalAlignment = Alignment.CenterVertically) {
                    androidx.compose.foundation.layout.Box(Modifier.weight(1f)) {
                    com.meth.music.ui.components.ServiceSwitch(
                        extensionName = extensionName ?: "Spotify",
                        onExtension = filter == Provider.EXTENSION,
                        onChange = { toExtension ->
                            filterIndex = choices.indexOf(if (toExtension) Provider.EXTENSION else Provider.YOUTUBE_MUSIC).coerceAtLeast(0)
                            kind = null
                        },
                        both = filter == null,
                        onBoth = { filterIndex = 0; kind = null },
                        bothLabel = stringResource(Res.string.meth_both),
                    )
                    }
                    if (activeKind != LibraryKind.SONGS && activeKind != LibraryKind.DEVICE_FILES) {
                        androidx.compose.material3.IconButton(onClick = { editing = true }, modifier = Modifier.padding(end = 8.dp, bottom = 14.dp)) {
                            androidx.compose.material3.Icon(
                                androidx.compose.material.icons.Icons.Rounded.Tune,
                                contentDescription = stringResource(Res.string.library_edit_order),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    }
                }
            }
            if (kinds.size > 1) {
                item(key = "kilex:kinds") {
                    LibraryKindChips(
                        kinds = kinds,
                        selected = activeKind,
                        onSelect = { kind = it; downloadsSub = null; picking = null },
                        modifier = Modifier.padding(bottom = 6.dp),
                        subKinds = if (activeKind == LibraryKind.DOWNLOADED) subKinds else emptyList(),
                        sub = activeSub,
                        onSub = { downloadsSub = it; picking = null },
                    )
                }
            }
            connectCard?.let { card -> item(key = "meth:connect") { card() } }
            // Kilex: Replay ("your listening, looked back on") lives on the History page now.
            // METH: sort and list/grid sit up here, over the Downloads and Local music rows.
            if (signedIn && state is UiState.Success && picking != null) {
                item(key = "kilex:toolbar") {
                    LibraryPickBar(
                        count = pickedItems.size,
                        all = pickedItems.size == pickable.size && pickable.isNotEmpty(),
                        onAll = { all -> picking = if (all) emptySet() else pickable.mapTo(HashSet()) { it.key } },
                        onDownload = onDownloadItems?.let { act -> { act(pickedItems); picking = null } },
                        onLike = onLikeItems?.let { act -> { act(pickedItems); picking = null } },
                        onDelete = onRemoveItems?.let { { confirmDelete = true } },
                        onClose = { picking = null },
                    )
                }
            } else if (signedIn && state is UiState.Success) {
                item(key = "kilex:toolbar") {
                    LibraryToolbar(
                        sort = librarySort,
                        onSort = onSortChange,
                        grid = grid,
                        onGrid = setGrid,
                        // Only when there is no source switch row (no extension): that row has its own
                        // Customise button, and two of them side by side was a duplicate.
                        onEdit = { editing = true }.takeIf {
                            choices.isEmpty() && activeKind != LibraryKind.SONGS && activeKind != LibraryKind.DEVICE_FILES
                        },
                    )
                }
            }
            val shownLinks = when (activeKind) {
                null -> links
                LibraryKind.DOWNLOADED -> downloadLinks
                LibraryKind.DEVICE_FILES -> deviceLinks
                else -> emptyList()
            }
            // Downloaded songs are under their own chip, not the folder row.
            val linksHere = if (activeSub != null) emptyList() else shownLinks
            if (linksHere.isNotEmpty()) {
                // METH: in grid mode the folders are tiles like the rest.
                item(key = "links") {
                    if (grid) LibraryLinkGrid(linksHere, columns, onShelfItemClick)
                    else LibraryLinkList(links = linksHere, onClick = onShelfItemClick)
                }
            }
            if (!signedIn) {
                deviceEntries(deviceItems, pinnedPlaylists).takeIf { it.isNotEmpty() }?.let { downloaded ->
                    entryItems(downloaded, grid, columns, showSource = false, pinnedPlaylists, openEntry, onShelfItemLongPress)
                }
                item {
                    MessageState(
                        message = stringResource(Res.string.library_sign_in_description),
                        actionLabel = stringResource(Res.string.sign_in),
                        onAction = onSignIn,
                    )
                }
                return@LazyColumn
            }
            if (state !is UiState.Success) {
                when (state) {
                    is UiState.Error -> item {
                        MessageState(state.message, actionLabel = stringResource(Res.string.retry), onAction = onRetry)
                    }
                    else -> librarySkeleton()
                }
                return@LazyColumn
            }
            if (shownEntries.isEmpty()) {
                if (linksHere.isEmpty()) item(key = "kilex:empty") { LibraryNothingHere() }
            } else {
                // METH: a hold starts picking (the three dots keep the menu); while picking, a tap picks.
                val pickNow = picking
                val toggle: (LibraryEntry) -> Unit = { entry ->
                    val now = picking.orEmpty()
                    picking = if (entry.key in now) now - entry.key else now + entry.key
                }
                entryItems(
                    entries = shownEntries,
                    grid = grid,
                    columns = columns,
                    showSource = showSource,
                    pinned = pinnedPlaylists,
                    onClick = { item ->
                        val entry = pickable.firstOrNull { it.item === item }
                        if (pickNow != null && entry != null) toggle(entry) else openEntry(item)
                    },
                    onLongPress = { item ->
                        val entry = pickable.firstOrNull { it.item === item }
                        if (entry != null) toggle(entry) else onShelfItemLongPress(item)
                    },
                    kept = ::isKept,
                    onMore = onShelfItemLongPress,
                    picked = pickNow,
                )
            }
        }
        // METH: the button places itself above the bars at the foot of the screen.
        if (canCreate) newButton?.let { button -> Box(Modifier.align(Alignment.BottomEnd)) { button() } }
       }
      }
    }
}

private fun deviceEntries(deviceItems: List<ShelfItem>, pinned: List<String>) =
    libraryEntries(emptyList(), deviceItems, pinned)

/** Kilex: [entries] as rows, or as lines of [columns] cards. */
private fun LazyListScope.entryItems(
    entries: List<LibraryEntry>,
    grid: Boolean,
    columns: Int,
    showSource: Boolean,
    pinned: List<String>,
    onClick: (ShelfItem) -> Unit,
    onLongPress: (ShelfItem) -> Unit,
    kept: (ShelfItem) -> Boolean = { false },
    onMore: (ShelfItem) -> Unit = onLongPress,
    picked: Set<String>? = null,
) {
    if (grid) {
        val lines = entries.chunked(columns)
        items(lines.size, key = { "line:" + lines[it].first().key }) { index ->
            LibraryGridLine(lines[index], columns, showSource, onClick, onLongPress, picked)
        }
    } else {
        items(entries, key = { it.key }) { entry ->
            LibraryEntryRow(
                entry = entry,
                showSource = showSource,
                pinned = entry.item.browseId != null && entry.item.browseId in pinned,
                downloaded = kept(entry.item),
                onClick = { onClick(entry.item) },
                onLongPress = { onLongPress(entry.item) },
                onMore = { onMore(entry.item) },
                picked = picked?.let { entry.key in it },
            )
        }
    }
}

/** METH: the Downloads chip's own filters, in YouTube Music's order. */
private val DOWNLOAD_SUBS = listOf(LibraryKind.PLAYLISTS, LibraryKind.PODCASTS, LibraryKind.SONGS, LibraryKind.ALBUMS)

/** Which Downloads filter an entry falls under: mixes and downloaded copies are playlists. */
private fun downloadSubOf(kind: LibraryKind): LibraryKind = when (kind) {
    LibraryKind.MIXES, LibraryKind.DOWNLOADED -> LibraryKind.PLAYLISTS
    else -> kind
}

/** METH: the folders (Downloads, Local music…) as grid tiles, when the Library is a grid. */
@Composable
private fun LibraryLinkGrid(links: List<LibraryLink>, columns: Int, onClick: (ShelfItem) -> Unit) {
    Column(Modifier.padding(bottom = 6.dp)) {
        links.chunked(columns).forEach { line ->
            Row(
                horizontalArrangement = Arrangement.spacedBy(LIBRARY_GRID_SPACING),
                modifier = Modifier.fillMaxWidth().padding(horizontal = PAGE_GUTTER, vertical = 8.dp),
            ) {
                line.forEach { link ->
                    Column(Modifier.weight(1f).clickable { onClick(link.item) }) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    androidx.compose.ui.graphics.Brush.linearGradient(
                                        listOf(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.tertiary),
                                    ),
                                ),
                        ) {
                            if (link.logo != null) {
                                Icon(painterResource(link.logo), null, tint = Color.White, modifier = Modifier.size(32.dp))
                            } else {
                                Icon(link.icon, null, tint = Color.White, modifier = Modifier.size(32.dp))
                            }
                        }
                        Spacer(Modifier.size(8.dp))
                        Text(
                            link.item.title,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = androidx.compose.ui.text.font.FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        link.item.subtitle.takeIf { it.isNotBlank() }?.let {
                            Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
                repeat(columns - line.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

/** One of the Library's folder rows: the page [item] opens, behind [icon]. */
/** [logo], when set, is drawn in place of [icon] — a service's own mark. */
data class LibraryLink(val item: ShelfItem, val icon: ImageVector, val logo: DrawableResource? = null)

/**
 * The folders as a plain list — icon, name, chevron, hairlines between — the
 * way a music app's library has always opened, rather than as cards that all
 * look alike because none of them has artwork.
 */
@Composable
private fun LibraryLinkList(links: List<LibraryLink>, onClick: (ShelfItem) -> Unit) {
    // Kilex: each folder (Downloads, Local music…) as a row like the playlists under it — a
    // square tile for artwork, the name, what it is — so the Library reads as one list.
    Column(Modifier.padding(bottom = 6.dp)) {
        links.forEach { link ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onClick(link.item) }
                    .padding(horizontal = PAGE_GUTTER, vertical = 6.dp),
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(LINK_TILE)
                        .clip(RoundedCornerShape(8.dp))
                        .background(
                            androidx.compose.ui.graphics.Brush.linearGradient(
                                listOf(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.tertiary),
                            ),
                        ),
                ) {
                    if (link.logo != null) {
                        Icon(
                            painter = painterResource(link.logo),
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(LINK_ICON_SIZE),
                        )
                    } else {
                        Icon(
                            imageVector = link.icon,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(LINK_ICON_SIZE),
                        )
                    }
                }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = link.item.title,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = androidx.compose.ui.text.font.FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    link.item.subtitle.takeIf { it.isNotBlank() }?.let { subtitle ->
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

private val LINK_TILE = 56.dp
private val LINK_ICON_SIZE = 24.dp
private val LINK_ICON_GAP = 16.dp

/** A Library shelf's preview row never swipes past this many cards. */
private const val LIBRARY_ROW_MAX_ITEMS = 5

/**
 * A Library shelf: a sideways-scrolling row of [SHELF_CARD_WIDTH] cards, the
 * same as every other shelf, but stopped at [LIBRARY_ROW_MAX_ITEMS] rather
 * than left to run the shelf's whole length — with a "Show all" beside the
 * title whenever there's more than that, opening the rest as a
 * vertically-scrolling grid instead. See [LibraryGridPage].
 *
 * [leadingCard], if given, occupies the first slot and counts against that
 * cap — see [PlaylistShelf].
 */
@Composable
internal fun LibraryGridShelf(
    shelf: HomeShelf,
    onItemClick: (ShelfItem) -> Unit,
    onItemLongPress: (ShelfItem) -> Unit,
    onShowAll: () -> Unit,
    leadingCard: (@Composable () -> Unit)? = null,
    trailingCard: (@Composable () -> Unit)? = null,
    pinnedPlaylists: List<String> = emptyList(),
) {
    val extraCount = (if (leadingCard != null) 1 else 0) + (if (trailingCard != null) 1 else 0)
    val visibleItems = shelf.items.take((LIBRARY_ROW_MAX_ITEMS - extraCount).coerceAtLeast(0))
    val cardKeys = remember(visibleItems) { shelfCardKeys(visibleItems) }
    Column(Modifier.padding(bottom = 26.dp)) {
        SectionHeader(
            title = shelf.title,
            subtitle = shelf.subtitle,
            onShowAll = onShowAll.takeIf { shelf.items.size + extraCount > LIBRARY_ROW_MAX_ITEMS },
        )
        ShelfRow(
            contentPadding = PaddingValues(horizontal = PAGE_GUTTER),
            horizontalArrangement = Arrangement.spacedBy(LIBRARY_GRID_SPACING),
            flingBehavior = ScrollableDefaults.flingBehavior(),
        ) {
            leadingCard?.let { card -> item(key = "leading") { card() } }
            items(visibleItems.size, key = { cardKeys[it] }) { index ->
                val item = visibleItems[index]
                ShelfCard(
                    item = item,
                    onClick = { onItemClick(item) },
                    onLongPress = { onItemLongPress(item) },
                    isPinned = item.browseId != null && item.browseId in pinnedPlaylists,
                )
            }
            trailingCard?.let { card -> item(key = "trailing") { card() } }
        }
    }
}

/**
 * One key per card in a shelf row, unique however the cards repeat. A lazy row
 * throws on a key it has seen twice, and two cards can share a browse id (a
 * shelf that lists one twice) or, with none, a title. Prefixed so no card's
 * key can be the row's "leading" or "trailing" card's.
 */
internal fun shelfCardKeys(items: List<ShelfItem>): List<String> {
    val seen = HashMap<String, Int>()
    return items.map { item ->
        val base = "card:" + (item.browseId ?: item.videoId ?: item.title)
        val count = (seen[base] ?: 0) + 1
        seen[base] = count
        if (count == 1) base else "$base#$count"
    }
}

/**
 * Everything a Library shelf's "Show all" opens onto — the same cards, at the
 * same [libraryGrid] width, run down the screen instead of stopping at one row.
 */
@Composable
fun LibraryGridPage(
    shelf: HomeShelf,
    gridState: LazyGridState,
    onItemClick: (ShelfItem) -> Unit,
    onItemLongPress: (ShelfItem) -> Unit,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
    onNewPlaylist: (() -> Unit)? = null,
) {
    // Re-read live rather than trusting [shelf] to already be sorted: this page
    // is opened from a snapshot (see `AppRoute.LibraryShowAll`), and a
    // pin toggled from this page's own long-press menu must move the card
    // immediately rather than waiting for the row underneath to be revisited.
    val pinnedPlaylists by AppUi.host.pinnedPlaylists.collectAsStateWithLifecycle()
    val librarySort by AppUi.host.librarySort.collectAsStateWithLifecycle()
    // Pinning wins over the default order, but an explicit sort is a stronger,
    // more deliberate signal than a pin and is left to reorder the whole grid,
    // pinned cards included.
    val sortedShelf = shelf.pinnedFirst(pinnedPlaylists).sortedForLibrary(librarySort)
    BoxWithConstraints(modifier.fillMaxSize()) {
        val grid = libraryGrid(maxWidth - PAGE_GUTTER * 2)
        LazyVerticalGrid(
            columns = GridCells.Fixed(grid.columns),
            state = gridState,
            contentPadding = contentPadding,
            horizontalArrangement = Arrangement.spacedBy(LIBRARY_GRID_SPACING),
            verticalArrangement = Arrangement.spacedBy(20.dp),
            modifier = Modifier.padding(horizontal = PAGE_GUTTER),
        ) {
            if (onNewPlaylist != null) {
                item(key = "leading") {
                    NewShelfCard(
                        icon = BitChordIcons.Plus,
                        label = stringResource(Res.string.new_playlist),
                        subtitle = stringResource(Res.string.saved_to_youtube_music),
                        onClick = onNewPlaylist,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
            // METH: a card listed twice (same id, or same name with no id) would share a key and
            // close the app; it shows once.
            items(sortedShelf.items.distinctBy { it.browseId ?: it.videoId ?: it.title }, key = { it.browseId ?: it.videoId ?: it.title }) { item ->
                ShelfCard(
                    item = item,
                    onClick = { onItemClick(item) },
                    onLongPress = { onItemLongPress(item) },
                    modifier = Modifier.fillMaxWidth(),
                    isPinned = item.browseId != null && item.browseId in pinnedPlaylists,
                )
            }
        }
    }
}

/**
 * Moves whichever of this shelf's cards are in [pinned] to the front, in the
 * order they were pinned, leaving everything else in its existing order behind
 * them.
 *
 * A no-op on any shelf that isn't Playlists: [pinned] only ever holds playlist
 * browse ids, so an album or artist shelf never has a card that matches.
 */
private fun HomeShelf.pinnedFirst(pinned: List<String>): HomeShelf {
    if (pinned.isEmpty()) return this
    val byId = items.filter { it.browseId != null }.associateBy { it.browseId }
    val pinnedItems = pinned.mapNotNull { byId[it] }
    if (pinnedItems.isEmpty()) return this
    val pinnedSet = pinnedItems.toSet()
    return copy(items = pinnedItems + items.filter { it !in pinnedSet })
}

/**
 * A card's title is all a Library shelf carries, so [LibrarySort.DEFAULT] is
 * the only option that isn't alphabetical — everything else sorts on it.
 */
private fun HomeShelf.sortedForLibrary(sort: LibrarySort): HomeShelf = when (sort) {
    LibrarySort.DEFAULT -> this
    LibrarySort.TITLE_ASC -> copy(items = items.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.title }))
    LibrarySort.TITLE_DESC -> copy(
        items = items.sortedWith(compareByDescending(String.CASE_INSENSITIVE_ORDER) { it.title }),
    )
    LibrarySort.RECENTLY_OPENED -> {
        val opened = AppUi.host.libraryOpened.value
        copy(items = items.sortedByDescending { item -> item.browseId?.let(opened::get) ?: 0L })
    }
    LibrarySort.CREATOR -> copy(
        items = items.sortedWith(compareBy<ShelfItem, String>(String.CASE_INSENSITIVE_ORDER) { it.subtitle }.thenBy(String.CASE_INSENSITIVE_ORDER) { it.title }),
    )
    LibrarySort.CUSTOM -> {
        val at = AppUi.host.libraryOrder.value.withIndex().associate { it.value to it.index }
        copy(items = items.sortedBy { item -> item.browseId?.let(at::get) ?: Int.MAX_VALUE })
    }
}

/** METH: the Downloads folder's row, which sits under the Downloads chip. */
private const val DOWNLOADS_FOLDER = "local:downloads"

/** The library feed whose cards are the account's own — see [PlaylistShelf]. */
private const val PLAYLISTS = YtMusicRepository.PLAYLISTS_SHELF
