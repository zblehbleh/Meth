package com.meth.music

import com.meth.music.data.model.Provider
import com.meth.music.data.model.SPOTIFY_MISSING_PREFIX
import com.meth.music.data.model.Song
import com.meth.music.data.model.isMatchMissing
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
    fun `interleaves when no local listens exist`() {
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
    fun `puts local listens in exact play order ahead of unplayed online rows`() {
        val local = listOf(
            spotify("s1", videoId = "src:ext::s1"),
            yt("y1"),
            spotify("s2", videoId = "src:ext::s2"),
        )
        val merged = mergeHistory(
            youtube = listOf(yt("yOld"), yt("y1")),
            spotify = listOf(spotify("sOld"), spotify("s1", videoId = "src:ext::s1"), spotify("s2", videoId = "src:ext::s2")),
            localRecent = local,
        )
        assertEquals(
            listOf("src:ext::s1", "y1", "src:ext::s2", "yOld", SPOTIFY_MISSING_PREFIX + "sOld"),
            merged.map { it.videoId },
        )
    }

    @Test
    fun `a song played from YouTube matches its local row even when it carries a Spotify id`() {
        val heardOnYoutube = yt("ytVideo").copy(externalId = "spTrack", origin = Provider.EXTENSION)
        val merged = mergeHistory(
            youtube = listOf(yt("otherYt"), yt("ytVideo")),
            spotify = listOf(spotify("sLatest", videoId = "src:ext::sLatest")),
            localRecent = listOf(spotify("sLatest", videoId = "src:ext::sLatest"), heardOnYoutube),
        )
        assertEquals(listOf("src:ext::sLatest", "ytVideo"), merged.take(2).map { it.videoId })
    }

    @Test
    fun `dedupes Spotify rows across source key forms`() {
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
    fun `direct Spotify rows are playable and not marked missing`() {
        val row = spotify("s1", videoId = "src:ext::s1")
        assertFalse(row.isMatchMissing)
        assertEquals("sp:s1", historyIdentity(row))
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
