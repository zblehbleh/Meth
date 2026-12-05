package com.meth.music.extension

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * METH: the photo of the account signed in on an extension (Spotify), for the profile button
 * when no YouTube Music account gives one. Asked once each time an extension connects, off the
 * main thread; null while there is none.
 */
object ServiceProfilePhoto {
    private val _url = MutableStateFlow<String?>(null)
    val url: StateFlow<String?> = _url

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    @Volatile private var started = false

    /** Starts following the extensions; safe to call many times. */
    fun start() {
        if (started) return
        started = true
        scope.launch {
            ExtensionHost.extensions
                .map { list -> list.firstOrNull { it.connected && it.has(ExtensionFeature.LIBRARY) } }
                .distinctUntilChanged { a, b -> a?.id == b?.id && a?.connected == b?.connected }
                .collect { extension ->
                    _url.value = extension?.let {
                        runCatching { ExtensionCalls.profile(it, null)?.imageUrl }.getOrNull()
                    }?.takeIf { it.isNotBlank() }
                }
        }
    }
}
