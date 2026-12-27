package com.meth.music.extension

import android.content.Context
import android.net.ConnectivityManager
import androidx.media3.common.Player
import com.meth.music.R
import com.meth.music.data.NerdStats
import com.meth.music.data.model.Provider
import com.meth.music.data.settings.AppSettings
import com.meth.music.playback.toSong
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

/**
 * METH: tells the extension that sends listens (Spotify) what plays now, so the listen reaches
 * the service's history. The playback service calls [onPlayer] on every song change, play, pause,
 * seek and speed change of the player heard. Sending follows the listener's settings and
 * uses the actual play state at every speed.
 *
 * The app only says what plays; the extension does the rest in its own time (rule 2 and 3).
 */
object ListenMirror {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val wanted = MutableStateFlow<ListenState?>(null)
    @Volatile private var raw: ListenState? = null
    /** The song the last [raw] state came from, so a sent listen keeps its artwork and album. */
    @Volatile private var rawSong: com.meth.music.data.model.Song? = null
    @Volatile private var context: Context? = null
    /** The song last put on the Sent list, so one play is listed once. */
    @Volatile private var lastListed: String? = null

    /** METH: the id of the song the heard player is on, for [com.meth.music.data.sources.ExtensionPlayback.awaitHeard]. */
    val current = MutableStateFlow<String?>(null)

    init {
        // Replay the current song whenever the extension loads, reconnects or updates:
        // a state emitted before the extension was serving was previously dropped for good.
        scope.launch {
            combine(wanted, ExtensionHost.extensions) { state, extensions -> state to extensions }
                .collect { (state, extensions) ->
                    val extension = extensions.firstOrNull { it.connected && it.has(ExtensionFeature.LISTENS) }
                        ?: return@collect
                    ExtensionCalls.listen(extension, state)
                    // METH: the Sent list: a song is listed once, the first time it is sent playing.
                    val ctx = context
                    if (state != null && state.playing && ctx != null && state.key != lastListed) {
                        lastListed = state.key
                        val song = rawSong
                        SentListens.add(
                            ctx,
                            state.title,
                            state.artist,
                            trackId = state.serviceId,
                            art = song?.thumbnailUrl,
                            album = song?.albumName,
                            durationText = song?.durationText,
                            origin = song?.origin?.name,
                            atMs = state.atMs,
                        )
                    }
                }
        }
    }

    /**
     * METH: whether Spotify is hearing the song now (Send listens is sending it, playing). Spotify
     * then shows it as played, and Discord as its own Spotify card ([com.meth.music.data.discord.DiscordRPC]).
     */
    fun spotifyHearsNow(): Boolean =
        wanted.value?.playing == true && ExtensionHost.serving(ExtensionFeature.LISTENS).isNotEmpty()

    /**
     * METH: whether the Spotify extension is actually playing the current song on its mirror now,
     * not merely configured to send it. Only then can Discord draw Spotify's own card for it.
     */
    suspend fun spotifySendsNow(): Boolean {
        if (!spotifyHearsNow()) return false
        val extension = ExtensionHost.serving(ExtensionFeature.LISTENS).firstOrNull() ?: return false
        val status = ExtensionCalls.listenStatus(extension, 2_000L) ?: return false
        return status.startsWith("Sending")
    }

    /** Main thread: reads [player] (the one heard). */
    fun onPlayer(context: Context, player: Player) {
        this.context = context.applicationContext
        val item = player.currentMediaItem
        current.value = item?.mediaId
        val song = item?.toSong()
        // An initial buffer is not a pause request. Keep the mirror quiet
        // until playback starts or the listener explicitly pauses it.
        if (song != null && player.playWhenReady && player.playbackState == Player.STATE_BUFFERING &&
            player.currentPosition <= 3_000L
        ) return
        if (song?.videoId != raw?.key) lastListed = null
        rawSong = song
        raw = song?.let {
            ListenState(
                key = it.videoId,
                serviceId = com.meth.music.data.sources.ExtensionPlayback.markedTrack(it.videoId)
                    ?: it.externalId?.takeIf { _ -> it.origin == Provider.EXTENSION }
                    // METH: a local file's Spotify song, picked by hand (no search then).
                    ?: LocalSpotifyMatch.pickFor(it)?.id,
                title = it.title,
                artist = it.artist,
                durationMs = player.duration.takeIf { d -> d > 0 } ?: 0L,
                positionMs = player.currentPosition.coerceAtLeast(0),
                playing = player.isPlaying,
                atMs = System.currentTimeMillis(),
            )
        }
        publish()
    }

    /** Nothing plays any more (the service is going). */
    fun stop() {
        raw = null
        rawSong = null
        current.value = null
        publish()
    }

    /** Settings changed: send what plays, or stop sending. */
    fun publish() {
        val state = raw
        // A song heard from the extension's own audio is followed whatever "Send listens" says
        // only while the service must play it on its side to hand METH the audio (Free, where an
        // ad may come first). On Premium the file comes on its own (loadsAhead), so "Send listens"
        // and "Only on Wi-Fi" decide, as for every other song.
        val heard = com.meth.music.data.sources.ExtensionPlayback.isHeard(state?.key) &&
            !com.meth.music.data.sources.ExtensionPlayback.loadsAhead()
        val allowed = heard || AppSettings.sendListens.value &&
            !(AppSettings.sendListensWifiOnly.value && metered())
        wanted.value = if (allowed) state else null
        NerdStats.listenLine.value = lineFor(state, allowed)
    }

    /** METH: Stats for nerds' line: what goes to the service's history for this song, and why not. */
    private fun lineFor(state: ListenState?, allowed: Boolean): String? {
        val ctx = context ?: return null
        val extension = ExtensionHost.serving(ExtensionFeature.LISTENS).firstOrNull() ?: return null
        state ?: return null
        val name = extension.name
        val id = when {
            !AppSettings.sendListens.value && !allowed -> R.string.meth_nerd_listen_off
            !allowed -> R.string.meth_nerd_listen_mobile
            !state.playing -> R.string.meth_nerd_listen_paused
            else -> R.string.meth_nerd_listen_sending
        }
        return ctx.getString(id, name)
    }

    private fun metered(): Boolean {
        val cm = context?.getSystemService(ConnectivityManager::class.java) ?: return false
        return cm.isActiveNetworkMetered
    }
}
