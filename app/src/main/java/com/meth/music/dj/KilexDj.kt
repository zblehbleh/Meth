package com.meth.music.dj

import com.meth.music.playback.isBlockedSong
import android.content.Context
import com.meth.music.data.TrackLog
import com.meth.music.data.YtMusicRepository
import com.meth.music.data.dj.DjBlock
import com.meth.music.data.dj.DjCandidate
import com.meth.music.data.dj.DjKind
import com.meth.music.data.dj.DjPicker
import com.meth.music.data.dj.DjRequest
import com.meth.music.data.model.PlaybackSourceType
import com.meth.music.data.model.SearchFilter
import com.meth.music.data.model.SearchResult
import com.meth.music.data.model.Song
import com.meth.music.data.stats.ListeningStats
import com.meth.music.data.stats.ReplayPeriod
import com.meth.music.extension.ExtensionFeature
import com.meth.music.extension.ExtensionHost
import com.meth.music.extension.KilexSpotify
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.time.LocalTime

/**
 * Kilex DJ: a mix made for the listener, the way the research says works best
 * (docs/reports/Kilex AI DJ design.md):
 *
 * 1. code collects real, playable songs — this phone's listening (now, and the loved-then-
 *    forgotten), YouTube Music's radio and search, and Spotify's radio when it's added;
 * 2. code filters them (no repeats, no other versions, no doubles, no tired artists);
 * 3. one small Gemini call chooses 8–10 by number, orders them, and names the mix;
 * 4. code checks the answer, and the rest of the list follows by the same rules — no second call.
 *
 * Music never waits: no key, no network, a slow or used-up Gemini → the same list chosen by code
 * alone, and failing that, YouTube Music's radio.
 */
object KilexDj {
    private const val TAG = "KilexDJ"
    private const val COLLECT_TIMEOUT_MS = 6_000L
    private const val AI_TIMEOUT_MS = 9_000L
    /** Songs after the block, from the same list: about an hour with the block. */
    private const val MORE = 12

    /** One way into a mix: a chip on the DJ card, or one of the DJ's own follow-up ideas. */
    data class Chip(
        val label: String,
        val request: String,
        val language: String = "English",
        val kind: Kind = Kind.MIX,
        /** What to look for on YouTube Music, for a mood or a genre. */
        val search: List<String> = emptyList(),
        /** Overrides the listener's Familiar ↔ New choice. */
        val newness: Int? = null,
    )

    enum class Kind { MIX, FORGOTTEN, NEW }

    /**
     * The chips under the card, in the phone's language (kilex_strings.xml). The request sent to
     * the AI stays in plain English; the AI answers in [language], the phone's own.
     */
    fun chips(context: Context): List<Chip> {
        val language = phoneLanguage()
        fun chip(label: Int, request: String, kind: Kind = Kind.MIX, search: List<String> = emptyList(), newness: Int? = null) =
            Chip(context.getString(label), request, language, kind, search, newness)
        val time = when (LocalTime.now().hour) {
            in 5..10 -> chip(com.meth.music.R.string.kilex_dj_chip_morning, "a calm, bright morning start")
            in 11..16 -> chip(com.meth.music.R.string.kilex_dj_chip_afternoon, "upbeat songs to lift the afternoon")
            in 17..21 -> chip(com.meth.music.R.string.kilex_dj_chip_evening, "a relaxed evening wind-down")
            else -> chip(com.meth.music.R.string.kilex_dj_chip_night, "late-night, smooth and slow")
        }
        return listOf(
            chip(com.meth.music.R.string.kilex_dj_chip_for_you, "my favourites with a few new finds"),
            chip(com.meth.music.R.string.kilex_dj_chip_forgotten, "songs I loved and forgot", Kind.FORGOTTEN, newness = 0),
            chip(com.meth.music.R.string.kilex_dj_chip_new, "new songs I'll like, close to my taste", Kind.NEW, newness = 3),
            time,
            chip(com.meth.music.R.string.kilex_dj_chip_workout, "high energy workout", search = listOf("workout hits")),
            chip(com.meth.music.R.string.kilex_dj_chip_focus, "calm songs to focus", search = listOf("focus music")),
            chip(com.meth.music.R.string.kilex_dj_chip_party, "a party, big songs", search = listOf("party hits")),
        )
    }

    /** What the listener typed, as a mix: their words are the request and the search. */
    fun asked(text: String) = Chip(text.take(60), text.take(200), phoneLanguage(), search = listOf(text.take(80)))

    /** A follow-up idea from the DJ, as a chip. */
    fun followUp(text: String, language: String) = Chip(text, text, language, search = listOf(text))

    /** The phone's language in English ("Swahili", "French"), for the AI's words. */
    fun phoneLanguage(): String = java.util.Locale.getDefault().getDisplayLanguage(java.util.Locale.ENGLISH).ifBlank { "English" }

    /** What the card shows while a mix is being made. */
    enum class Step { COLLECTING, CHOOSING, STARTING }

    private val _step = MutableStateFlow<Step?>(null)
    val step: StateFlow<Step?> = _step.asStateFlow()

    /** A mix ready to play. [byAi] false when code chose it alone (no key, Gemini resting or slow). */
    data class Mix(
        val title: String,
        val intro: String?,
        val chips: List<String>,
        val songs: List<Song>,
        val byAi: Boolean,
        val language: String,
        /** Why it's not the AI's mix, for the card: null when it is. */
        val note: Note? = null,
    )

    enum class Note { NO_KEY, RESTING, SLOW, RADIO }

    /** A mix for [chip], or null when nothing at all could be found (offline and nothing saved). */
    suspend fun mix(context: Context, chip: Chip, playingNow: Song?): Mix? = withContext(Dispatchers.Default) {
        try {
            _step.value = Step.COLLECTING
            val newness = chip.newness ?: DjMemory.state.value.newness
            val request = DjRequest(chip.request, chip.language, newness)
            val collected = withTimeoutOrNull(COLLECT_TIMEOUT_MS) { collect(chip, playingNow) }.orEmpty()
                .filterNot { it.song.isBlockedSong() }
            val list = DjPicker.shortlist(
                collected, request,
                blockedSongs = DjMemory.blockedSongs(),
                blockedArtists = DjMemory.blockedArtists() + com.meth.music.data.settings.AppSettings.blockedArtists.value.map { it.trim().lowercase() },
                isBlockedGenre = { song ->
                    com.meth.music.data.stats.PlaylistGenres.blocked(
                        song,
                        com.meth.music.data.settings.AppSettings.blockedGenres.value,
                    )
                },
                playingNow = playingNow?.videoId,
            )
            TrackLog.i(TAG, "Kilex DJ \"${chip.label}\": ${collected.size} songs found, ${list.size} on the list")
            if (list.size < DjPicker.MIN_PICKS) return@withContext radio(playingNow ?: collected.firstOrNull()?.song, chip)

            _step.value = Step.CHOOSING
            var note: Note? = null
            val block: DjBlock = when {
                !DjKey.has(context) -> { note = Note.NO_KEY; null }
                Gemini.resting(context) -> { note = Note.RESTING; null }
                else -> {
                    val prompt = DjPicker.prompt(
                        list, request,
                        skippedArtists = DjMemory.skippedArtists(),
                        recentLines = if (Gemini.roomForExtras(context)) DjMemory.recentLines() else emptyList(),
                        explicitOk = true,
                    )
                    val answer = withTimeoutOrNull(AI_TIMEOUT_MS) { Gemini.ask(context, prompt, DjPicker.SCHEMA) }
                    when {
                        answer == null -> { note = Note.SLOW; null }
                        answer.isFailure -> {
                            note = if (answer.exceptionOrNull() is Gemini.Failure.Resting || Gemini.resting(context)) Note.RESTING else Note.SLOW
                            null
                        }
                        else -> DjPicker.check(answer.getOrThrow(), list, request).also { if (it == null) note = Note.SLOW }
                    }
                }
            } ?: DjPicker.withoutAi(list, request, chip.label)

            _step.value = Step.STARTING
            val used = block.picks.map { it.candidate.song.videoId }.toSet()
            val tail = DjPicker.more(list, used, request, MORE)
            val source = "METH DJ · ${block.title}"
            val songs = (block.picks.map { it.candidate } + tail).map { it.song.forDj(source) }
            DjMemory.remember(
                DjMemory.LastMix(
                    title = block.title,
                    intro = block.intro,
                    chips = block.chips,
                    covers = songs.mapNotNull { it.thumbnailUrl }.distinct().take(4),
                    artists = songs.map { it.artist.substringBefore(",") }.distinct().take(4),
                    at = System.currentTimeMillis(),
                    byAi = note == null,
                ),
                lines = listOfNotNull(block.intro) + block.picks.mapNotNull { it.line },
            )
            Mix(block.title, block.intro, block.chips, songs, byAi = note == null, language = chip.language, note = note)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Throwable) {
            TrackLog.w(TAG, "Kilex DJ: ${error.message}")
            radio(playingNow, chip)
        } finally {
            _step.value = null
        }
    }

    /** The last resort: YouTube Music's own radio for a song the listener knows. */
    private suspend fun radio(seed: Song?, chip: Chip): Mix? {
        val start = seed ?: familiar(ReplayPeriod.THIS_MONTH).firstOrNull() ?: return null
        val songs = YtMusicRepository.radio(start.videoId).getOrNull().orEmpty()
        // Asking for new songs and getting the radio's known tracks is the same
        // complaint as the list above, one fallback later: keep only the ones
        // the listener has never played, and drop the familiar seed too.
        val picked = if (chip.kind == Kind.NEW) {
            val known = (familiar(ReplayPeriod.THIS_MONTH) + familiar(ReplayPeriod.ALL_TIME)).map { it.videoId }.toSet()
            songs.filter { it.videoId !in known }
        } else {
            listOf(start) + songs
        }
        if (picked.isEmpty()) return null
        val source = "METH DJ · ${chip.label}"
        return Mix(chip.label, null, emptyList(), picked.distinctBy { it.videoId }.map { it.forDj(source) }, byAi = false, language = chip.language, note = Note.RADIO)
    }

    /** Every source at once; a slow one is left out rather than waited for. */
    private suspend fun collect(chip: Chip, playingNow: Song?): List<DjCandidate> = coroutineScope {
        val now = familiar(ReplayPeriod.THIS_MONTH)
        val ever = familiar(ReplayPeriod.ALL_TIME)
        val nowIds = now.map { it.videoId }.toSet()
        val knownIds = ever.map { it.videoId }.toSet() + nowIds
        // Loved, then left: played a lot once, not this month.
        val forgotten = ever.filter { it.videoId !in nowIds }.take(40)
        // Seeds for new songs: what's playing, then the month's favourites — a few, varied.
        val seeds = (listOfNotNull(playingNow) + now.take(12).shuffled().take(2) + forgotten.take(6).shuffled().take(1))
            .distinctBy { it.videoId }.take(3)
        val spotify = ExtensionHost.serving(ExtensionFeature.RADIO).isNotEmpty()
        // A mood, a genre or what the listener typed: its search leads, the rest fills in.
        val searched = chip.search.map { query ->
            async {
                val found = YtMusicRepository.search(query, SearchFilter.SONGS).getOrNull().orEmpty().mapNotNull {
                    when (it) { is SearchResult.Track -> it.song; is SearchResult.TopTrack -> it.song; else -> null }
                }
                tagged(found, knownIds, nowIds, "yt")
            }
        }
        val asks = buildList {
            seeds.forEach { seed -> add(async { tagged(YtMusicRepository.radio(seed.videoId).getOrNull().orEmpty(), knownIds, nowIds, "yt") }) }
            if (spotify) seeds.take(1).forEach { seed ->
                add(async { tagged(runCatching { KilexSpotify.radio(seed, 25) }.getOrDefault(emptyList()), knownIds, nowIds, "sp") })
            }
        }
        val fresh = asks.awaitAll().flatten()
        val asked = searched.awaitAll().flatten()
        if (asked.isNotEmpty()) {
            // The request's own songs first; a few of the listener's songs that fit stay in reach.
            return@coroutineScope asked + fresh.take(20) + now.take(10).map { DjCandidate(it, DjKind.FAMILIAR) }
        }
        val mine = ownCandidates(chip.kind, now, forgotten)
        val newOnes = fresh.filter { it.kind == DjKind.NEW }
        when (chip.kind) {
            // New songs only: the listener asked for songs they do not know, so
            // their own favourites have no place in this pool at all.
            Kind.NEW -> newOnes
            Kind.FORGOTTEN -> mine + newOnes.take(6)
            Kind.MIX -> mine + fresh
        }
    }

    /**
     * The listener's own songs that belong in a mix of [kind].
     *
     * Empty for [Kind.NEW]: a request for songs the listener has not heard must
     * not be answered with the songs they already play, which is what putting
     * the month's favourites in this pool did.
     */
    internal fun ownCandidates(kind: Kind, now: List<Song>, forgotten: List<Song>): List<DjCandidate> = when (kind) {
        Kind.FORGOTTEN -> forgotten.map { DjCandidate(it, DjKind.FORGOTTEN) } + now.take(10).map { DjCandidate(it, DjKind.FAMILIAR) }
        Kind.NEW -> emptyList()
        Kind.MIX -> now.take(30).map { DjCandidate(it, DjKind.FAMILIAR) } + forgotten.take(20).map { DjCandidate(it, DjKind.FORGOTTEN) }
    }

    /** This phone's most-played songs for [period], most first (from Replay's own counts). */
    private suspend fun familiar(period: ReplayPeriod): List<Song> =
        runCatching { ListeningStats.summary(period).songs.sortedByDescending { it.plays }.map { it.song } }
            .getOrDefault(emptyList())
            .filter { it.localUri == null && it.videoId.isNotBlank() }
            .take(80)

    private fun tagged(songs: List<Song>, known: Set<String>, now: Set<String>, source: String) = songs.map { song ->
        DjCandidate(song, when (song.videoId) { in now -> DjKind.FAMILIAR; in known -> DjKind.FORGOTTEN; else -> DjKind.NEW }, source)
    }

    /** As the queue shows it: "Playing from Meth DJ · <mix>". */
    private fun Song.forDj(source: String) = copy(
        playbackSource = source,
        playbackSourceType = PlaybackSourceType.HOME,
        radioName = source,
        queueEntryId = null,
    )
}
