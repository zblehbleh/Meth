package com.meth.music.data.dj

import com.meth.music.data.model.Song
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DjPickerTest {
    private fun song(id: String, title: String, artist: String, duration: String? = "3:30") =
        Song(id, title, artist, null, durationText = duration)

    private fun c(id: String, title: String, artist: String, kind: DjKind = DjKind.FAMILIAR) =
        DjCandidate(song(id, title, artist), kind)

    private val request = DjRequest("chill bongo flava")

    private fun list(n: Int) = (1..n).map { i ->
        c("v$i", "Song $i", "Artist ${i % 12}", if (i % 3 == 0) DjKind.NEW else if (i % 3 == 1) DjKind.FAMILIAR else DjKind.FORGOTTEN)
    }

    @Test
    fun otherVersionsAreLeftOutUnlessAsked() {
        assertTrue(DjPicker.isOddVersion("Sukari (Live)"))
        assertTrue(DjPicker.isOddVersion("Mapoz - Sped Up"))
        assertFalse(DjPicker.isOddVersion("Sukari"))
        assertFalse(DjPicker.isOddVersion("Sukari (Live)", "live songs please"))
    }

    @Test
    fun shortlistDropsDoublesBlockedPlayingAndOddLengths() {
        val input = listOf(
            c("a", "Sukari", "Zuchu"),
            c("b", "Sukari (Official Video)", "Zuchu"), // same song, another upload
            c("c", "Mapoz", "Diamond Platnumz"),
            c("d", "Komasava", "Diamond Platnumz"),
            c("e", "Played lately", "Jux"),
            c("f", "Now playing", "Harmonize"),
            DjCandidate(song("g", "Two hour mix", "DJ", "2:00:00"), DjKind.NEW),
            c("h", "Snoozed artist song", "Alikiba"),
        )
        val out = DjPicker.shortlist(input, request, blockedSongs = setOf("e"), blockedArtists = setOf("alikiba"), playingNow = "f", random = Random(1))
        assertEquals(setOf("a", "c", "d"), out.map { it.song.videoId }.toSet())
    }

    @Test
    fun shortlistIsCappedAndKeepsEveryKind() {
        val out = DjPicker.shortlist(list(200), request, random = Random(2))
        assertEquals(DjPicker.MAX_CANDIDATES, out.size)
        assertEquals(DjKind.entries.toSet(), out.map { it.kind }.toSet())
    }

    @Test
    fun promptHasNumberedListAndNoIds() {
        val l = listOf(c("secretId1", "Sukari", "Zuchu"), c("secretId2", "Mapoz", "Diamond Platnumz", DjKind.NEW))
        val p = DjPicker.prompt(l, request, skippedArtists = listOf("Harmonize"))
        assertTrue("1|Zuchu|Sukari|F|yt" in p)
        assertTrue("2|Diamond Platnumz|Mapoz|N|yt" in p)
        assertTrue("Harmonize" in p)
        assertFalse("secretId" in p)
    }

    @Test
    fun checkDropsUnknownAndRepeatedNumbersAndFillsNames() {
        val l = list(30)
        val answer = """{"title":"Bongo ya Kusomea","intro":"Tuanze taratibu.","picks":[
            {"i":1,"line":"Here is {title} by {artist}"},{"i":1},{"i":999},{"i":4},{"i":7},{"i":10},{"i":13},{"i":16},{"i":19},{"i":22}],
            "chips":["Calmer","More new artists","Only Tanzanian","Extra"]}"""
        val block = assertNotNull(DjPicker.check(answer, l, request))
        assertEquals("Bongo ya Kusomea", block.title)
        assertEquals(3, block.chips.size)
        val ids = block.picks.map { it.candidate.song.videoId }
        assertEquals(ids.size, ids.toSet().size)
        assertFalse("v999" in ids)
        assertTrue(block.picks.size in DjPicker.MIN_PICKS..DjPicker.MAX_PICKS)
        assertEquals("Here is Song 1 by Artist 1", block.picks.first { it.candidate.song.videoId == "v1" }.line)
    }

    @Test
    fun checkKeepsArtistRulesAndStartsFamiliar() {
        val l = listOf(
            c("n1", "New one", "Same", DjKind.NEW),
            c("n2", "New two", "Same", DjKind.NEW),
            c("n3", "New three", "Same", DjKind.NEW),
            c("f1", "Old one", "Other"),
        ) + list(20)
        val answer = """{"title":"T","picks":[{"i":1},{"i":2},{"i":3},{"i":4},{"i":5},{"i":6},{"i":7},{"i":8}]}"""
        val block = assertNotNull(DjPicker.check(answer, l, request))
        assertEquals(DjKind.FAMILIAR, block.picks.first().candidate.kind)
        assertTrue(block.picks.count { it.candidate.song.artist == "Same" } <= DjPicker.MAX_PER_ARTIST)
        block.picks.zipWithNext().forEach { (a, b) ->
            assertFalse(a.candidate.song.artist == b.candidate.song.artist && a.candidate.song.artist == "Same")
        }
    }

    @Test
    fun unreadableAnswerIsNullAndCodeCanChooseAlone() {
        assertNull(DjPicker.check("sorry, I can't", list(10), request))
        val alone = DjPicker.withoutAi(list(30), request, "Mix")
        assertTrue(alone.picks.size >= DjPicker.MIN_PICKS)
    }

    @Test
    fun moreNeverRepeatsTheBlock() {
        val l = list(40)
        val used = l.take(10).map { it.song.videoId }.toSet()
        val more = DjPicker.more(l, used, request, 20)
        assertTrue(more.none { it.song.videoId in used })
        assertEquals(more.size, more.map { it.song.videoId }.toSet().size)
    }
}
