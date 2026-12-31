package com.meth.music.data.stats

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class BackupCryptoTest {
    @Test
    fun `a sealed backup opens with the same password and nothing else`() {
        val plain = """{"app":"bitchord","credentials":{"cookie":"secret"}}"""
        val sealed = BackupCrypto.seal(plain, "correct horse")
        assertEquals(plain, BackupCrypto.open(sealed, "correct horse"))
        assertThrows(IllegalArgumentException::class.java) {
            BackupCrypto.open(sealed, "wrong password")
        }
    }

    @Test
    fun `the same payload seals differently each time`() {
        val plain = """{"app":"bitchord"}"""
        val first = BackupCrypto.seal(plain, "password")
        val second = BackupCrypto.seal(plain, "password")
        assertNotEquals(first.salt, second.salt)
        assertNotEquals(first.ciphertext, second.ciphertext)
    }
}
