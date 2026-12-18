/*
 * Kilex Music — built on BitChord (https://github.com/kushagrasinghx/BitChord).
 * Licensed under the GNU General Public License v3.0; see LICENSE.
 */
package com.meth.music.data.spotify

import com.meth.music.data.model.Song
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.util.concurrent.ConcurrentHashMap

/**
 * Which YouTube Music song each Spotify track turned out to be, kept on the phone.
 *
 * Without it every Spotify playlist page searched YouTube Music again for every row,
 * every time it was opened. With it a page opened before fills in at once.
 *
 * Built for speed:
 * - Reads are a [ConcurrentHashMap] lookup — no disk, no lock, safe on the main thread.
 * - The file is read once ([load], off the main thread at startup).
 * - Writes are batched: a change schedules one save [SAVE_DELAY_MS] later, so a
 *   playlist matching 500 rows writes the file a handful of times, not 500.
 * - The file is replaced atomically (temp file + rename), so a crash never leaves
 *   half a cache.
 *
 * A "no match" is remembered too, for [MISS_TTL_MS], so a song missing from YouTube
 * Music isn't searched for on every open, but is tried again later in case it
 * was added.
 *
 * Bumping [MATCHER_VERSION] drops every saved answer, for when the matching rules
 * change and old answers can't be trusted.
 */
object SpotifyMatchCache {

    /** Raise when the matching rules change: every saved answer is then dropped. */
    const val MATCHER_VERSION = 1

    internal const val MISS_TTL_MS = 1L * 24 * 60 * 60 * 1000
    /** Kilex: raised when "no match" got harder to reach (videos are searched too since 2). */
    private const val MISS_VERSION = 2
    internal const val SAVE_DELAY_MS = 2_000L
    internal const val MAX_ENTRIES = 20_000

    /** What is remembered about one Spotify track. */
    @Serializable
    data class Entry(
        /** Null for "looked, and YouTube Music has no version of it". */
        val videoId: String? = null,
        val title: String? = null,
        val artist: String? = null,
        val thumbnailUrl: String? = null,
        val durationText: String? = null,
        val artistId: String? = null,
        val albumId: String? = null,
        val albumName: String? = null,
        val isExplicit: Boolean? = null,
        val savedAtMs: Long = 0,
    ) {
        val isMiss: Boolean get() = videoId == null
    }

    @Serializable
    private data class FileContents(
        val version: Int,
        val entries: Map<String, Entry>,
        /** Kilex: the "no match" answers' rules; older ones are looked for again. */
        val missVersion: Int = 0,
    )

    /** The answer for one Spotify track. */
    sealed interface Lookup {
        /** Never looked up, or the saved "no match" is too old to trust. */
        data object Unknown : Lookup
        /** Looked, and YouTube Music has no version of it. */
        data object Missing : Lookup
        data class Found(val song: Song) : Lookup
    }

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = false }
    private val entries = ConcurrentHashMap<String, Entry>()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile private var file: File? = null
    @Volatile private var saveJob: Job? = null

    /** The clock, replaceable in tests. */
    internal var now: () -> Long = System::currentTimeMillis

    /**
     * Reads the saved cache from [file]. Call once, off the main thread. Until it is
     * called the cache still works, in memory only.
     */
    fun load(file: File) {
        this.file = file
        val saved = runCatching {
            if (file.isFile) json.decodeFromString<FileContents>(file.readText()) else null
        }.getOrNull()
        if (saved != null && saved.version == MATCHER_VERSION) {
            // Anything matched in memory before the file was read wins.
            // Kilex: a "no match" from before videos were searched too is asked again.
            saved.entries.forEach { (id, entry) ->
                if (!entry.isMiss || saved.missVersion >= MISS_VERSION) entries.putIfAbsent(id, entry)
            }
        }
    }

    /** The saved answer for Spotify track [externalId]. */
    fun lookup(externalId: String): Lookup {
        val entry = entries[externalId] ?: return Lookup.Unknown
        if (entry.isMiss) {
            return if (now() - entry.savedAtMs < MISS_TTL_MS) Lookup.Missing else Lookup.Unknown
        }
        return Lookup.Found(entry.toSong(externalId))
    }

    /** Remembers that Spotify track [externalId] is [song] on YouTube Music. */
    fun rememberMatch(externalId: String, song: Song) {
        if (externalId.isBlank() || song.videoId.isBlank()) return
        entries[externalId] = Entry(
            videoId = song.videoId,
            title = song.title,
            artist = song.artist,
            thumbnailUrl = song.thumbnailUrl,
            durationText = song.durationText,
            artistId = song.artistId,
            albumId = song.albumId,
            albumName = song.albumName,
            isExplicit = song.isExplicit,
            savedAtMs = now(),
        )
        scheduleSave()
    }

    /** Remembers that YouTube Music has no version of Spotify track [externalId]. */
    fun rememberMissing(externalId: String) {
        if (externalId.isBlank()) return
        entries[externalId] = Entry(savedAtMs = now())
        scheduleSave()
    }

    /** Drops the saved answer, e.g. when the matched video no longer plays. */
    fun forget(externalId: String) {
        if (entries.remove(externalId) != null) scheduleSave()
    }

    internal val size: Int get() = entries.size

    /** Empties the cache in memory (tests). */
    internal fun clearForTest() {
        saveJob?.cancel()
        entries.clear()
        file = null
    }

    /** Writes the file now (tests, and anything that must not wait). */
    fun saveNow() {
        val target = file ?: return
        trim()
        val text = json.encodeToString(FileContents.serializer(), FileContents(MATCHER_VERSION, HashMap(entries), MISS_VERSION))
        runCatching {
            target.parentFile?.mkdirs()
            val temp = File(target.path + ".tmp")
            temp.writeText(text)
            if (!temp.renameTo(target)) {
                // Windows (desktop) won't rename over an existing file.
                target.delete()
                temp.renameTo(target)
            }
        }
    }

    private fun scheduleSave() {
        if (file == null || saveJob?.isActive == true) return
        saveJob = scope.launch {
            delay(SAVE_DELAY_MS)
            saveNow()
        }
    }

    /** Keeps the file bounded: the oldest answers go first. */
    private fun trim() {
        val extra = entries.size - MAX_ENTRIES
        if (extra <= 0) return
        entries.entries
            .sortedBy { it.value.savedAtMs }
            .take(extra)
            .forEach { entries.remove(it.key, it.value) }
    }

    private fun Entry.toSong(externalId: String) = Song(
        videoId = videoId!!,
        title = title.orEmpty(),
        artist = artist.orEmpty(),
        thumbnailUrl = thumbnailUrl,
        durationText = durationText,
        artistId = artistId,
        albumId = albumId,
        albumName = albumName,
        isExplicit = isExplicit,
        externalId = externalId,
    )
}
