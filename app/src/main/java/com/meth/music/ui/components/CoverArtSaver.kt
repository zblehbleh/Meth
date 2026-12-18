package com.meth.music.ui.components

import android.content.Context
import android.graphics.BitmapFactory
import android.widget.Toast
import com.meth.music.R
import com.meth.music.data.Http
import com.meth.music.data.model.Song
import com.meth.music.data.model.artworkAt
import com.meth.music.ui.replay.saveToGallery
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.Request

/**
 * METH: the song menu's "Save cover art". The largest copy of the cover is fetched and saved
 * to Pictures/BitChord, where the gallery finds it. A short message says how it went.
 */
fun saveCoverArt(context: Context, song: Song) {
    val app = context.applicationContext
    MainScope().launch {
        val url = song.artworkAt(1200) ?: song.thumbnailUrl
        val saved = url != null && withContext(Dispatchers.IO) {
            runCatching {
                val bytes = Http.client.newCall(Request.Builder().url(url).build()).execute().use { r ->
                    if (!r.isSuccessful) null else r.body?.bytes()
                } ?: return@runCatching false
                val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return@runCatching false
                saveToGallery(app, bitmap, "${song.artist} ${song.title}".take(60), prefix = "cover")
            }.getOrDefault(false)
        }
        Toast.makeText(app, if (saved) R.string.meth_cover_saved else R.string.meth_cover_failed, Toast.LENGTH_SHORT).show()
    }
}
