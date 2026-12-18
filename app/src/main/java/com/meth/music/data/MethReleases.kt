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
 * METH: the public releases page (GitHub `Baraka-kileo/meth-releases`). Each release carries the
 * app (`METH-<version>.apk`) and the extensions (`spotify.kxt`). The app update dialog
 * ([AppUpdateChecker]) and extension auto-update ([com.meth.music.extension.ExtensionUpdater]) both
 * read the newest release from here.
 *
 * Pre-releases count: every METH release so far is one, and GitHub's "latest" leaves them out.
 */
object MethReleases {
    const val REPO = "Baraka-kileo/meth-releases"
    private const val RELEASES_URL = "https://api.github.com/repos/$REPO/releases?per_page=10"

    private val json = Json { ignoreUnknownKeys = true }

    /** The newest published release, or null when offline or GitHub says no. */
    suspend fun newest(): JsonObject? = withContext(Dispatchers.IO) {
        runCatching {
            val request = Request.Builder()
                .url(RELEASES_URL)
                .header("Accept", "application/vnd.github+json")
                .build()
            val body = Http.client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) null else response.body?.string()
            } ?: return@runCatching null
            (json.parseToJsonElement(body) as? JsonArray)
                ?.mapNotNull { it as? JsonObject }
                ?.firstOrNull { it["draft"]?.jsonPrimitive?.booleanOrNull != true }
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
