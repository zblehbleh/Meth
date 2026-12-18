package com.meth.music.data.comments

import android.util.Log
import com.meth.music.data.Http
import com.meth.music.data.YtMusicRepository
import com.meth.music.data.model.SearchFilter
import com.meth.music.data.model.SearchResult
import com.meth.music.data.model.Song
import com.meth.music.ui.player.SongTalk
import com.meth.music.ui.player.TalkComment
import com.meth.music.ui.player.TalkPage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

/**
 * Meth: a song's YouTube comments, and its "moments" (comments that name a time of the song,
 * shown as it reaches that time). Ported from Myspoti's SongComments.
 *
 * Read anonymously from youtube.com's `next` (the plain WEB client): reading what the world says
 * is not a visit on the listener's history. Art tracks on YouTube Music mostly have comments
 * off, so a song with none borrows them from the artist's own video of it. Kept in memory.
 */
object SongComments {
    private val http by lazy { Http.client.newBuilder().callTimeout(TIMEOUT_MS, TimeUnit.MILLISECONDS).build() }
    private val talks = ConcurrentHashMap<String, SongTalk>()
    private val pages = ConcurrentHashMap<String, TalkPage>()
    private val clips = ConcurrentHashMap<String, String>()

    /** The talk of [song], or null when YouTube has nothing to say about it. */
    suspend fun talk(song: Song, durationMs: Long): SongTalk? {
        val id = song.videoId.takeIf(::isVideoId) ?: return null
        talks[id]?.let { return it }
        var own = watch(id)
        var ownVideo = true
        if (own == null || own.second == 0L) {
            val clip = clipOf(song)
            if (clip != null && clip != id) {
                watch(clip)?.takeIf { it.second > 0 }?.let { own = it; ownVideo = false }
            }
        }
        val (header, count, tokens) = own ?: return null
        val top = tokens.first?.let { page(it, durationMs) } ?: TalkPage(emptyList(), null)
        // A second page finds more moments: the most liked rarely name a time.
        val second = top.next?.let { page(it, durationMs) }
        // A music video has its own intro: its times are not the song's, so its moments are not shown.
        val moments = if (ownVideo) moments(top.comments + second?.comments.orEmpty()) else emptyList()
        return SongTalk(header, count, top, tokens.second, moments).also { talks[id] = it }
    }

    /** A page of comments, or a thread's replies, by [token]. */
    suspend fun page(token: String, durationMs: Long = 0): TalkPage? {
        pages[token]?.let { return it }
        val answer = ask { put("continuation", token) } ?: return null
        return Parse.page(answer, durationMs).also { if (pages.size < MAX_PAGES) pages[token] = it }
    }

    /** The timed comments worth showing: one per [MOMENT_GAP_MS] stretch, the best liked, in song order. */
    fun moments(comments: List<TalkComment>): List<TalkComment> {
        val kept = ArrayList<TalkComment>()
        comments.filter { it.atMs != null && it.text.length <= MOMENT_MAX_CHARS }
            .sortedByDescending { it.likeCount }
            .forEach { c -> if (kept.none { kotlin.math.abs(it.atMs!! - c.atMs!!) < MOMENT_GAP_MS }) kept += c }
        return kept.take(MAX_MOMENTS).sortedBy { it.atMs }
    }

    /** (count text, count, (top token, newest token)) of a video's comments panel. */
    private suspend fun watch(videoId: String): Triple<String?, Long, Pair<String?, String?>>? {
        val answer = ask { put("videoId", videoId) } ?: return null
        return Parse.watch(answer)
    }

    /** The artist's own upload of [song] (its music video), found by a YouTube Music video search. */
    private suspend fun clipOf(song: Song): String? {
        val key = "${song.title}|${song.artist}".lowercase()
        clips[key]?.let { return it.ifEmpty { null } }
        val name = song.title.substringBefore(" (").trim()
        val found = withTimeoutOrNull(MATCH_TIMEOUT_MS) {
            YtMusicRepository.search("${song.title} ${song.artist.substringBefore(",").trim()}", SearchFilter.VIDEOS).getOrNull().orEmpty()
                .mapNotNull { (it as? SearchResult.Track)?.song ?: (it as? SearchResult.TopTrack)?.song }
                .take(6)
                .firstOrNull { it.title.contains(name, ignoreCase = true) }
                ?.videoId
        }
        clips[key] = found.orEmpty()
        return found
    }

    private suspend fun ask(fill: JSONObject.() -> Unit): JSONObject? = withTimeoutOrNull(TIMEOUT_MS) {
        try {
            withContext(Dispatchers.IO) {
                val body = JSONObject()
                    .put("context", JSONObject().put("client", JSONObject()
                        .put("clientName", "WEB").put("clientVersion", WEB_CLIENT_VERSION)
                        .put("hl", java.util.Locale.getDefault().language)))
                    .apply(fill).toString()
                val req = Request.Builder().url("https://www.youtube.com/youtubei/v1/next?prettyPrint=false")
                    .post(body.toRequestBody("application/json".toMediaType()))
                    .header("User-Agent", UA)
                    .header("Origin", "https://www.youtube.com")
                    .header("X-YouTube-Client-Name", "1")
                    .header("X-YouTube-Client-Version", WEB_CLIENT_VERSION)
                    .build()
                http.newCall(req).execute().use { r ->
                    if (!r.isSuccessful) throw java.io.IOException("HTTP ${r.code}")
                    JSONObject(r.body?.string().orEmpty())
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.d(TAG, "no comments answer: ${e.message}")
            null
        }
    }

    fun isVideoId(id: String) = id.length == 11 && id.all { it.isLetterOrDigit() || it == '_' || it == '-' }

    /** youtube.com's `next` answers: the watch page's comments panel, then pages of comment threads. */
    internal object Parse {
        fun watch(answer: JSONObject): Triple<String?, Long, Pair<String?, String?>> {
            val panel = findAll(answer, "engagementPanelSectionListRenderer").filterIsInstance<JSONObject>()
                .firstOrNull { it.optString("panelIdentifier") == "engagement-panel-comments-section" }
            val header = panel?.optJSONObject("header")?.optJSONObject("engagementPanelTitleHeaderRenderer")
            val count = header?.optJSONObject("contextualInfo")?.let(::text)?.takeIf { it.isNotBlank() }
            val sorts = header?.optJSONObject("menu")?.optJSONObject("sortFilterSubMenuRenderer")?.optJSONArray("subMenuItems")
            val tokens = objects(sorts).map { findAll(it, "continuationCommand").filterIsInstance<JSONObject>().firstOrNull()?.optString("token") }
            // Top is first, Newest second (their titles are in the listener's language).
            val top = tokens.getOrNull(0)?.takeIf { it.isNotBlank() }
                ?: panel?.let { p -> findAll(p, "continuationCommand").filterIsInstance<JSONObject>().firstOrNull()?.optString("token") }
                ?: findAll(answer, "itemSectionRenderer").filterIsInstance<JSONObject>()
                    .firstOrNull { it.optString("sectionIdentifier") == "comment-item-section" }
                    ?.let { findAll(it, "continuationCommand").filterIsInstance<JSONObject>().firstOrNull()?.optString("token") }
            val newest = tokens.getOrNull(1)?.takeIf { it.isNotBlank() }
            return Triple(count, count?.let(::compact) ?: 0L, top?.takeIf { it.isNotBlank() } to newest)
        }

        /** A comments page; [durationMs] (0 if unknown) keeps a time past the song's end from counting as a moment. */
        fun page(answer: JSONObject, durationMs: Long = 0): TalkPage {
            val entities = HashMap<String, JSONObject>()
            objects(answer.optJSONObject("frameworkUpdates")?.optJSONObject("entityBatchUpdate")?.optJSONArray("mutations")).forEach { m ->
                val p = m.optJSONObject("payload")?.optJSONObject("commentEntityPayload") ?: return@forEach
                val key = p.optString("key").ifBlank { m.optString("entityKey") }
                if (key.isNotBlank()) entities[key] = p
            }
            val items = objects(answer.optJSONArray("onResponseReceivedEndpoints")).flatMap { e ->
                val cmd = e.optJSONObject("reloadContinuationItemsCommand") ?: e.optJSONObject("appendContinuationItemsAction")
                objects(cmd?.optJSONArray("continuationItems"))
            }
            val comments = items.mapNotNull { item ->
                val thread = item.optJSONObject("commentThreadRenderer")
                val vm = thread?.optJSONObject("commentViewModel")?.optJSONObject("commentViewModel")
                    ?: item.optJSONObject("commentViewModel")
                val entity = vm?.optString("commentKey")?.let(entities::get)
                val replies = thread?.optJSONObject("replies")?.let { r ->
                    findAll(r, "continuationCommand").filterIsInstance<JSONObject>().firstOrNull()?.optString("token")?.takeIf { it.isNotBlank() }
                }
                when {
                    entity != null -> fromEntity(entity, durationMs)
                    thread?.optJSONObject("comment")?.optJSONObject("commentRenderer") != null ->
                        fromRenderer(thread.getJSONObject("comment").getJSONObject("commentRenderer"), durationMs)
                    item.optJSONObject("commentRenderer") != null -> fromRenderer(item.getJSONObject("commentRenderer"), durationMs)
                    else -> null
                }?.copy(repliesToken = replies)
            }
            // A thread's "Show more replies" sits in a continuation too, as a button.
            val next = items.lastOrNull { it.has("continuationItemRenderer") }
                ?.let { findAll(it, "continuationCommand").filterIsInstance<JSONObject>().firstOrNull()?.optString("token") }
                ?.takeIf { it.isNotBlank() }
            return TalkPage(comments, next)
        }

        private fun fromEntity(p: JSONObject, durationMs: Long): TalkComment? {
            val props = p.optJSONObject("properties") ?: return null
            val words = props.optJSONObject("content")?.optString("content").orEmpty().trim()
            if (words.isBlank()) return null
            val author = p.optJSONObject("author")
            val toolbar = p.optJSONObject("toolbar")
            val likes = toolbar?.optString("likeCountNotliked").orEmpty().trim()
            return TalkComment(
                id = props.optString("commentId").ifBlank { p.optString("key") },
                author = author?.optString("displayName").orEmpty(),
                avatar = author?.optString("avatarThumbnailUrl")?.takeIf { it.isNotBlank() },
                text = words,
                likes = likes,
                likeCount = compact(likes),
                replies = compact(toolbar?.optString("replyCount").orEmpty()),
                published = props.optString("publishedTime"),
                atMs = timeIn(words, durationMs),
                byArtist = author?.optBoolean("isCreator") == true || author?.optBoolean("isArtist") == true,
            )
        }

        private fun fromRenderer(r: JSONObject, durationMs: Long): TalkComment? {
            val words = r.optJSONObject("contentText")?.let(::text).orEmpty().trim()
            if (words.isBlank()) return null
            val likes = r.optJSONObject("voteCount")?.let(::text).orEmpty()
            val thumbs = r.optJSONObject("authorThumbnail")?.optJSONArray("thumbnails")
            return TalkComment(
                id = r.optString("commentId"),
                author = r.optJSONObject("authorText")?.let(::text).orEmpty(),
                avatar = objects(thumbs).lastOrNull()?.optString("url"),
                text = words,
                likes = likes,
                likeCount = compact(likes),
                replies = r.optLong("replyCount"),
                published = r.optJSONObject("publishedTimeText")?.let(::text).orEmpty(),
                atMs = timeIn(words, durationMs),
                byArtist = r.optBoolean("authorIsChannelOwner"),
            )
        }

        /** The first moment of the song a comment names ("1:12", "at 0:48"), within [durationMs] when known. */
        fun timeIn(text: String, durationMs: Long = 0): Long? {
            for (m in TIME.findAll(text)) {
                val min = m.groupValues[1].toLong()
                val sec = m.groupValues[2].toLong()
                if (sec >= 60 || min > 30) continue
                val ms = (min * 60 + sec) * 1000
                if (durationMs > 0 && ms > durationMs) continue
                return ms
            }
            return null
        }
        private val TIME = Regex("""(?<![\d:.])(\d{1,2}):(\d{2})(?![\d:])""")

        /** "2.4M" → 2 400 000, "18K" → 18 000, "741" → 741. */
        fun compact(s: String): Long {
            val m = Regex("""(\d+(?:[.,]\d+)?)\s*([KkMmBb])?""").find(s.replace(' ', ' ')) ?: return 0
            val n = m.groupValues[1].replace(',', '.').toDoubleOrNull() ?: return 0
            val times = when (m.groupValues[2].lowercase()) { "k" -> 1e3; "m" -> 1e6; "b" -> 1e9; else -> 1.0 }
            // "1,234" with no suffix is a thousands mark, not a decimal.
            if (m.groupValues[2].isEmpty() && Regex("""\d{1,3}(,\d{3})+""").containsMatchIn(s)) return s.filter(Char::isDigit).toLongOrNull() ?: 0L
            return (n * times).toLong()
        }

        private fun text(o: JSONObject): String =
            o.optString("simpleText").ifBlank { objects(o.optJSONArray("runs")).joinToString("") { it.optString("text") } }

        private fun objects(a: JSONArray?): List<JSONObject> = if (a == null) emptyList() else (0 until a.length()).mapNotNull { a.optJSONObject(it) }

        /** Every value under [key] anywhere in [node], depth first. */
        private fun findAll(node: Any?, key: String, out: MutableList<Any> = ArrayList()): List<Any> {
            when (node) {
                is JSONObject -> node.keys().forEach { k ->
                    val v = node.opt(k)
                    if (k == key && v != null) out += v
                    findAll(v, key, out)
                }
                is JSONArray -> for (i in 0 until node.length()) findAll(node.opt(i), key, out)
            }
            return out
        }
    }

    private const val TAG = "SongComments"
    private const val TIMEOUT_MS = 10_000L
    private const val MATCH_TIMEOUT_MS = 10_000L
    private const val MAX_PAGES = 200
    private const val MAX_MOMENTS = 12
    private const val MOMENT_GAP_MS = 8_000L
    private const val MOMENT_MAX_CHARS = 140
    private const val WEB_CLIENT_VERSION = "2.20260708.00.00"
    private const val UA = "Mozilla/5.0 (Windows NT 10.0; Win64; x64; rv:128.0) Gecko/20100101 Firefox/128.0"
}
