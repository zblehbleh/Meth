package com.meth.music.data.hub

import com.meth.music.data.model.HomeMood
import com.meth.music.data.model.Provider
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Kilex: mood chips from YouTube Music and an extension, as one row. */
class MoodMergeTest {
    private val youtube = listOf(HomeMood("Workout", "w"), HomeMood("Relax", "r"), HomeMood("Podcasts", "p"))
    private val spotify = listOf(
        MoodMerge.ExtensionMood("sp", "Spotify", "spotify:workout", "Workout"),
        MoodMerge.ExtensionMood("sp", "Spotify", "spotify:chill", "Chill"),
        MoodMerge.ExtensionMood("sp", "Spotify", "spotify:hiphop", "Hip-Hop"),
    )

    @Test
    fun sameMoodsBecomeOneChip() {
        val both = MoodMerge.merge(youtube, spotify, listOf(Provider.YOUTUBE_MUSIC, Provider.EXTENSION))
        assertEquals(listOf("Workout", "Relax", "Podcasts", "Hip-Hop"), both.map { it.title })
        assertEquals("spotify:workout", both[0].extensionMoodId)
        assertEquals("spotify:chill", both[1].extensionMoodId)
        assertNull(both[2].extensionMoodId)
        assertEquals("", both[3].params)
        // Every chip has its own key, the extension-only ones included.
        assertEquals(both.size, both.map { it.key }.toSet().size)
    }

    @Test
    fun oneServiceShowsItsOwn() {
        assertEquals(youtube, MoodMerge.merge(youtube, spotify, listOf(Provider.YOUTUBE_MUSIC)))
        assertEquals(listOf("Workout", "Chill", "Hip-Hop"), MoodMerge.merge(youtube, spotify, listOf(Provider.EXTENSION)).map { it.title })
    }
}
