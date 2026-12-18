package com.meth.music.ui.player

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay

/**
 * METH: Sing on the lyrics screen, as Apple Music has it. Hidden unless the listener turns it on
 * in the Sing sheet (it is in beta). A tap turns the singer down (to where it was last left, a
 * little voice by default) or back up; holding the mic raises a tall slider above it, dragged up
 * for more voice and down for less, which hides itself again a moment after the finger lifts.
 * Sing is off again on every new song, so nothing keeps working in the background.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun SingLyricsButton(enabled: Boolean, modifier: Modifier = Modifier) {
    val host = PlayerPlatform.host
    val shown by host.singOnLyrics.collectAsStateWithLifecycle()
    if (!shown) return
    val vocals by host.singVocals.collectAsStateWithLifecycle()
    val on = vocals < 0.995f
    var last by remember { mutableFloatStateOf(DEFAULT_SING_VOCALS) }
    var sliderOpen by remember { mutableStateOf(false) }
    var touches by remember { mutableIntStateOf(0) }
    val chrome = LocalPlayerChrome.current
    val disc by animateFloatAsState(if (on) 0.34f else 0.18f, label = "singDisc")
    LaunchedEffect(sliderOpen, touches) {
        if (sliderOpen) {
            delay(SLIDER_HIDE_MS)
            sliderOpen = false
        }
    }
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = modifier) {
        AnimatedVisibility(
            visible = sliderOpen && enabled,
            enter = fadeIn() + scaleIn(initialScale = 0.85f, transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 1f)),
            exit = fadeOut() + scaleOut(targetScale = 0.85f, transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 1f)),
        ) {
            // Apple Music's tall capsule: the fill is how much of the voice is heard.
            Box(
                contentAlignment = Alignment.BottomCenter,
                modifier = Modifier
                    .padding(bottom = 10.dp)
                    .width(46.dp)
                    .height(150.dp)
                    .clip(RoundedCornerShape(23.dp))
                    .background(Color.White.copy(alpha = 0.18f))
                    .pointerInput(Unit) {
                        detectVerticalDragGestures(onDragEnd = { touches++ }) { change, drag ->
                            change.consume()
                            val v = (host.singVocals.value - drag / size.height).coerceIn(0f, 0.98f)
                            host.setSingVocals(v)
                            last = v
                            touches++
                        }
                    },
            ) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .fillMaxHeight(vocals.coerceIn(0.04f, 1f))
                        .background(Color.White.copy(alpha = 0.9f)),
                )
                Icon(
                    Icons.Rounded.Mic,
                    contentDescription = null,
                    tint = if (vocals > 0.12f) Color.Black.copy(alpha = 0.7f) else Color.White,
                    modifier = Modifier.padding(bottom = 10.dp).size(18.dp),
                )
            }
        }
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .additiveChrome(chrome)
                .background(Color.White.copy(alpha = disc))
                .combinedClickable(
                    enabled = enabled,
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onLongClick = {
                        if (!on) host.setSingVocals(last)
                        sliderOpen = true
                        touches++
                    },
                    onClick = {
                        sliderOpen = false
                        host.setSingVocals(if (on) 1f else last)
                    },
                ),
        ) {
            Icon(
                host.singIcon ?: Icons.Rounded.Mic,
                contentDescription = "Sing",
                tint = if (on) Color.White else chromeWhite(0.78f),
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

/** A little of the singer stays by default, as Apple Music does, so the words keep their place. */
private const val DEFAULT_SING_VOCALS = 0.15f
private const val SLIDER_HIDE_MS = 2_500L
