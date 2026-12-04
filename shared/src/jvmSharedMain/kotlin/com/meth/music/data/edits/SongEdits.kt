package com.meth.music.data.edits

import com.meth.music.data.model.ArtistRef
import com.meth.music.data.model.Song
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import java.io.File

/**
 * METH: what the listener changed on a song by hand (the Edit song sheet; idea from Mochy Music,
 * GPL-3.0). A null field follows the service; a set one wins everywhere: lists, player, lock
 * screen, Discord, downloads. Kept on the phone in one small file, keyed by the song's id.
 */
@Serializable
data class SongEdit(
    val title: String? = null,
    val artist: String? = null,
    val album: String? = null,
    val year: Int? = null,
    /** A cover link from a service, or a file:// picture copied into METH. */
    val cover: String? = null,
    /** Lyrics the listener loaded from a file (LRC or plain text). */
    val lyrics: String? = null,
    /** "Pick the audio": the YouTube video whose sound plays for this song. */
    val audioId: String? = null,
    /** The YouTube video shown in video mode; null follows the audio. */
    val videoId: String? = null,
    /** "No video": this song never shows one. */
    val noVideo: Boolean = false,
) {
    val isEmpty: Boolean
        get() = this == SongEdit()
}

object SongEdits {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = false }
    private val serializer = MapSerializer(String.serializer(), SongEdit.serializer())

    private val _all = MutableStateFlow<Map<String, SongEdit>>(emptyMap())
    val all: StateFlow<Map<String, SongEdit>> = _all

    @Volatile private var file: File? = null

    /** Read once at start-up, off the main thread. A broken file reads as no edits. */
    fun load(target: File) {
        file = target
        _all.value = runCatching {
            if (target.exists()) json.decodeFromString(serializer, target.readText()) else emptyMap()
        }.getOrDefault(emptyMap())
    }

    /** The edit for [id] (a song's videoId, or a Spotify id), if any. */
    fun of(id: String?): SongEdit? = id?.let { _all.value[it] }

    /** The edit for [song]: by its id first, then by its service id. */
    fun of(song: Song): SongEdit? = of(song.videoId) ?: of(song.externalId)

    /** Saves [edit] for [id]; an empty edit removes it. */
    fun set(id: String, edit: SongEdit) {
        _all.value = if (edit.isEmpty) _all.value - id else _all.value + (id to edit)
        save()
    }

    /** [song] with its edits laid over it; the same object when it has none. */
    fun apply(song: Song): Song {
        val edit = of(song) ?: return song
        val artistChanged = edit.artist != null && edit.artist != song.artist
        return song.copy(
            title = edit.title ?: song.title,
            artist = edit.artist ?: song.artist,
            // Picked by hand: the names stand alone (no link to a page that may be someone else's).
            artists = if (artistChanged) edit.artist!!.split(", ").map { ArtistRef(name = it.trim()) } else song.artists,
            albumName = edit.album ?: song.albumName,
            thumbnailUrl = edit.cover ?: song.thumbnailUrl,
        )
    }

    /** The YouTube video to play for [videoId] when the listener picked other audio. */
    fun audioFor(videoId: String): String? = of(videoId)?.audioId?.takeIf { it != videoId }

    private fun save() {
        val target = file ?: return
        val snapshot = _all.value
        runCatching {
            val temp = File(target.parentFile, target.name + ".tmp")
            temp.writeText(json.encodeToString(serializer, snapshot))
            if (!temp.renameTo(target)) { target.delete(); temp.renameTo(target) }
        }
    }
}
