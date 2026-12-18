package com.meth.music.extension

/**
 * METH: the id a song carries when it plays from an extension's own audio (a podcast episode),
 * not a YouTube Music match: "xaudio:<extension id>|<the extension's song id>". The player asks
 * the extension for a fresh link each time it opens one (links expire).
 */
object ExtensionAudio {
    const val PREFIX = "xaudio:"

    fun songId(extensionId: String, songId: String) = "$PREFIX$extensionId|$songId"

    fun isOne(videoId: String?) = videoId?.startsWith(PREFIX) == true

    /** The extension's id and its song id, or null for any other song. */
    fun parse(videoId: String?): Pair<String, String>? {
        if (!isOne(videoId)) return null
        val rest = videoId!!.removePrefix(PREFIX)
        val bar = rest.indexOf('|')
        if (bar <= 0 || bar == rest.lastIndex) return null
        return rest.substring(0, bar) to rest.substring(bar + 1)
    }
}
