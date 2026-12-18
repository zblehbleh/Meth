package com.meth.music.ui.components

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

/*
 * METH: the colours of every sheet and menu (docs/design/meth-app-mock.html). Here, in the shared
 * module, so the player's own sheets (Output, lyrics, Listen Together) use the same ones as the
 * app's menus (MethSheet.kt).
 */

/** The sheet's colours, from the mock: the same in every menu, light and dark. */
@Immutable
data class MethSheetColors(
    val dark: Boolean,
    val sheet: Color,
    val card: Color,
    val line: Color,
    val label: Color,
    val sub: Color,
    val red: Color,
    val pressed: Color,
    /** The lit tile and the main button: white on dark, black on light. */
    val on: Color,
    val onText: Color,
)

/** Dark: also every sheet over the player, which is dark in both themes. */
val MethSheetDark = MethSheetColors(
    dark = true,
    sheet = Color(0xFF1A1A1C),
    card = Color(0xFF232326),
    line = Color.White.copy(alpha = 0.08f),
    label = Color.White,
    sub = Color.White.copy(alpha = 0.58f),
    red = Color(0xFFFF453A),
    pressed = Color.White.copy(alpha = 0.07f),
    on = Color.White,
    onText = Color.Black,
)

val MethSheetLight = MethSheetColors(
    dark = false,
    // METH: a light grey sheet with white groups on it, so each group reads as its own card
    // (white groups on a white sheet barely showed).
    sheet = Color(0xFFF2F2F7),
    card = Color.White,
    line = Color.Black.copy(alpha = 0.08f),
    label = Color(0xFF0B0B0C),
    sub = Color.Black.copy(alpha = 0.55f),
    red = Color(0xFFFF3B30),
    pressed = Color.Black.copy(alpha = 0.06f),
    on = Color(0xFF0B0B0C),
    onText = Color.White,
)

@Composable
fun methSheetColors(): MethSheetColors =
    if (MaterialTheme.colorScheme.background.luminance() >= 0.5f) MethSheetLight else MethSheetDark
