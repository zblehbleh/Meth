package com.meth.music.ui.screens

import androidx.compose.foundation.background
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.layout.offset
import com.meth.music.ui.icons.SfIcons
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.rotate
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Icon
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.meth.music.R
import com.meth.music.data.model.Provider
import com.meth.music.data.settings.AppSettings
import com.meth.music.data.settings.HomeSource
import com.meth.music.data.settings.SearchStart
import com.meth.music.data.settings.ServiceChoice
import com.meth.music.data.settings.SourceSettings
import com.meth.music.data.settings.UpNextSource
import com.meth.music.ui.components.SourceMark

/**
 * Kilex Music: Settings → Sources. Which service each thing comes from or goes to, by default:
 * likes, recommendations, Home, and the tab Search, Explore and Radio open on. Each is a row of
 * pills with the services' logos. When the chosen service can't (the song isn't on Spotify, the
 * extension is signed out), YouTube Music answers instead.
 */
@Composable
internal fun KilexSourceChoices(extensionName: String) {
    val settings by AppSettings.sourceSettings.collectAsStateWithLifecycle()
    fun set(change: (SourceSettings) -> SourceSettings) = AppSettings.setSourceSettings(change(settings))
    val youtube = Pill(stringResource(R.string.kilex_service_youtube), Provider.YOUTUBE_MUSIC, caption = stringResource(R.string.meth_pick_youtube))
    val extension = Pill(extensionName, Provider.EXTENSION, extensionName, caption = stringResource(R.string.meth_pick_extension, extensionName))
    val both = Pill(stringResource(R.string.kilex_service_both), null, both = true, extensionName = extensionName, caption = stringResource(R.string.meth_pick_both))
    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        // METH: where a Spotify song's sound comes from: Spotify itself, or its YouTube Music copy.
        Choice(
            SfIcons.PlayCircle,
            stringResource(R.string.meth_sources_spotify_songs, extensionName),
            stringResource(R.string.meth_sources_spotify_songs_sub, extensionName),
            listOf(extension to true, youtube to false),
            settings.spotifySongsDirect,
        ) { value -> set { it.copy(spotifySongsDirect = value) } }
        RowDivider()
        Choice(
            SfIcons.Heart,
            stringResource(R.string.kilex_sources_likes),
            stringResource(R.string.kilex_sources_likes_sub),
            listOf(youtube to ServiceChoice.YOUTUBE_MUSIC, extension to ServiceChoice.EXTENSION, both to ServiceChoice.BOTH),
            settings.likesTo,
        ) { value -> set { it.copy(likesTo = value) } }
        RowDivider()
        // METH: which artist page opens (a listener asked to pick one service for all).
        Choice(
            SfIcons.Person,
            stringResource(R.string.meth_sources_artist_pages),
            stringResource(R.string.meth_sources_artist_pages_sub),
            listOf(
                Pill(stringResource(R.string.meth_artist_pages_follow), null, icon = SfIcons.Person, caption = stringResource(R.string.meth_artist_pages_follow_sub)) to com.meth.music.data.settings.ArtistPages.FOLLOW_SONG,
                youtube to com.meth.music.data.settings.ArtistPages.YOUTUBE_MUSIC,
                extension to com.meth.music.data.settings.ArtistPages.EXTENSION,
            ),
            settings.artistPages,
        ) { value -> set { it.copy(artistPages = value) } }
        RowDivider()
        Choice(
            SfIcons.PlaybackQueue,
            stringResource(R.string.kilex_sources_up_next),
            stringResource(R.string.kilex_sources_up_next_sub),
            listOf(youtube to UpNextSource.YOUTUBE_MUSIC, extension to UpNextSource.EXTENSION),
            settings.upNext.takeIf { it != UpNextSource.MAIN_ACCOUNT } ?: UpNextSource.YOUTUBE_MUSIC,
        ) { value -> set { it.copy(upNext = value) } }
        RowDivider()
        Choice(
            SfIcons.Home,
            stringResource(R.string.kilex_sources_home),
            null,
            listOf(youtube to HomeSource.YOUTUBE_MUSIC, extension to HomeSource.EXTENSIONS, both to HomeSource.BOTH),
            settings.home,
        ) { value -> set { it.copy(home = value) } }
        RowDivider()
        Choice(
            SfIcons.Search,
            stringResource(R.string.kilex_sources_search),
            null,
            listOf(
                youtube to SearchStart.YOUTUBE_MUSIC,
                extension to SearchStart.EXTENSION,
                Pill(stringResource(R.string.kilex_service_library), null, icon = SfIcons.LibraryMusic, caption = stringResource(R.string.meth_pick_library)) to SearchStart.LIBRARY,
            ),
            settings.searchStart,
        ) { value -> set { it.copy(searchStart = value) } }
        RowDivider()
        Choice(
            SfIcons.Radio,
            stringResource(R.string.kilex_sources_browse),
            null,
            listOf(youtube to false, extension to true),
            settings.browseOnExtension,
        ) { value -> set { it.copy(browseOnExtension = value) } }
    }
}

/** One service to pick: its mark (or both marks, or a glyph), its full name and what it means. */
private class Pill(
    val label: String,
    val provider: Provider?,
    val sourceName: String? = null,
    val both: Boolean = false,
    val extensionName: String? = null,
    val icon: ImageVector? = null,
    val caption: String? = null,
)

@Composable
private fun PillMark(pill: Pill, size: Dp) {
    when {
        pill.provider != null -> SourceMark(pill.provider, pill.sourceName, size = size)
        pill.both -> Box(Modifier.width(size * 1.6f)) {
            SourceMark(Provider.YOUTUBE_MUSIC, size = size)
            Box(
                Modifier
                    .padding(start = size * 0.6f)
                    .clip(CircleShape)
                    .border(2.dp, MaterialTheme.colorScheme.surfaceVariant, CircleShape),
            ) { SourceMark(Provider.EXTENSION, pill.extensionName, size = size) }
        }
        pill.icon != null -> IconWell(pill.icon, size = size)
    }
}

/**
 * METH: one "who does this" setting: its icon and name on one line, and under it a switch of
 * logo tiles (logo over the full name) the width of the card. The lit part slides to the pick.
 * Every row has the same switch in the same place, so the page reads in one straight line.
 */
@Composable
private fun <T> Choice(
    icon: ImageVector,
    title: String,
    subtitle: String?,
    options: List<Pair<Pill, T>>,
    selected: T,
    onSelect: (T) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val haptics = androidx.compose.ui.platform.LocalHapticFeedback.current
    val index = options.indexOfFirst { it.second == selected }.coerceAtLeast(0)
    Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconWell(icon)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.bodyLarge, color = colors.onBackground)
                if (subtitle != null) {
                    Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        androidx.compose.foundation.layout.BoxWithConstraints(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(colors.onBackground.copy(alpha = 0.07f))
                .padding(4.dp),
        ) {
            val segment = maxWidth / options.size
            val thumbX by androidx.compose.animation.core.animateDpAsState(
                segment * index,
                androidx.compose.animation.core.spring(dampingRatio = 0.8f, stiffness = 500f),
                label = "whoThumb",
            )
            Box(
                Modifier
                    .offset(x = thumbX)
                    .width(segment)
                    .height(58.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.primary.copy(alpha = 0.22f))
                    .border(1.5.dp, colors.primary, RoundedCornerShape(12.dp)),
            )
            Row(Modifier.fillMaxWidth()) {
                options.forEachIndexed { i, (pill, value) ->
                    val on = i == index
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .weight(1f)
                            .height(58.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                if (!on) {
                                    haptics.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                                    onSelect(value)
                                }
                            }
                            .padding(horizontal = 4.dp),
                    ) {
                        Box(Modifier.height(22.dp), contentAlignment = Alignment.Center) { PillMark(pill, 22.dp) }
                        Spacer(Modifier.height(5.dp))
                        Text(
                            pill.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (on) colors.onBackground else colors.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }
    }
}
