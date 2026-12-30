package com.meth.music.data.sources

import android.net.Uri
import android.util.Log
import com.meth.music.data.TrackLog
import com.meth.music.data.model.Song
import com.meth.music.data.settings.AppSettings
import com.meth.music.data.settings.AudioQuality
import com.meth.music.data.settings.DownloadQuality
import com.meth.music.playback.StreamContainer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.selects.select
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Turns a queued track into an openable stream, using whichever source can
 * best serve it.
 *
 * Two things happen here that don't happen in any single [MusicSource]:
 *
 *  1. **The quality question is answered once**, from the connection in hand
 *     and the user's ceiling for it — see [requestForNow], or
 *     [requestForDownload] for the one caller whose answer becomes a file
 *     rather than a stream. Sources are told what to serve; they don't each
 *     re-derive it.
 *
 *  2. **The order is applied.** A track is pinned to the source that produced
 *     it, but a pin is a starting point, not a cage: with lossless on, a
 *     higher-priority source that can serve the same recording bit-exact gets
 *     asked first, and a source that fails gets stepped over rather than
 *     failing the track.
 *
 * Whether another source *has* the same recording is [TrackMatcher]'s question,
 * not this one's. Everything here does with a candidate list is ask that, and
 * everything a source is asked for comes from the same place — so the library,
 * a playlist, radio, search and the home feed all substitute on identical
 * terms, whichever of them a track was queued from.
 */
object SourceResolver {

    private const val TAG = "METH"

    /**
     * What to ask a source for, right now, from the connection's ceiling alone
     * — see [AppSettings.effectiveAudioQuality].
     *
     * This only decides the *tier* a source is asked for. Which sources get
     * asked at all is [SourceRegistry.activeForPlayback]'s question, answered
     * off the same ceiling: below Lossless the addons are never reached, so a
     * [StreamRequest.Best] here never lands on one.
     */
    fun requestForNow(): StreamRequest {
        val ceiling = AppSettings.effectiveAudioQuality
        // Always the best the sources can do, bounded only by the connection's
        // own ceiling. There used to be a "Prefer lossless" switch in front of
        // this and it earned its removal: every source already degrades on its
        // own terms — a module hands back its best rendition,
        // YouTube its Opus — so switching it off asked the module
        // for a *worse* file than it was holding (`StreamRequest.Best` maps to
        // the module's `HIGH` tier) while changing nothing about the two lossy
        // sources. It was a switch whose only real effect was to downgrade the
        // one source that could do better.
        return when {
            ceiling == AudioQuality.LOSSLESS -> StreamRequest.Lossless
            ceiling.maxKbps == Int.MAX_VALUE -> StreamRequest.Best
            else -> StreamRequest.Capped(ceiling.maxKbps)
        }
    }

    /**
     * What to ask a source for on behalf of a file being kept.
     *
     * Reads [AppSettings.downloadQuality] and nothing else — not the ceilings,
     * not the lossless switch. Both of those are about what a *stream* costs on
     * the connection in hand, and this is the one request whose answer outlives
     * the connection: it becomes a file.
     *
     * That independence is the point. The ceilings used to decide this by
     * proxy, so downloading on capped mobile data returned a transcode from
     * YouTube even for someone whose own FLAC server was ranked above it — a
     * setting about data spend silently deciding what a permanent file was made
     * of. Data spend on a download is now [AppSettings.wifiOnlyDownloads]'
     * question, asked once at the point of queueing rather than mixed into
     * this one.
     *
     * @param quality defaults to the setting as it stands, which is what a
     *   caller with no download in flight wants. A caller that is already
     *   fetching one passes the value it started with — a lossless search can
     *   run for twenty seconds (`Downloads.SOURCE_LOOKUP_MS`), which is long
     *   enough for someone to open Settings and change the answer underneath a
     *   file that is half written.
     */
    fun requestForDownload(
        quality: DownloadQuality = AppSettings.downloadQuality.value,
    ): StreamRequest = when {
        quality.keepsLossless -> StreamRequest.Lossless
        quality.maxKbps == Int.MAX_VALUE -> StreamRequest.Best
        else -> StreamRequest.Capped(quality.maxKbps)
    }

    /**
     * @param uri a `bitchord://source?...` URI as built by [SourceRegistry.trackUri].
     * @return the stream, or null when nothing enabled could serve the track.
     */
    suspend fun resolve(uri: Uri): SourceStream? {
        val configId = uri.getQueryParameter("s") ?: return null
        val trackId = uri.getQueryParameter("t") ?: return null
        return resolve(
            configId = configId,
            trackId = trackId,
            target = targetIn(uri),
            pickedMix = uri.getQueryParameter(MIX_PARAM),
        )
    }

    /**
     * `&mix=` on an addon row's playback URI: which mix the row itself was,
     * [MIX_ATMOS] or [MIX_STEREO] as its search answer tagged it, or [MIX_ANY]
     * when it said neither.
     *
     * Present on every addon row and nothing else. Those reach the queue one
     * way — picked by hand from the Addons search, then replayed from history
     * or a playlist — and the marker makes that play strict: the row the
     * listener chose, never its Atmos sibling, another source's better copy,
     * or YouTube's Opus. That last covers Automix too, which would otherwise
     * fetch a YouTube match just to measure the track — see
     * [isPickedAddonRow]. Absent, nothing changes.
     */
    const val MIX_PARAM = "mix"
    const val MIX_STEREO = "stereo"
    const val MIX_ATMOS = "atmos"
    const val MIX_ANY = "any"

    /** Whether [uri] is an addon row played as itself — see [MIX_PARAM]. */
    fun isPickedAddonRow(uri: Uri): Boolean =
        uri.authority == "source" && uri.getQueryParameter(MIX_PARAM) != null

    /** The [MIX_PARAM] value for an addon row whose search answer tagged it [sourceQuality]. */
    fun mixOf(sourceQuality: String?): String = when (sourceQuality) {
        null -> MIX_ANY
        ModuleSource.DOLBY -> MIX_ATMOS
        else -> MIX_STEREO
    }

    /**
     * The stream for downloading a source row as itself — a track picked from
     * the Addons search, or one queued from such a pick — or null when its
     * source can't serve it now.
     *
     * [forDownload] matches a recording by title across every source, which is
     * the right question for a YouTube track and the wrong one for a row the
     * listener chose from a particular addon: it could come back as another source's
     * copy, or as the Atmos mix of a stereo pick. Same rules as [resolve]'s
     * pinned play, minus a source whose manifest forbids downloads.
     */
    suspend fun forDownloadOfRow(
        configId: String,
        trackId: String,
        sourceQuality: String?,
        request: StreamRequest = requestForDownload(),
    ): SourceStream? {
        val source = SourceRegistry.activeForDownload().firstOrNull { it.configId == configId } ?: return null
        return attempt(source) {
            if (source is AddonSource) {
                source.stream(trackId, request, stereoOnly = mixOf(sourceQuality) == MIX_STEREO)
            } else {
                source.stream(trackId, request)
            }
        }?.copy(sourceConfigId = source.configId)
    }

    /**
     * The recording a playback URI describes, for matching it elsewhere.
     *
     * Title, artist and runtime ride in the URI because they are what a
     * cross-source match is made on, and the resolver runs on ExoPlayer's
     * loader thread with nothing but a DataSpec in hand — see
     * [toMediaItem][com.meth.music.playback.toMediaItem].
     */
    fun targetIn(uri: Uri) = TrackMatcher.Target(
        title = uri.getQueryParameter("n").orEmpty(),
        artist = uri.getQueryParameter("a").orEmpty(),
        durationSec = uri.getQueryParameter("d")?.toIntOrNull(),
        album = uri.getQueryParameter("l"),
        isExplicit = uri.getQueryParameter("e")?.let { it == "1" },
        isVideo = uri.getQueryParameter("m") == "1",
    )

    /**
     * @param target is what a cross-source match is made on. Without it the
     *   only possible behaviour is "the pinned source or nothing", which is
     *   still a correct outcome — just a worse one.
     */
    suspend fun resolve(
        configId: String,
        trackId: String,
        target: TrackMatcher.Target,
        pickedMix: String? = null,
    ): SourceStream? {
        val request = requestForNow()
        val active = SourceRegistry.activeForPlayback()
        // A pin identifies where the row originally came from; it does not
        // override the source switch. Looking the instance up directly used to
        // reopen disabled addon tracks already sitting in the queue.
        // Resolve the pin only from the enabled list so Off means off for both
        // newly matched tracks and source-backed rows queued earlier.
        val pinned = active.firstOrNull { it.configId == configId }

        // The upgrade path: with lossless asked for and the pinned source
        // unable to serve it, anything ranked above it that can is worth
        // asking first. This is the whole reason the list is ordered — it is
        // what makes "my own FLAC of this, if I have one, else stream it"
        // expressible.
        // A row picked by hand is not up for substitution — see [MIX_PARAM].
        val picked = pickedMix != null && pinned is AddonSource
        // METH: a Spotify song plays Spotify's audio at once; no lossless search on other sources first.
        val spotifyOwn = pinned?.kind == SourceKind.EXTENSION
        if (!picked && !spotifyOwn && request is StreamRequest.Lossless && pinned?.kind?.canServeLossless != true) {
            for (source in rankedAbove(configId, active)) {
                if (!source.kind.canServeLossless) continue
                val upgraded = matchAndStream(source, target, request) ?: continue
                // Only a genuinely lossless answer is an upgrade. A source that
                // *can* serve lossless but settled for a transcode of this
                // particular track has not beaten the pinned source at anything
                // — and returning its settle-for here jumped ahead of the
                // track's own source, which is the one the user picked and may
                // well hold something better. It falls through to the pinned
                // source instead, and to [bestAcross] below if that fails.
                if (upgraded.format.isLossless != true) continue
                TrackLog.d(TAG, "lossless upgrade: '${target.title}' served by ${source.displayName}")
                return upgraded
            }
        }

        if (pinned != null) {
            attempt(pinned) {
                if (picked) {
                    (pinned as AddonSource).stream(trackId, request, stereoOnly = pickedMix == MIX_STEREO)
                } else {
                    pinned.stream(trackId, request)
                }
            }
                ?.let { return it.copy(sourceConfigId = pinned.configId) }
            // METH: a Spotify source row is answered only by Spotify. Do not search addons
            // underneath it or let playback recovery turn it into a YouTube copy.
            if (spotifyOwn) return null
        }

        // Last resort. A track whose own source is down is still a track the
        // user asked for, and another source having it is not unlikely — this
        // is the difference between a dead server skipping the queue forward
        // and a dead server being invisible.
        //
        // Not YouTube here: it is a different container/rendition and must
        // never be written into the pinned source's cache entry. A failed
        // source falls through to playback recovery, which swaps the item to
        // an explicit direct-YouTube URI with its own cache key.
        if (pinned?.kind == SourceKind.EXTENSION) return null
        val fallbacks = active.filterNot {
            it.configId == configId || it.kind == SourceKind.YOUTUBE
        }
        val (fallbackSource, stream) = bestAcross(fallbacks, target, request) ?: return null
        TrackLog.d(TAG, "fallback: '${target.title}' served by ${fallbackSource.displayName}")
        return stream
    }

    /**
     * The stream for a YouTube track from a source the user ranked above
     * YouTube, or null when none of them has the recording.
     *
     * A YouTube track keeps its bare video id rather than a
     * [SourceRegistry.trackKey] — see [YouTubeSource] for why — so it reaches
     * playback as `bitchord://watch?v=…` and never passes through [resolve].
     * Without this, ordering a source above YouTube did nothing for anything
     * *queued* from YouTube: the library, a playlist, radio, the home feed —
     * which is very nearly everything. The list said "prefer my server" and
     * only search results honoured it.
     *
     * The match is the same strict one [resolve] uses, for the same reason:
     * this substitutes something else for the track the user picked, and a
     * loose match plays the wrong song under the right title.
     *
     * Every ranked source is asked at once and the first playable answer is
     * taken — see [bestAcross]. This is the latency-critical half of the pair:
     * it is racing YouTube's own walk, and a stream that arrives after that race
     * is lost cannot start a track. The unhurried half is [upgradeFor], which
     * runs with sound already playing and is where a slow source's better answer
     * gets its hearing.
     */
    suspend fun substituteForYouTube(target: TrackMatcher.Target): SourceStream? {
        // Video rows always use YouTube's own stream unless the listener
        // explicitly converts the current item in the player. A module match
        // is another recording and can be a wrong song altogether.
        if (target.title.isBlank() || target.isVideo) return null
        val active = SourceRegistry.activeForPlayback()
        val youtube = active.firstOrNull { it.kind == SourceKind.YOUTUBE } ?: return null
        val request = requestForNow()
        // METH: ranked above YouTube, Spotify's audio competes for the song like any other
        // source. Its search only runs when it is asked for on purpose — a hand pick or this
        // rank — so every instance here is the picking one.
        val candidates = rankedAbove(youtube.configId, active)
            .map { if (it is ExtensionSource) it.picked() else it }
        val (source, stream) = bestAcross(
            candidates,
            target,
            request,
            rankGraceMs = AppSettings.sourcePriorityGraceMs.value.toLong(),
        )
            ?: return null
        // Says what was found, not what the caller will do with it. This
        // line used to read "substituted" unconditionally, including for
        // streams the caller went on to refuse — which made a log of a
        // track that played on YouTube look like a track that hadn't.
        TrackLog.d(
            TAG,
            "substituted: '${target.title}' served by ${source.displayName} over YouTube" +
                " at ${stream.format.summary}" + if (stream.belowRequest) " (below request)" else "",
        )
        return stream
    }

    /**
     * The addons Direct Source Stream plays from: enabled, inside the
     * connection's ceiling, and ranked above YouTube — in rank order.
     *
     * Ranked above, not merely enabled, because that is what keys a YouTube
     * id's cache entry apart from YouTube's own Opus (`#alt` — see
     * [canSubstituteForYouTube]). An addon below YouTube writing into the
     * plain entry is the mixed-file corruption [StreamChoice][com.meth.music.playback.StreamChoice]
     * exists to prevent.
     */
    fun directAddons(): List<MusicSource> {
        val active = SourceRegistry.activeForPlayback()
        val youtube = active.firstOrNull { it.kind == SourceKind.YOUTUBE } ?: return emptyList()
        // METH: Monochrome too, so its FLAC plays from the first note instead of cutting in
        // mid-song. It answers in well under a second, and stands aside for a while when it doesn't.
        return rankedAbove(youtube.configId, active).filter { it.kind == SourceKind.ADDON || it.kind == SourceKind.MONOCHROME }
    }

    /**
     * The addon copy of a YouTube-queued track, for Direct Source Stream, or null when no addon has it.
     * Like [substituteForYouTube] without the race: only addons are asked and the caller waits.
     *
     * This path plays from the first note with no audition behind it, so it must check up front what
     * [upgradeFor] checks: runtime within the "Track length tolerance" setting, a shared artist and a
     * file that decodes to that runtime. Without this it played different songs and 30-second previews.
     *
     * @param lengthOf YouTube's runtime, asked only when the row carried none. Runs beside the addon
     *   search and is awaited before filtering. Null means match on title and artist alone.
     */
    /**
     * METH: [target]'s copy on the one source the listener picked in "Play from". Held to the
     * same checks as [directStream] (length, shared artist, the file's own length), since the
     * swap after it is heard.
     */
    suspend fun streamFrom(configId: String, target: TrackMatcher.Target): SourceStream? {
        if (target.title.isBlank() || target.isVideo) return null
        // METH: a source picked by hand in Play from is always asked, whatever the quality
        // ceiling: the ceiling decides the automatic walk, never a listener's own pick.
        val found = SourceRegistry.active().firstOrNull { it.configId == configId } ?: return null
        // METH: the extension's audio is searched only when the listener picked it.
        // METH: each search is made once and reused by the looser looks below.
        val source = MemoSearch((found as? ExtensionSource)?.picked() ?: found)
        // 1. The same recording: same length, same artist, the file checked.
        matchAndStream(
            source = source,
            target = target,
            request = requestForNow(),
            strictLength = target.durationSec != null,
            requireSharedArtist = target.artist.isNotBlank(),
            driftSec = upgradeSlackSec(),
            checkFileLength = true,
            checkDead = true,
        )?.let { return it }
        // METH: the listener picked this source by hand, so a copy a little longer or shorter
        // (another master, a longer fade) is still theirs to hear.
        // 2. Same artist, length within PICKED_DRIFT_SEC.
        if (target.durationSec != null) {
            TrackLog.d(TAG, "${source.displayName}: no exact copy of '${target.title}'; trying ±${PICKED_DRIFT_SEC}s")
            matchAndStream(
                source = source,
                target = target,
                request = requestForNow(),
                strictLength = true,
                requireSharedArtist = target.artist.isNotBlank(),
                driftSec = maxOf(upgradeSlackSec(), PICKED_DRIFT_SEC),
                checkFileLength = false,
                checkDead = true,
            )?.let { return it }
        }
        // 3. The matcher's own judgement alone: same title and version, artist or length agreeing
        // (rows with no length, or the artist in another script, were refused by the looks above).
        TrackLog.d(TAG, "${source.displayName}: trying '${target.title}' by title and version")
        return matchAndStream(
            source = source,
            target = target,
            request = requestForNow(),
            strictLength = false,
            requireSharedArtist = false,
            checkFileLength = false,
            checkDead = true,
        )
    }

    /** METH: [inner] with each search answered once; the hand-picked looks ask the same queries. */
    private class MemoSearch(private val inner: MusicSource) : MusicSource by inner {
        private val answers = java.util.concurrent.ConcurrentHashMap<String, List<Song>>()
        override suspend fun search(
            query: String,
            limit: Int,
            waitForAll: Boolean,
            request: StreamRequest?,
            target: TrackMatcher.Target?,
        ): List<Song> {
            answers[query]?.let { return it }
            return inner.search(query, limit, waitForAll, request, target).also { answers[query] = it }
        }
    }

    /** METH: how far a hand-picked source's copy may differ in length on the second look. */
    private const val PICKED_DRIFT_SEC = 12

    suspend fun directStream(
        target: TrackMatcher.Target,
        lengthOf: (suspend () -> Int?)? = null,
    ): SourceStream? = coroutineScope {
        if (target.title.isBlank() || target.isVideo) return@coroutineScope null
        val addons = directAddons()
        if (addons.isEmpty()) return@coroutineScope null
        // Never allowed to fail: a child of this scope that throws takes the
        // addon search down with it, and a missing runtime is not worth that.
        val length = lengthOf?.takeIf { target.durationSec == null }?.let { fetch ->
            async {
                try {
                    fetch()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    null
                }
            }
        }
        val found = try {
            bestAcross(
                addons,
                target,
                requestForNow(),
                // Strict whenever a runtime is known, by the time the rows are
                // filtered — see [matchAndStream]'s `lengthLater`.
                strictLength = true,
                requireSharedArtist = target.artist.isNotBlank(),
                driftSec = upgradeSlackSec(),
                lengthLater = length?.let { pending -> { pending.await() } },
                checkFileLength = true,
                rankGraceMs = AppSettings.sourcePriorityGraceMs.value.toLong(),
            )
        } finally {
            length?.cancel()
        }
        val (source, stream) = found ?: return@coroutineScope null
        TrackLog.d(
            TAG,
            "direct: '${target.title}' from ${source.displayName} at ${stream.format.summary}" +
                if (stream.belowRequest) " (below request)" else "",
        )
        stream
    }

    /**
     * The reliable last rung for a source-backed queue item whose chosen stream
     * failed in the player.
     *
     * Unlike [resolve], this asks only YouTube. The failed addon source
     * must not get another chance to return the identical URL, and unlike
     * [substituteForYouTube] this starts with metadata rather than an existing
     * YouTube video id, so it first finds the matching YouTube Music row.
     */
    suspend fun youtubeFallback(target: TrackMatcher.Target): SourceStream? {
        if (target.title.isBlank() || target.isVideo) return null
        val youtube = SourceRegistry.activeForPlayback()
            .firstOrNull { it.kind == SourceKind.YOUTUBE }
            ?: return null
        return matchAndStream(
            source = youtube,
            target = target,
            request = StreamRequest.Best,
            strictLength = target.durationSec != null,
            requireSharedArtist = true,
        )?.also {
            TrackLog.d(TAG, "YouTube fallback matched '${target.title}' after its higher-quality source failed")
        }
    }

    /**
     * The copy of [target] held by a source quick enough to ask *before* the track plays
     * ([SourceKind.worthPrefetching]), or null.
     *
     * The caller must record a returned stream with
     * [StreamChoice][com.meth.music.playback.StreamChoice] before caching a byte of it. Otherwise
     * playback re-runs the race, may pick another source and writes a second file into the same cache
     * entry, corrupting it.
     *
     * Null needs no handling: nothing was pinned, so playback resolves as usual.
     */
    suspend fun prefetchSubstitute(target: TrackMatcher.Target): SourceStream? {
        if (target.title.isBlank() || target.isVideo) return null
        val quick = prefetchableAboveYouTube(SourceRegistry.activeForPlayback())
        if (quick.isEmpty()) return null
        val (source, stream) = bestAcross(quick, target, requestForNow()) ?: return null
        TrackLog.d(
            TAG,
            "warmed: '${target.title}' from ${source.displayName} at ${stream.format.summary}",
        )
        return stream
    }

    /**
     * A stream that genuinely satisfies the request, for a track already playing on one that does not,
     * or null.
     *
     * Unlike [substituteForYouTube], sound is already coming out, so every module is waited for
     * (`waitForAll`), every source is asked, and a lossy result counts when [worthSwapping] says it is
     * audibly better. Like it, the first answer clearing that bar wins. A slow lossless source can
     * therefore lose to a fast 320kbps one for the rest of the track, which is accepted.
     *
     * [target] must carry the runtime of the track actually playing: length is the check a title cannot
     * fake, and audio is only swapped for the same recording.
     *
     * @param playing what is being heard now; null means unknown, which nothing lossy clears.
     * @param servedBy the [MusicSource.configId] already serving the track. It is not asked again, since
     *   it could only return the same stream.
     */
    suspend fun upgradeFor(
        target: TrackMatcher.Target,
        playing: StreamFormat? = null,
        servedBy: String? = null,
    ): SourceStream? {
        if (target.title.isBlank() || target.durationSec == null || target.isVideo) return null
        val request = requestForNow()
        val active = SourceRegistry.activeForPlayback()
        val youtube = active.firstOrNull { it.kind == SourceKind.YOUTUBE } ?: return null
        // Every source is asked, at once, whether or not it can serve lossless: the question is whether
        // anything beats what is already playing ([worthSwapping]), and a 320kbps source clears that over
        // YouTube's 160kbps Opus. Asked in rank order, one slow module delayed the swap by 13 seconds.
        val (source, chosen) = bestAcross(
            rankedAbove(youtube.configId, active).filterNot { it.configId == servedBy },
            target,
            request,
            waitForAll = true,
            strictLength = true,
            requireSharedArtist = true,
            driftSec = upgradeSlackSec(),
        ) { candidate, stream ->
            worthSwapping(stream.format, playing).also { worth ->
                // Named rather than skipped silently. This is the one refusal
                // in the upgrade path that discards a stream already found,
                // matched and length-checked, and a silent skip reads in the log
                // exactly like a source having nothing — which is how a null
                // [playing] came to quietly turn the whole cached-track path
                // lossless-only for a while without leaving a trace.
                if (!worth) {
                    TrackLog.d(
                        TAG,
                        "${candidate.displayName}'s ${stream.format.summary} isn't worth swapping " +
                            "'${target.title}' off ${playing?.summary ?: "an unmeasured stream"}",
                    )
                }
            }
        } ?: return null
        TrackLog.d(TAG, "upgrade found: '${target.title}' at ${chosen.format.summary} from ${source.displayName}")
        return chosen
    }

    /**
     * The copy of a track about to be downloaded that is worth keeping over YouTube's, or null. The only
     * search here whose result becomes a file
     * ([resolveForDownload][com.meth.music.data.innertube.StreamResolver.resolveForDownload] is the
     * YouTube path).
     *
     * Order, with the first two started together so a fast source is not stuck behind a module inside
     * `Downloads.SOURCE_LOOKUP_MS`:
     *  1. Lossless rung only: the first genuinely lossless file, in rank order, wins outright.
     *  2. Otherwise the best copy any source holds ([isBetter]). On the High rung every source is in
     *     this race, asked for [StreamRequest.Best]; a bit-exact answer loses to any lossy copy that
     *     clears the floor, but still beats YouTube when none does.
     *  3. YouTube, by returning null.
     *
     * A lossy candidate is kept only if it beats [YOUTUBE_BEST_AAC_KBPS] and states its bitrate:
     * otherwise it trades a reliable fetch for another lossy copy, and a download has to name the file
     * before the first byte lands. Stricter than [streamBest]'s [statesNothingLossy] on purpose.
     *
     * Only the LOSSLESS and HIGH download qualities get here. STANDARD is a 128kbps ceiling that only
     * YouTube's ladder can honour. The connection's ceiling does not decide this;
     * [AppSettings.wifiOnlyDownloads] handles data plans before any byte is fetched.
     *
     * @param target taken from the row being downloaded. A null runtime only skips the length check.
     * @param request pinned by the caller for one file, see [requestForDownload].
     * @param keep asked of every candidate before it may win, so a rejected winner does not skip a
     *   usable runner-up. May return the stream better described (`Downloads.keepable`).
     * @param budgetMs decide on whatever has answered by then, instead of losing every answer to an
     *   outer timeout.
     */
    suspend fun forDownload(
        target: TrackMatcher.Target,
        request: StreamRequest = requestForDownload(),
        keep: suspend (SourceStream) -> SourceStream? = { it },
        budgetMs: Long? = null,
    ): SourceStream? = coroutineScope {
        val until = budgetMs?.let { System.nanoTime() + it * 1_000_000 }
        if (target.title.isBlank()) return@coroutineScope null
        val wantsLossless = when (request) {
            is StreamRequest.Lossless -> true
            is StreamRequest.Best -> false
            // Standard, and the one rung the sources are no use for: it is a
            // ceiling of 128kbps chosen to fit more on the device, and a source
            // has no way to be asked for *that* rung rather than for the best it
            // has. JioSaavn's 320 is not a better answer to it, it is the wrong
            // answer to it. YouTube's ladder is the only one that can be capped.
            is StreamRequest.Capped -> return@coroutineScope null
        }
        // [SourceRegistry.active] rather than the playback list: a download is
        // not budgeted by the connection's streaming ceiling. What it keeps is
        // [DownloadQuality]'s answer and what it may spend is
        // [AppSettings.wifiOnlyDownloads]'s, and a mobile-data rung of Medium
        // has no business deciding that a file saved over Wi-Fi later is a
        // YouTube one. Minus any addon whose manifest says `allowDownloads: 0`:
        // that one plays, but the file comes from whoever is next in line.
        val active = SourceRegistry.activeForDownload()
        // YouTube can be switched off, and a download still goes to it when
        // nothing here answers — the download path never consults this list. So
        // an absent YouTube means everything enabled outranks it, which is
        // already what [rankedAbove] says about a config that isn't in the list.
        val youtubeId = active.firstOrNull { it.kind == SourceKind.YOUTUBE }?.configId
        val ranked = rankedAbove(youtubeId.orEmpty(), active)
        val strictLength = target.durationSec != null

        // Who is in the bit-exact walk, and who is left to the race below it.
        //
        // On the High rung nobody is: there is no lossless answer to look for,
        // so every ranked source goes into the race and competes on rendition
        // alone. That is what puts JioSaavn's 320 in front of YouTube's AAC for
        // a setting whose own description is "best AAC on offer".
        val bitExact = if (wantsLossless) ranked.filter { it.kind.canServeLossless } else emptyList()
        val elsewhere = ranked - bitExact.toSet()

        // Asked now, read at the end — and raced rather than walked, because
        // these differ in speed by two orders of magnitude and the whole lookup
        // is on a clock. See [bestAcross], which takes the first answer that
        // clears the bar rather than the best of all of them: JioSaavn's four
        // tenths of a second is what that rule is tuned for, and a module that
        // beats it to the line with something thin is a case the floor below
        // catches by sending the download to YouTube.
        // On the High rung a bit-exact answer is held back rather than thrown
        // away: someone who picked High picked the ~8MB file, so any lossy copy
        // that beats YouTube's AAC still wins, but a FLAC from their own addon
        // is a better answer than YouTube's Opus when nothing lossy is on offer.
        var losslessOverBudget: Pair<MusicSource, SourceStream>? = null
        val elsewhereBest = async {
            bestAcross(
                elsewhere,
                target,
                // Their best lossy rendition, whichever rung is being served.
                // Putting the lossless request to a source that cannot meet it
                // would only come back marked [SourceStream.belowRequest] to
                // say so.
                StreamRequest.Best,
                waitForAll = true,
                strictLength = strictLength,
                refine = { _, stream -> keep(stream) },
                timeoutMs = budgetMs,
                accept = { source, stream ->
                    val ok = wantsLossless || stream.format.isLossless != true
                    if (!ok) {
                        TrackLog.d(
                            TAG,
                            "${source.displayName} offered ${stream.format.summary}; " +
                                "more than this download asked for, kept in reserve",
                        )
                        if (losslessOverBudget == null) losslessOverBudget = source to stream
                    }
                    ok
                },
            )
        }

        // Every bit-exact source asked at once, then read in rank order. Walked
        // one at a time, a slow first addon spent the whole budget and the
        // second was never asked; raced like [bestAcross], a quicker FLAC from
        // a lower-ranked addon would beat the one the user put first.
        val bitExactRuns = bitExact.map { source ->
            source to async {
                matchAndStream(
                    source,
                    target,
                    // The request the guard above already narrowed, rather than a
                    // second statement of it that could drift from the first.
                    request,
                    waitForAll = true,
                    strictLength = strictLength,
                )?.let { keep(it) }
            }
        }

        // The best lossy copy seen so far and who offered it — carried together
        // so the log line at the end can say where the file came from, which is
        // the only record of it there will be once it is on disk.
        var best: Pair<MusicSource, SourceStream>? = null
        try {
            for ((source, run) in bitExactRuns) {
                val stream = when {
                    run.isCompleted || until == null -> run.await()
                    else -> withTimeoutOrNull(remainingMs(until)) { run.await() }.also {
                        if (it == null && !run.isCompleted) {
                            TrackLog.w(TAG, "${source.displayName} ran out of download lookup time")
                        }
                    }
                } ?: continue
                // Dolby Atmos is not bit-exact PCM, but it is the native premium
                // rendition that playback already prefers.  Keep it on the same
                // first-class download path instead of throwing it away and
                // falling back to YouTube solely because it has no bitrate tag.
                if (stream.format.isLossless == true || stream.format.isDolbyAtmos) {
                    TrackLog.d(
                        TAG,
                        "download: '${target.title}' from ${source.displayName} at ${stream.format.summary}",
                    )
                    // Nothing is waiting on it any more, and leaving it running
                    // would hold this whole call open on a source whose answer has
                    // just been beaten by the requested premium rendition.
                    elsewhereBest.cancel()
                    return@coroutineScope stream
                }
                TrackLog.d(
                    TAG,
                    "${source.displayName} offered ${stream.format.summary} to download; not lossless or Dolby",
                )
                if (isBetter(stream.format, best?.second?.format)) best = source to stream
            }
        } finally {
            // [coroutineScope] does not return while a child runs, so one that
            // ran out of time would otherwise hold the download past its budget.
            bitExactRuns.forEach { (_, run) -> run.cancel() }
        }

        // Nothing bit-exact anywhere — or nothing was being looked for.
        // Whatever is left competes on rendition alone, wherever it came from.
        // Only a strictly better copy displaces one already held: every source
        // in the bit-exact walk is ranked above every source in this race.
        elsewhereBest.await()?.let { (source, stream) ->
            if (isBetter(stream.format, best?.second?.format)) best = source to stream
        }
        val lossy = best?.takeIf { beatsYouTubeAac(it.second.format) }
        if (lossy == null) {
            losslessOverBudget?.let { (source, stream) ->
                TrackLog.d(
                    TAG,
                    "download: nothing lossy for '${target.title}' beats YouTube's AAC; " +
                        "keeping ${source.displayName}'s ${stream.format.summary} instead",
                )
                return@coroutineScope stream
            }
        }
        val (winner, chosen) = lossy ?: run {
            best?.let { (source, stream) ->
                TrackLog.d(
                    TAG,
                    "best offered for '${target.title}' is ${source.displayName}'s " +
                        "${stream.format.summary}; taking YouTube's AAC over that",
                )
            }
            return@coroutineScope null
        }
        TrackLog.d(
            TAG,
            "download: '${target.title}' from ${winner.displayName} at ${chosen.format.summary}, " +
                "over YouTube's AAC",
        )
        chosen
    }

    /**
     * Whether a lossy [candidate] is worth keeping as a file over whatever
     * YouTube's own AAC ladder would have given for the same track.
     *
     * The floor under [forDownload]'s step 2, and deliberately a floor rather
     * than a comparison: see [YOUTUBE_BEST_AAC_KBPS] for why the rung YouTube
     * actually holds is not worth the walk it would take to find out.
     *
     * An unstated bitrate is a no. A download has to name the file before the
     * first byte lands, and a rendition that described itself as nothing is
     * nothing to weigh against the alternative — which is stricter than
     * [streamBest]'s [statesNothingLossy] allowance, deliberately: playback can
     * hand an undescribed URL to the decoder and let it work the codec out.
     */
    internal fun beatsYouTubeAac(candidate: StreamFormat): Boolean =
        (candidate.kbps ?: 0) > YOUTUBE_BEST_AAC_KBPS

    /**
     * Whether [candidate] is enough better than [playing] to be worth the
     * break in the audio that swapping to it costs.
     *
     * Lossless always is: it is what was asked for, and the whole point.
     *
     * A lossy candidate has to clear [UPGRADE_MIN_GAIN_KBPS] over what is
     * already playing, which is deliberately a wide gap rather than a strict
     * improvement. Bitrate compares poorly across codecs — Opus at 160kbps
     * and AAC at 256kbps are much the same thing to listen to — so a margin
     * narrow enough to be codec-sensitive would be a margin that buys a seam
     * in the audio for nothing. 160 to 320 clears it; 128 to 192 does not.
     */
    internal fun worthSwapping(candidate: StreamFormat, playing: StreamFormat?): Boolean {
        // Never away from an immersive mix. A FLAC is a better *copy* and a
        // worse *mix* once Atmos is what the listener chose, and cutting one in
        // over the other mid-song is a downgrade dressed as an upgrade.
        // [QualityUpgrade.needsLosslessFollowUp] already treats Atmos as final,
        // so this is the belt to that braces — it also covers the late answer
        // that arrives from a pass started before the Atmos stream landed.
        if (playing?.isDolbyAtmos == true && !candidate.isDolbyAtmos) return false
        if (candidate.isLossless == true || candidate.isDolbyAtmos) return true
        val gain = (candidate.kbps ?: return false) - (playing?.kbps ?: return false)
        return gain >= UPGRADE_MIN_GAIN_KBPS
    }

    /**
     * Whether two runtimes are close enough to be the same recording, for a
     * swap into a track that is already playing.
     *
     * The same [UPGRADE_DRIFT_SEC] bar [matchAndStream] applies to the
     * candidates it finds itself, exposed for the one candidate it doesn't:
     * the live lookup [QualityUpgrade][com.meth.music.playback.QualityUpgrade]
     * inherits when the fallback wins the race.
     *
     * Either side being unknown is a no. An unverifiable length is not a
     * length that agrees, and the cost of being wrong here is a listener's
     * song replaced mid-play by a different cut of it.
     *
     * @param slackSec the listener's own tolerance when it is a swap being
     *   decided — see [upgradeSlackSec].
     */
    fun sameRecordingAs(candidateSec: Int?, playingSec: Int?, slackSec: Int = UPGRADE_DRIFT_SEC): Boolean {
        if (candidateSec == null || playingSec == null) return false
        return kotlin.math.abs(candidateSec - playingSec) <= slackSec
    }

    /**
     * How far a replacement's runtime may sit from the playing track's for a
     * mid-song swap: Settings' "Track length tolerance".
     *
     * The setting used to reach only the audition and the check after the
     * swap, both of which run on a stream already chosen. Choosing it ran on
     * [UPGRADE_DRIFT_SEC] alone, so every candidate between two seconds and
     * the setting was thrown out before the setting was ever consulted — the
     * slider could tighten the bar and never loosen it. Measured on 'Take on
     * Me': a 24-bit/192 kHz remaster at 3:48 against YouTube's 3:45, refused
     * three seconds out under a tolerance set to five, and the upgrade landed
     * on the 16-bit album cut instead.
     */
    fun upgradeSlackSec(): Int = AppSettings.upgradeLengthSlackSeconds.value

    /**
     * Whether anything outranks YouTube right now — i.e. whether a YouTube
     * track is worth offering around before it is resolved.
     *
     * Answerable from the source list alone, without a search, which is what
     * lets the cache and the read-ahead in
     * [AudioCache][com.meth.music.playback.AudioCache] decide how to treat
     * a YouTube id before anyone has asked a source for it.
     */
    fun canSubstituteForYouTube(): Boolean =
        SourceRegistry.activeForPlayback().indexOfFirst { it.kind == SourceKind.YOUTUBE } > 0

    /** METH: whether an installed extension source is ranked above YouTube for this playback. */
    fun extensionRankedAboveYouTube(): Boolean =
        ExtensionPlayback.installed() && extensionRanksAboveYouTube(SourceRegistry.activeForPlayback())

    /** Pure form of [extensionRankedAboveYouTube], for tests and callers holding the list. */
    internal fun extensionRanksAboveYouTube(active: List<MusicSource>): Boolean {
        val youtube = active.indexOfFirst { it.kind == SourceKind.YOUTUBE }
        return youtube > 0 && active.take(youtube).any { it.kind == SourceKind.EXTENSION }
    }

    /**
     * METH: the sources [prefetchSubstitute] may ask — the top run above YouTube
     * that can all answer now. A lower quick source must not be pinned over a
     * higher-ranked source that has not been asked yet.
     */
    internal fun prefetchableAboveYouTube(active: List<MusicSource>): List<MusicSource> {
        val youtube = active.indexOfFirst { it.kind == SourceKind.YOUTUBE }
        if (youtube <= 0) return emptyList()
        return active.take(youtube).takeWhile { it.kind.worthPrefetching }
    }

    /**
     * The sources ranked above [configId], in order.
     *
     * A config that isn't in [active] ranks last: it is disabled or incomplete,
     * and everything that *is* enabled is worth trying ahead of it.
     */
    private fun rankedAbove(configId: String, active: List<MusicSource>): List<MusicSource> =
        active.indexOfFirst { it.configId == configId }
            .let { if (it < 0) active.size else it }
            .let { active.take(it) }

    /**
     * The best stream the configured [sources] can serve for [target], all asked at once, or null.
     *
     * Raced because source speed differs by orders of magnitude (about 0.4s against 13s): queued in
     * rank order, a fast 320kbps answer arrived after YouTube had already won and the track played at
     * 160kbps. Rank decides who is asked ([rankedAbove]) and breaks ties ([isBetter]), including
     * between equal answers arriving at different times.
     *
     * A slow source is not lost: if the result is [SourceStream.belowRequest], [upgradeFor] asks
     * everyone again with no time limit and swaps only if [worthSwapping].
     *
     * Sources still running when an answer is taken are cancelled, so they do not spend the listener's
     * radio. With [waitForAll] (the background upgrade) every source is collected before choosing.
     *
     * @param refine runs on each answer inside that source's lookup; may rewrite or refuse the stream.
     * @param timeoutMs ends the race with whatever has answered.
     * @param driftSec the [strictLength] bar, see [matchAndStream].
     * @param lengthLater, [checkFileLength] see [matchAndStream]. Shared by every source's lookup, so
     *   safe to call from each.
     * @return the winning source alongside its stream.
     */
    internal suspend fun bestAcross(
        sources: List<MusicSource>,
        target: TrackMatcher.Target,
        request: StreamRequest,
        waitForAll: Boolean = false,
        strictLength: Boolean = false,
        requireSharedArtist: Boolean = false,
        driftSec: Int = UPGRADE_DRIFT_SEC,
        lengthLater: (suspend () -> Int?)? = null,
        checkFileLength: Boolean = false,
        refine: suspend (MusicSource, SourceStream) -> SourceStream? = { _, stream -> stream },
        timeoutMs: Long? = null,
        rankGraceMs: Long = 0,
        accept: (MusicSource, SourceStream) -> Boolean = { _, _ -> true },
    ): Pair<MusicSource, SourceStream>? = coroutineScope {
        val until = timeoutMs?.let { System.nanoTime() + it * 1_000_000 }
        val rank = sources.withIndex().associate { (index, source) -> source to index }
        val running: MutableList<Pair<Int, Deferred<Pair<MusicSource, SourceStream?>>>> = sources
            .mapIndexed { index, source ->
                index to async {
                    source to matchAndStream(
                        source,
                        target,
                        request,
                        waitForAll,
                        strictLength,
                        requireSharedArtist,
                        driftSec,
                        lengthLater,
                        checkFileLength,
                    )?.let { refine(source, it) }
                }
            }
            .toMutableList()
        var best: Pair<MusicSource, SourceStream>? = null
        var graceUntil: Long? = null
        try {
            while (running.isNotEmpty()) {
                val awaiting = suspend {
                    select {
                        running.forEach { (_, candidate) -> candidate.onAwait { candidate } }
                    }
                }
                val deadline = listOfNotNull(until, graceUntil).minOrNull()
                val first = if (deadline == null) {
                    awaiting()
                } else {
                    withTimeoutOrNull(remainingMs(deadline)) { awaiting() } ?: break
                }
                // Anything that crossed the line while that one was being waited
                // on is already sitting there. Folding those in costs no time at
                // all and is what lets rank break a tie between two sources that
                // both answered quickly.
                val ready = listOf(first) + running.filter { it.second !== first && it.second.isCompleted }.map { it.second }
                running -= running.filter { it.second in ready }.toSet()
                // METH: the listener's order is the winner on the live path. A lower
                // source starts playing only when the sources above it have answered
                // empty, failed, or missed the grace window; a lower source's higher
                // bitrate never overrides an answered higher source. Patient passes
                // (waitForAll) and download lookups keep comparing quality.
                val prioritizeRank = rankGraceMs > 0
                for (done in ready) {
                    val (source, stream) = done.await()
                    if (stream == null) continue
                    if (!accept(source, stream)) continue
                    val held = best
                    val wins = held == null ||
                        if (prioritizeRank && !waitForAll) {
                            rank.getValue(source) < rank.getValue(held.first) ||
                                (rank.getValue(source) == rank.getValue(held.first) && isBetter(stream.format, held.second.format))
                        } else {
                            isBetter(stream.format, held.second.format) ||
                                (!isBetter(held.second.format, stream.format) && rank.getValue(source) < rank.getValue(held.first))
                        }
                    if (wins) best = source to stream
                }
                // A higher-ranked source still searching is not a loss yet: it is only
                // slower. Give it a short grace window once something has answered, so
                // a fast lower source (Spotify's audio) cannot skip past the addon the
                // listener put on top. Past the window the first answer goes out.
                if (best != null && !waitForAll) {
                    if (graceUntil == null && rankGraceMs > 0) {
                        val bestRank = rank.getValue(best.first)
                        val higherRunning = running.any { (index, deferred) -> index < bestRank && !deferred.isCompleted }
                        if (higherRunning) {
                            graceUntil = System.nanoTime() + rankGraceMs * 1_000_000
                            continue
                        }
                    }
                    val higherLeft = graceUntil != null && running.any { (index, deferred) ->
                        index < rank.getValue(best.first) && !deferred.isCompleted
                    }
                    if (!higherLeft) break
                }
            }
        } finally {
            running.forEach { (_, deferred) -> deferred.cancel() }
        }
        best
    }

    /**
     * Searches [source] for [target] and streams it if an answer really is that recording (see
     * [TrackMatcher]). Each query the matcher offers is tried in turn, because an empty result usually
     * means the catalogue files the track differently. A source that throws gets no second query.
     *
     * @param waitForAll waits for every backend of a multi-backend search; only for when nobody is
     *   waiting on the first note.
     * @param strictLength requires runtimes within [driftSec]. Separate from [waitForAll] because
     *   against a target with no runtime it would match nothing.
     * @param driftSec [UPGRADE_DRIFT_SEC], or the listener's tolerance for a mid-song swap
     *   ([upgradeSlackSec]).
     * @param lengthLater the runtime for a [target] that has none, awaited after the first search.
     * @param checkFileLength measures each opened file before accepting it (see [cutShort]); only for
     *   a caller with no audition behind it.
     */
    private suspend fun matchAndStream(
        source: MusicSource,
        target: TrackMatcher.Target,
        request: StreamRequest,
        waitForAll: Boolean = false,
        strictLength: Boolean = false,
        requireSharedArtist: Boolean = false,
        driftSec: Int = UPGRADE_DRIFT_SEC,
        lengthLater: (suspend () -> Int?)? = null,
        checkFileLength: Boolean = false,
        checkDead: Boolean = false,
    ): SourceStream? {
        var matchOn = target
        for (query in TrackMatcher.queries(target)) {
            val candidates = attempt(source) {
                source.search(
                    query,
                    limit = MATCH_CANDIDATES,
                    waitForAll = waitForAll,
                    // The search and the stream are one question here: a
                    // catalogue that files its rows by tier should describe
                    // them at the tier this is about to ask for.
                    request = request,
                    target = target,
                )
            } ?: return null
            // A runtime the queue row never carried, looked up beside the
            // search by the caller and asked for only now that the search has
            // answered — so waiting on it costs the difference, if any, and
            // only the first query ever waits.
            if (matchOn.durationSec == null && lengthLater != null) {
                lengthLater()?.let { matchOn = matchOn.copy(durationSec = it) }
            }
            // A strict search against no runtime at all is an empty one — see
            // [strictLength] — so with nothing to measure by, it is not strict.
            val strict = strictLength && matchOn.durationSec != null
            var matches = TrackMatcher.ranked(candidates, matchOn)
            if (requireSharedArtist) {
                matches = matches.filter { TrackMatcher.sharesArtist(matchOn.artist, it.artist) }
            }
            // The extra bar for standing in for one specific recording: the
            // replacement has to be the same *length*, to the second or so. A
            // title and an artist can agree across two different edits of a
            // song; a runtime that agrees this closely is one recording, and
            // nothing else is worth cutting a listener's audio for — or filing
            // on their device under the name of the track they asked for.
            if (strict) {
                val (sameLength, otherLength) = matches.partition {
                    TrackMatcher.withinSeconds(it, matchOn, driftSec)
                }
                // Named rather than dropped silently: a copy refused for its
                // length reads in the log exactly like a source that never had
                // it, and the two have opposite fixes.
                if (otherLength.isNotEmpty()) {
                    TrackLog.d(
                        TAG,
                        "${source.displayName}: ${otherLength.size} match(es) for '${matchOn.title}' outside " +
                            "±${driftSec}s of ${matchOn.durationSec}s: " +
                            otherLength.joinToString { "'${it.title}' ${it.durationText ?: "?"}" },
                    )
                }
                matches = sameLength
            }
            if (matches.isEmpty()) continue
            return streamBest(
                source,
                matches,
                matchOn,
                request,
                // The listener's tolerance already decided which runtimes are
                // the same recording here; narrowing again to a fixed three
                // seconds would quietly undo a setting of five.
                sameLengthSec = if (strict) maxOf(SAME_RECORDING_SEC, driftSec) else SAME_RECORDING_SEC,
                // Only the patient lookups can afford to open more than one row.
                compareRows = waitForAll,
                checkFileLength = checkFileLength,
                checkDead = checkDead,
            )
        }
        return null
    }

    /**
     * Opens the best of [matches] that can actually serve [request].
     *
     * Two things happen here that a single "take the top match" cannot:
     *
     *  1. **Rows that advertise the tier asked for go first.** Every one of
     *     these is genuinely the recording, so which one plays is a question
     *     about quality, not identity — and a catalogue that has already said
     *     it holds a FLAC is a better place to ask for one than a catalogue
     *     that said nothing. Without this the order was confidence alone, and
     *     a 16-bit FLAC lost to a Deezer row over how its artists were spelt.
     *
     *  2. **What comes back is checked against what was asked for.** A module
     *     that cannot serve lossless does not always say so; some quietly walk
     *     their own fallback chain and hand back a 128kbps MP3 with the right
     *     title on it. Reading [StreamFormat] before accepting the URL is what
     *     turns that into "this one can't, try the next" instead of into the
     *     listener's evening.
     *
     * The under-quality stream is kept rather than dropped: if nothing better
     * exists anywhere, playing the MP3 is still better than skipping the
     * track. It is a floor, not a first choice.
     */
    /**
     * The matching rows, in the order they are worth opening.
     *
     * Two rules, and the order of them is the point:
     *
     *  1. **Length decides which recording, first.** When any candidate agrees
     *     with the runtime being asked for to within a couple of seconds, only
     *     the candidates that agree are eligible at all. A catalogue holding
     *     the track under its right title and right artist can still be
     *     holding a different *cut* of it — a DJ edit on a compilation, an
     *     extended mix — and the runtime is what separates those when nothing
     *     in the title does. If nothing agrees, nothing is excluded: the
     *     runtimes are simply not informative here and the score stands alone.
     *
     *  2. **Quality decides between equals, second.** Among rows that are the
     *     same recording, one advertising a lossless copy is the better place
     *     to ask. This was doing that job *first*, which is how a 185-second
     *     "Punjabi Dj Holi songs" cut beat the 180-second album track on the
     *     strength of the word `flac` in its listing. A declared tier is a
     *     reason to prefer one copy of a recording over another; it is not a
     *     reason to play a different recording.
     */
    internal fun preferred(
        matches: List<Song>,
        target: TrackMatcher.Target,
        wantsLossless: Boolean,
        sameLengthSec: Int = SAME_RECORDING_SEC,
    ): List<Song> {
        val sameLength = matches.filter { TrackMatcher.withinSeconds(it, target, sameLengthSec) }
        val eligible = sameLength.ifEmpty { matches }
        // The immersive mix goes first when the listener asked for immersive
        // audio and the device can decode it. This is not a quality rung and
        // is not competing with one: a catalogue may publish the Atmos mix as
        // its own row rather than as an alternate rendition of the stereo one,
        // in which case no `?atmos=` hint on the stereo row can ever reach it
        // — picking the row *is* the only way to hear it. Ordering is enough;
        // [streamBest] stops at the first row that answers, and an Atmos
        // answer on a device that cannot play it was already refused upstream
        // by [ModuleSource.unplayable].
        if (atmosWanted()) {
            val immersiveFirst = eligible.sortedByDescending { it.sourceQuality == ModuleSource.DOLBY }
            if (immersiveFirst.firstOrNull()?.sourceQuality == ModuleSource.DOLBY) return immersiveFirst
        }
        if (!wantsLossless) return eligible
        // Stable, so the confidence order [TrackMatcher.ranked] produced
        // survives inside each tier. Hi-res ahead of CD quality: both are
        // [ModuleSource.LOSSLESS], and with one tier for the two a catalogue
        // holding a 24-bit remaster and a 16-bit album cut of the same song
        // handed over whichever it happened to list first.
        return eligible.sortedByDescending {
            when {
                it.sourceQuality != ModuleSource.LOSSLESS -> 0
                it.sourceHiRes -> 2
                else -> 1
            }
        }
    }

    /**
     * Whether an immersive mix is worth preferring right now — the same two
     * gates the playback side enforces in [ModuleSource.unplayable] and the
     * addon path sends its `?atmos=` hint on, asked in the one place that
     * chooses between rows.
     */
    private fun atmosWanted(): Boolean = DeviceCodecs.atmosWanted

    /**
     * @param compareRows keeps opening the remaining lossless rows after one
     *   has answered, and returns the best of them by [isBetter], rather than
     *   the first. Only for a caller that is not holding up a first note: each
     *   row is another stream call. Row tags say lossless or not, and a hi-res
     *   hint only where the catalogue gave one — the stream's own format is
     *   the only place the bit depth and rate are certain.
     */
    private suspend fun streamBest(
        source: MusicSource,
        matches: List<Song>,
        target: TrackMatcher.Target,
        request: StreamRequest,
        sameLengthSec: Int = SAME_RECORDING_SEC,
        compareRows: Boolean = false,
        checkFileLength: Boolean = false,
        checkDead: Boolean = false,
    ): SourceStream? {
        val wantsLossless = request is StreamRequest.Lossless
        val ordered = preferred(matches, target, wantsLossless, sameLengthSec)
        var settleFor: SourceStream? = null
        var best: SourceStream? = null
        for (match in ordered.take(STREAM_ATTEMPTS)) {
            if (best != null) {
                // Past the first answer, only rows that could beat it: another
                // lossless one. An immersive answer is beaten by nothing.
                if (best.format.isDolbyAtmos || match.sourceQuality != ModuleSource.LOSSLESS) break
            }
            val trackId = SourceRegistry.parseTrackKey(match.videoId)?.second ?: match.videoId
            val opened = attempt(source) { source.stream(trackId, request) } ?: continue
            // The row this URL came from knows how long the recording is; the
            // URL itself doesn't. Carried along so a caller swapping this into
            // a track already playing can check it — see [SourceStream.durationSec].
            val stream = opened.copy(
                durationSec = TrackMatcher.secondsOf(match.durationText),
                sourceConfigId = source.configId,
            )
            // Dropped outright, not kept as a floor: a clip is not a lesser
            // copy of the recording, it is not the recording.
            if (checkFileLength && cutShort(source, match, stream, target, verifyAlive = checkDead)) continue
            if (!checkFileLength && checkDead && deadStream(source, match, stream)) continue
            val served = stream.format
            if (!wantsLossless || served.isLossless == true || served.isDolbyAtmos || served.statesNothingLossy) {
                TrackLog.d(
                    TAG,
                    "${source.displayName} matched '${match.title}' by '${match.artist}' " +
                        "id='${match.videoId}' album='${match.albumName ?: "?"}' " +
                        "duration=${match.durationText ?: "?"} explicit=${match.isExplicit ?: "?"} " +
                        "→ ${served.summary}",
                )
                if (!compareRows) return stream
                if (best == null || isBetter(stream.format, best.format)) best = stream
                continue
            }
            TrackLog.d(
                TAG,
                "${source.displayName} offered ${served.summary} for '${match.title}' " +
                    "by '${match.artist}' id='${match.videoId}' album='${match.albumName ?: "?"}' " +
                    "duration=${match.durationText ?: "?"} explicit=${match.isExplicit ?: "?"}; looking further",
            )
            // The floor is the *best* of what was refused, not the first of
            // it. These arrive in match order, which has nothing to do with
            // quality: a 320kbps AAC and a 128kbps MP3 are both rejections,
            // and which one the listener ends up on if nothing better exists
            // should not come down to which catalogue happened to be asked
            // first.
            settleFor = betterOf(settleFor, stream.copy(belowRequest = true))
        }
        return best ?: settleFor
    }

    /**
     * Whether the file behind [stream] is too small to hold the recording —
     * an addon's 30-second preview, or a cut-off upload, under a row that
     * claims the full runtime.
     *
     * The row cannot say so: it is the row that is wrong. The size of the file
     * can, at the cost of one header-only request — see [StreamLengthProbe].
     * Measured against YouTube's runtime when the queue carried one, the row's
     * otherwise, and with the listener's "Track length tolerance" as the bar.
     *
     * Answers no whenever it cannot measure — a manifest, a server that will
     * not say how big the file is — and leaves the rest to the decoded-length
     * check playback makes once the track is open.
     */
    private suspend fun cutShort(
        source: MusicSource,
        match: Song,
        stream: SourceStream,
        target: TrackMatcher.Target,
        verifyAlive: Boolean = false,
    ): Boolean {
        val probe = StreamLengthProbe.probe(stream, force = verifyAlive)
        if (probe.dead) {
            TrackLog.w(
                TAG,
                "${source.displayName} served a dead stream for '${match.title}' (404/410); looking further",
            )
            return true
        }
        val expectedSec = target.durationSec ?: TrackMatcher.secondsOf(match.durationText) ?: return false
        if (StreamContainer.isManifest(stream.url)) return false
        val bytes = probe.bytes ?: return false
        if (!StreamLengthProbe.tooShort(bytes, stream.format, expectedSec, upgradeSlackSec())) return false
        TrackLog.w(
            TAG,
            "${source.displayName} served ${bytes / 1024}kB of ${stream.format.summary} for " +
                "'${match.title}', too little to hold ${expectedSec}s — a preview or a cut-off file; looking further",
        )
        return true
    }

    /** Whether [stream] answers 404/410 — a dead URL must not count as a found copy. */
    private suspend fun deadStream(source: MusicSource, match: Song, stream: SourceStream): Boolean {
        if (!StreamLengthProbe.probe(stream, force = true).dead) return false
        TrackLog.w(
            TAG,
            "${source.displayName} served a dead stream for '${match.title}' (404/410); looking further",
        )
        return true
    }

    /**
     * Whether [candidate] is a better rendition than [current], by codec first
     * and bitrate second. A null [current] is beaten by anything.
     *
     * The one rule for ranking two copies of the same recording, kept in one
     * place because three different walks now need it: [streamBest] choosing
     * between rows inside a source, [bestAcross] choosing between sources, and
     * [upgradeFor] choosing what to cut into a track that is already playing.
     *
     * Note that this is *not* [worthSwapping]. This asks which of two streams is
     * better; that one asks whether the difference is worth a break in the
     * audio, which is a much higher bar and only meaningful mid-playback.
     */
    internal fun isBetter(candidate: StreamFormat, current: StreamFormat?): Boolean {
        if (current == null) return true
        // Immersive first, and ahead of lossless rather than behind it. This
        // used to sit *after* the lossless test, which made it unreachable in
        // the only comparison it exists for: an Atmos stream is E-AC-3 and so
        // answers `isLossless == false`, so a FLAC won on the line above and
        // the Atmos line below never ran. A track offered as both then played
        // as the FLAC no matter what the Atmos setting said — and worse, a
        // mid-playback upgrade would cut the FLAC in over an Atmos stream
        // already playing. Anything immersive that reaches here has already
        // cleared [ModuleSource.unplayable], so it is a mix this device and
        // this listener both want.
        if (candidate.isDolbyAtmos != current.isDolbyAtmos) return candidate.isDolbyAtmos
        if (candidate.isLossless != current.isLossless) return candidate.isLossless == true
        // Between two lossless copies, depth then rate. Bitrate is the wrong
        // measure for those: a FLAC's states how compressible the recording
        // was, and most lossless streams state none at all — so a 24/192 and a
        // 16/44.1 used to tie, and the tie went to whoever ranked first.
        if (candidate.isLossless == true) {
            val depth = (candidate.bitDepth ?: 0).compareTo(current.bitDepth ?: 0)
            if (depth != 0) return depth > 0
            val rate = (candidate.sampleRateHz ?: 0).compareTo(current.sampleRateHz ?: 0)
            if (rate != 0) return rate > 0
        }
        return (candidate.kbps ?: 0) > (current.kbps ?: 0)
    }

    /** The higher-quality of two streams — see [isBetter]. */
    private fun betterOf(current: SourceStream?, candidate: SourceStream): SourceStream =
        if (current == null || isBetter(candidate.format, current.format)) candidate else current

    /**
     * Whether a format has said nothing that rules lossless out.
     *
     * Unknown is not the same as lossy, and a source that reports neither a
     * codec nor a bitrate has not failed the request — it has declined to
     * describe it, and the decoder will say soon enough. A stated bitrate is
     * different: nothing states a bitrate for a FLAC.
     */
    private val StreamFormat.statesNothingLossy: Boolean
        get() = isLossless == null && kbps == null

    /**
     * Runs [block], turning any failure into null and a log line.
     *
     * Every call into a source is a call to somebody else's server, and a
     * source that throws must cost the *source* its turn, not the track its
     * playback. Cancellation is re-thrown: that is the caller giving up, and
     * swallowing it would keep walking sources for a track nobody is waiting
     * for any more.
     */
    /** Milliseconds left before [until], a [System.nanoTime] instant; never negative. */
    private fun remainingMs(until: Long): Long =
        ((until - System.nanoTime()) / 1_000_000).coerceAtLeast(0)

    private suspend fun <T> attempt(source: MusicSource, block: suspend () -> T): T? = try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        TrackLog.w(TAG, "${source.displayName} failed: ${e.javaClass.simpleName}: ${e.message}")
        null
    }

    /**
     * How many answers per query are worth weighing.
     *
     * Wider than it needs to be for a well-behaved catalogue, because
     * [TrackMatcher.best] scores the whole list rather than taking the first
     * acceptable row: a backend that ranks the karaoke version, three covers
     * and a sped-up edit above the album cut still has the album cut in here
     * somewhere, and the extra rows cost one response body, not one request.
     */
    private const val MATCH_CANDIDATES = 15

    /**
     * How many of the matching rows are worth actually opening.
     *
     * Each one is a round trip to a stream endpoint, so this is the budget for
     * "the first copy wasn't the quality asked for" — enough to get past a
     * module whose lossless backend is down, not enough to spend a listener's
     * patience walking a whole result list.
     */
    private const val STREAM_ATTEMPTS = 3

    /**
     * How far a stand-in's runtime may sit from the recording asked for, for
     * the strict matches that are not a mid-song swap — a download, the
     * YouTube fallback for a failed source. A swap answers to the listener's
     * own tolerance instead; see [upgradeSlackSec].
     *
     * Far tighter than [TrackMatcher]'s own tolerance, and deliberately: two
     * seconds allows for a service rounding a runtime differently and nothing
     * else.
     */
    private const val UPGRADE_DRIFT_SEC = 2

    /**
     * How close two runtimes have to be to be the same cut of a song.
     *
     * Wide enough for a catalogue rounding, or a second of lead-in trimmed
     * differently. Narrow enough to separate the album track from the DJ edit
     * sitting next to it in the same search results under the same name.
     */
    private const val SAME_RECORDING_SEC = 3

    /**
     * How long a source that has already answered waits for the sources ranked
     * above it before its answer goes out.
     *
     * Without it the race went to whoever answered first, so a fast lower
     * source (Spotify's audio, or a quick addon) skipped the addon the listener
     * had put on top of the list while that addon was still searching. Long
     * enough for an addon fronting several catalogues (often more than 8s) or a
     * module walking its backends (7-13s). The callers bound the wait: the
     * substitute lookup gives up at 20s, and a track that cannot wait starts on
     * YouTube meanwhile and swaps when the lookup lands.
     */
    internal val RANK_GRACE_MS: Long
        get() = AppSettings.sourcePriorityGraceMs.value.toLong()

    /**
     * The top of YouTube's own AAC ladder, and so the bar a lossy source has to
     * clear to be worth keeping as a file — see [forDownload].
     *
     * Not a measurement of any one track. Most of the catalogue offers itag 140
     * at 128kbps and a signed-in account reaches itag 141 at 256, and which of
     * those a given track has cannot be known without resolving it — a full
     * player walk, spent to answer a question about a stream we may then not
     * use. So the bar is the *best* YouTube could turn out to have: clearing it
     * means the source's copy wins whichever rung was waiting, and failing it
     * means YouTube might well be better and is certainly the more reliable
     * fetch. JioSaavn's 320 clears it; its 160 does not, and neither does a
     * module's 128kbps MP3 settle-for.
     */
    private const val YOUTUBE_BEST_AAC_KBPS = 256

    /**
     * How many kbps a lossy stream has to gain before it earns a seam in the
     * audio — see [worthSwapping].
     *
     * Sized off the two rates this actually decides between: YouTube's Opus,
     * which lands around 160, and a lossy module tier, which is 320. Anything
     * much smaller would start firing on differences no one can hear.
     */
    private const val UPGRADE_MIN_GAIN_KBPS = 96
}
