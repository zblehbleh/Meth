package com.meth.music

import com.meth.music.data.model.Provider
import com.meth.music.data.model.SPOTIFY_MISSING_PREFIX
import com.meth.music.data.model.Song
import com.meth.music.ui.mergeHistory
import org.junit.Assert.assertEquals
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
