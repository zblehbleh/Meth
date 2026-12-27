package com.meth.music.ui

import com.meth.music.data.model.SPOTIFY_MISSING_PREFIX
import com.meth.music.data.model.Song

/** Which history the History page shows: online sources or this device's own log. */
enum class HistoryFilter {
    BOTH,
    YOUTUBE,
    SPOTIFY,
    OFFLINE;

    val isOnline: Boolean get() = this != OFFLINE
}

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
 * Combines two newest-first online histories. Tracks heard on this phone go in
 * the exact order this phone played them ([localRecent], newest first); rows
 * without a local listen are left below them in each service's own order.
 * No timestamps are invented for tracks the phone never played.
 */
internal fun mergeHistory(
    youtube: List<Song>,
    spotify: List<Song>,
    limit: Int = 200,
    localRecent: List<Song> = emptyList(),
): List<Song> {
    val yt = youtube.distinctBy(::historyIdentity)
    val sp = spotify.distinctBy(::historyIdentity)
    if (localRecent.isEmpty()) return interleaveHistory(yt, sp, limit)
    val all = interleaveHistory(yt, sp, yt.size + sp.size)
    val byVideoId = LinkedHashMap<String, Song>()
    val byIdentity = LinkedHashMap<String, Song>()
    for (song in all) {
        byVideoId.putIfAbsent(song.videoId, song)
        byIdentity.putIfAbsent(historyIdentity(song), song)
    }
    val out = ArrayList<Song>(minOf(limit, all.size))
    val used = HashSet<String>()
    fun add(song: Song?) {
        if (song == null || out.size == limit) return
        if (used.add(historyIdentity(song))) out += song
    }
    for (heard in localRecent) {
        if (out.size == limit) break
        add(byVideoId[heard.videoId] ?: byIdentity[historyIdentity(heard)])
    }
    for (song in all) {
        if (out.size == limit) break
        add(song)
    }
    return out
}

private fun interleaveHistory(youtube: List<Song>, spotify: List<Song>, limit: Int): List<Song> {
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
