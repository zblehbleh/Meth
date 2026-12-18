package com.meth.music.data.spotify

import com.meth.music.data.model.Song
import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class SpotifyMatchCacheTest {
    private var clock = 1_000_000L
    private lateinit var dir: File

    private val song = Song(
        videoId = "dQw4w9WgXcQ",
        title = "Song",
        artist = "Artist",
        thumbnailUrl = "https://img",
        durationText = "3:33",
        albumName = "Album",
    )

    @BeforeTest
    fun setUp() {
        SpotifyMatchCache.clearForTest()
        SpotifyMatchCache.now = { clock }
        dir = Files.createTempDirectory("matches").toFile()
    }

    @AfterTest
    fun tearDown() {
        SpotifyMatchCache.clearForTest()
        SpotifyMatchCache.now = System::currentTimeMillis
        dir.deleteRecursively()
    }

    @Test
    fun anUnseenTrackIsUnknown() {
        assertIs<SpotifyMatchCache.Lookup.Unknown>(SpotifyMatchCache.lookup("t1"))
    }

    @Test
    fun aMatchComesBackWithBothIds() {
        SpotifyMatchCache.rememberMatch("t1", song)
        val found = assertIs<SpotifyMatchCache.Lookup.Found>(SpotifyMatchCache.lookup("t1")).song
        assertEquals("dQw4w9WgXcQ", found.videoId)
        assertEquals("t1", found.externalId)
        assertEquals("Song", found.title)
        assertEquals("3:33", found.durationText)
        assertEquals("Album", found.albumName)
    }

    @Test
    fun aMissIsTrustedOnlyForAFewDays() {
        SpotifyMatchCache.rememberMissing("t1")
        assertIs<SpotifyMatchCache.Lookup.Missing>(SpotifyMatchCache.lookup("t1"))
        clock += SpotifyMatchCache.MISS_TTL_MS + 1
        assertIs<SpotifyMatchCache.Lookup.Unknown>(SpotifyMatchCache.lookup("t1"))
    }

    @Test
    fun aMatchDoesNotExpire() {
        SpotifyMatchCache.rememberMatch("t1", song)
        clock += 365L * 24 * 60 * 60 * 1000
        assertIs<SpotifyMatchCache.Lookup.Found>(SpotifyMatchCache.lookup("t1"))
    }

    @Test
    fun forgetDropsTheAnswer() {
        SpotifyMatchCache.rememberMatch("t1", song)
        SpotifyMatchCache.forget("t1")
        assertIs<SpotifyMatchCache.Lookup.Unknown>(SpotifyMatchCache.lookup("t1"))
    }

    @Test
    fun answersSurviveARestart() {
        val file = File(dir, "spotify_matches.json")
        SpotifyMatchCache.load(file)
        SpotifyMatchCache.rememberMatch("t1", song)
        SpotifyMatchCache.rememberMissing("t2")
        SpotifyMatchCache.saveNow()
        assertTrue(file.isFile)

        SpotifyMatchCache.clearForTest()
        SpotifyMatchCache.load(file)
        assertEquals("dQw4w9WgXcQ", assertIs<SpotifyMatchCache.Lookup.Found>(SpotifyMatchCache.lookup("t1")).song.videoId)
        assertIs<SpotifyMatchCache.Lookup.Missing>(SpotifyMatchCache.lookup("t2"))
    }

    @Test
    fun answersFromOlderMatchingRulesAreDropped() {
        val file = File(dir, "spotify_matches.json")
        file.writeText(
            """{"version":${SpotifyMatchCache.MATCHER_VERSION - 1},"entries":{"t1":{"videoId":"dQw4w9WgXcQ","savedAtMs":1}}}""",
        )
        SpotifyMatchCache.load(file)
        assertIs<SpotifyMatchCache.Lookup.Unknown>(SpotifyMatchCache.lookup("t1"))
    }

    @Test
    fun aBrokenFileIsIgnored() {
        val file = File(dir, "spotify_matches.json")
        file.writeText("{not json")
        SpotifyMatchCache.load(file)
        assertIs<SpotifyMatchCache.Lookup.Unknown>(SpotifyMatchCache.lookup("t1"))
        SpotifyMatchCache.rememberMatch("t1", song)
        assertIs<SpotifyMatchCache.Lookup.Found>(SpotifyMatchCache.lookup("t1"))
    }
}
