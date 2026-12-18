package com.meth.music.download

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import com.meth.music.data.settings.AppSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File

/**
 * METH: moves songs already downloaded to wherever "Save downloads to" points now: out of the
 * app into Music/METH, or back in. Only when the listener taps Move, never by itself.
 *
 * Counting reads the saved list of downloads only (each record names its file), so the
 * number on the card costs nothing. Moving is one song at a time, in the background: copy,
 * point the record at the copy, then delete the old file. A song stopped half-way keeps its
 * old file and record, so nothing is ever lost and a second tap finishes the rest.
 *
 * Left where they are: offline HLS packages (always private, a folder rather than a file),
 * and WebM files, which Android's Music folder does not take.
 */
object DownloadMover {
    private const val TAG = "BitChord"

    /** Moving now: done and total. Null when nothing is moving. */
    data class Progress(val done: Int, val total: Int)

    private val _progress = MutableStateFlow<Progress?>(null)
    val progress: StateFlow<Progress?> = _progress.asStateFlow()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private fun privateRoot(context: Context) = File(context.filesDir, "downloads").absolutePath

    /** Whether [raw] is a file inside the app (the "Inside METH" place). */
    private fun isPrivate(context: Context, raw: String): Boolean {
        if (!raw.startsWith("file://")) return false
        val path = runCatching { raw.toUri().path }.getOrNull() ?: return false
        return path.startsWith(privateRoot(context))
    }

    private fun isHls(raw: String) = "offline-hls" in raw

    private fun extensionOf(name: String) = name.substringAfterLast('.', "").lowercase()

    /** The downloads that are in the other place from where new ones go now, and can move. */
    fun waiting(context: Context): List<String> {
        val toPublic = AppSettings.exportDownloads.value
        if (toPublic && Build.VERSION.SDK_INT < Build.VERSION_CODES.Q &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED
        ) return emptyList()
        return Downloads.saved.value.filter { (_, raw) ->
            when {
                isHls(raw) -> false
                toPublic -> isPrivate(context, raw) && extensionOf(raw) != "webm"
                else -> !isPrivate(context, raw)
            }
        }.keys.toList()
    }

    /** Starts moving every song [waiting] names. A second call while moving does nothing. */
    fun start(context: Context) {
        if (_progress.value != null) return
        val app = context.applicationContext
        val ids = waiting(app)
        if (ids.isEmpty()) return
        val toPublic = AppSettings.exportDownloads.value
        _progress.value = Progress(0, ids.size)
        scope.launch {
            try {
                ids.forEachIndexed { index, id ->
                    runCatching { moveOne(app, id, toPublic) }
                        .onFailure { Log.w(TAG, "could not move $id: ${it.message}") }
                    _progress.value = Progress(index + 1, ids.size)
                }
            } finally {
                _progress.value = null
            }
        }
    }

    private fun moveOne(context: Context, videoId: String, toPublic: Boolean) {
        val raw = Downloads.saved.value[videoId] ?: return
        val old = raw.toUri()
        val name = nameOf(context, old) ?: return
        val pending = DownloadStore.begin(context, name, mimeFor(name), public = toPublic)
        try {
            val input = context.contentResolver.openInputStream(old) ?: error("can't read $name")
            input.use { src -> pending.openStream().use { dst -> src.copyTo(dst) } }
            val fresh = pending.commit()
            // The record follows the copy first; only then does the old file go.
            Downloads.moved(videoId, fresh.toString())
            DownloadStore.delete(context, old)
        } catch (e: Exception) {
            pending.abort()
            throw e
        }
    }

    private fun nameOf(context: Context, uri: Uri): String? =
        if (uri.scheme == "file") {
            uri.path?.let { File(it).name }
        } else {
            runCatching {
                context.contentResolver.query(uri, arrayOf(MediaStore.MediaColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                    if (c.moveToFirst()) c.getString(0) else null
                }
            }.getOrNull()
        }

    private fun mimeFor(name: String) = when (extensionOf(name)) {
        "m4a", "mp4" -> "audio/mp4"
        "aac" -> "audio/aac"
        "flac" -> "audio/flac"
        "wav" -> "audio/x-wav"
        "mp3" -> "audio/mpeg"
        "ogg", "opus" -> "audio/ogg"
        "webm" -> "audio/webm"
        else -> "audio/mp4"
    }
}
