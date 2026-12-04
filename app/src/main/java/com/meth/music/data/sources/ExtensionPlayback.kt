package com.meth.music.data.sources

import android.net.Uri
import com.meth.music.data.model.Song
import com.meth.music.data.model.isMatchMissing
import com.meth.music.data.model.isUnresolvedSpotify
import com.meth.music.extension.ListenMirror
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * METH: songs that only the extension's service has (Spotify songs with no YouTube Music
 * match), played in METH from [ExtensionSource] when "Play songs YouTube doesn't have" is on.
 */
object ExtensionPlayback {

    /** Whether a song YouTube Music lacks can play from the extension now. */
    fun available(): Boolean =
        SourceRegistry.extensionAudio()?.enabled == true && ExtensionSource.audioExtension() != null

    /**
     * METH: a Spotify song as its own row: it plays Spotify's audio, with no YouTube Music search
     * (Spotify songs play from Spotify, YouTube songs from YouTube). Null when Spotify's audio
     * can't play now (no extension): then the row is matched to YouTube Music as before.
     */
    fun direct(song: Song): Song? = if (playsDirect()) playable(song, noMatch = true) else null

    /**
     * METH: whether Spotify songs play Spotify's own audio now: Settings → Sources says so (the
     * default) and the extension can play. Off, they are matched to YouTube Music first.
     */
    fun playsDirect(): Boolean =
        com.meth.music.data.settings.AppSettings.sourceSettings.value.spotifySongsDirect && installed()

    /**
     * METH: a Spotify extension is added and its source is on, connected right now or not. Rows are
     * made Spotify songs on this alone, so a list drawn while the extension is (re)connecting is
     * never matched to YouTube Music and greyed; its first play just waits for the extension.
     */
    fun installed(): Boolean =
        SourceRegistry.extensionAudio()?.enabled == true &&
            com.meth.music.extension.ExtensionHost.extensions.value.any { it.has(com.meth.music.extension.ExtensionFeature.AUDIO) }

    /** Whether [song] is a Spotify song that plays Spotify's own audio ([direct]). */
    fun isDirect(song: Song): Boolean {
        val (configId, _) = SourceRegistry.parseTrackKey(song.videoId) ?: return false
        return SourceRegistry.config(configId)?.kind == SourceKind.EXTENSION
    }

    /**
     * METH: the YouTube Music copy of a Spotify song ([isDirect]), searched now. Used only where
     * YouTube's copy is needed: the listener picks YouTube in "Play from", downloads the song
     * (Spotify's audio is locked to Spotify), or opens its story (Related is YouTube Music's).
     * Null when YouTube Music has no copy.
     */
    suspend fun youtubeCopy(song: Song): Song? {
        val id = song.externalId ?: return null
        val ms = song.durationText?.split(':')?.mapNotNull { it.toIntOrNull() }?.fold(0) { t, p -> t * 60 + p }?.times(1000) ?: 0
        val track = com.meth.music.data.spotify.SpotifyTrack(id, song.title, song.artist, song.albumName, ms, song.thumbnailUrl)
        return runCatching { com.meth.music.data.spotify.SpotifyImporter.matchTrack(track, retryMissing = true) }.getOrNull()
            ?.copy(externalId = id, origin = com.meth.music.data.model.Provider.EXTENSION)
    }

    /**
     * How long the player waits for a Spotify song on a Free account: Spotify may play an ad
     * first (heard in full), and the song starts after it.
     */
    const val HEARD_WAIT_MS = 100_000L

    /**
     * [song] as a queue entry that plays from the extension, when it is a Spotify row with no
     * YouTube Music match and [available]; null otherwise (it stays unplayable, as before).
     */
    fun playable(song: Song, noMatch: Boolean = false): Song? {
        if (!song.isMatchMissing && !noMatch) return null
        val id = song.externalId ?: return null
        val config = SourceRegistry.extensionAudio()?.takeIf { it.enabled } ?: return null
        // A direct row only needs the extension added (see [installed]); a matched one that missed
        // plays from Spotify only when it can right now.
        if (if (noMatch) !installed() else ExtensionSource.audioExtension() == null) return null
        return song.copy(videoId = SourceRegistry.trackKey(config.id, id))
    }

    /**
     * A list's songs as they can be queued: Spotify rows not matched to YouTube play from the
     * extension when [available] (METH: Spotify songs play from Spotify); without it they are
     * left out, as before.
     */
    fun queueable(songs: List<Song>): List<Song> {
        if (songs.none { it.isUnresolvedSpotify }) return songs
        val on = available()
        val direct = playsDirect()
        return songs.mapNotNull { song ->
            when {
                !song.isUnresolvedSpotify -> song
                on || direct -> playable(song, noMatch = direct)
                else -> null
            }
        }
    }

    private val scope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.IO)
    private val asked = java.util.Collections.synchronizedSet(LinkedHashSet<String>())

    /** METH: asks the extension to get [trackId] ready ahead; once per song a session. */
    fun prepare(trackId: String) {
        if (!asked.add(trackId)) return
        val extension = ExtensionSource.audioExtension() ?: return
        scope.launch {
            com.meth.music.extension.ExtensionCalls.drmPrepare(extension, trackId)
            // A CDN link lasts a day; asked again after that.
            kotlinx.coroutines.delay(PREPARE_FORGET_MS)
            asked.remove(trackId)
        }
    }

    private const val PREPARE_FORGET_MS = 6 * 60 * 60_000L

    private val _premium = kotlinx.coroutines.flow.MutableStateFlow<Boolean?>(null)
    /**
     * METH: whether the listener's Spotify is Premium (asked of the extension, never set by hand);
     * null until known. Premium and Free songs both load ahead ([loadsAhead]).
     */
    val premium: kotlinx.coroutines.flow.StateFlow<Boolean?> = _premium

    @Volatile private var premiumAskedAt = 0L

    /**
     * Asks the extension again (at most every few minutes). Premium loads Spotify songs ahead;
     * Free loads them ahead too, at 128 kbit/s.
     */
    fun refreshPremium(force: Boolean = false) {
        val now = System.currentTimeMillis()
        if (!force && now - premiumAskedAt < PREMIUM_ASK_MS) return
        premiumAskedAt = now
        scope.launch {
            // Not loaded or connected yet (the app is starting): asked again when it is.
            val extension = ExtensionSource.audioExtension() ?: run { premiumAskedAt = 0L; return@launch }
            val answer = com.meth.music.extension.ExtensionCalls.premium(extension)
            com.meth.music.data.TrackLog.i("Kilex", "Spotify account is ${when (answer) { true -> "Premium"; false -> "Free"; null -> "unknown" }}")
            if (answer == null) { premiumAskedAt = 0L; return@launch }
            _premium.value = answer
        }
    }

    private const val PREMIUM_ASK_MS = 5 * 60_000L

    /** Always false since D41 ("Play from" is for one song); kept so old marked queue items fall back to YouTube. */
    fun playsFromExtension(): Boolean =
        com.meth.music.data.settings.AppSettings.sourceSettings.value.playFrom == com.meth.music.data.settings.PlayFrom.EXTENSION

    /** Saves the listener's pick: Spotify for every song from now on, or back to YouTube. */
    fun playFromExtension(on: Boolean) {
        val settings = com.meth.music.data.settings.AppSettings.sourceSettings.value
        val want = if (on) com.meth.music.data.settings.PlayFrom.EXTENSION else com.meth.music.data.settings.PlayFrom.YOUTUBE
        if (settings.playFrom != want) com.meth.music.data.settings.AppSettings.setSourceSettings(settings.copy(playFrom = want))
        // Turned off: marked songs still in the queue play from YouTube (the player checks).
        if (!on) marked.clear()
    }

    /** Whether songs should be played from Spotify now: picked (Free or Premium), and it can play. */
    fun stickToExtension(): Boolean = playsFromExtension() && available()

    // ---- METH: a YouTube song marked to play from Spotify (Premium pick, found ahead) ----

    /** The playback URI's marks: which source and which of its songs to play instead. */
    const val PICK_SOURCE = "xs"
    const val PICK_TRACK = "xt"

    /** Queue entries (YouTube ids) marked to play from Spotify, with the Spotify song id. */
    private val marked = java.util.concurrent.ConcurrentHashMap<String, String>()

    /** [uri] with the marks that make it open Spotify's copy ([trackId]) when it is heard. */
    fun mark(uri: Uri, mediaId: String, configId: String, trackId: String): Uri {
        marked[mediaId] = trackId
        return uri.buildUpon()
            .appendQueryParameter(PICK_SOURCE, configId)
            .appendQueryParameter(PICK_TRACK, trackId)
            .build()
    }

    /** The (source, song) a marked URI asks for; null for any other URI. */
    fun pickIn(uri: Uri): Pair<String, String>? {
        if (uri.authority == "source" || uri.authority == "extension") return null
        val configId = uri.getQueryParameter(PICK_SOURCE) ?: return null
        val trackId = uri.getQueryParameter(PICK_TRACK) ?: return null
        return configId to trackId
    }

    /** The Spotify song a marked queue entry plays, if it is marked. */
    fun markedTrack(mediaId: String?): String? = mediaId?.let(marked::get)

    fun unmark(mediaId: String) { marked.remove(mediaId) }

    /** Waits until [mediaId] is the song being heard (never earlier: Spotify plays it once asked). */
    suspend fun awaitHeardId(mediaId: String) {
        if (loadsAhead()) return
        ListenMirror.current.first { it == mediaId }
    }

    /**
     * Whether Spotify songs load ahead like any other (Premium, and an extension that hands over
     * the file without playing it: 1.20 on). Then nothing waits to be heard: the song starts on
     * Spotify's side when ListenMirror says it is heard. Free accounts too (128 kbit/s).
     */
    fun loadsAhead(): Boolean {
        // METH: Free too (as Melo does): the extension hands Free accounts the 128 kbit/s file.
        val version = ExtensionSource.audioExtension()?.info?.version ?: return false
        // Since the extension took the app's number (0.0.2 and on) it is newer than 1.20, not older.
        return version.startsWith("0.") || versionAtLeast(version, 1, 20)
    }

    private fun versionAtLeast(version: String, major: Int, minor: Int): Boolean {
        val parts = version.split('.').map { it.takeWhile(Char::isDigit).toIntOrNull() ?: 0 }
        val a = parts.getOrElse(0) { 0 }
        val b = parts.getOrElse(1) { 0 }
        return a > major || (a == major && b >= minor)
    }

    /** Spotify files opened for METH's player (link -> song id), for a swap that marks the playing song. */
    private val openedFiles = object : LinkedHashMap<String, String>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, String>?) = size > 50
    }

    fun opened(url: String, trackId: String) { synchronized(openedFiles) { openedFiles[url] = trackId } }

    /** The Spotify song behind file link [url], if METH opened it. */
    fun openedTrack(url: String): String? = synchronized(openedFiles) { openedFiles[url] }

    /** Marks the playing queue entry as Spotify's [trackId] (after a swap), so it is followed there. */
    fun markPlaying(mediaId: String, trackId: String) { marked[mediaId] = trackId }

    /** Whether [key] (a queue entry's id) plays from the extension's audio. */
    fun isHeard(key: String?): Boolean {
        if (key != null && marked.containsKey(key) && stickToExtension()) return true
        val (configId, _) = key?.let(SourceRegistry::parseTrackKey) ?: return false
        return SourceRegistry.config(configId)?.kind == SourceKind.EXTENSION
    }

    /**
     * Holds the player's read of an extension song until it is the song playing: asking the
     * extension makes the service play it on its side, which must never happen early (ExoPlayer
     * prepares the next song well before it starts). A skip interrupts the wait.
     */
    suspend fun awaitHeard(mediaId: String, uri: Uri) {
        val configId = uri.getQueryParameter("s") ?: return
        if (SourceRegistry.config(configId)?.kind != SourceKind.EXTENSION) return
        // Premium with a 1.20 extension: loaded ahead like any song (nothing plays on Spotify yet).
        if (loadsAhead()) return
        // While it waits (it is the next song), the file is looked up, so it starts at once.
        uri.getQueryParameter("t")?.let(::prepare)
        ListenMirror.current.first { it == mediaId }
    }
}
