package com.meth.music.ui.songedit

import android.content.Context
import android.view.TextureView
import androidx.annotation.OptIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.source.MergingMediaSource
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import com.meth.music.data.Http
import com.meth.music.data.innertube.InnerTubeXResolver
import com.meth.music.data.innertube.StreamResolver
import com.meth.music.playback.ChunkedDataSource
import com.meth.music.playback.rememberMediaController
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * METH: Preview in Select audio / Select video, so the listener can hear (and see) a result before
 * picking it. Its own small player: the main player pauses while it plays and starts again after,
 * if it was playing. A video preview plays the picture with its sound.
 */
@OptIn(UnstableApi::class)
internal class SongPreview(private val context: Context, private val scope: CoroutineScope) {
    /** The result playing (or loading) now. */
    var playingId by mutableStateOf<String?>(null)
        private set
    var loading by mutableStateOf(false)
        private set
    /** The result that could not be played, for a short note on its row. */
    var failedId by mutableStateOf<String?>(null)
        private set
    /** True while the preview shows a picture (Select video). */
    var showsVideo by mutableStateOf(false)
        private set

    private var player: ExoPlayer? = null
    private var job: Job? = null
    private var surface: TextureView? = null

    /** Called when a preview starts, to pause the main player. */
    var onStart: () -> Unit = {}

    fun toggle(id: String, withVideo: Boolean) {
        if (playingId == id) { stop(); return }
        stop()
        playingId = id
        loading = true
        failedId = null
        onStart()
        job = scope.launch {
            try {
                val audioUrl = withContext(Dispatchers.IO) { StreamResolver.resolve(id) }
                val audio = progressive(audioUrl, emptyMap())
                val video = if (withVideo) {
                    withContext(Dispatchers.IO) { runCatching { InnerTubeXResolver.extractVideo(id, VIDEO_HEIGHT) }.getOrNull() }
                } else null
                val source: MediaSource = if (video != null) MergingMediaSource(progressive(video.url, video.headers), audio) else audio
                showsVideo = video != null
                val exo = ensurePlayer()
                surface?.let { exo.setVideoTextureView(it) }
                exo.setMediaSource(source)
                exo.prepare()
                exo.seekTo(START_MS)
                exo.playWhenReady = true
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                fail(id)
            }
        }
    }

    fun attach(view: TextureView?) {
        surface = view
        player?.let { if (view != null) it.setVideoTextureView(view) else it.clearVideoSurface() }
    }

    fun stop() {
        job?.cancel()
        job = null
        player?.stop()
        playingId = null
        loading = false
        showsVideo = false
    }

    fun release() {
        stop()
        player?.release()
        player = null
    }

    private fun fail(id: String) {
        stop()
        failedId = id
    }

    private fun progressive(url: String, headers: Map<String, String>): MediaSource {
        val upstream = OkHttpDataSource.Factory(Http.client).setDefaultRequestProperties(headers)
        return ProgressiveMediaSource.Factory(ChunkedDataSource.Factory(upstream, CHUNK_BYTES))
            .createMediaSource(MediaItem.fromUri(url))
    }

    private fun ensurePlayer(): ExoPlayer = player ?: ExoPlayer.Builder(context).build().apply {
        addListener(object : Player.Listener {
            override fun onPlaybackStateChanged(state: Int) {
                if (state == Player.STATE_READY) loading = false
                if (state == Player.STATE_ENDED) stop()
            }

            override fun onPlayerError(error: PlaybackException) {
                playingId?.let { fail(it) }
            }
        })
    }.also { player = it }

    private companion object {
        /** Start a little in, where the song usually has begun. */
        const val START_MS = 30_000L
        const val VIDEO_HEIGHT = 480
        const val CHUNK_BYTES = 1L * 1024 * 1024
    }
}

/** A [SongPreview] for the picker; pauses the main player while previewing and resumes it after. */
@Composable
internal fun rememberSongPreview(): SongPreview {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val controller by rememberUpdatedState(rememberMediaController())
    val preview = remember { SongPreview(context, scope) }
    var resumeMain by remember { mutableStateOf(false) }
    preview.onStart = {
        val main = controller
        if (main != null && main.isPlaying) {
            main.pause()
            resumeMain = true
        }
    }
    DisposableEffect(preview) {
        onDispose {
            preview.release()
            if (resumeMain) controller?.play()
        }
    }
    return preview
}
