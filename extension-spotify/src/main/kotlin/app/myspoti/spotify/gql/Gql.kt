// Myspoti (https://github.com/kota-zo/myspoti), GPL-3.0.
// Kilex Music keeps only the page-free part of Myspoti's gql/Gql.kt here: the operation table,
// the error rules and the Gql contract. The Web Player page bridge is not brought in; Kilex
// Music sends the queries itself with BitChord's token (com.meth.music.data.spotify.SpotifyGql).
package app.myspoti.spotify.gql

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

class GqlException(val operation: String, message: String) : Exception("$operation: $message")

/** Persisted GraphQL operations of the Web Player: name -> hash. */
class GqlOps(private val hashes: Map<String, String>) {
    fun hash(name: String): String = hashes[name] ?: throw GqlException(name, "unknown operation")
    val names: Set<String> get() = hashes.keys

    companion object {
        fun bundled(): GqlOps = GqlOps(BUNDLED_GQL_OPS)
    }
}

/** Where the current operation table comes from (it can change while the app runs). */
interface OpsSource { val ops: GqlOps }

/** Runs a persisted GraphQL operation and returns the whole `{data: ...}` response. */
interface Gql {
    suspend fun query(name: String, variables: JsonObject): JsonElement
}

/**
 * Operations that change something: not replayed when their outcome is unknown, and any error fails them.
 * A few of the Web Player's own are capitalised (`SetItemsStateInWhatsNewFeed`).
 */
fun isMutation(name: String): Boolean =
    Regex("^(add|remove|move|update|delete|set|Set|create|follow|unfollow|pin|unpin|edit|save|ban|unban|clear)[A-Z]").containsMatchIn(name)

/**
 * Throws when [response] reports a failure: errors without data for a read, any error or
 * no data at all for a mutation, where partial data would otherwise pass for a success.
 */
fun checkErrors(name: String, response: JsonElement) {
    val obj = response as? JsonObject ?: return
    val errors = (obj["errors"] as? JsonArray)?.takeIf { it.isNotEmpty() }
    val data = obj["data"]?.takeIf { it !is JsonNull } as? JsonObject
    val failed = if (isMutation(name)) errors != null || data == null
    else errors != null && data == null
    if (!failed) return
    val message = runCatching { errors!!.first().jsonObject["message"]!!.jsonPrimitive.content }.getOrDefault("no result")
    throw GqlException(name, message)
}
