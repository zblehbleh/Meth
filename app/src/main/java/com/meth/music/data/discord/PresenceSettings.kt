package com.meth.music.data.discord

import android.net.Uri
import com.meth.music.data.model.Song
import kotlinx.serialization.Serializable

/*
 * METH: everything on the Discord page, the way Mochy Music lays it out (GPL-3.0, realidkroo:
 * discord/PresenceSettings.kt, PresenceText.kt, PresenceActivity.kt), in METH's own words.
 */

/** What a status picture shows. Discord draws the big one as a square and the small one as a circle. */
@Serializable
enum class PresenceImage(val forLarge: Boolean) {
    OFF(false),
    ARTWORK(true),
    PLAYBACK_STATUS(false),
    APP_LOGO(true),
    SPINNING_ARTWORK(false),
    CUSTOM(true),
    ;

    companion object {
        val ForLarge = entries.filter { it.forLarge }
        val ForSmall = entries
    }
}

/** Where a status button takes whoever presses it. */
@Serializable
enum class PresenceButtonTarget { YOUTUBE_MUSIC, SPOTIFY, APPLE_MUSIC, TIDAL, CUSTOM_LINK }

@Serializable
data class PresenceButton(
    /** Empty hides the button. Placeholders work here too. */
    val text: String,
    val target: PresenceButtonTarget,
    /** Only for [PresenceButtonTarget.CUSTOM_LINK]. */
    val link: String = "",
) {
    /** The page the button opens for [song]: the song itself where known, a search otherwise. */
    fun urlFor(song: Song): String? {
        val query = Uri.encode("${song.title} ${song.artist}".trim())
        return when (target) {
            PresenceButtonTarget.YOUTUBE_MUSIC -> "https://music.youtube.com/watch?v=${song.videoId}"
                .takeIf { song.localUri == null && !song.videoId.contains("://") }
                ?: "https://music.youtube.com/search?q=$query"
            PresenceButtonTarget.SPOTIFY -> "https://open.spotify.com/search/$query"
            PresenceButtonTarget.APPLE_MUSIC -> "https://music.apple.com/search?term=$query"
            PresenceButtonTarget.TIDAL -> "https://listen.tidal.com/search?q=$query"
            PresenceButtonTarget.CUSTOM_LINK -> webLink(link)
        }
    }

    companion object {
        /**
         * METH: a typed link as Discord can open it. People write "mysite.com" far more often
         * than "https://mysite.com", and a button that silently vanished for that was the old
         * behaviour, so a plain web address gets https:// in front. Anything that is not a web
         * address (no dot, spaces, another scheme) gives null and the button stays off.
         */
        fun webLink(raw: String): String? {
            val link = raw.trim()
            if (link.isEmpty() || link.any { it.isWhitespace() }) return null
            if (link.startsWith("https://", ignoreCase = true) || link.startsWith("http://", ignoreCase = true)) return link
            if (link.contains("://") || !link.substringBefore('/').contains('.')) return null
            return "https://$link"
        }
    }
}

/**
 * The Discord card as the listener set it. Every text can use the placeholders in
 * [PresenceText]; an empty one leaves that line off. The verb ("Listening to"), the dot
 * (online, idle, do not disturb) and which line leads stay in their own settings.
 */
@Serializable
data class PresenceSettings(
    /**
     * After "Listening to". Discord insists on one, so an empty one falls back to the app's name.
     * METH: "Listening to {artist} on METH" by default (the owner's call).
     */
    val name: String = "{artist} on {app}",
    val details: String = "{name}",
    val state: String = "{artist}",
    /** The third line under the song (and the big picture's hover text). */
    val largeText: String = "{quality}",
    /** The small picture's hover text. */
    val smallText: String = "{status}",
    val largeImage: PresenceImage = PresenceImage.ARTWORK,
    /** METH: the METH logo by default (the owner's call); the big picture is the song's cover. */
    val smallImage: PresenceImage = PresenceImage.APP_LOGO,
    val button1: PresenceButton = PresenceButton("Listen on YouTube Music", PresenceButtonTarget.YOUTUBE_MUSIC),
    val button2: PresenceButton = PresenceButton("Find it on Spotify", PresenceButtonTarget.SPOTIFY),
    /** Off the profile the moment the music pauses, rather than staying up with a paused badge. */
    val clearOnPause: Boolean = false,
    /** One full turn of the rotating artwork, in seconds. */
    val spinSeconds: Int = 8,
    /** Frames a second of the rotating artwork, one of [SpinFpsSteps]. */
    val spinFps: Int = 20,
    /** "Your own picture": already put on the web, so Discord can show it. */
    val largeCustomImage: String = "",
    val smallCustomImage: String = "",
) {
    companion object {
        const val MinSpinSeconds = 2
        const val MaxSpinSeconds = 20
        val SpinFpsSteps = listOf(10, 12, 14, 17, 20, 25)

        /** Ready-made names for the line after "Listening to"; the listener can type any other. */
        val NameIdeas = listOf("{app}", "{artist}", "{name}", "{artist} on {app}", "music", "the vibes")
    }
}

/** The words a listener can drop into any line or button. */
object PresenceText {
    /** The placeholder and what it becomes, in the order the page lists them. */
    val Placeholders = listOf(
        "{name}" to "Song name",
        "{artist}" to "Artist",
        "{album}" to "Album",
        "{app}" to "METH",
        "{quality}" to "Lossless, Hi-Res… (empty for ordinary streams)",
        "{status}" to "Playing or Paused",
    )

    fun fill(template: String, song: Song, appName: String, quality: String?, playing: Boolean): String = template
        .replace("{name}", song.title)
        .replace("{song_name}", song.title)
        .replace("{artist}", song.artist)
        .replace("{artist_name}", song.artist)
        .replace("{album}", song.albumName.orEmpty())
        .replace("{album_name}", song.albumName.orEmpty())
        .replace("{app}", appName)
        .replace("{quality}", quality.orEmpty())
        .replace("{status}", if (playing) "Playing" else "Paused")

    /**
     * A filled-in line as Discord takes it: null when nothing is left (the line is left off),
     * padded when it is one letter (Discord turns those down), cut at Discord's limit.
     */
    fun line(template: String, song: Song, appName: String, quality: String?, playing: Boolean, max: Int = 128): String? {
        val text = fill(template, song, appName, quality, playing).trim().replace(Whitespace, " ")
        return when {
            text.isEmpty() -> null
            text.length == 1 -> text + Blank
            text.length > max -> text.take(max - 1).trimEnd() + "…"
            else -> text
        }
    }

    private val Whitespace = Regex("\\s+")

    /** An empty-looking character that still counts, for Discord's two-letter minimum. */
    private const val Blank = "⠀"
}
