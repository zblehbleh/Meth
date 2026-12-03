package com.meth.music.ui.components

import android.content.Context
import com.meth.music.data.YtMusicRepository
import com.meth.music.data.model.Provider
import com.meth.music.data.model.Song
import com.meth.music.data.model.UserPlaylist
import com.meth.music.data.sources.TrackMatcher
import com.meth.music.extension.CardKind
import com.meth.music.extension.ExtCard
import com.meth.music.extension.ExtSong
import com.meth.music.extension.ExtensionCalls
import com.meth.music.extension.KilexSpotify
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

/**
 * METH "Saved in" (a listener's request): which of the listener's playlists already hold a song,
 * so Save to playlist shows them ticked and can take the song out again.
 *
 * Each playlist is read once and kept for a few minutes (a YouTube playlist's rows with their
 * per-entry ids, a Spotify playlist's song ids), so the sheet opens with its ticks at once the
 * next time. Spotify's Liked Songs asks Spotify directly. A song is found by its id on that
 * service, else by title and artist (a Spotify song in a YouTube playlist, or the other way).
 * Never on the main thread; a playlist that can't be read stays unknown, never "not in it".
 */
object SavedIn {
    /** A YouTube playlist's rows, a Spotify one's songs, and when they were read. */
    private class Read(val at: Long, val youtube: List<Song> = emptyList(), val spotify: List<ExtSong> = emptyList())

    private val reads = ConcurrentHashMap<String, Read>()
    private const val KEEP_MS = 5 * 60_000L
    private const val MAX_PAGES = 40
    private val gate = Semaphore(3)

    /**
     * For each of [playlists], whether it holds [song]: reported through [onEach] as each one is
     * known (true or false), with, for a YouTube playlist that holds it, the row to take out.
     */
    suspend fun check(
        context: Context,
        song: Song,
        playlists: List<UserPlaylist>,
        isLikedOnYouTube: (Song) -> Boolean,
        onEach: (playlistId: String, holds: Boolean, row: Song?) -> Unit,
    ) = withContext(Dispatchers.IO) {
        coroutineScope {
            playlists.map { playlist ->
                async {
                    gate.withPermit {
                        val answer = runCatching { holds(context, song, playlist, isLikedOnYouTube) }.getOrNull()
                        if (answer != null) withContext(Dispatchers.Main) { onEach(playlist.playlistId, answer.first, answer.second) }
                    }
                }
            }.awaitAll()
        }
    }

    /** After a change made here, so the next check reads the playlist again. */
    fun forget(playlistId: String) {
        reads.remove(playlistId)
    }

    private suspend fun holds(context: Context, song: Song, playlist: UserPlaylist, likedOnYouTube: (Song) -> Boolean): Pair<Boolean, Song?>? {
        if (playlist.provider == Provider.EXTENSION) return holdsOnSpotify(context, song, playlist)?.let { it to null }
        if (playlist.playlistId == "LM") return likedOnYouTube(song) to null
        val rows = fresh(playlist.playlistId)?.youtube ?: run {
            val read = YtMusicRepository.playlistEntries(playlist.browseId).getOrNull() ?: return null
            reads[playlist.playlistId] = Read(System.currentTimeMillis(), youtube = read)
            read
        }
        val row = rows.firstOrNull { it.videoId == song.videoId }
            ?: rows.firstOrNull { TrackMatcher.matches(it, song.title, song.artist) }
        return (row != null) to row
    }

    private suspend fun holdsOnSpotify(context: Context, song: Song, playlist: UserPlaylist): Boolean? {
        val editor = ExtensionCalls.editor() ?: return null
        val id = song.externalId?.takeIf { it.isNotBlank() }
        if (playlist.playlistId == KilexSpotify.LIKED_ID && id != null) {
            ExtensionCalls.liked(editor, listOf(id)).firstOrNull()?.let { return it }
        }
        fun matches(found: List<ExtSong>) = found.any { candidate ->
            if (id != null) candidate.id == id
            else TrackMatcher.matches(Song(videoId = candidate.id, title = candidate.title, artist = candidate.artist, thumbnailUrl = null), song.title, song.artist)
        }
        fresh(playlist.playlistId)?.spotify?.let { return matches(it) }
        // The copy saved on the phone answers a yes at once; a no is read again from Spotify.
        ExtensionCalls.cachedPage(context, editor.id, playlist.playlistId)?.songs?.let { if (matches(it)) return true }
        val card = ExtCard(playlist.playlistId, CardKind.PLAYLIST, playlist.title)
        val all = mutableListOf<ExtSong>()
        var cursor: String? = null
        var pages = 0
        do {
            val page = ExtensionCalls.page(editor, card, cursor) ?: return if (all.isEmpty()) null else matches(all)
            all += page.songs
            if (matches(page.songs)) {
                return true
            }
            cursor = page.next
            pages++
        } while (cursor != null && pages < MAX_PAGES)
        reads[playlist.playlistId] = Read(System.currentTimeMillis(), spotify = all)
        return matches(all)
    }

    private fun fresh(playlistId: String): Read? =
        reads[playlistId]?.takeIf { System.currentTimeMillis() - it.at < KEEP_MS }
}
