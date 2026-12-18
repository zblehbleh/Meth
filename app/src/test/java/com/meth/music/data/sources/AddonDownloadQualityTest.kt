package com.meth.music.data.sources

import com.meth.music.data.settings.DownloadQuality
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Meth: an addon's quality pick sets the download rung (Confih Hi-Res's four choices). */
class AddonDownloadQualityTest {
    @Test
    fun confihLabelsMapToDownloadRungs() {
        assertEquals(DownloadQuality.LOSSLESS, SourceRegistry.downloadQualityFor("hires Hi-Res & Dolby Atmos (24-bit / 192 kHz FLAC)"))
        assertEquals(DownloadQuality.LOSSLESS, SourceRegistry.downloadQualityFor("lossless CD Lossless (16-bit / 44.1 kHz FLAC)"))
        assertEquals(DownloadQuality.HIGH, SourceRegistry.downloadQualityFor("high High Fidelity (320 kbps AAC / MP3)"))
        assertEquals(DownloadQuality.STANDARD, SourceRegistry.downloadQualityFor("low Data Saver (96–128 kbps)"))
        assertNull(SourceRegistry.downloadQualityFor("something else"))
        assertNull(SourceRegistry.downloadQualityFor(null))
    }
}
