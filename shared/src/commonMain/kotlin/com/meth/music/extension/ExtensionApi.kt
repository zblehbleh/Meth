package com.meth.music.extension

import kotlinx.serialization.Serializable

/*
 * Kilex Music: the contract between the app and an installed extension.
 *
 * The app has slots — rows on Home, items in the Library, a page of songs, one song — and an
 * extension fills the ones it wants. Nothing in the app names a service: everything it shows
 * from an extension arrives through these shapes, labelled with the name the extension gives.
 * With no extension installed the slots stay empty and the app is exactly METH.
 *
 * The app finds the songs' YouTube Music versions itself (see the host's matcher); an
 * extension only says what the songs are.
 *
 * An extension is a signed file (.kxt) the listener adds in Settings → Extensions; its entry
 * class implements [ExtensionService] with a no-argument constructor, and runs inside the app,
 * using the app's own libraries.
 */

/** Raised when an extension speaks a newer contract than the app; the app then leaves it off. */
const val EXTENSION_API_VERSION = 1

/** What an extension is and which slots it fills. */
@Serializable
data class ExtensionInfo(
    /** Stable, reverse-domain: `app.kilex.extension.spotify`. */
    val id: String,
    /** Shown in the app as the source of what it adds: "Spotify". */
    val name: String,
    val version: String,
    val apiVersion: Int = EXTENSION_API_VERSION,
    val features: Set<ExtensionFeature> = emptySet(),
)

@Serializable
enum class ExtensionFeature {
    /** Rows for Home: mixes, made-for-you playlists, shortcuts. */
    HOME,

    /** The account's playlists and saved albums, for the Library. */
    LIBRARY,

    /** The songs on a playlist or album card it gave. */
    PAGES,

    /** Moods and genres to browse ("Workout", "Chill"), each a page of rows. */
    MOODS,

    /** Searching the service: songs, albums, artists and playlists. */
    SEARCH,

    /** Kilex: changing the account — liking songs, saving playlists and albums, adding to playlists. */
    EDIT,

    /** Kilex: a radio of songs like one song, for the queue. */
    RADIO,

    /** Sends what METH plays to the service's own history ([ExtensionService.listen]). */
    LISTENS,

    /** METH: plays the service's own (DRM-locked) audio of a song in METH ([ExtensionService.drmAudio]). */
    AUDIO,
}

/** One mood or genre to browse; [id] is handed back to [ExtensionService.mood]. */
@Serializable
data class ExtMood(
    val id: String,
    val title: String,
    val imageUrl: String? = null,
    /** "#1E3264": the colour the service gives it, when it gives one. */
    val color: String? = null,
)

/** What a search is for; null asks for a little of everything. */
@Serializable
enum class SearchKind { SONGS, ALBUMS, ARTISTS, PLAYLISTS, /** METH: people's profiles. */ PROFILES }

/** A search's answer: songs, and cards (albums, artists, playlists) best first. */
@Serializable
data class ExtSearch(
    val songs: List<ExtSong> = emptyList(),
    val cards: List<ExtCard> = emptyList(),
)

/** Whether the extension is ready: connected to its account, or waiting to be set up. */
@Serializable
data class ExtensionStatus(
    val connected: Boolean,
    /** The account's name, when connected and known. */
    val account: String? = null,
    /** When not connected: what the listener does to connect ("Sign in to Spotify in Settings → Accounts"). */
    val hint: String? = null,
)

@Serializable
enum class CardKind {
    PLAYLIST,
    ALBUM,
    ARTIST,
    SONG,
    /** METH: a podcast. Its page's songs are episodes, played from [ExtensionService.audioUrl]. */
    SHOW,
    /** METH: a person's profile, opened with [ExtensionService.profile]. */
    PROFILE,
}

/** One thing on a row or in the Library, as the extension knows it. */
@Serializable
data class ExtCard(
    /** The extension's own id for it; handed back to [ExtensionService.page] or [ExtensionService.song]. */
    val id: String,
    val kind: CardKind,
    val title: String,
    val subtitle: String = "",
    val imageUrl: String? = null,
    /** A playlist the signed-in account made: theirs to rename, delete and add to or take songs out of. */
    val mine: Boolean = false,
)

@Serializable
enum class RowStyle {
    /** Square cards in one scrolling row. */
    CARDS,

    /** Short tiles two to a line: shortcuts to what was played lately. */
    TILES,

    /** Round pictures: artists. */
    ROUND,
}

/** One Home row. */
@Serializable
data class ExtRow(
    /** Stable across days, so Customise Home remembers where the listener put it. */
    val id: String,
    val title: String,
    val style: RowStyle = RowStyle.CARDS,
    val cards: List<ExtCard>,
)

/** One song, as much as the app needs to find and show it. */
@Serializable
data class ExtSong(
    val id: String,
    val title: String,
    val artist: String,
    val album: String? = null,
    val durationMs: Int = 0,
    val imageUrl: String? = null,
)

/** A page of songs behind a playlist or album card; [next] asks for the rest. */
@Serializable
data class ExtPage(
    val title: String,
    val subtitle: String = "",
    val imageUrl: String? = null,
    val songs: List<ExtSong>,
    val next: String? = null,
)

/**
 * What an extension answers. The app calls these on a background thread; each may take a
 * network round trip. A slot the extension doesn't fill answers empty.
 */
interface ExtensionService {
    suspend fun info(): ExtensionInfo
    suspend fun status(): ExtensionStatus
    suspend fun home(): List<ExtRow> = emptyList()
    suspend fun library(): List<ExtCard> = emptyList()
    suspend fun page(card: ExtCard, cursor: String?): ExtPage? = null
    suspend fun song(id: String): ExtSong? = null

    /** Its moods and genres, with [ExtensionFeature.MOODS]. */
    suspend fun moods(): List<ExtMood> = emptyList()

    /** One mood's rows. */
    suspend fun mood(id: String): List<ExtRow> = emptyList()

    /** With [ExtensionFeature.SEARCH]: what [query] finds, of [kind] (null: everything). */
    suspend fun search(query: String, kind: SearchKind?): ExtSearch? = null

    /** With [ExtensionFeature.SEARCH]: what the service suggests while [query] is being typed. */
    suspend fun suggestions(query: String): List<String> = emptyList()

    /** With [ExtensionFeature.EDIT]: songs [songIds] liked, or un-liked. True when it took. */
    suspend fun like(songIds: List<String>, liked: Boolean): Boolean = false

    /** With [ExtensionFeature.EDIT]: whether each of [songIds] is liked, in order; empty when unknown. */
    suspend fun liked(songIds: List<String>): List<Boolean> = emptyList()

    /** With [ExtensionFeature.EDIT]: [card] (a playlist, album or artist) saved to the library, or taken out. */
    suspend fun save(card: ExtCard, saved: Boolean): Boolean = false

    /** With [ExtensionFeature.EDIT]: [songIds] added to the end of the account's playlist [playlistId]. */
    suspend fun addToPlaylist(playlistId: String, songIds: List<String>): Boolean = false

    /** With [ExtensionFeature.EDIT]: one copy of each of [songIds] taken out of the account's playlist [playlistId]. */
    suspend fun removeFromPlaylist(playlistId: String, songIds: List<String>): Boolean = false

    /** With [ExtensionFeature.EDIT]: the account's playlist [playlistId] renamed to [name]. */
    suspend fun renamePlaylist(playlistId: String, name: String): Boolean = false

    /** METH, with [ExtensionFeature.EDIT]: the account's playlist [playlistId] given the cover [jpegBase64] (a JPEG, base64, under 256 KB). */
    suspend fun setPlaylistCover(playlistId: String, jpegBase64: String): Boolean = false

    /**
     * METH: a fresh link to the audio of [songId], an episode of a [CardKind.SHOW] page. These
     * play from the service's own file, not a YouTube Music match. Null when there is none
     * (a show only the service may play).
     */
    suspend fun audioUrl(songId: String): String? = null

    /** With [ExtensionFeature.EDIT]: a new playlist [name] in the account, holding [songIds]. Its card, or null. */
    suspend fun createPlaylist(name: String, songIds: List<String>): ExtCard? = null

    /** With [ExtensionFeature.EDIT]: the playlist [playlistId] taken out of the account's library (deleted, if it made it). */
    suspend fun deletePlaylist(playlistId: String): Boolean = false

    /** With [ExtensionFeature.EDIT]: the id of every liked song, newest first; null when unknown. Cheap: ids only. */
    suspend fun likedSongIds(): List<String>? = null

    /** With [ExtensionFeature.RADIO]: songs like [songId], to play after it. */
    suspend fun radio(songId: String): List<ExtSong> = emptyList()

    /**
     * METH: with [ExtensionFeature.RADIO]: songs that would fit [playlistId] (one of the account's
     * own), as the service's app suggests under it; none of [skipIds]. Empty when it has none.
     */
    suspend fun playlistSuggestions(playlistId: String, skipIds: List<String>, limit: Int): List<ExtSong> = emptyList()

    /**
     * METH: the profile pictures of the people of the playlist [playlistId], owner first, then
     * those who can add to it (a blank one for someone with no picture). Empty when it is
     * nobody's but its owner's, or unknown.
     */
    suspend fun playlistFaces(playlistId: String): List<String> = emptyList()

    /**
     * With [ExtensionFeature.EDIT]: a link to send a friend, as the service's own app makes it.
     * [InviteKind.SHARED_PLAYLIST] first makes a new playlist [name] that whoever opens the link
     * can add to; [InviteKind.BLEND] ignores [name]. Null when the service refused.
     */
    suspend fun invite(kind: InviteKind, name: String): String? = null

    /** METH: everything the service says about an artist, for the artist page; null when unknown. */
    suspend fun artist(id: String): ExtArtist? = null

    /** METH: how many times each song was played on the service, in the same order; -1 where unknown. */
    suspend fun plays(songIds: List<String>): List<Long> = emptyList()

    /** METH: a person's profile; [userId] null is the signed-in account's own. */
    suspend fun profile(userId: String?): ExtProfile? = null

    /** METH: the people following [userId] ([followers] true) or the people they follow, as [CardKind.PROFILE] cards. */
    suspend fun people(userId: String, followers: Boolean): List<ExtCard> = emptyList()

    /** METH: follows (or stops following) an artist or a person. False when refused. */
    suspend fun follow(card: ExtCard, follow: Boolean): Boolean = false

    /** METH: blocks (or unblocks) a person. False when refused. */
    suspend fun block(userId: String, blocked: Boolean): Boolean = false

    /** METH: the service's own radio of a song or artist, as a playlist card to open; null when it has none. */
    suspend fun radioCard(kind: CardKind, id: String): ExtCard? = null

    /** METH: the service's link to share for a card or a song ([CardKind.SONG]); null when it has none. */
    suspend fun link(kind: CardKind, id: String): String? = null

    /**
     * METH: what METH plays now ([state]), or null when nothing plays or the listener turned
     * "Send listens" off. The extension sends it to its service's history in its own time;
     * this returns at once. Called on every song change, play, pause, seek.
     */
    suspend fun listen(state: ListenState?) {}

    /** METH: one line on what the last [listen] did ("Sending: Song"), for Settings. */
    suspend fun listenStatus(): String? = null

    /**
     * METH: the account's own recently played tracks, newest first, for the History page.
     * Null when this extension does not expose its account history; empty when it has none yet.
     */
    suspend fun history(): List<ExtSong>? = null

    /**
     * METH: what the people the account follows are listening to, latest first (Quackify's
     * Friend Activity). Null when the service did not answer, empty when nobody shares activity.
     */
    suspend fun friendActivity(): List<ExtFriendActivity>? = null

    /**
     * METH: the service's own audio for song [songId], to play in METH now: a Widevine-locked
     * file the player opens, unlocked with [drmLicence]. Asked only when the song is about to be
     * heard. Null when the service won't play it now (an ad is due, or no file).
     */
    suspend fun drmAudio(songId: String): ExtAudio? = null

    /**
     * METH: gets song [songId]'s locked audio ready before it is heard (its file looked up), with
     * nothing played on the service, so [drmAudio] answers at once when the song starts.
     */
    suspend fun drmPrepare(songId: String) {}

    /**
     * METH: on the service's paid tier only, song [songId]'s locked file for METH's player to
     * load ahead like any next song, with nothing played on the service. It starts there when
     * [listen] says the song is heard. Null when the file must wait to be heard ([drmAudio]).
     */
    suspend fun drmFile(songId: String): ExtAudio? = null

    /** METH: whether the listener's account is the service's paid tier (no ads); null when unknown. */
    suspend fun premium(): Boolean? = null

    /** METH: the Widevine licence for a challenge from METH's player ([drmAudio]'s file). */
    suspend fun drmLicence(challenge: ByteArray): ByteArray? = null

    /** METH: the licence server's Widevine certificate (privacy mode), or null for none. */
    suspend fun drmCertificate(): ByteArray? = null
}

/** METH: a song's locked audio from the service ([ExtensionService.drmAudio]). */
@Serializable
data class ExtAudio(
    /** The file's links, best first; the next is tried when one fails. */
    val urls: List<String>,
    val headers: Map<String, String> = emptyMap(),
    val durationMs: Long = 0,
    /** "aac", "mp3"... as the file is. */
    val codec: String = "aac",
    val kbps: Int? = null,
) {
    /** Optional seek table for progressive playback. Older extensions can omit it. */
    var ranges: ExtAudioRanges? = null
}

@Serializable
data class ExtAudioRanges(val length: Long, val fragmentStarts: List<Long>)

/** METH: an artist as the service shows it (see [ExtensionService.artist]). */
@Serializable
data class ExtArtist(
    val id: String,
    val name: String,
    val imageUrl: String? = null,
    val verified: Boolean = false,
    val monthlyListeners: Long? = null,
    val followers: Long? = null,
    val about: String? = null,
    /** Popular songs, best first, and how many plays each has ([plays], same order; -1 unknown). */
    val topSongs: List<ExtSong> = emptyList(),
    val plays: List<Long> = emptyList(),
    val latest: ExtCard? = null,
    val albums: List<ExtCard> = emptyList(),
    val singles: List<ExtCard> = emptyList(),
    val compilations: List<ExtCard> = emptyList(),
    val appearsOn: List<ExtCard> = emptyList(),
    val related: List<ExtCard> = emptyList(),
    /** Where the artist ranks in the account's own top artists, and over which window ([rankWindow]: 0 = 4 weeks, 1 = 6 months, 2 = a year). */
    val rank: Int? = null,
    val rankWindow: Int? = null,
    val following: Boolean = false,
)

/** METH: a person's profile (see [ExtensionService.profile]). */
@Serializable
data class ExtProfile(
    val id: String,
    val name: String,
    val imageUrl: String? = null,
    val followers: Int? = null,
    val following: Int? = null,
    val playlists: List<ExtCard> = emptyList(),
    /** The account's own top artists and songs this month; only on its own profile. */
    val topArtists: List<ExtCard> = emptyList(),
    val topSongs: List<ExtSong> = emptyList(),
    val me: Boolean = false,
    val followed: Boolean = false,
    val blocked: Boolean = false,
)

/** METH: one friend in the service's Friend Activity feed (Quackify's buddylist). */
@Serializable
data class ExtFriendActivity(
    val userId: String,
    val userName: String,
    val userImageUrl: String? = null,
    /** Spotify track id, or the full uri for episodes and other items. */
    val trackId: String? = null,
    val trackTitle: String,
    val artist: String = "",
    val trackImageUrl: String? = null,
    val contextName: String? = null,
    val timestampMs: Long = 0L,
    /** The mobile feed says whether they are playing right now; the buddylist does not. */
    val nowPlaying: Boolean = false,
)

/** What [ExtensionService.invite] makes a link for. */
enum class InviteKind {
    SHARED_PLAYLIST,
    BLEND,
    /** METH: an invite to one of the account's existing playlists; the name given is its id. */
    EXISTING_PLAYLIST,
}

/** METH: the song METH plays, for [ExtensionService.listen]. */
@Serializable
data class ListenState(
    /** METH's own id of the song (its video id). */
    val key: String,
    /** The song's id on the extension's service, when it came from there. */
    val serviceId: String?,
    val title: String,
    val artist: String,
    val durationMs: Long,
    val positionMs: Long,
    val playing: Boolean,
    /** When [positionMs] was read (System.currentTimeMillis). */
    val atMs: Long,
)
