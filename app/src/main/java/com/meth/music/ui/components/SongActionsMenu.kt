package com.meth.music.ui.components

import com.meth.music.data.model.provider
import com.meth.music.ui.icons.BrokenHeart
import com.meth.music.ui.icons.SfIcons
import com.meth.music.ui.components.trackArtSize
import androidx.compose.ui.layout.ContentScale
import com.meth.music.R
import com.meth.music.playback.mainArtistName

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.meth.music.ui.player.ThinSlider
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.meth.music.data.model.LikeStatus
import com.meth.music.data.model.ROW_ART_PX
import com.meth.music.data.model.Song
import com.meth.music.data.model.artworkAt
import com.meth.music.data.webdav.WebDavUploads
import com.meth.music.download.DownloadState
import com.meth.music.download.Downloads
import com.meth.music.playback.SleepTimer
import com.meth.music.data.settings.AppSettings
import com.meth.music.ui.components.thumbnailBorder
import com.meth.music.ui.theme.ArtworkPalette
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale

/** Which shape the song menu takes: the small popup a hold lifts, or the full sheet. */
enum class SongMenuLayout { QUICK, FULL }

/**
 * METH: a song's menu, in two shapes (docs/design/meth-app-mock.html):
 *
 * - [SongMenuLayout.QUICK], the popup a hold lifts at the finger: Play next, Like and Share on
 *   top, then the few rows people reach for (a playlist, the queue, radio, the album, the artist,
 *   the story) and More…, which opens the full sheet.
 * - [SongMenuLayout.FULL], the sheet the ⋮, the player's ⋯ and More… open: the song on top, three
 *   tiles, then every action in rounded groups, the most used first and the red ones last.
 *
 * Both draw the same actions with the same rules; only how many and where differ.
 *
 * Everything that writes to an account is shown only when the service the song belongs to (or
 * the one likes and playlists go to) is signed in: YouTube Music, or the extension (Spotify). A
 * track playing from a local file or a finished download (`song.localUri != null`) gets the
 * offline player's rows instead: Like and Add to playlist against the device's own playlists
 * (see [com.meth.music.data.OfflinePlaylists]), signed in or not.
 *
 * [showSleepTimer] marks the player's own menu: its tiles are Speed & pitch, Sleep timer and the
 * equaliser, and it has the rows about the track playing now.
 *
 * [onDownload] is only the *start* of a download — cancelling one and deleting a saved file are
 * answered here, because neither needs anything the caller has.
 */
@Composable
fun SongActionsMenu(
    song: Song,
    signedIn: Boolean,
    likeStatus: LikeStatus,
    onPlayNext: () -> Unit,
    onAddToQueue: () -> Unit,
    onStartRadio: () -> Unit,
    onDownload: () -> Unit,
    /**
     * Copies this track to the WebDAV server. Null hides the row — the caller passes one only
     * for a readable device file while a server is configured.
     */
    onUploadToWebDav: (() -> Unit)? = null,
    onToggleLike: () -> Unit,
    onToggleDislike: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onOpenAlbum: (String) -> Unit,
    onOpenArtist: (String) -> Unit,
    modifier: Modifier = Modifier,
    layout: SongMenuLayout = SongMenuLayout.FULL,
    /** The popup's last row: opens the full sheet in its place. */
    onMore: (() -> Unit)? = null,
    /** METH: opens the song's story over the player. Null hides it (only for the song playing). */
    onOpenStory: (() -> Unit)? = null,
    /** METH: the player's menu only: opens the equaliser. */
    onEqualizer: (() -> Unit)? = null,
    onRemoveFromPlaylist: (() -> Unit)? = null,
    /** Takes this track out of the song cache. Null hides the row. */
    onRemoveFromCache: (() -> Unit)? = null,
    /** METH: saves the song's cover to Pictures. Null hides the row (no cover). */
    onSaveCoverArt: (() -> Unit)? = null,
    /** METH: the player's menu only: the whole queue into a playlist, new or existing. */
    onSaveQueueAsPlaylist: (() -> Unit)? = null,
    /** Removes this track from the account's listening history (the History screen only). */
    onRemoveFromHistory: (() -> Unit)? = null,
    showSleepTimer: Boolean = false,
    /** METH: opens the Speed & pitch sheet and closes this menu (the player's menu only). */
    onSpeedPitch: (() -> Unit)? = null,
    /** METH: closes this menu. */
    onCloseMenu: (() -> Unit)? = null,
    /**
     * "Switch source": every source, and the one playing, in one sheet. Offered for a player
     * item with a YouTube original behind it. See [com.meth.music.playback.hasYouTubeOriginal].
     */
    onRollbackToOriginal: (() -> Unit)? = null,
    /** The way back from a revert. See [com.meth.music.playback.OriginalVersion]. */
    onUpgradeQuality: (() -> Unit)? = null,
    /** Keeps the upgrade row visible but untappable while its lookup is running. */
    upgradeQualityInProgress: Boolean = false,
    /** Switches the playing track between its video and audio-only cuts. Null hides the row. */
    onToggleAudioVersion: (() -> Unit)? = null,
    /** Which cut is playing now, so the row can offer the other one. */
    isAudioVersion: Boolean = false,
    /** A switch already looked for the other cut and found none. */
    audioVersionMissing: Boolean = false,
    onShare: (() -> Unit)? = null,
    /** Copies what the app logged while starting this track (the player only). */
    onCopyLog: (() -> Unit)? = null,
    /** Opens the lyrics timing control (the player only). */
    onLyricsOffset: (() -> Unit)? = null,
    /** Opens the Automix mix popup on the next transition (the player, while Automix is on). */
    onAutomixOverview: (() -> Unit)? = null,
    /** True while the album/artist ids are still being looked up: their rows show a spinner. */
    resolvingLinks: Boolean = false,
    /** Queue rows already belong to the queue, so hide its insertion actions. */
    fromQueue: Boolean = false,
) {
    var showingSongInfo by remember(song.videoId) { mutableStateOf(false) }
    var pickingSleepTimer by remember { mutableStateOf(false) }
    var pickingShowOnPlayer by remember { mutableStateOf(false) }
    var pickingSpotifyMatch by remember { mutableStateOf(false) }
    // METH: the AutoMix page (coming mixes) and, from it, the Transition editor for one pair.
    var automixPage by remember { mutableStateOf(false) }
    var editingPair by remember { mutableStateOf<com.meth.music.ui.automix.MixPair?>(null) }
    // A menu has no pages to swap, so Song Info opens as a dialog.
    if (showingSongInfo) SongInfoDialog(song) { showingSongInfo = false }
    val palette = neutralMenuPalette()
    val liked = likeStatus == LikeStatus.LIKE
    val disliked = likeStatus == LikeStatus.DISLIKE
    // METH: Edit song opens only for songs in the library (liked, downloaded or on the phone), as
    // Mochy does; others get a note to add it first. An edited song can always be opened again.
    val savedDownloads by Downloads.saved.collectAsStateWithLifecycle()
    val canEdit = liked || savedDownloads.containsKey(song.videoId) ||
        song.localUri != null || com.meth.music.extension.LocalSpotifyMatch.isLocal(song) ||
        com.meth.music.data.edits.SongEdits.of(song) != null
    // A local file or a finished download has no online identity behind it to rate, save,
    // fetch again, or share a link for.
    val isOffline = song.localUri != null
    // METH: a song that came from the extension's service (Spotify) gets that service's actions:
    // its radio, its artist page and its link. Null keeps YouTube Music's.
    val methVm: com.meth.music.ui.MainViewModel = androidx.lifecycle.viewmodel.compose.viewModel()
    val serviceName = remember(song.videoId, song.externalId, song.origin) { methVm.serviceNameOf(song) }
    // METH: the sign-in rule. Likes and playlists work when either service that can take them
    // is signed in: YouTube Music, or the extension's own account (Spotify), which finds the
    // song there by name when it came from YouTube Music (MainViewModel.setLike).
    val extensions by com.meth.music.extension.ExtensionHost.extensions.collectAsStateWithLifecycle()
    val extensionEdits = extensions.any { it.connected && it.has(com.meth.music.extension.ExtensionFeature.EDIT) }
    val methContext = LocalContext.current
    val methScope = rememberCoroutineScope()
    fun sendServiceLink(copy: Boolean) {
        methScope.launch {
            val link = methVm.serviceLinkOf(song) ?: return@launch
            if (copy) {
                val clipboard = methContext.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                clipboard.setPrimaryClip(android.content.ClipData.newPlainText(song.title, link))
                android.widget.Toast.makeText(methContext, R.string.meth_link_copied, android.widget.Toast.LENGTH_SHORT).show()
            } else {
                val send = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(android.content.Intent.EXTRA_TEXT, link)
                }
                methContext.startActivity(android.content.Intent.createChooser(send, song.title).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
            }
            onCloseMenu?.invoke()
        }
    }

    val canRate = isOffline || signedIn || extensionEdits
    val canDislike = (signedIn || song.provider == com.meth.music.data.model.Provider.EXTENSION) && !isOffline
    val canAddToPlaylist = isOffline || signedIn || extensionEdits
    val shareAction: (() -> Unit)? = if (serviceName != null && !isOffline) ({ sendServiceLink(copy = false) }) else onShare?.takeIf { !isOffline }
    val radioLabel = stringResource(if (serviceName != null) R.string.meth_go_to_radio else R.string.start_radio)
    val radio: () -> Unit = if (serviceName != null) ({ methVm.goToServiceRadio(song); onCloseMenu?.invoke() }) else onStartRadio
    val mainArtist = song.mainArtistName()
    val blocked by AppSettings.blockedArtists.collectAsStateWithLifecycle()
    val artistOff = mainArtist.isNotBlank() && blocked.any { it.equals(mainArtist, ignoreCase = true) }
    val blockedSongs by AppSettings.blockedSongs.collectAsStateWithLifecycle()
    val songOff = blockedSongs.isNotEmpty() && remember(song, blockedSongs) {
        AppSettings.isSongBlocked(song.videoId, song.title, mainArtist)
    }

    @Composable
    fun albumRow() {
        // METH: a Spotify song's album is Spotify's own, not the YouTube match's release.
        if (serviceName != null && !song.albumName.isNullOrBlank()) {
            ActionRow(SfIcons.Album, stringResource(R.string.meth_go_to_album), accent = palette.accent, description = song.albumName) {
                methVm.openServiceAlbumOf(song, song.albumId?.let { id -> { onOpenAlbum(id) } })
                onCloseMenu?.invoke()
            }
            return
        }
        when (val id = song.albumId) {
            null -> if (resolvingLinks) LoadingActionRow(SfIcons.Album, stringResource(R.string.meth_go_to_album), palette)
            else -> ActionRow(SfIcons.Album, stringResource(R.string.meth_go_to_album), accent = palette.accent, description = song.albumName) { onOpenAlbum(id) }
        }
    }

    @Composable
    fun artistRow() {
        if (serviceName != null) {
            ActionRow(
                SfIcons.Artist,
                stringResource(R.string.meth_go_to_service_artist, serviceName),
                accent = palette.accent,
                description = song.artist.takeIf { it.isNotBlank() },
            ) { methVm.openServiceArtistOf(song); onCloseMenu?.invoke() }
        } else when (val id = song.artistId) {
            null -> if (resolvingLinks) LoadingActionRow(SfIcons.Artist, stringResource(R.string.meth_go_to_artist), palette)
            else -> ActionRow(
                SfIcons.Artist,
                stringResource(R.string.meth_go_to_artist),
                accent = palette.accent,
                description = song.artist.takeIf { it.isNotBlank() },
            ) { onOpenArtist(id) }
        }
    }

    // ---- The popup a hold lifts: the sheet's own parts, only the most used ----
    if (layout == SongMenuLayout.QUICK) {
        Column(modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
            MethTiles {
                if (!fromQueue) MethTile(SfIcons.PlayNext, stringResource(R.string.play_next), onClick = onPlayNext)
                if (canRate) {
                    MethTile(
                        icon = if (liked) SfIcons.StarFill else SfIcons.Star,
                        label = stringResource(if (liked) R.string.meth_liked else R.string.like),
                        on = liked,
                        onClick = onToggleLike,
                    )
                }
                if (canAddToPlaylist) {
                    MethTile(SfIcons.AddToPlaylist, stringResource(R.string.meth_save_to_playlist), onClick = onAddToPlaylist)
                } else {
                    shareAction?.let { MethTile(SfIcons.Share, stringResource(R.string.share), onClick = it) }
                }
            }
            MethGroup {
                if (!fromQueue) ActionRow(SfIcons.PlayLast, stringResource(R.string.add_to_queue), onClick = onAddToQueue)
                ActionRow(SfIcons.Radio, radioLabel, onClick = radio)
                if (canAddToPlaylist) shareAction?.let { ActionRow(SfIcons.Share, stringResource(R.string.share), onClick = it) }
            }
            MethGroup {
                albumRow()
                artistRow()
                onOpenStory?.let { ActionRow(SfIcons.Quote, stringResource(R.string.meth_song_story), onClick = it) }
                // METH: Edit song (details, cover, lyrics, Pick the audio).
                ActionRow(SfIcons.Pencil, stringResource(R.string.meth_edit_song)) {
                    if (canEdit) { com.meth.music.ui.songedit.EditSong.open(song); onCloseMenu?.invoke() }
                    else android.widget.Toast.makeText(methContext, R.string.meth_edit_needs_library, android.widget.Toast.LENGTH_LONG).show()
                }
            }
            // METH: Don't play this song, here too (not only at the end of the full sheet).
            if (song.title.isNotBlank()) {
                MethGroup {
                    ActionRow(
                        if (songOff) SfIcons.Play else SfIcons.VisibilityOff,
                        stringResource(if (songOff) R.string.meth_play_song_again else R.string.meth_dont_play_song),
                        red = !songOff,
                        accent = palette.accent,
                    ) { AppSettings.setSongBlocked(song.videoId, song.title, mainArtist, !songOff); onCloseMenu?.invoke() }
                }
            }
            onMore?.let {
                MethGroup { ActionRow(SfIcons.Miscellaneous, stringResource(R.string.meth_more_actions), onClick = it) }
            }
        }
        return
    }

    // ---- The full sheet ----
    Column(modifier.fillMaxWidth()) {
        if (pickingSleepTimer) {
            SleepTimerPage(onBack = { pickingSleepTimer = false })
            return@Column
        }
        if (pickingShowOnPlayer) {
            ShowOnPlayerPage(onBack = { pickingShowOnPlayer = false })
            return@Column
        }
        editingPair?.let { pair ->
            com.meth.music.ui.automix.TransitionEditorPage(pair, onBack = { editingPair = null })
            return@Column
        }
        if (automixPage) {
            com.meth.music.ui.automix.AutoMixPage(
                onBack = { automixPage = false },
                onWatch = onAutomixOverview,
                onEdit = { editingPair = it },
            )
            return@Column
        }
        if (pickingSpotifyMatch) {
            SpotifyMatchPage(song, onBack = { pickingSpotifyMatch = false })
            return@Column
        }
        val close = onCloseMenu ?: {}
        MethItemHeader(
            artwork = song.artworkAt(ROW_ART_PX),
            title = song.title,
            subtitle = song.artist,
            onClose = close,
            wide = song.isVideo,
            titleContent = {
                ExplicitSongTitle(
                    song = song,
                    style = MaterialTheme.typography.titleMedium.copy(fontSize = 17.sp, fontWeight = FontWeight.SemiBold),
                    color = methSheetColors().label,
                )
            },
        )
        val player = showSleepTimer
        val sing by AppSettings.singEnabled.collectAsStateWithLifecycle()
        val vocals by com.meth.music.playback.SingMode.vocals.collectAsStateWithLifecycle()
        val openSing: () -> Unit = {
            com.meth.music.playback.SingMode.openSheet()
            onCloseMenu?.invoke()
        }
        // METH: the player's menu, in the order it is used most (meth-menu-automix-mock): keep
        // the song, then about it, then the player's own tools, the queue, the rare things, and
        // Don't play last. Every row has its own icon.
        if (player) {
            MethTiles {
                if (canAddToPlaylist) MethTile(SfIcons.AddToPlaylist, stringResource(R.string.meth_save), onClick = onAddToPlaylist)
                if (!isOffline) DownloadTile(song, onDownload)
                onOpenStory?.let { MethTile(SfIcons.Quote, stringResource(R.string.meth_song_story), onClick = it) }
                shareAction?.let { MethTile(SfIcons.Share, stringResource(R.string.share), onClick = it) }
            }
            MethGroup {
                if (canRate) {
                    ActionRow(
                        icon = if (liked) SfIcons.StarFill else SfIcons.Star,
                        label = stringResource(if (liked) R.string.meth_remove_from_liked else R.string.meth_add_to_liked),
                        tint = if (liked) palette.accent else null,
                        accent = palette.accent,
                        onClick = onToggleLike,
                    )
                }
                if (canDislike) {
                    ActionRow(
                        icon = if (disliked) BrokenHeart.Fill else BrokenHeart.Outline,
                        label = stringResource(if (disliked) R.string.meth_undo_dislike else R.string.dislike),
                        tint = if (disliked) palette.accent else null,
                        accent = palette.accent,
                        onClick = onToggleDislike,
                    )
                }
                artistRow()
                albumRow()
                ActionRow(SfIcons.Radio, radioLabel, accent = palette.accent, description = serviceName, onClick = radio)
            }
            MenuLabel(stringResource(R.string.meth_menu_player))
            MethGroup {
                val timer = sleepTimerStatus()
                ActionRow(SfIcons.SleepTimer, stringResource(R.string.sleep_timer), value = timer, accent = palette.accent) { pickingSleepTimer = true }
                ActionRow(SfIcons.Sliders, stringResource(R.string.meth_sound_title), accent = palette.accent) {
                    onSpeedPitch?.invoke() ?: com.meth.music.playback.SongSound.openSheet()
                }
                onEqualizer?.let { ActionRow(SfIcons.GraphicEq, stringResource(R.string.equalizer), accent = palette.accent, onClick = it) }
                val automixOn by AppSettings.smartFadeEnabled.collectAsStateWithLifecycle()
                val nextMix by com.meth.music.playback.UserTransitions.next.collectAsStateWithLifecycle()
                ActionRow(
                    SfIcons.Waves,
                    stringResource(R.string.meth_automix),
                    accent = palette.accent,
                    description = nextMix?.takeIf { automixOn }?.let { stringResource(R.string.meth_next_mix_line, it.toTitle) },
                    value = if (automixOn) null else stringResource(R.string.off),
                ) { automixPage = true }
                onLyricsOffset?.let { ActionRow(SfIcons.Clock, stringResource(R.string.meth_lyrics_timing), accent = palette.accent, onClick = it) }
                if (sing) ActionRow(SfIcons.Mic, stringResource(R.string.meth_sing_title_beta), value = singValue(vocals), accent = palette.accent, onClick = openSing)
                // METH: the player's on/off switches (the same ones as in Settings), one tap away.
                ActionRow(SfIcons.PlayerScreen, stringResource(R.string.meth_show_on_player), accent = palette.accent) { pickingShowOnPlayer = true }
            }
            if (!fromQueue || onSaveQueueAsPlaylist != null) {
                MenuLabel(stringResource(R.string.meth_menu_queue))
                MethGroup {
                    if (!fromQueue) ActionRow(SfIcons.PlayNext, stringResource(R.string.play_next), accent = palette.accent, onClick = onPlayNext)
                    if (!fromQueue) ActionRow(SfIcons.PlayLast, stringResource(R.string.add_to_queue), accent = palette.accent, onClick = onAddToQueue)
                    onSaveQueueAsPlaylist?.let { ActionRow(SfIcons.LibraryMusic, stringResource(R.string.meth_save_queue), accent = palette.accent, onClick = it) }
                }
            }
            MenuLabel(stringResource(R.string.meth_menu_more))
            MethGroup {
                ActionRow(SfIcons.Info, stringResource(R.string.song_info), accent = palette.accent) { showingSongInfo = true }
                ActionRow(SfIcons.Pencil, stringResource(R.string.meth_edit_song), accent = palette.accent) {
                    if (canEdit) { com.meth.music.ui.songedit.EditSong.open(song); onCloseMenu?.invoke() }
                    else android.widget.Toast.makeText(methContext, R.string.meth_edit_needs_library, android.widget.Toast.LENGTH_LONG).show()
                }
                if (com.meth.music.extension.LocalSpotifyMatch.isLocal(song) && spotifySearch() != null) {
                    val picks by com.meth.music.extension.LocalSpotifyMatch.picks.collectAsStateWithLifecycle()
                    val pick = remember(picks, song) { com.meth.music.extension.LocalSpotifyMatch.pickFor(song) }
                    ActionRow(SfIcons.Link, stringResource(R.string.meth_match_on_spotify), accent = palette.accent, description = pick?.let { "${it.title} · ${it.artist}" }) { pickingSpotifyMatch = true }
                }
                (onRollbackToOriginal ?: onUpgradeQuality)?.let {
                    ActionRow(
                        icon = if (onRollbackToOriginal != null) SfIcons.Revert else SfIcons.Upgrade,
                        label = stringResource(if (onRollbackToOriginal != null) R.string.meth_switch_source else R.string.upgrade_quality),
                        accent = palette.accent,
                        enabled = onRollbackToOriginal != null || !upgradeQualityInProgress,
                        onClick = it,
                    )
                }
                onToggleAudioVersion?.let {
                    ActionRow(
                        icon = if (isAudioVersion) SfIcons.Video else SfIcons.MusicNote,
                        label = stringResource(
                            when {
                                audioVersionMissing && isAudioVersion -> R.string.no_video_version
                                audioVersionMissing -> R.string.no_audio_version
                                isAudioVersion -> R.string.convert_to_video
                                else -> R.string.convert_to_audio
                            },
                        ),
                        accent = palette.accent,
                        enabled = !audioVersionMissing,
                        onClick = it,
                    )
                }
                if (serviceName != null && !isOffline) {
                    ActionRow(SfIcons.ContentCopy, stringResource(R.string.meth_copy_link), accent = palette.accent, description = serviceName) { sendServiceLink(copy = true) }
                }
                // A finished download's Delete lives here; the tile above only starts one.
                SavedDownloadRow(song, palette)
                onSaveCoverArt?.let { ActionRow(SfIcons.Photo, stringResource(R.string.meth_save_cover), accent = palette.accent, onClick = it) }
                onRemoveFromCache?.let { ActionRow(SfIcons.Trash, stringResource(R.string.remove_from_cache), accent = palette.accent, onClick = it) }
                WebDavUploadRow(song, palette, isOffline, onUploadToWebDav)
                onRemoveFromHistory?.let { ActionRow(SfIcons.History, stringResource(R.string.remove_from_history), accent = palette.accent, onClick = it) }
                onCopyLog?.let { ActionRow(SfIcons.Bug, stringResource(R.string.copy_log), accent = palette.accent, onClick = it) }
            }
            DontPlayGroup(song, songOff, artistOff, mainArtist, palette, onRemoveFromPlaylist)
            return@Column
        }

        // The three tiles: what this menu is opened for most.
        var likeInTiles = false
        run {
            val tiles = buildList {
                if (!fromQueue) add(0)
                if (canAddToPlaylist) add(1)
                if (shareAction != null) add(2)
                if (canRate && size < 3) add(3)
            }
            likeInTiles = 3 in tiles
            if (tiles.isNotEmpty()) MethTiles {
                tiles.forEach { tile ->
                    when (tile) {
                        0 -> MethTile(SfIcons.PlayNext, stringResource(R.string.play_next), onClick = onPlayNext)
                        1 -> MethTile(SfIcons.AddToPlaylist, stringResource(R.string.meth_save_to_playlist), onClick = onAddToPlaylist)
                        2 -> MethTile(SfIcons.Share, stringResource(R.string.share), onClick = shareAction!!)
                        else -> MethTile(
                            if (liked) SfIcons.StarFill else SfIcons.Star,
                            stringResource(if (liked) R.string.meth_liked else R.string.like),
                            on = liked,
                            onClick = onToggleLike,
                        )
                    }
                }
            }
        }

        // Play and keep.
        MethGroup {
            if (!fromQueue) ActionRow(SfIcons.PlayLast, stringResource(R.string.add_to_queue), accent = palette.accent, onClick = onAddToQueue)
            if (canRate && !likeInTiles) {
                ActionRow(
                    icon = if (liked) SfIcons.StarFill else SfIcons.Star,
                    label = stringResource(if (liked) R.string.meth_remove_from_liked else R.string.meth_add_to_liked),
                    tint = if (liked) palette.accent else null,
                    accent = palette.accent,
                    onClick = onToggleLike,
                )
            }
            if (canDislike) {
                ActionRow(
                    icon = if (disliked) BrokenHeart.Fill else BrokenHeart.Outline,
                    label = stringResource(if (disliked) R.string.meth_undo_dislike else R.string.dislike),
                    tint = if (disliked) palette.accent else null,
                    accent = palette.accent,
                    onClick = onToggleDislike,
                )
            }
            DownloadRow(song, palette, isOffline, onDownload)
            ActionRow(SfIcons.Radio, radioLabel, accent = palette.accent, description = serviceName, onClick = radio)
        }

        // Where it leads.
        MethGroup {
            albumRow()
            artistRow()
            onOpenStory?.let { ActionRow(SfIcons.Quote, stringResource(R.string.meth_song_story), accent = palette.accent, onClick = it) }
            ActionRow(SfIcons.Info, stringResource(R.string.song_info), accent = palette.accent) { showingSongInfo = true }
            // METH: a local file whose tags differ from Spotify's: pick its Spotify song by hand.
            if (com.meth.music.extension.LocalSpotifyMatch.isLocal(song) && spotifySearch() != null) {
                val picks by com.meth.music.extension.LocalSpotifyMatch.picks.collectAsStateWithLifecycle()
                val pick = remember(picks, song) { com.meth.music.extension.LocalSpotifyMatch.pickFor(song) }
                ActionRow(SfIcons.Link, stringResource(R.string.meth_match_on_spotify), accent = palette.accent, description = pick?.let { "${it.title} · ${it.artist}" }) { pickingSpotifyMatch = true }
            }
        }

        // Which recording, and the service's own link.
        MethGroup {
            (onRollbackToOriginal ?: onUpgradeQuality)?.let {
                ActionRow(
                    icon = if (onRollbackToOriginal != null) SfIcons.Revert else SfIcons.Upgrade,
                    label = stringResource(if (onRollbackToOriginal != null) R.string.meth_switch_source else R.string.upgrade_quality),
                    accent = palette.accent,
                    enabled = onRollbackToOriginal != null || !upgradeQualityInProgress,
                    onClick = it,
                )
            }
            onToggleAudioVersion?.let {
                ActionRow(
                    icon = if (isAudioVersion) SfIcons.Video else SfIcons.MusicNote,
                    label = stringResource(
                        when {
                            audioVersionMissing && isAudioVersion -> R.string.no_video_version
                            audioVersionMissing -> R.string.no_audio_version
                            isAudioVersion -> R.string.convert_to_video
                            else -> R.string.convert_to_audio
                        },
                    ),
                    accent = palette.accent,
                    enabled = !audioVersionMissing,
                    onClick = it,
                )
            }
            if (serviceName != null && !isOffline) {
                ActionRow(SfIcons.ContentCopy, stringResource(R.string.meth_copy_link), accent = palette.accent, description = serviceName) { sendServiceLink(copy = true) }
            }
        }

        // Kept for the rare day.
        MethGroup {
            onSaveCoverArt?.let { ActionRow(SfIcons.Photo, stringResource(R.string.meth_save_cover), accent = palette.accent, onClick = it) }
            onRemoveFromCache?.let { ActionRow(SfIcons.Trash, stringResource(R.string.remove_from_cache), accent = palette.accent, onClick = it) }
            WebDavUploadRow(song, palette, isOffline, onUploadToWebDav)
            onRemoveFromHistory?.let { ActionRow(SfIcons.History, stringResource(R.string.remove_from_history), accent = palette.accent, onClick = it) }
            onCopyLog?.let { ActionRow(SfIcons.Bug, stringResource(R.string.copy_log), accent = palette.accent, onClick = it) }
        }

        // Red, last.
        DontPlayGroup(song, songOff, artistOff, mainArtist, palette, onRemoveFromPlaylist)
    }
}

/**
 * The sleep timer, as a step of the player's sheet: big tiles for the usual lengths and the end
 * of the song, Custom for any length, then the fade and the way to turn it off.
 */
@Composable
private fun SleepTimerPage(onBack: () -> Unit) {
    val chosen by SleepTimer.minutes.collectAsStateWithLifecycle()
    val afterTrack by SleepTimer.afterTrack.collectAsStateWithLifecycle()
    val countdown = sleepTimerCountdown()
    // A running timer no preset matches is a custom one.
    val custom = chosen?.takeIf { it !in SleepTimer.PRESETS }
    var pickingCustom by remember { mutableStateOf(false) }
    if (pickingCustom) {
        CustomSleepTimerPage(
            initialMinutes = custom ?: 90,
            onBack = { pickingCustom = false },
            onStart = { minutes ->
                SleepTimer.start(minutes)
                onBack()
            },
        )
        return
    }
    MethTitleHeader(
        title = stringResource(R.string.sleep_timer),
        subtitle = when {
            countdown != null -> stringResource(R.string.pause_countdown, countdown)
            afterTrack -> stringResource(R.string.pause_after_song)
            else -> stringResource(R.string.pause_after_a_while)
        },
        onBack = onBack,
    )
    val presets = SleepTimer.PRESETS
    // Finishing the song leads: it is the one people reach for at the end of a listen.
    MethTiles {
        MethTile(SfIcons.MusicNote, stringResource(R.string.meth_end_of_song), on = afterTrack, onClick = { SleepTimer.startAfterTrack(); onBack() })
        presets.take(2).forEach { minutes ->
            MethTile(SfIcons.SleepTimer, sleepPresetLabel(minutes), on = minutes == chosen, onClick = { SleepTimer.start(minutes); onBack() })
        }
    }
    MethTiles {
        presets.drop(2).take(2).forEach { minutes ->
            MethTile(SfIcons.SleepTimer, sleepPresetLabel(minutes), on = minutes == chosen, onClick = { SleepTimer.start(minutes); onBack() })
        }
        MethTile(
            SfIcons.Sliders,
            custom?.let { sleepDuration(it) } ?: stringResource(R.string.sleep_timer_custom),
            on = custom != null,
            onClick = { pickingCustom = true },
        )
    }
    val fadeOut by AppSettings.sleepTimerFadeOut.collectAsStateWithLifecycle()
    MethGroup {
        MethRow(SfIcons.VolumeUp, stringResource(R.string.sleep_timer_fade_out), onClick = { AppSettings.setSleepTimerFadeOut(!fadeOut) }) {
            IosSwitch(checked = fadeOut, onCheckedChange = { AppSettings.setSleepTimerFadeOut(it) })
        }
        if (chosen != null || afterTrack) {
            MethRow(SfIcons.Close, stringResource(R.string.turn_off_timer), red = true, onClick = { SleepTimer.cancel(); onBack() })
        }
    }
}

/** METH: the connected extension that can search its service (Spotify), if any. */
private fun spotifySearch(): com.meth.music.extension.InstalledExtension? =
    com.meth.music.extension.ExtensionHost.serving(com.meth.music.extension.ExtensionFeature.SEARCH).firstOrNull()

/**
 * METH: Match on Spotify, for a local file: Spotify's songs for a search (the file's title and
 * artist to start), one tap saves the pick ([com.meth.music.extension.LocalSpotifyMatch]). Send
 * listens, Canvas and lyrics use it from then on.
 */
@Composable
private fun SpotifyMatchPage(song: Song, onBack: () -> Unit) {
    val colors = methSheetColors()
    var query by remember { mutableStateOf(listOf(song.title, song.artist).filter { it.isNotBlank() }.joinToString(" ")) }
    var results by remember { mutableStateOf<List<com.meth.music.extension.ExtSong>?>(null) }
    val picks by com.meth.music.extension.LocalSpotifyMatch.picks.collectAsStateWithLifecycle()
    val current = remember(picks, song) { com.meth.music.extension.LocalSpotifyMatch.pickFor(song) }
    androidx.compose.runtime.LaunchedEffect(query) {
        results = null
        kotlinx.coroutines.delay(350)
        val extension = spotifySearch() ?: run { results = emptyList(); null } ?: return@LaunchedEffect
        results = com.meth.music.extension.ExtensionCalls.searchOne(extension, query, com.meth.music.extension.SearchKind.SONGS)
            ?.songs.orEmpty().take(12)
    }
    MethItemHeader(artwork = null, title = stringResource(R.string.meth_match_on_spotify), subtitle = song.title, onClose = onBack)
    MethGroup {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(SfIcons.Search, null, tint = colors.sub, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(10.dp))
            androidx.compose.foundation.text.BasicTextField(
                value = query,
                onValueChange = { query = it },
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = colors.label, fontSize = 16.sp),
                cursorBrush = androidx.compose.ui.graphics.SolidColor(colors.label),
                modifier = Modifier.weight(1f),
            )
        }
    }
    if (current != null) MethGroup {
        MethRow(SfIcons.Close, stringResource(R.string.meth_match_clear), red = true, onClick = {
            com.meth.music.extension.LocalSpotifyMatch.set(song, null)
        }, description = "${current.title} · ${current.artist}")
    }
    val found = results
    MethGroup {
        when {
            found == null -> MethRow(null, stringResource(R.string.meth_match_searching), onClick = null)
            found.isEmpty() -> MethRow(null, stringResource(R.string.meth_match_none), onClick = null)
            else -> found.forEach { hit ->
                MethRow(
                    icon = if (hit.id == current?.id) SfIcons.Check else SfIcons.MusicNote,
                    label = hit.title,
                    description = listOfNotNull(hit.artist, hit.album).joinToString(" · "),
                    value = hit.durationMs.takeIf { it > 0 }?.let { "%d:%02d".format(it / 60000, it / 1000 % 60) },
                    onClick = {
                        com.meth.music.extension.LocalSpotifyMatch.set(
                            song,
                            com.meth.music.extension.LocalSpotifyMatch.Pick(hit.id, hit.title, hit.artist, hit.album),
                        )
                        onBack()
                    },
                )
            }
        }
    }
}

/**
 * METH: what the player shows, switched on and off right here. Each row is the very setting
 * Settings shows (AppSettings), not a copy: a change here is a change there.
 */
@Composable
private fun ShowOnPlayerPage(onBack: () -> Unit) {
    MethItemHeader(artwork = null, title = stringResource(R.string.meth_show_on_player), subtitle = null, onClose = onBack)
    @Composable
    fun row(icon: androidx.compose.ui.graphics.vector.ImageVector, label: Int, state: kotlinx.coroutines.flow.StateFlow<Boolean>, set: (Boolean) -> Unit, inverted: Boolean = false) {
        val raw by state.collectAsStateWithLifecycle()
        val on = raw != inverted
        MethRow(icon, stringResource(label), onClick = { set((!on) != inverted) }) {
            IosSwitch(checked = on, onCheckedChange = { set(it != inverted) })
        }
    }
    MethGroup {
        row(SfIcons.Sparkles, R.string.show_best_part, AppSettings.showBestPart, AppSettings::setShowBestPart)
        row(SfIcons.Tune, R.string.meth_set_shuffle_repeat, AppSettings.showShuffleRepeat, AppSettings::setShowShuffleRepeat)
        row(SfIcons.Quote, R.string.meth_show_comments, AppSettings.showComments, AppSettings::setShowComments)
        row(SfIcons.Info, R.string.meth_set_story_button, AppSettings.showStoryButton, AppSettings::setShowStoryButton)
        row(SfIcons.TextAlign, R.string.meth_show_lyrics_line, AppSettings.hideLyricsPreview, AppSettings::setHideLyricsPreview, inverted = true)
    }
    MethGroup {
        row(SfIcons.Waveform, R.string.meth_set_quality_label, AppSettings.showQualityLabel, AppSettings::setShowQualityLabel)
        row(SfIcons.VolumeUp, R.string.meth_show_volume_bar, AppSettings.hideVolumeBar, AppSettings::setHideVolumeBar, inverted = true)
        row(SfIcons.SpeakerWave, R.string.meth_set_output_caption, AppSettings.showOutputCaption, AppSettings::setShowOutputCaption)
        row(SfIcons.GraphicEq, R.string.show_nerd_stats, AppSettings.showNerdStats, AppSettings::setShowNerdStats)
    }
    MethGroup {
        row(SfIcons.Brightness, R.string.meth_set_keep_screen_on, AppSettings.keepPlayerScreenOn, AppSettings::setKeepPlayerScreenOn)
    }
}

@Composable
private fun sleepPresetLabel(minutes: Int): String =
    if (minutes == 60) stringResource(R.string.one_hour) else pluralStringResource(R.plurals.minute_count, minutes, minutes)

/**
 * Any length up to twelve hours: a large readout over the player's own thin slider, with − and +
 * for a single step either way, and Start.
 */
@Composable
private fun CustomSleepTimerPage(
    initialMinutes: Int,
    onBack: () -> Unit,
    onStart: (Int) -> Unit,
) {
    var minutes by remember { mutableIntStateOf(initialMinutes) }
    val colors = methSheetColors()
    MethTitleHeader(
        title = stringResource(R.string.sleep_timer_custom),
        subtitle = stringResource(R.string.pause_after_a_while),
        onBack = onBack,
    )
    Text(
        text = sleepDuration(minutes),
        style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.SemiBold),
        color = colors.label,
        textAlign = TextAlign.Center,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 12.dp, bottom = 8.dp),
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        StepButton(label = "−", contentDescription = stringResource(R.string.less), enabled = minutes > SleepTimer.STEP_MINUTES) {
            minutes -= SleepTimer.STEP_MINUTES
        }
        ThinSlider(
            value = SleepTimer.fractionOf(minutes),
            onValueChange = { minutes = SleepTimer.minutesAt(it) },
            idleHeight = 6.dp,
            activeHeight = 10.dp,
            activeColor = colors.label.copy(alpha = 0.92f),
            inactiveColor = colors.label.copy(alpha = 0.2f),
            modifier = Modifier.weight(1f),
        )
        StepButton(label = "+", contentDescription = stringResource(R.string.more), enabled = minutes < SleepTimer.MAX_MINUTES) {
            minutes += SleepTimer.STEP_MINUTES
        }
    }
    Spacer(Modifier.height(14.dp))
    MethPill(stringResource(R.string.start_sleep_timer), onClick = { onStart(minutes) }, icon = SfIcons.SleepTimer)
}

@Composable
private fun StepButton(
    label: String,
    contentDescription: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val colors = methSheetColors()
    IconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.semantics { this.contentDescription = contentDescription },
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleLarge,
            color = if (enabled) colors.label else colors.sub.copy(alpha = 0.3f),
        )
    }
}

/** "45 min", or "1h 25m" from an hour up. */
@Composable
private fun sleepDuration(minutes: Int): String = if (minutes >= 60) {
    stringResource(R.string.hours_minutes_short, minutes / 60, minutes % 60)
} else {
    stringResource(R.string.minutes_short, minutes)
}

/**
 * The popup's colours: the iOS menu panel's own, so the menu reads the same in
 * light and dark whatever the artwork is. Shaped as an [ArtworkPalette] so every
 * row below takes it exactly as it takes a sleeve's.
 */
@Composable
private fun neutralMenuPalette(): ArtworkPalette {
    val accent = MaterialTheme.colorScheme.primary
    val colors = methSheetColors()
    return remember(accent, colors) {
        ArtworkPalette(
            background = colors.card,
            wash = colors.card,
            elevated = colors.card,
            accent = accent,
            onBackground = colors.label,
            onBackgroundVariant = colors.sub,
            divider = colors.line,
        )
    }
}

/**
 * One row carrying the whole life of a download: start it, watch it, cancel it,
 * and delete what it produced.
 *
 * A row rather than a screen because that is the size of the decision. The
 * files land in the device's own Music folder, which already has a manager
 * — the Files app — and building a second one inside this app would be
 * duplicating it in a worse place. What this app uniquely knows is which *song*
 * a file belongs to, and that is exactly what this row says.
 *
 * The state comes straight from [Downloads] rather than through the caller: it
 * changes while the menu is open, and threading a flow through the menu's
 * signature would buy nothing over reading it where it's drawn — the same
 * arrangement the sleep timer row already uses.
 */
@Composable
private fun DownloadRow(song: Song, palette: ArtworkPalette, isOffline: Boolean, onDownload: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val active by Downloads.active.collectAsStateWithLifecycle()
    val saved by Downloads.saved.collectAsStateWithLifecycle()

    // The record is a claim about a folder the user manages themselves, so it
    // is checked against the disk rather than trusted — re-checked whenever the
    // record for this track changes, which is what makes the row settle onto
    // "Saved" the moment a download finishes.
    //
    // Seeded with the record rather than with null so that moment isn't a
    // flicker: a finished download clears the running state and writes the
    // record in the same breath, and starting pessimistic would show "Download"
    // again for as long as the check off the main thread takes.
    val recorded = saved[song.videoId]
    val file by produceState(recorded?.let(Uri::parse), song.videoId, recorded) {
        value = Downloads.savedUri(context, song.videoId)
    }

    // A failure is worth stating once. Leaving it set would have the row still
    // reporting last week's dead connection the next time the menu is opened.
    DisposableEffect(song.videoId) {
        onDispose { Downloads.dismissFailure(song.videoId) }
    }

    when (val state = active[song.videoId]) {
        is DownloadState.Queued -> ActionRow(
            icon = SfIcons.Download,
            label = stringResource(R.string.queued),
            value = stringResource(R.string.cancel),
            accent = palette.accent,
        ) { Downloads.cancel(song.videoId) }

        is DownloadState.Running -> ActionRow(
            icon = SfIcons.Download,
            label = stringResource(R.string.download_notification_title),
            // Indeterminate until the first response names a length; a
            // stuck "0%" reads as broken where a bare label reads as starting.
            value = if (state.fraction > 0f) "${(state.fraction * 100).toInt()}%" else null,
            tint = palette.accent,
            accent = palette.accent,
        ) { Downloads.cancel(song.videoId) }

        is DownloadState.Failed -> ActionRow(
            icon = SfIcons.ErrorOutline,
            label = state.reason,
            value = stringResource(R.string.retry),
            // Not the artwork's colour: a failure has to stay legible as a
            // failure whatever the sleeve happens to be tinted.
            tint = MaterialTheme.colorScheme.error,
            accent = MaterialTheme.colorScheme.error,
            onClick = onDownload,
        )

        null -> if (file != null) {
            ActionRow(
                icon = SfIcons.Downloaded,
                label = stringResource(R.string.saved_to_downloads),
                value = stringResource(R.string.delete),
                tint = palette.accent,
                accent = palette.accent,
            ) { scope.launch { Downloads.delete(context, song.videoId) } }
        } else if (!isOffline) {
            ActionRow(
                icon = SfIcons.Download,
                label = stringResource(R.string.download),
                accent = palette.accent,
                onClick = onDownload,
            )
        }
    }
}

/**
 * Sends a device file to the WebDAV server. Sits beside the download row
 * because it is the same idea in the other direction — and like that row it
 * reads its state where it is drawn rather than threading it through the
 * menu's signature.
 *
 * Shown only for readable local files. A track already on the server, or a
 * stream with no bytes on this device, has nothing to send up.
 */
@Composable
private fun WebDavUploadRow(
    song: Song,
    palette: ArtworkPalette,
    isOffline: Boolean,
    onUpload: (() -> Unit)?,
) {
    onUpload ?: return
    if (!isOffline || !WebDavUploads.isUploadable(song)) return
    val active by WebDavUploads.active.collectAsStateWithLifecycle()
    when (val state = active[song.videoId]) {
        is WebDavUploads.TrackState.Running -> ActionRow(
            icon = SfIcons.Upload,
            label = stringResource(R.string.upload_to_webdav),
            value = "${(state.fraction * 100).toInt()}%",
            tint = palette.accent,
            accent = palette.accent,
            // In flight already; there is no cancel, so the row only reports.
            onClick = {},
        )
        is WebDavUploads.TrackState.Failed -> ActionRow(
            icon = SfIcons.Upload,
            label = state.reason,
            value = stringResource(R.string.try_again),
            tint = MaterialTheme.colorScheme.error,
            accent = MaterialTheme.colorScheme.error,
            onClick = onUpload,
        )
        else -> ActionRow(
            icon = SfIcons.Upload,
            label = stringResource(R.string.upload_to_webdav),
            accent = palette.accent,
            onClick = onUpload,
        )
    }
}


/** What the sleep timer row shows on the right, or null when none is armed. */
@Composable
private fun sleepTimerStatus(): String? {
    val afterTrack by SleepTimer.afterTrack.collectAsStateWithLifecycle()
    return sleepTimerCountdown() ?: stringResource(R.string.after_this_song).takeIf { afterTrack }
}

/** Live "m:ss" until the sleep timer fires, or null when none is running. */
@Composable
private fun sleepTimerCountdown(): String? {
    val deadline by SleepTimer.deadline.collectAsStateWithLifecycle()
    val remaining by produceState<Long?>(initialValue = SleepTimer.remainingMs(), deadline) {
        while (deadline != null) {
            value = SleepTimer.remainingMs()
            delay(1_000)
        }
        value = null
    }
    return remaining?.let {
        val seconds = it / 1000
        "%d:%02d".format(Locale.ROOT, seconds / 60, seconds % 60)
    }
}

/**
 * One line of an actions list: an iOS menu row on a menu panel, a full-width
 * row on the playlist picker's sheet — so the two read as the same control
 * rather than as two lists that happen to look alike.
 *
 * [tint] is for rows whose icon carries state — a filled heart on a liked
 * track — and is otherwise the ordinary foreground. [accent] colours the
 * trailing [value], and defaults to the app's own red; a surface with an
 * accent of its own passes that instead, so the row belongs to what it is
 * drawn on.
 */
@Composable
internal fun ActionRow(
    icon: ImageVector,
    label: String,
    value: String? = null,
    tint: Color? = null,
    accent: Color = MaterialTheme.colorScheme.primary,
    enabled: Boolean = true,
    /** A dimmer second line — only the popup draws it, as iOS menus do. */
    description: String? = null,
    /** METH: a row that takes something away (Remove, Don't play): red in a sheet. */
    red: Boolean = false,
    onClick: () -> Unit,
) {
    MethRow(
        icon = icon,
        label = label,
        onClick = onClick,
        description = description,
        value = value,
        valueColor = if (value != null) accent else null,
        iconTint = tint,
        red = red,
        enabled = enabled,
    )
}

/**
 * Stands in for [ActionRow] while whether it belongs on the menu at all is
 * still unknown — "Open album" or "Open artist" before the lookup for their
 * ids has come back. A spinner rather than the row simply being missing, so
 * it doesn't read as decided against until it actually is.
 */
@Composable
private fun LoadingActionRow(icon: ImageVector, label: String, palette: ArtworkPalette) {
    MethRow(icon = icon, label = label, onClick = null, enabled = false) {
        CircularProgressIndicator(color = palette.onBackgroundVariant, strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
    }
}



/** METH: a small grey name over a group of the player's menu ("Player", "Queue", "More"). */
@Composable
private fun MenuLabel(text: String) {
    Text(
        text,
        color = methSheetColors().sub,
        fontSize = 13.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(start = 8.dp, top = 4.dp, bottom = 7.dp),
    )
}

/** METH: Remove from this playlist and Don't play, in red, last in either menu. */
@Composable
private fun DontPlayGroup(
    song: Song,
    songOff: Boolean,
    artistOff: Boolean,
    mainArtist: String,
    palette: ArtworkPalette,
    onRemoveFromPlaylist: (() -> Unit)?,
) {
    MethGroup {
        onRemoveFromPlaylist?.let { ActionRow(SfIcons.RemoveFromPlaylist, stringResource(R.string.meth_remove_from_this_playlist), red = true, onClick = it) }
        if (song.title.isNotBlank()) {
            ActionRow(
                if (songOff) SfIcons.Play else SfIcons.VisibilityOff,
                stringResource(if (songOff) R.string.meth_play_song_again else R.string.meth_dont_play_song),
                red = !songOff,
                accent = palette.accent,
            ) { AppSettings.setSongBlocked(song.videoId, song.title, mainArtist, !songOff) }
        }
        if (mainArtist.isNotBlank()) {
            ActionRow(
                if (artistOff) SfIcons.Play else SfIcons.VisibilityOff,
                stringResource(if (artistOff) R.string.meth_play_name_again else R.string.meth_dont_play_name, mainArtist),
                red = !artistOff,
                accent = palette.accent,
            ) { AppSettings.setArtistBlocked(mainArtist, !artistOff) }
        }
    }
    if (mainArtist.isNotBlank() && !artistOff) MethNote(stringResource(R.string.meth_dont_play_note))
}

/**
 * METH: Download as a tile in the player's menu: starts it, shows how far it is (tap cancels),
 * and reads "Saved" once it is on the phone. Deleting a saved song stays a row ([SavedDownloadRow]),
 * so one tap on a tile can never delete a download.
 */
@Composable
private fun androidx.compose.foundation.layout.RowScope.DownloadTile(song: Song, onDownload: () -> Unit) {
    val context = LocalContext.current
    val active by Downloads.active.collectAsStateWithLifecycle()
    val saved by Downloads.saved.collectAsStateWithLifecycle()
    val recorded = saved[song.videoId]
    val file by produceState(recorded?.let(Uri::parse), song.videoId, recorded) {
        value = Downloads.savedUri(context, song.videoId)
    }
    when (val state = active[song.videoId]) {
        is DownloadState.Queued -> MethTile(SfIcons.Download, stringResource(R.string.queued), on = true, onClick = { Downloads.cancel(song.videoId) })
        is DownloadState.Running -> MethTile(
            SfIcons.Download,
            if (state.fraction > 0f) "${(state.fraction * 100).toInt()}%" else stringResource(R.string.queued),
            on = true,
            onClick = { Downloads.cancel(song.videoId) },
        )
        is DownloadState.Failed -> MethTile(SfIcons.ErrorOutline, stringResource(R.string.retry), onClick = onDownload)
        null -> if (file != null) {
            MethTile(SfIcons.Downloaded, stringResource(R.string.meth_saved), on = true, onClick = {})
        } else {
            MethTile(SfIcons.Download, stringResource(R.string.download), onClick = onDownload)
        }
    }
}

/** METH: "Saved to Downloads · Delete", for a song already on the phone (nothing otherwise). */
@Composable
private fun SavedDownloadRow(song: Song, palette: ArtworkPalette) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val saved by Downloads.saved.collectAsStateWithLifecycle()
    val recorded = saved[song.videoId] ?: return
    val file by produceState(recorded.let(Uri::parse), song.videoId, recorded) {
        value = Downloads.savedUri(context, song.videoId)
    }
    if (file == null) return
    ActionRow(
        icon = SfIcons.Downloaded,
        label = stringResource(R.string.saved_to_downloads),
        value = stringResource(R.string.delete),
        tint = palette.accent,
        accent = palette.accent,
    ) { scope.launch { Downloads.delete(context, song.videoId) } }
}
