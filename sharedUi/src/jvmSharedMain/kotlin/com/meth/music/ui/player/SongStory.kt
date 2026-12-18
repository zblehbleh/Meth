package com.meth.music.ui.player

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.meth.music.data.SongCredit
import com.meth.music.data.SongInfo
import com.meth.music.data.compactCount
import com.meth.music.data.genius.GeniusMeaning
import com.meth.music.data.model.CARD_ART_PX
import com.meth.music.data.model.HomeShelf
import com.meth.music.data.model.RelatedArtist
import com.meth.music.data.model.RelatedPage
import com.meth.music.data.model.ShelfItem
import com.meth.music.data.model.ShelfLayout
import com.meth.music.data.model.Song
import com.meth.music.data.model.UiState
import com.meth.music.data.model.artworkAt
import com.meth.music.sharedui.resources.*
import com.meth.music.ui.components.PAGE_GUTTER
import com.meth.music.ui.components.ShelfRow
import com.meth.music.ui.components.trackColumnWidth
import com.meth.music.ui.screens.CompactTrackRow
import com.meth.music.ui.screens.RoundShelf
import com.meth.music.ui.screens.Shelf
import com.meth.music.ui.screens.SoftArtwork
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Kilex Music: everything around the song playing, in one place — its story.
 *
 * Opened from the title. What the song is about and its lines explained (Genius), the songs,
 * playlists and artists YouTube Music relates to it, the people who made it, and the artist's
 * own story. Drawn over the song's own artwork, blurred, so it is still the song's page.
 */
data class SongStory(
    val videoId: String,
    val related: UiState<RelatedPage> = UiState.Loading,
    val info: SongInfo? = null,
    /** null while Genius is being asked, or when it's off. */
    val meaning: GeniusMeaning.Meaning? = null,
    val meaningLoading: Boolean = false,
    /** METH: how many times it was played on the extension's service ([serviceName]: "Spotify"); null when unknown. */
    val servicePlays: Long? = null,
    val serviceName: String? = null,
)

/** What the sheet's taps ask of the app. */
class SongStoryActions(
    val onClose: () -> Unit,
    val onPlay: (ShelfItem, String) -> Unit,
    val onOpen: (ShelfItem) -> Unit,
    /** A song's menu (⋮, or holding it): opened over the player. */
    val onSongMenu: (ShelfItem) -> Unit,
    val onStartRadio: () -> Unit,
    val onOpenAlbum: (() -> Unit)?,
    val onOpenArtist: (String, String) -> Unit,
    val onOpenNote: (GeniusMeaning.Note) -> Unit,
    val onOpenUrl: (String) -> Unit,
    val onRetry: () -> Unit,
    val onGenius: (Boolean) -> Unit,
)

// ---- The sheet's look: one glass, one ink, one rhythm ----

private val Ink = Color.White
private val InkSoft = Color.White.copy(alpha = 0.66f)
private val InkFaint = Color.White.copy(alpha = 0.42f)
// Dark glass, not white: white text has to read over bright artwork as well as dark.
private val GlassTop = Color(0xFF2C2C31).copy(alpha = 0.72f)
private val GlassBottom = Color(0xFF17171A).copy(alpha = 0.72f)
private val GlassEdge = Color.White.copy(alpha = 0.12f)
private val Glass = Brush.verticalGradient(listOf(GlassTop, GlassBottom))
private val CardShape = RoundedCornerShape(26.dp)
private val GeniusYellow = Color(0xFFFFFF64)

/** Room between one part of the story and the next. */
private val SECTION_GAP = 30.dp
/** Inside a card. */
private val CARD_PAD = 20.dp
/** Songs to a column; the columns scroll sideways, as Home's Recents do. */
private const val SONGS_PER_COLUMN = 4

/**
 * The sheet itself, over the player while [open]: halfway up at first, so the player still shows;
 * pull it or scroll it up for the whole screen, down to close — see [PlayerSheet].
 */
@Composable
fun SongStorySheet(
    open: Boolean,
    song: Song,
    story: SongStory?,
    geniusOn: Boolean,
    actions: SongStoryActions,
) {
    PlayerSheet(
        open = open,
        onClose = actions.onClose,
        expandable = true,
        modifier = Modifier
            .clip(RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp))
            .background(Color(0xFF0D0D0F)),
    ) { parts ->
        Box(Modifier.fillMaxSize()) {
            StoryBackdrop(song)
            // Over the artwork the sheet reads as the player does: white on dark, whatever the theme.
            MaterialTheme(colorScheme = storyColors(MaterialTheme.colorScheme)) {
                Column(Modifier.fillMaxSize()) {
                    StoryTopBar(onClose = actions.onClose, modifier = parts.statusInset.then(parts.handle))
                    // On a tablet or a phone on its side the story keeps a phone's reading width,
                    // centred, rather than stretching every card across the screen.
                    Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.TopCenter) {
                        Box(Modifier.widthIn(max = STORY_MAX_WIDTH)) { StoryBody(song, story, geniusOn, actions) }
                    }
                }
            }
        }
    }
}

private val STORY_MAX_WIDTH = 640.dp

@Composable
private fun storyColors(base: androidx.compose.material3.ColorScheme) = base.copy(
    background = Color.Transparent,
    surface = Color.Transparent,
    onBackground = Ink,
    onSurface = Ink,
    onSurfaceVariant = InkSoft,
    surfaceVariant = GlassTop,
    primary = Ink,
    onPrimary = Color.Black,
    outlineVariant = GlassEdge,
)

/** The song's artwork, softened and dimmed, filling the sheet. */
@Composable
private fun StoryBackdrop(song: Song) {
    Box(Modifier.fillMaxSize()) {
        // Blurred once as it loads, not by a blur effect redone every frame the list scrolls.
        SoftArtwork(song.thumbnailUrl.artworkAt(CARD_ART_PX), Modifier.fillMaxSize())
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to Color.Black.copy(alpha = 0.38f),
                        0.35f to Color.Black.copy(alpha = 0.58f),
                        1f to Color.Black.copy(alpha = 0.88f),
                    ),
                ),
        )
    }
}

@Composable
private fun StoryTopBar(onClose: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.padding(top = 8.dp).width(40.dp).height(4.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.32f)))
        Box(Modifier.fillMaxWidth().height(52.dp)) {
            IconButton(onClick = onClose, modifier = Modifier.align(Alignment.CenterStart).padding(start = 6.dp)) {
                Icon(Icons.Rounded.KeyboardArrowDown, stringResource(Res.string.story_close), tint = Ink, modifier = Modifier.size(30.dp))
            }
            Text(
                stringResource(Res.string.story_title).uppercase(),
                style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 2.4.sp),
                fontWeight = FontWeight.SemiBold,
                color = InkSoft,
                modifier = Modifier.align(Alignment.Center),
            )
        }
    }
}

@Composable
private fun StoryBody(song: Song, story: SongStory?, geniusOn: Boolean, actions: SongStoryActions) {
    val list = rememberLazyListState()
    val related = story?.related
    val page = (related as? UiState.Success)?.data
    val meaning = story?.meaning
    LazyColumn(
        state = list,
        contentPadding = PaddingValues(top = 6.dp, bottom = 40.dp),
        modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.navigationBars),
    ) {
        item(key = "hero") { StoryHero(song, story?.info, actions, story) }
        if (geniusOn) {
            if (meaning?.about != null) item(key = "about-song") { AboutSongCard(meaning, actions) }
            if (!meaning?.notes.isNullOrEmpty()) item(key = "lines") { LinesPager(meaning!!.notes, actions) }
            if (story?.meaningLoading == true) item(key = "meaning-loading") { GlassSkeleton(height = 170.dp) }
        }
        when (related) {
            null, UiState.Loading -> items(3) { GlassSkeleton(height = 130.dp) }
            is UiState.Error -> item(key = "failed") { StoryMessage(stringResource(Res.string.story_failed), actions.onRetry) }
            is UiState.Success -> if (related.data.isEmpty) {
                item(key = "nothing") { StoryMessage(stringResource(Res.string.story_nothing), null) }
            } else {
                related.data.shelves.forEachIndexed { index, shelf ->
                    item(key = "shelf-$index-${shelf.title}") { StoryShelf(shelf, actions) }
                }
            }
        }
        story?.info?.credits?.takeIf { it.isNotEmpty() }?.let { credits ->
            item(key = "credits") { CreditsCard(credits) }
        }
        val artist = page?.artist
        if (artist != null && (artist.about != null || artist.thumbnailUrl != null)) {
            item(key = "artist") { AboutArtistCard(artist, song, actions) }
        }
        item(key = "genius-switch") { GeniusSwitch(geniusOn, actions.onGenius) }
    }
}

// ---- Hero: the song, its numbers and what to do next ----

@Composable
private fun StoryHero(song: Song, info: SongInfo?, actions: SongStoryActions, story: SongStory? = null) {
    Column(Modifier.padding(horizontal = PAGE_GUTTER).padding(top = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AsyncImage(
                model = song.thumbnailUrl.artworkAt(CARD_ART_PX),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(116.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .border(1.dp, GlassEdge, RoundedCornerShape(18.dp))
                    .background(GlassTop),
            )
            Spacer(Modifier.width(18.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    song.title,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = Ink,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(4.dp))
                Text(song.artist, style = MaterialTheme.typography.titleSmall, color = InkSoft, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val line = listOfNotNull((info?.album ?: song.albumName)?.takeIf { it.isNotBlank() }, info?.releaseYear).joinToString(" · ")
                if (line.isNotBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(line, style = MaterialTheme.typography.bodySmall, color = InkFaint, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        // METH: the service's play count leads, short as YouTube's views ("45M plays on Spotify").
        val plays = story?.servicePlays
        val service = story?.serviceName
        val stats = listOfNotNull(
            plays?.takeIf { service != null }?.let { stringResource(Res.string.story_plays_on_service, compactCount(it.toString()), service!!) },
            info?.views?.let { stringResource(if (plays != null) Res.string.story_youtube_views else Res.string.story_plays, compactCount(it)) },
            info?.likes?.let { stringResource(Res.string.story_likes, compactCount(it)) },
        )
        if (stats.isNotEmpty()) {
            Spacer(Modifier.height(16.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                stats.forEach { StatPill(it) }
                if (plays != null && plays >= 1_000_000_000L) BillionsPill()
            }
        }
        Spacer(Modifier.height(18.dp))
        // Wrapped, not a sideways scroll: one less thing for a vertical swipe to catch on.
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            ActionPill(Icons.Rounded.Sensors, stringResource(Res.string.story_start_radio), filled = true, onClick = actions.onStartRadio)
            actions.onOpenAlbum?.let { ActionPill(Icons.Rounded.Album, stringResource(Res.string.story_album), onClick = it) }
            song.artistId?.let { id -> ActionPill(Icons.Rounded.Person, stringResource(Res.string.story_artist)) { actions.onOpenArtist(id, song.artist) } }
        }
    }
}

/** METH: the Billions Club mark, a gold chip beside the counts once a song passes a billion plays. */
@Composable
private fun BillionsPill() {
    Text(
        stringResource(Res.string.story_billions_club),
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.SemiBold,
        color = Color(0xFF2A1F00),
        modifier = Modifier
            .clip(CircleShape)
            .background(Brush.horizontalGradient(listOf(Color(0xFFFFE08A), Color(0xFFFFC94D))))
            .padding(horizontal = 12.dp, vertical = 6.dp),
    )
}

@Composable
private fun StatPill(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.SemiBold,
        color = Ink,
        modifier = Modifier
            .clip(CircleShape)
            .background(Glass)
            .border(1.dp, GlassEdge, CircleShape)
            .padding(horizontal = 12.dp, vertical = 6.dp),
    )
}

@Composable
private fun ActionPill(icon: ImageVector, label: String, filled: Boolean = false, onClick: () -> Unit) {
    val ink = if (filled) Color.Black else Ink
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(CircleShape)
            .then(if (filled) Modifier.background(Ink) else Modifier.background(Glass).border(1.dp, GlassEdge, CircleShape))
            .clickable(onClick = onClick)
            .height(44.dp)
            .padding(start = 14.dp, end = 18.dp),
    ) {
        Icon(icon, null, tint = ink, modifier = Modifier.size(19.dp))
        Spacer(Modifier.width(8.dp))
        Text(label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, color = ink, maxLines = 1)
    }
}

// ---- Genius: the story of the song, and its lines ----

/** A large typeset opening quote, faint — the card is somebody telling you something. */
@Composable
private fun BigQuote(modifier: Modifier = Modifier, alpha: Float = 0.22f) {
    Text(
        "“",
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.Bold,
        fontSize = 96.sp,
        lineHeight = 96.sp,
        color = Color.White.copy(alpha = alpha),
        modifier = modifier,
    )
}

@Composable
private fun AboutSongCard(meaning: GeniusMeaning.Meaning, actions: SongStoryActions) {
    var expanded by remember(meaning.url) { mutableStateOf(false) }
    StoryCard(Modifier.padding(top = SECTION_GAP)) {
        Box(Modifier.fillMaxWidth()) {
            BigQuote(Modifier.align(Alignment.TopEnd).offset(x = 6.dp, y = (-14).dp))
            Column {
                CardLabel(stringResource(Res.string.story_about_song))
                Spacer(Modifier.height(12.dp))
                Text(
                    meaning.about.orEmpty(),
                    style = MaterialTheme.typography.bodyLarge.copy(lineHeight = 25.sp),
                    color = Ink,
                    maxLines = if (expanded) Int.MAX_VALUE else 6,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.animateContentSize(),
                )
                Spacer(Modifier.height(16.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextLink(stringResource(if (expanded) Res.string.story_read_less else Res.string.story_read_more)) { expanded = !expanded }
                    Spacer(Modifier.weight(1f))
                    GeniusTag { if (meaning.url.isNotBlank()) actions.onOpenUrl(meaning.url) }
                }
            }
        }
    }
}

/** Each explained line as a card you swipe through, lyric first, the way the song goes. */
@Composable
private fun LinesPager(notes: List<GeniusMeaning.Note>, actions: SongStoryActions) {
    Column(Modifier.padding(top = SECTION_GAP)) {
        StoryHeader(stringResource(Res.string.story_lines), stringResource(Res.string.story_lines_hint))
        // The same snapping shelf as every other row here, so every sideways swipe feels alike.
        ShelfRow(contentPadding = PaddingValues(horizontal = PAGE_GUTTER), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
          itemsIndexed(notes) { index, note ->
            Column(
                Modifier
                    .width(LINE_CARD_WIDTH)
                    .height(250.dp)
                    .clip(CardShape)
                    .background(Glass)
                    .border(1.dp, GlassEdge, CardShape)
                    .clickable { actions.onOpenNote(note) }
                    .padding(CARD_PAD),
            ) {
                Text(
                    "“${note.fragment.replace('\n', ' ').trim()}”",
                    style = MaterialTheme.typography.titleMedium.copy(lineHeight = 24.sp),
                    fontFamily = FontFamily.Serif,
                    fontStyle = FontStyle.Italic,
                    fontWeight = FontWeight.SemiBold,
                    color = Ink,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(12.dp))
                Box(Modifier.width(28.dp).height(2.dp).clip(CircleShape).background(GeniusYellow))
                Spacer(Modifier.height(12.dp))
                Text(
                    note.explanation,
                    style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 21.sp),
                    color = InkSoft,
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("${index + 1} / ${notes.size}", style = MaterialTheme.typography.labelSmall, color = InkFaint, modifier = Modifier.weight(1f))
                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = InkSoft, modifier = Modifier.size(20.dp))
                }
            }
          }
        }
    }
}

/** An explained line's card: most of a phone's width, the next one peeking in. */
private val LINE_CARD_WIDTH = 290.dp

// ---- Related ----

@Composable
private fun StoryShelf(shelf: HomeShelf, actions: SongStoryActions) {
    val open: (ShelfItem) -> Unit = { item -> if (item.videoId != null) actions.onPlay(item, shelf.title) else actions.onOpen(item) }
    // Only songs have a menu here; holding an album or playlist does nothing rather than
    // opening a menu behind the player.
    val hold: (ShelfItem) -> Unit = { item -> if (item.videoId != null) actions.onSongMenu(item) }
    // YouTube heads the artist's own row with their name over "MORE FROM": said the right way round.
    val titled = if (shelf.subtitle.equals("more from", ignoreCase = true)) {
        shelf.copy(title = stringResource(Res.string.story_more_from, shelf.title), subtitle = "")
    } else {
        shelf
    }
    Column(Modifier.padding(top = SECTION_GAP)) {
        when (titled.layout) {
            ShelfLayout.LIST -> SongColumns(titled, open, hold)
            ShelfLayout.ROUND -> RoundShelf(titled, open, null)
            else -> Shelf(shelf = titled, onItemClick = open, onItemLongPress = hold, currentSong = null, isPlaying = false)
        }
    }
}

/**
 * Songs four to a column, the columns side by side and swiped sideways — the whole list is
 * there without the page growing long. Each song's ⋮ holds play next, add to playlist and the rest.
 */
@Composable
private fun SongColumns(shelf: HomeShelf, open: (ShelfItem) -> Unit, menu: (ShelfItem) -> Unit) {
    StoryHeader(shelf.title, shelf.subtitle)
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val columnWidth = trackColumnWidth(maxWidth)
        ShelfRow(
            contentPadding = PaddingValues(horizontal = PAGE_GUTTER),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            items(shelf.items.chunked(SONGS_PER_COLUMN)) { column ->
                Column(Modifier.width(columnWidth), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    column.forEach { item ->
                        CompactTrackRow(
                            title = item.title,
                            subtitle = item.subtitle,
                            thumbnailUrl = item.thumbnailUrl,
                            onClick = { open(item) },
                            onLongPress = { menu(item) },
                            isVideo = item.isVideo,
                        )
                    }
                }
            }
        }
    }
}

// ---- Credits: the people behind the song, like a film's cast ----

/** One person, and everything they did on the song. */
private data class CreditPerson(val name: String, val roles: List<String>)

/**
 * The credit lines turned round: one row per person with all their roles, as a cast list is —
 * "Harmonize · Performer, Writer" rather than the same name under three headings. A line that
 * only names where the credits came from goes to the foot of the card.
 */
private fun creditPeople(credits: List<SongCredit>): Pair<List<CreditPerson>, String?> {
    val source = credits.firstOrNull { it.role.contains("provided by", true) || it.role.contains("source", true) }
    val people = LinkedHashMap<String, MutableList<String>>()
    credits.filter { it !== source }.forEach { credit ->
        val role = credit.role.trim().removeSuffix(" by").removeSuffix(" By").trim().replaceFirstChar { it.uppercase() }
        credit.names.flatMap { it.split(",") }.map { it.trim() }.filter { it.isNotBlank() }.forEach { name ->
            val roles = people.getOrPut(name) { mutableListOf() }
            if (role !in roles) roles += role
        }
    }
    return people.map { (name, roles) -> CreditPerson(name, roles) } to source?.text
}

/** A colour for a name that's always the same for that name: each person keeps their own. */
private val MonogramPalettes = listOf(
    listOf(Color(0xFFFF7A59), Color(0xFFFF3D77)),
    listOf(Color(0xFF7F7FD5), Color(0xFF86A8E7)),
    listOf(Color(0xFF00C9A7), Color(0xFF2E86DE)),
    listOf(Color(0xFFF7B733), Color(0xFFFC4A1A)),
    listOf(Color(0xFFB06AB3), Color(0xFF4568DC)),
    listOf(Color(0xFF43E97B), Color(0xFF38B2F9)),
)

@Composable
private fun CreditsCard(credits: List<SongCredit>) {
    val (people, source) = remember(credits) { creditPeople(credits) }
    if (people.isEmpty()) return
    var all by remember(credits) { mutableStateOf(false) }
    StoryCard(Modifier.padding(top = SECTION_GAP)) {
        CardLabel(stringResource(Res.string.story_credits))
        Spacer(Modifier.height(4.dp))
        Text(stringResource(Res.string.story_credits_people), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = Ink)
        Spacer(Modifier.height(16.dp))
        Column(Modifier.animateContentSize(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            people.take(if (all) people.size else 5).forEach { person -> CreditRow(person) }
        }
        if (people.size > 5) {
            Spacer(Modifier.height(16.dp))
            GhostButton(stringResource(if (all) Res.string.story_show_fewer else Res.string.story_show_all)) { all = !all }
        }
        source?.let {
            Spacer(Modifier.height(16.dp))
            Box(Modifier.fillMaxWidth().height(1.dp).background(GlassEdge))
            Spacer(Modifier.height(12.dp))
            Text(stringResource(Res.string.story_credits_source, it), style = MaterialTheme.typography.labelSmall, color = InkFaint)
        }
    }
}

@Composable
private fun CreditRow(person: CreditPerson) {
    val palette = MonogramPalettes[abs(person.name.hashCode() % MonogramPalettes.size)]
    val initials = person.name.split(" ").filter { it.isNotBlank() }.take(2).joinToString("") { it.first().uppercase() }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(46.dp).clip(CircleShape).background(Brush.linearGradient(palette)),
        ) {
            Text(initials, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = Color.White)
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(person.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = Ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(5.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                person.roles.forEach { role ->
                    Text(
                        role,
                        style = MaterialTheme.typography.labelSmall,
                        color = InkSoft,
                        modifier = Modifier.clip(CircleShape).background(Color.White.copy(alpha = 0.08f)).padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
            }
        }
    }
}

// ---- The artist ----

@Composable
private fun AboutArtistCard(artist: RelatedArtist, song: Song, actions: SongStoryActions) {
    var expanded by remember(artist.name) { mutableStateOf(false) }
    val name = artist.name.ifBlank { song.artist }
    Column(
        Modifier
            .padding(start = PAGE_GUTTER, end = PAGE_GUTTER, top = SECTION_GAP)
            .clip(CardShape)
            .background(Glass)
            .border(1.dp, GlassEdge, CardShape),
    ) {
        // The artist's picture across the top — cropped toward the face — their name over its foot.
        Box(Modifier.fillMaxWidth().aspectRatio(1.15f)) {
            AsyncImage(
                model = artist.thumbnailUrl.artworkAt(1080),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                alignment = BiasAlignment(0f, -0.55f),
                modifier = Modifier.fillMaxSize(),
            )
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.45f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.85f))))
            Column(Modifier.align(Alignment.BottomStart).padding(CARD_PAD)) {
                CardLabel(stringResource(Res.string.story_about_artist))
                Spacer(Modifier.height(2.dp))
                Text(name, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = Ink)
            }
        }
        Column(Modifier.padding(CARD_PAD)) {
            artist.about?.let { about ->
                Text(
                    about,
                    style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 22.sp),
                    color = InkSoft,
                    maxLines = if (expanded) Int.MAX_VALUE else 5,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.animateContentSize(),
                )
                Spacer(Modifier.height(10.dp))
                TextLink(stringResource(if (expanded) Res.string.story_read_less else Res.string.story_read_more)) { expanded = !expanded }
            }
            artist.browseId?.let { id ->
                Spacer(Modifier.height(14.dp))
                ActionPill(Icons.Rounded.Person, stringResource(Res.string.story_open_artist), filled = true) { actions.onOpenArtist(id, name) }
            }
        }
    }
}

@Composable
private fun GeniusSwitch(on: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .padding(start = PAGE_GUTTER, end = PAGE_GUTTER, top = SECTION_GAP)
            .clip(CardShape)
            .background(Glass)
            .border(1.dp, GlassEdge, CardShape)
            .clickable { onChange(!on) }
            .padding(horizontal = CARD_PAD, vertical = 16.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(stringResource(Res.string.story_genius), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = Ink)
            Spacer(Modifier.height(2.dp))
            Text(stringResource(Res.string.story_genius_sub), style = MaterialTheme.typography.bodySmall, color = InkSoft)
        }
        Spacer(Modifier.width(14.dp))
        Switch(
            checked = on,
            onCheckedChange = onChange,
            colors = SwitchDefaults.colors(
                checkedTrackColor = Ink,
                checkedThumbColor = Color.Black,
                uncheckedTrackColor = Color.White.copy(alpha = 0.12f),
                uncheckedThumbColor = InkSoft,
                uncheckedBorderColor = GlassEdge,
            ),
        )
    }
}

// ---- The note on one line ----

/**
 * One explained line, opened: a sheet as tall as what it says, over the lyrics, so the song and
 * its words stay in sight. The song, the line marked in Genius's yellow, what it means (its links
 * tap through), and the way to the whole note. Swipe it down, tap above it, or go back to close.
 */
@Composable
fun LyricNoteCard(
    note: GeniusMeaning.Note?,
    title: String,
    artist: String,
    onDismiss: () -> Unit,
    onOpenUrl: (String) -> Unit,
) {
    // Kept while it slides away, so the sheet doesn't empty before it's gone.
    var shown by remember { mutableStateOf(note) }
    if (note != null && note != shown) shown = note
    PlayerSheet(
        open = note != null,
        onClose = onDismiss,
        expandable = false,
        modifier = Modifier
            // METH: floats like every sheet, in the menus' colour.
            .navigationBarsPadding()
            .padding(start = 8.dp, end = 8.dp, bottom = 8.dp)
            .clip(RoundedCornerShape(34.dp))
            .background(com.meth.music.ui.components.MethSheetDark.sheet),
    ) { parts ->
        val current = shown ?: return@PlayerSheet
        Column(
            parts.handle
                .fillMaxWidth()
                .padding(top = 10.dp, bottom = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(Modifier.width(40.dp).height(4.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.3f)))
        }
        Column(
            Modifier
                .weight(1f, fill = false)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(top = 14.dp),
        ) {
            Text(
                listOf(title, artist).filter { it.isNotBlank() }.joinToString(" · ").uppercase(),
                style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 1.2.sp),
                color = InkSoft,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(14.dp))
            Row(Modifier.height(IntrinsicSize.Min)) {
                Box(Modifier.width(4.dp).fillMaxHeight().clip(CircleShape).background(GeniusYellow))
                Spacer(Modifier.width(14.dp))
                Text(
                    current.fragment,
                    style = MaterialTheme.typography.titleLarge.copy(lineHeight = 30.sp),
                    fontWeight = FontWeight.Bold,
                    color = Ink,
                )
            }
            Spacer(Modifier.height(18.dp))
            Text(
                linkified(current.explanation),
                style = MaterialTheme.typography.bodyLarge.copy(lineHeight = 27.sp),
                color = Color.White.copy(alpha = 0.88f),
            )
            Spacer(Modifier.height(20.dp))
        }
        Box(Modifier.padding(horizontal = 24.dp).fillMaxWidth().height(1.dp).background(GlassEdge))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = 24.dp, vertical = 14.dp),
        ) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(Res.string.story_genius_annotation), style = MaterialTheme.typography.labelMedium, color = InkSoft)
                if (current.votes > 0) {
                    Text(stringResource(Res.string.story_note_upvotes, current.votes), style = MaterialTheme.typography.labelSmall, color = InkFaint)
                }
            }
            if (current.url.isNotBlank()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.08f))
                        .clickable { onOpenUrl(current.url) }
                        .padding(horizontal = 16.dp, vertical = 11.dp),
                ) {
                    Icon(Icons.AutoMirrored.Rounded.OpenInNew, null, tint = GeniusYellow, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(Res.string.story_read_on_genius), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = GeniusYellow)
                }
            }
        }
    }
}

/** The note's text with its web addresses made into links (tapped, they open in the browser). */
@Composable
private fun linkified(text: String): androidx.compose.ui.text.AnnotatedString = remember(text) {
    androidx.compose.ui.text.buildAnnotatedString {
        var last = 0
        URL_PATTERN.findAll(text).forEach { m ->
            append(text.substring(last, m.range.first))
            val url = m.value.trimEnd('.', ',', ')', ';', ':')
            withLink(
                androidx.compose.ui.text.LinkAnnotation.Url(
                    url,
                    androidx.compose.ui.text.TextLinkStyles(
                        androidx.compose.ui.text.SpanStyle(
                            color = GeniusYellow,
                            textDecoration = androidx.compose.ui.text.style.TextDecoration.Underline,
                        ),
                    ),
                ),
            ) { append(url) }
            last = m.range.first + url.length
        }
        append(text.substring(last))
    }
}

private val URL_PATTERN = Regex("""https?://\S+""")

// ---- Small parts ----

/** A glass card; [content] is laid out top to bottom. */
@Composable
private fun StoryCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier
            .padding(horizontal = PAGE_GUTTER)
            .fillMaxWidth()
            .clip(CardShape)
            .background(Glass)
            .border(1.dp, GlassEdge, CardShape)
            .padding(CARD_PAD),
        content = content,
    )
}

/** A section's heading, on the page's gutter. */
@Composable
private fun StoryHeader(title: String, subtitle: String = "") {
    Column(Modifier.padding(start = PAGE_GUTTER, end = PAGE_GUTTER, bottom = 12.dp)) {
        Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = Ink)
        if (subtitle.isNotBlank()) {
            Spacer(Modifier.height(2.dp))
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = InkSoft)
        }
    }
}

@Composable
private fun CardLabel(text: String) {
    Text(
        text.uppercase(),
        style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.8.sp),
        fontWeight = FontWeight.SemiBold,
        color = InkSoft,
    )
}

@Composable
private fun TextLink(text: String, onClick: () -> Unit) {
    Text(
        text,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.SemiBold,
        color = Ink,
        modifier = Modifier.clip(CircleShape).clickable(onClick = onClick).padding(vertical = 6.dp, horizontal = 2.dp),
    )
}

/** A full-width quiet button: Show all, Show fewer. */
@Composable
private fun GhostButton(text: String, onClick: () -> Unit) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxWidth()
            .height(42.dp)
            .clip(CircleShape)
            .border(1.dp, GlassEdge, CircleShape)
            .clickable(onClick = onClick),
    ) {
        Text(text, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, color = Ink)
    }
}

/** "From Genius": who wrote what's above, and the way to their page. */
@Composable
private fun GeniusTag(onClick: () -> Unit) {
    Text(
        stringResource(Res.string.story_from_genius),
        style = MaterialTheme.typography.labelSmall,
        color = Color.Black,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.clip(CircleShape).background(GeniusYellow).clickable(onClick = onClick).padding(horizontal = 10.dp, vertical = 5.dp),
    )
}

@Composable
private fun GlassSkeleton(height: Dp) {
    Box(
        Modifier
            .padding(start = PAGE_GUTTER, end = PAGE_GUTTER, top = SECTION_GAP)
            .fillMaxWidth()
            .height(height)
            .clip(CardShape)
            .background(Glass),
    )
}

@Composable
private fun StoryMessage(text: String, onRetry: (() -> Unit)?) {
    Column(
        Modifier.fillMaxWidth().padding(horizontal = PAGE_GUTTER, vertical = SECTION_GAP),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(text, style = MaterialTheme.typography.bodyMedium, color = InkSoft)
        onRetry?.let {
            Spacer(Modifier.height(12.dp))
            GhostButton(stringResource(Res.string.story_retry), it)
        }
    }
}

/**
 * The arrow after the player's title: the song has a story behind it. When Genius has this
 * song's meaning, a small light breathes beside it, so a song worth reading about says so.
 */
@Composable
internal fun StoryArrow(glow: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 2.dp)) {
        Icon(
            Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = stringResource(Res.string.story_open),
            tint = Color.White.copy(alpha = 0.8f),
            modifier = Modifier.size(24.dp),
        )
        if (glow) {
            val pulse = rememberInfiniteTransition(label = "story-glow")
            val alpha by pulse.animateFloat(
                initialValue = 0.35f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(tween(1400), RepeatMode.Reverse),
                label = "story-glow-alpha",
            )
            Box(Modifier.size(6.dp).graphicsLayer { this.alpha = alpha }.clip(CircleShape).background(GeniusYellow))
        }
    }
}
