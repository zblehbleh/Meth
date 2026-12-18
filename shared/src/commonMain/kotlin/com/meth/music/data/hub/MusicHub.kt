package com.meth.music.data.hub

import com.meth.music.data.model.Capability
import com.meth.music.data.model.Provider
import com.meth.music.data.model.Song
import com.meth.music.data.model.can
import com.meth.music.data.model.idOn
import com.meth.music.data.model.other
import com.meth.music.data.model.provider
import com.meth.music.data.settings.HomeSource
import com.meth.music.data.settings.PlayFrom
import com.meth.music.data.settings.SourceSettings
import com.meth.music.data.settings.UpNextSource

/**
 * Kilex Music: the hub — every "who answers?" and "where does it go?" decision, in one place.
 *
 * Screens and the player ask the hub instead of picking a service themselves, so a change in
 * Settings → Sources changes the whole app without touching a screen.
 *
 * Every answer is a plain, instant decision: no network, no disk, no locks. It is safe to call
 * from a composable or the player thread as often as needed. Fetching data stays in each
 * service's own code (BitChord's `YtMusicRepository`, an installed extension); the hub only says
 * which of them to call and where a write lands.
 *
 * @param settings the listener's Sources settings, read at each call (they can change).
 * @param signedIn whether a service has an account signed in right now.
 */
class MusicHub(
    private val settings: () -> SourceSettings,
    private val signedIn: (Provider) -> Boolean,
) {
    /** The main account if it is signed in, otherwise the other service (YouTube works signed out). */
    fun mainAccount(): Provider {
        val main = settings().mainAccount
        return if (main == Provider.EXTENSION && !signedIn(Provider.EXTENSION)) Provider.YOUTUBE_MUSIC else main
    }

    /**
     * Who fills Home, in the order their rows go on screen. "Both" puts the main account first.
     * An extension needs a connected account; YouTube Music's Home works signed out, so the list is
     * never empty.
     */
    fun homeProviders(): List<Provider> {
        val wanted = when (settings().home) {
            HomeSource.EXTENSIONS -> listOf(Provider.EXTENSION)
            HomeSource.YOUTUBE_MUSIC -> listOf(Provider.YOUTUBE_MUSIC)
            HomeSource.BOTH -> mainAccount().let { listOf(it, it.other!!) }
        }
        return wanted.filter(::usable).ifEmpty { listOf(Provider.YOUTUBE_MUSIC) }
    }

    /** Who picks the next songs when the queue runs out. */
    fun upNextProvider(): Provider {
        val wanted = when (settings().upNext) {
            UpNextSource.EXTENSION -> Provider.EXTENSION
            UpNextSource.YOUTUBE_MUSIC -> Provider.YOUTUBE_MUSIC
            UpNextSource.MAIN_ACCOUNT -> mainAccount()
        }
        return if (usable(wanted)) wanted else Provider.YOUTUBE_MUSIC
    }

    /** Where a song's sound is tried, in order. Only services that have this song are listed. */
    fun playbackOrder(song: Song): List<Provider> {
        if (song.provider == Provider.DEVICE) return listOf(Provider.DEVICE)
        val order = when (settings().playFrom) {
            PlayFrom.YOUTUBE -> listOf(Provider.YOUTUBE_MUSIC, Provider.EXTENSION)
            PlayFrom.EXTENSION -> listOf(Provider.EXTENSION, Provider.YOUTUBE_MUSIC)
        }
        return order.filter { song.idOn(it) != null && usable(it) }
    }

    /**
     * Where a like goes: the main account, plus the other one when "copy likes" is on. A song
     * the main account doesn't have is liked where it is, rather than not at all.
     */
    fun likeTargets(song: Song): List<Provider> = accountTargets(song, Capability.LIKE)

    /** Where following an artist goes: the same rule as a like. */
    fun followTargets(artistOn: Set<Provider>): List<Provider> =
        targets(Capability.FOLLOW_ARTIST) { it in artistOn }

    /**
     * "Not interested": the song is always hidden in the app (the local block list); the
     * service that suggested it is told too, when that service can learn from it.
     */
    fun notInterestedTargets(song: Song): NotInterested {
        val from = song.provider
        val remote = from.takeIf {
            it.can(Capability.DISLIKE) && writable(it) && song.idOn(it) != null
        }
        return NotInterested(hideLocally = true, tell = remote)
    }

    /**
     * Whether [song] can go into a playlist kept by [playlistOn]: the playlist decides where the
     * write goes, and the song needs an id there. A phone playlist takes anything.
     */
    fun canAddToPlaylist(song: Song, playlistOn: Provider): Boolean = when (playlistOn) {
        Provider.DEVICE -> true
        else -> writable(playlistOn) && song.idOn(playlistOn) != null
    }

    /** Where a play is recorded, besides the phone's own history (always). */
    fun historyTargets(song: Song, playedOn: Provider): List<Provider> = buildList {
        if (playedOn == Provider.YOUTUBE_MUSIC && signedIn(Provider.YOUTUBE_MUSIC)) add(Provider.YOUTUBE_MUSIC)
        val toSpotify = playedOn == Provider.EXTENSION ||
            (settings().sendListens && song.idOn(Provider.EXTENSION) != null)
        if (toSpotify && signedIn(Provider.EXTENSION)) add(Provider.EXTENSION)
    }

    /** Whether to show something that needs [capability] on [provider] (a button, a section). */
    fun shows(provider: Provider, capability: Capability): Boolean = provider.can(capability) && usable(provider)

    private fun accountTargets(song: Song, capability: Capability): List<Provider> =
        targets(capability) { song.idOn(it) != null }

    /**
     * The main account when it can take the action, or the other service instead when it
     * can't (the action is saved somewhere rather than lost). Liking on both is Sources →
     * "Liked songs go to" → Both.
     */
    private fun targets(capability: Capability, has: (Provider) -> Boolean): List<Provider> {
        val ok = { p: Provider -> has(p) && writable(p) && p.can(capability) }
        val main = settings().mainAccount
        val other = main.other
        return buildList {
            if (ok(main)) add(main)
            if (other != null && isEmpty() && ok(other)) add(other)
        }
    }

    /** A service the app can talk to now. YouTube Music and the phone always; Spotify signed in. */
    private fun usable(provider: Provider): Boolean = when (provider) {
        Provider.EXTENSION -> signedIn(Provider.EXTENSION)
        Provider.YOUTUBE_MUSIC, Provider.DEVICE -> true
    }

    /** A service an action can be saved to: it needs a signed-in account (the phone always). */
    private fun writable(provider: Provider): Boolean =
        provider == Provider.DEVICE || signedIn(provider)

    /** What "Not interested" does: [hideLocally] always, and [tell] the suggesting service if it learns. */
    data class NotInterested(val hideLocally: Boolean, val tell: Provider?)
}
