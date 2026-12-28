package com.meth.music.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.Request

/**
 * METH: the public releases page on GitHub (`zblehbleh/Meth`). Each release carries the app
 * (`METH-<version>.apk`) and the extensions (`spotify.kxt`). The app update dialog
 * ([AppUpdateChecker]) and extension auto-update ([com.meth.music.extension.ExtensionUpdater]) both
 * read the newest release from here.
 *
 * Pre-releases count because METH's current releases are marked pre-release. The list is read
 * instead of GitHub's `/releases/latest` endpoint, which would skip every one of them. Release
 * assets are stamped by `updated_at` so replacing an existing APK on the same release is visible
 * to both the app dialog and extension auto-update.
 */
object MethReleases {
    const val REPO = "zblehbleh/Meth"
    private const val RELEASES_URL = "https://api.github.com/repos/$REPO/releases?per_page=30"

    private val json = Json { ignoreUnknownKeys = true }

    /**
     * The newest published release, or null when offline or GitHub says no.
     *
     * GitHub normally returns releases newest first, but a release being edited can move its
     * order. Pick the non-draft release with the newest published time and newest asset upload
     * time so a newly published release or replaced asset is both observed.
     */
    suspend fun newest(): JsonObject? = withContext(Dispatchers.IO) {
        runCatching {
            val request = Request.Builder()
                .url(RELEASES_URL)
                .header("Accept", "application/vnd.github+json")
                .build()
            val body = Http.client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) null else response.body?.string()
            } ?: return@runCatching null
            val releases = (json.parseToJsonElement(body) as? JsonArray)
                ?.mapNotNull { it as? JsonObject }
                ?.filter { it["draft"]?.jsonPrimitive?.booleanOrNull != true }
                ?: return@runCatching null
            releases.maxByOrNull { release ->
                val published = release["published_at"]?.jsonPrimitive?.contentOrNull.orEmpty()
                val updated = release["assets"]?.jsonArray.orEmpty()
                    .mapNotNull { asset -> (asset as? JsonObject)?.get("updated_at")?.jsonPrimitive?.contentOrNull }
                    .maxOrNull()
                    .orEmpty()
                "$published|$updated"
            }
        }.getOrNull()
    }

    /** A release file: its name, download link, and a stamp that changes whenever it is replaced. */
    data class Asset(val name: String, val url: String, val stamp: String, val size: Long)

    fun assets(release: JsonObject): List<Asset> = runCatching {
        release["assets"]?.jsonArray.orEmpty().mapNotNull { element ->
            val asset = element as? JsonObject ?: return@mapNotNull null
            fun field(key: String) = asset[key]?.jsonPrimitive?.contentOrNull
            if (field("state") != "uploaded") return@mapNotNull null
            Asset(
                name = field("name") ?: return@mapNotNull null,
                url = field("browser_download_url") ?: return@mapNotNull null,
                stamp = "${field("id")}:${field("updated_at")}",
                size = field("size")?.toLongOrNull() ?: 0L,
            )
        }
    }.getOrDefault(emptyList())
}
