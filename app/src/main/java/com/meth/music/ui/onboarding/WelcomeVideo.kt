package com.meth.music.ui.onboarding

import android.net.Uri
import android.view.TextureView
import androidx.annotation.RawRes
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import kotlin.math.roundToInt

/**
 * METH welcome: a silent clip from the app's own files, looping. Its own small player, never the
 * music player: no sound, no audio focus, nothing in the notification. Paused while the app is in
 * the background, released when the welcome goes.
 */
@Composable
internal fun rememberLoopingVideo(@RawRes clip: Int): ExoPlayer {
    val context = LocalContext.current
    val player = remember(clip) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(Uri.parse("android.resource://${context.packageName}/$clip")))
            repeatMode = Player.REPEAT_MODE_ONE
            volume = 0f
            playWhenReady = true
            prepare()
        }
    }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(player, lifecycle) {
        val watcher = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> player.pause()
                Lifecycle.Event.ON_RESUME -> player.play()
                else -> Unit
            }
        }
        lifecycle.addObserver(watcher)
        onDispose {
            lifecycle.removeObserver(watcher)
            player.release()
        }
    }
    return player
}

/**
 * Draws [player] so it covers the whole box (like CSS `object-fit: cover`), cut at the sides or the
 * foot. [top] keeps the top of the clip in view (screen recordings), otherwise the middle.
 * Hidden until the first frame is drawn, then faded in, so there is never a black flash.
 */
@Composable
internal fun VideoCover(
    player: ExoPlayer,
    aspect: Float,
    modifier: Modifier = Modifier,
    top: Boolean = false,
) {
    var shown by remember(player) { mutableStateOf(false) }
    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onRenderedFirstFrame() {
                shown = true
            }
        }
        player.addListener(listener)
        onDispose { player.removeListener(listener) }
    }
    val alpha by animateFloatAsState(if (shown) 1f else 0f, tween(400), label = "videoIn")
    Box(modifier.clipToBounds()) {
        AndroidView(
            factory = { context ->
                TextureView(context).also {
                    it.isOpaque = false
                    player.setVideoTextureView(it)
                }
            },
            onRelease = { player.clearVideoTextureView(it) },
            modifier = Modifier
                .cover(aspect, top)
                .graphicsLayer { this.alpha = alpha },
        )
    }
}

private fun Modifier.cover(aspect: Float, top: Boolean) = layout { measurable, constraints ->
    val width = constraints.maxWidth
    val height = constraints.maxHeight
    var videoWidth = width
    var videoHeight = (width / aspect).roundToInt()
    if (videoHeight < height) {
        videoHeight = height
        videoWidth = (height * aspect).roundToInt()
    }
    val placeable = measurable.measure(Constraints.fixed(videoWidth, videoHeight))
    layout(width, height) {
        placeable.place((width - videoWidth) / 2, if (top) 0 else (height - videoHeight) / 2)
    }
}

/** The background loop: six clips, each on screen for this long, cross-faded into one file. */
internal const val WELCOME_CLIP_MILLIS = 3_200L
internal const val WELCOME_CLIP_COUNT = 6
