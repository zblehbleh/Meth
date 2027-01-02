package com.meth.music.data.sources

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExtensionDrmTest {

    @Test
    fun `a CDM that throws on a provision request is refused, not crashed on`() {
        assertFalse(ExtensionDrm.healthy { throw IllegalStateException("cdmError 342") })
    }

    @Test
    fun `a CDM that answers is kept`() {
        assertTrue(ExtensionDrm.healthy { byteArrayOf(1) })
    }
}
