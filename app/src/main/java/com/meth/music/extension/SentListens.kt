package com.meth.music.extension

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * METH: a plain list of the songs METH sent to the extension's service history (Spotify), newest
 * first, kept on the phone. Shown under Settings → Extensions → Send listens. Only what METH sent:
 * nothing is read back from Spotify.
 */
object SentListens {
    class Entry(val title: String, val artist: String, val atMs: Long)

    private const val FILE = "sent_listens.json"
    private const val MAX = 200

    private val _entries = MutableStateFlow<List<Entry>>(emptyList())
    val entries: StateFlow<List<Entry>> = _entries.asStateFlow()

    @Volatile private var loaded = false

    /** Reads the saved list once. Call off the main thread. */
    fun load(context: Context) {
        if (loaded) return
        loaded = true
        _entries.value = runCatching {
            val array = JSONArray(File(context.filesDir, FILE).readText())
            (0 until array.length()).map { i ->
                val o = array.getJSONObject(i)
                Entry(o.optString("title"), o.optString("artist"), o.optLong("at"))
            }
        }.getOrDefault(emptyList())
    }

    /** Adds one song at the top and saves. Call off the main thread. */
    fun add(context: Context, title: String, artist: String) {
        load(context)
        val next = (listOf(Entry(title, artist, System.currentTimeMillis())) + _entries.value).take(MAX)
        _entries.value = next
        save(context, next)
    }

    /** Empties the list. */
    fun clear(context: Context) {
        _entries.value = emptyList()
        runCatching { File(context.filesDir, FILE).delete() }
    }

    private fun save(context: Context, list: List<Entry>) {
        runCatching {
            val array = JSONArray()
            list.forEach { array.put(JSONObject().put("title", it.title).put("artist", it.artist).put("at", it.atMs)) }
            val file = File(context.filesDir, FILE)
            val temp = File(context.filesDir, "$FILE.tmp")
            temp.writeText(array.toString())
            if (!temp.renameTo(file)) { file.delete(); temp.renameTo(file) }
        }
    }
}
