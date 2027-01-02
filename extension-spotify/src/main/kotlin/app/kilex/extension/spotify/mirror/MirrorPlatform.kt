package app.kilex.extension.spotify.mirror

import com.meth.music.data.canvas.CANVAS_UA
import com.meth.music.data.canvas.SpotifyToken
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import java.io.IOException
import java.security.SecureRandom

/*
 * METH: the engine's platform seams (Platform.kt) on what the app already has: its OkHttp client,
 * SpotifyToken's web and client tokens, and the system clock. The engine speaks as the desktop
 * Web Player in Chrome, the same browser SpotifyToken's tokens were minted for.
 */

/** OkHttp under the engine. OkHttp asks for gzip and decodes it; nothing else is added. */
internal object OkHttpEngineHttp : Http {
    override suspend fun request(request: HttpRequest): HttpResponse = suspendCancellableCoroutine { continuation ->
        val type = request.headers["content-type"]
        val body = request.body?.toRequestBody(type?.toMediaTypeOrNull())
            ?: if (request.method == "POST" || request.method == "PUT") ByteArray(0).toRequestBody(null) else null
        val builder = Request.Builder().url(request.url).method(request.method, body)
        request.headers.forEach { (name, value) -> if (name != "content-type") builder.header(name, value) }
        // OkHttp adds Content-Type from the body when it is declared.
        // transportClient, not client: the latter carries the WebDAV interceptor, so every CDN and
        // API call this engine makes to a host matching the user's WebDAV server would go out with
        // their Basic credential. The addon and module paths were both moved for this reason.
        val call = com.meth.music.data.Http.transportClient.newCall(builder.build())
        continuation.invokeOnCancellation { call.cancel() }
        call.enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                continuation.resumeWith(Result.failure(e))
            }

            override fun onResponse(call: Call, response: Response) {
                response.use { r ->
                    if (!continuation.isActive) return
                    val result = runCatching {
                        val responseBody = r.body
                        val maxBytes = request.maxResponseBytes
                        val bytes = if (maxBytes == null) {
                            responseBody.bytes()
                        } else {
                            val source = responseBody.source()
                            if (source.request(maxBytes + 1)) throw IOException("CDN response exceeded the requested range")
                            source.readByteArray()
                        }
                        HttpResponse(r.code, r.headers.toMultimap().mapValues { it.value.joinToString(",") }, bytes)
                    }
                    continuation.resumeWith(result)
                }
            }
        })
    }
}

/** The dealer over OkHttp's WebSocket. */
internal object OkHttpEngineSockets : WebSockets {
    override suspend fun connect(url: String, headers: Map<String, String>): WebSocketConnection {
        val frames = Channel<String>(64)
        val opened = CompletableDeferred<Unit>()
        val builder = Request.Builder().url(url)
        headers.forEach { (k, v) -> builder.header(k, v) }
        val socket = com.meth.music.data.Http.client.newWebSocket(builder.build(), object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) { opened.complete(Unit) }
            override fun onMessage(webSocket: WebSocket, text: String) {
                if (frames.trySend(text).isFailure) {
                    // Missing a frame would put the remote playback state out of order.
                    frames.cancel()
                    webSocket.cancel()
                }
            }
            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) { webSocket.close(1000, null); frames.close() }
            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) { frames.close() }
            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                opened.completeExceptionally(t)
                frames.close()
            }
        })
        try {
            opened.await()
        } catch (failure: Exception) {
            frames.cancel()
            socket.cancel()
            throw failure
        }
        return object : WebSocketConnection {
            override suspend fun receive(): String? = frames.receiveCatching().getOrNull()
            override suspend fun send(text: String) { socket.send(text) }
            override fun close() { socket.close(1000, null); frames.close() }
        }
    }
}

/** SpotifyToken's tokens, as the engine wants them. */
internal object SpotifyTokenSource : TokenSource {
    override suspend fun accessToken(forceRefresh: Boolean): AccessToken {
        if (forceRefresh) SpotifyToken.invalidate()
        val token = SpotifyToken.accessToken() ?: throw EngineException.Unauthorized()
        return AccessToken(token, SpotifyToken.accessTokenExpiresAtMs(), SpotifyToken.clientId().orEmpty())
    }

    override suspend fun clientToken(): ClientToken = withContext(Dispatchers.IO) {
        if (SpotifyToken.clientId() == null) SpotifyToken.accessToken()
        val token = SpotifyToken.clientToken() ?: throw EngineException.Unauthorized()
        ClientToken(token, SpotifyToken.webSession()?.third.orEmpty())
    }
}

internal object SystemEnvironment : Environment {
    private val random = SecureRandom()
    override fun nowMs(): Long = System.currentTimeMillis()
    override fun randomHex(chars: Int): String {
        val bytes = ByteArray((chars + 1) / 2).also(random::nextBytes)
        return bytes.joinToString("") { "%02x".format(it) }.take(chars)
    }
}

/** The Web Player in Chrome on Windows (SpotifyToken's browser), named "METH" in Spotify Connect. */
internal suspend fun methEngineConfig(): EngineConfig = withContext(Dispatchers.IO) {
    val session = SpotifyToken.webSession()
    val defaults = EngineConfig()
    EngineConfig(
        appVersion = session?.first ?: defaults.appVersion,
        buildVersion = session?.second ?: defaults.buildVersion,
        browserName = "Chrome",
        browserVersion = "122.0.0.0",
        os = "windows",
        userAgent = CANVAS_UA,
        clientHints = mapOf(
            "sec-ch-ua" to "\"Chromium\";v=\"122\", \"Not(A:Brand\";v=\"24\", \"Google Chrome\";v=\"122\"",
            "sec-ch-ua-mobile" to "?0",
            "sec-ch-ua-platform" to "\"Windows\"",
        ),
        playbackStrategy = "MSE",
        // Never: a mirror plays only the song heard in METH, nothing after it.
        preloadBeforeEndMs = -1,
        name = "METH",
        acceptLanguage = defaultAcceptLanguage(),
    )
}
