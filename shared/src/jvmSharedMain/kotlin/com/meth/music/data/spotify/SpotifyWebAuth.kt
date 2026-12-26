package com.meth.music.data.spotify

import com.meth.music.data.Http
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.Base64
import java.util.UUID
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

/**
 * METH: mints the Web Player's access token and client token straight from an sp_dc cookie.
 *
 * This is the same two-step sign-in Quackify uses. The old route loaded open.spotify.com in a
 * hidden WebView just to catch the token it requested; when Spotify moved /api/token behind a
 * TOTP, the WebView was the only thing that could compute it, which also meant every fresh
 * process needed a browser engine. Here the TOTP is computed with Spotify's published web-player
 * parameters, and the client token is minted directly from clienttoken.spotify.com. The WebView
 * remains as a fallback in SpotifyToken for the day those parameters change.
 */
object SpotifyWebAuth {
    data class Token(
        val accessToken: String,
        val expiresAtMs: Long,
        val clientId: String?,
    )

    data class ClientToken(
        val token: String,
        val expiresAtMs: Long,
        val refreshAtMs: Long,
    )

    private const val TOKEN_URL = "https://open.spotify.com/api/token"
    private const val LEGACY_TOKEN_URL =
        "https://open.spotify.com/get_access_token?reason=transport&productType=web_player"
    private const val SERVER_TIME_URL = "https://open.spotify.com/api/server-time"
    private const val CLIENT_TOKEN_URL = "https://clienttoken.spotify.com/v1/clienttoken"
    private const val ORIGIN = "https://open.spotify.com"
    private const val DESKTOP_UA =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/150.0.0.0 Safari/537.36"

    /** Web player's /api/token TOTP parameters (HMAC-SHA1, 6 digits, 30 s). */
    private const val TOTP_SECRET = ",7/*F(\"rLJ2oxaKL^f+E1xvP@N"
    private const val TOTP_VERSION = 61
    private const val TOTP_PERIOD_SECONDS = 30L
    private const val TOTP_MODULUS = 1_000_000

    /** Web client credentials clienttoken.spotify.com grants tokens to. */
    const val WEB_CLIENT_ID = "d8a5ed958d274c2e8ee717e6a4b0971d"
    private const val WEB_CLIENT_VERSION = "1.3.8.509.g26b6eac7300d"

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    /**
     * Mints a logged-in web access token for [spDc]. Returns null when Spotify refused the cookie
     * or could not be reached. Blocking: call from an IO thread.
     */
    fun mintAccessToken(spDc: String, nowMs: Long = System.currentTimeMillis()): Token? {
        val cookie = spDc.trim().removePrefix("sp_dc=").trim()
        if (cookie.isEmpty()) return null
        val cookieHeader = "sp_dc=$cookie"
        val serverSeconds = serverTimeSeconds(cookieHeader)
        val localCode = totp(nowMs)
        val serverCode = if (serverSeconds > 0) totp(serverSeconds * 1000L) else "unavailable"
        val url = "$TOKEN_URL?reason=init&productType=web-player" +
            "&totp=$localCode&totpServer=$serverCode&totpVer=$TOTP_VERSION"
        val primary = getJson(url, cookieHeader, tag = "api-token")
        parseToken(primary, nowMs)?.let { return it }

        val fallback = getJson(LEGACY_TOKEN_URL, cookieHeader, tag = "get-access-token")
        return parseToken(fallback, nowMs)
    }

    /**
     * Mints the `client-token` header Spotify's GraphQL and spclient calls expect. Blocking: call
     * from an IO thread.
     */
    fun mintClientToken(
        clientId: String = WEB_CLIENT_ID,
        deviceId: String = UUID.randomUUID().toString(),
        nowMs: Long = System.currentTimeMillis(),
    ): ClientToken? {
        val id = clientId.ifBlank { WEB_CLIENT_ID }
        val payload = buildJsonObject {
            putJsonObject("client_data") {
                put("client_version", WEB_CLIENT_VERSION)
                put("client_id", id)
                putJsonObject("js_sdk_data") {
                    put("device_brand", "unknown")
                    put("device_model", "unknown")
                    put("os", "windows")
                    put("os_version", "NT 10.0")
                    put("device_id", deviceId)
                    put("device_type", "computer")
                }
            }
        }.toString().toByteArray(Charsets.UTF_8)
        val request = Request.Builder()
            .url(CLIENT_TOKEN_URL)
            // ByteArray overload keeps the bare "application/json" content type clienttoken wants.
            .post(payload.toRequestBody("application/json".toMediaType()))
            .header("Accept", "application/json")
            .header("User-Agent", DESKTOP_UA)
            .build()
        val body = runCatching {
            Http.client.newCall(request).execute().use { response ->
                if (response.isSuccessful) response.body?.string() else null
            }
        }.getOrNull() ?: return null
        return parseClientToken(body, nowMs)
    }

    /** The six-digit TOTP for [millis], as the Web Player computes it. */
    fun totp(millis: Long): String {
        val counter = millis / 1000L / TOTP_PERIOD_SECONDS
        val message = ByteArray(8)
        var value = counter
        for (index in 7 downTo 0) {
            message[index] = (value and 0xff).toByte()
            value = value shr 8
        }
        val mac = Mac.getInstance("HmacSHA1")
        mac.init(SecretKeySpec(totpKey(), "HmacSHA1"))
        val digest = mac.doFinal(message)
        val offset = digest[19].toInt() and 0x0f
        val binary = ((digest[offset].toInt() and 0x7f) shl 24) or
            ((digest[offset + 1].toInt() and 0xff) shl 16) or
            ((digest[offset + 2].toInt() and 0xff) shl 8) or
            (digest[offset + 3].toInt() and 0xff)
        return (binary % TOTP_MODULUS).toString().padStart(6, '0')
    }

    /** Parses an `/api/token` or `/get_access_token` body into a usable logged-in token. */
    internal fun parseToken(body: String?, nowMs: Long): Token? {
        if (body.isNullOrBlank()) return null
        val root = runCatching { json.parseToJsonElement(body).jsonObject }.getOrNull() ?: return null
        if (root["isAnonymous"]?.jsonPrimitive?.booleanOrNull == true) return null
        val token = root["accessToken"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() } ?: return null
        val expiry = root["accessTokenExpirationTimestampMs"]?.jsonPrimitive?.longOrNull
            ?.takeIf { it > nowMs }
            ?: jwtExpiryMs(token)
            ?: (nowMs + 3_600_000L)
        val clientId = root["clientId"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
        return Token(token, expiry, clientId)
    }

    /** Parses a `clienttoken.spotify.com` response. */
    internal fun parseClientToken(body: String?, nowMs: Long): ClientToken? {
        if (body.isNullOrBlank()) return null
        val root = runCatching { json.parseToJsonElement(body).jsonObject }.getOrNull() ?: return null
        if (root["response_type"]?.jsonPrimitive?.contentOrNull != "RESPONSE_GRANTED_TOKEN_RESPONSE") return null
        val granted = root["granted_token"] as? JsonObject ?: return null
        val token = granted["token"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() } ?: return null
        val expiresSeconds = granted["expires_after_seconds"]?.jsonPrimitive?.longOrNull?.takeIf { it > 0 } ?: 3600L
        val refreshSeconds = granted["refresh_after_seconds"]?.jsonPrimitive?.longOrNull?.takeIf { it > 0 } ?: expiresSeconds
        val expiresAt = nowMs + expiresSeconds * 1000L
        val refreshAt = nowMs + refreshSeconds * 1000L
        return ClientToken(token, expiresAt, refreshAt)
    }

    private fun totpKey(): ByteArray {
        val joined = TOTP_SECRET.mapIndexed { index, char ->
            (char.code xor (index % 33 + 9)).toString()
        }.joinToString("")
        return joined.toByteArray(Charsets.UTF_8)
    }

    private fun jwtExpiryMs(token: String): Long? {
        val parts = token.split('.')
        if (parts.size != 3) return null
        return runCatching {
            val decoded = Base64.getUrlDecoder().decode(parts[1])
            val exp = json.parseToJsonElement(String(decoded, Charsets.UTF_8)).jsonObject["exp"]?.jsonPrimitive?.longOrNull
            exp?.takeIf { it > 0 }?.times(1000L)
        }.getOrNull()
    }

    private fun serverTimeSeconds(cookieHeader: String): Long {
        val root = getJson(SERVER_TIME_URL, cookieHeader, tag = "server-time") ?: return 0L
        return runCatching {
            json.parseToJsonElement(root).jsonObject["serverTime"]?.jsonPrimitive?.longOrNull ?: 0L
        }.getOrDefault(0L)
    }

    private fun getJson(url: String, cookieHeader: String, tag: String): String? {
        val request = Request.Builder()
            .url(url)
            .header("Cookie", cookieHeader)
            .header("User-Agent", DESKTOP_UA)
            .header("Accept", "application/json, text/plain, */*")
            .header("Accept-Language", "en-US,en;q=0.9")
            .header("Referer", "$ORIGIN/")
            .header("Origin", ORIGIN)
            .header("Sec-Fetch-Dest", "empty")
            .header("Sec-Fetch-Mode", "cors")
            .header("Sec-Fetch-Site", "same-origin")
            .header("app-platform", "WebPlayer")
            .build()
        return runCatching {
            Http.client.newCall(request).execute().use { response ->
                val text = response.body?.string().orEmpty()
                if (response.isSuccessful && text.isNotBlank()) text else null
            }
        }.onFailure { com.meth.music.data.DebugLog.w("SpotifyWebAuth", "$tag failed: ${it.message}") }.getOrNull()
    }
}
