package com.meth.music.playback

import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import com.meth.music.data.Http
import com.meth.music.data.settings.AppSettings
import com.meth.music.data.TrackLog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.doubleOrNull
import okhttp3.Request
import java.net.URLEncoder
import java.security.MessageDigest

/**
 * METH: skips sponsor reads, intros and non-music talk in **video versions** (and podcasts,
 * which play as videos), using the public SponsorBlock database (sponsor.ajay.app).
 *
 * Private by design: only the first four characters of the video id's SHA-256 are sent, and
 * the matching video is picked out on the phone, so SponsorBlock never learns what is playing.
 * Audio versions of songs are left alone (they rarely have segments and a wrong skip would
 * cut music). Off with [AppSettings.sponsorBlock].
 */
class SponsorBlock(private val scope: CoroutineScope, private val player: () -> Player?) {

    private data class Segment(val startMs: Long, val endMs: Long)

    private var job: Job? = null

    /** Call on every track change. */
    fun onTrack(item: MediaItem?) {
        job?.cancel()
        job = null
        if (item == null || !AppSettings.sponsorBlock.value) return
        val isVideo = item.mediaMetadata.extras?.getBoolean("bitchord.isVideo") == true
        val videoId = item.mediaId.takeIf { VIDEO_ID.matches(it) } ?: return
        if (!isVideo) return
        job = scope.launch {
            val segments = withContext(Dispatchers.IO) { fetch(videoId) }
            if (segments.isEmpty()) return@launch
            TrackLog.d(TAG, "$videoId: ${segments.size} SponsorBlock segment(s)")
            val skipped = HashSet<Segment>()
            while (isActive) {
                val p = player()
                if (p == null || p.currentMediaItem?.mediaId != videoId) return@launch
                if (p.isPlaying && AppSettings.sponsorBlock.value) {
                    val pos = p.currentPosition
                    segments.firstOrNull { it !in skipped && pos >= it.startMs && pos < it.endMs - 500 }?.let {
                        skipped += it
                        p.seekTo(it.endMs)
                    }
                }
                delay(TICK_MS)
            }
        }
    }

    private fun fetch(videoId: String): List<Segment> = runCatching {
        val prefix = MessageDigest.getInstance("SHA-256").digest(videoId.toByteArray())
            .joinToString("") { "%02x".format(it) }.take(4)
        val categories = URLEncoder.encode(CATEGORIES, "UTF-8")
        val request = Request.Builder()
            .url("https://sponsor.ajay.app/api/skipSegments/$prefix?categories=$categories")
            .header("Accept", "application/json")
            .build()
        Http.client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return emptyList()
            val body = response.body?.string().orEmpty()
            Json.parseToJsonElement(body).jsonArray
                .map { it.jsonObject }
                .firstOrNull { it["videoID"]?.jsonPrimitive?.content == videoId }
                ?.get("segments")?.jsonArray
                ?.mapNotNull { seg ->
                    val o = seg.jsonObject
                    if (o["actionType"]?.jsonPrimitive?.content.let { it != null && it != "skip" }) return@mapNotNull null
                    val pair = o["segment"]?.jsonArray ?: return@mapNotNull null
                    val start = pair.getOrNull(0)?.jsonPrimitive?.doubleOrNull ?: return@mapNotNull null
                    val end = pair.getOrNull(1)?.jsonPrimitive?.doubleOrNull ?: return@mapNotNull null
                    if (end - start < 1.0) null else Segment((start * 1000).toLong(), (end * 1000).toLong())
                }
                .orEmpty()
                .sortedBy { it.startMs }
        }
    }.getOrElse {
        TrackLog.d(TAG, "SponsorBlock lookup failed: ${it.message}")
        emptyList()
    }

    private companion object {
        const val TAG = "BitChord"
        const val TICK_MS = 500L
        val VIDEO_ID = Regex("[A-Za-z0-9_-]{11}")
        const val CATEGORIES = """["sponsor","selfpromo","interaction","intro","outro","music_offtopic"]"""
    }
}
