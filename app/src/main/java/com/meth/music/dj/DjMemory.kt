package com.meth.music.dj

import android.content.Context
import com.meth.music.data.dj.DjPicker
import com.meth.music.data.model.Song
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Kilex DJ's memory, on this phone only — the rules that fix what listeners hate most about AI
 * DJs (the same songs again and again, skips that change nothing), kept in code, not left to
 * the AI (docs/reports/Kilex AI DJ design.md, "Rules for repeats, skips and new vs familiar"):
 *
 * - a song the DJ played is left out for 7 days;
 * - a DJ song skipped in its first 30 seconds is left out for the day, and skipped twice, for 30 days;
 * - an artist skipped twice in a session is left out for the rest of it;
 * - the DJ's last lines, so it doesn't say the same thing twice;
 * - the listener's Familiar ↔ New choice, and the last mix, so Home shows it at once.
 */
object DjMemory {
    private const val PREFS = "kilex_dj_memory"
    private const val KEY_STATE = "state"
    private const val DAY = 24 * 60 * 60 * 1000L
    private const val PLAYED_FOR = 7 * DAY
    private const val SKIPPED_ONCE_FOR = DAY
    private const val SKIPPED_TWICE_FOR = 30 * DAY
    private const val SKIP_MS = 30_000L
    private const val SESSION_GAP = 3 * 60 * 60 * 1000L

    @Serializable
    data class Skip(val count: Int, val at: Long)

    @Serializable
    data class LastMix(
        val title: String,
        val intro: String? = null,
        val chips: List<String> = emptyList(),
        val covers: List<String> = emptyList(),
        val artists: List<String> = emptyList(),
        val at: Long = 0,
        val byAi: Boolean = true,
    )

    @Serializable
    data class State(
        val played: Map<String, Long> = emptyMap(),
        val skips: Map<String, Skip> = emptyMap(),
        val lines: List<String> = emptyList(),
        /** 0 familiar only … 3 mostly new; see DjRequest.newness. */
        val newness: Int = 1,
        /** METH DJ is beta and off until the listener turns it on (Customise Home). */
        val hidden: Boolean = true,
        /** METH: where the card sits on Home, a [com.meth.music.ui.screens.HomeDjPlace] ordinal. */
        val place: Int = 0,
        val lastMix: LastMix? = null,
        val sessionSkippedArtists: Map<String, Int> = emptyMap(),
        val sessionAt: Long = 0,
    )

    private val json = Json { ignoreUnknownKeys = true }
    private lateinit var app: Context
    private val _state = MutableStateFlow(State())
    val state: StateFlow<State> = _state.asStateFlow()

    /** The DJ's songs now in the queue, to tell its skips from the listener's other music. */
    @Volatile private var session: Set<String> = emptySet()

    fun init(context: Context) {
        app = context.applicationContext
        val saved = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_STATE, null)
        _state.value = saved?.let { runCatching { json.decodeFromString(State.serializer(), it) }.getOrNull() } ?: State()
        tidy()
    }

    private fun update(change: (State) -> State) {
        if (!::app.isInitialized) return
        val next = change(_state.value)
        _state.value = next
        app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(KEY_STATE, json.encodeToString(State.serializer(), next)).apply()
    }

    /** Old entries forgotten, so the memory stays small. */
    private fun tidy() {
        val now = System.currentTimeMillis()
        update { s ->
            s.copy(
                played = s.played.filterValues { now - it < PLAYED_FOR },
                skips = s.skips.filterValues { now - it.at < SKIPPED_TWICE_FOR },
            )
        }
    }

    /** Songs the DJ leaves out now. */
    fun blockedSongs(): Set<String> {
        val now = System.currentTimeMillis()
        val s = _state.value
        val skipped = s.skips.filter { (_, skip) ->
            now - skip.at < if (skip.count >= 2) SKIPPED_TWICE_FOR else SKIPPED_ONCE_FOR
        }.keys
        return s.played.filterValues { now - it < PLAYED_FOR }.keys + skipped
    }

    /** Artists skipped twice this session (lowercased, as DjPicker.mainArtist gives them). */
    fun blockedArtists(): Set<String> = currentSession().sessionSkippedArtists.filterValues { it >= 2 }.keys

    /** Artists skipped this session, most first, for the prompt's "avoid" line. */
    fun skippedArtists(): List<String> = currentSession().sessionSkippedArtists.entries.sortedByDescending { it.value }.map { it.key }

    private fun currentSession(): State {
        val s = _state.value
        return if (System.currentTimeMillis() - s.sessionAt > SESSION_GAP) s.copy(sessionSkippedArtists = emptyMap()) else s
    }

    fun recentLines(): List<String> = _state.value.lines

    /** The DJ's new queue: its songs, for telling skips apart. */
    fun startSession(songs: List<Song>) {
        session = songs.map { it.videoId }.toSet()
        update { s ->
            val fresh = System.currentTimeMillis() - s.sessionAt > SESSION_GAP
            s.copy(sessionAt = System.currentTimeMillis(), sessionSkippedArtists = if (fresh) emptyMap() else s.sessionSkippedArtists)
        }
    }

    fun extendSession(songs: List<Song>) {
        session = session + songs.map { it.videoId }
    }

    /**
     * A track finished or was left ([ListeningRecorder]): a DJ song heard for 30 seconds counts
     * as played (left out for a week); one left sooner is a skip, for the song and its artist.
     */
    fun onListened(song: Song, playedMs: Long, counted: Boolean) {
        if (song.videoId !in session) return
        val now = System.currentTimeMillis()
        if (counted || playedMs >= SKIP_MS) {
            update { it.copy(played = it.played + (song.videoId to now)) }
        } else if (playedMs > 0) {
            val artist = DjPicker.mainArtist(song)
            update { s ->
                val before = s.skips[song.videoId]?.count ?: 0
                s.copy(
                    skips = s.skips + (song.videoId to Skip(before + 1, now)),
                    sessionSkippedArtists = currentSession().sessionSkippedArtists + (artist to ((currentSession().sessionSkippedArtists[artist] ?: 0) + 1)),
                    sessionAt = now,
                )
            }
            // Two quick skips of new songs: a little more familiar next time.
            val newSkips = _state.value.skips.count { now - it.value.at < SESSION_GAP }
            if (newSkips >= 2 && _state.value.newness > 0 && newSkips % 2 == 0) setNewness(_state.value.newness - 1)
        }
    }

    fun remember(mix: LastMix, lines: List<String>) {
        update { s -> s.copy(lastMix = mix, lines = (s.lines + lines).takeLast(30)) }
    }

    fun setNewness(level: Int) = update { it.copy(newness = level.coerceIn(0, 3)) }

    fun setHidden(hidden: Boolean) = update { it.copy(hidden = hidden) }

    fun setPlace(place: Int) = update { it.copy(place = place) }

    /** "Clear DJ memory": what it played, skips, lines and the last mix (not the key or the choices). */
    fun clear() = update { it.copy(played = emptyMap(), skips = emptyMap(), lines = emptyList(), lastMix = null, sessionSkippedArtists = emptyMap()) }
}
