package com.meth.music.ui.player

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.meth.music.playback.QueueVibe
import com.meth.music.ui.rememberIsForeground
import kotlin.math.cos
import kotlin.math.sin

/**
 * Kilex Music: the queue's vibe chips, under the AutoPlay heading — YouTube Music's own choices
 * for the radio (All, Familiar, Discover, Deep cuts, Chill, a decade…). One slim row that
 * scrolls sideways, so the queue stays as compact as it was. Tapping one refills AutoPlay's
 * songs in that flavour; while they load, a light runs around the chosen chip.
 */
@Composable
internal fun QueueVibeChips(modifier: Modifier = Modifier) {
    val chips by QueueVibe.chips.collectAsStateWithLifecycle()
    val selected by QueueVibe.selected.collectAsStateWithLifecycle()
    val loading by QueueVibe.loading.collectAsStateWithLifecycle()
    if (chips.size < 2) return
    val distinctChips = remember(chips) { chips.distinctBy { it.title } }
    val reduceAnimation by PlayerSettings.reduceAnimation.collectAsStateWithLifecycle()
    val animateRing = rememberIsForeground() && !reduceAnimation
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(bottom = 12.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        items(distinctChips, key = { it.title }) { chip ->
            val chosen = if (selected == null) chip.isDefault else chip.title == selected
            VibeChip(
                text = chip.title,
                chosen = chosen,
                busy = loading && chosen,
                animateRing = animateRing,
                onClick = { QueueVibe.select(if (chip.isDefault) null else chip.title) },
            )
        }
    }
}

@Composable
private fun VibeChip(
    text: String,
    chosen: Boolean,
    busy: Boolean,
    animateRing: Boolean,
    onClick: () -> Unit,
) {
    val fill by animateColorAsState(if (chosen) Color.White else Color.White.copy(alpha = 0.12f), label = "vibe-fill")
    val ink by animateColorAsState(if (chosen) Color.Black else Color.White.copy(alpha = 0.88f), label = "vibe-ink")
    val angle = if (busy && animateRing) {
        rememberInfiniteTransition(label = "vibe-spin").animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(tween(SPIN_MS, easing = LinearEasing)),
            label = "vibe-angle",
        )
    } else null
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .height(32.dp)
            .clip(CircleShape)
            .background(fill)
            .drawWithContent {
                drawContent()
                if (!busy) return@drawWithContent
                // A comet of light running round the pill's edge: a gradient whose bright end
                // turns about the centre, drawn only on the outline.
                val reach = size.maxDimension
                val turn = Math.toRadians(angle?.value?.toDouble() ?: 0.0)
                val arm = Offset((cos(turn) * reach / 2).toFloat(), (sin(turn) * reach / 2).toFloat())
                val brush = Brush.linearGradient(
                    colors = listOf(Color.Transparent, Color.Transparent, RING_A, RING_B),
                    start = center - arm,
                    end = center + arm,
                )
                val stroke = RING_WIDTH.toPx()
                drawRoundRect(
                    brush = brush,
                    topLeft = Offset(stroke / 2, stroke / 2),
                    size = Size(size.width - stroke, size.height - stroke),
                    cornerRadius = CornerRadius(size.height / 2),
                    style = Stroke(stroke),
                )
            }
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (chosen) FontWeight.SemiBold else FontWeight.Medium,
            color = ink,
            maxLines = 1,
        )
    }
}

private const val SPIN_MS = 1_100
private val RING_WIDTH = 2.5.dp
private val RING_A = Color(0xFF8AB4FF)
private val RING_B = Color(0xFFFF6FD8)
