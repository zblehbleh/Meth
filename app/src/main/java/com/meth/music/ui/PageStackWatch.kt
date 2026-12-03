package com.meth.music.ui

/**
 * METH: notices a page being opened. A page opened while Now Playing is up (Go to song radio,
 * Go to Spotify artist: they load first, then open) would land behind the player, so the app
 * takes the player down when the page stack grows. Kept out of MainActivity, which is full.
 */
object PageStackWatch {
    private var lastSize = 0

    /** True when [size] is bigger than the last size seen. */
    fun grew(size: Int): Boolean {
        val grew = size > lastSize
        lastSize = size
        return grew
    }
}
