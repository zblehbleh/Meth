package com.meth.music.ui.library

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.LibraryAdd
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.meth.music.R
import com.meth.music.data.model.PlaylistPrivacy
import com.meth.music.data.model.Song
import com.meth.music.dj.CustomMix
import com.meth.music.dj.DjMemory
import com.meth.music.playback.playSongs
import com.meth.music.playback.rememberMediaController
import com.meth.music.ui.MainViewModel
import com.meth.music.ui.screens.KilexChip
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class MixPage { PICK, ADJUST, RESULT }

/**
 * Meth: "New → Mix", as YouTube Music has it, in Meth's own look. Pick artists or genres (a
 * grid, with a search), tune it (artist variety, music discovery, filters), and get a mix to
 * play now or keep in the Library.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MixBuilderSheet(viewModel: MainViewModel, onClose: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val controller = rememberMediaController()
    var page by remember { mutableStateOf(MixPage.PICK) }
    val picks = remember { mutableStateListOf<CustomMix.Seed>() }
    var settings by remember { mutableStateOf(CustomMix.Settings()) }
    var songs by remember { mutableStateOf<List<Song>?>(null) }
    // METH: when every pick is an artist, the mix is YouTube Music's own (its id, else null).
    var youTubeMix by remember { mutableStateOf<String?>(null) }
    val nothing = stringResource(R.string.meth_mix_nothing)
    // Liked songs from every service: a tile of their own, and a hint of who the listener plays.
    val library by viewModel.library.collectAsState()
    val liked = (library as? com.meth.music.data.model.UiState.Success)?.data?.likedSongs.orEmpty()

    fun make() {
        page = MixPage.RESULT
        songs = null
        youTubeMix = null
        scope.launch {
            val id = com.meth.music.dj.YouTubeMix.idFor(picks.toList(), settings)
            val fromYouTube = id?.let { com.meth.music.dj.YouTubeMix.songs(it) }.orEmpty()
            if (id != null && fromYouTube.size >= YOUTUBE_MIX_MIN_SONGS) {
                youTubeMix = id
                songs = fromYouTube
                return@launch
            }
            val made = CustomMix.build(picks.toList(), settings, liked)
            if (made.isEmpty()) {
                Toast.makeText(context, nothing, Toast.LENGTH_SHORT).show()
                page = MixPage.PICK
            } else {
                songs = made
            }
        }
    }

    // A page of its own over the app, not a sheet: scrolling the grid can never pull it away.
    androidx.compose.ui.window.Dialog(
        onDismissRequest = { if (page == MixPage.PICK) onClose() else page = MixPage.PICK },
        properties = androidx.compose.ui.window.DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        // Slides up into place, the way a full page opens.
        val shown = remember { androidx.compose.animation.core.Animatable(0f) }
        LaunchedEffect(Unit) { shown.animateTo(1f, androidx.compose.animation.core.tween(280)) }
        BackHandler { if (page == MixPage.PICK) onClose() else page = MixPage.PICK }
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    alpha = shown.value
                    translationY = (1f - shown.value) * size.height * 0.08f
                }
                .background(MaterialTheme.colorScheme.background)
                .statusBarsPadding()
                .navigationBarsPadding(),
        ) {
            AnimatedContent(page, transitionSpec = { fadeIn() togetherWith fadeOut() }, label = "mix-page") { shown ->
                when (shown) {
                    MixPage.PICK -> PickPage(picks, liked, onClose)
                    MixPage.ADJUST -> AdjustPage(settings, { settings = it }, onBack = { page = MixPage.PICK }, onClose = onClose)
                    MixPage.RESULT -> ResultPage(
                        title = CustomMix.title(picks, settings),
                        picks = picks,
                        songs = songs,
                        kind = when {
                            songs == null -> null
                            youTubeMix != null -> stringResource(R.string.meth_mix_kind_youtube)
                            picks.all { it.isArtist && !it.isLikes } -> stringResource(R.string.meth_mix_kind_ours_unknown)
                            else -> stringResource(R.string.meth_mix_kind_ours_songs)
                        },
                        onBack = { page = MixPage.PICK },
                        onPlay = { index ->
                            val list = songs ?: return@ResultPage
                            scope.launch {
                                DjMemory.startSession(list)
                                controller?.playSongs(list, index)
                            }
                        },
                        onSave = {
                            val list = songs ?: return@ResultPage
                            val mixId = youTubeMix
                            if (mixId != null) {
                                val title = CustomMix.title(picks, settings)
                                scope.launch {
                                    val saved = com.meth.music.dj.YouTubeMix.save(mixId)
                                    Toast.makeText(
                                        context,
                                        context.getString(if (saved) R.string.meth_mix_saved_youtube else R.string.meth_mix_save_failed, title),
                                        Toast.LENGTH_SHORT,
                                    ).show()
                                    if (saved) {
                                        viewModel.loadLibrary()
                                        viewModel.openDetail("VL$mixId", title, context.getString(R.string.meth_mix_label), list.firstOrNull()?.thumbnailUrl, knownSongs = list)
                                    }
                                    onClose()
                                }
                                return@ResultPage
                            }
                            viewModel.createPlaylistWithVideoIds(CustomMix.title(picks, settings), PlaylistPrivacy.PRIVATE, list.map { it.videoId }, list) { id, made, local ->
                                // METH: a saved mix keeps its recipe and gets new songs every day.
                                if (id != null && !local) com.meth.music.dj.LivingMixes.remember(id, made, picks.toList(), settings)
                                Toast.makeText(context, context.getString(R.string.meth_mix_saved, made), Toast.LENGTH_SHORT).show()
                                // The new playlist opens with its songs at once: YouTube Music
                                // takes a moment before a new playlist lists them.
                                id?.let {
                                    viewModel.openDetail(
                                        it, made,
                                        context.resources.getQuantityString(R.plurals.meth_mix_song_count, list.size, list.size),
                                        list.firstOrNull()?.thumbnailUrl,
                                        knownSongs = list,
                                    )
                                }
                            }
                            onClose()
                        },
                    )
                }
            }
            // Tune and Done, along the foot of the pick and tune pages.
            if (page != MixPage.RESULT) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .background(Brush.verticalGradient(listOf(Color.Transparent, MaterialTheme.colorScheme.background)))
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                ) {
                    val tuning = page == MixPage.ADJUST
                    Box(
                        Modifier
                            .size(52.dp)
                            .clip(CircleShape)
                            .background(if (tuning) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.surfaceVariant)
                            .clickable { page = if (tuning) MixPage.PICK else MixPage.ADJUST },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            Icons.Rounded.Tune,
                            stringResource(R.string.meth_mix_adjust),
                            tint = if (tuning) MaterialTheme.colorScheme.background else MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    val ready = picks.isNotEmpty()
                    Box(
                        Modifier
                            .weight(1f)
                            .height(52.dp)
                            .clip(CircleShape)
                            .background(if (ready) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant)
                            .clickable(enabled = ready) { make() },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            stringResource(R.string.meth_mix_done),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (ready) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TopRow(start: @Composable () -> Unit, end: @Composable () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().height(64.dp).padding(start = 16.dp, end = 8.dp),
    ) {
        Box(Modifier.weight(1f)) { start() }
        end()
    }
}

@Composable
private fun PickPage(picks: MutableList<CustomMix.Seed>, liked: List<Song>, onClose: () -> Unit) {
    var suggestions by remember { mutableStateOf<List<CustomMix.Seed>>(emptyList()) }
    var loaded by remember { mutableStateOf(false) }
    var searching by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var found by remember { mutableStateOf<List<CustomMix.Seed>?>(null) }
    LaunchedEffect(liked.isNotEmpty()) {
        val first = CustomMix.suggestions(liked)
        // Anything picked from a search stays on the grid, ticked.
        suggestions = (picks.filter { p -> first.none { it.key == p.key } } + first).distinctBy { it.key }
        loaded = true
        // Then real pictures: artists' own photos, a cover for each genre. A few at a time.
        val gate = kotlinx.coroutines.sync.Semaphore(PICTURE_PARALLEL)
        kotlinx.coroutines.coroutineScope {
            first.forEach { seed ->
                launch {
                    gate.acquire()
                    try {
                        val better = CustomMix.picture(seed) ?: return@launch
                        suggestions = suggestions.map { if (it.key == seed.key) better else it }
                    } finally {
                        gate.release()
                    }
                }
            }
        }
    }
    LaunchedEffect(query) {
        if (query.isBlank()) { found = null; return@LaunchedEffect }
        delay(SEARCH_DEBOUNCE_MS)
        found = CustomMix.searchArtists(query)
    }
    val focus = remember { FocusRequester() }
    Column(Modifier.fillMaxSize()) {
        TopRow(
            start = {
                when {
                    searching -> SearchField(query, { query = it }, focus)
                    picks.isEmpty() -> Text(
                        stringResource(R.string.meth_mix_pick),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    // What's picked so far, overlapped, as a little stack.
                    else -> Row {
                        picks.takeLast(MAX_STACK).forEachIndexed { i, seed ->
                            SeedArt(seed, Modifier.offset(x = (-10 * i).dp).size(40.dp).border(1.5.dp, MaterialTheme.colorScheme.background, if (seed.isArtist) CircleShape else RoundedCornerShape(8.dp)))
                        }
                    }
                }
            },
            end = {
                IconButton(onClick = { searching = !searching; if (!searching) query = "" }) {
                    Icon(if (searching) Icons.Rounded.Close else Icons.Rounded.Search, stringResource(R.string.meth_mix_search))
                }
                if (!searching) IconButton(onClick = onClose) { Icon(Icons.Rounded.Close, stringResource(R.string.meth_back)) }
            },
        )
        LaunchedEffect(searching) { if (searching) runCatching { focus.requestFocus() } }
        val shown = (found ?: suggestions).distinctBy { it.key }
        if (shown.isEmpty()) {
            Box(Modifier.fillMaxWidth().padding(top = 80.dp), contentAlignment = Alignment.Center) {
                if (query.isBlank() && !loaded) CircularProgressIndicator() else Text(stringResource(R.string.meth_mix_no_artists), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        LazyVerticalGrid(
            // METH: three across on a phone, more on a tablet (not three giant circles).
            columns = GridCells.Adaptive(104.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 100.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
            modifier = Modifier.weight(1f),
        ) {
            items(shown, key = { it.key }) { seed ->
                val on = picks.any { it.key == seed.key }
                PickTile(seed, on) {
                    if (on) {
                        picks.removeAll { it.key == seed.key }
                    } else if (picks.size < MAX_PICKS) {
                        picks += seed
                        // Picked from a search: back to the grid, with it at the front, ticked.
                        if (found != null) {
                            suggestions = (listOf(seed) + suggestions).distinctBy { it.key }
                            query = ""
                            searching = false
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchField(query: String, onQuery: (String) -> Unit, focus: FocusRequester) {
    Box(
        Modifier
            .fillMaxWidth()
            .padding(end = 4.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        if (query.isEmpty()) Text(stringResource(R.string.meth_mix_search_hint), color = MaterialTheme.colorScheme.onSurfaceVariant)
        BasicTextField(
            value = query,
            onValueChange = onQuery,
            singleLine = true,
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onBackground),
            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(),
            modifier = Modifier.fillMaxWidth().focusRequester(focus),
        )
    }
}

/** A genre's tile colour: the same one every time for the same genre. */
private fun genreColor(name: String): Color = GENRE_COLORS[(name.lowercase().hashCode() and 0x7fffffff) % GENRE_COLORS.size]

@Composable
private fun SeedArt(seed: CustomMix.Seed, modifier: Modifier) {
    val shape = if (seed.isArtist) CircleShape else RoundedCornerShape(8.dp)
    Box(modifier.clip(shape).background(if (seed.isArtist) MaterialTheme.colorScheme.surfaceVariant else genreColor(seed.name)), contentAlignment = Alignment.Center) {
        when {
            seed.isArtist && seed.image != null ->
                AsyncImage(seed.image, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            seed.isArtist ->
                Text(seed.name.take(1).uppercase(), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
            seed.isLikes -> {
                // Liked songs: the app's colour with a heart, as every service draws it.
                Box(
                    Modifier.fillMaxSize().background(Brush.linearGradient(listOf(MaterialTheme.colorScheme.primary, Color(0xFF3A1C71)))),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.Favorite, null, tint = Color.White, modifier = Modifier.fillMaxSize(0.45f))
                }
            }
            seed.image != null -> {
                // A genre: a cover of that music, washed in the genre's colour, its name on it.
                AsyncImage(seed.image, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(genreColor(seed.name).copy(alpha = 0.25f), genreColor(seed.name).copy(alpha = 0.85f)))))
            }
            else -> Icon(Icons.Rounded.GraphicEq, null, tint = Color.White, modifier = Modifier.fillMaxSize(0.6f))
        }
    }
}

@Composable
private fun PickTile(seed: CustomMix.Seed, on: Boolean, onClick: () -> Unit) {
    val dim by animateFloatAsState(if (on) 0.45f else 0f, label = "pick-dim")
    val shape = if (seed.isArtist) CircleShape else RoundedCornerShape(10.dp)
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable(onClick = onClick)) {
        Box(Modifier.fillMaxWidth().aspectRatio(1f), contentAlignment = Alignment.Center) {
            SeedArt(seed, Modifier.fillMaxSize().then(if (on) Modifier.border(2.dp, Color.White, shape) else Modifier))
            Box(Modifier.fillMaxSize().clip(shape).background(Color.Black.copy(alpha = dim)))
            if (on) Icon(Icons.Rounded.Check, null, tint = Color.White, modifier = Modifier.size(34.dp))
        }
        Spacer(Modifier.height(8.dp))
        Text(
            seed.name,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AdjustPage(
    settings: CustomMix.Settings,
    onChange: (CustomMix.Settings) -> Unit,
    onBack: () -> Unit,
    onClose: () -> Unit,
) {
    Column(Modifier.fillMaxSize()) {
        TopRow(
            start = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.meth_back)) }
                    Text(stringResource(R.string.meth_mix_adjust), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground)
                }
            },
            end = { IconButton(onClick = onClose) { Icon(Icons.Rounded.Close, stringResource(R.string.meth_back)) } },
        )
        Column(Modifier.padding(horizontal = 20.dp)) {
            Heading(R.string.meth_mix_variety)
            // One pill track with a sliding white thumb, as a segmented switch.
            Row(
                Modifier.fillMaxWidth().height(48.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant),
            ) {
                listOf(
                    CustomMix.Variety.LOW to R.string.meth_mix_low,
                    CustomMix.Variety.MEDIUM to R.string.meth_mix_medium,
                    CustomMix.Variety.HIGH to R.string.meth_mix_high,
                ).forEach { (value, label) ->
                    val on = settings.variety == value
                    val fill by animateColorAsState(if (on) MaterialTheme.colorScheme.onBackground else Color.Transparent, label = "variety")
                    Box(
                        Modifier.weight(1f).fillMaxSize().clip(CircleShape).background(fill).clickable { onChange(settings.copy(variety = value)) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            stringResource(label),
                            fontWeight = FontWeight.SemiBold,
                            color = if (on) MaterialTheme.colorScheme.background else MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
            Heading(R.string.meth_mix_discovery)
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp), modifier = Modifier.fillMaxWidth()) {
                listOf(
                    CustomMix.Discovery.FAMILIAR to R.string.meth_mix_familiar,
                    CustomMix.Discovery.BLEND to R.string.meth_mix_blend,
                    CustomMix.Discovery.DISCOVER to R.string.meth_mix_discover,
                ).forEachIndexed { i, (value, label) ->
                    val on = settings.discovery == value
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.weight(1f).clickable { onChange(settings.copy(discovery = value)) },
                    ) {
                        DiscoveryDisc(i, on)
                        Spacer(Modifier.height(10.dp))
                        Text(
                            stringResource(label),
                            fontWeight = if (on) FontWeight.Bold else FontWeight.Normal,
                            color = if (on) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            Heading(R.string.meth_mix_filters)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                CustomMix.Filter.entries.forEach { filter ->
                    val on = filter in settings.filters
                    KilexChip(
                        text = stringResource(FILTER_LABELS.getValue(filter)),
                        selected = on,
                        onClick = { onChange(settings.copy(filters = if (on) settings.filters - filter else settings.filters + filter)) },
                    )
                }
            }
        }
    }
}

@Composable
private fun Heading(text: Int) {
    Text(
        stringResource(text),
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 26.dp, bottom = 12.dp),
    )
}

/** Familiar, Blend, Discover: rings drawn closer, mixed, or opened out, lit in the app's colour when chosen. */
@Composable
private fun DiscoveryDisc(kind: Int, on: Boolean) {
    val accent = MaterialTheme.colorScheme.primary
    val ink = if (on) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
    Box(
        Modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .clip(CircleShape)
            .background(if (on) Brush.linearGradient(listOf(accent, accent.copy(alpha = 0.55f))) else SolidColor(Color.Transparent))
            .border(1.dp, if (on) Color.Transparent else MaterialTheme.colorScheme.outline, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        androidx.compose.foundation.Canvas(Modifier.fillMaxSize(0.6f)) {
            val c = center
            val stroke = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.4.dp.toPx())
            for (r in 1..5) {
                val radius = size.minDimension / 2f * r / 5f
                when (kind) {
                    // Familiar: whole rings, close together.
                    0 -> drawCircle(ink, radius * 0.8f, c, style = stroke)
                    // Blend: half rings turning into one another.
                    1 -> drawArc(ink, -90f + r * 25f, 200f, false, androidx.compose.ui.geometry.Offset(c.x - radius, c.y - radius), androidx.compose.ui.geometry.Size(radius * 2, radius * 2), style = stroke)
                    // Discover: rings broken open, reaching out.
                    else -> drawArc(ink, r * 40f, 270f, false, androidx.compose.ui.geometry.Offset(c.x - radius, c.y - radius), androidx.compose.ui.geometry.Size(radius * 2, radius * 2), style = stroke)
                }
            }
        }
    }
}

@Composable
private fun ResultPage(
    title: String,
    picks: List<CustomMix.Seed>,
    songs: List<Song>?,
    kind: String?,
    onBack: () -> Unit,
    onPlay: (Int) -> Unit,
    onSave: () -> Unit,
) {
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
        item {
            TopRow(
                start = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.meth_back)) } },
                end = {},
            )
            // The picks, overlapped large, over a soft wash of the app's colour.
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(180.dp)
                    .background(Brush.verticalGradient(listOf(MaterialTheme.colorScheme.primary.copy(alpha = 0.35f), Color.Transparent))),
                contentAlignment = Alignment.Center,
            ) {
                Row {
                    picks.take(MAX_STACK).forEachIndexed { i, seed ->
                        SeedArt(seed, Modifier.offset(x = (-28 * i).dp).size(130.dp).graphicsLayer { shadowElevation = 12f })
                    }
                }
            }
            Text(
                title,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 12.dp),
            )
            // METH: whether Save makes YouTube Music's own mix or our daily-refreshed playlist, and why.
            kind?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.bodySmall,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.fillMaxWidth().padding(start = 32.dp, end = 32.dp, bottom = 14.dp),
                )
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
                modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
            ) {
                ResultButton(Icons.Rounded.LibraryAdd, stringResource(R.string.meth_mix_save), primary = false, enabled = songs != null, onClick = onSave)
                ResultButton(Icons.Rounded.PlayArrow, stringResource(R.string.meth_mix_play), primary = true, enabled = songs != null) { onPlay(0) }
            }
        }
        if (songs == null) {
            item {
                Column(Modifier.fillMaxWidth().padding(top = 40.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator()
                    Spacer(Modifier.height(12.dp))
                    Text(stringResource(R.string.meth_mix_making), color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        } else {
            // METH: the place too, so a song in the mix twice can't share a key (a crash).
            itemsIndexed(songs, key = { i, s -> "${s.videoId}#$i" }) { i, song ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth().clickable { onPlay(i) }.padding(horizontal = 20.dp, vertical = 8.dp),
                ) {
                    AsyncImage(song.thumbnailUrl, null, contentScale = ContentScale.Crop, modifier = Modifier.size(52.dp).clip(RoundedCornerShape(6.dp)))
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(song.title, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onBackground, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(song.artist, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

@Composable
private fun ResultButton(icon: ImageVector, label: String, primary: Boolean, enabled: Boolean, onClick: () -> Unit) {
    val fill = if (primary) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant
    val ink = if (primary) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(CircleShape)
            .background(fill.copy(alpha = if (enabled) 1f else 0.4f))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 22.dp, vertical = 12.dp),
    ) {
        Icon(icon, null, tint = ink, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(8.dp))
        Text(label, color = ink, fontWeight = FontWeight.Bold)
    }
}

private val FILTER_LABELS = mapOf(
    CustomMix.Filter.POPULAR to R.string.meth_mix_f_popular,
    CustomMix.Filter.DEEP_CUTS to R.string.meth_mix_f_deep,
    CustomMix.Filter.NEW_RELEASES to R.string.meth_mix_f_new,
    CustomMix.Filter.PUMP_UP to R.string.meth_mix_f_pump,
    CustomMix.Filter.CHILL to R.string.meth_mix_f_chill,
    CustomMix.Filter.UPBEAT to R.string.meth_mix_f_upbeat,
    CustomMix.Filter.DOWNBEAT to R.string.meth_mix_f_downbeat,
    CustomMix.Filter.FOCUS to R.string.meth_mix_f_focus,
)

private val GENRE_COLORS = listOf(
    Color(0xFFE94BA4), Color(0xFF3EC6E0), Color(0xFF8B5CF6), Color(0xFFF59E0B),
    Color(0xFF10B981), Color(0xFFEF4444), Color(0xFF6366F1), Color(0xFF14B8A6),
)

private const val MAX_PICKS = 30
private const val MAX_STACK = 5
private const val SEARCH_DEBOUNCE_MS = 350L
private const val PICTURE_PARALLEL = 4

/** METH: fewer songs than this from YouTube means it could not make the mix; ours is made instead. */
private const val YOUTUBE_MIX_MIN_SONGS = 10
