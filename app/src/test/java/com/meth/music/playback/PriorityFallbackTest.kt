package com.meth.music.playback

import com.meth.music.data.sources.SourceStream
import com.meth.music.data.sources.StreamFormat
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** METH: YouTube must not start before a higher-ranked source's grace window expires. */
class PriorityFallbackTest {

    private fun stream(host: String) = SourceStream(
        url = "https://$host/track",
        format = StreamFormat(codec = "aac", kbps = 128),
    )

    @Test
    fun `YouTube waits for a higher-ranked lookup inside the grace window`() = runBlocking {
        val lookup = CompletableDeferred<SourceStream?>()
        val fallback = CompletableDeferred<Result<String>>().apply {
            complete(Result.success("https://youtube.example/track"))
        }
        val spotify = stream("spotify.example")
        launch(Dispatchers.Default) {
            delay(150)
            lookup.complete(spotify)
        }

        val elapsed = kotlin.system.measureTimeMillis {
            assertEquals(spotify, awaitModuleOrYouTubeFallback(lookup, fallback, graceMs = 1_000))
        }
        assertTrue("answered too soon at ${elapsed}ms", elapsed >= 100)
        assertTrue("held too long at ${elapsed}ms", elapsed < 1_000)
    }

    @Test
    fun `grace expiry falls back to YouTube and leaves the top lookup running`() = runBlocking {
        val lookup = CompletableDeferred<SourceStream?>()
        val fallback = CompletableDeferred<Result<String>>().apply {
            complete(Result.success("https://youtube.example/track"))
        }

        val elapsed = kotlin.system.measureTimeMillis {
            assertNull(awaitModuleOrYouTubeFallback(lookup, fallback, graceMs = 150))
        }
        assertTrue("expired too soon at ${elapsed}ms", elapsed >= 100)
        assertTrue("held too long at ${elapsed}ms", elapsed < 1_000)
        assertFalse("grace expiry cancelled the higher-ranked lookup", lookup.isCancelled)
        val spotify = stream("spotify.example")
        lookup.complete(spotify)
        assertEquals(spotify, lookup.await())
    }

    @Test
    fun `a completed lookup wins even with grace off`() = runBlocking {
        val spotify = stream("spotify.example")
        val lookup = CompletableDeferred(spotify)
        val fallback = CompletableDeferred<Result<String>>().apply {
            complete(Result.success("https://youtube.example/track"))
        }
        assertEquals(spotify, awaitModuleOrYouTubeFallback(lookup, fallback, graceMs = 0))
    }

    @Test
    fun `a failed YouTube fallback still waits for the higher-ranked lookup`() = runBlocking {
        val lookup = CompletableDeferred<SourceStream?>()
        val fallback = CompletableDeferred<Result<String>>().apply {
            complete(Result.failure(IllegalStateException("unavailable")))
        }
        val spotify = stream("spotify.example")
        launch(Dispatchers.Default) {
            delay(150)
            lookup.complete(spotify)
        }
        assertEquals(spotify, awaitModuleOrYouTubeFallback(lookup, fallback, graceMs = 0))
    }
}
