package com.meth.music.data

import com.meth.music.data.model.HomeShelf
import com.meth.music.data.stats.TrackEntry
import com.meth.music.data.model.ShelfItem
import com.meth.music.data.model.ShelfLayout
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/** One show near the listener, by someone they already play. */
data class Gig(
    val artist: String,
    val title: String,
    val venue: String,
    val city: String,
    val startsAt: OffsetDateTime,
    /** The venue's own zone, so the date on the card is the day it happens there. */
    val timezone: String?,
    val imageUrl: String?,
    val ticketUrl: String?,
    val webUrl: String?,
)

/**
 * METH: the "Near you" feed — shows in one city, narrowed to the artists this
 * phone actually listens to.
 *
 * The whole city's listings are someone else's idea of a night out; a row of
 * strangers' club nights under the user's own music is noise. Filtering by
 * what the listening history says turns it into "the bands you play are in
 * town", which is the only version worth a place on Home.
 *
 * Lineup Atlas caps a page at 50 events and only some carry a lineup, so a
 * small city can legitimately come back empty; the shelf then stays hidden.
 */
object GigsRepository {

    private const val TAG = "METH"
    private const val BASE = "https://lineupatlas.com"
    private const val MAX_GIGS = 12
    private const val KEEP_MS = 3L * 60 * 60 * 1000
    private const val MISS_MS = 20L * 60 * 1000

    private val json = Json { ignoreUnknownKeys = true }
    private val cache = ConcurrentHashMap<String, Entry>()

    private class Entry(val at: Long, val listings: List<Gig>)

    /** Shows for [city] whose lineup includes one of [artists] (the names this phone plays). */
    suspend fun near(city: String, artists: Set<String>): List<Gig> = withContext(Dispatchers.IO) {
        val place = city.trim()
        if (place.isBlank() || artists.isEmpty()) return@withContext emptyList()
        val mine = artists.mapNotNull(::normalize).toSet()
        if (mine.isEmpty()) return@withContext emptyList()
        val listings = listings(place)
        listings.filter { matchLineup(it, mine) }
            .sortedBy { it.startsAt }
            .take(MAX_GIGS)
    }

    private fun matchLineup(gig: Gig, mine: Set<String>): Boolean {
        val names = gig.artist.split(',', '&', '/', '|')
            .mapNotNull(::normalize)
            .filter { it.isNotEmpty() }
        return names.any { it in mine }
    }

    private suspend fun listings(city: String): List<Gig> {
        val key = city.lowercase(Locale.ROOT)
        cache[key]?.let { entry ->
            val keep = if (entry.listings.isEmpty()) MISS_MS else KEEP_MS
            if (System.currentTimeMillis() - entry.at < keep) return entry.listings
        }
        val found = runCatching { fetch(city) }.getOrElse {
            TrackLog.w(TAG, "gigs failed for $city: ${it.message}")
            emptyList()
        }
        cache[key] = Entry(System.currentTimeMillis(), found)
        return found
    }

    private fun fetch(city: String): List<Gig> {
        val body = TourDatesRepository.get("$BASE/api/v1/events?city=${TourDatesRepository.enc(city)}&limit=50")
            ?: return emptyList()
        val root = json.parseToJsonElement(body) as? JsonObject ?: return emptyList()
        val items = root["items"] as? JsonArray ?: return emptyList()
        return parse(items, OffsetDateTime.now())
    }

    /** Events as [Gig]s, keeping the lineup names in [Gig.artist] for the caller to filter. */
    internal fun parse(items: JsonArray, now: OffsetDateTime): List<Gig> =
        items.mapNotNull { element ->
            val event = element as? JsonObject ?: return@mapNotNull null
            val startsAt = event.str("startsAt")?.let { runCatching { OffsetDateTime.parse(it) }.getOrNull() }
                ?: return@mapNotNull null
            if (startsAt.isBefore(now)) return@mapNotNull null
            val lineup = (event["lineup"] as? JsonArray)
                ?.mapNotNull { (it as? JsonPrimitive)?.content }
                .orEmpty()
            if (lineup.isEmpty()) return@mapNotNull null
            Gig(
                artist = lineup.joinToString(", "),
                title = event.str("title") ?: return@mapNotNull null,
                venue = event.str("venue").orEmpty(),
                city = event.str("city").orEmpty(),
                startsAt = startsAt,
                timezone = event.str("timezone"),
                imageUrl = event.str("imageUrl"),
                ticketUrl = event.str("ticketUrl") ?: event.str("officialUrl"),
                webUrl = event.str("webUrl"),
            )
        }.sortedBy { it.startsAt }

    /** "The  Weeknd" → "the weeknd"; punctuation dropped so a credit matches a lineup name. */
    internal fun normalize(name: String): String? =
        name.lowercase(Locale.ROOT)
            .replace(Regex("[^\\p{L}\\p{N}\\s]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
            .takeIf { it.isNotEmpty() }

    /**
     * Every artist name this phone has played, split out of the credits.
     *
     * A credit like "Cheema Y & Gur Sidhu" is two acts who may play separately,
     * so each side is kept — the cost of a false split is a match that does not
     * happen, the cost of not splitting is a gig that never shows.
     */
    fun artistsFrom(entries: List<TrackEntry>): Set<String> =
        entries.flatMap { entry ->
            entry.artist.split(',', '&', '/', '|', ';')
        }.mapNotNull { normalize(it) }.filter { it.length >= 2 }.toSet()
}

/** The id Customise Home remembers this shelf by. */
const val NEAR_YOU_SHELF_ID = "kilex:near-you"

private const val MIN_GIG_CARDS = 3

/**
 * METH: the "Near you" shelf, or null when there is too little to draw.
 *
 * Three cards is the floor for the same reason the other shelves have one: a
 * single event under a city heading reads as a broken row, not a recommendation.
 */
fun gigShelf(city: String, gigs: List<Gig>, locale: Locale = Locale.getDefault()): HomeShelf? {
    if (city.isBlank()) return null
    val items = gigs.filter { (it.ticketUrl ?: it.webUrl) != null }
        .distinctBy { it.title.lowercase(Locale.ROOT) + "|" + it.startsAt.toLocalDate() }
        .map { gig ->
            val zone = gig.timezone?.let { runCatching { ZoneId.of(it) }.getOrNull() } ?: ZoneId.systemDefault()
            val whenLabel = gig.startsAt.atZoneSameInstant(zone)
                .format(DateTimeFormatter.ofPattern("EEE, MMM d", locale))
            ShelfItem(
                title = gig.title,
                subtitle = listOf(gig.venue, gig.city, whenLabel).filter { it.isNotBlank() }.joinToString(" · "),
                thumbnailUrl = gig.imageUrl,
                videoId = null,
                browseId = null,
                webUrl = gig.ticketUrl ?: gig.webUrl,
            )
        }
    if (items.size < MIN_GIG_CARDS) return null
    return HomeShelf("Near you · $city", items, layout = ShelfLayout.CARDS, id = NEAR_YOU_SHELF_ID)
}

private fun JsonObject.str(key: String): String? =
    (this[key] as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }
