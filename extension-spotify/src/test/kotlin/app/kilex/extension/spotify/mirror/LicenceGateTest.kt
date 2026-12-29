package app.kilex.extension.spotify.mirror

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/**
 * The licence endpoint refuses in bursts longer than one request's retries. A field log showed the
 * app retrying every ~350 ms, each retry another POST, and a song that never played. These tests pin
 * the two halves of the fix: one attempt per ask (so the 429 reaches the gate instead of being spent
 * on a ladder), and a window remembered across asks, strikes and all.
 */
class LicenceGateTest {
    private val spclient = "https://gew4-spclient.spotify.com"

    private fun licences(http: FakeHttp, env: Environment, gate: LicenceGate): Licences =
        Licences(SpClient(http, FakeTokens(), EngineConfig(), onEvent = {}), env, EngineConfig().sdkVersion, gate)
            .apply { spclient = this@LicenceGateTest.spclient }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun licence_requests_are_serialised_through_the_gate() = runTest {
        val gate = LicenceGate { testScheduler.currentTime }
        var active = 0
        var peak = 0
        val first = launch {
            gate.request {
                active++
                peak = maxOf(peak, active)
                kotlinx.coroutines.delay(100)
                active--
            }
        }
        val second = launch {
            gate.request {
                active++
                peak = maxOf(peak, active)
                kotlinx.coroutines.delay(100)
                active--
            }
        }
        first.join()
        second.join()
        assertEquals(1, peak, "two licence asks ran at once")
        assertEquals(200L, testScheduler.currentTime)
    }

    @Test
    fun a_refusal_holds_the_next_ask_and_the_ladder_escalates() {
        var now = 1_000_000L
        val gate = LicenceGate { now }

        gate.refused()
        val first = gate.remainingMs()
        assertTrue(first >= 2_000L, "the first refusal holds the gate for at least one step: $first")

        now += first
        assertEquals(0L, gate.remainingMs(), "the window is over")

        gate.refused()
        assertTrue(gate.remainingMs() >= 4_000L, "a second refusal escalates: ${gate.remainingMs()}")
    }

    @Test
    fun a_licence_that_comes_back_opens_the_gate_at_once() {
        var now = 1_000_000L
        val gate = LicenceGate { now }

        gate.refused()
        assertTrue(gate.remainingMs() > 0L)

        now += gate.remainingMs()
        assertEquals(0L, gate.remainingMs())
        gate.allowed()
        // A success opens it immediately: the next ask is not delayed at all.
        assertEquals(0L, gate.remainingMs())
    }

    @Test
    fun a_fresh_pick_does_not_reset_the_ladder_inside_the_decay_window() {
        var now = 1_000_000L
        val gate = LicenceGate { now }

        gate.refused()
        gate.refused()
        gate.refused()
        val escalated = gate.remainingMs()

        // A success this soon is still inside the decay window: the strikes stand.
        gate.allowed()
        gate.refused()
        assertTrue(gate.remainingMs() >= escalated / 2, "the ladder survived the pick: ${gate.remainingMs()}")

        // Long after, the ladder starts over.
        now += 120_000L
        gate.allowed()
        gate.refused()
        assertTrue(gate.remainingMs() < escalated, "decayed to the first step: ${gate.remainingMs()}")
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun a_window_longer_than_the_wait_still_spends_the_wait() = runTest {
        val base = 1_000_000L
        val scheduler = testScheduler
        val gate = LicenceGate { base + scheduler.currentTime }
        gate.refused(retryAfterMs = 120_000L)

        val before = scheduler.currentTime
        val opened = gate.await(15_000L)
        assertTrue(!opened, "the gate is still closed after the caller's wait")
        assertEquals(15_000L, scheduler.currentTime - before, "the caller waited instead of failing in a tight loop")
        assertTrue(gate.remainingMs() > 0L)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun the_licence_post_is_one_attempt_so_the_429_reaches_the_gate() = runTest {
        val http = FakeHttp()
        // The gate and the licence transport read the same clock, and it is this test's virtual
        // time: a hand-moved FakeEnv would leave the gate's wait and its remainingMs disagreeing.
        val base = 1_000_000L
        val scheduler = testScheduler
        val env = object : Environment {
            override fun nowMs() = base + scheduler.currentTime
            override fun randomHex(chars: Int) = "a".repeat(chars)
        }
        val gate = LicenceGate { env.nowMs() }
        val licences = licences(http, env, gate)
        http.failNext("/widevine-license/v1/audio/license", 429, mapOf("retry-after" to "3"), times = 1)

        val refused = assertFailsWith<EngineException.RateLimited> { licences.licence(ByteArray(8)) }
        assertEquals(1, http.count("/widevine-license/v1/audio/license"), "one POST, not a ladder")
        assertEquals(3_000L, refused.retryAfterMs, "the server's Retry-After reaches the gate")
        assertTrue(gate.remainingMs() >= 3_000L, "the gate is closed for it: ${gate.remainingMs()}")

        // The next ask inside the window waits it out rather than spending a POST on it, then
        // gets the licence the endpoint was going to refuse a moment earlier.
        val licence = licences.licence(ByteArray(8))
        assertEquals(2, http.count("/widevine-license/v1/audio/license"), "one ask, once the window is over")
        assertTrue(licence.isNotEmpty(), "the licence is the endpoint's bytes")
        assertEquals(0L, gate.remainingMs())
    }
}
