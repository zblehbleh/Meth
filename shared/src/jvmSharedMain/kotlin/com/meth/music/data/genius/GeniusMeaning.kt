/*
 * Kilex Music — adapted from Myspoti's GeniusMeaning (https://github.com/kota-zo/myspoti),
 * Copyright © Myspoti authors and contributors. GPL-3.0; see LICENSE and THIRD_PARTY_NOTICES.md.
 */
package com.meth.music.data.genius

import com.meth.music.data.Http
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import okhttp3.Request
import java.text.Normalizer
import java.util.concurrent.TimeUnit

/**
 * What a song means, from Genius: the story of the song and the explanations written on its
 * lines. Read from the JSON genius.com's own pages use — a song search, then the song and its
 * notes — so it needs no key. The last few songs asked for are kept in memory.
 */
object GeniusMeaning {
    /** One line's explanation; [url] is its own page on Genius (empty when Genius gave none). */
    data class Note(val fragment: String, val explanation: String, val votes: Int = 0, val url: String = "")

    data class Meaning(val url: String, val title: String, val artist: String, val about: String?, val notes: List<Note>) {
        val isEmpty: Boolean get() = about.isNullOrBlank() && notes.isEmpty()
    }

    private const val BASE = "https://genius.com/api"
    private const val KEEP = 16
    private val json = Json { ignoreUnknownKeys = true }
    private val http by lazy { Http.client.newBuilder().callTimeout(12, TimeUnit.SECONDS).build() }

    /** title|artist → the meaning, or null when Genius has none (not asked again this session). */
    private val recent = java.util.Collections.synchronizedMap(
        object : LinkedHashMap<String, Meaning?>(KEEP, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Meaning?>?) = size > KEEP
        },
    )

    /** Already looked up: the meaning, or null for "Genius has none". Not looked up: false. */
    fun isKnown(title: String, artist: String): Boolean = recent.containsKey(key(title, artist))
    fun cached(title: String, artist: String): Meaning? = recent[key(title, artist)]

    /** null: no song on Genius matches, or it says nothing about it. Throws when Genius can't be reached. */
    suspend fun find(title: String, artist: String): Meaning? = withContext(Dispatchers.IO) {
        val k = key(title, artist)
        if (recent.containsKey(k)) return@withContext recent[k]
        val cleanTitle = clean(title)
        val artists = artist.split(',', '&').map { norm(it) }.filter { it.isNotBlank() }
        val q = "$cleanTitle ${artist.substringBefore(',')}"
        val hits = get("$BASE/search/song?per_page=5&q=${java.net.URLEncoder.encode(q, "UTF-8")}")
            ?.obj("response")?.get("sections")?.jsonArray?.firstOrNull()?.jsonObject?.get("hits")?.jsonArray.orEmpty()
        // The right song: one of its artists, and its title (without "feat." / "Remastered" asides).
        val song = hits.map { it.jsonObject.obj("result") }.firstOrNull { r ->
            r ?: return@firstOrNull false
            val names = norm(r.str("artist_names").orEmpty())
            val t = norm(clean(r.str("title").orEmpty()))
            val wanted = norm(cleanTitle)
            artists.any { names.contains(it) } && (t == wanted || t.startsWith(wanted) || wanted.startsWith(t))
        } ?: run { recent[k] = null; return@withContext null }
        val id = song.str("id") ?: run { recent[k] = null; return@withContext null }
        val meaning = coroutineScope {
            val about = async {
                get("$BASE/songs/$id?text_format=plain")?.obj("response")?.obj("song")?.obj("description")?.str("plain")
            }
            val notes = async {
                get("$BASE/referents?song_id=$id&text_format=plain&per_page=50")?.obj("response")?.get("referents")?.jsonArray.orEmpty()
                    .mapNotNull { e ->
                        val r = e.jsonObject
                        val fragment = r.str("fragment")?.trim().orEmpty()
                        // The best liked explanation of the line; one voted down is never shown.
                        val best = r["annotations"]?.jsonArray.orEmpty().map { it.jsonObject }
                            .map { a -> Triple(a.obj("body")?.str("plain")?.trim().orEmpty(), a.str("votes_total")?.toIntOrNull() ?: 0, a.str("url").orEmpty()) }
                            .filter { (body, votes) -> body.isNotBlank() && body != "?" && votes >= 0 }
                            .maxByOrNull { it.second }
                        if (fragment.isBlank() || best == null) null
                        else Note(fragment, best.first, best.second, best.third.ifBlank { r.str("url").orEmpty() })
                    }
            }
            Meaning(
                url = song.str("url").orEmpty(),
                title = song.str("title").orEmpty(),
                artist = song.str("artist_names").orEmpty(),
                about = about.await()?.trim()?.takeIf { it.isNotBlank() && it != "?" },
                notes = notes.await(),
            )
        }.takeUnless { it.isEmpty }
        recent[k] = meaning
        meaning
    }

    /**
     * Which note explains each lyric line, by line index: a line is explained when its words are
     * inside a note's lyric fragment, or (for a long enough fragment) the other way round.
     * Several notes on one line: the most liked.
     */
    fun notesByLine(meaning: Meaning, lines: List<String>): Map<Int, Note> {
        val fragments = meaning.notes.map { squash(it.fragment) }
        val out = HashMap<Int, Note>()
        lines.forEachIndexed { i, line ->
            val l = squash(line)
            if (l.length < 8) return@forEachIndexed
            val n = fragments.indices.filter { j -> fragments[j].let { f -> f.contains(l) || (f.length >= 8 && l.contains(f)) } }
                .maxByOrNull { meaning.notes[it].votes } ?: return@forEachIndexed
            out[i] = meaning.notes[n]
        }
        return out
    }

    private fun get(url: String): JsonObject? {
        val request = Request.Builder().url(url)
            .header("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/130.0 Mobile Safari/537.36")
            .header("Accept", "application/json").build()
        http.newCall(request).execute().use { r ->
            if (!r.isSuccessful) {
                if (r.code == 404) return null
                error("Genius ${r.code}")
            }
            return json.parseToJsonElement(r.body.string()).jsonObject
        }
    }

    private fun key(title: String, artist: String) = "$title|$artist"
    private fun JsonObject.obj(name: String): JsonObject? = this[name] as? JsonObject
    private fun JsonObject.str(name: String): String? = (this[name] as? JsonPrimitive)?.contentOrNull
    private fun JsonArray?.orEmpty(): List<JsonElement> = this ?: emptyList()

    /** The title without its asides: "(feat. …)", "- Remastered 2011", "[Live]". */
    internal fun clean(title: String) = title
        .replace(Regex("""\s*[(\[](feat|ft|with|prod)[^)\]]*[)\]]""", RegexOption.IGNORE_CASE), "")
        .replace(Regex("""\s+-\s+.*(remaster|version|edit|live|mix|mono|stereo).*$""", RegexOption.IGNORE_CASE), "")
        .trim()

    /** Lower case, no accents, letters and digits only: "Beyoncé" and "beyonce" match. */
    private fun norm(s: String) = Normalizer.normalize(s, Normalizer.Form.NFD)
        .replace(Regex("\\p{Mn}+"), "").lowercase().replace(Regex("[^\\p{L}\\p{N}]+"), "")

    private fun squash(s: String) = norm(s)
}
