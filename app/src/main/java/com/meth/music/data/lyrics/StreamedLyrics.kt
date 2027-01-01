package com.meth.music.data.lyrics

import android.content.Context
import java.io.File

/**
 * METH: lyrics a streamed song has already shown, kept so it can show them again offline.
 *
 * A download carries its own lyrics (see [EmbeddedLyrics]), but most listening
 * is a stream: the provider answered once, the player drew it, and the moment
 * the phone loses signal that song has no words even though it had them five
 * minutes ago. This keeps the answer by track id.
 *
 * Word timings are written in the enhanced form where the source gave them, so
 * a cached song lights up word by word exactly as it did online. Plain LRC
 * would lose that, which is the difference between a cache and half a cache.
 *
 * Only a song's own lyrics are kept, keyed by its id, and the folder is capped
 * by count and age: this is a convenience, not an archive.
 */
object StreamedLyrics {

    private const val FOLDER = "stream-lyrics"
    private const val MAX_FILES = 400
    private const val MAX_AGE_MS = 90L * 24 * 60 * 60 * 1000

    /** The lyrics [lines] as text for storage: word-timed when they have timings. */
    internal fun format(lines: List<LyricLine>): String =
        lines.toEnhancedLrc().ifBlank { lines.toLrc() }

    /** [text] back as lines, with the same final pass network and file lyrics get. */
    internal fun parse(text: String): List<LyricLine>? =
        EmbeddedLyrics.linesOf(text)?.withBackgroundVocals()

    /** Keeps [lines] for [videoId]. Never throws: a failed write is not a failed song. */
    fun save(context: Context, videoId: String, lines: List<LyricLine>) {
        if (videoId.isBlank()) return
        val text = format(lines)
        if (text.isBlank()) return
        runCatching {
            val file = fileFor(context, videoId)
            file.parentFile?.mkdirs()
            file.writeText(text)
            file.setLastModified(System.currentTimeMillis())
            prune(file.parentFile)
        }
    }

    /** The lyrics this track showed before, or null. */
    fun read(context: Context, videoId: String): List<LyricLine>? {
        if (videoId.isBlank()) return null
        return runCatching {
            val file = fileFor(context, videoId)
            if (!file.isFile || file.length() !in 1..64_000L) return null
            file.setLastModified(System.currentTimeMillis())
            parse(file.readText())
        }.getOrNull()
    }

    private fun fileFor(context: Context, videoId: String): File =
        File(File(context.filesDir, FOLDER), "${videoId.replace(Regex("[^A-Za-z0-9_-]"), "_")}.lrc")

    /** Oldest files out first, so the folder stays a recent memory rather than a growing one. */
    private fun prune(folder: File?) {
        val files = folder?.listFiles()?.filter { it.isFile } ?: return
        val now = System.currentTimeMillis()
        val expired = files.filter { now - it.lastModified() > MAX_AGE_MS }
        expired.forEach { it.delete() }
        val left = files - expired.toSet()
        if (left.size <= MAX_FILES) return
        left.sortedBy { it.lastModified() }.take(left.size - MAX_FILES).forEach { it.delete() }
    }
}
