package app.kilex.extension.spotify.mirror

import com.meth.music.data.canvas.CANVAS_UA
import com.meth.music.data.canvas.SpotifyToken
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import java.security.SecureRandom

/*
 * METH: the engine's platform seams (Platform.kt) on what the app already has: its OkHttp client,
 * SpotifyToken's web and client tokens, and the system clock. The engine speaks as the desktop
 * Web Player in Chrome, the same browser SpotifyToken's tokens were minted for.
 */

/** OkHttp under the engine. OkHttp asks for gzip and decodes it; nothing else is added. */
internal object OkHttpEngineHttp : Http {
    override suspend fun request(request: HttpRequest): HttpResponse = withContext(Dispatchers.IO) {
        val type = request.headers["content-type"]
        val body = request.body?.toRequestBody(type?.toMediaTypeOrNull())
            ?: if (request.method == "POST" || request.method == "PUT") ByteArray(0).toRequestBody(null) else null
        val builder = Request.Builder().url(request.url).method(request.method, body)
        request.headers.forEach { (name, value) -> if (name != "content-type") builder.header(name, value) }
        // OkHttp would add "content-type" from the body's type; a body without one goes without.
        com.meth.music.data.Http.client.newCall(builder.build()).execute().use { r ->
            HttpResponse(r.code, r.headers.toMultimap().mapValues { it.value.joinToString(",") }, r.body?.bytes() ?: ByteArray(0))
        }
    }
}

/** The dealer over OkHttp's WebSocket. */
internal object OkHttpEngineSockets : WebSockets {
    override suspend fun connect(url: String, headers: Map<String, String>): WebSocketConnection {
        val frames = Channel<String>(Channel.UNLIMITED)
        val opened = CompletableDeferred<Unit>()
        val builder = Request.Builder().url(url)
        headers.forEach { (k, v) -> builder.header(k, v) }
        val socket = com.meth.music.data.Http.client.newWebSocket(builder.build(), object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) { opened.complete(Unit) }
            override fun onMessage(webSocket: WebSocket, text: String) { frames.trySend(text) }
            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) { webSocket.close(1000, null); frames.close() }
            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) { frames.close() }
            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                opened.completeExceptionally(t)
                frames.close()
            }
        })
        opened.await()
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
        val token = SpotifyToken.accessToken() ?: throw EngineException.Protocol("no Spotify web token (signed in?)")
        return AccessToken(token, SpotifyToken.accessTokenExpiresAtMs(), SpotifyToken.clientId().orEmpty())
    }

    override suspend fun clientToken(): ClientToken = withContext(Dispatchers.IO) {
        if (SpotifyToken.clientId() == null) SpotifyToken.accessToken()
        val token = SpotifyToken.clientToken() ?: throw EngineException.Protocol("no Spotify client token")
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
    )
}
