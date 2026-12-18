package com.meth.music.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import com.meth.music.sharedui.resources.spotify_logo
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.meth.music.data.model.Provider
import com.meth.music.sharedui.resources.Res
import com.meth.music.sharedui.resources.source_device
import com.meth.music.sharedui.resources.source_extension
import com.meth.music.sharedui.resources.source_youtube_music
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/**
 * Kilex Music: whether cards under it show which service they came from. Turned on by a page
 * that mixes services (the Library with both accounts), off everywhere else, so a page from
 * one service looks exactly as BitChord drew it.
 */
val LocalSourceBadges = staticCompositionLocalOf { false }

/** The service's name, as the badge and the Library filter say it. An extension's own name wins: see [label]. */
val Provider.labelRes: StringResource
    get() = when (this) {
        Provider.EXTENSION -> Res.string.source_extension
        Provider.YOUTUBE_MUSIC -> Res.string.source_youtube_music
        Provider.DEVICE -> Res.string.source_device
    }

/** What to call where something came from: the extension's own name when it has one. */
@Composable
fun Provider.label(sourceName: String? = null): String =
    sourceName?.takeIf { this == Provider.EXTENSION && it.isNotBlank() } ?: stringResource(labelRes)

/**
 * Kilex: whose row this is, for its heading's [SourceMarks]. Provided around a row by a page that
 * mixes services (Home or Radio with both); empty everywhere else, so one service's page has no marks.
 * A row made from both services lists both.
 */
val LocalRowSource = staticCompositionLocalOf<List<Pair<Provider, String?>>> { emptyList() }

/** METH: the services a row's cards come from, in order, each once. */
fun rowSources(items: List<com.meth.music.data.model.ShelfItem>): List<Pair<Provider, String?>> =
    items.map { it.provider to it.sourceName.takeIf { _ -> it.provider == Provider.EXTENSION } }.distinct()

/** METH: a row heading's service marks, small and side by side, after a gap from the title. */
@Composable
fun SourceMarks(sources: List<Pair<Provider, String?>>) {
    sources.forEach { (provider, name) ->
        androidx.compose.foundation.layout.Spacer(Modifier.size(width = 6.dp, height = 1.dp))
        SourceMark(provider, name, size = 16.dp)
    }
}

/** The small source tag over a card's artwork: the service's [SourceMark]. */
@Composable
fun SourceBadge(provider: Provider, modifier: Modifier = Modifier, sourceName: String? = null) {
    SourceMark(provider, sourceName, modifier)
}

/**
 * Kilex: a service's mark where words ("From YouTube Music") used to say it — the service's
 * own logo, small and round: Spotify's, and YouTube Music's red disc with its ring and play
 * triangle. Another extension gets its initial on a coloured disc. The name is still there for
 * screen readers.
 */
@Composable
fun SourceMark(
    provider: Provider,
    sourceName: String? = null,
    modifier: Modifier = Modifier,
    size: androidx.compose.ui.unit.Dp = 18.dp,
    /** METH: one colour for the whole mark (white on an artist page), its details cut through. */
    mono: Color? = null,
) {
    val name = provider.label(sourceName)
    val described = modifier.size(size).semantics { contentDescription = name }
    when {
        provider == Provider.YOUTUBE_MUSIC -> YouTubeMusicLogo(described, mono)
        provider == Provider.EXTENSION && mono != null && (sourceName.isNullOrBlank() || sourceName.startsWith("Spotify", ignoreCase = true)) ->
            androidx.compose.foundation.Image(
                painter = org.jetbrains.compose.resources.painterResource(Res.drawable.spotify_logo),
                contentDescription = null,
                contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                colorFilter = androidx.compose.ui.graphics.ColorFilter.tint(mono),
                modifier = described.clip(CircleShape),
            )
        // METH: an extension row that lost its name is Spotify's (the one extension), never an "E".
        provider == Provider.EXTENSION && (sourceName.isNullOrBlank() || sourceName.startsWith("Spotify", ignoreCase = true)) ->
            androidx.compose.foundation.Image(
                painter = org.jetbrains.compose.resources.painterResource(Res.drawable.spotify_logo),
                contentDescription = null,
                contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                // Kilex: in Spotify's own green, its waves cut through to black.
                colorFilter = androidx.compose.ui.graphics.ColorFilter.tint(Color(0xFF1ED760)),
                modifier = described.clip(CircleShape).background(Color.Black, CircleShape),
            )
        else -> Box(
            contentAlignment = Alignment.Center,
            modifier = described.background(if (provider == Provider.DEVICE) Color(0xFF8E8E93) else Color(0xFF7C6CFF), CircleShape),
        ) {
            Text(
                text = name.take(1).uppercase(),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = (size.value * 0.58f).sp,
                    lineHeight = (size.value * 0.58f).sp,
                    fontWeight = FontWeight.Black,
                ),
                color = Color.White,
                maxLines = 1,
            )
        }
    }
}

/** YouTube Music's mark: a red disc, a white ring inside it, and a white play triangle. */
@Composable
private fun YouTubeMusicLogo(modifier: Modifier, mono: Color? = null) {
    // In one colour the ring and triangle are cut out of the disc, so the page shows through.
    val detail = if (mono == null) Color.White else Color.Black
    val blend = if (mono == null) androidx.compose.ui.graphics.BlendMode.SrcOver else androidx.compose.ui.graphics.BlendMode.Clear
    Canvas(modifier.graphicsLayer { compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen }) {
        val r = size.minDimension / 2
        drawCircle(mono ?: Color(0xFFFF0000), radius = r, center = center)
        drawCircle(detail, radius = r * 0.56f, center = center, style = Stroke(width = r * 0.09f), blendMode = blend)
        val h = r * 0.46f
        val play = Path().apply {
            moveTo(center.x - h * 0.42f, center.y - h * 0.5f)
            lineTo(center.x + h * 0.55f, center.y)
            lineTo(center.x - h * 0.42f, center.y + h * 0.5f)
            close()
        }
        drawPath(play, detail, blendMode = blend)
    }
}
