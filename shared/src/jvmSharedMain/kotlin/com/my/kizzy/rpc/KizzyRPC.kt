/*
 *
 *  ******************************************************************
 *  *  * Copyright (C) 2022
 *  *  * KizzyRPC.kt is part of Kizzy
 *  *  *  and can not be copied and/or distributed without the express
 *  *  * permission of yzziK(Vaibhav)
 *  *  *****************************************************************
 *
 *
 */

package com.my.kizzy.rpc

import com.my.kizzy.gateway.DiscordWebSocket
import com.my.kizzy.gateway.entities.presence.Activity
import com.my.kizzy.gateway.entities.presence.Assets
import com.my.kizzy.gateway.entities.presence.Metadata
import com.my.kizzy.gateway.entities.presence.Presence
import com.my.kizzy.gateway.entities.presence.Timestamps
import com.meth.music.data.Http
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.patch
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

internal data class DiscordSpotifyConnection(val id: String, val showsActivity: Boolean?)

/** The Spotify entry in Discord's `GET /users/@me/connections` answer, or null. */
internal fun parseSpotifyConnection(text: String): DiscordSpotifyConnection? {
    val items = runCatching {
        Json { ignoreUnknownKeys = true }.parseToJsonElement(text).jsonArray
    }.getOrNull() ?: return null
    val spotify = items.firstOrNull {
        it.jsonObject["type"]?.jsonPrimitive?.contentOrNull == "spotify"
    }?.jsonObject ?: return null
    val id = spotify["id"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() } ?: return null
    return DiscordSpotifyConnection(id, spotify["show_activity"]?.jsonPrimitive?.booleanOrNull)
}

/**
 * METH: Discord's Settings → Connected Apps → Spotify switch ("Display Spotify as your status").
 *
 * This is the same web-client call Discord makes: `GET /users/@me/connections` finds the
 * linked Spotify connection and its current flag, and `PATCH
 * /users/@me/connections/spotify/{id}` changes `show_activity`. The write is read back before it
 * is accepted so a rejected update cannot make METH believe the profile changed. Spotify listens
 * and Spotify history are a separate feature and are unaffected.
 */
internal class DiscordSpotifyActivity(
    private val token: String,
    private val userAgent: String = "Discord-Android/314013;RNA",
    private val superProperties: String? = null,
) {
    private val client = HttpClient(OkHttp) {
        engine { preconfigured = Http.transportClient }
    }

    fun close() = client.close()

    private fun io.ktor.client.request.HttpRequestBuilder.apiHeaders() {
        header("Authorization", token)
        header("User-Agent", userAgent)
        if (!superProperties.isNullOrBlank()) header("X-Super-Properties", superProperties)
    }

    suspend fun read(): DiscordSpotifyConnection? {
        val response = client.get(CONNECTIONS) { apiHeaders() }
        if (response.status.value !in 200..299) return null
        return parseSpotifyConnection(response.bodyAsText())
    }

    /** Returns the previous show_activity value, or null when there is no Spotify connection. */
    suspend fun set(show: Boolean): Result<Boolean?> = runCatching {
        val before = read() ?: return@runCatching null
        if (before.showsActivity == show) return@runCatching before.showsActivity
        val response = client.patch(connection(before.id)) {
            apiHeaders()
            header("Content-Type", "application/json")
            setBody("""{"show_activity":$show}""")
        }
        if (response.status.value !in 200..299) {
            error("Discord connection update failed: HTTP ${response.status.value}")
        }
        val body = response.bodyAsText()
        val updated = parseUpdated(body)
        if (updated?.id == before.id && updated.showsActivity == show) return@runCatching before.showsActivity
        val now = runCatching { read() }.getOrNull()
        if (now == null) {
            // A 2xx answer that does not carry the new flag is ambiguous; do
            // not claim the profile changed until Discord confirms it.
            error("Discord did not confirm Spotify activity ${if (show) "on" else "off"}")
        }
        if (now.id != before.id || now.showsActivity != show) {
            error("Discord did not switch Spotify activity ${if (show) "on" else "off"}")
        }
        before.showsActivity
    }

    companion object {
        private const val CONNECTIONS = "https://discord.com/api/v9/users/@me/connections"

        private fun connection(id: String) =
            "$CONNECTIONS/spotify/${java.net.URLEncoder.encode(id, "UTF-8").replace("+", "%20")}"

        /** PATCH answers with one connection object; older API versions wrap it in an array. */
        internal fun parseUpdated(text: String): DiscordSpotifyConnection? {
            val trimmed = text.trim()
            if (trimmed.isEmpty()) return null
            val item = runCatching { Json { ignoreUnknownKeys = true }.parseToJsonElement(trimmed) }.getOrNull()
                ?: return null
            val array = when (item) {
                is kotlinx.serialization.json.JsonArray -> item
                is kotlinx.serialization.json.JsonObject -> kotlinx.serialization.json.JsonArray(listOf(item))
                else -> return null
            }
            val spotify = array.firstOrNull {
                val o = it as? kotlinx.serialization.json.JsonObject ?: return@firstOrNull false
                o["type"]?.jsonPrimitive?.contentOrNull == "spotify"
            }?.jsonObject ?: return null
            val id = spotify["id"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() } ?: return null
            return DiscordSpotifyConnection(id, spotify["show_activity"]?.jsonPrimitive?.booleanOrNull)
        }
    }
}

/**
 * Modified by Zion Huang
 */
open class KizzyRPC(
    private val token: String,
    os: String = "Android",
    browser: String = "Discord Android",
    device: String = "Generic Android Device",
    private val userAgent: String = "Discord-Android/314013;RNA",
    private val superPropertiesBase64: String? = null,
    onStatus: (String) -> Unit = {},
) {
    private val discordWebSocket = DiscordWebSocket(
        token = token,
        os = os,
        browser = browser,
        device = device,
        userAgent = userAgent,
        onStatus = onStatus,
    )
    private val discordApiClient = HttpClient(OkHttp) {
        engine { preconfigured = Http.transportClient }
    }

    fun closeRPC() {
        discordWebSocket.close()
        discordApiClient.close()
    }

    /**
     * Tells the gateway that conditions have changed and it is worth trying
     * again now — a network coming back, typically.
     *
     * Connects if nothing is connected, and cuts short a reconnect backoff that
     * has climbed while there was no network to reconnect over.
     */
    fun wakeUp() {
        discordWebSocket.connect()
        discordWebSocket.retryNow()
    }

    /**
     * Clears the card by publishing a presence with no activities.
     *
     * Routed through the socket's own clear rather than sent as a plain presence
     * so that it becomes the payload a later reconnect replays: otherwise the
     * last *song* stays queued, and a socket that dropped while paused comes
     * back advertising a track that stopped minutes ago.
     */
    open suspend fun close() {
        discordWebSocket.clearActivity()
    }

    suspend fun setActivity(
        name: String,
        state: String?,
        stateUrl: String? = null,
        details: String?,
        detailsUrl: String? = null,
        largeImage: RpcImage?,
        smallImage: RpcImage?,
        largeText: String? = null,
        smallText: String? = null,
        buttons: List<Pair<String, String>>? = null,
        startTime: Long? = null,
        endTime: Long? = null,
        type: Type = Type.LISTENING,
        statusDisplayType: StatusDisplayType = StatusDisplayType.NAME,
        streamUrl: String? = null,
        applicationId: String? = null,
        status: String? = "online",
        since: Long? = null,
    ) {
        // Kicked off before the artwork is mirrored below, so a handshake the
        // push is going to need anyway overlaps the round trip to Discord's CDN
        // instead of queueing behind it. A no-op when a session is already up.
        discordWebSocket.connect()
        discordWebSocket.retryNow()

        val resolveExternal: suspend (String) -> String? = { image ->
            if (applicationId.isNullOrBlank()) {
                null
            } else {
                fetchExternalAsset(
                    client = discordApiClient,
                    applicationId = applicationId,
                    token = token,
                    imageUrl = image,
                    userAgent = userAgent,
                    superPropertiesBase64 = superPropertiesBase64,
                )
            }
        }

        val presence = run {
            val resolvedLarge = largeImage?.resolveImage(resolveExternal)
            val resolvedSmall = resolvedLarge?.let { smallImage?.resolveImage(resolveExternal) }
            val assets = if (resolvedLarge != null) {
                Assets(
                    largeImage = resolvedLarge,
                    smallImage = resolvedSmall,
                    largeText = largeText,
                    smallText = if (resolvedSmall != null) smallText else null,
                )
            } else {
                null
            }
            Presence(
                activities = listOf(
                    Activity(
                        name = name,
                        state = state,
                        stateUrl = null,
                        details = details,
                        detailsUrl = detailsUrl,
                        type = type.value,
                        statusDisplayType = statusDisplayType.value,
                        timestamps = Timestamps(startTime, endTime),
                        assets = assets,
                        buttons = buttons?.map { it.first },
                        metadata = buttons?.let { Metadata(buttonUrls = it.map { button -> button.second }) },
                        applicationId = applicationId?.takeIf { it.isNotBlank() },
                        url = streamUrl,
                    ),
                ),
                afk = true,
                since = since,
                status = status ?: "online",
            )
        }
        discordWebSocket.sendActivity(presence)
    }

    enum class Type(val value: Int) {
        PLAYING(0),
        STREAMING(1),
        LISTENING(2),
        WATCHING(3),
        COMPETING(5),
    }

    enum class StatusDisplayType(val value: Int) {
        NAME(0),
        STATE(1),
        DETAILS(2),
    }

    /**
     * METH: turns Discord's "Display Spotify as your status" on the account's linked
     * Spotify connection on or off. Returns the connection's previous show_activity,
     * or null when the account has no Spotify connection. Changing this only changes
     * Discord's copy of the status; Spotify history is unaffected.
     */
    suspend fun setSpotifyConnectionActivity(show: Boolean): Result<Boolean?> =
        Companion.setSpotifyConnectionActivity(token, show, userAgent, superPropertiesBase64)

    companion object {
        /** METH: same call as [setSpotifyConnectionActivity] for callers without a gateway socket. */
        suspend fun setSpotifyConnectionActivity(
            token: String,
            show: Boolean,
            userAgent: String = "Discord-Android/314013;RNA",
            superPropertiesBase64: String? = null,
        ): Result<Boolean?> {
            val api = DiscordSpotifyActivity(token, userAgent, superPropertiesBase64)
            return try {
                api.set(show)
            } finally {
                api.close()
            }
        }

        /**
         * METH: whether the account shows its Spotify listening on its profile (a Spotify
         * connection with "Display Spotify as your status" on). Then Discord draws its own
         * Spotify card whenever Spotify plays, next to ours.
         */
        suspend fun spotifyShowsActivity(
            token: String,
            userAgent: String = "Discord-Android/314013;RNA",
            superPropertiesBase64: String? = null,
        ): Result<Boolean> = runCatching {
            val api = DiscordSpotifyActivity(token, userAgent, superPropertiesBase64)
            try {
                api.read()?.showsActivity == true
            } finally {
                api.close()
            }
        }

        suspend fun getUserInfo(
            token: String,
            userAgent: String = "Discord-Android/314013;RNA",
            superPropertiesBase64: String? = null,
        ): Result<UserInfo> = runCatching {
            val client = HttpClient(OkHttp) { engine { preconfigured = Http.transportClient } }
            try {
                val response = client.get("https://discord.com/api/v10/users/@me") {
                    header("Authorization", token)
                    header("User-Agent", userAgent)
                    if (superPropertiesBase64 != null) {
                        header("X-Super-Properties", superPropertiesBase64)
                    }
                }.bodyAsText()
                // kotlinx rather than org.json: this module is shared with the
                // desktop, which has no Android JSON on its classpath.
                val json = Json { ignoreUnknownKeys = true }
                    .parseToJsonElement(response).jsonObject
                fun field(name: String): String? =
                    json[name]?.jsonPrimitive?.contentOrNull?.takeIf { it != "null" }
                val id = field("id") ?: error("Discord returned no user id")
                val username = field("username") ?: error("Discord returned no username")
                val name = field("global_name") ?: username
                val avatarHash = field("avatar").orEmpty()
                val avatar = if (avatarHash.isNotEmpty()) {
                    "https://cdn.discordapp.com/avatars/$id/$avatarHash.png"
                } else {
                    null
                }
                UserInfo(id, username, name, avatar)
            } finally {
                client.close()
            }
        }
    }
}
