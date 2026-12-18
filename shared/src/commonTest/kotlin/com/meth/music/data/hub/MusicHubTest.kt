package com.meth.music.data.hub

import com.meth.music.data.model.Capability
import com.meth.music.data.model.Provider
import com.meth.music.data.model.SPOTIFY_PENDING_PREFIX
import com.meth.music.data.model.Song
import com.meth.music.data.model.provider
import com.meth.music.data.settings.HomeSource
import com.meth.music.data.settings.PlayFrom
import com.meth.music.data.settings.SourceSettings
import com.meth.music.data.settings.UpNextSource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MusicHubTest {
    private val spotify = Provider.EXTENSION
    private val youtube = Provider.YOUTUBE_MUSIC

    private fun hub(settings: SourceSettings = SourceSettings(), spotifyIn: Boolean = true, youtubeIn: Boolean = true) =
        MusicHub({ settings }, { p -> when (p) { spotify -> spotifyIn; youtube -> youtubeIn; else -> true } })

    /** On both services. */
    private val both = Song("dQw4w9WgXcQ", "Song", "Artist", null, externalId = "sp1", origin = Provider.EXTENSION)
    /** On YouTube Music only. */
    private val ytOnly = Song("abcdefghijk", "Song", "Artist", null)
    /** On Spotify only (no YouTube match). */
    private val spOnly = Song(SPOTIFY_PENDING_PREFIX + "sp2", "Song", "Artist", null, externalId = "sp2")

    @Test
    fun songsKnowWhereTheyCameFrom() {
        assertEquals(spotify, both.provider)
        assertEquals(youtube, ytOnly.provider)
        assertEquals(spotify, spOnly.provider)
        assertEquals(Provider.DEVICE, Song("x", "t", "a", null, localUri = "content://1").provider)
    }

    @Test
    fun homeBothPutsTheMainAccountFirst() {
        assertEquals(listOf(spotify, youtube), hub().homeProviders())
        assertEquals(listOf(youtube, spotify), hub(SourceSettings(mainAccount = youtube)).homeProviders())
    }

    @Test
    fun homeWithoutSpotifySignInFallsBackToYouTube() {
        assertEquals(listOf(youtube), hub(spotifyIn = false).homeProviders())
        assertEquals(listOf(youtube), hub(SourceSettings(home = HomeSource.EXTENSIONS), spotifyIn = false).homeProviders())
    }

    @Test
    fun upNextFollowsTheSetting() {
        // Kilex: YouTube Music until Sources says otherwise.
        assertEquals(youtube, hub().upNextProvider())
        assertEquals(spotify, hub(SourceSettings(upNext = UpNextSource.EXTENSION)).upNextProvider())
        assertEquals(youtube, hub(SourceSettings(upNext = UpNextSource.YOUTUBE_MUSIC)).upNextProvider())
        assertEquals(youtube, hub(spotifyIn = false).upNextProvider())
    }

    @Test
    fun youtubeIsTheDefaultPlayerAndSpotifyTheFallback() {
        assertEquals(listOf(youtube, spotify), hub().playbackOrder(both))
        assertEquals(listOf(spotify, youtube), hub(SourceSettings(playFrom = PlayFrom.EXTENSION)).playbackOrder(both))
        assertEquals(listOf(spotify), hub().playbackOrder(spOnly))
        assertEquals(listOf(youtube), hub().playbackOrder(ytOnly))
    }

    @Test
    fun aLikeGoesToTheMainAccount() {
        assertEquals(listOf(spotify), hub().likeTargets(both))
        assertEquals(listOf(youtube), hub(SourceSettings(mainAccount = youtube)).likeTargets(both))
    }

    @Test
    fun aSongTheMainAccountLacksIsLikedWhereItIs() {
        assertEquals(listOf(youtube), hub().likeTargets(ytOnly))
    }

    @Test
    fun nothingIsSavedToASignedOutAccount() {
        assertEquals(listOf(youtube), hub(spotifyIn = false).likeTargets(both))
        assertEquals(emptyList(), hub(spotifyIn = false, youtubeIn = false).likeTargets(both))
    }

    @Test
    fun notInterestedHidesLocallyAndTellsYouTubeWhenItSuggested() {
        val fromYouTube = hub().notInterestedTargets(ytOnly)
        assertTrue(fromYouTube.hideLocally)
        assertEquals(youtube, fromYouTube.tell)
        // Spotify has no "not interested" for a song: hidden here only.
        val fromSpotify = hub().notInterestedTargets(both)
        assertTrue(fromSpotify.hideLocally)
        assertNull(fromSpotify.tell)
    }

    @Test
    fun thePlaylistDecidesWhereASongGoes() {
        assertTrue(hub().canAddToPlaylist(both, spotify))
        assertTrue(hub().canAddToPlaylist(both, youtube))
        assertFalse(hub().canAddToPlaylist(ytOnly, spotify)) // not on Spotify
        assertFalse(hub().canAddToPlaylist(spOnly, youtube)) // not on YouTube Music
        assertTrue(hub().canAddToPlaylist(spOnly, Provider.DEVICE))
    }

    @Test
    fun playsAreSentToEachServiceWhereTheyCan() {
        assertEquals(listOf(youtube, spotify), hub().historyTargets(both, playedOn = youtube))
        assertEquals(listOf(youtube), hub(SourceSettings(sendListens = false)).historyTargets(both, youtube))
        assertEquals(listOf(youtube), hub().historyTargets(ytOnly, youtube))
        assertEquals(listOf(spotify), hub().historyTargets(spOnly, playedOn = spotify))
    }

    @Test
    fun spotifyOnlyFeaturesShowOnlyOnSpotify() {
        assertTrue(hub().shows(spotify, Capability.FRIEND_ACTIVITY))
        assertFalse(hub().shows(youtube, Capability.FRIEND_ACTIVITY))
        assertFalse(hub(spotifyIn = false).shows(spotify, Capability.FRIEND_ACTIVITY))
    }
}
