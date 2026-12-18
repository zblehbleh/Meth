package com.meth.music

import com.meth.music.dj.CustomMix
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Meth: genres are spread across every column of the Mix pick grid, not stacked on one side. */
class CustomMixGridTest {
    private fun artists(n: Int) = (1..n).map { CustomMix.Seed("Artist $it", null, isArtist = true) }
    private fun genres(n: Int) = (1..n).map { CustomMix.Seed("Genre $it", null, isArtist = false) }

    @Test
    fun `genres land in more than one column`() {
        val grid = CustomMix.mixedGrid(artists(12), genres(6))
        val columns = grid.withIndex().filter { !it.value.isArtist }.map { it.index % 3 }.toSet()
        assertEquals(setOf(0, 1, 2), columns)
    }

    @Test
    fun `every tile is kept once`() {
        val grid = CustomMix.mixedGrid(artists(5), genres(9))
        assertEquals(14, grid.size)
        assertEquals(14, grid.map { it.key }.toSet().size)
    }

    @Test
    fun `one genre to each line while both last`() {
        val grid = CustomMix.mixedGrid(artists(12), genres(6), startAt = 1)
        // With Your Likes first, the grid's own lines start at cell 1.
        val cells = listOf<CustomMix.Seed?>(null) + grid
        cells.chunked(3).take(5).forEach { line -> assertTrue(line.count { it != null && !it.isArtist } <= 1) }
    }
}
