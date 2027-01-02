package com.meth.music.data.dj

import com.meth.music.data.model.Song
import com.meth.music.data.model.durationMillis
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.random.Random

/**
 * Kilex DJ's rules, the part with no network and no phone in it (docs/reports/Kilex AI DJ design.md):
 * the code finds real songs, Gemini only chooses among them by number, and the code checks the
 * answer. Nothing Gemini says can put a song in the queue that wasn't in the list.
 */

/** How the listener knows a song: one they play now, one they loved and stopped playing, or new to them. */
enum class DjKind(val code: Char) { FAMILIAR('F'), FORGOTTEN('R'), NEW('N') }

/** One real, playable song the DJ may choose. [source] is "yt" or "sp", for the prompt only. */
data class DjCandidate(val song: Song, val kind: DjKind, val source: String = "yt")

/** One chosen song and the DJ's short line for it, if any. */
data class DjPick(val candidate: DjCandidate, val line: String? = null)

/** What one Gemini answer becomes once checked: a named block of songs, in order. */
data class DjBlock(
    val title: String,
    val intro: String?,
    val picks: List<DjPick>,
    val chips: List<String>,
)

/** What the listener asked for, and how they want it. */
data class DjRequest(
    /** In plain words, the way the chip or the listener says it ("calm morning", "Bongo Flava"). */
    val text: String,
    /** "Swahili" or "English": the language of the title, the intro and the lines. */
    val language: String = "English",
    /** New songs per familiar one: 0 none, 1 about one in three, 2 about one in two, 3 mostly new. */
    val newness: Int = 1,
)

object DjPicker {
    /** The list sent to Gemini: enough to choose from, small enough to stay around 2,000 tokens. */
    const val MAX_CANDIDATES = 60
    const val MIN_PICKS = 8
    const val MAX_PICKS = 10
    const val MAX_PER_ARTIST = 2
    const val MAX_LINE = 140
    const val MAX_TITLE = 48

    /** Titles that say this isn't the song itself: live takes, remixes, sped-up and the like. */
    private val ODD_VERSION = Regex(
        """\b(live|remix|sped ?up|slowed|reverb|nightcore|8d|karaoke|instrumental|cover|acoustic version|lyrics? video|reaction|mashup|mix 20\d\d|1 hour|loop)\b""",
        RegexOption.IGNORE_CASE,
    )
    private val BRACKETS = Regex("""\s*[(\[][^)\]]*[)\]]""")
    private val FEAT = Regex("""\s+(ft\.?|feat\.?|featuring)\s.*$""", RegexOption.IGNORE_CASE)
    private val NOT_WORD = Regex("""[^\p{L}\p{N}]+""")

    /** Whether [title] names another version of a song, unless [request] asks for one. */
    fun isOddVersion(title: String, request: String = ""): Boolean {
        val hit = ODD_VERSION.find(title)?.value ?: return false
        return !request.contains(hit, ignoreCase = true)
    }

    /** The song's first credited artist, for the artist caps. */
    fun mainArtist(song: Song): String =
        song.artist.split(",", " & ", " x ", " X ", " ft", " feat").first().trim().lowercase()

    /** One key per song, whichever service or upload it came from: plain title + main artist. */
    fun sameSongKey(song: Song): String {
        val title = FEAT.replace(BRACKETS.replace(song.title, ""), "").lowercase().replace(NOT_WORD, " ").trim()
        return title + "|" + mainArtist(song).replace(NOT_WORD, " ").trim()
    }

    /**
     * The list Gemini chooses from: no blocked songs or artists, no other versions, no doubles
     * (the first copy wins, so a source given first is preferred), not the song already playing,
     * at most [MAX_CANDIDATES], shuffled so the first lines aren't favoured.
     */
    fun shortlist(
        candidates: List<DjCandidate>,
        request: DjRequest,
        blockedSongs: Set<String> = emptySet(),
        blockedArtists: Set<String> = emptySet(),
        /** The listener's blocked genres; a candidate for which this is true is dropped. */
        isBlockedGenre: (Song) -> Boolean = { false },
        playingNow: String? = null,
        random: Random = Random.Default,
    ): List<DjCandidate> {
        val seen = HashSet<String>()
        val kept = candidates.filter { c ->
            val song = c.song
            song.videoId.isNotBlank() && song.title.isNotBlank() &&
                song.localUri == null &&
                song.videoId != playingNow &&
                song.videoId !in blockedSongs &&
                mainArtist(song) !in blockedArtists &&
                !isBlockedGenre(song) &&
                !isOddVersion(song.title, request.text) &&
                // Not a ten-minute video or a two-hour compilation.
                song.durationMillis().let { it == 0L || it in 60_000L..600_000L } &&
                seen.add(sameSongKey(song))
        }
        // An even spread of kinds, so trimming to the limit keeps new and familiar songs both.
        val byKind = kept.groupBy { it.kind }.mapValues { (_, list) -> list.shuffled(random).toMutableList() }
        val out = ArrayList<DjCandidate>()
        while (out.size < MAX_CANDIDATES && byKind.values.any { it.isNotEmpty() }) {
            for (kind in DjKind.entries) byKind[kind]?.removeFirstOrNull()?.let { if (out.size < MAX_CANDIDATES) out += it }
        }
        return out.shuffled(random)
    }

    /** The one request to Gemini: rules, the brief, and the numbered list (no ids, links or account). */
    fun prompt(
        list: List<DjCandidate>,
        request: DjRequest,
        skippedArtists: List<String> = emptyList(),
        recentLines: List<String> = emptyList(),
        explicitOk: Boolean = true,
    ): String = buildString {
        appendLine("You are Kilex DJ, a warm, sharp radio DJ for a listener in Tanzania.")
        appendLine("Pick and order songs ONLY from the LIST, by their numbers.")
        appendLine("Every name in the LIST is a real song in the catalogue, even if you do not know it. Local Tanzanian and East African songs are welcome; do not rank them lower for being unfamiliar.")
        appendLine("Request: \"${request.text.take(200)}\"")
        appendLine("Language for title, intro and lines: ${request.language}.")
        appendLine("Mix: " + when (request.newness) {
            0 -> "only familiar (F) and forgotten (R) songs."
            1 -> "about 1 new (N) song for every 2 familiar (F/R)."
            2 -> "about 1 new (N) for every familiar (F/R)."
            else -> "mostly new (N), with 1 or 2 familiar (F/R) to hold it together."
        })
        appendLine("Start with a familiar song. Let neighbouring songs flow: similar energy and feel, no hard jumps. Spread new songs out.")
        appendLine("At most $MAX_PER_ARTIST songs by one artist; never the same artist twice in a row.")
        if (!explicitOk) appendLine("Prefer clean songs.")
        if (skippedArtists.isNotEmpty()) appendLine("Skipped lately, avoid: ${skippedArtists.take(6).joinToString(", ")}.")
        appendLine("title: a short, fresh mix name (2 to 5 words) that fits the request. intro: one short friendly sentence for the listener, or null.")
        appendLine("line: almost always null; at most 2 picks get a short line. Use {artist} and {title} instead of writing names. Use only facts in the LIST; never invent facts.")
        if (recentLines.isNotEmpty()) appendLine("Do not repeat these lines: ${recentLines.takeLast(5).joinToString(" | ") { "\"${it.take(60)}\"" }}")
        appendLine("chips: 3 short follow-up ideas (2 to 4 words) the listener could tap next.")
        appendLine("Return $MIN_PICKS to $MAX_PICKS picks.")
        appendLine("LIST (number|artist|title|F familiar, R forgotten, N new|source)")
        list.forEachIndexed { index, c ->
            append(index + 1).append('|').append(clean(c.song.artist, 40)).append('|').append(clean(c.song.title, 60))
                .append('|').append(c.kind.code).append('|').append(c.source).append('\n')
        }
    }

    /** The answer's shape, as Gemini's `responseSchema` (OpenAPI types). */
    val SCHEMA: String = """
        {"type":"OBJECT","properties":{
          "title":{"type":"STRING"},
          "intro":{"type":"STRING","nullable":true},
          "picks":{"type":"ARRAY","minItems":$MIN_PICKS,"maxItems":$MAX_PICKS,"items":{"type":"OBJECT","properties":{
            "i":{"type":"INTEGER"},"line":{"type":"STRING","nullable":true}},"required":["i"]}},
          "chips":{"type":"ARRAY","maxItems":3,"items":{"type":"STRING"}}
        },"required":["title","picks"]}
    """.trimIndent()

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    /**
     * Gemini's [answer] checked against [list]: unknown and repeated numbers dropped, the artist
     * rules applied, a familiar song first, gaps filled from the list, names put in by code,
     * lines and title cut short. Null only when the answer can't be read at all.
     */
    fun check(answer: String, list: List<DjCandidate>, request: DjRequest): DjBlock? {
        val root = runCatching { json.parseToJsonElement(answer.trim().removePrefix("```json").removeSuffix("```").trim()).jsonObject }
            .getOrNull() ?: return null
        val chosen = (root["picks"] as? JsonArray).orEmpty().mapNotNull { element ->
            val obj = element as? JsonObject ?: return@mapNotNull null
            val number = obj["i"]?.jsonPrimitive?.intOrNull ?: return@mapNotNull null
            val candidate = list.getOrNull(number - 1) ?: return@mapNotNull null
            DjPick(candidate, obj["line"]?.jsonPrimitive?.contentOrNull?.let { fill(it, candidate.song) })
        }
        val title = root["title"]?.jsonPrimitive?.contentOrNull?.let { clean(it, MAX_TITLE) }?.takeIf { it.isNotBlank() }
            ?: request.text.replaceFirstChar { it.uppercase() }.take(MAX_TITLE)
        val intro = root["intro"]?.jsonPrimitive?.contentOrNull?.let { clean(it, MAX_LINE) }?.takeIf { it.isNotBlank() }
        val chips = (root["chips"] as? JsonArray).orEmpty().mapNotNull { it.jsonPrimitive.contentOrNull?.let { c -> clean(c, 28) } }
            .filter { it.isNotBlank() }.distinct().take(3)
        return DjBlock(title, intro, arrange(chosen, list, request), chips)
    }

    /** When Gemini can't be asked: the same rules, choosing by code alone. */
    fun withoutAi(list: List<DjCandidate>, request: DjRequest, title: String): DjBlock =
        DjBlock(title, null, arrange(emptyList(), list, request), emptyList())

    /**
     * [chosen] made to follow the rules: no doubles, at most [MAX_PER_ARTIST] per artist, never one
     * artist twice running, a familiar song first; then topped up to [MIN_PICKS] from [list],
     * keeping the asked-for share of new songs.
     */
    fun arrange(chosen: List<DjPick>, list: List<DjCandidate>, request: DjRequest): List<DjPick> {
        val perArtist = HashMap<String, Int>()
        val used = HashSet<String>()
        val kept = ArrayList<DjPick>()
        fun fits(c: DjCandidate) = c.song.videoId !in used && (perArtist[mainArtist(c.song)] ?: 0) < MAX_PER_ARTIST
        fun take(p: DjPick) {
            kept += p
            used += p.candidate.song.videoId
            perArtist.merge(mainArtist(p.candidate.song), 1, Int::plus)
        }
        chosen.forEach { if (fits(it.candidate) && kept.size < MAX_PICKS) take(it) }
        // Topped up from the list, new songs in the asked-for share.
        val newShare = when (request.newness) { 0 -> 0.0; 1 -> 0.34; 2 -> 0.5; else -> 0.75 }
        val spare = list.filter { it.song.videoId !in used }.toMutableList()
        while (kept.size < MIN_PICKS && spare.isNotEmpty()) {
            val wantNew = kept.count { it.candidate.kind == DjKind.NEW } < (kept.size + 1) * newShare
            val next = spare.firstOrNull { fits(it) && (it.kind == DjKind.NEW) == wantNew } ?: spare.firstOrNull { fits(it) } ?: break
            spare.remove(next)
            take(DjPick(next))
        }
        return spaced(kept)
    }

    /** A familiar song first, and no artist twice in a row where another order allows it. */
    private fun spaced(picks: List<DjPick>): List<DjPick> {
        if (picks.size < 2) return picks
        val left = picks.toMutableList()
        val first = left.firstOrNull { it.candidate.kind != DjKind.NEW } ?: left.first()
        left.remove(first)
        val out = mutableListOf(first)
        while (left.isNotEmpty()) {
            val last = mainArtist(out.last().candidate.song)
            val next = left.firstOrNull { mainArtist(it.candidate.song) != last } ?: left.first()
            left.remove(next)
            out += next
        }
        return out
    }

    /** The songs to play after the block, from what's left of the list, by the same rules — no new call. */
    fun more(list: List<DjCandidate>, used: Set<String>, request: DjRequest, count: Int): List<DjCandidate> {
        val left = list.filter { it.song.videoId !in used }
        val out = ArrayList<DjPick>()
        var rest = left
        while (out.size < count && rest.isNotEmpty()) {
            val block = arrange(emptyList(), rest, request).take(count - out.size)
            if (block.isEmpty()) break
            out += block
            val taken = block.map { it.candidate.song.videoId }.toSet()
            rest = rest.filter { it.song.videoId !in taken }
        }
        return out.map { it.candidate }
    }

    /** {artist} and {title} filled in by code, so Gemini can't misspell a name; cut to [MAX_LINE]. */
    private fun fill(line: String, song: Song): String? =
        clean(line.replace("{artist}", song.artist.substringBefore(",")).replace("{title}", song.title), MAX_LINE)
            .takeIf { it.isNotBlank() }

    /** One line, no list separators, at most [max] characters (cut at a word). */
    private fun clean(text: String, max: Int): String {
        val flat = text.replace('|', '/').replace('\n', ' ').replace(Regex("\\s+"), " ").trim()
        if (flat.length <= max) return flat
        val cut = flat.take(max)
        return (cut.substringBeforeLast(' ').takeIf { it.length > max / 2 } ?: cut).trimEnd(',', ';', ' ') + "…"
    }

    private fun JsonArray?.orEmpty(): List<kotlinx.serialization.json.JsonElement> = this ?: emptyList()
}
