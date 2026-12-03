package com.meth.music.extension

import android.content.Context
import com.meth.music.data.model.Song
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json

/**
 * METH: the Spotify song the listener picked by hand for a local file (Match on Spotify, in the
 * song's menu). A file's tags can differ from Spotify's ("Kessoku Band" for "結束バンド"), so the
 * automatic search finds nothing; the pick fixes that for good.
 *
 * Used by Send listens ([ListenMirror] gives the id, no search), and by Canvas and lyrics
 * ([named]: they search with Spotify's title and artist). Kept on the phone only.
 */
object LocalSpotifyMatch {
    @Serializable
    data class Pick(val id: String, val title: String, val artist: String, val album: String? = null)

    private const val PREFS = "meth_local_spotify"
    private const val KEY = "picks"
    private val json = Json { ignoreUnknownKeys = true }
    private val serializer = MapSerializer(String.serializer(), Pick.serializer())

    private var context: Context? = null
    private val _picks = MutableStateFlow<Map<String, Pick>>(emptyMap())
    val picks: StateFlow<Map<String, Pick>> = _picks

    fun init(context: Context) {
        this.context = context.applicationContext
        val text = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null) ?: return
        _picks.value = runCatching { json.decodeFromString(serializer, text) }.getOrDefault(emptyMap())
    }

    /** Whether [song] is a file on the phone (the only songs a pick is for). */
    fun isLocal(song: Song): Boolean = song.localUri != null || song.localPath != null

    fun pickFor(song: Song): Pick? = if (isLocal(song)) pickFor(song.videoId, song.localUri) else null

    /** The pick for a local song known only by its ids (the lyrics lookup has no [Song]). */
    fun pickFor(videoId: String, localUri: String?): Pick? =
        _picks.value.takeIf { it.isNotEmpty() }?.get(videoId.ifBlank { localUri.orEmpty() })

    fun set(song: Song, pick: Pick?) {
        val key = song.videoId.ifBlank { song.localUri.orEmpty() }
        if (key.isBlank()) return
        _picks.value = if (pick == null) _picks.value - key else _picks.value + (key to pick)
        context?.getSharedPreferences(PREFS, Context.MODE_PRIVATE)?.edit()
            ?.putString(KEY, json.encodeToString(serializer, _picks.value))?.apply()
    }

    /** [song] with Spotify's title, artist and album when a pick was made for it; else [song] itself. */
    fun named(song: Song): Song = pickFor(song)?.let {
        song.copy(title = it.title, artist = it.artist, albumName = it.album ?: song.albumName)
    } ?: song
}
