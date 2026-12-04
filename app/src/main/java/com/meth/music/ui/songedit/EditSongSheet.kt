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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.meth.music.R
import com.meth.music.data.YtMusicRepository
import com.meth.music.data.edits.SongEdit
import com.meth.music.data.edits.SongEdits
import com.meth.music.data.model.SearchFilter
import com.meth.music.data.model.SearchResult
import com.meth.music.data.model.Song
import com.meth.music.download.Downloads
import com.meth.music.ui.components.MethGroup
import com.meth.music.ui.components.MethModalSheet
import com.meth.music.ui.components.MethPill
import com.meth.music.ui.components.MethRow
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

/**
 * METH: Edit song (idea from Mochy Music, GPL-3.0; METH's own code). Opened from the song menu.
 * Changes the title, artist, album, year, cover and lyrics, and picks the audio (and video) that
 * plays for the song, for when METH matched the wrong one. Saved in [SongEdits]; a downloaded
 * song is downloaded again so its file gets the new audio and tags.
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

/** One audio choice in Pick the audio: a YouTube song or video. */
private data class AudioChoice(val id: String, val title: String, val by: String, val length: String?, val art: String?)

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun EditSongSheet(original: Song, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val colors = methSheetColors()
    val key = original.videoId
    val saved = remember(key) { SongEdits.of(original) ?: SongEdit() }

    var title by remember { mutableStateOf(saved.title ?: original.title) }
    var artist by remember { mutableStateOf(saved.artist ?: original.artist) }
    var album by remember { mutableStateOf(saved.album ?: original.albumName.orEmpty()) }
    var year by remember { mutableStateOf(saved.year?.toString().orEmpty()) }
    var cover by remember { mutableStateOf(saved.cover ?: original.thumbnailUrl) }
    var lyrics by remember { mutableStateOf(saved.lyrics) }
    var audioId by remember { mutableStateOf(saved.audioId) }
    var noVideo by remember { mutableStateOf(saved.noVideo) }
    var saving by remember { mutableStateOf(false) }

    // Covers: the song's own, then Apple Music's and the audio results' pictures.
    var covers by remember { mutableStateOf(listOfNotNull(original.thumbnailUrl, saved.cover).distinct()) }
    var choices by remember { mutableStateOf<List<AudioChoice>?>(null) }
    var query by remember { mutableStateOf("${original.title} ${original.artist}") }
    var searchTick by remember { mutableStateOf(0) }

    LaunchedEffect(searchTick) {
        choices = null
        val found = withContext(Dispatchers.IO) { searchAudio(query) }
        choices = found
        covers = (covers + found.mapNotNull { it.art }).distinct()
    }
    LaunchedEffect(Unit) {
        val apple = withContext(Dispatchers.IO) { appleCovers(original.title, original.artist) }
        covers = (covers + apple).distinct()
    }

    val pickPicture = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch {
            val copied = withContext(Dispatchers.IO) { copyCover(context, uri, key) }
            if (copied != null) { cover = copied; covers = listOf(copied) + covers }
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

    MethModalSheet(onDismissRequest = onDismiss) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 14.dp).padding(bottom = 16.dp),
        ) {
            Text(
                stringResource(R.string.meth_edit_song), color = colors.label, fontSize = 22.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(start = 6.dp, top = 4.dp, bottom = 14.dp),
            )

            // Cover: a row to pick from, the chosen one ringed; the first tile adds a picture.
            Label(stringResource(R.string.meth_edit_cover))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(bottom = 16.dp)) {
                item {
                    Box(
                        Modifier.size(92.dp).clip(RoundedCornerShape(14.dp)).background(colors.card)
                            .clickable { pickPicture.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(SfIcons.Appearance, null, tint = colors.label, modifier = Modifier.size(24.dp))
                            Text(stringResource(R.string.meth_edit_cover_phone), color = colors.sub, fontSize = 11.sp)
                        }
                    }
                }
                items(covers) { url ->
                    val chosen = url == cover
                    AsyncImage(
                        model = url, contentDescription = null, contentScale = ContentScale.Crop,
                        modifier = Modifier.size(92.dp).clip(RoundedCornerShape(14.dp))
                            .then(if (chosen) Modifier.border(3.dp, colors.label, RoundedCornerShape(14.dp)) else Modifier)
                            .clickable { cover = url },
                    )
                }
            }

            // Details.
            Label(stringResource(R.string.meth_edit_section_details))
            Field(stringResource(R.string.meth_edit_title), title) { title = it }
            Field(stringResource(R.string.meth_edit_artist), artist) { artist = it }
            Field(stringResource(R.string.meth_edit_album), album) { album = it }
            Field(stringResource(R.string.meth_edit_year), year, number = true) { year = it.filter(Char::isDigit).take(4) }
            Spacer(Modifier.height(14.dp))

            // Lyrics from a file.
            MethGroup {
                MethRow(
                    SfIcons.Quote,
                    stringResource(if (lyrics == null) R.string.meth_edit_lyrics_load else R.string.meth_edit_lyrics_loaded),
                    onClick = { pickLyrics.launch(arrayOf("text/*", "application/octet-stream")) },
                    description = stringResource(R.string.meth_edit_lyrics_sub),
                    trailing = if (lyrics != null) {
                        { Text(stringResource(R.string.meth_edit_remove), color = colors.red, fontSize = 14.sp, modifier = Modifier.clickable { lyrics = null }.padding(8.dp)) }
                    } else null,
                )
                MethRow(
                    SfIcons.VisibilityOff,
                    stringResource(R.string.meth_edit_no_video),
                    onClick = { noVideo = !noVideo },
                    description = stringResource(R.string.meth_edit_no_video_sub),
                    trailing = { Check(noVideo) },
                )
            }
            Spacer(Modifier.height(16.dp))

            // Pick the audio: YouTube songs and videos for the search; the length helps find the right one.
            Label(stringResource(R.string.meth_edit_audio))
            Text(stringResource(R.string.meth_edit_audio_sub), color = colors.sub, fontSize = 13.sp, modifier = Modifier.padding(start = 6.dp, bottom = 8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) { Field(stringResource(R.string.search), query) { query = it } }
                Spacer(Modifier.width(8.dp))
                MethPill(stringResource(R.string.search), onClick = { searchTick++ })
            }
            Spacer(Modifier.height(6.dp))
            MethGroup {
                AudioRow(
                    AudioChoice(key, stringResource(R.string.meth_edit_audio_original), original.artist, original.durationText, original.thumbnailUrl),
                    chosen = audioId == null,
                ) { audioId = null }
                when (val list = choices) {
                    null -> Box(Modifier.fillMaxWidth().padding(18.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp, color = colors.sub)
                    }
                    else -> list.filter { it.id != key }.forEach { choice ->
                        AudioRow(choice, chosen = audioId == choice.id) { audioId = choice.id }
                    }
                }
            }
            Spacer(Modifier.height(18.dp))

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally)) {
                MethPill(stringResource(R.string.meth_edit_reset), onClick = {
                    SongEdits.set(key, SongEdit()); onDismiss()
                })
                MethPill(stringResource(if (saving) R.string.meth_edit_saving else R.string.save), enabled = !saving, onClick = {
                    saving = true
                    val edit = SongEdit(
                        title = title.trim().takeIf { it.isNotEmpty() && it != original.title },
                        artist = artist.trim().takeIf { it.isNotEmpty() && it != original.artist },
                        album = album.trim().takeIf { it.isNotEmpty() && it != original.albumName },
                        year = year.toIntOrNull(),
                        cover = cover?.takeIf { it != original.thumbnailUrl },
                        lyrics = lyrics,
                        audioId = audioId,
                        noVideo = noVideo,
                    )
                    val audioChanged = edit.audioId != saved.audioId
                    SongEdits.set(key, edit)
                    // A Spotify song: its YouTube copy is the picked one from now on (play from YouTube, downloads).
                    original.externalId?.let { spotifyId ->
                        val picked = edit.audioId
                        val chosen = choices?.firstOrNull { it.id == picked }
                        if (picked != null && chosen != null) {
                            com.meth.music.data.spotify.SpotifyMatchCache.rememberMatch(
                                spotifyId, original.copy(videoId = picked, title = chosen.title, artist = chosen.by),
                            )
                        }
                    }
                    scope.launch {
                        // Downloaded: download again, so the file has the picked audio and the new tags.
                        if (audioChanged || edit != saved) {
                            val onDisk = Downloads.verifiedSavedUri(key) != null
                            if (onDisk) {
                                Downloads.delete(context, key)
                                Downloads.enqueue(context, SongEdits.apply(original))
                            }
                        }
                        onDismiss()
                    }
                })
            }
        }
    }
}

@Composable
private fun Label(text: String) {
    Text(text, color = methSheetColors().sub, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 6.dp, bottom = 8.dp))
}

@Composable
private fun Field(label: String, value: String, number: Boolean = false, onChange: (String) -> Unit) {
    val colors = methSheetColors()
    OutlinedTextField(
        value = value, onValueChange = onChange, singleLine = true,
        label = { Text(label) },
        keyboardOptions = if (number) KeyboardOptions(keyboardType = KeyboardType.Number) else KeyboardOptions.Default,
        shape = RoundedCornerShape(14.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = colors.label, unfocusedTextColor = colors.label,
            focusedBorderColor = colors.label, unfocusedBorderColor = colors.sub.copy(alpha = 0.4f),
            focusedLabelColor = colors.label, unfocusedLabelColor = colors.sub, cursorColor = colors.label,
        ),
        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
    )
}

@Composable
private fun Check(on: Boolean) {
    val colors = methSheetColors()
    Box(
        Modifier.size(24.dp).clip(CircleShape)
            .then(if (on) Modifier.background(colors.label) else Modifier.border(2.dp, colors.sub.copy(alpha = 0.5f), CircleShape)),
        contentAlignment = Alignment.Center,
    ) { if (on) Icon(SfIcons.Check, null, Modifier.size(15.dp), tint = colors.sheet) }
}

@Composable
private fun AudioRow(choice: AudioChoice, chosen: Boolean, onPick: () -> Unit) {
    val colors = methSheetColors()
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onPick).padding(horizontal = 14.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AsyncImage(
            model = choice.art, contentDescription = null, contentScale = ContentScale.Crop,
            modifier = Modifier.size(46.dp).clip(RoundedCornerShape(10.dp)).background(colors.card),
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(choice.title, color = colors.label, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                listOfNotNull(choice.by.takeIf { it.isNotBlank() }, choice.length).joinToString(" · "),
                color = colors.sub, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(10.dp))
        Check(chosen)
    }
}

/** YouTube Music songs, then videos, for [query]: up to 12, no repeats. */
private suspend fun searchAudio(query: String): List<AudioChoice> {
    suspend fun of(filter: SearchFilter) = YtMusicRepository.search(query, filter).getOrNull().orEmpty().mapNotNull { result ->
        val song = when (result) {
            is SearchResult.TopTrack -> result.song
            is SearchResult.Track -> result.song
            else -> null
        } ?: return@mapNotNull null
        AudioChoice(song.videoId, song.title, song.artist, song.durationText, song.thumbnailUrl)
    }
    return (of(SearchFilter.SONGS) + of(SearchFilter.VIDEOS)).distinctBy { it.id }.take(12)
}

/** Apple Music's covers for the song, large (iTunes search; no key). Empty on any failure. */
private fun appleCovers(title: String, artist: String): List<String> = runCatching {
    val term = URLEncoder.encode("$title $artist", "UTF-8")
    val connection = URL("https://itunes.apple.com/search?term=$term&entity=song&limit=6").openConnection() as HttpURLConnection
    connection.connectTimeout = 6_000
    connection.readTimeout = 6_000
    val body = connection.inputStream.use { it.readBytes().decodeToString() }
    val results = JSONObject(body).optJSONArray("results") ?: return@runCatching emptyList()
    (0 until results.length()).mapNotNull { i ->
        results.optJSONObject(i)?.optString("artworkUrl100")?.takeIf { it.isNotBlank() }?.replace("100x100bb", "1000x1000bb")
    }.distinct()
}.getOrDefault(emptyList())

/** Copies a picked picture into METH, so the cover stays after the original is moved or deleted. */
private fun copyCover(context: Context, uri: Uri, key: String): String? = runCatching {
    val dir = File(context.filesDir, "covers").apply { mkdirs() }
    val target = File(dir, "${key.hashCode().toUInt()}-${System.currentTimeMillis()}.jpg")
    context.contentResolver.openInputStream(uri)?.use { input -> target.outputStream().use { input.copyTo(it) } } ?: return null
    Uri.fromFile(target).toString()
}.getOrNull()
