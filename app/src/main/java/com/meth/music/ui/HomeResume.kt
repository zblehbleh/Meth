package com.meth.music.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.meth.music.data.settings.AppSettings
import com.meth.music.playback.PlayerState
import com.meth.music.playback.rememberMediaController
import com.meth.music.playback.rememberPlayerState
import com.meth.music.ui.dj.KilexDjCard
import com.meth.music.ui.components.ResumeCard

/**
 * METH: the Home slot for a queue that came back from disk at launch.
 *
 * Null once the session has played anything, after the card is dismissed, or
 * when there is no queue to resume — so it shows for a restored, not yet
 * started queue and never for a normal mid-session pause.
 */
@Composable
internal fun rememberResumeSlot(player: PlayerState, onResume: () -> Unit): (@Composable () -> Unit)? {
    var dismissed by remember { mutableStateOf(false) }
    var started by remember { mutableStateOf(false) }
    LaunchedEffect(player.isPlaying) { if (player.isPlaying) started = true }
    val song = player.song
    if (!showResume(dismissed, started, player.isPlaying, song != null, player.queue.isNotEmpty())) return null
    val ready = song ?: return null
    return {
        ResumeCard(
            song = ready,
            positionMs = player.position.positionMs,
            queueSize = player.queue.size,
            onResume = {
                started = true
                onResume()
            },
            onDismiss = { dismissed = true },
        )
    }
}

/**
 * Whether the card belongs on Home: a queue is loaded, nothing has played this
 * session, playback is paused and the listener has not put the card away.
 */
internal fun showResume(
    dismissed: Boolean,
    started: Boolean,
    isPlaying: Boolean,
    hasSong: Boolean,
    hasQueue: Boolean,
): Boolean = !dismissed && !started && !isPlaying && hasSong && hasQueue

/**
 * MethApp's Home top slot: the resume card, then Kilex DJ's card. One slot
 * because MethApp is at the JVM's method-size limit and cannot take another
 * argument; the resume card draws nothing when there is no restored queue.
 */
internal val HomeTopSlot: @Composable () -> Unit = { HomeTopSlotContent() }

@Composable
private fun HomeTopSlotContent() {
    val controller = rememberMediaController()
    val player = rememberPlayerState(controller)
    val enabled by AppSettings.resumeCard.collectAsStateWithLifecycle()
    if (enabled) rememberResumeSlot(player) { controller?.play() }?.invoke()
    KilexDjCard()
}
