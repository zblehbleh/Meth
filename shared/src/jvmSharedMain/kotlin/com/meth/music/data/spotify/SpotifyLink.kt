package com.meth.music.data.spotify

/**
 * METH: a Spotify link pasted into Search. Only reads the link; opening it is
 * the view model's job (playlists and albums open as pages, a song is searched).
 */
object SpotifyLink {

    enum class Kind { PLAYLIST, ALBUM, TRACK, ARTIST }

    data class Parsed(val kind: Kind, val id: String)

    private val web = Regex(
        """(?:https?://)?(?:open|play)\.spotify\.com/(?:intl-[a-z]{2}(?:-[a-z]{2})?/)?(?:user/[^/]+/)?(playlist|album|track|artist)/([A-Za-z0-9]{10,})""",
        RegexOption.IGNORE_CASE,
    )
    private val uri = Regex("""spotify:(playlist|album|track|artist):([A-Za-z0-9]{10,})""", RegexOption.IGNORE_CASE)

    /** The link in [text], or null when it isn't a Spotify link. */
    fun parse(text: String): Parsed? {
        val t = text.trim()
        if (t.isEmpty() || !t.contains("spotify", ignoreCase = true)) return null
        val m = web.find(t) ?: uri.find(t) ?: return null
        val kind = Kind.valueOf(m.groupValues[1].uppercase())
        return Parsed(kind, m.groupValues[2])
    }
}
