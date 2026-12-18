package com.meth.music.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.meth.music.data.model.Provider

/**
 * Kilex Music: which service a page shows — YouTube Music, or the extension (Spotify). One rounded
 * track with the two services side by side, each with its logo; the chosen one sits on a raised
 * pill that slides across, tinted with its service's colour. On Explore and Radio; only drawn
 * when the extension is connected, so a YouTube Music-only listener never sees it.
 */
@Composable
fun ServiceSwitch(
    /** The extension's name; null leaves its side out (Search without the extension). */
    extensionName: String?,
    onExtension: Boolean,
    onChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    /** METH: when set, a third "Both" side comes first; [both] says it is the one chosen. */
    both: Boolean = false,
    onBoth: (() -> Unit)? = null,
    bothLabel: String = "Both",
    /** METH: when set, a "Library" side comes last (Search); [library] says it is chosen. */
    library: Boolean = false,
    onLibrary: (() -> Unit)? = null,
    libraryLabel: String = "Library",
    /** METH: a smaller switch (a playlist's suggestions) sets its own height and side gap. */
    height: androidx.compose.ui.unit.Dp = 46.dp,
    gutter: androidx.compose.ui.unit.Dp = PAGE_GUTTER,
    bottomGap: androidx.compose.ui.unit.Dp = 14.dp,
) {
    val hasBoth = onBoth != null && extensionName != null
    val hasExtension = extensionName != null
    val hasLibrary = onLibrary != null
    val sides = (if (hasBoth) 1 else 0) + 1 + (if (hasExtension) 1 else 0) + (if (hasLibrary) 1 else 0)
    val youtubeIndex = if (hasBoth) 1 else 0
    val chosenIndex = when {
        hasLibrary && library -> sides - 1
        hasBoth && both -> 0
        hasExtension && onExtension -> youtubeIndex + 1
        else -> youtubeIndex
    }
    val compact = sides >= 3
    val colors = MaterialTheme.colorScheme
    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = gutter, end = gutter, bottom = bottomGap)
            .height(height)
            // METH: the track wears the chosen look (glass while Liquid Glass is on).
            .then(com.meth.music.ui.AppUi.host.controlSurface(CircleShape, colors.surfaceVariant.copy(alpha = 0.7f)))
            .clip(CircleShape)
            .padding(4.dp),
    ) {
        val half = maxWidth / sides
        val offset by animateDpAsState(
            targetValue = half * chosenIndex,
            animationSpec = spring(dampingRatio = 0.8f, stiffness = 500f),
            label = "service-switch",
        )
        val tint by animateColorAsState(
            targetValue = when {
                hasLibrary && library -> colors.primary
                hasBoth && both -> colors.primary
                hasExtension && onExtension -> SPOTIFY_GREEN
                else -> YOUTUBE_RED
            },
            label = "service-switch-tint",
        )
        // The raised pill under the chosen service.
        Box(
            Modifier
                .offset(x = offset)
                .width(half)
                .fillMaxHeight()
                .shadow(3.dp, CircleShape)
                .clip(CircleShape)
                .background(colors.surface)
                .background(tint.copy(alpha = 0.14f)),
        )
        Row(Modifier.fillMaxWidth().fillMaxHeight()) {
            if (hasBoth) BothSide(bothLabel, extensionName!!, chosen = chosenIndex == 0, Modifier.weight(1f), onBoth!!)
            Side(Provider.YOUTUBE_MUSIC, null, if (compact) "YouTube" else "YouTube Music", chosen = chosenIndex == youtubeIndex, Modifier.weight(1f)) { onChange(false) }
            if (hasExtension) Side(Provider.EXTENSION, extensionName, extensionName!!, chosen = chosenIndex == youtubeIndex + 1, Modifier.weight(1f)) { onChange(true) }
            if (hasLibrary) LibrarySide(libraryLabel, chosen = chosenIndex == sides - 1, Modifier.weight(1f), onLibrary!!)
        }
    }
}

@Composable
private fun Side(provider: Provider, sourceName: String?, label: String, chosen: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val text by animateColorAsState(if (chosen) colors.onSurface else colors.onSurfaceVariant, label = "service-side")
    Row(
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxHeight()
            .clip(CircleShape)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick),
    ) {
        SourceMark(provider, sourceName, size = 20.dp)
        Spacer(Modifier.width(8.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (chosen) FontWeight.Bold else FontWeight.Medium,
            color = text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** METH: both services' marks, overlapping, then the label. */
@Composable
private fun BothSide(label: String, extensionName: String, chosen: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val text by animateColorAsState(if (chosen) colors.onSurface else colors.onSurfaceVariant, label = "service-both")
    Row(
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxHeight()
            .clip(CircleShape)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick),
    ) {
        SourceMark(Provider.YOUTUBE_MUSIC, null, size = 18.dp)
        SourceMark(Provider.EXTENSION, extensionName, Modifier.offset(x = (-5).dp), size = 18.dp)
        Spacer(Modifier.width(3.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (chosen) FontWeight.Bold else FontWeight.Medium,
            color = text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** METH: the phone's own music — a library icon in the theme's colour, then the label. */
@Composable
private fun LibrarySide(label: String, chosen: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val text by animateColorAsState(if (chosen) colors.onSurface else colors.onSurfaceVariant, label = "service-library")
    Row(
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxHeight()
            .clip(CircleShape)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick),
    ) {
        androidx.compose.material3.Icon(
            androidx.compose.material.icons.Icons.Rounded.LibraryMusic,
            contentDescription = null,
            tint = if (chosen) colors.primary else colors.onSurfaceVariant,
            modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (chosen) FontWeight.Bold else FontWeight.Medium,
            color = text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

private val SPOTIFY_GREEN = Color(0xFF1ED760)
private val YOUTUBE_RED = Color(0xFFFF0033)
