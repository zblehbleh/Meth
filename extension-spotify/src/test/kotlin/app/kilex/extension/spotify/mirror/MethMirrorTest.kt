package app.kilex.extension.spotify.mirror

import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** METH's listen mirror changes to the engine: one song only, the "METH" device, the header's pssh. */
class MethMirrorTest {
    @Test
    fun a_mirror_stops_at_the_end_of_its_song() = runTest {
        val rig = Rig(backgroundScope)
        rig.engine.followAdvance = false
        rig.start()
        rig.engine.handleDealerFrame(rig.replaceState(2, paused = false, seekTo = 0))
        rig.engine.handlePlayerEvent(PlayerEvent.Loaded(153_889))
        rig.engine.handlePlayerEvent(PlayerEvent.Playing(0))
        rig.playFor(0, 153_500)
        rig.engine.handlePlayerEvent(PlayerEvent.Ended(153_889))
        // Counted and finalized like the Web Player, but no next song is loaded: nobody hears it.
        assertEquals(
            listOf("before_track_load", "started_playing", "played_threshold_reached", "track_data_finalized"),
            rig.http.debugSources(),
        )
        assertTrue(rig.player.calls.last() == "stop", rig.player.calls.toString())
    }

    @Test
    fun the_device_is_called_meth() {
        val body = Bodies.register(EngineConfig(name = "METH"), "d".repeat(40), "conn", "corr").toString()
        assertTrue("\"name\":\"METH\"" in body, body)
        val web = Bodies.register(EngineConfig(), "d".repeat(40), "conn", "corr").toString()
        assertTrue("\"name\":\"Web Player (Firefox)\"" in web, web)
    }

    @Test
    fun the_widevine_pssh_is_taken_whole_from_the_header() {
        val widevine = byteArrayOf(
            0xed.toByte(), 0xef.toByte(), 0x8b.toByte(), 0xa9.toByte(), 0x79, 0xd6.toByte(), 0x4a, 0xce.toByte(),
            0xa3.toByte(), 0xc8.toByte(), 0x27, 0xdc.toByte(), 0xd5.toByte(), 0x1d, 0x21, 0xed.toByte(),
        )
        val other = ByteArray(16) { 1 }
        fun box(system: ByteArray, data: ByteArray): ByteArray {
            val size = 32 + data.size
            return byteArrayOf((size shr 24).toByte(), (size shr 16).toByte(), (size shr 8).toByte(), size.toByte()) +
                "pssh".toByteArray() + ByteArray(4) + system +
                byteArrayOf(0, 0, 0, data.size.toByte()) + data
        }
        val wanted = box(widevine, byteArrayOf(9, 8, 7))
        val header = ByteArray(20) + box(other, byteArrayOf(1, 2)) + wanted + ByteArray(8)
        assertContentEquals(wanted, SilentPlayer.widevinePssh(header))
        assertNull(SilentPlayer.widevinePssh(ByteArray(20) + box(other, byteArrayOf(1))))
    }
}
