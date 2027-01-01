package com.meth.music.data.stats

import com.meth.music.data.model.Song
import java.time.Instant
import java.time.ZoneId

/**
 * METH: the songs this phone played to death and then quietly stopped.
 *
 * The rule is the point of the shelf, so it is here rather than in a query:
 * a track is forgotten when it was played [MIN_PLAYS] times or more, the last
 * of those plays is at least [QUIET_MONTHS] months ago, and nothing before it
 * was skipped for the asking. Reading the counts this app already keeps means
 * the shelf costs no network call and no new data.
 */
object Forgotten {

    const val MIN_PLAYS = 5

    /** Long enough that "I forgot about this" is true, short enough to have data. */
    const val QUIET_MONTHS = 6

    const val MAX_SONGS = 20

    private const val DAYS_PER_MONTH = 30.44

    /**
     * The [entries] worth resurfacing, most-played first, at most [MAX_SONGS].
     *
     * A track played once months ago is not a favourite anyone forgot, which is
     * why the play floor comes before the quiet window: without it the shelf
     * fills with the debris of every accidental tap.
     */
    fun pick(entries: List<TrackEntry>, now: Long = System.currentTimeMillis()): List<Song> {
        val quietMs = (QUIET_MONTHS * DAYS_PER_MONTH * 86_400_000L).toLong()
        val cutoff = now - quietMs
        return entries.asSequence()
            .filter { it.plays >= MIN_PLAYS }
            .filter { it.last in 1..cutoff }
            .filter { it.title.isNotBlank() && it.id.isNotBlank() }
            .sortedWith(compareByDescending<TrackEntry> { it.plays }.thenBy { it.last })
            .take(MAX_SONGS)
            .map {
                Song(
                    videoId = it.id,
                    title = it.title,
                    artist = it.artist,
                    thumbnailUrl = it.art,
                    artistId = it.artistId,
                    albumId = it.albumId,
                    albumName = it.album,
                )
            }
            .toList()
    }
}
