package com.meth.music.playback

import java.util.concurrent.ConcurrentHashMap

/**
 * METH: streams that must be read in small ranges, with backup links.
 *
 * Some servers (an extension's CDN) give a file no size in its link, so [ChunkedDataSource] can't
 * cut it into ranges and used to read it in one long request. Such a request can stall or be cut
 * after the first seconds, and nothing tried again: the song stopped and the player spun.
 * A source puts its link here, with the other links to the same file. [ChunkedDataSource] then
 * reads it a small range at a time, learns the size from the first answer, and on a failed or cut
 * range tries again on the next link.
 *
 * Nothing here knows which service the file comes from.
 */
object RangedStreams {
    /** Link -> every link to the same file, the given one first. */
    private val mirrors = ConcurrentHashMap<String, List<String>>()

    /** Hosts that failed or were slow lately, until when (ms). Tried last. */
    private val penalties = ConcurrentHashMap<String, Long>()

    /** Marks [urls] (best first) as one file to read in ranges. */
    fun register(urls: List<String>) {
        val list = urls.distinct().filter { it.isNotBlank() }
        if (list.isEmpty()) return
        if (mirrors.size > MAX_FILES) mirrors.clear()
        list.forEach { url -> mirrors[url] = listOf(url) + (list - url) }
    }

    /** Whether [url] is read in ranges. */
    fun isRanged(url: String): Boolean = mirrors.containsKey(url)

    /** Every link to [url]'s file, the ones on hosts that failed lately last. */
    fun linksFor(url: String): List<String> {
        val all = mirrors[url] ?: return listOf(url)
        val now = System.currentTimeMillis()
        return all.sortedBy { if ((penalties[host(it)] ?: 0L) > now) 1 else 0 }
    }

    /** [url]'s host failed or was slow: it is tried last for a while. */
    fun penalise(url: String) {
        penalties[host(url)] = System.currentTimeMillis() + PENALTY_MS
    }

    fun cleared(url: String) {
        penalties.remove(host(url))
    }

    private fun host(url: String) = url.substringAfter("://").substringBefore('/')

    private const val MAX_FILES = 400
    private const val PENALTY_MS = 5 * 60_000L
}
