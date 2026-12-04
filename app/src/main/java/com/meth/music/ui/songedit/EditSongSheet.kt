package com.meth.music.ui.songedit

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.viewinterop.AndroidView
import android.view.TextureView
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.meth.music.R
import com.meth.music.data.YtMusicRepository
import com.meth.music.data.edits.SongEdit
import com.meth.music.data.edits.SongEdits
import com.meth.music.data.model.BrowseType
import com.meth.music.data.model.SearchFilter
import com.meth.music.data.model.SearchResult
import com.meth.music.data.model.Song
import com.meth.music.download.Downloads
import com.meth.music.ui.components.MethModalSheet
import com.meth.music.ui.components.methSheetColors
import com.meth.music.ui.icons.SfIcons
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import kotlin.math.absoluteValue

/**
 * METH: Edit song, laid out like Mochy Music's edit sheet (GPL-3.0; METH's own code): a cover
 * carousel saying where each cover is from, the song's name, custom lyrics, its artists as photo
 * circles, album and year, then Select video and Select audio, with OK pinned at the bottom.
 * Saved in [SongEdits]; a downloaded song is downloaded again so its file gets the change.
 * Offered only for songs in the library (liked, downloaded or on the phone), as Mochy does.
 */
object EditSong {
    val open = MutableStateFlow<Song?>(null)
    fun open(song: Song) { open.value = song }
}

/** Placed once beside the app (MainActivity.setContent); shows the sheet when asked. */
@Composable
fun EditSongHost() {
    val song by EditSong.open.collectAsStateWithLifecycle()
    song?.let { EditSongSheet(it, onDismiss = { EditSong.open.value = null }) }
}

private data class CoverOption(val url: String, val from: String)
private data class MediaChoice(val id: String, val title: String, val by: String, val length: String?, val art: String?)
private data class ArtistChoice(val name: String, val photo: String?)
private enum class Picking { AUDIO, VIDEO }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EditSongSheet(original: Song, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val colors = methSheetColors()
    val key = original.videoId
    val saved = remember(key) { SongEdits.of(original) ?: SongEdit() }

    val current = stringResource(R.string.meth_edit_cover_current)
    val yourPicture = stringResource(R.string.meth_edit_cover_yours)
    var title by remember { mutableStateOf(saved.title ?: original.title) }
    var album by remember { mutableStateOf(saved.album ?: original.albumName.orEmpty()) }
    var year by remember { mutableStateOf(saved.year?.toString().orEmpty()) }
    var lyrics by remember { mutableStateOf(saved.lyrics) }
    var audio by remember { mutableStateOf<MediaChoice?>(null) }
    var audioId by remember { mutableStateOf(saved.audioId) }
    var videoId by remember { mutableStateOf(saved.videoId) }
    var noVideo by remember { mutableStateOf(saved.noVideo) }
    var picking by remember { mutableStateOf<Picking?>(null) }
    var saving by remember { mutableStateOf(false) }

    // Covers: the one it has now first, then Apple Music's and YouTube Music's.
    var cover by remember { mutableStateOf(saved.cover ?: original.thumbnailUrl) }
    var covers by remember {
        mutableStateOf(listOfNotNull(cover?.let { CoverOption(it, if (it.startsWith("file:")) yourPicture else current) }))
    }

    // Artists: the song's own, ticked; a search adds more to pick from.
    val startArtists = remember { (saved.artist ?: original.artist).split(", ", " & ").map { it.trim() }.filter { it.isNotEmpty() } }
    var artists by remember { mutableStateOf(startArtists.map { ArtistChoice(it, null) }) }
    var picked by remember { mutableStateOf(startArtists.toSet()) }
    var artistQuery by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        val apple = withContext(Dispatchers.IO) { appleCovers(original.title, original.artist) }
        covers = (covers + apple.map { CoverOption(it, "Apple Music") }).distinctBy { it.url }
        val photos = withContext(Dispatchers.IO) {
            startArtists.take(4).map { name -> searchArtists(name).firstOrNull { it.name.equals(name, true) } ?: ArtistChoice(name, null) }
        }
        artists = photos + artists.filter { a -> photos.none { it.name == a.name } }
        val youtube = withContext(Dispatchers.IO) { searchMedia("${original.title} ${original.artist}", SearchFilter.SONGS) }
        covers = (covers + youtube.take(3).mapNotNull { it.art }.map { CoverOption(it, "YouTube Music") }).distinctBy { it.url }
    }

    val pickPicture = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch {
            val copied = withContext(Dispatchers.IO) { copyCover(context, uri, key) }
            if (copied != null) { covers = listOf(CoverOption(copied, yourPicture)) + covers; cover = copied }
        }
    }
    val pickLyrics = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            val text = withContext(Dispatchers.IO) {
                runCatching { context.contentResolver.openInputStream(uri)?.use { it.readBytes().decodeToString() } }.getOrNull()
            }
            if (!text.isNullOrBlank()) lyrics = text.take(200_000)
        }
    }

    fun save() {
        saving = true
        val artistText = artists.map { it.name }.filter { it in picked }.joinToString(", ")
        val edit = SongEdit(
            title = title.trim().takeIf { it.isNotEmpty() && it != original.title },
            artist = artistText.takeIf { it.isNotEmpty() && it != original.artist },
            album = album.trim().takeIf { it.isNotEmpty() && it != original.albumName },
            year = year.toIntOrNull(),
            cover = cover?.takeIf { it != original.thumbnailUrl },
            lyrics = lyrics,
            audioId = audioId,
            videoId = videoId.takeUnless { noVideo },
            noVideo = noVideo,
        )
        SongEdits.set(key, edit)
        // A Spotify song: its YouTube copy is the picked one from now on (downloads, Play from YouTube).
        val spotifyId = original.externalId
        val pickedAudio = audio
        if (spotifyId != null && audioId != null && pickedAudio != null && pickedAudio.id == audioId) {
            com.meth.music.data.spotify.SpotifyMatchCache.rememberMatch(
                spotifyId, original.copy(videoId = pickedAudio.id, title = pickedAudio.title, artist = pickedAudio.by),
            )
        }
        scope.launch {
            // Downloaded: download again, so the file has the picked audio and the new tags.
            if (edit != saved && Downloads.verifiedSavedUri(key) != null) {
                Downloads.delete(context, key)
                Downloads.enqueue(context, SongEdits.apply(original))
            }
            onDismiss()
        }
    }

    MethModalSheet(onDismissRequest = onDismiss) {
        Box(Modifier.fillMaxWidth()) {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = 96.dp)) {
                Text(
                    stringResource(R.string.meth_edit_song), color = colors.label, fontSize = 24.sp, fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 18.dp),
                )

                // The cover carousel: the middle one is the chosen cover; the last page adds a picture.
                val pager = rememberPagerState(initialPage = 0) { covers.size + 1 }
                LaunchedEffect(pager, covers) {
                    snapshotFlow { pager.currentPage }.collect { page -> covers.getOrNull(page)?.let { cover = it.url } }
                }
                HorizontalPager(
                    state = pager,
                    contentPadding = PaddingValues(horizontal = 72.dp),
                    pageSpacing = 14.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) { page ->
                    val offset = ((pager.currentPage - page) + pager.currentPageOffsetFraction).absoluteValue.coerceIn(0f, 1f)
                    Box(
                        Modifier.fillMaxWidth().aspectRatio(1f)
                            .graphicsLayer {
                                val scale = lerp(1f, 0.88f, offset)
                                scaleX = scale; scaleY = scale; alpha = lerp(1f, 0.55f, offset)
                            }
                            .clip(RoundedCornerShape(26.dp)).background(colors.card)
                            .clickable {
                                if (page == covers.size) pickPicture.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                else scope.launch { pager.animateScrollToPage(page) }
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        val option = covers.getOrNull(page)
                        if (option != null) {
                            AsyncImage(option.url, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                        } else {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(SfIcons.Add, null, Modifier.size(34.dp), tint = colors.label)
                                Spacer(Modifier.height(6.dp))
                                Text(stringResource(R.string.meth_edit_cover_phone), color = colors.sub, fontSize = 14.sp)
                            }
                        }
                    }
                }
                Text(
                    covers.getOrNull(pager.currentPage)?.from ?: stringResource(R.string.meth_edit_cover_phone),
                    color = colors.sub, fontSize = 14.sp, fontWeight = FontWeight.Medium,
                    textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 8.dp),
                )

                Column(Modifier.padding(horizontal = 18.dp)) {
                    Section(stringResource(R.string.meth_edit_song_name))
                    PillField(title, stringResource(R.string.meth_edit_song_name)) { title = it }

                    Section(stringResource(R.string.meth_edit_video_audio))
                    PickRow(
                        SfIcons.PlayCircle, stringResource(R.string.meth_edit_select_video),
                        when {
                            noVideo -> stringResource(R.string.meth_edit_none)
                            videoId != null -> stringResource(R.string.meth_edit_picked)
                            else -> stringResource(R.string.meth_edit_found_by_meth)
                        },
                    ) { picking = Picking.VIDEO }
                    Spacer(Modifier.height(10.dp))
                    PickRow(
                        SfIcons.Waveform, stringResource(R.string.meth_edit_select_audio),
                        audio?.takeIf { it.id == audioId }?.title
                            ?: stringResource(if (audioId != null) R.string.meth_edit_picked else R.string.meth_edit_found_by_meth),
                    ) { picking = Picking.AUDIO }
                    Section(stringResource(R.string.meth_edit_custom_lyrics))
                    // A slim box: icon on the left, the words beside it.
                    DashedBox(onClick = { pickLyrics.launch(arrayOf("text/*", "application/octet-stream")) }) {
                        Icon(if (lyrics == null) SfIcons.Add else SfIcons.Check, null, Modifier.size(22.dp), tint = colors.label)
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                stringResource(if (lyrics == null) R.string.meth_edit_add_lyrics else R.string.meth_edit_lyrics_loaded),
                                color = colors.label, fontSize = 16.sp, fontWeight = FontWeight.SemiBold,
                            )
                            if (lyrics == null) Text(stringResource(R.string.meth_edit_lyrics_files), color = colors.sub, fontSize = 13.sp)
                        }
                        if (lyrics != null) Text(
                            stringResource(R.string.meth_edit_remove), color = colors.red, fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.clip(CircleShape).clickable { lyrics = null }.padding(horizontal = 12.dp, vertical = 6.dp),
                        )
                    }

                    Section(stringResource(R.string.meth_edit_set_artist))
                    PillField(artistQuery, stringResource(R.string.meth_edit_search_artists), onDone = {
                        val q = artistQuery.trim()
                        if (q.isNotEmpty()) scope.launch {
                            val found = withContext(Dispatchers.IO) { searchArtists(q) }
                            artists = artists + found.filter { f -> artists.none { it.name.equals(f.name, true) } }.take(6)
                        }
                    }) { artistQuery = it }
                    Spacer(Modifier.height(14.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        items(artists, key = { it.name }) { artist ->
                            val on = artist.name in picked
                            Column(
                                Modifier.width(96.dp).clip(RoundedCornerShape(16.dp)).clickable {
                                    picked = if (on) picked - artist.name else picked + artist.name
                                },
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Box(contentAlignment = Alignment.BottomEnd) {
                                    Box(
                                        Modifier.size(88.dp).clip(CircleShape).background(colors.card)
                                            .then(if (on) Modifier.border(3.dp, colors.label, CircleShape) else Modifier),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        if (artist.photo != null) AsyncImage(artist.photo, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                                        else Text(artist.name.take(1).uppercase(), color = colors.label, fontSize = 30.sp, fontWeight = FontWeight.Bold)
                                    }
                                    if (on) Box(
                                        Modifier.size(26.dp).clip(CircleShape).background(colors.label),
                                        contentAlignment = Alignment.Center,
                                    ) { Icon(SfIcons.Check, null, Modifier.size(15.dp), tint = colors.sheet) }
                                }
                                Spacer(Modifier.height(8.dp))
                                Text(artist.name, color = colors.label, fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }

                    Section(stringResource(R.string.meth_edit_more_details))
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Column(Modifier.weight(2f)) {
                            Text(stringResource(R.string.meth_edit_album), color = colors.sub, fontSize = 14.sp, modifier = Modifier.padding(start = 4.dp, bottom = 8.dp))
                            PillField(album, stringResource(R.string.meth_edit_album)) { album = it }
                        }
                        Column(Modifier.weight(1f)) {
                            Text(stringResource(R.string.meth_edit_year), color = colors.sub, fontSize = 14.sp, modifier = Modifier.padding(start = 4.dp, bottom = 8.dp))
                            PillField(year, stringResource(R.string.meth_edit_release_year), number = true) { year = it.filter(Char::isDigit).take(4) }
                        }
                    }


                    Spacer(Modifier.height(18.dp))
                    Text(
                        stringResource(R.string.meth_edit_reset), color = colors.red, fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().clip(CircleShape).clickable { SongEdits.set(key, SongEdit()); onDismiss() }.padding(12.dp),
                    )
                }
            }
            // OK, pinned at the bottom.
            Box(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(horizontal = 18.dp, vertical = 12.dp)
                    .height(60.dp).clip(CircleShape).background(colors.card)
                    .clickable(enabled = !saving) { save() },
                contentAlignment = Alignment.Center,
            ) {
                if (saving) CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp, color = colors.label)
                else Text(stringResource(R.string.meth_edit_ok), color = colors.label, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            }
        }
    }

    picking?.let { what ->
        MediaPickerSheet(
            what = what,
            original = original,
            chosenId = if (what == Picking.AUDIO) audioId else videoId,
            noVideo = noVideo,
            onPick = { choice ->
                when (what) {
                    Picking.AUDIO -> { audioId = choice?.id?.takeIf { it != key }; audio = choice }
                    Picking.VIDEO -> { videoId = choice?.id; noVideo = false }
                }
                picking = null
            },
            onNone = { noVideo = true; videoId = null; picking = null },
            onDismiss = { picking = null },
        )
    }
}

/** Select audio / Select video: YouTube results for a search; the length helps find the right one. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MediaPickerSheet(
    what: Picking,
    original: Song,
    chosenId: String?,
    noVideo: Boolean,
    onPick: (MediaChoice?) -> Unit,
    onNone: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = methSheetColors()
    var query by remember { mutableStateOf("${original.title} ${original.artist}") }
    var tick by remember { mutableStateOf(0) }
    var results by remember { mutableStateOf<List<MediaChoice>?>(null) }
    LaunchedEffect(tick) {
        results = null
        results = withContext(Dispatchers.IO) {
            if (what == Picking.AUDIO) (searchMedia(query, SearchFilter.SONGS) + searchMedia(query, SearchFilter.VIDEOS)).distinctBy { it.id }.take(14)
            else searchMedia(query, SearchFilter.VIDEOS).take(14)
        }
    }
    val preview = rememberSongPreview()
    MethModalSheet(onDismissRequest = { preview.stop(); onDismiss() }) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp).padding(bottom = 16.dp)) {
            Text(
                stringResource(if (what == Picking.AUDIO) R.string.meth_edit_select_audio else R.string.meth_edit_select_video),
                color = colors.label, fontSize = 22.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 6.dp),
            )
            Text(
                stringResource(if (what == Picking.AUDIO) R.string.meth_edit_audio_sub else R.string.meth_edit_video_sub),
                color = colors.sub, fontSize = 13.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(bottom = 14.dp),
            )
            // The video preview shows here, above the list.
            if (what == Picking.VIDEO && preview.playingId != null) {
                Box(
                    Modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(RoundedCornerShape(20.dp)).background(Color.Black),
                    contentAlignment = Alignment.Center,
                ) {
                    AndroidView(
                        factory = { TextureView(it).also(preview::attach) },
                        onRelease = { preview.attach(null) },
                        modifier = Modifier.fillMaxSize(),
                    )
                    if (preview.loading) CircularProgressIndicator(Modifier.size(26.dp), strokeWidth = 2.dp, color = Color.White)
                }
                Spacer(Modifier.height(12.dp))
            }
            PillField(query, stringResource(R.string.search), onDone = { preview.stop(); tick++ }) { query = it }
            Text(
                stringResource(R.string.meth_edit_preview_hint), color = colors.sub, fontSize = 12.sp,
                modifier = Modifier.padding(start = 6.dp, top = 8.dp, bottom = 10.dp),
            )
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(colors.card)) {
                ChoiceRow(
                    MediaChoice(original.videoId, stringResource(R.string.meth_edit_found_by_meth), original.artist, original.durationText, original.thumbnailUrl),
                    chosen = chosenId == null && !(what == Picking.VIDEO && noVideo),
                ) { preview.stop(); onPick(null) }
                if (what == Picking.VIDEO) {
                    ChoiceRow(MediaChoice("none", stringResource(R.string.meth_edit_none), stringResource(R.string.meth_edit_no_video_sub), null, null), chosen = noVideo) { preview.stop(); onNone() }
                }
                when (val list = results) {
                    null -> Box(Modifier.fillMaxWidth().padding(22.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp, color = colors.sub)
                    }
                    else -> list.filter { it.id != original.videoId }.forEach { choice ->
                        ChoiceRow(
                            choice, chosen = chosenId == choice.id,
                            previewing = preview.playingId == choice.id,
                            previewLoading = preview.playingId == choice.id && preview.loading,
                            previewFailed = preview.failedId == choice.id,
                            onPreview = { preview.toggle(choice.id, withVideo = what == Picking.VIDEO) },
                        ) { preview.stop(); onPick(choice) }
                    }
                }
            }
        }
    }
}

@Composable
private fun Section(text: String) {
    Text(text, color = methSheetColors().label, fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 22.dp, bottom = 12.dp))
}

/** Mochy's field: a filled, fully rounded box, no outline. The keyboard's search key runs [onDone]. */
@Composable
private fun PillField(value: String, hint: String, number: Boolean = false, onDone: (() -> Unit)? = null, onChange: (String) -> Unit) {
    val colors = methSheetColors()
    BasicTextField(
        value = value, onValueChange = onChange, singleLine = true,
        textStyle = TextStyle(color = colors.label, fontSize = 17.sp),
        cursorBrush = SolidColor(colors.label),
        keyboardOptions = KeyboardOptions(
            keyboardType = if (number) KeyboardType.Number else KeyboardType.Text,
            imeAction = if (onDone != null) ImeAction.Search else ImeAction.Done,
        ),
        keyboardActions = KeyboardActions(onSearch = { onDone?.invoke() }),
        modifier = Modifier.fillMaxWidth(),
        decorationBox = { inner ->
            Box(
                Modifier.fillMaxWidth().heightIn(min = 58.dp).clip(CircleShape).background(colors.card).padding(horizontal = 22.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (value.isEmpty()) Text(hint, color = colors.sub, fontSize = 17.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                inner()
            }
        },
    )
}

@Composable
private fun DashedBox(onClick: () -> Unit, content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit) {
    val colors = methSheetColors()
    Row(
        Modifier.fillMaxWidth().heightIn(min = 68.dp)
            .drawBehind {
                drawRoundRect(
                    color = colors.sub.copy(alpha = 0.7f),
                    style = Stroke(width = 1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f))),
                    cornerRadius = CornerRadius(22.dp.toPx()),
                )
            }
            .clip(RoundedCornerShape(22.dp)).clickable(onClick = onClick).padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) { content() }
}

@Composable
private fun PickRow(icon: ImageVector, label: String, value: String, onClick: () -> Unit) {
    val colors = methSheetColors()
    Row(
        Modifier.fillMaxWidth().heightIn(min = 62.dp).clip(RoundedCornerShape(24.dp)).background(colors.card)
            .clickable(onClick = onClick).padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, Modifier.size(24.dp), tint = colors.label)
        Spacer(Modifier.width(16.dp))
        Text(label, color = colors.label, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
        Text(value, color = colors.sub, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.End,
            modifier = Modifier.padding(start = 10.dp).width(150.dp))
    }
}

@Composable
private fun ChoiceRow(
    choice: MediaChoice,
    chosen: Boolean,
    previewing: Boolean = false,
    previewLoading: Boolean = false,
    previewFailed: Boolean = false,
    onPreview: (() -> Unit)? = null,
    onPick: () -> Unit,
) {
    val colors = methSheetColors()
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onPick).padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(50.dp).clip(RoundedCornerShape(12.dp)).background(colors.sheet), contentAlignment = Alignment.Center) {
            if (choice.art != null) AsyncImage(choice.art, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            else Icon(SfIcons.VisibilityOff, null, Modifier.size(22.dp), tint = colors.sub)
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(choice.title, color = colors.label, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                if (previewFailed) stringResource(R.string.meth_edit_preview_failed)
                else listOfNotNull(choice.by.takeIf { it.isNotBlank() }, choice.length).joinToString(" · "),
                color = if (previewFailed) colors.red else colors.sub, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
        if (onPreview != null) {
            Spacer(Modifier.width(8.dp))
            // Preview: a clear round button, so people can listen before they pick.
            Row(
                Modifier.clip(CircleShape).background(if (previewing) colors.label else colors.sheet)
                    .clickable(onClick = onPreview).padding(horizontal = 12.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val tint = if (previewing) colors.sheet else colors.label
                if (previewLoading) CircularProgressIndicator(Modifier.size(14.dp), strokeWidth = 2.dp, color = tint)
                else Icon(if (previewing) SfIcons.Pause else SfIcons.Play, null, Modifier.size(14.dp), tint = tint)
                Spacer(Modifier.width(5.dp))
                Text(
                    stringResource(if (previewing) R.string.meth_edit_preview_stop else R.string.meth_edit_preview),
                    color = tint, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                )
            }
        }
        Spacer(Modifier.width(10.dp))
        Box(
            Modifier.size(24.dp).clip(CircleShape)
                .then(if (chosen) Modifier.background(colors.label) else Modifier.border(2.dp, colors.sub.copy(alpha = 0.5f), CircleShape)),
            contentAlignment = Alignment.Center,
        ) { if (chosen) Icon(SfIcons.Check, null, Modifier.size(15.dp), tint = colors.sheet) }
    }
}

private suspend fun searchMedia(query: String, filter: SearchFilter): List<MediaChoice> =
    YtMusicRepository.search(query, filter).getOrNull().orEmpty().mapNotNull { result ->
        val song = when (result) {
            is SearchResult.TopTrack -> result.song
            is SearchResult.Track -> result.song
            else -> null
        } ?: return@mapNotNull null
        MediaChoice(song.videoId, song.title, song.artist, song.durationText, song.thumbnailUrl)
    }

private suspend fun searchArtists(query: String): List<ArtistChoice> =
    YtMusicRepository.search(query, SearchFilter.ARTISTS).getOrNull().orEmpty().mapNotNull { result ->
        (result as? SearchResult.Browse)?.item?.takeIf { it.type == BrowseType.ARTIST }?.let { ArtistChoice(it.title, it.thumbnailUrl) }
    }

/** Apple Music's covers for the song, large (iTunes search; no key). Empty on any failure. */
private fun appleCovers(title: String, artist: String): List<String> = runCatching {
    val term = URLEncoder.encode("$title $artist", "UTF-8")
    val connection = URL("https://itunes.apple.com/search?term=$term&entity=song&limit=5").openConnection() as HttpURLConnection
    connection.connectTimeout = 6_000
    connection.readTimeout = 6_000
    val body = connection.inputStream.use { it.readBytes().decodeToString() }
    val results = JSONObject(body).optJSONArray("results") ?: return@runCatching emptyList()
    (0 until results.length()).mapNotNull { i ->
        results.optJSONObject(i)?.optString("artworkUrl100")?.takeIf { it.isNotBlank() }?.replace("100x100bb", "1000x1000bb")
    }.distinct().take(3)
}.getOrDefault(emptyList())

/** Copies a picked picture into METH, so the cover stays after the original is moved or deleted. */
private fun copyCover(context: Context, uri: Uri, key: String): String? = runCatching {
    val dir = File(context.filesDir, "covers").apply { mkdirs() }
    val target = File(dir, "${key.hashCode().toUInt()}-${System.currentTimeMillis()}.jpg")
    context.contentResolver.openInputStream(uri)?.use { input -> target.outputStream().use { input.copyTo(it) } } ?: return null
    Uri.fromFile(target).toString()
}.getOrNull()
