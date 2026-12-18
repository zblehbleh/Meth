package com.meth.music.ui

import android.content.Context
import com.meth.music.data.model.MoodGenre
import com.meth.music.data.model.MoodGenreSection
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * METH: the extension's Explore page (Spotify's genres and moods) kept on the phone, so the page
 * draws the moment it is opened instead of waiting for Spotify. Refreshed whenever Spotify answers.
 */
internal object ExtensionExploreStore {

    private fun file(context: Context) = File(context.filesDir, "extension_explore.json")

    fun read(context: Context): List<MoodGenreSection>? = runCatching {
        val file = file(context)
        if (!file.exists()) return null
        val sections = JSONArray(file.readText())
        (0 until sections.length()).map { i ->
            val section = sections.getJSONObject(i)
            val items = section.getJSONArray("items")
            MoodGenreSection(
                title = section.getString("title"),
                items = (0 until items.length()).map { j ->
                    val item = items.getJSONObject(j)
                    MoodGenre(
                        title = item.getString("title"),
                        browseId = item.getString("browseId"),
                        params = null,
                        thumbnailUrl = item.optString("thumb").ifBlank { null },
                        stripeColor = if (item.has("color")) item.getLong("color") else null,
                    )
                },
            )
        }.filter { it.items.isNotEmpty() }.ifEmpty { null }
    }.getOrNull()

    fun write(context: Context, sections: List<MoodGenreSection>) {
        runCatching {
            val array = JSONArray()
            sections.forEach { section ->
                val items = JSONArray()
                section.items.forEach { item ->
                    items.put(
                        JSONObject()
                            .put("title", item.title)
                            .put("browseId", item.browseId)
                            .put("thumb", item.thumbnailUrl ?: "")
                            .apply { item.stripeColor?.let { put("color", it) } },
                    )
                }
                array.put(JSONObject().put("title", section.title).put("items", items))
            }
            file(context).writeText(array.toString())
        }
    }
}
