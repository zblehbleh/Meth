package com.meth.music.ui.components

import androidx.compose.runtime.mutableIntStateOf

/**
 * METH: the height, in pixels, of whatever floats at the foot of the screen (the tab bar, with
 * the mini player when a song is up). The bars write it as they measure; a floating button reads
 * it at layout (never in composition), so it rides just above them as they grow, fold or go.
 */
object BottomChrome {
    val height = mutableIntStateOf(0)
}
