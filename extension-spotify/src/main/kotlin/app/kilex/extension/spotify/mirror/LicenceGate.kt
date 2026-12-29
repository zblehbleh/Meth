// METH's own extension code (GPL-3.0). The shape follows Quackify's LicenseGate
// (https://github.com/23fpsz/Quackify, GPL-3.0), rewritten for this engine.
package app.kilex.extension.spotify.mirror

import kotlin.random.Random
import kotlinx.coroutines.sync.withLock

/**
 * How long the licence endpoint stays closed after it answers 429.
 *
 * Spotify's Widevine endpoint refuses in bursts that outlast a single request's retries: a track
 * whose licence was refused was retried by the player every ~350 ms, and each retry was another
 * POST that pushed the window further out. Observed in a field log as `audio licence: 429` twice a
 * second for thirty seconds, ending in a song that never played.
 *
 * So the refusal is remembered here, process-wide, rather than inside one request. Until the window
 * closes nothing asks again: the player's retry waits for it, and a speculative ask (a prefetch or
 * the next song's licence) is skipped instead of spending the budget.
 *
 * The escalating ladder and the 90 s strike decay are Quackify's: a fresh user pick used to zero
 * the strikes, which bought every tap its own full ladder.
 */
internal class LicenceGate(private val nowMs: () -> Long) {
    /**
     * One licence ask at a time. Two players (or a player retry and a prefetch) asking through the
     * same gate must not wake together when it opens and send a burst of POSTs back into the 429.
     */
    private val requestLock = kotlinx.coroutines.sync.Mutex()

    private var openAtMs = 0L
    private var strikes = 0
    private var lastRefusalMs = 0L

    /** Runs [block] with the gate's ask lock held. */
    suspend fun <T> request(block: suspend () -> T): T = requestLock.withLock { block() }

    /** True while a refusal still counts, so a new tap cannot reset the ladder. */
    private fun cooling() = nowMs() - lastRefusalMs < STRIKE_DECAY_MS

    /** How long the endpoint stays closed; 0 when it may be asked. */
    @Synchronized
    fun remainingMs(): Long = (openAtMs - nowMs()).coerceAtLeast(0L)

    /** A 429 (or a refused licence): closes the gate for [retryAfterMs], or the ladder's window. */
    @Synchronized
    fun refused(retryAfterMs: Long = 0L) {
        val now = nowMs()
        strikes++
        lastRefusalMs = now
        val ladder = (BASE_MS shl (strikes - 1).coerceAtMost(STEPS)).coerceAtMost(MAX_MS)
        val server = retryAfterMs.coerceIn(0L, SERVER_CAP_MS)
        val base = maxOf(ladder, server)
        // Jittered so several callers do not all return on the same instant.
        val wait = base + Random.nextLong(0L, (base / 4L).coerceAtLeast(250L))
        openAtMs = maxOf(openAtMs, now + wait)
    }

    /** A licence came back: the ladder starts over on the next failure. */
    @Synchronized
    fun allowed() {
        openAtMs = 0L
        if (!cooling()) strikes = 0
    }

    /**
     * Waits out a closed gate before asking, or returns at once when it is open. A caller already
     * inside its own timeout is not held longer than [limitMs]; it is told to give up instead.
     * Even when the window is longer than [limitMs], the wait is spent rather than returning at
     * once, so a player retry cannot burn its attempts in a tight loop.
     */
    suspend fun await(limitMs: Long): Boolean {
        val remaining = remainingMs()
        if (remaining <= 0L) return true
        val wait = minOf(remaining, limitMs)
        kotlinx.coroutines.delay(wait)
        return remainingMs() <= 0L
    }

    private companion object {
        const val BASE_MS = 2_000L
        const val MAX_MS = 12_000L
        const val STEPS = 5
        const val SERVER_CAP_MS = 10 * 60_000L
        const val STRIKE_DECAY_MS = 90_000L
    }
}

/** The one gate every licence ask of this process goes through, whatever song or engine asks. */
internal val licenceGate = LicenceGate(System::currentTimeMillis)
