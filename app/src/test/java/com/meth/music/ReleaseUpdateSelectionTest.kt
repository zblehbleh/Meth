package com.meth.music

import com.meth.music.data.AppUpdateChecker
import com.meth.music.data.MethReleases
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class ReleaseUpdateSelectionTest {

    private val release = Json.parseToJsonElement(
        """
        {"assets":[
          {"name":"METH-0.0.7.apk","browser_download_url":"https://x/universal","state":"uploaded","digest":"sha256:${"a".repeat(64)}","size":100},
          {"name":"METH-0.0.7_arm64-v8a.apk","browser_download_url":"https://x/arm64","state":"uploaded","digest":"sha256:${"b".repeat(64)}","size":70}
        ]}
        """.trimIndent(),
    ).jsonObject

    @Test
    fun `arm64 APK is selected from the release`() {
        val asset = AppUpdateChecker.selectUpdateApk(release, listOf("arm64-v8a"), "METH-")
        assertEquals("METH-0.0.7_arm64-v8a.apk", asset?.name)
        assertEquals("https://x/arm64", asset?.url)
        assertEquals("b".repeat(64), asset?.sha256)
        assertEquals(70L, asset?.size)
    }

    @Test
    fun `replacement digest is newer than the same version name`() {
        assertEquals(true, AppUpdateChecker.isAssetReplacement("c".repeat(64), 71L, "${"b".repeat(64)}:70"))
        assertEquals(false, AppUpdateChecker.isAssetReplacement("b".repeat(64), 70L, "${"b".repeat(64)}:70"))
        assertEquals(false, AppUpdateChecker.isAssetReplacement(null, null, null))
    }

    @Test
    fun `update source points at zblehbleh release repository`() {
        assertNotNull(MethReleases.REPO)
        assertEquals("zblehbleh/Meth", MethReleases.REPO)
    }
}
