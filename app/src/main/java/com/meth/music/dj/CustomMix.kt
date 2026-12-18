package com.meth.music.dj

import com.meth.music.data.YtMusicRepository
import com.meth.music.data.model.BrowseType
import com.meth.music.data.model.PlaybackSourceType
import com.meth.music.data.model.SearchFilter
import com.meth.music.data.model.SearchResult
import com.meth.music.data.model.Song
import com.meth.music.data.stats.ListeningStats
import com.meth.music.data.stats.ReplayPeriod
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Meth: a mix made from what the listener picks, as YouTube Music's own "New → Mix" works: pick
 * artists or genres, then tune it — how many different artists (variety), how much is new to
 * them (discovery: Familiar, Blend, Discover), and filters (popular, deep cuts, new releases,
 * pump-up, chill, upbeat, downbeat, focus).
 *
 * Built from YouTube Music's own answers: each pick's songs (a search), and for the new side,
 * YouTube Music's radio of those songs, with the picked artists taken out.
 */
object CustomMix {
    /**
     * Something to build the mix from: an artist (round picture), a genre (a tile with a picture
     * of that music), or the listener's liked songs.
     */
    data class Seed(
        val name: String,
        val image: String?,
        val isArtist: Boolean,
        val browseId: String? = null,
        val isLikes: Boolean = false,
    ) {
        val key: String get() = when {
            isLikes -> "likes"
            isArtist -> "a:" + name.lowercase()
            else -> "g:" + name.lowercase()
        }
    }

    enum class Variety { LOW, MEDIUM, HIGH }
    enum class Discovery { FAMILIAR, BLEND, DISCOVER }

    /** [words] is added to every search: the mood a filter asks for. */
    enum class Filter(val words: String) {
        POPULAR(""), DEEP_CUTS(""), NEW_RELEASES("new"),
        PUMP_UP("workout"), CHILL("chill"), UPBEAT("upbeat"), DOWNBEAT("slow"), FOCUS("focus"),
    }

    data class Settings(
        val variety: Variety = Variety.MEDIUM,
        val discovery: Discovery = Discovery.BLEND,
        val filters: Set<Filter> = emptySet(),
    )

    /** Genres always on offer, after the listener's own. */
    val GENRES = listOf(
        "Bongo Flava", "Amapiano", "Afrobeats", "Singeli", "R&B", "Hip-Hop", "Pop", "Gospel", "Taarab", "Dancehall",
        "Afroswing", "Reggae", "Rock", "Country", "Jazz", "Soul", "Latin", "K-Pop", "EDM", "Chill",
    )

    /**
     * What the pick page starts with: the listener's liked songs, then the artists they play
     * most (this app's own listening, imported history included, their YouTube Music history
     * and their liked songs from every service), mixed with genres.
     */
    suspend fun suggestions(liked: List<Song>): List<Seed> = coroutineScope {
        val account = async { withTimeoutOrNull(HISTORY_TIMEOUT_MS) { YtMusicRepository.history().getOrNull() }.orEmpty() }
        val score = LinkedHashMap<String, Pair<String, Double>>()
        val art = HashMap<String, String?>()
        val ids = HashMap<String, String?>()
        fun add(name: String, points: Double, image: String? = null, browseId: String? = null) {
            val clean = name.trim()
            if (clean.isBlank() || clean.equals("Various Artists", ignoreCase = true)) return
            val key = clean.lowercase()
            score[key] = clean to ((score[key]?.second ?: 0.0) + points)
            if (art[key] == null && image != null) art[key] = image
            if (ids[key] == null && browseId != null) ids[key] = browseId
        }
        runCatching {
            ListeningStats.summary(ReplayPeriod.THIS_MONTH).artists.forEachIndexed { i, a -> add(a.title, 30.0 - i * 0.5, browseId = a.browseId) }
            ListeningStats.summary(ReplayPeriod.ALL_TIME).artists.forEachIndexed { i, a -> add(a.title, 20.0 - i * 0.3, browseId = a.browseId) }
        }
        account.await().forEach { add(leadArtist(it.artist), 1.0) }
        liked.forEach { add(leadArtist(it.artist), 1.5) }
        val artists = score.entries.sortedByDescending { it.value.second }
            .take(MAX_SUGGESTED_ARTISTS)
            .map { (key, v) -> Seed(v.first, art[key], isArtist = true, browseId = ids[key]) }
        val genres = GENRES.map { Seed(it, null, isArtist = false) }
        val out = ArrayList<Seed>()
        if (liked.isNotEmpty()) {
            out += Seed(LIKES_NAME, liked.firstOrNull { !it.thumbnailUrl.isNullOrBlank() }?.thumbnailUrl, isArtist = false, isLikes = true)
        }
        out += mixedGrid(artists, genres, startAt = out.size)
        out.distinctBy { it.key }
    }

    /**
     * Artists and genres woven through a three-wide grid: one genre to each line of three, in
     * a different column each line (middle, left, right, ...), so neither side of the grid is
     * all genres. [startAt] is how many tiles come before (the Your Likes tile).
     */
    internal fun mixedGrid(artists: List<Seed>, genres: List<Seed>, startAt: Int = 0): List<Seed> {
        val out = ArrayList<Seed>()
        val a = artists.iterator()
        val g = genres.iterator()
        var cell = startAt
        while (a.hasNext() || g.hasNext()) {
            val line = cell / GRID_COLUMNS
            val genreColumn = GENRE_COLUMNS[line % GENRE_COLUMNS.size]
            val wantGenre = cell % GRID_COLUMNS == genreColumn
            out += when {
                wantGenre && g.hasNext() -> g.next()
                a.hasNext() -> a.next()
                else -> g.next()
            }
            cell++
        }
        return out
    }

    private const val GRID_COLUMNS = 3
    private val GENRE_COLUMNS = intArrayOf(1, 0, 2, 1, 2, 0)

    /** The first name of a credit like "A, B & C" or "A feat. B". */
    private fun leadArtist(credit: String): String =
        credit.split(",", " & ", " x ", " feat", " ft.", " Feat").first().trim()

    /**
     * A real picture for [seed]: an artist's own photo, or for a genre the cover of YouTube
     * Music's playlist of that music. Null when there's nothing better than what it has.
     */
    suspend fun picture(seed: Seed): Seed? {
        if (seed.isLikes) return null
        val cached = pictures[seed.key]
        if (cached != null) return seed.copy(image = cached.first, browseId = seed.browseId ?: cached.second)
        val found = withTimeoutOrNull(PICTURE_TIMEOUT_MS) {
            if (seed.isArtist) {
                YtMusicRepository.search(seed.name, SearchFilter.ARTISTS).getOrNull().orEmpty()
                    .mapNotNull { (it as? SearchResult.Browse)?.item }
                    .firstOrNull { it.type == BrowseType.ARTIST && it.title.equals(seed.name, ignoreCase = true) }
                    ?.let { it.thumbnailUrl to it.browseId }
            } else {
                YtMusicRepository.search("${seed.name} hits", SearchFilter.PLAYLISTS).getOrNull().orEmpty()
                    .mapNotNull { (it as? SearchResult.Browse)?.item }
                    .firstOrNull { !it.thumbnailUrl.isNullOrBlank() }
                    ?.let { it.thumbnailUrl to null }
            }
        } ?: return null
        val image = found.first ?: return null
        pictures[seed.key] = image to found.second
        return seed.copy(image = image, browseId = seed.browseId ?: found.second)
    }

    private val pictures = java.util.concurrent.ConcurrentHashMap<String, Pair<String, String?>>()

    /** Artists matching [query], for the search on the pick page. */
    suspend fun searchArtists(query: String): List<Seed> =
        YtMusicRepository.search(query, SearchFilter.ARTISTS).getOrNull().orEmpty()
            .mapNotNull { (it as? SearchResult.Browse)?.item }
            .filter { it.type == BrowseType.ARTIST }
            .map { Seed(it.title, it.thumbnailUrl, isArtist = true, browseId = it.browseId) }
            // Two artists can share a name; the grid keys by name, so one each.
            .distinctBy { it.key }

    /**
     * The mix's name, the way Spotify names its mixes: "Diamond Platnumz Mix", "Bongo Flava
     * Mix", "Diamond Platnumz & Zuchu Mix", "Diamond Platnumz, Zuchu & more"; a mood filter
     * goes in front ("Chill Bongo Flava Mix"), and liked songs read "Your Likes Mix".
     */
    fun title(seeds: List<Seed>, settings: Settings = Settings()): String {
        if (seeds.isEmpty()) return "Your Mix"
        val names = seeds.map { it.name }
        val mood = settings.filters.firstOrNull { it in MOOD_WORDS }?.let { MOOD_WORDS.getValue(it) }
        val base = when (names.size) {
            1 -> "${names[0]} Mix"
            2 -> "${names[0]} & ${names[1]} Mix"
            else -> "${names[0]}, ${names[1]} & more"
        }
        return if (mood != null && names.size <= 2) "$mood $base" else base
    }

    private val MOOD_WORDS = mapOf(
        Filter.CHILL to "Chill", Filter.UPBEAT to "Upbeat", Filter.PUMP_UP to "Workout",
        Filter.DOWNBEAT to "Slow", Filter.FOCUS to "Focus", Filter.NEW_RELEASES to "New",
    )

    /** What the liked-songs tile is called; it is also its name in the mix's title. */
    const val LIKES_NAME = "Your Likes"

    /** The mix itself, about [SIZE] songs; empty when YouTube Music had nothing. */
    suspend fun build(seeds: List<Seed>, settings: Settings, liked: List<Song> = emptyList()): List<Song> = coroutineScope {
        if (seeds.isEmpty()) return@coroutineScope emptyList()
        val mood = settings.filters.joinToString(" ") { it.words }.trim()
        // METH: big enough to play for hours, like YouTube Music's own mixes (about 100 songs).
        val perPick = when (settings.variety) { Variety.LOW -> 30; Variety.MEDIUM -> 22; Variety.HIGH -> 15 }
        val perNewArtist = when (settings.variety) { Variety.LOW -> 4; Variety.MEDIUM -> 3; Variety.HIGH -> 2 }
        val picked = seeds.filter { it.isArtist }.map { it.name.lowercase() }

        // Each pick's own songs.
        val own = seeds.map { seed ->
            async {
                // Liked songs: the listener's own, shuffled, no search needed.
                if (seed.isLikes) return@async liked.shuffled().take(perPick * 3)
                withTimeoutOrNull(PICK_TIMEOUT_MS) {
                    val query = buildString {
                        append(seed.name)
                        if (!seed.isArtist) append(" songs")
                        if (mood.isNotEmpty()) append(" ").append(mood)
                    }
                    var songs = YtMusicRepository.search(query, SearchFilter.SONGS).getOrNull().orEmpty().mapNotNull {
                        when (it) { is SearchResult.Track -> it.song; is SearchResult.TopTrack -> it.song; else -> null }
                    }
                    if (seed.isArtist) songs = songs.filter { it.artist.contains(seed.name, ignoreCase = true) }
                    // Deep cuts: past the hits every search starts with.
                    if (Filter.DEEP_CUTS in settings.filters && songs.size > DEEP_SKIP + 3) songs = songs.drop(DEEP_SKIP)
                    songs.take(perPick)
                }.orEmpty()
            }
        }.awaitAll()

        // The new side: YouTube Music's radio of each pick's first song, without the picks.
        // Two starting songs from each pick, so the new side is wide, not one radio long.
        val radios = own.flatMap { it.take(2) }.take(MAX_RADIOS).map { first ->
            async {
                withTimeoutOrNull(PICK_TIMEOUT_MS) { YtMusicRepository.radio(first.videoId).getOrNull() }.orEmpty()
            }
        }.awaitAll()
        val perArtist = HashMap<String, Int>()
        val fresh = interleave(radios).filter { song ->
            val artist = song.artist.lowercase()
            if (picked.any { artist.contains(it) }) return@filter false
            val n = perArtist.getOrDefault(artist, 0)
            perArtist[artist] = n + 1
            n < perNewArtist
        }

        val ownShare = when (settings.discovery) { Discovery.FAMILIAR -> 0.8; Discovery.BLEND -> 0.5; Discovery.DISCOVER -> 0.2 }
        val ownCount = (SIZE * ownShare).toInt()
        val mine = interleave(own).take(ownCount)
        val theirs = fresh.take(SIZE - mine.size)
        // Theirs mixed through mine, not stacked after it.
        val mixed = ArrayList<Song>()
        val m = mine.iterator()
        val t = theirs.iterator()
        val step = if (theirs.isEmpty()) Int.MAX_VALUE else maxOf(1, mine.size / theirs.size.coerceAtLeast(1))
        while (m.hasNext() || t.hasNext()) {
            repeat(step.coerceAtMost(3)) { if (m.hasNext()) mixed += m.next() }
            if (t.hasNext()) mixed += t.next()
        }
        val source = title(seeds, settings)
        spread(mixed.distinctBy { it.videoId }).map {
            it.copy(playbackSource = source, playbackSourceType = PlaybackSourceType.HOME, radioName = source, queueEntryId = null)
        }
    }

    /** One from each list in turn, so no single pick takes the whole start. */
    private fun interleave(lists: List<List<Song>>): List<Song> {
        val out = ArrayList<Song>()
        val its = lists.map { it.iterator() }
        while (its.any { it.hasNext() }) its.forEach { if (it.hasNext()) out += it.next() }
        return out
    }

    /** Never the same artist twice in a row where it can be helped. */
    private fun spread(songs: List<Song>): List<Song> {
        val left = songs.toMutableList()
        val out = ArrayList<Song>()
        while (left.isNotEmpty()) {
            val last = out.lastOrNull()?.artist
            val i = left.indexOfFirst { it.artist != last }.takeIf { it >= 0 } ?: 0
            out += left.removeAt(i)
        }
        return out
    }

    private const val SIZE = 100
    private const val MAX_SUGGESTED_ARTISTS = 30
    private const val MAX_RADIOS = 8
    private const val DEEP_SKIP = 4
    private const val PICK_TIMEOUT_MS = 8_000L
    private const val HISTORY_TIMEOUT_MS = 5_000L
    private const val PICTURE_TIMEOUT_MS = 6_000L
}
