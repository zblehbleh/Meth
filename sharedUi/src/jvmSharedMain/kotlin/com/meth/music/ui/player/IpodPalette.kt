package com.meth.music.ui.player

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

/**
 * METH: the colours of the iPod-classic player (Classipod's palette).
 *
 * Silver click wheel on a graphite body, a blue-grey LCD, and the one blue of
 * iPod's own selection bar. Kept as plain values so the theme is one file to
 * read next to the screen that draws it.
 */
internal object IpodPalette {
    /** The device body: brushed silver, darker at the ends. */
    val bodyTop = Color(0xFF3A3A3C)
    val bodyMid = Color(0xFF1C1C1E)
    val bodyBottom = Color(0xFF0B0B0C)

    /** The click wheel's ring: a soft metal gradient, like the original's glossy ring. */
    val wheelTop = Color(0xFF4A4A4D)
    val wheelMid = Color(0xFF2C2C2E)
    val wheelBottom = Color(0xFF1A1A1C)
    val wheelInner = Color(0xFF131315)
    val wheelRim = Color(0xFF5A5A5E)

    /** The LCD: the blue-white backlight, brighter at the top. */
    val lcdTop = Color(0xFFE8EEF6)
    val lcdBottom = Color(0xFFC9D4E2)
    val lcdBorder = Color(0xFF151517)
    val lcdText = Color(0xFF111114)
    val lcdMuted = Color(0xFF4A5563)
    val selection = Color(0xFF2A6FDB)

    /** The progress fill: the classic blue, with a pale gloss on top. */
    val barTrack = Color(0xFF8A97A8)
    val barFill = Color(0xFF3C7BE0)
    val barGloss = Color(0x66FFFFFF)

    val label = Color(0xFFB8B8BE)
    val labelBright = Color(0xFFECECEF)
    val white = Color(0xFFFFFFFF)

    fun bodyBrush() = Brush.verticalGradient(0f to bodyTop, 0.42f to bodyMid, 1f to bodyBottom)

    fun wheelBrush() = Brush.verticalGradient(
        0f to wheelTop,
        0.45f to wheelMid,
        0.8f to wheelBottom,
        1f to wheelTop.copy(alpha = 0.9f),
    )

    fun lcdBrush() = Brush.verticalGradient(listOf(lcdTop, lcdBottom))

    fun barFillBrush() = Brush.verticalGradient(listOf(Color(0xFF5C96EC), barFill, Color(0xFF2A64C4)))
}
