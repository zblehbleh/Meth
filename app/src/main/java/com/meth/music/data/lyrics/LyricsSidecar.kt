package com.meth.music.data.lyrics

import android.content.Context
import java.io.File
import java.security.MessageDigest

/**
 * METH: lyrics for a download whose file can't hold them (MP3, OGG, AAC, WAV: the app has no
 * tagger for those). Kept in the app's own storage, named after the saved file's address, and
 * read back by [EmbeddedLyrics] the same as lyrics inside a file.
 */
object LyricsSidecar {
    private const val FOLDER = "download-lyrics"
    private const val MAX_BYTES = 1024 * 1024L

    private fun fileFor(context: Context, uri: String): File {
        val digest = MessageDigest.getInstance("SHA-1").digest(uri.toByteArray())
        val name = digest.joinToString("") { "%02x".format(it) }
        return File(File(context.filesDir, FOLDER), "$name.lrc")
    }

    /** Saves [text] for the download at [uri]. Never throws. */
    fun save(context: Context, uri: String, text: String?) {
        if (text.isNullOrBlank()) return
        runCatching {
            val file = fileFor(context, uri)
            file.parentFile?.mkdirs()
            file.writeText(text)
        }
    }

    /** The lyrics saved for the download at [uri], or null. */
    fun read(context: Context, uri: String): String? = runCatching {
        fileFor(context, uri).takeIf { it.isFile && it.length() in 1..MAX_BYTES }?.readText()
    }.getOrNull()?.takeIf { it.isNotBlank() }

    /** Forgets the lyrics of a removed download. */
    fun delete(context: Context, uri: String) {
        runCatching { fileFor(context, uri).delete() }
    }
}
