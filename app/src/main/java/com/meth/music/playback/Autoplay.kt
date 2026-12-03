package com.meth.music.playback

import com.meth.music.data.YtMusicRepository
import com.meth.music.data.listentogether.ListenTogether
import com.meth.music.data.model.SearchFilter
import com.meth.music.data.model.SearchResult
import com.meth.music.data.model.QueueTier
import com.meth.music.data.model.Song
import com.meth.music.data.sources.SourceRegistry
import com.meth.music.data.sources.TrackMatcher
import com.meth.music.playback.QueueCoordinator.asQueueEntry
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async

/** Most AutoPlay-suggested tracks kept queued ahead of the current one at once. */
const val MAX_QUEUED_AUTOPLAY = 10

/**
 * Whether AutoPlay is on for the music this device is playing.
 *
 * In a party it is the party's setting and not this phone's: AutoPlay is shared
 * there, so one member's preference cannot be what decides. [localPreference] is
 * `AppSettings.autoplay` and applies everywhere else.
 *
 * Shared by the playback service and by every surface that draws the toggle,
 * because they went their own ways once and the result was a button that lied:
 * the player read the local preference while the service obeyed the party's, so
 * a listener could sit under "AutoPlay on" getting no suggestions at all, press
 * it, and watch the label stay exactly as it was.
 */
fun autoplayEnabledFor(party: ListenTogether.State, localPreference: Boolean): Boolean =
    if (party.inParty) party.playback.autoplayEnabled else localPreference

/**
 * The one device in a party that tops the queue up, or null if there is none.
 *
 * Everybody runs this over the same membership and gets the same answer, which
 * is what stops five phones appending five different sets of suggestions to one
 * queue. The host supplies while it is connected; otherwise the lowest member id
 * takes over, chosen for being stable rather than for meaning anything.
 *
 * Except in a party locked to its host, where there is no stand-in. The server
 * refuses a `queueAdd` from a listener outright — `host_only`, whatever the
 * listener believes it is doing — so electing one produced a control that was
 * always refused, an error on that listener's phone and suggestions for nobody.
 * Returning null instead lets AutoPlay wait for the host, which is what the
 * party's own policy already says should happen.
 */
fun autoplaySupplierId(party: ListenTogether.State): String? {
    if (!party.inParty) return null
    val host = party.members.firstOrNull { it.isHost && it.connected }?.memberId
    if (party.hostOnlyControl) return host
    return host ?: party.members.asSequence()
        .filter { it.connected }
        .minByOrNull { it.memberId }
        ?.memberId
}

/**
 * Whether AutoPlay should forget its last seed and try the current track again.
 *
 * A completed load normally leaves its seed behind to de-duplicate the several
 * player callbacks caused by one queue edit. If that edit leaves the current
 * track with nothing after it, however, the seed is no longer useful: keeping
 * it would make an enabled AutoPlay queue stay empty forever.
 */
fun autoplayQueueNeedsRefresh(
    enabled: Boolean,
    repeatAll: Boolean,
    currentIndex: Int,
    itemCount: Int,
    loadInProgress: Boolean,
): Boolean = enabled &&
    !repeatAll &&
    !loadInProgress &&
    currentIndex >= 0 &&
    currentIndex == itemCount - 1

/**
 * Finds the YouTube id that should seed AutoPlay for a song. Module tracks do not
 * carry YouTube ids, so they are matched on YouTube before the radio request.
 */
suspend fun youtubeSeedFor(song: Song): String? {
    if (SourceRegistry.parseTrackKey(song.videoId) == null) return song.videoId
    val target = TrackMatcher.targetOf(song)
    val query = TrackMatcher.queries(target).firstOrNull() ?: return null
    return YtMusicRepository.search(query, SearchFilter.SONGS)
        .getOrNull()
        ?.filterIsInstance<SearchResult.Track>()
        ?.map { it.song }
        ?.let { TrackMatcher.best(it, target) }
        ?.videoId
}

/**
 * Loads, de-duplicates and resolves one AutoPlay batch. The playback service is
 * the only caller for the AutoPlay toggle; the player UI's explicit radio start
 * uses this same helper for its initial station batch.
 * METH: minus the artists the listener said not to play.
 */
suspend fun loadAutoplayTracks(
    existing: List<Song>,
    seedSong: Song,
    limit: Int = MAX_QUEUED_AUTOPLAY,
): Result<List<Song>> = loadAutoplayBatch(existing, seedSong, limit).map { songs -> songs.filterNot { it.notToPlay() } }

/** METH: the song's main artist as written ("Post Malone" of "Post Malone, Swae Lee"). */
fun Song.mainArtistName(): String =
    artist.split(",", " & ", " x ", " X ", " ft", " feat").first().trim()

/** METH: whether [this] song's main artist (not a featured one, as on Spotify) is one not to play. */
fun Song.byBlockedArtist(): Boolean =
    com.meth.music.data.settings.AppSettings.blockedArtists.value.isNotEmpty() &&
        com.meth.music.data.settings.AppSettings.isArtistBlocked(com.meth.music.data.dj.DjPicker.mainArtist(this))

/** METH: whether [this] song is one the listener said not to play (Don't play this song). */
fun Song.isBlockedSong(): Boolean =
    com.meth.music.data.settings.AppSettings.blockedSongs.value.isNotEmpty() &&
        com.meth.music.data.settings.AppSettings.isSongBlocked(videoId, title, mainArtistName())

/** METH: a song not to play: by a Don't-play artist, or a Don't-play song itself. */
fun Song.notToPlay(): Boolean = byBlockedArtist() || isBlockedSong()

private suspend fun loadAutoplayBatch(
    existing: List<Song>,
    seedSong: Song,
    limit: Int,
): Result<List<Song>> {
    // Kilex: Sources → "Recommendations come from" the extension: its radio (what Spotify's own
    // app plays next), matched to YouTube Music. A chosen vibe chip is YouTube Music's, so it wins;
    // "All" is the chosen service's own radio. Nothing back falls through to YouTube, and says so.
    if (spotifyRecommends()) {
        QueueVibe.publish(SpotifyVibes.chips)
        val fromExtension = try { SpotifyVibes.station(seedSong, limit + 5) } finally { QueueVibe.loaded() }
        val extra = QueueBuilder.extend(existing, fromExtension, limit, preferVideos = false)
        if (extra.isNotEmpty()) {
            filledByExtension()
            return Result.success(extra.map {
                it.copy(
                    radioName = seedSong.radioName,
                    playbackSource = seedSong.playbackSource,
                    playbackSourceType = seedSong.playbackSourceType,
                    playbackSourceId = seedSong.playbackSourceId,
                ).asQueueEntry(QueueTier.AUTOPLAY)
            })
        }
        com.meth.music.data.TrackLog.w("Kilex", "Spotify radio gave nothing new; YouTube Music fills in", about = seedSong.videoId)
    }
    val seed = youtubeSeedFor(seedSong) ?: return Result.success(emptyList())
    // A music video plays on with music videos, as YouTube Music does — unless
    // they would only be converted again, when the station's songs are the answer.
    val videos = seedSong.isVideo && seed == seedSong.videoId && !MusicOnlyPlayback.isActive()
    val related = try {
        val plain = YtMusicRepository.radio(seed, preferVideo = videos).getOrElse { return Result.failure(it) }
        // Kilex: the queue's vibe. The chips are the seed's own; a choice is kept by name.
        val chips = YtMusicRepository.radioChips(seed)
        QueueVibe.publish(chips)
        val chosen = QueueVibe.selected.value?.let { title -> chips.firstOrNull { it.title == title && !it.isDefault } }
        chosen?.let { chip ->
            // Songs before videos is QueueBuilder's job; "music only" plays a video as its song.
            YtMusicRepository.radioVibe(chip, seed, videos).getOrNull()?.takeIf { it.isNotEmpty() }
        } ?: plain
    } finally {
        QueueVibe.loaded()
    }
    val extra = QueueBuilder.extend(existing, related, limit, preferVideos = videos)
    if (extra.isEmpty()) return Result.success(emptyList())
    filledByYouTube()

    return Result.success(extra.map {
        it.copy(
            radioName = seedSong.radioName,
            playbackSource = seedSong.playbackSource,
            playbackSourceType = seedSong.playbackSourceType,
            playbackSourceId = seedSong.playbackSourceId,
        ).asQueueEntry(QueueTier.AUTOPLAY)
    })
}

/**
 * Kilex: the station a queue vibe chip stands for, for [seedSong] — the chosen chip's own (Familiar,
 * Discover…), or the plain radio for All. As in YouTube Music it replaces what comes after the song,
 * so it is only deduplicated against the song itself, not the queue it replaces.
 */
suspend fun loadVibeStation(seedSong: Song, limit: Int = VIBE_STATION_SIZE): List<Song> {
    // Kilex: Spotify chosen for recommendations: All, Familiar and Discover are all Spotify's
    // radio. A short first batch, so it starts in seconds; AutoPlay carries on down the station.
    if (spotifyRecommends()) {
        QueueVibe.publish(SpotifyVibes.chips)
        val fromExtension = SpotifyVibes.station(seedSong, SPOTIFY_FIRST_BATCH)
        if (fromExtension.isNotEmpty()) {
            filledByExtension()
            return QueueBuilder.extend(listOf(seedSong), fromExtension, limit, preferVideos = false).map {
                it.copy(
                    radioName = seedSong.radioName,
                    playbackSource = seedSong.playbackSource,
                    playbackSourceType = seedSong.playbackSourceType,
                    playbackSourceId = seedSong.playbackSourceId,
                ).asQueueEntry(QueueTier.AUTOPLAY)
            }
        }
        com.meth.music.data.TrackLog.w("Kilex", "Spotify radio gave nothing; YouTube Music fills in", about = seedSong.videoId)
    }
    val seed = youtubeSeedFor(seedSong) ?: return emptyList()
    val videos = seedSong.isVideo && seed == seedSong.videoId && !MusicOnlyPlayback.isActive()
    val chips = YtMusicRepository.radioChips(seed)
    QueueVibe.publish(chips)
    val chosen = QueueVibe.selected.value?.let { title -> chips.firstOrNull { it.title == title && !it.isDefault } }
    val related = chosen?.let { chip -> YtMusicRepository.radioVibe(chip, seed, videos).getOrNull()?.takeIf { it.isNotEmpty() } }
        ?: YtMusicRepository.radio(seed, preferVideo = videos).getOrNull().orEmpty()
    if (related.isNotEmpty()) filledByYouTube()
    return QueueBuilder.extend(listOf(seedSong), related, limit, preferVideos = videos).map {
        it.copy(
            radioName = seedSong.radioName,
            playbackSource = seedSong.playbackSource,
            playbackSourceType = seedSong.playbackSourceType,
            playbackSourceId = seedSong.playbackSourceId,
        ).asQueueEntry(QueueTier.AUTOPLAY)
    }
}

/** Kilex: Spotify's first songs for a vibe chip; matching each to YouTube is the slow part. */
private const val SPOTIFY_FIRST_BATCH = 12

/**
 * Kilex: the queue's chips when Spotify recommends. Spotify's radio has no chips of its own, so
 * these are made from it: All is the station as Spotify plays it, Familiar keeps the station's
 * songs by artists this phone plays, Discover the ones by artists it never has. One station
 * either way (see KilexSpotify.radio), so switching chips costs no new Spotify request.
 */
internal object SpotifyVibes {
    private const val FAMILIAR = "kilex:spotify:familiar"
    private const val DISCOVER = "kilex:spotify:discover"
    val chips = listOf(
        com.meth.music.data.model.RadioChip("All", "kilex:spotify:all", null, isDefault = true),
        com.meth.music.data.model.RadioChip("Familiar", FAMILIAR, null),
        com.meth.music.data.model.RadioChip("Discover", DISCOVER, null),
    )

    @Volatile private var known: Pair<Long, Set<String>>? = null

    /** Artists this phone has played, read from Replay at most every 10 minutes. */
    private suspend fun knownArtists(): Set<String> {
        known?.let { (at, set) -> if (System.currentTimeMillis() - at < 10 * 60_000) return set }
        val set = runCatching {
            com.meth.music.data.stats.ListeningStats.summary(com.meth.music.data.stats.ReplayPeriod.ALL_TIME)
                .songs.map { artistKey(it.song.artist) }.toSet()
        }.getOrDefault(emptySet())
        known = System.currentTimeMillis() to set
        return set
    }

    private fun artistKey(artist: String) = artist.substringBefore(",").substringBefore(" & ").trim().lowercase()

    suspend fun station(seedSong: Song, limit: Int): List<Song> {
        val chosen = QueueVibe.selected.value?.let { title -> chips.firstOrNull { it.title == title && !it.isDefault } }
        if (chosen == null) return extensionStation(seedSong, limit)
        // A filter keeps about half: ask for more, and fall back to the whole station if it keeps none.
        val all = extensionStation(seedSong, limit * 2)
        val artists = knownArtists()
        val kept = all.filter { (artistKey(it.artist) in artists) == (chosen.playlistId == FAMILIAR) }
        return kept.ifEmpty { all }.take(limit)
    }
}

/** Kilex: how many songs a vibe chip puts after the current one. */
const val VIBE_STATION_SIZE = 40

/**
 * Kilex: the current song's vibe chips, asked for as soon as it plays — not only once AutoPlay
 * tops the queue up — so the queue's chips are there for every song.
 */
suspend fun loadQueueVibeChips(song: Song) {
    if (spotifyRecommends()) return QueueVibe.publish(SpotifyVibes.chips)
    val seed = youtubeSeedFor(song) ?: return
    QueueVibe.publish(YtMusicRepository.radioChips(seed))
}

/** Kilex: whether Sources → "Recommendations come from" is the extension, and it can answer. */
/** Kilex: the queue's AutoPlay heading shows the extension's logo. */
private fun filledByExtension() {
    val name = com.meth.music.extension.ExtensionHost.serving(com.meth.music.extension.ExtensionFeature.RADIO).firstOrNull()?.name
    QueueVibe.filledBy(com.meth.music.data.model.Provider.EXTENSION, name)
}

/** Kilex: YouTube Music's logo by the AutoPlay heading — only when an extension could have filled it instead. */
private fun filledByYouTube() {
    if (com.meth.music.extension.ExtensionHost.serving(com.meth.music.extension.ExtensionFeature.RADIO).isEmpty()) QueueVibe.clearSource()
    else QueueVibe.filledBy(com.meth.music.data.model.Provider.YOUTUBE_MUSIC, null)
}

private fun spotifyRecommends(): Boolean =
    com.meth.music.data.hub.Hub.get().upNextProvider() == com.meth.music.data.model.Provider.EXTENSION

/** Kilex: the extension's radio for [seedSong], matched to YouTube Music; empty (and logged) when it has none. */
private suspend fun extensionStation(seedSong: Song, limit: Int): List<Song> =
    runCatching { com.meth.music.extension.KilexSpotify.radio(seedSong, limit) }
        .onFailure { if (it is CancellationException) throw it; com.meth.music.data.TrackLog.w("Kilex", "Spotify radio failed: ${it.message}", about = seedSong.videoId) }
        .getOrDefault(emptyList())
