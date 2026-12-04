package com.meth.music.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.meth.music.data.settings.AppSettings

/**
 * METH: the colour Settings lights things with — toggles, picked tiles, highlights and the
 * main button in a sheet. The rest of the app keeps its own black and white look.
 *
 * [WHITE] is the app's old plain look. METH: the "Song" choice (the playing cover's colour) is
 * gone: it crashed Settings when nothing was playing. A saved "song" reads as the default.
 */
enum class AccentChoice(val key: String, val color: Color?) {
    WHITE("white", null),
    BLUE("blue", Color(0xFF3B82F6)),
    GREEN("green", Color(0xFF1ED760)),
    PURPLE("purple", Color(0xFFA78BFA)),
    RED("red", Color(0xFFFF5A5F)),
    AMBER("amber", Color(0xFFF59E0B)),
    PINK("pink", Color(0xFFEC4899)),
    ;

    companion object {
        val Default = WHITE
        fun of(key: String?): AccentChoice = entries.firstOrNull { it.key == key } ?: Default
    }
}

/** The accent colour picked in Look and language, ready to draw with. */
@Composable
fun methAccent(): Color {
    val key by AppSettings.accentColor.collectAsStateWithLifecycle()
    val choice = AccentChoice.of(key)
    val scheme = MaterialTheme.colorScheme
    return when (choice) {
        AccentChoice.WHITE -> scheme.onBackground
        else -> choice.color ?: scheme.onBackground
    }
}

/** Black or white, whichever reads on [accent]. */
fun onAccent(accent: Color): Color = if (accent.luminance() > 0.55f) Color.Black else Color.White

/**
 * Draws [content] with the accent as the theme's primary colour, so every Settings part that
 * already uses `primary` (toggles, tiles, sliders, headers) lights up in it. Off: unchanged.
 */
@Composable
fun MethAccentTheme(enabled: Boolean = true, content: @Composable () -> Unit) {
    if (!enabled) {
        content()
        return
    }
    val accent = methAccent()
    MaterialTheme(
        colorScheme = MaterialTheme.colorScheme.copy(primary = accent, onPrimary = onAccent(accent)),
        typography = MaterialTheme.typography,
        shapes = MaterialTheme.shapes,
        content = content,
    )
}
