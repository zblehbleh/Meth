package com.meth.music.data.sources

import android.net.Uri
import android.os.Looper
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSpec
import androidx.media3.exoplayer.analytics.PlayerId
import androidx.media3.exoplayer.drm.DefaultDrmSessionManager
import androidx.media3.exoplayer.drm.DrmSession
import androidx.media3.exoplayer.drm.DrmSessionEventListener
import androidx.media3.exoplayer.drm.DrmSessionManager
import androidx.media3.exoplayer.drm.DrmSessionManagerProvider
import androidx.media3.exoplayer.drm.DummyExoMediaDrm
import androidx.media3.exoplayer.drm.ExoMediaDrm
import androidx.media3.exoplayer.drm.FrameworkMediaDrm
import androidx.media3.exoplayer.drm.MediaDrmCallback
import androidx.media3.exoplayer.drm.MediaDrmCallbackException
import androidx.media3.exoplayer.drm.UnsupportedDrmException
import com.meth.music.data.Http
import com.meth.music.data.TrackLog
import com.meth.music.extension.ExtensionCalls
import com.meth.music.extension.ExtensionHost
import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

/**
 * METH: unlocks an extension's Widevine-locked audio ([ExtensionSource]) in METH's own player.
 *
 * Every media item gets a [Lazy] manager, which does nothing at all until a file actually carries
 * Widevine data: YouTube, Monochrome and addon songs never open a MediaDrm or ask for anything.
 * A locked file gets a real [DefaultDrmSessionManager] whose licence requests go to the extension
 * (the service's own licence server, with the listener's account), and whose CDM is put in privacy
 * mode with the server's certificate, as a browser does.
 */
@OptIn(UnstableApi::class)
object ExtensionDrm {
    private const val TAG = "KilexSpotify"

    /** The extension whose file plays last; its licence server unlocks it. */
    @Volatile private var extensionId: String? = null
    @Volatile private var certificate: ByteArray? = null

    /** Called off the main thread when an extension's file is handed to the player. */
    suspend fun use(id: String) {
        extensionId = id
        if (certificate == null) {
            val extension = ExtensionHost.find(id) ?: return
            certificate = ExtensionCalls.drmCertificate(extension)
        }
    }

    /** For [androidx.media3.exoplayer.source.DefaultMediaSourceFactory.setDrmSessionManagerProvider]. */
    val provider = DrmSessionManagerProvider { Lazy() }

    private val mediaDrm = ExoMediaDrm.Provider { uuid ->
        try {
            FrameworkMediaDrm.newInstance(uuid).also { drm ->
                certificate?.let { c -> runCatching { drm.setPropertyByteArray("serviceCertificate", c) } }
            }.takeIf(::healthy) ?: DummyExoMediaDrm()
        } catch (e: UnsupportedDrmException) {
            TrackLog.w(TAG, "widevine unsupported: ${e.reason}")
            DummyExoMediaDrm()
        }
    }

    /**
     * Whether this device's Widevine CDM can answer a request at all.
     *
     * Media3 calls [ExoMediaDrm.getProvisionRequest] from the playback thread
     * without a catch of its own. Some devices (a nubia on Android 16 here,
     * cdmError 342) have a CDM that opens sessions and then throws
     * MediaDrmStateException the moment a request is asked of it, and that
     * exception kills ExoPlayer:Playback. Asking once here turns a dead CDM
     * into a [DummyExoMediaDrm], so the locked file fails as an ordinary DRM
     * error the player already skips over, and nothing else on the device
     * changes.
     */
    internal fun healthy(drm: ExoMediaDrm): Boolean =
        if (healthy { drm.getProvisionRequest() }) true else {
            runCatching { drm.release() }
            false
        }

    /** The rule alone, with the one call it makes passed in, so it is testable off Android. */
    internal fun healthy(ask: () -> Unit): Boolean = try {
        ask()
        true
    } catch (e: Exception) {
        TrackLog.w(TAG, "widevine CDM unusable on this device: ${e.javaClass.simpleName} ${e.message}")
        false
    }

    private object Licences : MediaDrmCallback {
        override fun executeKeyRequest(uuid: java.util.UUID, request: ExoMediaDrm.KeyRequest): MediaDrmCallback.Response {
            val extension = extensionId?.let(ExtensionHost::find) ?: ExtensionSource.audioExtension() ?: throw failure("no extension for the licence")
            val licence = runBlocking { ExtensionCalls.drmLicence(extension, request.data) }
                ?: throw failure("${extension.name} gave no licence")
            return MediaDrmCallback.Response(licence)
        }

        /** Device provisioning, at Google's server the CDM names (as Media3's HttpMediaDrmCallback does). */
        override fun executeProvisionRequest(uuid: java.util.UUID, request: ExoMediaDrm.ProvisionRequest): MediaDrmCallback.Response {
            val url = request.defaultUrl + "&signedRequest=" + String(request.data, Charsets.UTF_8)
            val call = Request.Builder().url(url).post(ByteArray(0).toRequestBody("application/json".toMediaType())).build()
            Http.client.newCall(call).execute().use { r ->
                if (!r.isSuccessful) throw failure("provisioning: HTTP ${r.code}")
                return MediaDrmCallback.Response(r.body.bytes())
            }
        }

        private fun failure(why: String) =
            MediaDrmCallbackException(DataSpec(Uri.EMPTY), Uri.EMPTY, emptyMap(), 0, java.io.IOException(why))
    }

    /** One media item's manager: a real one only once a locked format turns up. */
    private class Lazy : DrmSessionManager {
        private var looper: Looper? = null
        private var playerId: PlayerId = PlayerId.UNSET
        private var holds = 0
        private var real: DefaultDrmSessionManager? = null

        override fun setPlayer(playbackLooper: Looper, playerId: PlayerId) {
            looper = playbackLooper
            this.playerId = playerId
        }

        override fun prepare() { holds++ }

        override fun release() {
            if (holds > 0 && --holds == 0) {
                real?.release()
                real = null
            }
        }

        private fun real(): DefaultDrmSessionManager {
            real?.let { return it }
            val built = DefaultDrmSessionManager.Builder()
                .setUuidAndExoMediaDrmProvider(C.WIDEVINE_UUID, mediaDrm)
                .build(Licences)
            built.setPlayer(checkNotNull(looper), playerId)
            built.prepare()
            real = built
            return built
        }

        override fun getCryptoType(format: Format): Int =
            if (format.drmInitData == null) C.CRYPTO_TYPE_NONE else real().getCryptoType(format)

        override fun acquireSession(eventDispatcher: DrmSessionEventListener.EventDispatcher?, format: Format): DrmSession? =
            if (format.drmInitData == null) null else real().acquireSession(eventDispatcher, format)

        override fun preacquireSession(
            eventDispatcher: DrmSessionEventListener.EventDispatcher?,
            format: Format,
        ): DrmSessionManager.DrmSessionReference =
            if (format.drmInitData == null) DrmSessionManager.DrmSessionReference.EMPTY
            else real().preacquireSession(eventDispatcher, format)
    }
}
