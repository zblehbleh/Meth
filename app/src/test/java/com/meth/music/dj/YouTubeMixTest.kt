package com.meth.music.dj

import org.junit.Assert.assertEquals
import org.junit.Test

/** METH: YouTube Music's mix ids, as checked against YouTube itself (2026-11-27). */
class YouTubeMixTest {

    @Test
    fun `one artist alone is written as YouTube's app writes it`() {
        assertEquals("RDATa11fqctt9w7E", YouTubeMix.build(listOf("/g/11fqctt9w7"), ""))
        assertEquals("RDATa0wyylr2Ez", YouTubeMix.build(listOf("/m/0wyylr2"), ""))
    }

    @Test
    fun `more artists and the tune choices`() {
        assertEquals("RDATa0wyylr2I11fqctt9w7E", YouTubeMix.build(listOf("/m/0wyylr2", "/g/11fqctt9w7"), ""))
        assertEquals("RDATiXa0wyylr2E", YouTubeMix.build(listOf("/m/0wyylr2"), "iX"))
    }

    @Test
    fun `choices go in YouTube's order`() {
        val settings = CustomMix.Settings(
            variety = CustomMix.Variety.HIGH,
            discovery = CustomMix.Discovery.DISCOVER,
            filters = setOf(CustomMix.Filter.NEW_RELEASES, CustomMix.Filter.CHILL),
        )
        assertEquals("mXdXiXrZ", YouTubeMix.modifiers(settings))
        assertEquals("", YouTubeMix.modifiers(CustomMix.Settings()))
    }
}
