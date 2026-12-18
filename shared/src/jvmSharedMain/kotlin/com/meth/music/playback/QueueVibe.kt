package com.meth.music.playback

import com.meth.music.data.model.Provider
import com.meth.music.data.model.RadioChip
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Kilex Music: the queue's vibe — the chips YouTube Music puts over its queue (Familiar,
 * Discover, Deep cuts, Chill, a decade…) that tune what AutoPlay plays next.
 *
 * The chips come with each radio YouTube Music sends; a choice is kept by its name, so it
 * carries on to the next song's radio (whose chips are that song's own). The playback service
 * watches [selected] and refills AutoPlay's part of the queue when it changes.
 */
object QueueVibe {
    private val _chips = MutableStateFlow<List<RadioChip>>(emptyList())

    /** The current song's chips, the default ("All") first. */
    val chips: StateFlow<List<RadioChip>> = _chips.asStateFlow()

    private val _selected = MutableStateFlow<String?>(null)

    /** The chosen chip's name; null is YouTube Music's own mix ("All"). */
    val selected: StateFlow<String?> = _selected.asStateFlow()

    private val _loading = MutableStateFlow(false)

    /** While AutoPlay is being refilled for a new choice. */
    val loading: StateFlow<Boolean> = _loading.asStateFlow()

    fun select(title: String?) {
        if (_selected.value == title) return
        _loading.value = true
        _selected.value = title
    }

    fun publish(chips: List<RadioChip>) {
        if (chips.isNotEmpty()) _chips.value = chips
    }

    fun loaded() {
        _loading.value = false
    }

    private val _source = MutableStateFlow<Pair<Provider, String?>?>(null)

    /**
     * Kilex: who filled AutoPlay last — the service and, for an extension, its name — for the
     * logo by the queue's AutoPlay heading. Null when only YouTube Music is there (no logo).
     */
    val source: StateFlow<Pair<Provider, String?>?> = _source.asStateFlow()

    fun filledBy(provider: Provider, name: String?) {
        _source.value = provider to name
        if (provider == Provider.EXTENSION && name != null) extensionName = name
    }

    /** The extension that last filled AutoPlay, for its logo on songs it gave. */
    @Volatile var extensionName: String? = null
        private set

    /** No logo: only one service is there to fill AutoPlay. */
    fun clearSource() {
        _source.value = null
    }
}
