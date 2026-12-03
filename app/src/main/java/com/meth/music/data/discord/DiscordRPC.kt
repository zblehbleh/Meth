package com.meth.music.data.discord

import android.content.Context
import com.meth.music.R
import com.meth.music.data.model.Song
import com.meth.music.data.model.artworkAt
import com.meth.music.data.model.youTubeThumbnailFallback
import com.my.kizzy.rpc.KizzyRPC
import com.my.kizzy.rpc.RpcImage
import java.util.Locale

/**
 * Publishes what's playing to Discord as a Rich Presence activity.
 *
 * This talks to Discord as a *user*, over the same gateway its own client
 * uses — there is no official API for a third-party app to set a user's
 * presence, so the token in [token] is the account's own bearer token and the
 * socket identifies itself as Discord Android (see [SuperProperties]). That is
 * the only way this feature can exist, and it is why the settings screen warns
 * about it before asking for a login.
 *
 * The presence Discord renders from one [updateSong] call:
 *
 * ```
 *   Listening to METH              <- the name line (see PresenceSettings)
 *   ┌────┐  Song title             <- details
 *   │art │  Artist                 <- state
 *   └────┘  Hi-Res Lossless · FLAC · 4608 kbps · 24-bit · 96 kHz
 *           ▁▁▁▁▁▁ 1:04 / 3:47     <- from the timestamps
 *   [ Listen on YouTube Music ]    <- button 1
 *   [ Find it on Spotify       ]   <- button 2 (both are the listener's own)
 * ```
 */
class DiscordRPC(
    val context: Context,
    token: String,
) : KizzyRPC(
    token = token,
    os = "Android",
    browser = "Discord Android",
    device = android.os.Build.DEVICE,
    userAgent = SuperProperties.userAgent,
    superPropertiesBase64 = SuperProperties.superPropertiesBase64,
) {
    /**
     * Pushes [song] to Discord as the current activity.
     *
     * [currentPlaybackTimeMillis] and [durationMillis] are turned into a
     * start/end timestamp pair rather than a progress value, because Discord
     * counts the bar down on its own clock from those two instants. So a
     * presence set once stays correct for the rest of the track, and the only
     * reason to send another is that something about the track *changed* —
     * which is also why [playbackSpeed] has to be divided out of both: at 1.5x
     * the wall-clock time left is not the media time left, and a presence that
     * ignored it would finish its countdown while the song was still playing.
     */
    /** METH: [KizzyRPC.spotifyShowsActivity], asked once in a while (it rarely changes). */
    private val token = token
    @Volatile private var spotifyCard: Boolean? = null
    @Volatile private var spotifyCardAt = 0L

    suspend fun spotifyCardShows(): Boolean {
        val now = System.currentTimeMillis()
        spotifyCard?.takeIf { now - spotifyCardAt < SPOTIFY_CARD_TTL_MS }?.let { return it }
        val shows = spotifyShowsActivity(token, SuperProperties.userAgent, SuperProperties.superPropertiesBase64).getOrNull()
        spotifyCardAt = now
        spotifyCard = shows ?: spotifyCard ?: false
        return spotifyCard == true
    }

    suspend fun updateSong(
        song: Song,
        currentPlaybackTimeMillis: Long,
        durationMillis: Long,
        playbackSpeed: Float = 1.0f,
        playing: Boolean = true,
        settings: PresenceSettings = PresenceSettings(),
        useDetails: Boolean = false,
        status: String = "online",
        activityType: String = "listening",
        audioQuality: String? = null,
    ) = runCatching {
        val currentTime = System.currentTimeMillis()
        val app = appName()
        fun line(template: String, max: Int = 128) = PresenceText.line(template, song, app, audioQuality, playing, max)

        val type = when (activityType) {
            "playing" -> Type.PLAYING
            "watching" -> Type.WATCHING
            "competing" -> Type.COMPETING
            else -> Type.LISTENING
        }

        // A paused song shows no bar, or Discord would carry on moving it.
        val speed = playbackSpeed.coerceAtLeast(0.1f)
        val start = if (playing && durationMillis > 0) currentTime - (currentPlaybackTimeMillis / speed).toLong() else null
        val end = start?.let { it + (durationMillis / speed).toLong() }?.takeIf { type == Type.LISTENING }

        val details = line(settings.details)?.let { text ->
            if (playbackSpeed != 1.0f) "$text [${String.format(Locale.ROOT, "%.2fx", playbackSpeed)}]".take(128) else text
        }
        val buttons = listOf(settings.button1, settings.button2).mapNotNull { button ->
            val label = line(button.text, max = 32) ?: return@mapNotNull null
            val url = button.urlFor(song) ?: return@mapNotNull null
            label to url
        }
        val large = PresencePictures.urlFor(settings.largeImage, song, playing, settings, large = true)
        // Discord only shows the small picture beside a big one.
        val small = large?.let { PresencePictures.urlFor(settings.smallImage, song, playing, settings, large = false) }

        setActivity(
            name = line(settings.name) ?: app,
            details = details,
            state = line(settings.state),
            detailsUrl = PresenceButton("", PresenceButtonTarget.YOUTUBE_MUSIC).urlFor(song),
            largeImage = large?.let(RpcImage::ExternalImage),
            smallImage = small?.let(RpcImage::ExternalImage),
            largeText = line(settings.largeText),
            smallText = small?.let { line(settings.smallText) },
            buttons = buttons.ifEmpty { null },
            type = type,
            statusDisplayType = if (useDetails) StatusDisplayType.DETAILS else StatusDisplayType.STATE,
            since = currentTime,
            startTime = start,
            endTime = end,
            applicationId = DiscordApplication.ID,
            status = status,
        )
    }

    /**
     * The name Discord puts after "Listening to". Taken from the app's own
     * label so it tracks a rename, with the dev flavor's suffix dropped —
     * a side-by-side dev install should still look like bitchord to everyone
     * else on Discord.
     */
    private fun appName(): String =
        context.getString(R.string.app_name).removeSuffix(" Dev")

    companion object {
        private const val SPOTIFY_CARD_TTL_MS = 30 * 60_000L

        fun watchUrl(song: Song): String =
            "https://music.youtube.com/watch?v=${song.videoId}"

        /**
         * Resolves template variables in text.
         * Supported: {song_name}, {artist_name}, {album_name}
         */
        fun resolveVariables(text: String, song: Song): String {
            return text
                .replace("{song_name}", song.title)
                .replace("{artist_name}", song.artist)
                .replace("{album_name}", song.albumName ?: "")
        }
    }
}
