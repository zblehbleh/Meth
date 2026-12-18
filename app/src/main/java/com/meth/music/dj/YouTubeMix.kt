package com.meth.music.dj

import android.net.Uri
import android.util.Log
import com.meth.music.data.Http
import com.meth.music.data.YtMusicRepository
import com.meth.music.data.model.Song
import com.meth.music.data.model.WatchTarget
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.Request
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/**
 * METH: a Mix made by YouTube Music itself, the one its app's "Create a radio" makes: a real mix
 * that YouTube keeps fresh, saved to the Library like any of its mixes.
 *
 * YouTube names such a mix by its recipe: `RDAT`, then the tune choices, then each artist's
 * Google Knowledge Graph id, then `E` (worked out from the Android app; see the gist by
 * toasterofbread and our own tests). The Knowledge Graph ids come from Wikidata, which lists
 * them for nearly every artist (Diamond Platnumz is `/m/0wyylr2`, Kabza De Small `/g/11fqctt9w7`).
 * Mix's own choices are YouTube's: variety, discovery, popular / deep cuts / new, and the moods.
 *
 * Only artists: a mix with a song, a playlist or Liked Songs in it stays our own (see [LivingMixes]).
 */
object YouTubeMix {

    /** artist name (lowercased) → Knowledge Graph id, or "" when Wikidata has none. */
    private val ids = ConcurrentHashMap<String, String>()

    /** YouTube's id for this mix, or null when it can't make it (not all artists, or one unknown). */
    suspend fun idFor(seeds: List<CustomMix.Seed>, settings: CustomMix.Settings): String? {
        if (seeds.isEmpty() || seeds.size > MAX_ARTISTS || seeds.any { !it.isArtist || it.isLikes }) return null
        val mids = coroutineScope { seeds.map { async { knowledgeId(it.name) } }.awaitAll() }
        if (mids.any { it == null }) return null
        return build(mids.filterNotNull(), modifiers(settings))
    }

    /** The mix's songs as YouTube plays them now; empty when YouTube won't make it. */
    suspend fun songs(id: String): List<Song> =
        YtMusicRepository.watchQueue(WatchTarget(playlistId = id)).getOrNull().orEmpty()

    /** Saves the mix to the account's Library. */
    suspend fun save(id: String): Boolean = YtMusicRepository.setSaved(id, true).isSuccess

    /** Whether [browseId] (or a playlist id) is one of these mixes, so the Library can call it a Mix. */
    fun isYouTubeMix(id: String?): Boolean = id != null && id.removePrefix("VL").startsWith("RDAT")

    // ── The recipe ───────────────────────────────────────────────────────────

    /** In YouTube's own order: mood, then popular/deep/new, then discovery, then variety. */
    internal fun modifiers(settings: CustomMix.Settings): String = buildString {
        val f = settings.filters
        when {
            CustomMix.Filter.PUMP_UP in f -> append("mY")
            CustomMix.Filter.CHILL in f -> append("mX")
            CustomMix.Filter.UPBEAT in f -> append("mb")
            CustomMix.Filter.DOWNBEAT in f -> append("mc")
            CustomMix.Filter.FOCUS in f -> append("ma")
        }
        when {
            CustomMix.Filter.POPULAR in f -> append("pY")
            CustomMix.Filter.DEEP_CUTS in f -> append("pX")
            CustomMix.Filter.NEW_RELEASES in f -> append("dX")
        }
        when (settings.discovery) {
            CustomMix.Discovery.FAMILIAR -> append("iY")
            CustomMix.Discovery.DISCOVER -> append("iX")
            CustomMix.Discovery.BLEND -> Unit
        }
        when (settings.variety) {
            CustomMix.Variety.LOW -> append("rX")
            CustomMix.Variety.HIGH -> append("rZ")
            CustomMix.Variety.MEDIUM -> Unit
        }
    }

    /**
     * `RDAT` + [modifiers] + the artists + `E`. The first artist is written `a…`, the others `I…`;
     * a Knowledge Graph id loses its `/g/` or `/m/`. One older (`/m/`) artist alone with no
     * choices ends `Ez`, as YouTube's own app writes it (plain `E` plays someone else's radio).
     */
    internal fun build(mids: List<String>, modifiers: String): String {
        val cores = mids.map { it.substringAfterLast('/') }
        val body = cores.mapIndexed { i, core -> (if (i == 0) "a" else "I") + core }.joinToString("")
        val end = if (cores.size == 1 && modifiers.isEmpty() && mids[0].startsWith("/m/")) "Ez" else "E"
        return "RDAT$modifiers$body$end"
    }

    // ── Knowledge Graph ids, from Wikidata ───────────────────────────────────

    private suspend fun knowledgeId(name: String): String? {
        val key = name.trim().lowercase(Locale.ROOT)
        ids[key]?.let { return it.ifEmpty { null } }
        val found = withContext(Dispatchers.IO) { runCatching { lookUp(name) }.getOrNull() } ?: return null
        ids[key] = found
        return found.ifEmpty { null }
    }

    /** The id of the musician called [name] ("" when Wikidata knows none); null when it couldn't be asked. */
    private fun lookUp(name: String): String? {
        val search = get(
            "https://www.wikidata.org/w/api.php?action=wbsearchentities&type=item&language=en&format=json&limit=7&search=" +
                Uri.encode(name),
        ) ?: return null
        val hits = Json.parseToJsonElement(search).jsonObject["search"]?.jsonArray.orEmpty().map { it.jsonObject }
        // A musician of that name, before anything else so named (a film, a place).
        val ranked = hits.filter { MUSIC.containsMatchIn(it.str("description").orEmpty()) } +
            hits.filterNot { MUSIC.containsMatchIn(it.str("description").orEmpty()) }
        for (hit in ranked.take(3)) {
            val qid = hit.str("id") ?: continue
            val entity = get("https://www.wikidata.org/wiki/Special:EntityData/$qid.json") ?: continue
            val claims = Json.parseToJsonElement(entity).jsonObject["entities"]?.jsonObject?.get(qid)
                ?.jsonObject?.get("claims")?.jsonObject ?: continue
            val mid = listOf("P2671", "P646").firstNotNullOfOrNull { property ->
                claims[property]?.jsonArray?.firstOrNull()?.jsonObject?.get("mainsnak")?.jsonObject
                    ?.get("datavalue")?.jsonObject?.get("value")?.jsonPrimitive?.content
            }
            if (mid != null && (mid.startsWith("/g/") || mid.startsWith("/m/"))) return mid
        }
        Log.i(TAG, "no Knowledge Graph id for $name")
        return ""
    }

    private fun get(url: String): String? {
        val request = Request.Builder().url(url).header("User-Agent", USER_AGENT).build()
        return Http.client.newCall(request).execute().use { if (it.isSuccessful) it.body?.string() else null }
    }

    private fun JsonObject.str(name: String): String? = this[name]?.jsonPrimitive?.content

    private val MUSIC = Regex(
        "singer|rapper|musician|music|DJ|producer|band|group|duo|songwriter|composer|artist|vocalist|choir",
        RegexOption.IGNORE_CASE,
    )
    private const val USER_AGENT = "METH-Music/1.0 (Android music player)"
    private const val TAG = "MethYouTubeMix"
    /** YouTube's own builder takes up to 30 artists. */
    private const val MAX_ARTISTS = 30
}
