package app.kilex.extension.spotify

import app.myspoti.spotify.SpotifyCatalog
import app.myspoti.spotify.SpotifyHome
import app.myspoti.spotify.SpotifyRecents
import app.myspoti.spotify.SpotifySearch
import app.myspoti.spotify.gql.Gql
import app.myspoti.spotify.gql.GqlException
import app.myspoti.spotify.gql.GqlOps
import app.myspoti.spotify.gql.checkErrors
import app.myspoti.spotify.gql.isMutation
import com.meth.music.data.Http
import com.meth.music.data.spotify.SpotifyLibrary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException

/**
 * Kilex Music: Spotify's GraphQL API, sent straight from the phone with the token METH
 * already gets from the pasted sp_dc cookie ([SpotifyLibrary.auth]).
 *
 * This is what lets Myspoti's Spotify readers (search, artist and album pages, Home,
 * recently played) run inside METH without Myspoti's hidden Web Player page: no page to
 * load, no WebView kept alive, every query a plain HTTPS call on METH's one OkHttp
 * client, answered in parallel.
 */
object SpotifyGql : Gql {
    private const val URL = "https://api-partner.spotify.com/pathfinder/v2/query"
    private val ops = GqlOps.bundled()
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    private val mediaType = "application/json; charset=utf-8".toMediaType()

    override suspend fun query(name: String, variables: JsonObject): JsonElement = withContext(Dispatchers.IO) {
        val body = buildJsonObject {
            put("variables", variables)
            put("operationName", name)
            putJsonObject("extensions") {
                putJsonObject("persistedQuery") {
                    put("version", 1)
                    put("sha256Hash", ops.hash(name))
                }
            }
        }
        val headers = runCatching { SpotifyLibrary.authHeaders() }
            .getOrElse { throw GqlException(name, "not signed in to Spotify") }
        val request = Request.Builder()
            .url(URL)
            .post(body.toString().toRequestBody(mediaType))
            // The phone's language, so Spotify answers with localized titles and artist names
            // (the Korean names the apps show) instead of the account's English default.
            .apply { headers.forEach { (key, value) -> header(key, value) } }
            .header("Accept-Language", app.kilex.extension.spotify.mirror.defaultAcceptLanguage())
            .build()
        val text = try {
            Http.client.newCall(request).execute().use { response ->
                val payload = response.body?.string().orEmpty()
                if (!response.isSuccessful) throw GqlException(name, "HTTP ${response.code} ${payload.take(200)}")
                payload
            }
        } catch (e: IOException) {
            // A write may have reached Spotify before the connection broke: say so, never resend.
            throw GqlException(name, if (isMutation(name)) "no answer: ${e.message}" else "network: ${e.message}")
        }
        json.parseToJsonElement(text).also { checkErrors(name, it) }
    }

    /** A signed-in GET to a Spotify address, as JSON; null when it isn't answered. */
    suspend fun getJson(url: String): JsonElement? = withContext(Dispatchers.IO) {
        val headers = runCatching { SpotifyLibrary.authHeaders() }.getOrNull() ?: return@withContext null
        val request = Request.Builder().url(url).get()
            .apply { headers.forEach { (key, value) -> header(key, value) } }
            .header("Accept-Language", app.kilex.extension.spotify.mirror.defaultAcceptLanguage())
            .build()
        runCatching {
            Http.client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) null
                else response.body?.string()?.let { json.parseToJsonElement(it) }
            }
        }.getOrNull()
    }

    /** A signed-in protobuf POST (the mobile client's endpoints, like the friend feed); null when unanswered. */
    suspend fun postProto(url: String, body: ByteArray): ByteArray? = withContext(Dispatchers.IO) {
        val headers = runCatching { SpotifyLibrary.authHeaders() }.getOrNull() ?: return@withContext null
        val request = Request.Builder()
            .url(url)
            .post(body.toRequestBody("application/protobuf".toMediaType()))
            .apply { headers.forEach { (key, value) -> header(key, value) } }
            .build()
        runCatching {
            Http.client.newCall(request).execute().use { if (it.isSuccessful) it.body?.bytes() else null }
        }.getOrNull()
    }

    /** Myspoti's Spotify readers, each on this one query path. */
    val search by lazy { SpotifySearch(this) }
    val catalog by lazy { SpotifyCatalog(this, ::getJson) }
    val home by lazy { SpotifyHome(this) }
    val recents by lazy { SpotifyRecents(this) }
}
