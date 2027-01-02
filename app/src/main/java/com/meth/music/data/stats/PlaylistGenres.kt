package com.meth.music.data.stats

import android.content.Context
import android.net.Uri
import android.util.Log
import com.meth.music.BuildConfig
import com.meth.music.data.Http
import com.meth.music.data.model.Song
import com.meth.music.playback.mainArtistName
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import okhttp3.Request
import java.io.File
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/**
 * METH: the genre chips over a playlist (Bongo Flava, Amapiano, Afrobeats, Hip-hop…), as Spotify
 * has them over Liked Songs.
 *
 * Neither YouTube Music nor the Spotify extension gives a song's genre, so each song's main artist
 * is looked up once, many artists to a request: Wikidata and MusicBrainz (free, no key, and both
 * know "bongo flava" and "amapiano"), with Deezer's album genres as the last resort. The answers are
 * kept on the phone for good, so a playlist costs requests only the first time an artist turns up.
 *
 * Kind to the battery and to the services: asked only while a playlist page is open, plus a minute
 * after it closes so the next open is complete, the artists with the most songs first. A
 * 1,300-song playlist (about 400 artists) is a few dozen requests: most chips in seconds from
 * Wikidata, the precise and most-voted ones from MusicBrainz within the minute.
 */
object PlaylistGenres {

    private lateinit var file: File
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /** artist (lowercased) → its chips; an empty list is a miss, kept so it is not asked again soon. */
    private val known = ConcurrentHashMap<String, Stored>()
    @Volatile private var dirty = false
    private var job: Job? = null
    private var grace: Job? = null

    /** Bumped as answers land, so an open page can redraw its chips. */
    private val _revision = MutableStateFlow(0)
    val revision: StateFlow<Int> = _revision.asStateFlow()

    fun init(context: Context) {
        file = File(context.filesDir, FILE_NAME)
        scope.launch { load() }
    }

    private val ready get() = this::file.isInitialized

    /** The chips [song] belongs to (its main artist's), none while that is not known yet. */
    fun chipsOf(song: Song): List<String> = known[key(song.mainArtistName())]?.chips.orEmpty()

    /** METH: whether any of [song]'s genres is in [blocked] (lowercased). Unknown genres never block. */
    fun blocked(song: Song, blocked: Set<String>): Boolean =
        blocked.isNotEmpty() && chipsOf(song).any { it.trim().lowercase() in blocked }

    /**
     * The chips worth showing over [songs]: the genres shared by enough of them, most songs first.
     * Fewer than two means none (one chip filters nothing worth filtering).
     */
    fun chipsFor(songs: List<Song>): List<String> {
        if (songs.size < MIN_SONGS) return emptyList()
        val counts = HashMap<String, Int>()
        songs.forEach { song -> chipsOf(song).forEach { counts[it] = (counts[it] ?: 0) + 1 } }
        // As Spotify does it: a genre needs about 15 songs, fewer in a small playlist (1 in 20).
        val floor = (songs.size / 20).coerceIn(MIN_PER_CHIP, SPOTIFY_PER_CHIP)
        val chips = counts.filterValues { it >= floor }.entries
            .sortedByDescending { it.value }
            .take(MAX_CHIPS)
            .map { it.key }
        return if (chips.size >= 2) chips else emptyList()
    }

    /**
     * Starts looking up [songs]' artists not known yet. Replaces what an earlier page asked for.
     *
     * Wikidata (60 artists a request) and MusicBrainz (15 a request, once a second) side by side,
     * then Deezer, one artist at a time, only for whoever both of them missed.
     */
    fun want(songs: List<Song>) {
        if (!ready) return
        grace?.cancel()
        grace = null
        val now = System.currentTimeMillis()
        fun stale(stored: Stored) = stored.chips.isEmpty() && now - stored.at > RETRY_MS
        val artists = songs.asSequence()
            .map { it.mainArtistName().trim() }
            .filter { it.isNotEmpty() && it.length <= MAX_NAME_LENGTH }
            .groupingBy { key(it) to it }.eachCount().entries
            .sortedByDescending { it.value }
            .map { it.key.second }
            .distinctBy(::key)
            .toList()
        val forWikidata = artists.filter { name -> known[key(name)]?.let { !it.wd || stale(it) } ?: true }
        val forBrainz = artists.filter { name -> known[key(name)]?.let { !it.mb || stale(it) } ?: true }
        job?.cancel()
        if (forWikidata.isEmpty() && forBrainz.isEmpty()) return
        job = scope.launch {
            val wikidata = launch {
                for (batch in forWikidata.chunked(WIKIDATA_BATCH)) {
                    if (!isActive) break
                    val found = runCatching { wikidataGenres(batch) }
                        .onFailure { Log.w(TAG, "Wikidata genres failed: ${it.message}") }
                        .getOrNull()
                    // A failed request (no network, busy server) is not remembered as "no genre".
                    if (found != null) {
                        batch.forEach { name ->
                            val chips = chipsOfTags(found[key(name)].orEmpty(), MAX_CHIPS_PER_SOURCE)
                            update(name) { it.copy(wd = true, wdChips = chips) }
                        }
                        publish()
                        save()
                    }
                    delay(WIKIDATA_SPACING_MS)
                }
            }
            val brainz = launch {
                for (batch in forBrainz.chunked(BRAINZ_BATCH)) {
                    if (!isActive) break
                    val found = runCatching { musicBrainzTags(batch) }
                        .onFailure { Log.w(TAG, "MusicBrainz genres failed: ${it.message}") }
                        .getOrNull()
                    if (found != null) {
                        batch.forEach { name ->
                            val chips = chipsOfTags(found[key(name)].orEmpty(), MAX_CHIPS_PER_SOURCE)
                            update(name) { it.copy(mb = true, mbChips = chips) }
                        }
                        publish()
                        save()
                    }
                    delay(SPACING_MS)
                }
            }
            joinAll(wikidata, brainz)
            // Deezer for whoever is still without a chip: three requests an artist, so last.
            val left = artists.filter { name -> known[key(name)]?.chips.isNullOrEmpty() }
            val next = java.util.concurrent.atomic.AtomicInteger(0)
            List(DEEZER_LANES) {
                launch {
                    while (isActive) {
                        val name = left.getOrNull(next.getAndIncrement()) ?: break
                        val chips = runCatching { chipsOfTags(deezerGenres(name), MAX_CHIPS_PER_SOURCE) }.getOrNull()
                        if (chips != null) update(name) { it.copy(dzChips = chips) }
                        publish()
                        delay(DEEZER_SPACING_MS)
                    }
                }
            }.joinAll()
            save()
        }
    }

    /** Changes what is known of [name] and works its chips out again from every source. */
    @Synchronized
    private fun update(name: String, change: (Stored) -> Stored) {
        val k = key(name)
        val old = known[k] ?: Stored(k, emptyList(), 0L, mb = false)
        val changed = change(old.migrated())
        val chips = pick(changed.mbChips + changed.wdChips + changed.dzChips)
        known[k] = changed.copy(chips = chips, at = System.currentTimeMillis())
        dirty = true
        if (old.chips != chips) pending = true
    }

    /** Something changed since the page last redrew its chips. */
    @Volatile private var pending = false

    /** Lets an open page redraw: once a batch, not once an artist. */
    private fun publish() {
        if (!pending) return
        pending = false
        _revision.value++
    }

    /**
     * The page closed. What is under way carries on for a minute (so the next open is complete),
     * then stops; what is known is kept.
     */
    fun stop() {
        val running = job ?: return
        grace?.cancel()
        grace = scope.launch {
            delay(STOP_GRACE_MS)
            running.cancel()
            save()
        }
    }

    // ── Lookups ──────────────────────────────────────────────────────────────

    /** Wikidata's genres for many artists at once: artist (lowercased) → genre names; null when it couldn't be asked. */
    private fun wikidataGenres(names: List<String>): Map<String, List<String>>? {
        val values = names.joinToString(" ") { "\"" + it.replace("\\", "\\\\").replace("\"", "\\\"") + "\"@en" }
        val query = "SELECT ?name (GROUP_CONCAT(DISTINCT ?gl; separator=\"|\") AS ?genres) WHERE { " +
            "VALUES ?name { $values } " +
            "?a rdfs:label ?name; wdt:P136 ?g. " +
            "?a wdt:P106|wdt:P31 ?o. VALUES ?o { $MUSICIAN_KINDS } " +
            "?g rdfs:label ?gl. FILTER(lang(?gl) = \"en\") " +
            "} GROUP BY ?name"
        val body = get("https://query.wikidata.org/sparql?format=json&query=" + Uri.encode(query)) ?: return null
        val rows = Json.parseToJsonElement(body).jsonObject["results"]?.jsonObject?.get("bindings")?.jsonArray
            ?: return emptyMap()
        return rows.mapNotNull { row ->
            val o = row.jsonObject
            val name = o["name"]?.jsonObject?.str("value") ?: return@mapNotNull null
            val genres = o["genres"]?.jsonObject?.str("value").orEmpty().split('|').filter { it.isNotBlank() }
            key(name) to genres
        }.toMap()
    }

    /** MusicBrainz's tags for many artists at once, most-voted first: artist (lowercased) → tags. */
    private fun musicBrainzTags(names: List<String>): Map<String, List<String>>? {
        val query = names.joinToString(" OR ") { "artist:\"${it.replace("\"", "").replace("\\", "")}\"" }
        val body = get("https://musicbrainz.org/ws/2/artist/?query=${Uri.encode(query)}&fmt=json&limit=100") ?: return null
        val artists = Json.parseToJsonElement(body).jsonObject["artists"]?.jsonArray ?: return emptyMap()
        val wanted = names.associateBy(::key)
        fun score(o: JsonObject) = o["score"]?.jsonPrimitive?.intOrNull ?: 0
        // Each name's artist of that name: spelled exactly as asked first ("Marioo", not the
        // Polish "MARIOO"), then the best-scoring, then the best-tagged.
        return artists.map { it.jsonObject }
            .filter { key(it.str("name").orEmpty()) in wanted && score(it) >= MIN_BRAINZ_SCORE }
            .groupBy { key(it.str("name").orEmpty()) }
            .mapValues { (k, same) ->
                val asked = wanted[k]
                val best = same.maxWith(
                    compareBy<JsonObject>(
                        { if (it.str("name") == asked) 1 else 0 },
                        { score(it) },
                        { it["tags"]?.jsonArray?.size ?: 0 },
                    ),
                )
                best["tags"]?.jsonArray.orEmpty()
                    .map { it.jsonObject }
                    .sortedByDescending { it["count"]?.jsonPrimitive?.intOrNull ?: 0 }
                    .mapNotNull { it.str("name") }
            }
    }

    /** Deezer's genres for the album of the artist's top song ("African Music", "Rap/Hip Hop"…). */
    private fun deezerGenres(name: String): List<String> {
        val search = get("https://api.deezer.com/search/artist?q=${Uri.encode(name)}&limit=1") ?: return emptyList()
        val artist = Json.parseToJsonElement(search).jsonObject["data"]?.jsonArray?.firstOrNull()?.jsonObject ?: return emptyList()
        if (artist.str("name")?.equals(name, ignoreCase = true) != true) return emptyList()
        val id = artist["id"]?.jsonPrimitive?.long ?: return emptyList()
        val top = get("https://api.deezer.com/artist/$id/top?limit=1") ?: return emptyList()
        val albumId = Json.parseToJsonElement(top).jsonObject["data"]?.jsonArray?.firstOrNull()
            ?.jsonObject?.get("album")?.jsonObject?.get("id")?.jsonPrimitive?.long ?: return emptyList()
        val album = get("https://api.deezer.com/album/$albumId") ?: return emptyList()
        return Json.parseToJsonElement(album).jsonObject["genres"]?.jsonObject?.get("data")?.jsonArray.orEmpty()
            .mapNotNull { it.jsonObject.str("name") }
    }

    private fun get(url: String): String? {
        val request = Request.Builder().url(url).header("User-Agent", USER_AGENT).header("Accept", "application/json").build()
        return Http.client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) null else response.body?.string()
        }
    }

    private fun JsonObject.str(name: String): String? = this[name]?.jsonPrimitive?.content

    // ── Tags to chips ────────────────────────────────────────────────────────

    /** Up to [limit] chips from an artist's tags: the local and regional ones first, the rest in the tags' order. */
    internal fun chipsOfTags(tags: List<String>, limit: Int = MAX_CHIPS_PER_ARTIST): List<String> =
        pick(tags.mapNotNull(::chipOf), limit)

    /**
     * An artist's chips from everything said about them, best first. A local genre (Bongo Flava,
     * Amapiano, Gospel…) says the most, so it leads; the rest keep their order, MusicBrainz's
     * votes ahead of Wikidata's unordered list, Deezer last.
     */
    private fun pick(chips: List<String>, limit: Int = MAX_CHIPS_PER_ARTIST): List<String> {
        val distinct = chips.distinct()
        return (distinct.filter { it in SPECIFIC } + distinct.filterNot { it in SPECIFIC }).take(limit)
    }

    /** The chip a tag falls under, or null for a tag that is not a genre ("seen live"). */
    internal fun chipOf(tag: String): String? {
        val t = tag.lowercase(Locale.ROOT).replace('-', ' ').replace("&", " and ").replace('/', ' ')
            .replace(Regex("[^a-z0-9 ]"), "").replace(Regex("\\s+"), " ").trim()
        if (t.isEmpty()) return null
        val words = " $t "
        return CHIPS.firstOrNull { (_, keys) -> keys.any { key -> t == key || words.contains(" $key ") } }?.first
    }

    /** Most specific first: "afro pop" is Afrobeats before it is Pop; "pop rap" is Hip-hop. */
    private val CHIPS: List<Pair<String, List<String>>> = listOf(
        "Amapiano" to listOf("amapiano"),
        "Bongo Flava" to listOf("bongo flava", "bongo flavour", "bongo", "singeli", "taarab", "tanzanian"),
        "Gospel" to listOf("gospel", "christian", "worship", "ccm", "praise", "christian music"),
        "Gengetone" to listOf("gengetone", "genge", "kenyan"),
        "Rumba" to listOf("rumba", "rhumba", "congolese rumba", "soukous", "ndombolo", "lingala", "congolese", "bolingo"),
        "Afro House" to listOf("afro house", "afrohouse", "gqom", "kwaito", "south african house"),
        "Zouk" to listOf("zouk", "kizomba", "kompa"),
        "Afrobeats" to listOf("afrobeats", "afrobeat", "afro pop", "afropop", "afro fusion", "afrofusion", "afroswing", "naija", "nigerian", "highlife", "hiplife", "alte", "african music", "african", "afro"),
        "Dancehall" to listOf("dancehall"),
        "Reggae" to listOf("reggae"),
        "K-pop" to listOf("k pop", "kpop"),
        "Latin" to listOf("latin", "reggaeton", "latin pop"),
        "Hip-hop" to listOf("hip hop", "rap", "trap", "drill", "grime"),
        "R&B" to listOf("r and b", "rnb", "rhythm and blues", "contemporary r and b", "neo soul", "soul", "r and b soul"),
        "Chill" to listOf("lo fi", "lofi", "chill", "chillout", "ambient", "downtempo"),
        "Dance" to listOf("dance", "edm", "house", "electronic", "electro", "techno", "disco", "electro pop"),
        "Rock" to listOf("rock", "metal", "punk", "grunge"),
        "Indie" to listOf("indie", "alternative"),
        "Jazz" to listOf("jazz", "blues"),
        "Funk" to listOf("funk"),
        "Folk" to listOf("folk", "acoustic", "singer songwriter"),
        "Country" to listOf("country"),
        "Classical" to listOf("classical", "soundtrack", "film scores", "films games"),
        "Pop" to listOf("pop", "dance pop", "teen pop", "synthpop"),
    )

    /** The chips that say the most about an artist, put first. */
    private val SPECIFIC = setOf(
        "Amapiano", "Bongo Flava", "Gospel", "Gengetone", "Rumba", "Afro House", "Zouk", "Afrobeats",
        "Dancehall", "Reggae", "K-pop", "Latin",
    )

    // ── Disk ─────────────────────────────────────────────────────────────────

    private fun load() {
        if (!ready || !file.exists()) return
        runCatching { json.decodeFromString(StoredFile.serializer(), file.readText()) }
            .onSuccess { stored -> stored.artists.forEach { known[it.key] = it }; _revision.value++ }
            .onFailure { file.delete() }
    }

    @Synchronized
    private fun save() {
        if (!ready || !dirty) return
        dirty = false
        runCatching { file.writeText(json.encodeToString(StoredFile.serializer(), StoredFile(known.values.take(MAX_ARTISTS)))) }
            .onFailure { Log.w(TAG, "could not save genres", it) }
    }

    private fun key(artist: String) = artist.trim().lowercase(Locale.ROOT)

    @Serializable
    private data class StoredFile(val artists: List<Stored> = emptyList())

    @Serializable
    private data class Stored(
        val key: String,
        /** The chips shown, worked out from the three sources below. */
        val chips: List<String>,
        val at: Long,
        /** Whether MusicBrainz has been asked (older entries were MusicBrainz's). */
        val mb: Boolean = true,
        /** Whether Wikidata has been asked. */
        val wd: Boolean = false,
        val mbChips: List<String> = emptyList(),
        val wdChips: List<String> = emptyList(),
        val dzChips: List<String> = emptyList(),
    ) {
        /** An entry from before the sources were kept apart: its chips were MusicBrainz's, or else Deezer's. */
        fun migrated(): Stored = when {
            chips.isEmpty() || mbChips.isNotEmpty() || wdChips.isNotEmpty() || dzChips.isNotEmpty() -> this
            mb -> copy(mbChips = chips)
            else -> copy(dzChips = chips)
        }
    }

    private const val TAG = "MethGenres"
    private const val FILE_NAME = "playlist_genres.json"
    private val USER_AGENT = "METH/${BuildConfig.VERSION_NAME} (Android music player)"
    private const val SPACING_MS = 1_100L
    private const val RETRY_MS = 30L * 24 * 60 * 60 * 1000
    private const val MAX_NAME_LENGTH = 120
    private const val MAX_ARTISTS = 6_000
    private const val MAX_CHIPS = 16
    private const val DEEZER_LANES = 2
    private const val DEEZER_SPACING_MS = 250L
    private const val MAX_CHIPS_PER_ARTIST = 2
    /** Each source's say, before the sources are put together. */
    private const val MAX_CHIPS_PER_SOURCE = 4
    private const val MIN_SONGS = 12
    private const val MIN_PER_CHIP = 3
    private const val SPOTIFY_PER_CHIP = 15
    private const val WIKIDATA_BATCH = 60
    private const val WIKIDATA_SPACING_MS = 300L
    private const val BRAINZ_BATCH = 15
    /** An OR search scores each hit lower than a search for one name; the exact name is checked too. */
    private const val MIN_BRAINZ_SCORE = 70
    private const val STOP_GRACE_MS = 60_000L
    /** Singer, musician, rapper, singer-songwriter, producer, DJ, composer; musical group, band, ensemble. */
    private const val MUSICIAN_KINDS =
        "wd:Q177220 wd:Q639669 wd:Q2252262 wd:Q488205 wd:Q183945 wd:Q130857 wd:Q36834 wd:Q215380 wd:Q5741069 wd:Q2088357"
}
