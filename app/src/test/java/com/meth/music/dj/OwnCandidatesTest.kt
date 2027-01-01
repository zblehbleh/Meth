package com.meth.music.dj

import com.meth.music.data.model.Song
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OwnCandidatesTest {

    private fun song(id: String) = Song(videoId = id, title = "Song $id", artist = "Artist $id", thumbnailUrl = null)

    @Test
    fun `new songs never include the listener's own favourites`() {
        val mine = KilexDj.ownCandidates(
            KilexDj.Kind.NEW,
            now = listOf(song("liked"), song("starred")),
            forgotten = listOf(song("old")),
        )
        assertTrue(mine.isEmpty())
    }

    @Test
    fun `a mix keeps favourites and forgotten songs, a forgotten mix keeps both`() {
        val now = listOf(song("a"), song("b"))
        val forgotten = listOf(song("c"))
        assertEquals(3, KilexDj.ownCandidates(KilexDj.Kind.MIX, now, forgotten).size)
        assertEquals(3, KilexDj.ownCandidates(KilexDj.Kind.FORGOTTEN, now, forgotten).size)
    }
}
