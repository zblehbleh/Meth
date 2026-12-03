package com.meth.music.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import com.meth.music.ui.icons.SfIcons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.meth.music.R
import com.meth.music.data.model.PlaylistPrivacy
import com.meth.music.data.model.ROW_ART_PX
import com.meth.music.data.model.Song
import com.meth.music.data.model.UserPlaylist
import com.meth.music.data.model.artworkAt
import com.meth.music.ui.components.thumbnailBorder
import com.meth.music.ui.icons.BitChordIcons
import java.util.Locale
import kotlinx.coroutines.launch

/**
 * METH: Save to playlist (docs/design/approved-menus/07-save-to-playlist.png): the floating sheet,
 * a search box, the playlists in one rounded group (each with its service's logo), and the main
 * button at the bottom: "New playlist", which becomes "Save" once playlists are ticked.
 *
 * Playlists are ticked rather than picked: one track often belongs in more than one list.
 * [onAdd] gets every ticked playlist at once. New playlist opens its form in the same sheet
 * (08-new-playlist.png), and the create request carries the track with it.
 *
 * [song] is null when the flow started from the Library tab rather than from a track.
 * [headerTitle] overrides the track title when the same preview represents an album.
 * [offline] is the same sheet over the device's own playlists, for a track that is a file on it.
 */
@Composable
fun PlaylistPickerSheet(
    playlists: List<UserPlaylist>,
    loading: Boolean,
    onAdd: (List<UserPlaylist>) -> Unit,
    onCreate: (String, PlaylistPrivacy) -> Unit,
    onDismiss: () -> Unit,
    song: Song? = null,
    startCreating: Boolean = false,
    offline: Boolean = false,
    headerTitle: String? = null,
    songs: List<Song> = emptyList(),
    /** Kilex: the songs a new playlist made on the extension's side starts with; [song] and [songs] when null. */
    createWith: List<Song>? = null,
    /** Meth: the form opens with Collaborate on (a playlist friends add to, shared by a link). */
    startCollaborative: Boolean = false,
    /** Meth: which service the form starts on; null picks as before (Sources' likes setting). */
    startOnExtension: Boolean? = null,
) {
    // Kilex: a new playlist can be made on the extension's side (Spotify) too.
    val editor = if (offline) null else remember { com.meth.music.extension.ExtensionCalls.editor() }
    val viewModel: com.meth.music.ui.MainViewModel? = if (offline) null else androidx.lifecycle.viewmodel.compose.viewModel()
    val context = androidx.compose.ui.platform.LocalContext.current
    // Kilex: Spotify's Liked Songs and the listener's own Spotify playlists, with YouTube's.
    val spotifyPlaylists = if (offline) emptyList() else com.meth.music.extension.KilexSpotify.rememberPickerPlaylists()
    @Suppress("NAME_SHADOWING")
    val playlists = remember(playlists, spotifyPlaylists) { playlists + spotifyPlaylists }
    var creating by remember { mutableStateOf(startCreating) }
    // By id rather than by value: the list is re-fetched under an open sheet, and a refreshed
    // row must stay ticked.
    var selected by remember { mutableStateOf(emptySet<String>()) }
    // METH "Saved in": for one song, the playlists that already hold it come ticked, and an
    // untick takes it out. [holds]: what each playlist was found to hold (absent: still looking);
    // [rows]: a YouTube playlist's own row for the song, needed to take it out; [touched]: the
    // playlists the listener tapped, which a late answer must not re-tick.
    val savedInMode = song != null && songs.isEmpty() && headerTitle == null && createWith == null && viewModel != null
    var holds by remember { mutableStateOf(emptyMap<String, Boolean>()) }
    var rows by remember { mutableStateOf(emptyMap<String, Song>()) }
    var touched by remember { mutableStateOf(emptySet<String>()) }
    if (savedInMode && song != null && viewModel != null) {
        val ids = remember(playlists) { playlists.map { it.playlistId } }
        LaunchedEffect(song.videoId, ids) {
            val todo = playlists.filter { it.playlistId !in holds }
            com.meth.music.ui.components.SavedIn.check(
                context = context,
                song = song,
                playlists = todo,
                isLikedOnYouTube = { viewModel.likeStatusOf(it.videoId) == com.meth.music.data.model.LikeStatus.LIKE },
            ) { id, holdsIt, row ->
                holds = holds + (id to holdsIt)
                if (row != null) rows = rows + (id to row)
                if (holdsIt && id !in touched) selected = selected + id
            }
        }
    }
    val holding = holds.filterValues { it }.keys
    val adding = if (savedInMode) selected - holding else selected
    val removing = if (savedInMode) holding - selected else emptySet()
    // Find a playlist: narrows the list as it's typed. Ticks on playlists it hides are kept.
    var query by remember { mutableStateOf("") }
    var visible by remember { mutableStateOf(true) }
    // Once only: a second tap while the sheet slides away would file the track twice.
    var closing by remember { mutableStateOf(false) }
    val closeAfter: (() -> Unit) -> Unit = { action ->
        if (!closing) {
            closing = true
            action()
            visible = false
        }
    }
    // The dialog lets go once the sheet has slid away.
    LaunchedEffect(visible) {
        if (!visible) {
            kotlinx.coroutines.delay(260)
            onDismiss()
        }
    }
    val colors = methSheetColors()

    MethSheetDialog(
        visible = visible,
        onDismiss = { if (creating && !startCreating) creating = false else closeAfter {} },
        // The main button, once something is ticked: kept in view under the list.
        footer = if (!creating && (adding.isNotEmpty() || removing.isNotEmpty())) {
            {
                MethPill(
                    when {
                        removing.isEmpty() -> pluralStringResource(R.plurals.add_to_playlists_count, adding.size, adding.size)
                        adding.isEmpty() -> pluralStringResource(R.plurals.meth_remove_from_playlists, removing.size, removing.size)
                        else -> stringResource(R.string.meth_add_and_remove, adding.size, removing.size)
                    },
                    onClick = {
                        closeAfter {
                            if (adding.isNotEmpty()) onAdd(playlists.filter { it.playlistId in adding })
                            if (removing.isNotEmpty() && song != null) {
                                viewModel?.removeFromPlaylists(playlists.filter { it.playlistId in removing }, song, rows, quiet = adding.isNotEmpty())
                            }
                        }
                    },
                    icon = SfIcons.Check,
                )
            }
        } else null,
    ) {
        if (creating) {
            NewPlaylistForm(
                // Nowhere to go back to when the sheet opened straight onto the form.
                onBack = if (startCreating) null else ({ creating = false }),
                onClose = { closeAfter {} },
                onCreate = { name, privacy -> closeAfter { onCreate(name, privacy) } },
                offline = offline,
                extensionName = editor?.name,
                onCreateOnExtension = { name ->
                    closeAfter { viewModel?.createExtensionPlaylist(name, createWith ?: (listOfNotNull(song) + songs).distinctBy { it.videoId }) }
                },
                startCollaborative = startCollaborative,
                startOnExtension = startOnExtension,
                onCreateShared = if (viewModel == null) null else { name, privacy, onExtension ->
                    closeAfter {
                        android.widget.Toast.makeText(context, R.string.meth_working, android.widget.Toast.LENGTH_SHORT).show()
                        viewModel.createSharedPlaylist(name, onSpotify = onExtension, privacy = privacy) { link ->
                            if (link != null) com.meth.music.ui.library.shareInviteLink(context, link, blend = false)
                        }
                    }
                },
            )
            return@MethSheetDialog
        }
        MethTitleHeader(
            title = stringResource(if (song != null || songs.isNotEmpty()) R.string.meth_save_to_playlist else R.string.your_playlists),
            subtitle = when {
                songs.isNotEmpty() -> stringResource(R.string.queue_selected_count, songs.size)
                else -> headerTitle ?: song?.title
            },
            onBack = null,
            onClose = { closeAfter {} },
        )
        // New playlist first, where the eye lands, never under a long list.
        MethGroup {
            MethRow(
                icon = BitChordIcons.Plus,
                label = stringResource(R.string.new_playlist),
                onClick = { creating = true },
            )
        }
        if (playlists.isNotEmpty()) {
            PlaylistSearchField(query = query, onQueryChange = { query = it })
        }
        when {
            // Only while there is nothing to show.
            loading && playlists.isEmpty() -> Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(120.dp),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator(color = colors.sub, strokeWidth = 2.5.dp, modifier = Modifier.size(26.dp))
            }

            playlists.isEmpty() -> MethNote(stringResource(R.string.no_playlists_yet))

            else -> {
                val shown = remember(playlists, query) { filterPlaylists(playlists, query) { it.title } }
                if (shown.isEmpty()) MethNote(stringResource(R.string.no_playlists_match, query.trim()))
                // "Saved in" first: the playlists that hold the song, then the rest.
                val (savedIn, others) = if (savedInMode) shown.partition { holds[it.playlistId] == true } else emptyList<UserPlaylist>() to shown
                val row: @Composable (UserPlaylist) -> Unit = { playlist ->
                    val ticked = playlist.playlistId in selected
                    PlaylistRow(
                        playlist = playlist,
                        selected = ticked,
                        showService = !offline,
                        checking = savedInMode && playlist.playlistId !in holds && playlist.playlistId !in touched,
                        onClick = {
                            touched = touched + playlist.playlistId
                            selected = if (ticked) selected - playlist.playlistId else selected + playlist.playlistId
                        },
                    )
                }
                if (savedIn.isNotEmpty()) {
                    PickerLabel(stringResource(R.string.meth_saved_in))
                    MethGroup { savedIn.forEach { row(it) } }
                    if (others.isNotEmpty()) PickerLabel(stringResource(R.string.meth_other_playlists))
                }
                if (others.isNotEmpty()) MethGroup { others.forEach { row(it) } }
            }
        }
    }
}

/** Find a playlist: the search box over the list. */
@Composable
private fun PlaylistSearchField(query: String, onQueryChange: (String) -> Unit) {
    val colors = methSheetColors()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 10.dp)
            .height(44.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(colors.card)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Rounded.Search, contentDescription = null, tint = colors.sub, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Box(Modifier.weight(1f)) {
            if (query.isEmpty()) {
                Text(stringResource(R.string.find_a_playlist), fontSize = 16.sp, color = colors.sub)
            }
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = colors.label, fontSize = 16.sp),
                cursorBrush = SolidColor(colors.label),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (query.isNotEmpty()) {
            IconButton(onClick = { onQueryChange("") }, modifier = Modifier.size(24.dp)) {
                Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.clear), tint = colors.sub, modifier = Modifier.size(16.dp))
            }
        }
    }
}

@Composable
private fun PickerLabel(text: String) {
    Text(text, color = methSheetColors().sub, fontSize = 13.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold, modifier = Modifier.padding(start = 8.dp, top = 4.dp, bottom = 7.dp))
}

@Composable
private fun PlaylistRow(playlist: UserPlaylist, selected: Boolean, showService: Boolean, checking: Boolean = false, onClick: () -> Unit) {
    val colors = methSheetColors()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AsyncImage(
            model = playlist.thumbnailUrl.artworkAt(ROW_ART_PX),
            contentDescription = null,
            contentScale = androidx.compose.ui.layout.ContentScale.Crop,
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(colors.line),
        )
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(playlist.title, fontSize = 16.sp, color = colors.label, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (playlist.subtitle.isNotBlank()) {
                Text(playlist.subtitle, fontSize = 13.sp, color = colors.sub, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        Spacer(Modifier.width(10.dp))
        if (showService) {
            com.meth.music.ui.components.SourceMark(playlist.provider, null, size = 20.dp)
            Spacer(Modifier.width(10.dp))
        }
        if (checking && !selected) {
            // METH Saved in: still looking whether this playlist holds the song.
            Box(Modifier.size(24.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = colors.sub.copy(alpha = 0.5f), strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
            }
        } else {
            Icon(
                imageVector = if (selected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                contentDescription = null,
                tint = if (selected) colors.label else colors.sub.copy(alpha = 0.4f),
                modifier = Modifier.size(24.dp),
            )
        }
    }
}

/**
 * New playlist (08-new-playlist.png): the name in a plain box, YouTube Music or Spotify by
 * their logos, who can see it, Collaborate, and Create. Name and visibility only: YouTube also
 * takes a description, which nobody fills in from a phone at the moment of saving a song.
 */
@Composable
private fun NewPlaylistForm(
    onBack: (() -> Unit)?,
    onClose: () -> Unit,
    onCreate: (String, PlaylistPrivacy) -> Unit,
    offline: Boolean,
    extensionName: String? = null,
    onCreateOnExtension: (String) -> Unit = {},
    startCollaborative: Boolean = false,
    startOnExtension: Boolean? = null,
    /** Meth: makes a collaborative playlist (name, who can see it, on the extension's side); null hides Collaborate. */
    onCreateShared: ((String, PlaylistPrivacy, Boolean) -> Unit)? = null,
) {
    var name by remember { mutableStateOf("") }
    var collaborative by remember { mutableStateOf(startCollaborative && onCreateShared != null) }
    // A collaborative playlist has to open from a link, which a private one can't.
    var privacy by remember { mutableStateOf(if (collaborative) PlaylistPrivacy.UNLISTED else PlaylistPrivacy.PRIVATE) }
    // Kilex: where it's made. YouTube Music unless Sources sends likes to the extension only.
    var onExtension by remember {
        mutableStateOf(
            extensionName != null && (
                startOnExtension ?: (
                    com.meth.music.data.settings.AppSettings.sourceSettings.value.likesTo ==
                        com.meth.music.data.settings.ServiceChoice.EXTENSION
                    )
                ),
        )
    }
    val focusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val colors = methSheetColors()

    // The form exists to be typed into; opening it with the keyboard up saves a tap.
    LaunchedEffect(Unit) { focusRequester.requestFocus() }

    val submit: () -> Unit = {
        if (name.isNotBlank()) {
            focusManager.clearFocus()
            when {
                collaborative && onCreateShared != null -> onCreateShared(name, privacy, onExtension)
                onExtension -> onCreateOnExtension(name)
                else -> onCreate(name, privacy)
            }
        }
    }

    MethTitleHeader(
        title = stringResource(R.string.new_playlist),
        subtitle = stringResource(
            when {
                offline -> R.string.saved_on_this_device
                onExtension -> R.string.kilex_saved_to_spotify_account
                else -> R.string.saved_to_youtube_music_account
            },
        ),
        onBack = onBack?.let { back -> { focusManager.clearFocus(); back() } },
        onClose = { focusManager.clearFocus(); onClose() },
    )
    // The name: an ordinary box, typed from the left, with a hint until something is typed.
    MethTextField(
        value = name,
        onValueChange = { name = it },
        focusRequester = focusRequester,
        onDone = submit,
        placeholder = stringResource(R.string.meth_playlist_name),
    )
    Spacer(Modifier.height(4.dp))

    // Kilex: YouTube Music or the extension's service, by their logos. METH: not asked again
    // when it was already chosen (the New sheet's YouTube Music / Spotify choice).
    if (extensionName != null && startOnExtension == null) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 14.dp),
            horizontalArrangement = Arrangement.Center,
        ) {
            Row(
                Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .background(colors.card)
                    .padding(3.dp),
            ) {
                ServicePill(com.meth.music.data.model.Provider.YOUTUBE_MUSIC, null, stringResource(R.string.kilex_service_youtube), !onExtension) { onExtension = false }
                ServicePill(com.meth.music.data.model.Provider.EXTENSION, extensionName, extensionName, onExtension) { onExtension = true }
            }
        }
    }

    // METH: who can see it, as a switch right under the name. Tapping it never takes the focus,
    // so the keyboard stays up and the sheet doesn't move (meth-fixes-mock).
    // A playlist on the device is seen by whoever holds the device; one on Spotify starts private.
    if (!offline && !onExtension) {
        PrivacySwitch(privacy) { option ->
            privacy = option
            if (option == PlaylistPrivacy.PRIVATE) collaborative = false
        }
        Text(
            stringResource(
                when (privacy) {
                    PlaylistPrivacy.PRIVATE -> R.string.meth_privacy_private_note
                    PlaylistPrivacy.UNLISTED -> R.string.meth_privacy_unlisted_note
                    PlaylistPrivacy.PUBLIC -> R.string.meth_privacy_public_note
                },
            ),
            color = colors.sub,
            fontSize = 12.sp,
            modifier = Modifier.padding(start = 6.dp, top = 6.dp, bottom = 10.dp),
        )
    }
    MethGroup {
        // Meth: Collaborate, as on YouTube Music: friends with the link add songs too.
        if (onCreateShared != null && !offline) {
            MethRow(
                icon = null,
                label = stringResource(R.string.meth_collaborate),
                description = stringResource(R.string.meth_collaborate_sub),
                onClick = {
                    collaborative = !collaborative
                    if (collaborative && privacy == PlaylistPrivacy.PRIVATE) privacy = PlaylistPrivacy.UNLISTED
                },
                trailing = {
                    IosSwitch(checked = collaborative, onCheckedChange = { on ->
                        collaborative = on
                        if (on && privacy == PlaylistPrivacy.PRIVATE) privacy = PlaylistPrivacy.UNLISTED
                    })
                },
            )
        }
    }
    MethPill(stringResource(R.string.meth_create), onClick = submit, enabled = name.isNotBlank(), icon = BitChordIcons.Plus)
}

/**
 * Renaming one of the account's playlists, in the menu's sheet: what [BrowseActionsMenu]'s Rename
 * opens.
 */
@Composable
internal fun RenamePlaylistForm(
    playlist: UserPlaylist,
    onBack: () -> Unit,
    onRename: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var name by remember { mutableStateOf(playlist.title) }
    val focusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val colors = methSheetColors()
    LaunchedEffect(Unit) { focusRequester.requestFocus() }
    val submit: () -> Unit = {
        if (name.isNotBlank()) {
            focusManager.clearFocus()
            onRename(name)
        }
    }
    Column(modifier.fillMaxWidth()) {
        MethTitleHeader(title = stringResource(R.string.rename_playlist), onBack = onBack)
        MethTextField(name, { name = it }, focusRequester, onDone = submit)
        MethPill(stringResource(R.string.save_name), onClick = submit, enabled = name.isNotBlank() && name != playlist.title)
    }
}

/**
 * METH: Spotify's "Edit details" for one of your own playlists: the cover big at the top (tap
 * it for a picture from the phone, shown at once), the name under it, and one Save for both.
 */
@Composable
internal fun EditDetailsForm(
    playlist: UserPlaylist,
    coverUrl: String?,
    onBack: () -> Unit,
    onSave: (name: String?, cover: android.net.Uri?) -> Unit,
    modifier: Modifier = Modifier,
) {
    var name by remember { mutableStateOf(playlist.title) }
    var cover by remember { mutableStateOf<android.net.Uri?>(null) }
    val focusManager = LocalFocusManager.current
    val focusRequester = remember { FocusRequester() }
    val pick = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia(),
    ) { uri -> if (uri != null) cover = uri }
    val changedName = name.trim().takeIf { it.isNotBlank() && it != playlist.title }
    val save: () -> Unit = {
        focusManager.clearFocus()
        onSave(changedName, cover)
    }
    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        MethTitleHeader(title = stringResource(R.string.meth_edit_details), onBack = onBack)
        Box(
            modifier = Modifier
                .padding(top = 4.dp, bottom = 18.dp)
                .size(170.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(methSheetColors().card)
                .clickable {
                    pick.launch(
                        androidx.activity.result.PickVisualMediaRequest(
                            androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia.ImageOnly,
                        ),
                    )
                },
            contentAlignment = Alignment.Center,
        ) {
            val shown: Any? = cover ?: coverUrl
            if (shown != null) {
                AsyncImage(
                    model = shown,
                    contentDescription = null,
                    contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            // A dark veil and a pencil, so it plainly says "tap to change".
            Box(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.32f)))
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(SfIcons.Pencil, contentDescription = null, tint = androidx.compose.ui.graphics.Color.White, modifier = Modifier.size(30.dp))
                Spacer(Modifier.height(6.dp))
                Text(stringResource(R.string.meth_change_cover), color = androidx.compose.ui.graphics.Color.White, style = MaterialTheme.typography.labelLarge)
            }
        }
        MethTextField(name, { name = it }, focusRequester, onDone = { focusManager.clearFocus() })
        MethPill(stringResource(R.string.meth_save), onClick = save, enabled = changedName != null || cover != null)
    }
}

/** A one-line text field in the sheet's card colour. */
@Composable
private fun MethTextField(
    value: String,
    onValueChange: (String) -> Unit,
    focusRequester: FocusRequester,
    onDone: () -> Unit,
    placeholder: String? = null,
) {
    val colors = methSheetColors()
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = true,
        textStyle = MaterialTheme.typography.bodyLarge.copy(color = colors.label, fontSize = 16.sp),
        cursorBrush = SolidColor(colors.label),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { onDone() }),
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 10.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(colors.card)
            .padding(horizontal = 14.dp, vertical = 14.dp)
            .focusRequester(focusRequester),
        decorationBox = { field ->
            Box {
                if (value.isEmpty() && placeholder != null) {
                    Text(placeholder, fontSize = 16.sp, color = colors.sub)
                }
                field()
            }
        },
    )
}

/**
 * The glyph that says what a visibility actually means — a padlock, a shared link, a globe.
 */
private val PlaylistPrivacy.icon: ImageVector
    get() = when (this) {
        PlaylistPrivacy.PRIVATE -> Icons.Rounded.Lock
        PlaylistPrivacy.UNLISTED -> Icons.Rounded.Link
        PlaylistPrivacy.PUBLIC -> Icons.Rounded.Public
    }

/** Kilex: one side of the YouTube Music / Spotify switch, the service's logo ahead of its name. */
@Composable
private fun ServicePill(
    provider: com.meth.music.data.model.Provider,
    sourceName: String?,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val colors = methSheetColors()
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(17.dp))
            .background(if (selected) colors.sheet else androidx.compose.ui.graphics.Color.Transparent)
            .clickable(onClick = onClick)
            .padding(start = 8.dp, end = 14.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        com.meth.music.ui.components.SourceMark(provider, sourceName, size = 20.dp)
        Spacer(Modifier.width(7.dp))
        Text(
            text = label,
            fontSize = 14.sp,
            fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
            color = if (selected) colors.label else colors.sub,
        )
    }
}

/** METH: Private · Unlisted · Public side by side; the picked one is solid (white on dark, black on light). */
@Composable
private fun PrivacySwitch(selected: PlaylistPrivacy, onSelect: (PlaylistPrivacy) -> Unit) {
    val colors = methSheetColors()
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(colors.card).padding(3.dp),
    ) {
        PlaylistPrivacy.entries.forEach { option ->
            val on = option == selected
            Row(
                Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(13.dp))
                    .background(if (on) colors.on else androidx.compose.ui.graphics.Color.Transparent)
                    // Not focusable: the name box keeps the focus and the keyboard.
                    .clickable(
                        interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                        indication = null,
                    ) { onSelect(option) }
                    .padding(vertical = 9.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(option.icon, null, tint = if (on) colors.onText else colors.sub, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(6.dp))
                Text(option.label, color = if (on) colors.onText else colors.label, fontSize = 14.sp,
                    fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold, maxLines = 1)
            }
        }
    }
}
