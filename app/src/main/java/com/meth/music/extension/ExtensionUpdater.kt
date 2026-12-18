package com.meth.music.extension

import android.content.Context
import com.meth.music.data.DebugLog as Log
import com.meth.music.data.Http
import com.meth.music.data.MethReleases
import com.meth.music.data.settings.AppSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.Request

/**
 * METH: keeps added extensions up to date by themselves. Once a day, and 5 s after METH itself was
 * updated (otherwise never in the first 20 s after start, so the app opens as fast as before), it reads the newest release on METH's
 * releases page, downloads any `.kxt` file there that changed since last time, and hands it to
 * [ExtensionHost.update], which only takes it when it is signed for METH, is an extension the
 * listener already added, and is a newer version. Nothing new gets added on its own.
 *
 * Off in Settings → Extensions ("Update automatically").
 */
object ExtensionUpdater {
    private const val TAG = "ExtensionUpdater"
    private const val PREFS = "meth_extension_updates"
    private const val KEY_CHECKED = "checked"
    private const val DAY_MS = 24 * 60 * 60 * 1000L
    private const val START_DELAY_MS = 20_000L
    private const val AFTER_APP_UPDATE_DELAY_MS = 5_000L
    private const val KEY_APP_VERSION = "app_version"
    private const val MAX_BYTES = 30L * 1024 * 1024

    /** Each extension updated as "Spotify 1.15"; empty when nothing changed. */
    suspend fun check(context: Context, now: Boolean = false): List<String> = withContext(Dispatchers.IO) {
        if (!AppSettings.extensionAutoUpdate.value) return@withContext emptyList()
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        // Right after METH itself was updated, its matching extension is fetched at once
        // (no day wait), so a new app never runs long with an older extension.
        val appUpdated = prefs.getInt(KEY_APP_VERSION, -1) != com.meth.music.BuildConfig.VERSION_CODE
        if (!now) delay(if (appUpdated) AFTER_APP_UPDATE_DELAY_MS else START_DELAY_MS)
        if (ExtensionHost.extensions.value.isEmpty()) return@withContext emptyList()
        val time = System.currentTimeMillis()
        if (!now && !appUpdated && time - prefs.getLong(KEY_CHECKED, 0L) < DAY_MS) return@withContext emptyList()
        val release = MethReleases.newest() ?: return@withContext emptyList()
        prefs.edit().putLong(KEY_CHECKED, time).putInt(KEY_APP_VERSION, com.meth.music.BuildConfig.VERSION_CODE).apply()
        MethReleases.assets(release)
            .filter { it.name.endsWith(".kxt", ignoreCase = true) && it.size in 1..MAX_BYTES }
            .mapNotNull { asset ->
                // The same file as last time: nothing to download.
                if (prefs.getString("seen:${asset.name}", null) == asset.stamp) return@mapNotNull null
                val bytes = download(asset.url) ?: return@mapNotNull null
                prefs.edit().putString("seen:${asset.name}", asset.stamp).apply()
                ExtensionHost.update(bytes)?.let { version ->
                    val name = ExtensionHost.extensions.value
                        .firstOrNull { it.info.version == version }?.name ?: asset.name.substringBefore('.')
                    Log.i(TAG, "Updated $name to $version")
                    "$name $version"
                }
            }
    }

    private fun download(url: String): ByteArray? = runCatching {
        Http.client.newCall(Request.Builder().url(url).build()).execute().use { response ->
            if (!response.isSuccessful) return@use null
            response.body?.bytes()?.takeIf { it.size <= MAX_BYTES }
        }
    }.onFailure { Log.w(TAG, "Download failed: ${it.message}") }.getOrNull()
}
