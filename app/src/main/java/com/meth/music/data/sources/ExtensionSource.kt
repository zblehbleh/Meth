package com.meth.music.data.sources

import kotlinx.coroutines.flow.first
import com.meth.music.data.model.Song
import com.meth.music.extension.ExtensionCalls
import com.meth.music.extension.ExtensionFeature
import com.meth.music.extension.ExtensionHost
import com.meth.music.extension.InstalledExtension

/**
 * METH: an extension's own audio (Spotify's) as a source: last in the walk, never searched, so it
 * only ever plays a song queued from the extension that YouTube Music doesn't have
 * ([SourceRegistry.trackKey] of this source and the service's song id). The file is locked with
 * Widevine; [ExtensionDrm] unlocks it in the player with the extension's licence.
 *
 * The extension is asked only when the song is about to be heard ([ExtensionPlayback.awaitHeard]
 * holds the read-ahead), because asking makes the service play it on its side.
 */
class ExtensionSource(
    override val config: SourceConfig,
    /** METH: true only for a Premium listener's "Play from Spotify" ([picked]); then it is searched. */
    private val picking: Boolean = false,
) : MusicSource, SourceRegistry.ConfigBacked {

    /** This source as the listener's own pick: searched for the playing song. */
    fun picked(): ExtensionSource = ExtensionSource(config, picking = true)

    override val configId: String get() = config.id
    override val kind: SourceKind get() = SourceKind.EXTENSION
    override val displayName: String get() = config.displayName

    override suspend fun health(): SourceHealth =
        if (audioExtension() != null) SourceHealth.Ok() else SourceHealth.Unreachable("No extension plays audio")

    /**
     * Never searched by the automatic walk: its songs come from the extension's own rows. Only a
     * Premium listener's own pick ([picked]) looks the playing song up on the service.
     */
    override suspend fun search(
        query: String,
        limit: Int,
        waitForAll: Boolean,
        request: StreamRequest?,
        target: TrackMatcher.Target?,
    ): List<Song> {
        if (!picking) return emptyList()
        val extension = audioExtension() ?: return emptyList()
        val found = ExtensionCalls.searchOne(extension, query, com.meth.music.extension.SearchKind.SONGS)?.songs.orEmpty().take(limit)
        // The likely match's file is looked up now, beside the matching.
        found.firstOrNull()?.let { ExtensionPlayback.prepare(it.id) }
        return found.map {
            val sec = it.durationMs / 1000
            Song(
                videoId = SourceRegistry.trackKey(config.id, it.id),
                title = it.title,
                artist = it.artist,
                albumName = it.album,
                thumbnailUrl = it.imageUrl,
                durationText = sec.takeIf { s -> s > 0 }?.let { s -> "${s / 60}:${"%02d".format(java.util.Locale.ROOT, s % 60)}" },
            )
        }
    }

    override suspend fun stream(trackId: String, request: StreamRequest): SourceStream? {
        // METH: a Spotify song can be queued while the extension is (re)connecting; it waits a
        // moment for it rather than failing over to YouTube.
        val extension = audioExtension() ?: kotlinx.coroutines.withTimeoutOrNull(CONNECT_WAIT_MS) {
            ExtensionHost.extensions.first { list -> list.any { it.connected && it.has(ExtensionFeature.AUDIO) } }
            audioExtension()
        } ?: return null
        // METH: Premium: the file alone, nothing played on Spotify (it starts there when heard,
        // through ListenMirror), so METH's player can load it ahead like any next song.
        val audio = if (ExtensionPlayback.loadsAhead()) {
            ExtensionCalls.drmFile(extension, trackId) ?: return null
        } else {
            ExtensionCalls.drmAudio(extension, trackId) ?: return null
        }
        val url = audio.urls.firstOrNull() ?: return null
        // METH: read in small ranges, with every link as a backup: one long read of the whole
        // file stalled after the first seconds on some servers and the song stopped.
        com.meth.music.playback.RangedStreams.register(audio.urls)
        ExtensionPlayback.opened(url, trackId)
        ExtensionDrm.use(extension.id)
        return SourceStream(
            url = url,
            format = StreamFormat(codec = audio.codec, kbps = audio.kbps),
            headers = audio.headers,
            durationSec = (audio.durationMs / 1000).toInt().takeIf { it > 0 },
            // METH: named here, so every path (a swap, a song found ahead) shows "Spotify",
            // never "Upgrade", and Play from knows Spotify is playing.
            sourceConfigId = config.id,
        )
    }

    companion object {
        /** How long a Spotify song waits for the extension to connect before it gives up. */
        private const val CONNECT_WAIT_MS = 6_000L

        /** The connected extension that plays its service's audio, if any. */
        fun audioExtension(): InstalledExtension? =
            ExtensionHost.serving(ExtensionFeature.AUDIO).firstOrNull { it.connected }

        /** "Spotify": what the player's "Playing from" says. */
        fun serviceName(): String? =
            ExtensionHost.extensions.value.firstOrNull { it.has(ExtensionFeature.AUDIO) }?.name
    }
}
