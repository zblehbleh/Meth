package com.meth.music.ui

import com.meth.music.data.model.SPOTIFY_MISSING_PREFIX
import com.meth.music.data.model.Song

/** What the History page shows, and whether it came from online accounts or this device. */
sealed interface HistoryFeed {
    val songs: List<Song>

    /** Signed-in account history, from the services named in [sources]. */
    data class Online(override val songs: List<Song>, val sources: List<String>) : HistoryFeed

    /** This device's own listening log; [signedIn] tells whether online history was expected to load. */
    data class Offline(override val songs: List<Song>, val signedIn: Boolean) : HistoryFeed
}

internal fun historyIdentity(song: Song): String {
    if (song.videoId.startsWith(SPOTIFY_MISSING_PREFIX)) {
        return "sp:" + song.videoId.removePrefix(SPOTIFY_MISSING_PREFIX)
    }
    if (song.videoId.startsWith("src:")) {
        song.videoId.substringAfter("::", "").takeIf { it.isNotEmpty() }?.let { return "sp:$it" }
    }
    song.externalId?.takeIf { it.isNotEmpty() }?.let { return "sp:$it" }
    return song.videoId
}

/**
 * Interleaves two newest-first histories, one row from each in turn, keeping
 * each side's order and one row per track.
 */
internal fun mergeHistory(youtube: List<Song>, spotify: List<Song>, limit: Int = 200): List<Song> {
    val out = ArrayList<Song>(minOf(limit, youtube.size + spotify.size))
    val seen = HashSet<String>()
    val longest = maxOf(youtube.size, spotify.size)
    var i = 0
    while (i < longest && out.size < limit) {
        if (i < youtube.size) {
            val song = youtube[i]
            if (seen.add(historyIdentity(song))) out += song
        }
        if (i < spotify.size && out.size < limit) {
            val song = spotify[i]
            if (seen.add(historyIdentity(song))) out += song
        }
        i++
    }
    return out
}
