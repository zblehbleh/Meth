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
 * Every identity [song] can be matched by in a combined feed. A local listen of a
 * Spotify-matched song played from YouTube keeps both its YouTube video id and its
 * Spotify id, while the online YouTube history row only carries the video id.
 */
internal fun historyIdentities(song: Song): Set<String> {
    val out = LinkedHashSet<String>()
    out += historyIdentity(song)
    val videoId = song.videoId
    if (videoId.isNotBlank() && !videoId.startsWith(SPOTIFY_MISSING_PREFIX)) out += videoId
    if (videoId.startsWith("src:")) {
        videoId.substringAfter("::", "").takeIf { it.isNotEmpty() }?.let { out += "sp:$it" }
    }
    song.externalId?.takeIf { it.isNotEmpty() }?.let { out += "sp:$it" }
    return out
}

/**
 * Interleaves two newest-first histories, one row from each in turn, keeping
 * each side's order and one row per track. When [playedAt] has local play
 * times for tracks, those anchor the merge and the result is newest-first
 * across both services instead of alternating.
 */
internal fun mergeHistory(
    youtube: List<Song>,
    spotify: List<Song>,
    limit: Int = 200,
    playedAt: Map<String, Long> = emptyMap(),
): List<Song> {
    if (playedAt.isEmpty()) return interleaveHistory(youtube, spotify, limit)
    val yt = youtube.distinctBy(::historyIdentity)
    val sp = spotify.distinctBy(::historyIdentity)
    val knownTimes = (yt + sp).mapNotNull { playedAt[historyIdentity(it)] }
    if (knownTimes.isEmpty()) return interleaveHistory(youtube, spotify, limit)
    val total = (yt.size + sp.size).coerceAtLeast(1)
    val newest = knownTimes.max()
    val oldest = knownTimes.min()
    val span = (newest - oldest).coerceAtLeast(1L)
    val fallbackStep = (span / (total + 1)).coerceAtLeast(1L)
    val ytTimes = stampTimes(yt, playedAt, newest, fallbackStep)
    val spTimes = stampTimes(sp, playedAt, newest, fallbackStep)
    val stamped = ArrayList<Pair<Song, Long>>(yt.size + sp.size)
    yt.forEachIndexed { index, song -> stamped += song to ytTimes[index] }
    sp.forEachIndexed { index, song -> stamped += song to spTimes[index] }
    stamped.sortWith(compareByDescending { it.second })
    val out = ArrayList<Song>(minOf(limit, stamped.size))
    val seen = HashSet<String>()
    for ((song, _) in stamped) {
        if (!seen.add(historyIdentity(song))) continue
        out += song
        if (out.size == limit) break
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

/**
 * Gives every row in one newest-first source a timestamp. Local play times are
 * exact; rows without one are placed between their nearest anchored neighbours
 * (or below/above them at the edges), preserving the service's own order.
 */
private fun stampTimes(
    songs: List<Song>,
    playedAt: Map<String, Long>,
    fallbackTop: Long,
    fallbackStep: Long,
): LongArray {
    val times = LongArray(songs.size)
    val known = BooleanArray(songs.size)
    for (i in songs.indices) {
        playedAt[historyIdentity(songs[i])]?.let {
            times[i] = it
            known[i] = true
        }
    }
    val knownIndices = songs.indices.filter { known[it] }
    if (knownIndices.isEmpty()) {
        for (i in songs.indices) times[i] = fallbackTop - i * fallbackStep
        return times
    }
    val first = knownIndices.first()
    for (i in 0 until first) times[i] = times[first] + (first - i) * fallbackStep
    for (k in 0 until knownIndices.lastIndex) {
        val a = knownIndices[k]
        val b = knownIndices[k + 1]
        if (b == a + 1) continue
        val ta = times[a]
        val tb = times[b]
        for (i in a + 1 until b) {
            times[i] = if (ta > tb) {
                ta - ((ta - tb) * (i - a).toDouble() / (b - a)).toLong()
            } else {
                ta - (i - a) * fallbackStep
            }
        }
    }
    val last = knownIndices.last()
    for (i in last + 1 until songs.size) times[i] = times[last] - (i - last) * fallbackStep
    for (i in 1 until times.size) {
        if (times[i] >= times[i - 1]) times[i] = times[i - 1] - 1
    }
    return times
}
