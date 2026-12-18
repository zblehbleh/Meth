package com.meth.music.data.spotify

import com.meth.music.data.model.Song
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Spotify → YouTube Music: the same recording matches, a different version never does. */
class SpotifyMatchPickTest {
    private fun yt(id: String, title: String, artist: String, duration: String = "3:20") =
        Song(videoId = id, title = title, artist = artist, thumbnailUrl = null, durationText = duration)

    private fun spotify(title: String, artist: String, seconds: Int = 200, album: String? = null) =
        SpotifyImporter.targetOf(SpotifyTrack("sp1", title, artist, album, seconds * 1000, null))

    private fun pick(target: com.meth.music.data.sources.TrackMatcher.Target, vararg candidates: Song) =
        SpotifyImporter.pickMatch(candidates.toList(), target)

    @Test
    fun theSameSongMatches() {
        val got = pick(spotify("Blinding Lights", "The Weeknd"), yt("a", "Blinding Lights", "The Weeknd"))
        assertEquals("a", got?.videoId)
    }

    @Test
    fun aRemasterNoteIsNotADifferentRecording() {
        val got = pick(
            spotify("Here Comes The Sun - Remastered 2009", "The Beatles"),
            yt("a", "Here Comes The Sun", "The Beatles"),
        )
        assertEquals("a", got?.videoId)
    }

    @Test
    fun theLiveVersionNeverStandsInForTheStudioOne() {
        assertNull(pick(spotify("Song", "Artist"), yt("live", "Song (Live)", "Artist")))
    }

    @Test
    fun theStudioVersionNeverStandsInForTheLiveOne() {
        assertNull(pick(spotify("Song - Live", "Artist"), yt("studio", "Song", "Artist")))
    }

    @Test
    fun aRemixStaysApart() {
        assertNull(pick(spotify("Song", "Artist"), yt("remix", "Song (Remix)", "Artist")))
    }

    @Test
    fun theRightVersionIsPickedWhenBothAreThere() {
        val got = pick(
            spotify("Song - Acoustic", "Artist"),
            yt("studio", "Song", "Artist"),
            yt("acoustic", "Song (Acoustic)", "Artist"),
        )
        assertEquals("acoustic", got?.videoId)
    }

    @Test
    fun aCoverByAnotherArtistIsNotTheSong() {
        assertNull(pick(spotify("Song", "Artist"), yt("cover", "Song", "Someone Else")))
    }

    @Test
    fun aSlightlyLongerUploadStillMatches() {
        val got = pick(spotify("Song", "Artist", seconds = 200), yt("a", "Song", "Artist", duration = "3:50"))
        assertEquals("a", got?.videoId)
    }

    @Test
    fun theOldFirstResultFallbackIsGone() {
        // Before Kilex, a search with no real match played its first row anyway.
        assertNull(pick(spotify("Song", "Artist"), yt("other", "Another Song", "Another Artist")))
    }

    @Test
    fun noCandidatesNoMatch() {
        assertNull(pick(spotify("Song", "Artist")))
    }
}
