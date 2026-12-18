package com.meth.music.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.meth.music.ui.theme.methAccent

/**
 * METH: every pop-up is a card that rises from the bottom of the screen (easy to reach with a
 * thumb), floating a little above the edges. Put in place of the old centred alert width.
 */
internal fun Modifier.sheetFrame(): Modifier = composed {
    val rise = remember { Animatable(1f) }
    LaunchedEffect(Unit) { rise.animateTo(0f, spring(dampingRatio = 0.86f, stiffness = 420f)) }
    this
        .fillMaxWidth()
        .widthIn(max = 560.dp)
        .navigationBarsPadding()
        .imePadding()
        .padding(start = 8.dp, end = 8.dp, bottom = 8.dp)
        .graphicsLayer {
            translationY = rise.value * size.height
            alpha = 1f - rise.value * 0.6f
        }
}

/** METH: the small grab bar at the top of a sheet. Put after the sheet's clip. */
internal fun Modifier.sheetHandle(): Modifier = composed {
    val bar = methSheetColors().sub.copy(alpha = 0.35f)
    drawWithContent {
        drawContent()
        val w = 38.dp.toPx()
        val h = 5.dp.toPx()
        drawRoundRect(
            color = bar,
            topLeft = Offset((size.width - w) / 2f, 8.dp.toPx()),
            size = Size(w, h),
            cornerRadius = CornerRadius(h / 2f),
        )
    }
}

/** METH: a choice in a sheet's list as its own rounded tile; the picked one is lit in the accent. */
internal fun Modifier.choiceTile(selected: Boolean, pressed: Boolean): Modifier = composed {
    val accent = methAccent()
    val shape = RoundedCornerShape(14.dp)
    val base = MaterialTheme.colorScheme.onSurface
    this
        .fillMaxWidth()
        .padding(horizontal = 12.dp, vertical = 3.dp)
        .clip(shape)
        .background(
            when {
                selected -> accent.copy(alpha = 0.18f)
                pressed -> base.copy(alpha = 0.12f)
                else -> methSheetColors().card
            },
        )
        .border(1.5.dp, if (selected) accent else Color.Transparent, shape)
}
