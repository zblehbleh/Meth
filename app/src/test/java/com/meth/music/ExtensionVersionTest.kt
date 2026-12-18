package com.meth.music

import com.meth.music.data.AppUpdateChecker
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Extensions moved from 1.x numbers to the app's own (0.0.2…); updates must keep flowing. */
class ExtensionVersionTest {
    @Test fun appNumberReplacesOldNumbering() = assertTrue(AppUpdateChecker.isNewerExtension("0.0.2", "1.21"))
    @Test fun oldNumberingNeverReplacesAppNumber() = assertFalse(AppUpdateChecker.isNewerExtension("1.21", "0.0.2"))
    @Test fun appNumbersCompareNormally() {
        assertTrue(AppUpdateChecker.isNewerExtension("0.0.3", "0.0.2"))
        assertFalse(AppUpdateChecker.isNewerExtension("0.0.2", "0.0.2"))
        assertFalse(AppUpdateChecker.isNewerExtension("0.0.2", "0.0.3"))
    }
    @Test fun oldNumbersCompareNormally() {
        assertTrue(AppUpdateChecker.isNewerExtension("1.21", "1.20"))
        assertFalse(AppUpdateChecker.isNewerExtension("1.20", "1.21"))
    }
}
