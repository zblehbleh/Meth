package com.meth.music

import com.meth.music.data.stats.PlaylistGenres
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PlaylistGenresTest {
    @Test
    fun tagsFallUnderTheRightChip() {
        assertEquals("Bongo Flava", PlaylistGenres.chipOf("bongo flava"))
        assertEquals("Afrobeats", PlaylistGenres.chipOf("afro-pop"))
        assertEquals("Afrobeats", PlaylistGenres.chipOf("African Music"))
        assertEquals("Amapiano", PlaylistGenres.chipOf("amapiano"))
        assertEquals("Hip-hop", PlaylistGenres.chipOf("Rap/Hip Hop"))
        assertEquals("Hip-hop", PlaylistGenres.chipOf("pop rap"))
        assertEquals("R&B", PlaylistGenres.chipOf("contemporary r&b"))
        assertEquals("Gospel", PlaylistGenres.chipOf("Christian"))
        assertEquals("Pop", PlaylistGenres.chipOf("pop"))
        assertEquals("Rumba", PlaylistGenres.chipOf("soukous"))
        assertEquals("Afro House", PlaylistGenres.chipOf("afro house"))
        assertEquals("Gengetone", PlaylistGenres.chipOf("gengetone"))
        assertNull(PlaylistGenres.chipOf("seen live"))
        // Wikidata's wording.
        assertEquals("R&B", PlaylistGenres.chipOf("rhythm and blues"))
        assertEquals("Rumba", PlaylistGenres.chipOf("rhumba"))
        assertEquals("Afrobeats", PlaylistGenres.chipOf("African popular music"))
        assertEquals("Afrobeats", PlaylistGenres.chipOf("hiplife"))
        assertEquals("Dance", PlaylistGenres.chipOf("house music"))
    }

    @Test
    fun anArtistGetsAtMostTwoChipsInTagOrder() {
        assertEquals(listOf("Afrobeats", "Bongo Flava"), PlaylistGenres.chipsOfTags(listOf("afro-pop", "bongo flava", "pop")))
    }

    @Test
    fun aLocalGenreLeadsEvenWhenTaggedLast() {
        // MusicBrainz's votes for Diamond Platnumz: pop, afro-pop, bongo flava.
        assertEquals(listOf("Afrobeats", "Bongo Flava"), PlaylistGenres.chipsOfTags(listOf("pop", "afro-pop", "bongo flava")))
        assertEquals(listOf("Bongo Flava", "R&B"), PlaylistGenres.chipsOfTags(listOf("rhythm and blues", "bongo flava")))
        assertEquals(listOf("Hip-hop", "R&B"), PlaylistGenres.chipsOfTags(listOf("hip-hop", "contemporary R&B", "pop music")))
    }
}
