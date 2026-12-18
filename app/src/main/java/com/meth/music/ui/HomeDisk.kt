package com.meth.music.ui

import android.content.Context
import com.meth.music.data.model.HomeFeed
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json

/**
 * Kilex Music: the last YouTube Music Home kept on the phone, one file per listener, so Home
 * shows at once on start while the fresh one loads behind it.
 */
internal object HomeDisk {
    private val json = Json { ignoreUnknownKeys = true; explicitNulls = false }

    private fun file(context: Context, listener: String?) =
        File(context.filesDir, "kilex-home/" + (listener ?: "signed-out").hashCode().toUInt().toString(16) + ".json")

    suspend fun read(context: Context, listener: String?): HomeFeed? = withContext(Dispatchers.IO) {
        runCatching { json.decodeFromString(HomeFeed.serializer(), file(context, listener).readText()) }.getOrNull()
    }

    suspend fun write(context: Context, listener: String?, feed: HomeFeed) = withContext(Dispatchers.IO) {
        runCatching {
            val target = file(context, listener)
            target.parentFile?.mkdirs()
            val next = File(target.path + ".new")
            next.writeText(json.encodeToString(HomeFeed.serializer(), feed.copy(continuation = null)))
            if (!next.renameTo(target)) { target.delete(); next.renameTo(target) }
        }
    }
}
