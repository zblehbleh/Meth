package com.meth.music.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import okhttp3.Request
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/** One upcoming show, as the artist page shows it. */
data class TourDate(
    val title: String,
    val venue: String,
    val city: String,
    val startsAt: OffsetDateTime,
    /** The venue's own zone, so a Las Vegas show does not read as 4:30 AM in London. */
    val timezone: String?,
    val ticketUrl: String?,
    val webUrl: String?,
)

/** The shows and the artist's Lineup Atlas page, when either exists. */
data class TourDates(
    val events: List<TourDate>,
    val artistUrl: String?,
)

/**
 * METH: upcoming shows from Lineup Atlas, which keeps a free public API and
 * covers both tours and club nights with the artist on the bill. Bandsintown's
 * public app_id was retired, so this is the source that still answers.
 */
object TourDatesRepository {

    private const val TAG = "METH"
    private const val BASE = "https://lineupatlas.com"
    private const val MAX_EVENTS = 3
    private const val KEEP_MS = 6L * 60 * 60 * 1000
    private const val MISS_MS = 30L * 60 * 1000

    private val json = Json { ignoreUnknownKeys = true }
    private val cache = ConcurrentHashMap<String, Entry>()

    private class Entry(val at: Long, val value: TourDates)

    suspend fun forArtist(artist: String): TourDates = withContext(Dispatchers.IO) {
        val name = artist.trim()
        if (name.isBlank()) return@withContext TourDates(emptyList(), null)
        val key = name.lowercase(Locale.ROOT)
        cache[key]?.let { entry ->
            val keep = if (entry.value.events.isEmpty()) MISS_MS else KEEP_MS
            if (System.currentTimeMillis() - entry.at < keep) return@withContext entry.value
        }
        val found = runCatching { fetch(name) }.getOrElse {
            TrackLog.w(TAG, "tour dates failed for $name: ${it.message}")
            TourDates(emptyList(), null)
        }
        cache[key] = Entry(System.currentTimeMillis(), found)
        found
    }

    private fun fetch(artist: String): TourDates {
        val search = get("$BASE/api/v1/artists?q=${enc(artist)}&limit=1") ?: return TourDates(emptyList(), null)
        val first = (json.parseToJsonElement(search) as? JsonObject)
            ?.get("items") as? JsonArray ?: return TourDates(emptyList(), null)
        val item = first.firstOrNull() as? JsonObject ?: return TourDates(emptyList(), null)
        val slug = item.str("slug") ?: return TourDates(emptyList(), null)
        val upcoming = item["upcomingCount"]?.let { (it as? JsonPrimitive)?.intOrNull } ?: 0
        val artistUrl = "$BASE/en/artists/$slug"
        if (upcoming <= 0) return TourDates(emptyList(), artistUrl)
        val body = get("$BASE/api/v1/artists/${enc(slug)}") ?: return TourDates(emptyList(), artistUrl)
        val root = json.parseToJsonElement(body) as? JsonObject ?: return TourDates(emptyList(), artistUrl)
        return TourDates(parseEvents(root), artistUrl)
    }

    internal fun parseEvents(root: JsonObject, now: OffsetDateTime = OffsetDateTime.now()): List<TourDate> {
        val events = root["events"] as? JsonArray ?: return emptyList()
        return events.mapNotNull { element ->
            val event = element as? JsonObject ?: return@mapNotNull null
            val startsAt = event.str("startsAt")?.let {
                runCatching { OffsetDateTime.parse(it) }.getOrNull()
            } ?: return@mapNotNull null
            if (startsAt.isBefore(now)) return@mapNotNull null
            // "2-Day Ticket (2/4 & 2/6)" is a package, not one night out.
            val rawTitle = event.str("title") ?: event.str("venue") ?: return@mapNotNull null
            if (rawTitle.contains("ticket", ignoreCase = true)) return@mapNotNull null
            TourDate(
                title = rawTitle,
                venue = event.str("venue").orEmpty(),
                city = event.str("city").orEmpty(),
                startsAt = startsAt,
                timezone = event.str("timezone"),
                ticketUrl = event.str("ticketUrl"),
                webUrl = event.str("webUrl"),
            )
        }.sortedBy { it.startsAt }.take(MAX_EVENTS)
    }

    internal fun get(url: String): String? = runCatching {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36")
            .header("Accept", "application/json")
            .build()
        Http.client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return@use null
            response.body?.string()
        }
    }.onFailure { TrackLog.w(TAG, "tour request failed: ${it.message}") }.getOrNull()

    private fun JsonObject.str(key: String): String? = (this[key] as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }

    internal fun enc(value: String) = java.net.URLEncoder.encode(value, "UTF-8").replace("+", "%20")
}

/** The venue's zone when the feed names one; the phone's otherwise. */
private fun TourDate.zone(): ZoneId =
    timezone?.let { runCatching { ZoneId.of(it) }.getOrNull() } ?: ZoneId.systemDefault()

/** "Thu · 8:30 PM", at the venue; the tile already carries the date. */
fun TourDate.timeLabel(): String =
    startsAt.atZoneSameInstant(zone())
        .format(DateTimeFormatter.ofPattern("EEE · h:mm a", Locale.getDefault()))

/** "29" and "JAN" for the date tile, at the venue. */
fun TourDate.dayLabel(): Pair<String, String> {
    val local = startsAt.atZoneSameInstant(zone())
    return local.format(DateTimeFormatter.ofPattern("d", Locale.getDefault())) to
        local.format(DateTimeFormatter.ofPattern("MMM", Locale.getDefault())).uppercase(Locale.getDefault())
}
