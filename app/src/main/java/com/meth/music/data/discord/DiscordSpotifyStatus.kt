package com.meth.music.data.discord

import com.meth.music.data.settings.AppSettings
import com.my.kizzy.rpc.KizzyRPC
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * METH: applies Listening activity to Discord's Spotify connection immediately, even with
 * nothing playing or METH's own Discord presence off. The switch is authoritative: off hides
 * Spotify's Discord card until it is turned back on in METH, and the chosen value stays after
 * the app closes.
 */
object DiscordSpotifyStatus {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val lock = Mutex()
    private var applied: Pair<String, Boolean>? = null

    fun sync() {
        scope.launch { applyLatest() }
    }

    /** Retries a failed or unconfirmed write; a no-op once this account's value is applied. */
    suspend fun ensure() = applyLatest()

    private suspend fun applyLatest() {
        lock.withLock {
            val token = AppSettings.discordToken.value
            val show = AppSettings.listenActivity.value
            if (token.isBlank()) {
                applied = null
                return@withLock
            }
            val wanted = token to show
            if (applied == wanted) return@withLock
            val result = runCatching {
                KizzyRPC.setSpotifyConnectionActivity(
                    token = token,
                    show = show,
                    userAgent = SuperProperties.userAgent,
                    superPropertiesBase64 = SuperProperties.superPropertiesBase64,
                )
            }.getOrNull() ?: return@withLock
            // null means no linked Spotify connection; keep the write unconfirmed so it retries.
            if (result.isSuccess && result.getOrNull() != null) applied = wanted
        }
    }
}
