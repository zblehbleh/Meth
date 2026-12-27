package com.meth.music.data.local

import android.content.Context
import com.meth.music.data.TrackLog
import com.meth.music.data.model.Provider
import com.meth.music.data.model.Song
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File

/**
 * METH: the songs actually heard on this phone, newest first, for the History page.
 *
 * Unlike the account's remote history (which contains contexts, saved rows and tracks played
 * elsewhere) this is the same local event log Revera keeps: a listen counts after 30 seconds and
 * carries the exact track, source and time. Kept as JSON lines beside the other app files.
 */
object ListenHistory {
    private const val FILE_NAME = "listen_history.jsonl"
    private const val MAX_ENTRIES = 500
    private const val MAX_FILE_BYTES = 1_000_000L

    @Serializable
    private data class Row(
        val at: Long,
        val id: String,
        val title: String,
        val artist: String,
        val album: String? = null,
        val art: String? = null,
        val duration: String? = null,
        val externalId: String? = null,
        val origin: String? = null,
        val localUri: String? = null,
        val localPath: String? = null,
    )

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val lock = Any()
    @Volatile private var file: File? = null
    @Volatile private var lastId: String? = null
    @Volatile private var lastRecordedAt: Long = 0L

    fun init(context: Context) {
        file = File(context.filesDir, FILE_NAME)
    }

    fun record(song: Song) {
        if (song.title.isBlank() || song.videoId.isBlank()) return
        val f = file ?: return
        val now = System.currentTimeMillis()
        val previous = lastId
        if (song.videoId == previous && now - lastRecordedAt < SAME_TRACK_MS) return
        lastId = song.videoId
        lastRecordedAt = now
        val row = Row(
            at = now,
            id = song.videoId,
            title = song.title,
            artist = song.artist,
            album = song.albumName,
            art = song.thumbnailUrl,
            duration = song.durationText,
            externalId = song.externalId,
            origin = song.origin?.name,
            localUri = song.localUri,
            localPath = song.localPath,
        )
        runCatching {
            synchronized(lock) {
                f.parentFile?.mkdirs()
                f.appendText(json.encodeToString(Row.serializer(), row) + "\n")
                if (f.length() > MAX_FILE_BYTES) trimLocked(f)
            }
        }.onFailure { TrackLog.w("ListenHistory", "could not record history: ${it.message}") }
    }

    /** One song heard on this phone and when it started, newest first. */
    data class Recent(val song: Song, val at: Long)

    /** The most recent listens on this phone, newest first, one row per track. */
    fun recent(limit: Int = 200): List<Song> = recentTimed(limit).map { it.song }

    /** Like [recent], with each listen's timestamp for ordering the History page. */
    fun recentTimed(limit: Int = 200): List<Recent> {
        val f = file ?: return emptyList()
        return synchronized(lock) {
            if (!f.exists()) return emptyList()
            val rows = runCatching {
                f.readLines().mapNotNull { line ->
                    runCatching { json.decodeFromString(Row.serializer(), line) }.getOrNull()
                }
            }.getOrDefault(emptyList())
            rows.asReversed()
                .mapNotNull { row -> toSong(row)?.let { Recent(it, row.at) } }
                .distinctBy { it.song.videoId }
                .take(limit)
        }
    }

    private fun toSong(row: Row): Song? {
        if (row.title.isBlank() || row.id.isBlank()) return null
        val origin = runCatching { Provider.valueOf(row.origin ?: "") }.getOrNull() ?: Provider.YOUTUBE_MUSIC
        return Song(
            videoId = row.id,
            title = row.title,
            artist = row.artist,
            thumbnailUrl = row.art,
            durationText = row.duration,
            albumName = row.album,
            externalId = row.externalId,
            origin = origin,
            localUri = row.localUri,
            localPath = row.localPath,
        )
    }

    private fun trimLocked(f: File) {
        val lines = f.readLines().takeLast(MAX_ENTRIES)
        f.writeText(lines.joinToString("\n", postfix = if (lines.isEmpty()) "" else "\n"))
    }

    private const val SAME_TRACK_MS = 60_000L
}
