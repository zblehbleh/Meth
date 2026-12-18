package com.meth.music.extension

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.meth.music.data.model.Provider
import com.meth.music.data.model.Song
import com.meth.music.data.model.UserPlaylist
import com.meth.music.data.sources.TrackMatcher
import com.meth.music.data.spotify.SpotifyImporter
import com.meth.music.data.spotify.SpotifyTrack
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.sync.withLock

/**
 * Kilex Music: the account things done on the extension's side (Spotify) — liking a song, adding
 * songs to its playlists, its radio — for songs that play from YouTube Music. A song that came
 * from Spotify carries its Spotify id; any other is looked for there by its title and artist.
 */
object KilexSpotify {

    /** The extension's track for [song]: its own id when it came from there, else found by search. */
    suspend fun trackIdFor(song: Song): String? {
        song.externalId?.takeIf { it.isNotBlank() }?.let { return it }
        val extension = ExtensionHost.serving(ExtensionFeature.SEARCH).firstOrNull() ?: return null
        val artist = song.artist.substringBefore(",").substringBefore(" & ").trim()
        val target = TrackMatcher.Target(song.title, song.artist)
        fun pick(found: List<ExtSong>) = found.firstOrNull { TrackMatcher.matches(it.asSong(), song.title, song.artist) }?.id
            ?: found.firstOrNull { SpotifyImporter.looseMatch(it.asSong(), target) }?.id
        val first = ExtensionCalls.searchOne(extension, listOf(song.title, artist).filter { it.isNotBlank() }.joinToString(" "), SearchKind.SONGS)
            ?.songs.orEmpty()
        pick(first)?.let { return it }
        // YouTube titles carry extras Spotify's don't ("(Official Video)", "ft. …"): try the bare title.
        val bare = song.title.replace(Regex("""\s*[\(\[][^\)\]]*[\)\]]"""), "").substringBefore(" ft").substringBefore(" feat").trim()
        if (bare.isBlank()) return null
        val second = ExtensionCalls.searchOne(extension, "$bare $artist".trim(), SearchKind.SONGS)?.songs.orEmpty()
        return pick(second)
    }

    /** METH: Spotify's [song] as a row that plays Spotify's own audio; null when that can't play now. */
    fun directSong(song: ExtSong): Song? = com.meth.music.data.sources.ExtensionPlayback.direct(
        Song(
            videoId = com.meth.music.data.model.SPOTIFY_MISSING_PREFIX + song.id,
            title = song.title,
            artist = song.artist,
            thumbnailUrl = song.imageUrl,
            durationText = song.durationMs.takeIf { it > 0 }?.let { ms -> "%d:%02d".format(ms / 60000, ms / 1000 % 60) },
            albumName = song.album,
            externalId = song.id,
            origin = Provider.EXTENSION,
        ),
    )

    /** What happened to a like sent to the extension. */
    enum class Like { TOOK, KEPT_FOR_LATER, REFUSED, NOT_THERE }

    /** [song] liked or un-liked on the extension's side, the Melo way (see [ExtensionLikes]); with its id there. */
    suspend fun like(song: Song, liked: Boolean): Pair<Like, String?> {
        ExtensionCalls.editor() ?: return (Like.NOT_THERE to null).also {
            com.meth.music.data.TrackLog.w("KilexSpotify", "Spotify like: no connected extension can edit", about = song.videoId)
        }
        val id = trackIdFor(song) ?: return (Like.NOT_THERE to null).also {
            com.meth.music.data.TrackLog.w("KilexSpotify", "Spotify like: \"${song.title}\" wasn't found on Spotify", about = song.videoId)
        }
        val outcome = when (ExtensionLikes.set(id, liked)) {
            ExtensionLikes.Outcome.TOOK -> Like.TOOK
            ExtensionLikes.Outcome.KEPT_FOR_LATER -> Like.KEPT_FOR_LATER
            ExtensionLikes.Outcome.REFUSED -> Like.REFUSED
        }
        return outcome to id
    }

    /**
     * [songs] added to the extension's [playlist] (Liked Songs: liked). Returns the songs that
     * went in, each with its id there, and how many didn't (not found there, or refused).
     */
    suspend fun addToPlaylist(playlist: UserPlaylist, songs: List<Song>): Pair<List<Pair<Song, String>>, Int> {
        val editor = ExtensionCalls.editor() ?: return emptyList<Pair<Song, String>>() to songs.size
        val found = songs.mapNotNull { song -> trackIdFor(song)?.let { song to it } }.distinctBy { it.second }
        if (found.size < songs.size) com.meth.music.data.TrackLog.w("KilexSpotify", "Spotify playlist add: ${songs.size - found.size} of ${songs.size} songs weren't found on Spotify")
        if (found.isEmpty()) return emptyList<Pair<Song, String>>() to songs.size
        val ids = found.map { it.second }
        val took = if (playlist.playlistId == LIKED_ID) {
            ids.map { ExtensionLikes.set(it, true) }.all { it != ExtensionLikes.Outcome.REFUSED }
        } else {
            ExtensionCalls.addToPlaylist(editor, playlist.playlistId, ids)
        }
        return if (took) found to songs.size - found.size else emptyList<Pair<Song, String>>() to songs.size
    }

    /** One copy of [song] taken out of the extension's playlist [playlistId] (Liked Songs: un-liked). */
    suspend fun removeFromPlaylist(playlistId: String, song: Song): String? {
        val editor = ExtensionCalls.editor() ?: return null
        val id = trackIdFor(song) ?: return null
        val took = if (playlistId == LIKED_ID) ExtensionLikes.set(id, false) != ExtensionLikes.Outcome.REFUSED
        else ExtensionCalls.removeFromPlaylist(editor, playlistId, listOf(id))
        return id.takeIf { took }
    }

    suspend fun renamePlaylist(playlistId: String, name: String): Boolean {
        val editor = ExtensionCalls.editor() ?: return false
        return ExtensionCalls.renamePlaylist(editor, playlistId, name)
    }

    suspend fun deletePlaylist(playlistId: String): Boolean {
        val editor = ExtensionCalls.editor() ?: return false
        return ExtensionCalls.deletePlaylist(editor, playlistId)
    }

    /**
     * A new playlist [name] on the extension's side holding [songs] (each found there first).
     * Its card goes first in the saved Library at once, and [changes] tells the screens.
     */
    suspend fun createPlaylist(context: Context, name: String, songs: List<Song>): ExtCard? {
        val editor = ExtensionCalls.editor() ?: return null
        val ids = songs.mapNotNull { trackIdFor(it) }.distinct()
        val card = ExtensionCalls.createPlaylist(editor, name, ids) ?: return null
        val library = ExtensionCalls.cachedLibrary(context, editor.id).orEmpty()
        val named = card.copy(
            subtitle = card.subtitle.ifBlank { mine(library).firstOrNull()?.subtitle ?: owner(library).orEmpty() },
            mine = true,
        )
        val likedFirst = library.filter { it.id == LIKED_ID } + named + library.filterNot { it.id == LIKED_ID || it.id == named.id }
        ExtensionCalls.saveLibrary(context, editor.id, likedFirst)
        owned.update { it + named.id }
        _changes.tryEmit(Unit)
        return named
    }

    private val _changes = kotlinx.coroutines.flow.MutableSharedFlow<Unit>(extraBufferCapacity = 4)

    /** Tells the screens the extension's saved Library changed here (a playlist made, say). */
    val changes: kotlinx.coroutines.flow.SharedFlow<Unit> = _changes

    private val owned = MutableStateFlow<Set<String>>(emptySet())

    /** Whether the extension's playlist [cardId] is one the listener made (theirs to rename, delete, remove from). */
    fun ownsPlaylist(cardId: String): Boolean = cardId in owned.value

    /** Learns, from the Library's cards, which playlists the listener made. */
    fun rememberLibrary(cards: List<ExtCard>) {
        if (cards.isEmpty()) return
        owned.value = mine(cards).map { it.id }.toSet()
    }

    /**
     * The listener's own playlists among [cards]: the ones the extension marks as theirs. An
     * older extension marks none, so then it's the owner most of their playlists share.
     */
    private fun mine(cards: List<ExtCard>): List<ExtCard> {
        val playlists = cards.filter { it.kind == CardKind.PLAYLIST && it.id != LIKED_ID }
        if (playlists.any { it.mine }) return playlists.filter { it.mine }
        val name = owner(cards) ?: return emptyList()
        return playlists.filter { it.subtitle == name }
    }

    /** The listener's own name as the Library shows it: the owner most of their playlists share. */
    private fun owner(cards: List<ExtCard>): String? =
        cards.filter { it.kind == CardKind.PLAYLIST && it.id != LIKED_ID && it.subtitle.isNotBlank() }
            .groupingBy { it.subtitle }.eachCount().maxByOrNull { it.value }?.key

    /**
     * The extension's radio for [seed], as songs that play, each matched to YouTube Music.
     *
     * One station at a time, the way Spotify's own app plays radio: the first call asks Spotify
     * for the seed's station, and later calls whose seed came from that station carry on down it
     * instead of asking again for every song. That keeps AutoPlay on one Spotify radio (no flip to
     * YouTube Music when a second request is slow) and costs one Spotify request per station.
     * Songs are matched in order, a few at a time, and matching stops once [limit] are ready, so
     * the first songs come in seconds; a station that has run out starts a new one from [seed].
     * Empty when the extension has none — the caller then falls back to YouTube Music.
     */
    suspend fun radio(seed: Song, limit: Int): List<Song> = stationLock.withLock {
        val carryOn = station?.takeIf { it.continuesFrom(seed) && it.next < it.songs.size }
        val current = carryOn ?: newStation(seed) ?: return@withLock emptyList()
        val found = matchNext(current, limit)
        com.meth.music.data.TrackLog.i(
            "Kilex",
            "Up next from Spotify radio: ${found.size} songs (${current.next} of ${current.songs.size} in the station) for \"${seed.title}\"",
            about = seed.videoId,
        )
        if (found.isEmpty() && carryOn != null) {
            // This station has nothing left that plays: a fresh one from the song playing now.
            val fresh = newStation(seed) ?: return@withLock emptyList()
            return@withLock matchNext(fresh, limit)
        }
        found
    }

    private class Station(val seedVideoId: String, val seedSpotifyId: String, val songs: List<ExtSong>) {
        var next = 0
        val played = mutableSetOf<String>()
        fun continuesFrom(song: Song) = song.videoId == seedVideoId || song.externalId == seedSpotifyId ||
            song.videoId in played || (song.externalId != null && songs.any { it.id == song.externalId })
    }

    private var station: Station? = null
    private val stationLock = kotlinx.coroutines.sync.Mutex()

    private suspend fun newStation(seed: Song): Station? {
        val id = trackIdFor(seed) ?: return null.also {
            com.meth.music.data.TrackLog.w("Kilex", "Spotify radio: \"${seed.title}\" isn't on Spotify", about = seed.videoId)
        }
        val songs = ExtensionCalls.radio(id)
        if (songs.isEmpty()) return null
        return Station(seed.videoId, id, songs).also { station = it }
    }

    private suspend fun matchNext(current: Station, limit: Int): List<Song> {
        val found = mutableListOf<Song>()
        while (found.size < limit && current.next < current.songs.size) {
            val batch = current.songs.subList(current.next, minOf(current.next + RADIO_MATCH_PARALLELISM, current.songs.size))
            current.next += batch.size
            found += coroutineScope {
                batch.map { song ->
                    async {
                        // METH: Spotify's radio plays Spotify's audio when it can (no YouTube search).
                        directSong(song)?.let { return@async it }
                        val track = SpotifyTrack(song.id, song.title, song.artist, song.album, song.durationMs, song.imageUrl)
                        runCatching { SpotifyImporter.matchTrack(track) }.getOrNull()
                            ?.copy(externalId = song.id, origin = Provider.EXTENSION)
                            ?.let { matched -> matched.copy(thumbnailUrl = matched.thumbnailUrl ?: song.imageUrl) }
                    }
                }.mapNotNull { it.await() }
            }
        }
        current.played += found.map { it.videoId }
        return found.take(limit)
    }

    // ---- The extension's playlists, for the add-to-playlist sheet ----

    private val _pickerPlaylists = MutableStateFlow<List<UserPlaylist>>(emptyList())

    /**
     * The extension's playlists a song can go into, for the picker: Liked Songs and the ones the
     * listener made (the owner most of their playlists share), not ones they only follow.
     */
    @Composable
    fun rememberPickerPlaylists(): List<UserPlaylist> {
        val context = LocalContext.current
        LaunchedEffect(Unit) { _pickerPlaylists.value = load(context) }
        val playlists by _pickerPlaylists.asStateFlow().collectAsStateWithLifecycle()
        return playlists
    }

    private suspend fun load(context: Context): List<UserPlaylist> {
        val editor = ExtensionCalls.editor() ?: return emptyList()
        val cards = ExtensionCalls.cachedLibrary(context, editor.id).orEmpty().filter { it.kind == CardKind.PLAYLIST }
        val own = mine(cards).map { it.id }.toSet()
        return cards.filter { it.id == LIKED_ID || it.id in own }.map { card ->
            UserPlaylist(
                playlistId = card.id,
                title = card.title,
                subtitle = editor.name,
                thumbnailUrl = card.imageUrl,
                provider = Provider.EXTENSION,
            )
        }
    }

    private fun ExtSong.asSong() = Song(
        videoId = id,
        title = title,
        artist = artist,
        thumbnailUrl = imageUrl,
        durationText = durationMs.takeIf { it > 0 }?.let { ms -> "%d:%02d".format(ms / 60000, ms / 1000 % 60) },
    )

    /** Liked Songs' card id, as the Spotify extension gives it. */
    const val LIKED_ID = "liked"
    private const val RADIO_MATCH_PARALLELISM = 8
}
