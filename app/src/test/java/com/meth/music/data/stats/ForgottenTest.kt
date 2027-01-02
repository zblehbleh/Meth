package com.meth.music.data.stats

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.TimeUnit

class ForgottenTest {

    private val day = TimeUnit.DAYS.toMillis(1)
    private val now = 1_800_000_000_000L

    private fun entry(
        id: String,
        plays: Int,
        lastDaysAgo: Long,
        title: String = "Song $id",
    ) = TrackEntry(
        id = id,
        title = title,
        artist = "Artist $id",
        art = "https://art/$id",
        plays = plays,
        last = now - lastDaysAgo * day,
    )

    @Test
    fun `keeps only well-played songs that have been quiet for months`() {
        val picked = Forgotten.pick(
            listOf(
                entry("kept", plays = 20, lastDaysAgo = 400),
                entry("recent", plays = 40, lastDaysAgo = 3),
                entry("barely", plays = 2, lastDaysAgo = 400),
                entry("quiet-but-new", plays = 30, lastDaysAgo = 30),
            ),
            now = now,
        )
        assertEquals(listOf("kept"), picked.map { it.videoId })
    }

    @Test
    fun `most played first`() {
        val picked = Forgotten.pick(
            listOf(
                entry("some", plays = 6, lastDaysAgo = 300),
                entry("lots", plays = 60, lastDaysAgo = 300),
                entry("more", plays = 12, lastDaysAgo = 300),
            ),
            now = now,
        )
        assertEquals(listOf("lots", "more", "some"), picked.map { it.videoId })
    }

    @Test
    fun `caps the shelf and carries what the player needs`() {
        val many = (1..40).map { entry("s$it", plays = 10, lastDaysAgo = 300) }
        val picked = Forgotten.pick(many, now = now)
        assertEquals(Forgotten.MAX_SONGS, picked.size)
        assertTrue(picked.all { it.thumbnailUrl != null && it.artist.startsWith("Artist") })
    }

    @Test
    fun `a track never played is not forgotten`() {
        assertTrue(Forgotten.pick(listOf(entry("zero", plays = 0, lastDaysAgo = 500)), now = now).isEmpty())
    }
}
