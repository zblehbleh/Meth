package com.meth.music.playback

import android.net.Uri
import android.util.Log
import com.meth.music.data.TrackLog
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.HttpDataSource
import androidx.media3.datasource.TransferListener
import com.meth.music.data.innertube.PlayerClient
import com.meth.music.data.innertube.StreamResolver
import java.io.InterruptedIOException

/**
 * Fetches a stream as a run of bounded ranges instead of one open-ended read.
 *
 * googlevideo paces a continuous response down to roughly playback speed:
 * ask for a whole track in one request and it arrives at about 15kB/s, barely
 * ahead of the rate it is being consumed at. Ask for the same bytes as bounded
 * ranges and each one is served at line rate — measured on the same track,
 * over the same connection, seconds apart:
 *
 * ```
 *   GET (unbounded)               15.5 kB/s
 *   Range: bytes=0-2097151         5.7 MB/s
 * ```
 *
 * That is the difference between a player that can build a buffer and one that
 * can only just keep up, and it is why a stall never recovers into a cushion:
 * there is no spare bandwidth to catch up with.
 *
 * [AudioCache] already fetches this way — it is why read-ahead can put a whole
 * track on disk in the time between songs. This puts the player's own reads on
 * the same footing, which matters for the track being listened to right now:
 * read-ahead deliberately never touches it (Media3 locks a cache entry to one
 * writer), so without this it is the one track that always streams throttled.
 *
 * Transparent to everything above it. [CacheDataSource][androidx.media3.datasource.cache.CacheDataSource]
 * sees one continuous stream of the length it asked for. Bounded requests are
 * split too, so no caller can exceed [PlayerClient.rangeBytesFor].
 */
@UnstableApi
class ChunkedDataSource(
    private val plain: DataSource,
    private val chunkBytes: Long,
    /** METH: what [RangedStreams] files are read through (short time limits), or [plain]. */
    private val rangedUpstream: DataSource? = null,
) : DataSource {

    /** The source reads go through now: [rangedUpstream] for a ranged file, else [plain]. */
    private var upstream: DataSource = plain

    /** METH: a [RangedStreams] file: its links, the one in use, and whether its size is known. */
    private var ranged = false
    private var links: List<String> = emptyList()
    private var linkIndex = 0

    private var baseSpec: DataSpec? = null
    private var position = 0L
    private var bytesRemaining = 0L
    private var chunkRemaining = 0L
    private var chunkOpen = false
    private var rangeBytes = chunkBytes

    /** Set when the request can't be improved on, and is simply forwarded. */
    private var passthrough = false

    override fun addTransferListener(transferListener: TransferListener) {
        plain.addTransferListener(transferListener)
        rangedUpstream?.addTransferListener(transferListener)
    }

    /**
     * The total size has to be known up front, or there is no way to say where
     * the last range ends. Every progressive googlevideo URL carries it as
     * `clen`, which costs nothing to read; anything else is forwarded as-is.
     */
    override fun open(dataSpec: DataSpec): Long {
        baseSpec = dataSpec
        position = dataSpec.position
        ranged = false
        upstream = plain

        val total = dataSpec.uri.getQueryParameter("clen")?.toLongOrNull()
        if (total == null && RangedStreams.isRanged(dataSpec.uri.toString())) return openRanged(dataSpec)
        if (total == null) {
            passthrough = true
            chunkOpen = true
            // Reported, not just thrown. Nothing but googlevideo carries `clen`,
            // so every module stream comes through this branch — and this was
            // the one open in the app whose refusal was neither logged nor
            // handed anywhere. A dead Tidal URL surfaced as a bare
            // ExoPlaybackException with not one line naming the server that
            // produced it or the status it produced.
            try {
                return upstream.open(dataSpec)
            } catch (e: Exception) {
                if (e !is InterruptedIOException) {
                    // `host` is null exactly when the URL was too broken to
                    // parse, which is the case most in need of naming — so fall
                    // back to the string itself rather than logging "null".
                    val who = dataSpec.uri.host ?: dataSpec.uri.toString().take(120)
                    TrackLog.w(TAG, "$who refused the stream: ${e.message}")
                    report(dataSpec, e)
                }
                throw e
            }
        }

        passthrough = false
        val end = if (dataSpec.length == C.LENGTH_UNSET.toLong()) {
            total
        } else {
            minOf(total, position + dataSpec.length)
        }
        bytesRemaining = (end - position).coerceAtLeast(0L)
        rangeBytes = minOf(chunkBytes, PlayerClient.rangeBytesFor(dataSpec.uri.toString()))
        if (bytesRemaining > 0) openChunk()
        return bytesRemaining
    }

    /**
     * METH: a [RangedStreams] file. The first range also tells the file's size (Content-Range),
     * so the rest is read range by range as a googlevideo file is. A server that sends the whole
     * file instead is read as it comes.
     */
    private fun openRanged(dataSpec: DataSpec): Long {
        passthrough = false
        ranged = true
        upstream = rangedUpstream ?: plain
        links = RangedStreams.linksFor(dataSpec.uri.toString())
        linkIndex = 0
        rangeBytes = minOf(chunkBytes, RANGED_CHUNK_BYTES)
        bytesRemaining = if (dataSpec.length == C.LENGTH_UNSET.toLong()) Long.MAX_VALUE else dataSpec.length
        openChunk()
        val total = upstream.responseHeaders.entries
            .firstOrNull { it.key.equals("Content-Range", ignoreCase = true) }
            ?.value?.firstOrNull()
            ?.substringAfterLast('/')?.trim()?.toLongOrNull()
        if (total == null) {
            // No size given: read the rest as one request, as before.
            closeChunk()
            passthrough = true
            chunkOpen = true
            val spec = dataSpec.buildUpon().setUri(android.net.Uri.parse(links[linkIndex])).build()
            return upstream.open(spec)
        }
        val end = if (dataSpec.length == C.LENGTH_UNSET.toLong()) total else minOf(total, position + dataSpec.length)
        bytesRemaining = (end - position).coerceAtLeast(0L)
        chunkRemaining = minOf(chunkRemaining, bytesRemaining)
        return bytesRemaining
    }

    private fun openChunk() {
        if (ranged) return openRangedChunk()
        val length = minOf(rangeBytes, bytesRemaining)
        val spec = requireNotNull(baseSpec).buildUpon()
            .setPosition(position)
            .setLength(length)
            .build()
        try {
            upstream.open(spec)
        } catch (e: Exception) {
            // Which client minted the URL is the first thing worth knowing when
            // a range is refused, and it isn't recoverable from anywhere else by
            // the time this surfaces as a playback error. A cancelled read-ahead
            // arrives here too and means nothing — see [AudioCache.prefetchQueue].
            if (e !is InterruptedIOException) {
                TrackLog.w(
                    TAG,
                    "range $position-${position + length - 1} refused for " +
                        "${spec.uri.getQueryParameter("c")}: ${e.message}",
                )
                // This is the only place a refusal of the *real* fetch is seen.
                // Left here it is just a failed track; handed back, it is the
                // one piece of evidence that retiring the client rests on.
                report(spec, e)
            }
            throw e
        }
        chunkRemaining = length
        chunkOpen = true
    }

    /**
     * METH: one range of a [RangedStreams] file. A failed range is asked again on the next link
     * (a short wait between), so one slow or broken server never stops the song.
     */
    private fun openRangedChunk() {
        val length = minOf(rangeBytes, bytesRemaining)
        var last: Exception? = null
        repeat(maxOf(MAX_RANGE_TRIES, links.size)) { attempt ->
            val link = links[linkIndex]
            val spec = requireNotNull(baseSpec).buildUpon()
                .setUri(android.net.Uri.parse(link))
                .setPosition(position)
                .setLength(length)
                .build()
            val started = System.currentTimeMillis()
            try {
                upstream.open(spec)
                if (System.currentTimeMillis() - started > SLOW_RANGE_MS && links.size > 1) {
                    RangedStreams.penalise(link)
                } else {
                    RangedStreams.cleared(link)
                }
                chunkRemaining = length
                chunkOpen = true
                return
            } catch (e: java.io.IOException) {
                runCatching { upstream.close() }
                if (cancelled(e)) throw e
                // The file ends here: nothing to try again.
                if (e is HttpDataSource.InvalidResponseCodeException && e.responseCode == 416) throw e
                last = e
                RangedStreams.penalise(link)
                TrackLog.w(TAG, "range $position-${position + length - 1} failed on ${spec.uri.host} (try ${attempt + 1}): ${e.message}")
                linkIndex = (linkIndex + 1) % links.size
                try {
                    Thread.sleep(RETRY_WAIT_MS * (attempt + 1))
                } catch (_: InterruptedException) {
                    throw InterruptedIOException("range retry interrupted")
                }
            }
        }
        throw last ?: java.io.IOException("every link failed")
    }

    /**
     * Hands a refusal back to whoever minted the URL that was refused.
     *
     * [StreamResolver] sorts out whether the URL was one of its own — see
     * [StreamResolver.onPlaybackRefused]. Anything that isn't a refusal, or
     * isn't from a client it models, costs nothing here.
     */
    private fun report(spec: DataSpec, e: Exception) {
        if (e is HttpDataSource.InvalidResponseCodeException) {
            StreamResolver.onPlaybackRefused(spec.uri.toString(), e.responseCode)
        }
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        if (passthrough) return upstream.read(buffer, offset, length)
        if (bytesRemaining == 0L) return C.RESULT_END_OF_INPUT

        // A range that ends early is re-opened for the part that didn't
        // arrive, which is also how the step to the next range happens. The
        // attempt limit is what stops a server that has decided to send
        // nothing from spinning here forever.
        repeat(MAX_EMPTY_RANGES) {
            if (chunkRemaining == 0L) {
                closeChunk()
                openChunk()
            }
            val read = if (ranged) readRanged(buffer, offset, length)
            else upstream.read(buffer, offset, minOf(length.toLong(), chunkRemaining).toInt())
            if (read != C.RESULT_END_OF_INPUT) {
                position += read
                chunkRemaining -= read
                bytesRemaining -= read
                return read
            }
            chunkRemaining = 0L
        }
        return C.RESULT_END_OF_INPUT
    }

    /** METH: a read of a ranged file; a cut or stalled range opens again from where it broke. */
    private fun readRanged(buffer: ByteArray, offset: Int, length: Int): Int {
        var tries = 0
        while (true) {
            try {
                return upstream.read(buffer, offset, minOf(length.toLong(), chunkRemaining).toInt())
            } catch (e: java.io.IOException) {
                // A stalled read (socket time limit) is a cut too; a cancelled one is not.
                if (cancelled(e) || ++tries > MAX_READ_RETRIES) throw e
                TrackLog.w(TAG, "range read cut at $position (${e.message}); asking again")
            }
            RangedStreams.penalise(links[linkIndex])
            linkIndex = (linkIndex + 1) % links.size
            closeChunk()
            openRangedChunk()
        }
    }

    /** METH: the player cancelled this read (a skip, a seek): never asked again. */
    private fun cancelled(e: Throwable): Boolean {
        if (Thread.currentThread().isInterrupted) return true
        var t: Throwable? = e
        repeat(4) {
            if (t is InterruptedIOException && t !is java.net.SocketTimeoutException) return true
            t = t?.cause ?: return false
        }
        return false
    }

    private fun closeChunk() {
        if (chunkOpen) {
            chunkOpen = false
            if (ranged) runCatching { upstream.close() } else upstream.close()
        }
    }

    override fun getUri(): Uri? = upstream.uri ?: baseSpec?.uri

    override fun getResponseHeaders(): Map<String, List<String>> = upstream.responseHeaders

    override fun close() {
        closeChunk()
        baseSpec = null
        bytesRemaining = 0L
        chunkRemaining = 0L
    }

    private companion object {
        const val TAG = "BitChord"

        /** Enough to ride out a truncated range, not enough to hang on a dead one. */
        const val MAX_EMPTY_RANGES = 3

        /** METH: a ranged file's range: about one 10 s piece of a 160 kbit/s song, as players fetch it. */
        const val RANGED_CHUNK_BYTES = 256L * 1024
        const val MAX_RANGE_TRIES = 4
        const val MAX_READ_RETRIES = 3
        const val RETRY_WAIT_MS = 250L
        const val SLOW_RANGE_MS = 5_000L
    }

    /** Wraps [upstream]'s sources so everything opened through it is ranged. */
    class Factory(
        private val upstream: DataSource.Factory,
        private val chunkBytes: Long,
        /** METH: for [RangedStreams] files, with short time limits so a stall is retried soon. */
        private val rangedUpstream: DataSource.Factory? = null,
    ) : DataSource.Factory {
        override fun createDataSource(): DataSource =
            ChunkedDataSource(upstream.createDataSource(), chunkBytes, rangedUpstream?.createDataSource())
    }
}
