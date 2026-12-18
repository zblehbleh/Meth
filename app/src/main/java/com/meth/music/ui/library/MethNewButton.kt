package com.meth.music.ui.library

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CallMerge
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.GroupAdd
import androidx.compose.material.icons.rounded.JoinInner
import androidx.compose.material.icons.rounded.Podcasts
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.sp
import androidx.compose.material.icons.rounded.ChevronRight
import com.meth.music.ui.components.MethGroup
import com.meth.music.ui.components.methSheetColors
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.meth.music.R
import com.meth.music.data.model.PlaylistPrivacy
import com.meth.music.data.model.Provider
import com.meth.music.data.model.youtubeVideoId
import com.meth.music.data.spotify.CsvPlaylist
import com.meth.music.data.spotify.SpotifyImporter
import com.meth.music.dj.KilexDj
import com.meth.music.extension.ExtensionHost
import com.meth.music.ui.MainViewModel
import com.meth.music.ui.components.BottomChrome
import com.meth.music.ui.components.SourceMark
import com.meth.music.ui.screens.KilexChip
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * METH: the Library's floating **New** button and its sheet: a tab per service and one for
 * importing. Each row does what the service's own app does:
 *
 * - YouTube Music: New playlist; Collaborative playlist (made unlisted and opened to
 *   collaborators, as "Collaborate" does); Make a mix (the DJ's engine, from words); Blend (a
 *   collaborative playlist that starts with your top songs, for a friend to add theirs).
 * - Spotify: New playlist; Collaborative playlist ("Invite collaborators" link); Blend
 *   (Spotify's own Blend invitation).
 * - Import: a Spotify link, or a CSV file, matched on YouTube Music.
 *
 * The sheet keeps one height whichever tab or step is showing, so it never jumps.
 * The button rides above the tab bar and the mini player ([BottomChrome]), read at layout.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MethNewButton(
    viewModel: MainViewModel,
    onImportSpotifyLink: () -> Unit,
) {
    var open by rememberSaveable { mutableStateOf(false) }
    // The playlist form (the same one as Add to playlist's), opened from a row: on which service, collaborative or not.
    var form by remember { mutableStateOf<PlaylistForm?>(null) }
    var mixing by rememberSaveable { mutableStateOf(false) }
    FloatingActionButton(
        onClick = { open = true },
        shape = CircleShape,
        containerColor = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary,
        modifier = Modifier
            .padding(end = 20.dp)
            .offset { IntOffset(0, -(BottomChrome.height.intValue + FAB_GAP.roundToPx())) },
    ) {
        Icon(Icons.Rounded.Add, contentDescription = stringResource(R.string.meth_new))
    }
    if (open) {
        NewSheet(
            viewModel,
            onClose = { open = false },
            onForm = { open = false; form = it },
            onMix = { open = false; mixing = true },
            onImportSpotifyLink = onImportSpotifyLink,
        )
    }
    form?.let { f ->
        com.meth.music.ui.components.PlaylistPickerSheet(
            playlists = emptyList(),
            loading = false,
            onAdd = {},
            onCreate = { title, privacy -> viewModel.createPlaylist(title, privacy, null) },
            onDismiss = { form = null },
            startCreating = true,
            startCollaborative = f.collaborative,
            startOnExtension = f.onSpotify,
        )
    }
    if (mixing) MixBuilderSheet(viewModel, onClose = { mixing = false })
}

/** Which new-playlist form a row of the sheet asks for. */
private data class PlaylistForm(val onSpotify: Boolean, val collaborative: Boolean)

private enum class Tab { YOUTUBE, SPOTIFY, IMPORT }

/** What the sheet shows under its tabs. */
private sealed interface Step {
    data object Menu : Step
    data object TasteMatch : Step
    data class Working(val text: String? = null) : Step
    data class Link(val link: String, val blend: Boolean) : Step
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NewSheet(
    viewModel: MainViewModel,
    onClose: () -> Unit,
    onForm: (PlaylistForm) -> Unit,
    onMix: () -> Unit,
    onImportSpotifyLink: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val extensions by ExtensionHost.extensions.collectAsState()
    val spotify = extensions.firstOrNull()
    val spotifyName = spotify?.name ?: "Spotify"
    val tabs = listOfNotNull(Tab.YOUTUBE, Tab.SPOTIFY.takeIf { spotify != null })
    var tab by rememberSaveable { mutableStateOf(Tab.YOUTUBE) }
    if (tab !in tabs) tab = Tab.YOUTUBE
    var step by remember { mutableStateOf<Step>(Step.Menu) }
    val failed = stringResource(R.string.meth_failed)

    fun fail() {
        Toast.makeText(context, failed, Toast.LENGTH_SHORT).show()
        step = Step.Menu
    }
    fun linked(blend: Boolean): (String?) -> Unit = { link ->
        if (link == null) fail() else {
            step = Step.Link(link, blend)
            shareInviteLink(context, link, blend)
        }
    }

    fun youTubeBlend(name: String) {
        step = Step.Working()
        scope.launch {
            // Your favourites, as the DJ knows them: the side of the Blend that is yours.
            val favourites = KilexDj.chips(context).first().copy(newness = 0)
            val songs = KilexDj.mix(context, favourites, null)?.songs.orEmpty()
                .filter { it.youtubeVideoId != null }.take(BLEND_SEED)
            if (songs.isEmpty()) return@launch fail()
            viewModel.createSharedPlaylist(name, onSpotify = false, songs = songs, onLink = linked(blend = true))
        }
    }

    val csvDone = R.string.meth_csv_done
    val csvEmpty = stringResource(R.string.meth_csv_empty)
    val pickCsv = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        step = Step.Working()
        scope.launch {
            val text = withContext(Dispatchers.IO) {
                runCatching { context.contentResolver.openInputStream(uri)?.use { it.readBytes().decodeToString() } }.getOrNull()
            }
            val tracks = text?.let(CsvPlaylist::parse).orEmpty()
            if (tracks.isEmpty()) {
                Toast.makeText(context, csvEmpty, Toast.LENGTH_SHORT).show()
                step = Step.Menu
                return@launch
            }
            val title = csvTitle(context, uri)
            val (songs, _) = SpotifyImporter.resolveToSongs(tracks) { done, total ->
                step = Step.Working(context.getString(R.string.meth_matching, done, total))
            }
            if (songs.isEmpty()) return@launch fail()
            viewModel.createPlaylistWithVideoIds(title, PlaylistPrivacy.PRIVATE, songs.map { it.videoId }, songs) { browseId, made, _ ->
                Toast.makeText(context, context.getString(csvDone, made, songs.size, tracks.size), Toast.LENGTH_LONG).show()
                browseId?.let { viewModel.openDetail(it, made, "${songs.size} songs", songs.firstOrNull()?.thumbnailUrl) }
            }
            onClose()
        }
    }

    com.meth.music.ui.components.MethModalSheet(
        onDismissRequest = onClose,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .fillMaxHeight(SHEET_HEIGHT)
                .navigationBarsPadding(),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().padding(start = 22.dp, end = 12.dp).height(48.dp),
            ) {
                Text(
                    stringResource(R.string.meth_new),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = methSheetColors().label,
                    modifier = Modifier.weight(1f),
                )
                if (step != Step.Menu && step !is Step.Working) {
                    IconButton(onClick = { step = Step.Menu }) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.meth_back))
                    }
                }
            }
            // METH: the same YouTube / Spotify switch as Radio and Library. What is picked here is
            // where the new thing is made; nothing after asks again.
            if (spotify != null) {
                com.meth.music.ui.components.ServiceSwitch(
                    extensionName = spotifyName,
                    onExtension = tab == Tab.SPOTIFY,
                    onChange = { toSpotify -> if (step !is Step.Working) { tab = if (toSpotify) Tab.SPOTIFY else Tab.YOUTUBE; step = Step.Menu } },
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
            AnimatedContent(
                targetState = tab to step,
                transitionSpec = { (fadeIn() togetherWith fadeOut()).using(null) },
                contentAlignment = Alignment.TopStart,
                label = "new-sheet",
                modifier = Modifier.fillMaxWidth().weight(1f),
            ) { (shownTab, shown) ->
                Column(Modifier.fillMaxSize().then(if (shown == Step.Menu) Modifier.verticalScroll(rememberScrollState()) else Modifier)) {
                    when (shown) {
                        Step.Menu -> Column(Modifier.padding(horizontal = 14.dp)) {
                            // METH: grouped as in meth-fixes-mock: Create, With friends, Import.
                            when (shownTab) {
                                Tab.YOUTUBE -> {
                                    GroupLabel(stringResource(R.string.meth_new_create))
                                    MethGroup {
                                        NewRow(Icons.AutoMirrored.Rounded.QueueMusic, PINK, stringResource(R.string.meth_row_playlist), stringResource(R.string.meth_row_playlist_sub)) {
                                            onForm(PlaylistForm(onSpotify = false, collaborative = false))
                                        }
                                        NewRow(Icons.Rounded.Podcasts, ORANGE, stringResource(R.string.meth_row_mix), stringResource(R.string.meth_row_mix_sub)) {
                                            onMix()
                                        }
                                    }
                                    GroupLabel(stringResource(R.string.meth_new_together))
                                    MethGroup {
                                        NewRow(Icons.Rounded.GroupAdd, INDIGO, stringResource(R.string.meth_collab_playlist), stringResource(R.string.meth_collab_sub)) {
                                            onForm(PlaylistForm(onSpotify = false, collaborative = true))
                                        }
                                        NewRow(Icons.Rounded.JoinInner, PURPLE, stringResource(R.string.meth_taste_match), stringResource(R.string.meth_taste_match_sub)) {
                                            step = Step.TasteMatch
                                        }
                                    }
                                    // Imports land in YouTube Music, so they sit under it.
                                    GroupLabel(stringResource(R.string.meth_import))
                                    MethGroup {
                                        NewRow(Icons.Rounded.Link, TEAL, stringResource(R.string.meth_import_spotify_link), stringResource(R.string.meth_import_spotify_sub)) {
                                            onClose(); onImportSpotifyLink()
                                        }
                                        NewRow(Icons.Rounded.Description, GREY, stringResource(R.string.meth_import_csv), stringResource(R.string.meth_import_csv_sub)) {
                                            pickCsv.launch(arrayOf("text/csv", "text/comma-separated-values", "text/plain", "text/tab-separated-values", "application/vnd.ms-excel"))
                                        }
                                    }
                                }
                                Tab.SPOTIFY -> {
                                    GroupLabel(stringResource(R.string.meth_new_create))
                                    MethGroup {
                                        NewRow(Icons.AutoMirrored.Rounded.QueueMusic, GREEN, stringResource(R.string.meth_row_playlist), stringResource(R.string.meth_saved_to, spotifyName)) {
                                            onForm(PlaylistForm(onSpotify = true, collaborative = false))
                                        }
                                    }
                                    GroupLabel(stringResource(R.string.meth_new_together))
                                    MethGroup {
                                        NewRow(Icons.Rounded.GroupAdd, INDIGO, stringResource(R.string.meth_collab_playlist), stringResource(R.string.meth_collab_sub)) {
                                            onForm(PlaylistForm(onSpotify = true, collaborative = true))
                                        }
                                        NewRow(Icons.Rounded.JoinInner, PURPLE, stringResource(R.string.meth_blend), stringResource(R.string.meth_blend_sub_spotify)) {
                                            step = Step.Working()
                                            viewModel.blendInvite(linked(blend = true))
                                        }
                                    }
                                }
                                Tab.IMPORT -> Unit
                            }
                            Spacer(Modifier.height(12.dp))
                        }
                        Step.TasteMatch -> {
                            val blendName = stringResource(R.string.meth_blend_name)
                            TasteMatchPage(onCancel = { step = Step.Menu }, onInvite = { youTubeBlend(blendName) })
                        }
                        is Step.Working -> Working(shown.text)
                        is Step.Link -> LinkPage(shown.link, shown.blend)
                    }
                }
            }
        }
    }
}

/** One row of the sheet: a coloured tile, the name and a line under it (the menus' row). */
@Composable
private fun NewRow(icon: ImageVector, tint: Color, title: String, subtitle: String, onClick: () -> Unit) {
    val colors = methSheetColors()
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)).background(tint),
        ) {
            Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(19.dp))
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 16.sp, color = colors.label)
            Text(subtitle, fontSize = 12.5.sp, color = colors.sub, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        Icon(Icons.Rounded.ChevronRight, null, tint = colors.sub)
    }
}

/** The small grey title over a group. */
@Composable
private fun GroupLabel(text: String) {
    Text(
        text,
        color = methSheetColors().sub,
        fontSize = 13.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(start = 6.dp, top = 14.dp, bottom = 7.dp),
    )
}

private val PINK = Color(0xFFFA2D48)
private val ORANGE = Color(0xFFFF9F0A)
private val INDIGO = Color(0xFF5E5CE6)
private val PURPLE = Color(0xFFBF5AF2)
private val TEAL = Color(0xFF30B0C7)
private val GREY = Color(0xFF8E8E93)
private val GREEN = Color(0xFF1DB954)

@Composable
private fun Working(text: String?) {
    Column(
        Modifier.fillMaxSize().padding(bottom = 40.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.height(16.dp))
        Text(text ?: stringResource(R.string.meth_working), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun LinkPage(link: String, blend: Boolean) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val title = stringResource(R.string.meth_link_ready)
    val copied = stringResource(R.string.meth_copied)
    Column(Modifier.padding(horizontal = 22.dp, vertical = 8.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium, color = colors.onBackground)
        Text(
            stringResource(if (blend) R.string.meth_blend_ready_sub else R.string.meth_link_ready_sub),
            style = MaterialTheme.typography.bodyMedium,
            color = colors.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp, bottom = 14.dp),
        )
        Text(
            link,
            style = MaterialTheme.typography.bodySmall,
            color = colors.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(colors.surfaceVariant).padding(14.dp),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 14.dp)) {
            KilexChip(
                text = stringResource(R.string.meth_share),
                selected = true,
                onClick = {
                    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, link)
                    context.startActivity(Intent.createChooser(send, title))
                },
                leading = { Icon(Icons.Rounded.Share, null, modifier = Modifier.size(16.dp), tint = colors.onPrimary) },
            )
            KilexChip(
                text = stringResource(R.string.meth_copy),
                selected = false,
                onClick = {
                    (context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText(title, link))
                    Toast.makeText(context, copied, Toast.LENGTH_SHORT).show()
                },
                leading = { Icon(Icons.Rounded.ContentCopy, null, modifier = Modifier.size(16.dp), tint = colors.onSurface) },
            )
        }
    }
}

/** The CSV file's own name, without ".csv", for the new playlist. */
private fun csvTitle(context: Context, uri: android.net.Uri): String {
    val name = runCatching {
        context.contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    }.getOrNull()
    return name?.substringBeforeLast('.')?.takeIf { it.isNotBlank() } ?: context.getString(R.string.new_playlist)
}

/** One height for every tab and step, so the sheet never shrinks or grows under the finger. */
private const val SHEET_HEIGHT = 0.8f

/** The button's gap above the bars at the foot of the screen. */
private val FAB_GAP = 16.dp

/** How many of your songs start a YouTube Music Blend. */
private const val BLEND_SEED = 25

/**
 * Taste match, as YouTube Music asks it: what it is, what friends will see, then Invite. Meth
 * makes it a collaborative playlist that starts with your top songs; friends who open the link
 * add theirs.
 */
@Composable
private fun TasteMatchPage(onCancel: () -> Unit, onInvite: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Column(Modifier.fillMaxSize().padding(horizontal = 22.dp)) {
        // Rings of the app's colour, rising from the foot of a band: two tastes meeting.
        androidx.compose.foundation.Canvas(
            Modifier.fillMaxWidth().height(96.dp).clip(RoundedCornerShape(18.dp)).background(colors.surfaceVariant),
        ) {
            val base = androidx.compose.ui.geometry.Offset(size.width / 2f, size.height * 1.15f)
            for (i in 4 downTo 1) {
                drawCircle(
                    brush = androidx.compose.ui.graphics.Brush.radialGradient(
                        listOf(colors.primary.copy(alpha = 0.95f), colors.primary.copy(alpha = 0.25f)),
                        center = base,
                        radius = size.height * 0.4f * i,
                    ),
                    radius = size.height * 0.32f * i,
                    center = base,
                    alpha = 0.35f + 0.15f * (4 - i),
                )
            }
        }
        Text(
            stringResource(R.string.meth_taste_title),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = colors.onBackground,
            modifier = Modifier.padding(top = 16.dp),
        )
        Text(
            stringResource(R.string.meth_taste_body),
            style = MaterialTheme.typography.bodyMedium,
            color = colors.onSurfaceVariant,
            modifier = Modifier.padding(top = 6.dp),
        )
        Text(
            stringResource(R.string.meth_taste_seen),
            style = MaterialTheme.typography.bodySmall,
            color = colors.onSurfaceVariant,
            modifier = Modifier.padding(top = 10.dp),
        )
        Spacer(Modifier.weight(1f))
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
            modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
        ) {
            KilexChip(text = stringResource(R.string.meth_not_now), selected = false, onClick = onCancel)
            KilexChip(text = stringResource(R.string.meth_invite), selected = true, onClick = onInvite)
        }
    }
}

/** Opens the phone's share sheet with an invitation [link]: a Blend/Taste match or a collaborative playlist. */
fun shareInviteLink(context: Context, link: String, blend: Boolean) {
    val words = context.getString(if (blend) R.string.meth_taste_share_text else R.string.meth_collab_share_text, link)
    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, words)
    context.startActivity(Intent.createChooser(send, context.getString(R.string.meth_share)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}
