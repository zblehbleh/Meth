package com.meth.music.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.meth.music.R
import com.meth.music.data.compactCount
import com.meth.music.data.model.DetailPage
import com.meth.music.data.model.ServiceArtistInfo
import com.meth.music.data.model.ShelfItem
import com.meth.music.data.model.Provider
import com.meth.music.ui.components.PAGE_GUTTER
import com.meth.music.ui.components.SourceMark
import com.meth.music.ui.components.label
import androidx.compose.foundation.border
import androidx.compose.ui.graphics.Brush
import com.meth.music.ui.theme.ArtworkPalette

/** METH: the browse id the artist page's "Liked songs" card opens (MainViewModel.openDetail answers it). */
const val SERVICE_LIKED_PREFIX = "meth:liked-by:"

/** METH: the shelf item a tap on the "Liked songs" card hands the page's usual section click. */
internal fun serviceLikedItem(page: DetailPage) = ShelfItem(
    title = page.title,
    subtitle = "",
    thumbnailUrl = page.thumbnailUrl,
    videoId = null,
    browseId = SERVICE_LIKED_PREFIX + page.serviceArtist?.artistId.orEmpty(),
    provider = Provider.EXTENSION,
)

/** "45M plays": a play count short, as YouTube's views are shown. */
@Composable
fun formatPlays(plays: Long): String = stringResource(R.string.meth_plays_short, compactCount(plays.toString()))

/** A popular song's play count, under its title on the artist page. */
@Composable
internal fun PlayCountLine(plays: Long, color: Color) {
    Text(
        text = formatPlays(plays),
        style = MaterialTheme.typography.bodyMedium,
        color = color,
        maxLines = 1,
    )
}

private val Gold = Color(0xFFFFC94D)

/** Spotify's green, for Play and Follow on a page opened from Spotify. */
val SpotifyGreen = Color(0xFF1ED760)

/** The verified tick, blue as the services draw it. */
private val VerifiedBlue = Color(0xFF3D91F4)

/** The Liked songs card's blue. */
private val LikedBlue = Color(0xFF3D7BF4)

/** METH: Play stays white on every artist page; the artwork's colour when Apple's art gives one. */
fun DetailPage.playColor(fallback: Color?): Color? = fallback

/** "2.4M monthly listeners" with the number in bold, the rest softer. */
private fun boldCount(full: String, number: String, palette: ArtworkPalette) = androidx.compose.ui.text.buildAnnotatedString {
    val at = full.indexOf(number)
    if (at < 0) { append(full); return@buildAnnotatedString }
    append(full.substring(0, at))
    pushStyle(androidx.compose.ui.text.SpanStyle(fontWeight = FontWeight.Bold, color = palette.onBackground))
    append(number)
    pop()
    append(full.substring(at + number.length))
}

/**
 * METH: the artist's numbers under the name, on one line: the service's small white logo, then
 * "2.4M monthly listeners" (Spotify) or "1.2M subscribers · 3.4M monthly listeners" (YouTube
 * Music), the numbers in bold. The logo says whose page it is, with no words.
 */
@Composable
private fun CountsLine(provider: Provider, serviceName: String?, counts: List<Pair<String, String>>, palette: ArtworkPalette) {
    Row(
        modifier = Modifier.padding(top = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SourceMark(provider, serviceName, size = 16.dp, mono = Color.White)
        counts.forEachIndexed { i, (full, number) ->
            Spacer(Modifier.width(if (i == 0) 8.dp else 6.dp))
            if (i > 0) {
                Text("·", style = MaterialTheme.typography.bodyMedium, color = palette.onBackgroundVariant)
                Spacer(Modifier.width(6.dp))
            }
            Text(
                boldCount(full, number, palette),
                style = MaterialTheme.typography.bodyMedium,
                color = palette.onBackgroundVariant,
                maxLines = 1,
            )
        }
    }
}

/** METH: a YouTube Music artist's numbers under the name, drawn as a Spotify page's are. */
@Composable
internal fun YouTubeArtistBadges(page: DetailPage, palette: ArtworkPalette) {
    val subscribers = page.subscriberCountText?.substringBefore(' ')?.takeIf { it.isNotBlank() }
    val listeners = page.monthlyListenerCount?.substringBefore(' ')?.takeIf { it.isNotBlank() }
    // One number only: monthly listeners, as on Spotify's pages; subscribers when YouTube gives no listeners.
    val counts = listOfNotNull(
        listeners?.let { stringResource(R.string.monthly_listeners, it) to it }
            ?: subscribers?.let { stringResource(R.string.subscribers, it) to it },
    )
    if (counts.isEmpty()) return
    Box(Modifier.fillMaxWidth().padding(horizontal = PAGE_GUTTER).padding(bottom = 18.dp), contentAlignment = Alignment.Center) {
        CountsLine(Provider.YOUTUBE_MUSIC, null, counts, palette)
    }
}

/**
 * METH: what the service adds under an artist's name, as the Kilex app has it: the verified
 * badge, the service's logo with monthly listeners, "Your #15 artist of the past year". Drawn
 * only for an artist page opened from the extension.
 */
@Composable
internal fun ServiceArtistBadges(
    info: ServiceArtistInfo,
    palette: ArtworkPalette,
) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = PAGE_GUTTER).padding(bottom = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (info.verified) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Verified, contentDescription = null, tint = VerifiedBlue, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    stringResource(R.string.meth_verified_artist),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.onBackground,
                )
            }
        }
        val listeners = info.monthlyListeners?.let { compactCount(it.toString()) }
        CountsLine(
            Provider.EXTENSION,
            info.serviceName,
            listOfNotNull(listeners?.let { stringResource(R.string.meth_monthly_listeners_full, it) to it }),
            palette,
        )
        val rank = info.rank
        if (rank != null) {
            val label = stringResource(
                when (info.rankWindow) {
                    0 -> R.string.meth_rank_4_weeks
                    1 -> R.string.meth_rank_6_months
                    else -> R.string.meth_rank_year
                },
                rank,
            )
            // A gold pill: a soft gold wash with a thin gold rim, the trophy on a gold coin.
            val pill = CircleShape
            Row(
                modifier = Modifier
                    .padding(top = 14.dp)
                    .clip(pill)
                    .background(Brush.horizontalGradient(listOf(Gold.copy(alpha = 0.26f), Gold.copy(alpha = 0.08f))))
                    .border(1.dp, Gold.copy(alpha = 0.45f), pill)
                    .padding(start = 5.dp, end = 16.dp, top = 5.dp, bottom = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier.size(28.dp).clip(CircleShape).background(Brush.verticalGradient(listOf(Color(0xFFFFE08A), Gold, Color(0xFFE0A526)))),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.EmojiEvents, contentDescription = null, tint = Color(0xFF5A3A00), modifier = Modifier.size(17.dp))
                }
                Spacer(Modifier.width(10.dp))
                Text(label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = palette.onBackground)
            }
        }
    }
}

/** METH: the listener's liked songs by this artist, as a card under Play and Follow. */
@Composable
internal fun ServiceLikedCard(info: ServiceArtistInfo, artistName: String, palette: ArtworkPalette, onOpen: () -> Unit) {
    if (info.likedSongs.isEmpty()) return
    Box(Modifier.fillMaxWidth().padding(horizontal = PAGE_GUTTER).padding(bottom = 22.dp)) {
        LikedByArtistCard(info, artistName, palette, onOpen)
    }
}

@Composable
private fun LikedByArtistCard(info: ServiceArtistInfo, artistName: String, palette: ArtworkPalette, onOpen: () -> Unit) {
    val shape = RoundedCornerShape(20.dp)
    val first = info.likedSongs.first()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            // A soft blue wash with a thin blue rim: it stands out from the page, quietly.
            .background(Brush.horizontalGradient(listOf(LikedBlue.copy(alpha = 0.24f), LikedBlue.copy(alpha = 0.07f))))
            .border(1.dp, LikedBlue.copy(alpha = 0.38f), shape)
            .clickable(onClick = onOpen)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(60.dp)) {
            AsyncImage(
                model = first.thumbnailUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(56.dp).clip(RoundedCornerShape(10.dp)).background(palette.background),
            )
            Box(
                Modifier
                    .align(Alignment.BottomEnd)
                    .offset(x = 2.dp, y = 2.dp)
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(Brush.verticalGradient(listOf(Color(0xFF7FB2FF), LikedBlue))),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.Favorite, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
            }
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
            Text(
                stringResource(R.string.meth_liked_songs),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = palette.onBackground,
            )
            Text(
                pluralStringResource(R.plurals.meth_liked_by_artist, info.likedSongs.size, info.likedSongs.size, artistName),
                style = MaterialTheme.typography.bodyMedium,
                color = palette.onBackgroundVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = palette.onBackgroundVariant)
    }
}

/**
 * METH: a person's profile under their name: "12 followers · 30 following", then Follow in
 * Spotify's green. Block and Unblock are in the page's ⋯ menu (ProfileMenuItems). The
 * listener's own profile shows only the counts.
 */
@Composable
internal fun ServiceProfileBadges(
    page: DetailPage,
    info: com.meth.music.data.model.ServiceProfileInfo,
    palette: ArtworkPalette,
) {
    val vm: com.meth.music.ui.MainViewModel = androidx.lifecycle.viewmodel.compose.viewModel()
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = PAGE_GUTTER).padding(bottom = 22.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val counts = listOfNotNull(
            info.followers?.let { "${compactCount(it.toString())} ${stringResource(R.string.meth_followers).lowercase()}" },
            info.following?.let { "${compactCount(it.toString())} ${stringResource(R.string.meth_following).lowercase()}" },
        ).joinToString("  ·  ")
        // The service's small white logo says whose profile this is, with no words.
        Row(verticalAlignment = Alignment.CenterVertically) {
            SourceMark(Provider.EXTENSION, info.serviceName, size = 16.dp, mono = Color.White)
            if (counts.isNotEmpty()) {
                Spacer(Modifier.width(8.dp))
                Text(counts, style = MaterialTheme.typography.bodyMedium, color = palette.onBackgroundVariant)
            }
        }
        if (info.blocked) {
            Text(
                stringResource(R.string.meth_blocked),
                style = MaterialTheme.typography.bodyMedium,
                color = palette.onBackgroundVariant,
                modifier = Modifier.padding(top = 10.dp),
            )
        } else if (!info.me) {
            Box(Modifier.padding(top = 16.dp)) {
                ProfilePill(
                    label = stringResource(if (info.followed) R.string.meth_following else R.string.meth_follow),
                    filled = !info.followed,
                    palette = palette,
                ) { vm.toggleProfileFollow(page.browseId) }
            }
        }
    }
}

@Composable
private fun ProfilePill(label: String, filled: Boolean, palette: ArtworkPalette, onClick: () -> Unit) {
    Text(
        label,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.SemiBold,
        color = if (filled) Color.Black else palette.onBackground,
        modifier = Modifier
            .clip(CircleShape)
            .background(if (filled) SpotifyGreen else Color.Transparent)
            .then(if (filled) Modifier else Modifier.border(1.dp, palette.onBackgroundVariant.copy(alpha = 0.6f), CircleShape))
            .clickable(onClick = onClick)
            .padding(horizontal = 30.dp, vertical = 11.dp),
    )
}
