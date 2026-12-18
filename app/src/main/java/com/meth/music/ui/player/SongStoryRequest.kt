package com.meth.music.ui.player

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * METH: "Song story" from a song's menu. The story lives over the player (KilexSongStory in
 * MainActivity), which may not be on screen yet: the menu raises the player and leaves this
 * set, and the player opens the story as soon as it is there.
 */
object SongStoryRequest {
    private val _pending = MutableStateFlow(false)
    val pending: StateFlow<Boolean> = _pending.asStateFlow()

    fun open() { _pending.value = true }

    fun handled() { _pending.value = false }
}
