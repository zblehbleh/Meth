package com.meth.music

import com.meth.music.data.model.Provider
import com.meth.music.data.model.SPOTIFY_MISSING_PREFIX
import com.meth.music.data.model.Song
import com.meth.music.data.model.isMatchMissing
import com.meth.music.ui.historyIdentities
import com.meth.music.ui.historyIdentity
import com.meth.music.ui.mergeHistory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class HistoryFeedTest {

    private fun yt(id: String) =
        Song(videoId = id, title = "YT $id", artist = "Artist", thumbnailUrl = null)

    private fun spotify(id: String, videoId: String = SPOTIFY_MISSING_PREFIX + id) =
        Song(
            videoId = videoId,
            title = "SP $id",
            artist = "Artist",
            thumbnailUrl = null,
            externalId = id,
            origin = Provider.EXTENSION,
        )

    @Test
    fun `interleaves newest first from both services`() {
        val merged = mergeHistory(
            youtube = listOf(yt("y1"), yt("y2"), yt("y3")),
            spotify = listOf(spotify("s1"), spotify("s2")),
        )
        assertEquals(
            listOf("y1", SPOTIFY_MISSING_PREFIX + "s1", "y2", SPOTIFY_MISSING_PREFIX + "s2", "y3"),
            merged.map { it.videoId },
        )
    }

    @Test
    fun `dedupes the same Spotify track on both sides`() {
        val merged = mergeHistory(
            youtube = listOf(yt("y1"), yt("src:ext::abc")),
            spotify = listOf(spotify("abc"), spotify("s2")),
        )
        assertEquals(
            listOf("y1", SPOTIFY_MISSING_PREFIX + "abc", SPOTIFY_MISSING_PREFIX + "s2"),
            merged.map { it.videoId },
        )
    }

    @Test
    fun `a YouTube row for the same Spotify track wins when it comes first`() {
        val merged = mergeHistory(
            youtube = listOf(yt("src:ext::abc")),
            spotify = listOf(spotify("abc")),
        )
        assertEquals(listOf("src:ext::abc"), merged.map { it.videoId })
    }

    @Test
    fun `dedupes a Spotify row by external id against a plain extension row`() {
        val merged = mergeHistory(
            youtube = listOf(yt("y1"), spotify("abc", videoId = "ext:abc")),
            spotify = listOf(spotify("abc")),
        )
        assertEquals(listOf("y1", SPOTIFY_MISSING_PREFIX + "abc"), merged.map { it.videoId })
    }

    @Test
    fun `preserves order when one side is empty`() {
        assertEquals(
            listOf("y1", "y2"),
            mergeHistory(listOf(yt("y1"), yt("y2")), emptyList()).map { it.videoId },
        )
        assertEquals(
            listOf(SPOTIFY_MISSING_PREFIX + "s1", SPOTIFY_MISSING_PREFIX + "s2"),
            mergeHistory(emptyList(), listOf(spotify("s1"), spotify("s2"))).map { it.videoId },
        )
    }

    @Test
    fun `orders both services by local play time when timestamps are known`() {
        val spotify1 = spotify("s1", videoId = "src:ext::s1")
        val spotify2 = spotify("s2", videoId = "src:ext::s2")
        val merged = mergeHistory(
            youtube = listOf(yt("y1"), yt("y2")),
            spotify = listOf(spotify1, spotify2),
            playedAt = mapOf(
                "y1" to 3_000L,
                "y2" to 1_000L,
                "sp:s1" to 4_000L,
                "sp:s2" to 2_000L,
            ),
        )
        assertEquals(
            listOf("src:ext::s1", "y1", "src:ext::s2", "y2"),
            merged.map { it.videoId },
        )
    }

    @Test
    fun `youtube-source listen carries both ids so it anchors the youtube row`() {
        val local = Song(
            videoId = "ytVideo",
            title = "Song",
            artist = "Artist",
            thumbnailUrl = null,
            externalId = "spTrack",
            origin = Provider.EXTENSION,
        )
        val keys = historyIdentities(local)
        assertEquals(setOf("sp:spTrack", "ytVideo"), keys)
        val playedAt = keys.associateWith { 2_000L }
        val merged = mergeHistory(
            youtube = listOf(yt("ytVideo"), yt("ytOld")),
            spotify = listOf(spotify("spNew", videoId = "src:ext::spNew")),
            playedAt = playedAt + mapOf("sp:spNew" to 5_000L, "ytOld" to 1_000L),
        )
        assertEquals(
            listOf("src:ext::spNew", "ytVideo", "ytOld"),
            merged.map { it.videoId },
        )
    }

    @Test
    fun `direct Spotify rows are playable and not marked missing`() {
        val row = spotify("s1", videoId = "src:ext::s1")
        assertFalse(row.isMatchMissing)
        assertEquals("sp:s1", historyIdentity(row))
    }

    @Test
    fun `unmarked remote rows keep the service order around anchored rows`() {
        val merged = mergeHistory(
            youtube = listOf(yt("y1"), yt("y2"), yt("y3")),
            spotify = listOf(spotify("s1", videoId = "src:ext::s1")),
            playedAt = mapOf("y1" to 10_000L, "y3" to 5_000L, "sp:s1" to 7_600L),
        )
        assertEquals(
            listOf("y1", "src:ext::s1", "y2", "y3"),
            merged.map { it.videoId },
        )
    }

    @Test
    fun `caps the merged list at the limit`() {
        val merged = mergeHistory(
            youtube = listOf(yt("y1"), yt("y2"), yt("y3")),
            spotify = listOf(spotify("s1"), spotify("s2"), spotify("s3")),
            limit = 4,
        )
        assertEquals(
            listOf("y1", SPOTIFY_MISSING_PREFIX + "s1", "y2", SPOTIFY_MISSING_PREFIX + "s2"),
            merged.map { it.videoId },
        )
    }
}
