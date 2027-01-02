package com.meth.music.ui.player

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import com.meth.music.data.settings.IpodColor

/**
 * METH: the colours of the iPod-classic player (Classipod's palette).
 *
 * Silver click wheel on a graphite body, a blue-grey LCD, and the one blue of
 * iPod's own selection bar. The body and wheel are per [IpodColor]; the LCD is
 * the classic backlight in every colour, as on the original device.
 */
internal object IpodPalette {
    /** The device body: brushed metal, darker at the ends. */
    fun bodyBrush(color: IpodColor) = when (color) {
        IpodColor.GRAPHITE -> Brush.verticalGradient(0f to Color(0xFF3A3A3C), 0.42f to Color(0xFF1C1C1E), 1f to Color(0xFF0B0B0C))
        IpodColor.SILVER -> Brush.verticalGradient(0f to Color(0xFFE6E8EB), 0.42f to Color(0xFFC4C8CE), 1f to Color(0xFF9BA1A9))
        IpodColor.BLACK -> Brush.verticalGradient(0f to Color(0xFF232326), 0.42f to Color(0xFF111113), 1f to Color(0xFF050505))
        IpodColor.PURPLE -> Brush.verticalGradient(0f to Color(0xFF6C4BB6), 0.42f to Color(0xFF4A2F86), 1f to Color(0xFF2B1A54))
        IpodColor.GOLD -> Brush.verticalGradient(0f to Color(0xFFE3C27A), 0.42f to Color(0xFFB8944A), 1f to Color(0xFF856428))
        IpodColor.PRODUCT_RED -> Brush.verticalGradient(0f to Color(0xFFD4363F), 0.42f to Color(0xFFA61E27), 1f to Color(0xFF6C1016))
    }

    /** The click wheel's ring: soft metal gradients, a touch darker than the body. */
    fun wheelBrush(color: IpodColor) = when (color) {
        IpodColor.GRAPHITE -> Brush.verticalGradient(0f to Color(0xFF4A4A4D), 0.45f to Color(0xFF2C2C2E), 0.8f to Color(0xFF1A1A1C), 1f to Color(0xFF44444A))
        IpodColor.SILVER -> Brush.verticalGradient(0f to Color(0xFFF2F3F5), 0.45f to Color(0xFFD5D9DE), 0.8f to Color(0xFFB0B6BE), 1f to Color(0xFFE8EAED))
        IpodColor.BLACK -> Brush.verticalGradient(0f to Color(0xFF343438), 0.45f to Color(0xFF1B1B1E), 0.8f to Color(0xFF0C0C0E), 1f to Color(0xFF2E2E33))
        IpodColor.PURPLE -> Brush.verticalGradient(0f to Color(0xFF8B6AD0), 0.45f to Color(0xFF5A3D9C), 0.8f to Color(0xFF3A2670), 1f to Color(0xFF7C5BC2))
        IpodColor.GOLD -> Brush.verticalGradient(0f to Color(0xFFF3DCA4), 0.45f to Color(0xFFC9A860), 0.8f to Color(0xFF9A7A38), 1f to Color(0xFFE9CD8D))
        IpodColor.PRODUCT_RED -> Brush.verticalGradient(0f to Color(0xFFE95860), 0.45f to Color(0xFFB42A33), 0.8f to Color(0xFF7C151C), 1f to Color(0xFFD94850))
    }

    /** Whether labels on the wheel should be dark (a light body) rather than light. */
    fun lightBody(color: IpodColor): Boolean =
        color == IpodColor.SILVER || color == IpodColor.GOLD

    val wheelInner = Color(0xFF131315)
    val wheelRim = Color(0xFF5A5A5E)

    /** The Retro bezel around the screen and the white screen itself. */
    val screenBezel = Color(0xFF1C1C1C)
    val screenWhite = Color(0xFFFFFFFF)

    /** Labels on the click wheel: dark on a light body, near-white otherwise. */
    fun wheelLabel(color: IpodColor): Color =
        if (lightBody(color)) Color(0xFF5A5A5E) else Color(0xFFE9E9EC)

    /** The select button's edge shading; the body texture shows through the middle. */
    fun selectButton(color: IpodColor): Brush = Brush.radialGradient(
        0f to Color(0x00000000),
        0.7f to Color(0x12000000),
        1f to Color(0x3D000000),
    )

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
    val labelDark = Color(0xFF222226)
    val white = Color(0xFFFFFFFF)

    fun lcdBrush() = Brush.verticalGradient(listOf(lcdTop, lcdBottom))

    fun barFillBrush() = Brush.verticalGradient(listOf(Color(0xFF5C96EC), barFill, Color(0xFF2A64C4)))
}
