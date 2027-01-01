package com.meth.music.data

import com.meth.music.data.model.Song
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.asContextElement
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import kotlin.coroutines.CoroutineContext

/**
 * The app's own record of how each track came to be playing, as text to paste into a report.
 *
 * Kept in memory on the way past instead of reading `logcat`, which on Android 13+ shows a consent
 * dialog for all device logs.
 *
 * Only the paths that decide how a track plays are recorded (resolver, modules, sources, cache,
 * player). Each line is filed against its track ([about], [forTrack]), since most of a track's work
 * happens while another one plays.
 *
 * Call [d], [w] and [e] where `Log.d`/`w`/`e` would go; they forward to logcat too.
 */
/**
 * Copy Log is shared, pasted into issue reports and sent to maintainers.
 * Signed media URLs and auth headers must not travel with it.
 */
internal fun redactSensitive(message: String): String {
    var out = message
    for (pattern in REDACTIONS) out = pattern.replace(out, "$1<redacted>")
    return out
}

/**
 * Compiled once: every TrackLog line runs through these, playback included.
 * `lsig` is googlevideo's second signature; header values run to end of line.
 */
private val REDACTIONS = listOf(
    Regex(
        """(?i)([?&](?:access_token|token|sig|lsig|signature|api_?key|key|auth|proof|cookie|pot|session|secret|code|password)=)[^&\s]+""",
    ),
    Regex("""(?i)(authorization:\s*(?:bearer|token|basic)\s+)[^\s,]+"""),
    Regex("""(?i)(x-(?:bitchord|meth)-(?:token|proof):\s*)[^\s,]+"""),
    Regex("""(?i)((?:set-)?cookie:\s*)[^\r\n]+"""),
)

object TrackLog {
    /**
     * Where each line is echoed as it is logged — logcat on the phone's debug
     * builds, the desktop's own log. The held lines are recorded regardless.
     */
    @Volatile
    var echo: ((level: Char, tag: String, message: String, error: Throwable?) -> Unit)? = null

    /** The exported header's line on which sources may stand in for YouTube, where there is one. */
    @Volatile
    var sourcesLine: () -> String? = { null }

    /** The platform's own closing lines for an exported log's header — the build, the device. */
    @Volatile
    var headerLines: () -> List<String> = { emptyList() }


    // ── Writing ─────────────────────────────────────────────────────────────

    // logcat is only worth writing to in a debug build — nothing in prod ever
    // reads it (see the class doc), so a release build skips straight to
    // record(), which is what Copy Log actually depends on.

    fun d(tag: String, message: String, about: String? = working.get()) {
        val safe = redactSensitive(message)
        echo?.invoke('D', tag, safe, null)
        record('D', safe, about, tag)
    }

    fun i(tag: String, message: String, about: String? = working.get()) {
        val safe = redactSensitive(message)
        echo?.invoke('I', tag, safe, null)
        record('I', safe, about, tag)
    }

    fun w(tag: String, message: String, about: String? = working.get()) {
        val safe = redactSensitive(message)
        echo?.invoke('W', tag, safe, null)
        record('W', safe, about, tag)
    }

    fun w(tag: String, message: String, error: Throwable, about: String? = working.get()) {
        val safe = redactSensitive(message)
        echo?.invoke('W', tag, safe, error)
        record('W', withTrace(message, error), about, tag, error)
    }

    fun e(tag: String, message: String, about: String? = working.get()) {
        val safe = redactSensitive(message)
        echo?.invoke('E', tag, safe, null)
        record('E', safe, about, tag)
    }

    fun e(tag: String, message: String, error: Throwable, about: String? = working.get()) {
        val safe = redactSensitive(message)
        echo?.invoke('E', tag, safe, error)
        record('E', withTrace(message, error), about, tag, error)
    }

    /**
     * The line recorded for a message with an error: redacted as a whole,
     * trace included — exception messages are where full signed URLs land
     * (a data source's HTTP error carries the request URL).
     */
    internal fun withTrace(message: String, error: Throwable): String =
        redactSensitive("$message\n${error.stackTraceToString()}")

    // ── Whose line is it ────────────────────────────────────────────────────

    /** The track whose work this thread is doing, if it is doing any. */
    private val working = ThreadLocal<String?>()

    /**
     * A coroutine context that files everything logged inside it against [id].
     *
     *     scope.async(Dispatchers.IO + TrackLog.about(videoId)) { … }
     *
     * The alternative is passing an id down to every call that logs, and the
     * lines worth having are exactly the ones furthest from anyone who knows
     * which track they are for: a fetch inside a QuickJS export inside a module
     * search inside a source ladder. None of those layers has any other use for
     * a track id, and threading one through all of them to serve a debug button
     * would be a worse trade than the button is worth.
     *
     * Carried as a [kotlinx.coroutines.ThreadContextElement] rather than a bare
     * thread local because that work hops threads constantly —
     * `withContext(IO)` for a fetch, `Dispatchers.Default` for the JS engine —
     * and this follows it, including into every child coroutine.
     */
    fun about(id: String?): CoroutineContext = working.asContextElement(id)

    private class Line(
        val at: Long,
        val level: Char,
        val text: String,
        val track: String?,
        val tag: String,
        val failureType: String?,
    )

    private val lines = ArrayDeque<Line>()

    /** Total characters held, so the buffer is bounded by size rather than by count. */
    private var held = 0

    /**
     * Bounded by bytes rather than by line count: one `callExport result` line
     * carrying a search response is worth several hundred ordinary lines, and a
     * limit that counts them the same either wastes memory or throws away the
     * history that matters.
     */
    private fun record(level: Char, message: String, about: String?, tag: String, error: Throwable? = null) {
        val text = if (message.length > MAX_LINE_CHARS) {
            message.take(MAX_LINE_CHARS) + "…(${message.length - MAX_LINE_CHARS} more)"
        } else {
            message
        }
        synchronized(lines) {
            lines.addLast(Line(System.currentTimeMillis(), level, text, about, tag, error?.javaClass?.simpleName))
            held += text.length
            while (held > MAX_HELD_CHARS && lines.isNotEmpty()) {
                held -= lines.removeFirst().text.length
            }
        }
    }

    // ── Reading ─────────────────────────────────────────────────────────────

    private val PLAYBACK_ERROR = Regex("""\bERROR_CODE_[A-Z0-9_]{2,64}\b""")

    /** Recent warning/error categories and exception types, without messages or media identifiers. */
    fun diagnosticEvents(): List<String> {
        val now = System.currentTimeMillis()
        val snapshot = synchronized(lines) { lines.toList() }
        return snapshot.filter { (it.level == 'W' || it.level == 'E') && now - it.at in 0..PREVIOUS_MAX_MS }
            .takeLast(80)
            .map { line ->
                val component = when {
                    line.tag.contains("spotify", ignoreCase = true) -> "Music extension"
                    line.tag.contains("crossfade", ignoreCase = true) ||
                        line.tag.contains("automix", ignoreCase = true) -> "AutoMix"
                    line.tag.contains("resolve", ignoreCase = true) ||
                        line.tag.contains("stream", ignoreCase = true) -> "Source resolver"
                    else -> "App/playback"
                }
                listOfNotNull(
                    "${(now - line.at) / 1000}s ago",
                    line.level.toString(),
                    component,
                    line.failureType,
                    PLAYBACK_ERROR.find(line.text)?.value,
                ).joinToString(" | ")
            }
    }

    /**
     * Wall-clock times at which each track became the current one.
     *
     * Only a floor for tracks with no lines of their own, now that lines say
     * which track they are about: a track served whole from the disk cache is
     * resolved by nobody and would otherwise have no start at all.
     */
    private val startedAt = ConcurrentHashMap<String, Long>()

    /**
     * Every line still held, for the full diagnostic export: the support file
     * wants the whole story, not only the warnings and the track being played.
     * Redacted at record time like every other line, so nothing secret travels.
     */
    fun allLines(limit: Int = 4_000): List<String> {
        val snapshot = synchronized(lines) { lines.toList() }
        return snapshot.takeLast(limit).map { line ->
            val stamp = CLOCK.format(Date(line.at))
            val track = line.track?.let { " [$it]" } ?: ""
            "$stamp ${line.level} ${line.tag}: ${line.text}$track"
        }
    }

    private const val PREVIOUS_MAX_MS = 10 * 60_000L
    private const val RECENT_ALL_MS = 3 * 60_000L

    fun onTrackStarted(videoId: String) {
        if (startedAt.size >= MAX_REMEMBERED) startedAt.clear()
        startedAt[videoId] = System.currentTimeMillis()
    }

    /**
     * The log for [song]: the lines about that track, plus the ones about
     * nothing in particular, from where its own story starts.
     *
     * Both halves of that are the fix for the same bug, and a plain time window
     * gets both of them wrong:
     *
     *  - **Where it starts.** A track is resolved while the track *before* it
     *    is still playing — that is what read-ahead is — so the resolve that
     *    decides its source, its bitrate and whether it plays at all sits
     *    minutes earlier than the moment the queue reached it. No window
     *    measured back from the selection reaches that.
     *  - **What is in it.** The first seconds of every track are spent
     *    resolving the next one, so a window running from the selection to now
     *    is largely the *following* song's story: its ladder, its client walk,
     *    its read-ahead. That is what a paste taken a few seconds into a track
     *    was almost entirely made of.
     *
     * Falling back to everything held is still the right way to be wrong for a
     * track nothing was ever filed against — one served whole from the disk
     * cache, or the track a cold start resumes on.
     */
    suspend fun forTrack(song: Song, stats: NerdStats.Snapshot?): String = withContext(Dispatchers.Default) {
        val held = synchronized(lines) { lines.toList() }
        val from = listOfNotNull(
            held.firstOrNull { it.track == song.videoId }?.at,
            startedAt[song.videoId]?.minus(LEAD_IN_MS),
        ).minOrNull()
        val since = held.filter { from == null || it.at >= from }
        val window = since.filter { it.track == null || it.track == song.videoId }
        header(song, stats, from, window.size, since.size - window.size) + "\n" +
            window.joinToString("\n") { "${CLOCK.format(Date(it.at))} ${it.level} ${it.text}" } +
            "\n" + previousTrack(song.videoId, held) + recentOthers(window, held)
    }

    /**
     * METH: every other line from the last few minutes, whichever song it is about. A song that
     * skipped itself (an upgrade that went wrong, say) files its story under ids the copied song
     * doesn't know; this way nothing from that stretch is left out.
     */
    private fun recentOthers(shown: List<Line>, held: List<Line>): String {
        val since = System.currentTimeMillis() - RECENT_ALL_MS
        val already = shown.toHashSet()
        val rest = held.filter { it.at >= since && it !in already }
        if (rest.isEmpty()) return ""
        return "\n--- everything else in the last ${RECENT_ALL_MS / 60_000} minutes ---\n" +
            rest.joinToString("\n") { line ->
                "${CLOCK.format(Date(line.at))} ${line.level} ${line.text}" + (line.track?.let { " [$it]" } ?: "")
            } + "\n"
    }

    /**
     * METH: the lines about the song started just before [videoId]. A song that failed and was
     * skipped can't be opened to copy its own log; the one after it can, and brings it along.
     */
    private fun previousTrack(videoId: String, held: List<Line>): String {
        val mine = startedAt[videoId] ?: return ""
        val before = startedAt.entries.filter { it.key != videoId && it.value <= mine }.maxByOrNull { it.value } ?: return ""
        if (mine - before.value > PREVIOUS_MAX_MS) return ""
        val lines = held.filter { it.track == before.key && it.at >= before.value - LEAD_IN_MS }
        if (lines.isEmpty()) return ""
        return "\n--- the song before (id=${before.key}) ---\n" +
            lines.joinToString("\n") { "${CLOCK.format(Date(it.at))} ${it.level} ${it.text}" } + "\n"
    }

    // ── The part that isn't the log ─────────────────────────────────────────

    /**
     * What the lines alone can't say: which build produced them, on what, and
     * what the player believed it was playing when the log was taken.
     *
     * @param elsewhere how many lines in the same stretch belonged to another
     *   track and were left out. Stated rather than silently dropped: it is the
     *   difference between "nothing happened" and "nothing happened *to this
     *   track*", and the two send a reader looking in opposite places.
     */
    private fun header(
        song: Song,
        stats: NerdStats.Snapshot?,
        from: Long?,
        count: Int,
        elsewhere: Int,
    ) = buildString {
        appendLine("METH log —${song.title} — ${song.artist}")
        appendLine("id=${song.videoId} duration=${song.durationText ?: "?"} album=${song.albumName ?: "?"}")
        appendLine("playing: ${stats.describe()}")
        sourcesLine()?.let(::appendLine)
        appendLine(
            "window: ${from?.let { CLOCK.format(Date(it)) } ?: "everything held"} → " +
                "${CLOCK.format(Date())} ($count lines" +
                (if (elsewhere > 0) ", $elsewhere for other tracks left out)" else ")"),
        )
        headerLines().forEach(::appendLine)
    }

    private fun NerdStats.Snapshot?.describe(): String {
        if (this == null) return "nothing reported"
        val measured = listOfNotNull(
            mimeType,
            bitDepth?.let { "$it-bit" },
            bitrateKbps?.let { "$it kbps" },
            sampleRateHz?.let { "$it Hz" },
            channels?.let { "${it}ch" },
        ).joinToString(" · ").ifEmpty { "nothing reported" }
        val promised = claimed?.summary?.let { " (source said: $it)" }.orEmpty()
        val tier = when {
            isHiRes -> " [Hi-Res Lossless]"
            isLossless -> " [Lossless]"
            isHiQuality -> " [Hi-Quality]"
            else -> ""
        }
        return measured + promised + tier
    }

    private val CLOCK = SimpleDateFormat("HH:mm:ss.SSS", Locale.US)

    /**
     * How far back of a track's selection to reach when nothing was ever filed
     * against it — see [startedAt].
     *
     * Only a fallback now. It used to be the whole of the window, on the
     * reasoning that the resolve runs a moment before the player reports the
     * item as current; what it actually reaches back into is the *previous*
     * track's playback, and what the track being asked about spent it doing is
     * usually nothing.
     */
    private const val LEAD_IN_MS = 20_000L

    /** Roughly the last few tracks' worth, and small enough to hold without thinking about it. */
    private const val MAX_HELD_CHARS = 512_000

    /** Enough for a stack trace or a search response's opening; not a whole catalogue page. */
    private const val MAX_LINE_CHARS = 2_000

    private const val MAX_REMEMBERED = 32
}
