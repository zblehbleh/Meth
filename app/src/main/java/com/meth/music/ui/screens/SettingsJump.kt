package com.meth.music.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.meth.music.ui.theme.methAccent
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * METH: search that takes you to the setting, as a Samsung phone's Settings does. A search
 * result sets [target] to the setting's name and opens its page; the row with that name scrolls
 * itself to the middle and flashes three times (a light tick each time), stays lit a moment,
 * then fades.
 */
object SettingsJump {
    val target = MutableStateFlow<String?>(null)
}

@OptIn(ExperimentalFoundationApi::class)
internal fun Modifier.jumpHighlight(key: String?): Modifier = composed {
    if (key == null) return@composed this
    val target by SettingsJump.target.collectAsStateWithLifecycle()
    val glow = remember { Animatable(0f) }
    val requester = remember { BringIntoViewRequester() }
    var size by remember { mutableStateOf(IntSize.Zero) }
    val haptics = LocalHapticFeedback.current
    val accent = methAccent()
    LaunchedEffect(target) {
        if (target != key) return@LaunchedEffect
        // Lets the page finish sliding in before it scrolls.
        delay(380)
        val h = size.height.toFloat()
        requester.bringIntoView(Rect(0f, -h * 1.5f, size.width.toFloat(), h * 2.5f))
        delay(120)
        repeat(3) {
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            glow.animateTo(1f, tween(200))
            glow.animateTo(0.2f, tween(260))
        }
        glow.animateTo(0.7f, tween(200))
        delay(2600)
        glow.animateTo(0f, tween(700))
        if (SettingsJump.target.value == key) SettingsJump.target.value = null
    }
    this
        .onSizeChanged { size = it }
        .bringIntoViewRequester(requester)
        .drawBehind {
            if (glow.value > 0f) {
                drawRoundRect(
                    color = accent.copy(alpha = 0.34f * glow.value),
                    cornerRadius = CornerRadius(16.dp.toPx()),
                )
            }
        }
}
