// Kilex Music. The Spotify requests below follow Melo's (https://github.com/aarush-io/melo,
// GPL-3.0, by aarush-io): data/SpotifyLibrary.kt setSaved and collection paging, and
// data/SpotifyPlaylists.kt (Playlist4 ListChanges). Credited in THIRD_PARTY_NOTICES.md.
package app.kilex.extension.spotify

import com.meth.music.data.TrackLog
import app.myspoti.spotify.ProtoMessage
import app.myspoti.spotify.parseProto
import app.myspoti.spotify.proto
import com.meth.music.data.Http
import com.meth.music.data.spotify.SpotifyLibrary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.UUID

/**
 * Kilex Music: every change to the Spotify account — likes, saved albums, followed artists and
 * playlists, and playlist edits (add, remove, rename, create, delete).
 *
 * Each change goes first Melo's way (`collection/v2/write`, Playlist4 `ListChanges`, retried
 * once on 409). When that is refused, the way Spotify's own Web Player sends it with this very
 * token (its GraphQL `addToLibrary`, `addToPlaylist`, `removeFromPlaylist`, as Myspoti does),
 * then the plain Web API. Every refusal goes to the app's log under [TAG] with Spotify's answer, so it
 * shows in the player's Copy log and in `adb logcat -s KilexSpotify`.
 */
internal object SpotifyEdits {
    const val TAG = "KilexSpotify"
    private const val SPCLIENT = "https://spclient.wg.spotify.com/"
    private const val API = "https://api.spotify.com/v1"
    private const val COLLECTION_PROTO = "application/vnd.collection-v2.spotify.proto"
    private const val PROTOBUF = "application/x-protobuf"
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    private val jsonType = "application/json; charset=utf-8".toMediaType()

    private class Refused(val code: Int, message: String) : Exception(message)

    // ---- The account ----

    private val usernameLock = Mutex()
    @Volatile private var username: String? = null

    /** The signed-in account's username, or null when Spotify didn't say. */
    suspend fun account(): String? = runCatching { username() }.onFailure { TrackLog.w(TAG, "Spotify username: ${it.message}") }.getOrNull()

    /** The signed-in account's username, asked once a session: the Web API's `me`, else the Web Player's profile. */
    private suspend fun username(): String = usernameLock.withLock {
        username?.let { return it }
        val fromApi = (getJson("$API/me", "account") as? kotlinx.serialization.json.JsonObject)
            ?.get("id")?.jsonPrimitive?.contentOrNull
        val found = fromApi ?: runCatching {
            SpotifyGql.query("profileAttributes", buildJsonObject {}).jsonObject["data"]?.jsonObject
                ?.get("me")?.jsonObject?.get("profile")?.jsonObject?.get("username")?.jsonPrimitive?.contentOrNull
        }.getOrNull()
        found?.takeIf { it.isNotBlank() }?.also { username = it } ?: throw Refused(401, "no Spotify username")
    }

    @Volatile private var product: String? = null

    /**
     * METH: whether the account is Premium (Spotify's own `product` answer), asked once a session;
     * null when Spotify didn't say.
     */
    suspend fun premium(): Boolean? {
        product?.let { return it == "premium" }
        // The Web API often refuses this sign-in's token (as for the username above), so the
        // answer Spotify's own web player asks for comes next.
        val answer = (getJson("$API/me", "account type") as? kotlinx.serialization.json.JsonObject)
            ?.get("product")?.jsonPrimitive?.contentOrNull
            ?: (getJson(PRODUCT_STATE, "account type (web player)") as? kotlinx.serialization.json.JsonObject)
                ?.let { it["type"] ?: it["catalogue"] }?.jsonPrimitive?.contentOrNull
        TrackLog.i(TAG, "account type: ${answer ?: "unknown"}")
        answer ?: return null
        product = answer
        return answer == "premium"
    }

    private const val PRODUCT_STATE = "https://spclient.wg.spotify.com/melody/v1/product_state"

    // ---- Likes and the library ----

    /** Songs into Liked Songs, or out of it. */
    suspend fun like(ids: List<String>, liked: Boolean): Boolean {
        if (ids.isEmpty()) return true
        val uris = ids.map { SpotifyRows.TRACK_PREFIX + it }
        val took = attempt("like") { collectionWrite("collection", uris, liked) } ||
            attempt("like (web player)") { libraryWrite(uris, liked) }
        if (took) likedCache = null
        return took || ids.chunked(IDS_PER_CALL).all { chunk ->
            webApi(if (liked) "PUT" else "DELETE", "$API/me/tracks", idsBody(chunk), "like (Web API)")
        }.also { if (it) likedCache = null }
    }

    /** Every liked song's id, newest first; null when Spotify didn't answer. Kept for a minute. */
    suspend fun likedIds(): List<String>? {
        likedCache?.takeIf { System.currentTimeMillis() - it.first < LIKED_CACHE_MS }?.let { return it.second }
        val ids = runCatching { collectionIds("collection").filter { it.startsWith(SpotifyRows.TRACK_PREFIX) }.map { it.removePrefix(SpotifyRows.TRACK_PREFIX) } }
            .onFailure { TrackLog.w(TAG, "liked songs: ${it.message}") }
            .getOrNull()
            // The Web Player's own list (what the Liked Songs page reads), when the cheap one is refused.
            ?: runCatching { SpotifyLibrary.tracks(SpotifyLibrary.LIKED_ID).map { it.id } }
                .onFailure { TrackLog.w(TAG, "liked songs (web player): ${it.message}") }
                .getOrNull()
            ?: return null
        likedCache = System.currentTimeMillis() to ids
        return ids
    }

    @Volatile private var likedCache: Pair<Long, List<String>>? = null

    /** For each id, whether it is liked; null when Spotify didn't answer. */
    suspend fun liked(ids: List<String>): List<Boolean>? {
        likedIds()?.toHashSet()?.let { all -> return ids.map { it in all } }
        val out = mutableListOf<Boolean>()
        for (chunk in ids.chunked(IDS_PER_CALL)) {
            val answer = getJson("$API/me/tracks/contains?ids=" + chunk.joinToString(","), "liked") as? JsonArray ?: return null
            if (answer.size != chunk.size) return null
            out += answer.map { it.jsonPrimitive.booleanOrNull == true }
        }
        return out
    }

    /** An album saved, an artist or playlist followed — or the reverse. [uri] is a spotify: uri. */
    suspend fun save(uri: String, saved: Boolean): Boolean {
        val id = uri.substringAfterLast(':')
        val method = if (saved) "PUT" else "DELETE"
        return when {
            uri.startsWith("spotify:track:") -> like(listOf(id), saved)
            uri.startsWith("spotify:album:") ->
                attempt("save album") { collectionWrite("collection", listOf(uri), saved) } ||
                    attempt("save album (web player)") { libraryWrite(listOf(uri), saved) } ||
                    webApi(method, "$API/me/albums", idsBody(listOf(id)), "save album (Web API)")
            uri.startsWith("spotify:artist:") ->
                attempt("follow artist") { collectionWrite("artist", listOf(uri), saved) } ||
                    attempt("follow artist (web player)") { libraryWrite(listOf(uri), saved) } ||
                    webApi(method, "$API/me/following?type=artist", idsBody(listOf(id)), "follow artist (Web API)")
            uri.startsWith("spotify:playlist:") ->
                attempt("save playlist") { if (saved) rootlistAdd(uri) else rootlistRemove(uri) } ||
                    attempt("save playlist (web player)") { libraryWrite(listOf(uri), saved) } ||
                    webApi(method, "$API/playlists/$id/followers", if (saved) "{}" else null, "save playlist (Web API)")
            else -> false
        }
    }

    /** The Web Player's own library write: `addToLibrary` / `removeFromLibrary`. */
    private suspend fun libraryWrite(uris: List<String>, saved: Boolean) {
        uris.chunked(IDS_PER_CALL).forEach { chunk ->
            SpotifyGql.query(if (saved) "addToLibrary" else "removeFromLibrary",
                buildJsonObject { put("libraryItemUris", JsonArray(chunk.map(::JsonPrimitive))) })
        }
    }

    private suspend fun collectionWrite(set: String, uris: List<String>, saved: Boolean) {
        val user = username()
        val now = System.currentTimeMillis() / 1000
        val body = proto {
            string(1, user)
            string(2, set)
            uris.forEach { uri ->
                message(3) {
                    string(1, uri)
                    varint(2, if (saved) now else 0)
                    varint(3, if (saved) 0 else 1)
                }
            }
            string(4, UUID.randomUUID().toString())
        }
        spclient("collection/v2/write", body, COLLECTION_PROTO)
    }

    /** Every uri in the account's [set] ("collection": songs and albums; "artist"), newest first. */
    private suspend fun collectionIds(set: String): List<String> {
        val user = username()
        val found = LinkedHashMap<String, Long>()
        var token = ""
        val seen = mutableSetOf<String>()
        while (seen.add(token)) {
            val body = proto {
                string(1, user)
                string(2, set)
                string(3, token)
                varint(4, PAGE)
            }
            val page = parseProto(spclient("collection/v2/paging", body, COLLECTION_PROTO))
            page.messages(1).forEach { item ->
                val uri = item.string(1) ?: return@forEach
                if (item.long(3) == 1L) found.remove(uri) else found[uri] = item.long(2) ?: 0
            }
            token = page.string(2).orEmpty()
            if (token.isEmpty()) break
        }
        return found.entries.sortedByDescending { it.value }.map { it.key }
    }

    // ---- Playlists ----

    /** Songs added at the end of [playlistId], in order. */
    suspend fun addToPlaylist(playlistId: String, ids: List<String>): Boolean {
        if (ids.isEmpty()) return true
        val id = playlistId.substringAfterLast(':')
        val uris = ids.map { SpotifyRows.TRACK_PREFIX + it }
        return attempt("add to playlist") { uris.chunked(ADD_CHUNK).forEach { changePlaylist(id, listOf(addOp(it))) } } ||
            attempt("add to playlist (web player)") {
            uris.chunked(ADD_CHUNK).forEach { chunk ->
                SpotifyGql.query("addToPlaylist", buildJsonObject {
                    put("playlistItemUris", JsonArray(chunk.map(::JsonPrimitive)))
                    put("playlistUri", "spotify:playlist:$id")
                    put("newPosition", buildJsonObject { put("moveType", "BOTTOM_OF_PLAYLIST"); put("fromUid", JsonNull) })
                })
            }
        } ||
            uris.chunked(ADD_CHUNK).all { chunk ->
                webApi("POST", "$API/playlists/$id/tracks", buildJsonObject { put("uris", JsonArray(chunk.map(::JsonPrimitive))) }.toString(), "add to playlist (Web API)")
            }
    }

    /** One copy of each of [ids] taken out of [playlistId]. */
    suspend fun removeFromPlaylist(playlistId: String, ids: List<String>): Boolean {
        if (ids.isEmpty()) return true
        val id = playlistId.substringAfterLast(':')
        val uris = ids.map { SpotifyRows.TRACK_PREFIX + it }
        return attempt("remove from playlist") {
            retryOnConflict {
                val (revision, rows) = rows(id)
                val chosen = uris.distinct().mapNotNull { uri -> rows.firstOrNull { it.uri == uri } }
                if (chosen.isEmpty()) return@retryOnConflict
                // Highest first, so each index still points at its row when the one before it is gone.
                val ops = chosen.sortedByDescending { it.index }.map(::removeOp)
                postChanges("playlist/v2/playlist/$id", revision, ops)
            }
        } ||
            attempt("remove from playlist (web player)") {
            val uids = rowUids(id, uris.distinct())
            if (uids.isNotEmpty()) SpotifyGql.query("removeFromPlaylist", buildJsonObject {
                put("playlistUri", "spotify:playlist:$id")
                put("uids", JsonArray(uids.map(::JsonPrimitive)))
            })
        } || webApi("DELETE", "$API/playlists/$id/tracks",
            buildJsonObject { put("tracks", JsonArray(uris.distinct().map { buildJsonObject { put("uri", it) } })) }.toString(),
            "remove from playlist (Web API)")
    }

    /** For each of [uris], the row id (uid) of its first copy in playlist [id], as the Web Player reads them. */
    private suspend fun rowUids(id: String, uris: List<String>): List<String> {
        val wanted = uris.toMutableSet()
        val found = ArrayList<String>()
        var offset = 0
        while (wanted.isNotEmpty()) {
            val content = SpotifyGql.query("fetchPlaylistContents", buildJsonObject {
                put("uri", "spotify:playlist:$id")
                put("offset", offset)
                put("limit", UID_PAGE)
                put("includeEpisodeContentRatingsV2", true)
            }).jsonObject["data"]?.jsonObject?.get("playlistV2")?.jsonObject?.get("content")?.jsonObject
                ?: throw Refused(0, "playlist $id has no content")
            val items = content["items"]?.jsonArray.orEmpty()
            items.forEach { item ->
                val row = item.jsonObject
                val uri = row["itemV2"]?.jsonObject?.get("data")?.jsonObject?.get("uri")?.jsonPrimitive?.contentOrNull
                val uid = row["uid"]?.jsonPrimitive?.contentOrNull
                if (uri != null && uid != null && wanted.remove(uri)) found += uid
            }
            offset += items.size
            val total = content["totalCount"]?.jsonPrimitive?.contentOrNull?.toIntOrNull() ?: offset
            if (items.isEmpty() || offset >= total) break
        }
        return found
    }

    /** [playlistId] renamed to [name] (1 to 100 characters). */
    suspend fun rename(playlistId: String, name: String): Boolean {
        val clean = name.trim().take(MAX_NAME)
        if (clean.isEmpty()) return false
        val id = playlistId.substringAfterLast(':')
        return attempt("rename playlist") { changePlaylist(id, listOf(renameOp(clean))) } ||
            webApi("PUT", "$API/playlists/$id", buildJsonObject { put("name", clean) }.toString(), "rename playlist (Web API)")
    }

    /**
     * METH: [playlistId] given the cover [jpegBase64], as Spotify's own "Change image" does: the
     * Web API's image upload (a base64 JPEG, at most 256 KB).
     */
    suspend fun cover(playlistId: String, jpegBase64: String): Boolean = withContext(Dispatchers.IO) {
        val id = playlistId.substringAfterLast(':')
        val headers = runCatching { SpotifyLibrary.authHeaders() }.getOrNull() ?: return@withContext false
        val request = Request.Builder().url("$API/playlists/$id/images")
            .put(jpegBase64.toRequestBody("image/jpeg".toMediaType()))
            .apply { headers.forEach { (key, value) -> header(key, value) } }
            .build()
        runCatching {
            Http.client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) TrackLog.w(TAG, "playlist cover: HTTP ${response.code} ${response.body?.string().orEmpty().take(300)}")
                response.isSuccessful
            }
        }.onFailure { TrackLog.w(TAG, "playlist cover: ${it.message}") }.getOrDefault(false)
    }

    /** A new playlist [name] in the account's library, first in its list, holding [ids]. Its id, or null. */
    suspend fun create(name: String, ids: List<String>): String? {
        val clean = name.trim().take(MAX_NAME).ifEmpty { return null }
        val created = runCatching {
            val reply = parseProto(spclient("playlist/v2/playlist", proto { bytes(1, renameOp(clean)) }, PROTOBUF))
            val uri = reply.string(1)?.takeIf { it.startsWith("spotify:playlist:") } ?: throw Refused(0, "no new playlist uri")
            rootlistAdd(uri, first = true)
            uri.substringAfterLast(':')
        }.onFailure { TrackLog.w(TAG, "create playlist: ${it.message}") }.getOrNull()
            ?: createWithWebApi(clean)
            ?: return null
        if (ids.isNotEmpty() && !addToPlaylist(created, ids)) TrackLog.w(TAG, "create playlist: made, but its songs weren't added")
        return created
    }

    private suspend fun createWithWebApi(name: String): String? {
        val user = runCatching { username() }.getOrNull() ?: return null
        val answer = sendJson("POST", "$API/users/$user/playlists", buildJsonObject { put("name", name); put("public", false) }.toString(), "create playlist (Web API)")
        return (answer as? kotlinx.serialization.json.JsonObject)?.get("id")?.jsonPrimitive?.contentOrNull
    }

    /** [playlistId] taken out of the account's library (deleted, for one the account made). */
    suspend fun delete(playlistId: String): Boolean {
        val id = playlistId.substringAfterLast(':')
        return attempt("delete playlist") { rootlistRemove("spotify:playlist:$id") } ||
            attempt("delete playlist (web player)") { libraryWrite(listOf("spotify:playlist:$id"), false) } ||
            webApi("DELETE", "$API/playlists/$id/followers", null, "delete playlist (Web API)")
    }

    private suspend fun changePlaylist(id: String, ops: List<ByteArray>) = retryOnConflict {
        val head = parseProto(spclientGet("playlist/v2/playlist/$id?from=0&length=0&decorate=revision,length,owner"))
        postChanges("playlist/v2/playlist/$id", head.bytes(1), ops)
    }

    private suspend fun rootlistPath() = "playlist/v2/user/${username()}/rootlist"

    private suspend fun rootlistAdd(uri: String, first: Boolean = true) = retryOnConflict {
        val path = rootlistPath()
        val head = parseProto(spclientGet("$path?decorate=revision&from=0&length=0"))
        postChanges(path, head.bytes(1), listOf(addOp(listOf(uri), first = first)))
    }

    private suspend fun rootlistRemove(uri: String) = retryOnConflict {
        val path = rootlistPath()
        var offset = 0
        while (true) {
            val page = parseProto(spclientGet("$path?decorate=revision,length&from=$offset&length=$PAGE"))
            val contents = page.message(5) ?: return@retryOnConflict
            val items = contents.messages(3)
            val start = contents.long(1)?.toInt() ?: offset
            val at = items.indexOfFirst { it.string(1) == uri }
            if (at >= 0) {
                postChanges(path, page.bytes(1), listOf(removeOp(Row(start + at, uri, null))))
                return@retryOnConflict
            }
            if (items.isEmpty() || start + items.size >= (page.long(2)?.toInt() ?: 0)) return@retryOnConflict
            offset = start + items.size
        }
    }

    private class Row(val index: Int, val uri: String, val itemId: ByteArray?)

    /** Every row of playlist [id] with its item id, and the revision they were read at. */
    private suspend fun rows(id: String): Pair<ByteArray?, List<Row>> {
        val out = ArrayList<Row>()
        var revision: ByteArray? = null
        while (true) {
            val page = parseProto(spclientGet("playlist/v2/playlist/$id?from=${out.size}&length=$ROW_PAGE&decorate=revision,length"))
            val pageRevision = page.bytes(1)
            // Changed while it was read: start again at the new revision.
            if (revision != null && pageRevision != null && !revision.contentEquals(pageRevision)) out.clear()
            revision = pageRevision ?: revision
            val contents = page.message(5)
            val start = contents?.long(1)?.toInt() ?: out.size
            val items = contents?.messages(3).orEmpty().mapIndexedNotNull { index, item ->
                item.string(1)?.let { Row(start + index, it, item.message(2)?.bytes(12)) }
            }
            out += items
            if (items.isEmpty() || out.size >= (page.long(2)?.toInt() ?: out.size)) return revision to out
        }
    }

    private suspend fun postChanges(path: String, revision: ByteArray?, ops: List<ByteArray>) {
        val user = username()
        val now = System.currentTimeMillis()
        val body = proto {
            if (revision != null) bytes(1, revision)
            message(2) {
                if (revision != null) bytes(1, revision)
                ops.forEach { bytes(2, it) }
                message(4) { string(1, user); varint(2, now) }
            }
        }
        spclient("$path/changes", body, PROTOBUF)
    }

    private suspend fun <T> retryOnConflict(block: suspend () -> T): T =
        try { block() } catch (conflict: Refused) { if (conflict.code != 409) throw conflict; block() }

    // Playlist4 ops (playlist4_external.proto): Op 1 kind, 2 add, 3 rem, 6 update_list_attributes.
    private fun addOp(uris: List<String>, first: Boolean = false): ByteArray {
        val now = System.currentTimeMillis()
        return proto {
            varint(1, OP_ADD)
            message(2) {
                uris.forEach { uri -> message(2) { string(1, uri); message(2) { varint(2, now) } } }
                varint(if (first) 5 else 4, 1)
            }
        }
    }

    private fun removeOp(row: Row) = proto {
        varint(1, OP_REM)
        message(3) {
            varint(1, row.index.toLong())
            varint(2, 1)
            message(3) {
                string(1, row.uri)
                row.itemId?.let { id -> message(2) { bytes(12, id) } }
            }
            varint(7, 1)
        }
    }

    private fun renameOp(name: String) = proto {
        varint(1, OP_UPDATE_LIST_ATTRIBUTES)
        // update_list_attributes → new_attributes → values (ListAttributes) → 1 name.
        message(6) { message(1) { message(1) { string(1, name) } } }
    }

    // ---- Sending ----

    /** Runs [block]; false (and logged) when Spotify refused it or it couldn't be sent. */
    private suspend fun attempt(what: String, block: suspend () -> Unit): Boolean =
        runCatching { block() }.onFailure { TrackLog.w(TAG, "Spotify $what: ${it.message}") }.onSuccess { TrackLog.i(TAG, "Spotify $what: done") }.isSuccess

    private suspend fun spclientGet(path: String): ByteArray = spclient(path, null, PROTOBUF)

    private suspend fun spclient(path: String, body: ByteArray?, type: String): ByteArray = withContext(Dispatchers.IO) {
        val headers = SpotifyLibrary.authHeaders()
        val request = Request.Builder().url(SPCLIENT + path)
            .apply { headers.forEach { (key, value) -> header(key, value) } }
            .header("Accept", type)
            .apply { if (body != null) post(body.toRequestBody(type.toMediaType())) else get() }
            .build()
        Http.client.newCall(request).execute().use { response ->
            val bytes = response.body?.bytes() ?: ByteArray(0)
            if (!response.isSuccessful) throw Refused(response.code, "HTTP ${response.code} ${path.substringBefore('?')} ${bytes.decodeToString().take(200)}")
            bytes
        }
    }

    /**
     * METH: a new playlist [name] and the link Spotify's own "Invite collaborators" shares
     * (`open.spotify.com/playlist/{id}?pt={token}`): whoever opens it can add songs. The grant is
     * spclient's `playlist-permission/v1/playlist/{id}/permission-grant` for CONTRIBUTOR, valid
     * 7 days, as Myspoti's web player calls make it. The playlist is also flagged collaborative
     * through the Web API, for older apps. Null when the playlist could not be made.
     */
    suspend fun sharedPlaylistInvite(name: String): String? {
        val id = create(name, emptyList()) ?: return null
        return playlistInvite(id)
    }

    /**
     * METH: an existing playlist of the account opened to friends: made collaborative, and a
     * contributor link made for it, as Spotify's own "Invite collaborators" does.
     */
    suspend fun playlistInvite(id: String): String? {
        webApi("PUT", "$API/playlists/$id", buildJsonObject { put("collaborative", true); put("public", false) }.toString(), "collaborative playlist (Web API)")
        val grant = sendJson(
            "POST", SPCLIENT + "playlist-permission/v1/playlist/$id/permission-grant",
            """{"permission":{"permissionLevel":"CONTRIBUTOR"},"ttlMs":$INVITE_TTL_MS}""", "collaborator invite",
        )
        val token = (grant as? kotlinx.serialization.json.JsonObject)?.get("token")?.jsonPrimitive?.contentOrNull
        return "https://open.spotify.com/playlist/$id" + (token?.takeIf { it.isNotBlank() }?.let { "?pt=$it" } ?: "")
    }

    /**
     * METH: the pictures of a shared playlist's people, owner first: spclient's
     * `playlist-permission/v1/playlist/{id}/permission/members` (what the Web Player's
     * PlaylistPermissionsAPI.getMembers reads), the owner and each CONTRIBUTOR. Someone the
     * answer gives no picture for is looked up on the Web API's user profile. Empty when only
     * the owner can change it.
     */
    suspend fun faces(id: String): List<String> {
        val answer = getJson(SPCLIENT + "playlist-permission/v1/playlist/$id/permission/members", "playlist members") ?: return emptyList()
        val members = mutableListOf<Pair<String, kotlinx.serialization.json.JsonObject>>()
        fun walk(element: JsonElement) {
            when (element) {
                is kotlinx.serialization.json.JsonObject -> {
                    val name = (element["username"] ?: (element["user"] as? kotlinx.serialization.json.JsonObject)?.get("username"))
                        ?.let { (it as? JsonPrimitive)?.contentOrNull }
                    if (name != null && element.containsKey("permissionLevel")) members += name to element
                    else element.values.forEach(::walk)
                }
                is JsonArray -> element.forEach(::walk)
                else -> Unit
            }
        }
        walk(answer)
        fun level(o: kotlinx.serialization.json.JsonObject) = (o["permissionLevel"] as? JsonPrimitive)?.contentOrNull.orEmpty()
        fun owner(o: kotlinx.serialization.json.JsonObject) =
            (o["isOwner"] as? JsonPrimitive)?.contentOrNull == "true" || level(o) == "OWNER"
        val people = members.distinctBy { it.first }
            .filter { (_, o) -> owner(o) || level(o) == "CONTRIBUTOR" }
            .sortedByDescending { (_, o) -> owner(o) }
        if (people.size < 2) return emptyList()
        return people.take(MAX_FACES).map { (name, o) -> pictureIn(o) ?: profilePicture(name).orEmpty() }
    }

    /** A picture url anywhere in a member's entry. */
    private fun pictureIn(element: JsonElement): String? = when (element) {
        is kotlinx.serialization.json.JsonObject -> element.entries.firstNotNullOfOrNull { (key, value) ->
            val text = (value as? JsonPrimitive)?.contentOrNull
            if (text != null && (key == "url" || key.contains("image", ignoreCase = true)) && text.startsWith("http")) text
            else if (value !is JsonPrimitive) pictureIn(value) else null
        }
        is JsonArray -> element.firstNotNullOfOrNull(::pictureIn)
        else -> null
    }

    private suspend fun profilePicture(username: String): String? =
        (getJson("$API/users/${java.net.URLEncoder.encode(username, "UTF-8")}", "profile picture") as? kotlinx.serialization.json.JsonObject)
            ?.get("images")?.let(::pictureIn)

    /**
     * METH: a Blend invitation, as the Web Player's "Invite" makes it (spclient
     * `blend-invitation/v1/generate`). The Blend itself appears once a friend joins.
     */
    suspend fun blendInvite(): String? {
        val answer = sendJson("POST", SPCLIENT + "blend-invitation/v1/generate", null, "blend invite")
        return (answer as? kotlinx.serialization.json.JsonObject)?.get("invite")?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
    }

    private fun idsBody(ids: List<String>) =
        buildJsonObject { put("ids", JsonArray(ids.map(::JsonPrimitive))) }.toString()

    /**
     * METH: Spotify's "Recommended songs" for one of your playlists (its playlist extender, as
     * Myspoti asks it): songs that fit, none of [skipIds]. From the playlist's name when it's empty.
     */
    suspend fun suggestions(playlistId: String, skipIds: List<String>, limit: Int): List<com.meth.music.extension.ExtSong> {
        val body = buildJsonObject {
            put("playlistURI", JsonPrimitive("spotify:playlist:$playlistId"))
            put("trackSkipIDs", JsonArray(skipIds.map { JsonPrimitive(it.substringAfterLast(':')) }))
            put("numResults", JsonPrimitive(limit))
        }.toString()
        val answer = sendJson("POST", "https://spclient.wg.spotify.com/playlistextender/extendp/", body, "playlist suggestions") ?: return emptyList()
        val tracks = (answer as? kotlinx.serialization.json.JsonObject)?.get("recommendedTracks") as? JsonArray ?: return emptyList()
        return tracks.mapNotNull { element ->
            val t = element as? kotlinx.serialization.json.JsonObject ?: return@mapNotNull null
            fun str(o: kotlinx.serialization.json.JsonObject?, key: String) =
                (o?.get(key) as? JsonPrimitive)?.takeIf { it.isString }?.content
            val id = str(t, "originalId")?.substringAfterLast(':') ?: str(t, "id") ?: return@mapNotNull null
            val album = t["album"] as? kotlinx.serialization.json.JsonObject
            com.meth.music.extension.ExtSong(
                id = id,
                title = str(t, "name").orEmpty(),
                artist = (t["artists"] as? JsonArray).orEmpty().mapNotNull { str(it as? kotlinx.serialization.json.JsonObject, "name") }.joinToString(", "),
                album = str(album, "name"),
                durationMs = ((t["duration"] as? JsonPrimitive)?.content?.toLongOrNull() ?: 0L).toInt(),
                imageUrl = str(album, "imageUrl") ?: str(album, "largeImageUrl"),
            )
        }.filter { it.title.isNotBlank() }
    }

    private suspend fun webApi(method: String, url: String, body: String?, what: String): Boolean =
        send(method, url, body, what) != null

    private suspend fun sendJson(method: String, url: String, body: String?, what: String): JsonElement? =
        send(method, url, body, what)?.takeIf { it.isNotBlank() }?.let { runCatching { json.parseToJsonElement(it) }.getOrNull() }

    /** The answer's text when Spotify took it (empty for no body), null when refused. */
    internal suspend fun send(method: String, url: String, body: String?, what: String): String? = withContext(Dispatchers.IO) {
        val headers = runCatching { SpotifyLibrary.authHeaders() }.getOrNull() ?: return@withContext null
        val request = Request.Builder().url(url)
            .method(method, body?.toRequestBody(jsonType) ?: if (method == "GET") null else ByteArray(0).toRequestBody(null))
            .apply { headers.forEach { (key, value) -> header(key, value) } }
            .build()
        runCatching {
            Http.client.newCall(request).execute().use { response ->
                val text = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    TrackLog.w(TAG, "$what: HTTP ${response.code} ${text.take(300)}")
                    null
                } else text
            }
        }.onFailure { TrackLog.w(TAG, "$what: ${it.message}") }.getOrNull()
    }

    internal suspend fun getJson(url: String, what: String): JsonElement? = sendJson("GET", url, null, what)

    private const val MAX_FACES = 5
    private const val OP_ADD = 2L
    private const val OP_REM = 3L
    private const val OP_UPDATE_LIST_ATTRIBUTES = 6L
    /** Web API limit for likes and saves. */
    private const val IDS_PER_CALL = 50
    private const val ADD_CHUNK = 100
    private const val PAGE = 300L
    private const val ROW_PAGE = 500
    private const val UID_PAGE = 100
    private const val MAX_NAME = 100
    private const val INVITE_TTL_MS = 604_800_000L
    private const val LIKED_CACHE_MS = 60_000L
}
