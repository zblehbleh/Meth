package com.meth.music.ui.components

import com.meth.music.ui.icons.SfIcons
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.meth.music.R
import com.meth.music.data.model.BrowseType
import com.meth.music.data.model.Song
import com.meth.music.data.model.UserPlaylist
import com.meth.music.download.DownloadState
import com.meth.music.download.Downloads

/**
 * The album or playlist a long-press is acting on.
 *
 * Deliberately not one of the browse models: every surface in the app describes
 * a release with a different type — a [com.meth.music.data.model.ShelfItem]
 * on the home feed, a [com.meth.music.data.model.BrowseItem] in search, a
 * [com.meth.music.data.model.DetailPage] on the page itself, a plain album
 * name on the Local Music tab — and the menu needs the same five things from
 * all of them.
 */
data class BrowseTarget(
    /**
     * What to fetch the track list with, or null when there is nothing to
     * fetch: a Local Music album is a grouping of rows already on screen, not
     * a page anything can be asked for.
     */
    val browseId: String?,
    val title: String,
    val subtitle: String,
    val thumbnailUrl: String? = null,
    val type: BrowseType = BrowseType.OTHER,
    /**
     * The tracks already in hand. Empty for a card whose page was never
     * opened — the queue actions then fetch the listing themselves, which is
     * why they are offered either way.
     */
    val songs: List<Song> = emptyList(),
    /**
     * Set when this is one of the account's own playlists, which is the only
     * case where renaming and deleting are things that can be done to it.
     *
     * Filled in where the menu is raised rather than by whatever built the
     * target: only the playlist's own page states who made it, so for a card
     * this has to be sent for and arrives after the menu is already up. Left
     * null by every caller, and null is also the honest answer while the
     * question is still out.
     */
    val playlist: UserPlaylist? = null,
    /**
     * False when the menu was opened from the page it would otherwise navigate
     * to — the release page's own overflow. Play, Shuffle and Open are already
     * on that page, so there they are left off the menu.
     */
    val fromCard: Boolean = true,
    /**
     * The id this release is recorded under in [com.meth.music.download.Downloads.collections],
     * when it was downloaded whole — set so [onDelete] in the caller can offer
     * "Delete download" alongside (or instead of) deleting the account's own
     * copy.
     *
     * Left for the caller to resolve rather than derived here: a card off the
     * Local Music screen has no browse id to derive it from at all (see
     * `albumEntries` in `LocalMusicScreen`), while a real page's id needs
     * `Downloads.recordIdOf` run on it first for a downloaded playlist. Both are
     * questions about the download record, not about what this menu is.
     */
    val downloadId: String? = null,
)

/**
 * METH: the menu for an album, playlist or artist card, in the same two shapes as a song's
 * ([SongMenuLayout]): the popup a held card lifts (Play, Shuffle and Share on top, the queue rows,
 * then More…) and the full sheet the page's ⋯ and More… open (the cover on top, three tiles,
 * then every action in rounded groups, the red ones last).
 *
 * Every action is optional, and which ones a caller passes is how the same menu serves a card
 * on the home feed and the page that card opens. A card has no other way to play its album
 * without navigating to it, so it gets Play and Shuffle; the page's own header already carries
 * both, so there they are null and its tiles are the queue rows instead.
 *
 * Deleting asks a second time, in place: a playlist is the one thing here whose loss can't be
 * undone by tapping the same row again.
 */
@Composable
fun BrowseActionsMenu(
    target: BrowseTarget,
    onPlayNext: () -> Unit,
    onAddToQueue: () -> Unit,
    modifier: Modifier = Modifier,
    /** True for the popup a hold lifts; false for the full sheet. */
    quick: Boolean = false,
    /** The popup's last row: opens the full sheet in its place. */
    onMore: (() -> Unit)? = null,
    /** Closes the sheet (its X). */
    onClose: (() -> Unit)? = null,
    onPlay: (() -> Unit)? = null,
    onShuffle: (() -> Unit)? = null,
    onAddToPlaylists: (() -> Unit)? = null,
    /** METH: likes every song in it, on the service chosen for likes (Sources). */
    onLikeAll: (() -> Unit)? = null,
    /** Null where the menu was opened from the page it would navigate to. */
    onOpen: (() -> Unit)? = null,
    onDownloadAll: (() -> Unit)? = null,
    /** Shares the release's own link. Null for anything with no such link. */
    onShare: (() -> Unit)? = null,
    /** Pinning only touches what sits at the top of this device's Library. Playlists only. */
    isPinned: Boolean = false,
    onTogglePin: (() -> Unit)? = null,
    onRename: ((String) -> Unit)? = null,
    /** Opens the reorder page for one of the account's own playlists. */
    onReorder: (() -> Unit)? = null,
    /** METH: invite friends to add to this playlist (your own only). */
    onInvite: (() -> Unit)? = null,
    /** METH: a new cover from the phone's pictures (your own Spotify playlists). */
    onChangeCover: ((android.net.Uri) -> Unit)? = null,
    onDelete: (() -> Unit)? = null,
    /** Removes the files this release was downloaded as, when it was downloaded whole. */
    onDeleteDownload: (() -> Unit)? = null,
) {
    var renaming by remember { mutableStateOf(false) }
    var confirmingDelete by remember { mutableStateOf(false) }
    var confirmingDeleteDownload by remember { mutableStateOf(false) }

    val playlist = target.playlist
    if (!quick && renaming && playlist != null && onRename != null && onChangeCover != null) {
        // METH: Spotify's own "Edit details": the cover and the name together, one Save.
        EditDetailsForm(
            playlist = playlist,
            coverUrl = playlist.thumbnailUrl ?: target.thumbnailUrl,
            onBack = { renaming = false },
            onSave = { name, cover ->
                if (name != null) onRename(name)
                if (cover != null) onChangeCover(cover)
            },
            modifier = modifier,
        )
        return
    }
    if (!quick && renaming && playlist != null && onRename != null) {
        RenamePlaylistForm(
            playlist = playlist,
            onBack = { renaming = false },
            onRename = onRename,
            modifier = modifier,
        )
        return
    }

    @Composable
    fun DownloadAllRow() {
        val download = onDownloadAll ?: return
        // Saying which of the three it is: waiting, already on the phone, or not yet. Only the
        // tracks this release asked for count, and a failure is not a wait.
        val active by Downloads.active.collectAsStateWithLifecycle()
        val requested by Downloads.requested.collectAsStateWithLifecycle()
        val saved by Downloads.saved.collectAsStateWithLifecycle()
        val waiting = target.browseId?.let { requested[it] }.orEmpty().any { id ->
            when (active[id]) {
                is DownloadState.Queued, is DownloadState.Running -> true
                else -> false
            }
        }
        val ids = remember(target.songs) { target.songs.mapTo(HashSet()) { it.videoId } }
        val downloaded = !waiting && ids.isNotEmpty() && ids.all { it in saved }
        ActionRow(
            icon = when {
                waiting -> SfIcons.Clock
                downloaded -> SfIcons.Downloaded
                else -> SfIcons.Download
            },
            label = stringResource(R.string.download_all),
            value = when {
                waiting -> stringResource(R.string.downloading)
                downloaded -> stringResource(R.string.downloaded)
                else -> null
            },
            onClick = download,
        )
    }

    // ---- The popup a hold lifts: the sheet's own parts, only the most used ----
    if (quick) {
        Column(modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
            val save = onAddToPlaylists
            if (onPlay != null || onShuffle != null || save != null || onShare != null) {
                MethTiles {
                    onPlay?.let { MethTile(SfIcons.Play, stringResource(R.string.play), onClick = it) }
                    onShuffle?.let { MethTile(SfIcons.Shuffle, stringResource(R.string.shuffle), onClick = it) }
                    if (save != null) {
                        MethTile(SfIcons.AddToPlaylist, stringResource(R.string.meth_save_to_playlist), onClick = save)
                    } else {
                        onShare?.let { MethTile(SfIcons.Share, stringResource(R.string.share), onClick = it) }
                    }
                }
            }
            MethGroup {
                ActionRow(SfIcons.PlayNext, stringResource(R.string.play_next), onClick = onPlayNext)
                ActionRow(SfIcons.PlayLast, stringResource(R.string.add_to_queue), onClick = onAddToQueue)
                DownloadAllRow()
                if (save != null) onShare?.let { ActionRow(SfIcons.Share, stringResource(R.string.share), onClick = it) }
            }
            onMore?.let {
                MethGroup { ActionRow(SfIcons.Miscellaneous, stringResource(R.string.meth_more_actions), onClick = it) }
            }
        }
        return
    }

    // ---- The full sheet ----
    val isArtist = target.type == BrowseType.ARTIST && target.title.isNotBlank()
    val blocked by com.meth.music.data.settings.AppSettings.blockedArtists.collectAsStateWithLifecycle()
    val artistOff = isArtist && blocked.any { it.equals(target.title.trim(), ignoreCase = true) }
    Column(modifier.fillMaxWidth()) {
        MethItemHeader(
            artwork = target.thumbnailUrl,
            title = target.title,
            subtitle = target.subtitle,
            onClose = onClose ?: {},
            round = target.type == BrowseType.ARTIST,
        )
        // On a card: Play, Shuffle, Share. On the page itself (which has Play and Shuffle
        // already): Play next, Add to queue, Share.
        val queueInTiles = onPlay == null && onShuffle == null
        MethTiles {
            if (queueInTiles) {
                MethTile(SfIcons.PlayNext, stringResource(R.string.play_next), onClick = onPlayNext)
                MethTile(SfIcons.PlayLast, stringResource(R.string.add_to_queue), onClick = onAddToQueue)
            } else {
                onPlay?.let { MethTile(SfIcons.Play, stringResource(R.string.play), onClick = it) }
                onShuffle?.let { MethTile(SfIcons.Shuffle, stringResource(R.string.shuffle), onClick = it) }
            }
            onShare?.let { MethTile(SfIcons.Share, stringResource(R.string.share), onClick = it) }
        }
        MethGroup {
            if (!queueInTiles) {
                ActionRow(SfIcons.PlayNext, stringResource(R.string.play_next), onClick = onPlayNext)
                ActionRow(SfIcons.PlayLast, stringResource(R.string.add_to_queue), onClick = onAddToQueue)
            }
            DownloadAllRow()
            onLikeAll?.let { ActionRow(SfIcons.Star, stringResource(R.string.meth_like_all), onClick = it) }
            onAddToPlaylists?.let { ActionRow(SfIcons.AddToPlaylist, stringResource(R.string.meth_add_to_a_playlist), onClick = it) }
        }
        // Yours to change.
        MethGroup {
            if (onRename != null) {
                // METH: with a cover that can change too, it's one "Edit details" form.
                ActionRow(SfIcons.Pencil, stringResource(if (onChangeCover != null) R.string.meth_edit_details else R.string.rename)) {
                    renaming = true
                }
            }
            onReorder?.let { ActionRow(SfIcons.Reorder, stringResource(R.string.reorder_songs), onClick = it) }
            onInvite?.let { ActionRow(SfIcons.Person, stringResource(R.string.meth_invite_collaborators), onClick = it) }
            onChangeCover?.takeIf { onRename == null }?.let { change ->
                val pick = androidx.activity.compose.rememberLauncherForActivityResult(
                    androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia(),
                ) { uri -> uri?.let(change) }
                ActionRow(SfIcons.Appearance, stringResource(R.string.meth_change_cover), onClick = {
                    pick.launch(
                        androidx.activity.result.PickVisualMediaRequest(
                            androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia.ImageOnly,
                        ),
                    )
                })
            }
        }
        MethGroup {
            onTogglePin?.let { ActionRow(SfIcons.Pin, stringResource(if (isPinned) R.string.unpin else R.string.pin), onClick = it) }
            onOpen?.let { ActionRow(SfIcons.Open, target.type.localizedOpenLabel(), onClick = it) }
            // METH: opened from a Home row: hide it from Home (Undo shows on Home for a few seconds).
            val homeId = target.browseId?.takeIf { com.meth.music.ui.screens.HomeHide.menuIsFromHome(it) }
            if (homeId != null) ActionRow(SfIcons.VisibilityOff, stringResource(R.string.meth_remove_from_home), onClick = {
                com.meth.music.ui.screens.HomeHide.remove(homeId)
                onClose?.invoke()
            })
        }
        // Red, last. Deleting asks first, in a small pop-up.
        MethGroup {
            if (isArtist) DontPlayArtistRow(target.title)
            if (onDelete != null) {
                ActionRow(SfIcons.Trash, stringResource(R.string.delete_playlist), red = true) { confirmingDelete = true }
            }
            if (onDeleteDownload != null) {
                ActionRow(SfIcons.Trash, stringResource(R.string.delete_download), red = true) { confirmingDeleteDownload = true }
            }
        }
        MethConfirm(
            visible = confirmingDelete && onDelete != null,
            title = stringResource(R.string.meth_delete_playlist_title),
            message = stringResource(R.string.meth_delete_playlist_message, target.title),
            confirmLabel = stringResource(R.string.delete),
            onConfirm = { onDelete?.invoke() },
            onDismiss = { confirmingDelete = false },
        )
        MethConfirm(
            visible = confirmingDeleteDownload && onDeleteDownload != null,
            title = stringResource(R.string.meth_delete_download_title),
            message = stringResource(R.string.meth_delete_download_message),
            confirmLabel = stringResource(R.string.delete),
            onConfirm = { onDeleteDownload?.invoke() },
            onDismiss = { confirmingDeleteDownload = false },
        )
        if (isArtist && !artistOff) MethNote(stringResource(R.string.meth_dont_play_note))
    }
}

@Composable
private fun BrowseType.localizedOpenLabel(): String = when (this) {
    BrowseType.ALBUM -> stringResource(R.string.open_album)
    BrowseType.ARTIST -> stringResource(R.string.open_artist)
    BrowseType.PLAYLIST -> stringResource(R.string.open_playlist)
    BrowseType.OTHER -> stringResource(R.string.open)
}

/**
 * METH: Spotify's "Don't play this artist" on an artist's menu: their songs are skipped
 * everywhere (playlists, radio, AutoPlay, the DJ) until the same row says "Play this artist".
 */
@Composable
private fun DontPlayArtistRow(artist: String) {
    val blocked by com.meth.music.data.settings.AppSettings.blockedArtists.collectAsStateWithLifecycle()
    val on = blocked.any { it.equals(artist.trim(), ignoreCase = true) }
    ActionRow(
        if (on) SfIcons.Play else SfIcons.VisibilityOff,
        stringResource(if (on) R.string.meth_play_artist_again else R.string.meth_dont_play_artist),
        red = !on,
    ) {
        com.meth.music.data.settings.AppSettings.setArtistBlocked(artist, !on)
    }
}
