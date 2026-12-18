// Myspoti (https://github.com/kota-zo/myspoti), GPL-3.0. Copied into Kilex Music from
// Kilex Music's Myspoti-based app; credit and these notices are kept.
// Kilex Music: SpotifyHome and its shelf reader, taken out of SpotifyMore.kt unchanged.
package app.myspoti.spotify

import app.myspoti.api.Account
import app.myspoti.api.Audiobook
import app.myspoti.api.BrowsePage
import app.myspoti.api.Canvas
import app.myspoti.api.Category
import app.myspoti.api.CreditRole
import app.myspoti.api.Credits
import app.myspoti.api.Device
import app.myspoti.api.Devices
import app.myspoti.api.Episode
import app.myspoti.api.EpisodeAudio
import app.myspoti.api.FriendActivity
import app.myspoti.api.HistoryEntry
import app.myspoti.api.Home
import app.myspoti.api.HomeFeed
import app.myspoti.api.HomeFilter
import app.myspoti.api.Image
import app.myspoti.api.Jam
import app.myspoti.api.JamAvailability
import app.myspoti.api.JamMember
import app.myspoti.api.JamSession
import app.myspoti.api.Lyrics
import app.myspoti.api.LyricsLine
import app.myspoti.api.LyricsWord
import app.myspoti.api.MediaKind
import app.myspoti.api.Page
import app.myspoti.api.Podcasts
import app.myspoti.api.Shelf
import app.myspoti.api.Show
import app.myspoti.api.TimeRange
import app.myspoti.api.TopContent
import app.myspoti.api.TrackExtras
import app.myspoti.api.UserProfile
import app.myspoti.api.UserRef
import app.myspoti.api.Users
import app.myspoti.api.WhatsNewContent
import app.myspoti.api.WhatsNewItem
import app.myspoti.api.Uri
import app.myspoti.api.ArtistRef
import app.myspoti.spotify.gql.Gql
import app.myspoti.spotify.gql.GqlException
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.put
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import java.util.TimeZone

/** Promotions and ads (HomePromotionShelf, sponsored cards…): never shown as content. */
internal fun isPromotion(typename: String?): Boolean =
    typename != null && Regex("Promotion|Sponsor|Advert|(^|[a-z])Ad([A-Z]|$)").containsMatchIn(typename)

private fun shelf(section: JsonElement): Shelf? {
    if (isPromotion(section.at("data").typename()) || isPromotion(section.typename())) return null
    val items = section.list("sectionItems.items")
        .filterNot { isPromotion(it.at("content").typename()) || isPromotion(it.at("content.data").typename()) }
        .mapNotNull { card(it.at("content")) }
    if (items.isEmpty()) return null
    return Shelf(
        uri = section.str("uri"),
        title = section.str("data.title.transformedLabel") ?: section.str("data.title.text"),
        items = items,
        total = section.int("sectionItems.totalCount") ?: items.size,
    )
}

class SpotifyHome(private val gql: Gql) : Home {
    override suspend fun feed(filter: HomeFilter, itemsPerShelf: Int): HomeFeed = feed(filter.facet, itemsPerShelf)

    override suspend fun feed(facet: String, itemsPerShelf: Int): HomeFeed {
        val home = gql.query("home", vars(
            "timeZone" to TimeZone.getDefault().id, "sp_t" to "", "facet" to facet,
            "sectionItemsLimit" to itemsPerShelf, "homeEndUserIntegration" to "INTEGRATION_WEB_PLAYER",
            "includeEpisodeContentRatingsV2" to true, "includeHomeChapterVideoCards" to false,
        )).entity("data.home", "home")
        val filters = home.list("homeChips").mapNotNull { chip -> HomeFilter.entries.firstOrNull { it.facet == chip.str("id") } }
        return HomeFeed(
            greeting = home.str("greeting.transformedLabel") ?: "",
            filters = listOf(HomeFilter.ALL) + filters,
            shelves = home.list("sectionContainer.sections.items").mapNotNull(::shelf),
            chips = home.list("homeChips").mapNotNull(::homeChip),
        )
    }

    /** {id, label.transformedLabel, subChips[]}, as the Web Player reads it (a chip with no label is not shown there). */
    private fun homeChip(c: JsonElement): app.myspoti.api.HomeChip? {
        val id = c.str("id")?.takeIf { it.isNotBlank() } ?: return null
        val label = c.str("label.transformedLabel")?.takeIf { it.isNotBlank() } ?: return null
        return app.myspoti.api.HomeChip(id, label, c.list("subChips").mapNotNull(::homeChip))
    }

    override suspend fun categories(): List<Category> =
        gql.query("browseAll", vars(
            "pagePagination" to mapOf("offset" to 0, "limit" to 10),
            "sectionPagination" to mapOf("offset" to 0, "limit" to 99),
            "browseEndUserIntegration" to "INTEGRATION_WEB_PLAYER",
        )).list("data.browseStart.sections.items").flatMap { it.list("sectionItems.items") }.mapNotNull { item ->
            val c = item.obj("content.data.data.cardRepresentation") ?: item.obj("content.data.cardRepresentation") ?: return@mapNotNull null
            val uri = item.str("uri") ?: return@mapNotNull null
            Category(uri, c.str("title.transformedLabel") ?: "", images(c.list("artwork.sources")), c.str("backgroundColor.hex"))
        }

    override suspend fun whatsNew(offset: Int, limit: Int): Page<app.myspoti.api.Album> {
        val feed = gql.query("queryWhatsNewFeed", vars("offset" to offset, "limit" to limit, "onlyUnPlayedItems" to false))
            .at("data.whatsNewFeedItems")
        return page(feed, offset) { item ->
            val d = item.at("content.data")
            album(d)?.let { a -> if (a.type == "ALBUM" && d.str("albumType") != null) a.copy(type = d.str("albumType")!!) else a }
        }
    }

    // The Web Player's own page: 50 entries, the pill as `includedContentTypes` (none: both).
    override suspend fun whatsNewFeed(offset: Int, limit: Int, content: WhatsNewContent): Page<WhatsNewItem> {
        val feed = gql.query("queryWhatsNewFeed", vars(
            "offset" to offset, "limit" to limit, "onlyUnPlayedItems" to false,
            "includedContentTypes" to when (content) {
                WhatsNewContent.ALL -> emptyList()
                WhatsNewContent.MUSIC -> listOf("ALBUM")
                WhatsNewContent.PODCASTS -> listOf("EPISODE")
            },
            "includeEpisodeContentRatingsV2" to true,
        )).at("data.whatsNewFeedItems")
        return page(feed, offset, ::whatsNewItem)
    }

    // `$items` is an input object holding the list (a bare list is refused with 400), as the Web
    // Player sends it: {items: {items: [{id, state}]}}.
    override suspend fun markWhatsNewSeen(ids: List<String>) {
        if (ids.isEmpty()) return
        gql.query("SetItemsStateInWhatsNewFeed", vars("items" to mapOf("items" to ids.map { mapOf("id" to it, "state" to "SEEN") })))
    }

    override suspend fun category(uri: Uri): BrowsePage {
        val page = gql.query("browsePage", vars(
            "uri" to uri, "pagePagination" to mapOf("offset" to 0, "limit" to 10),
            "sectionPagination" to mapOf("offset" to 0, "limit" to 20),
            "browseEndUserIntegration" to "INTEGRATION_WEB_PLAYER", "includeEpisodeContentRatingsV2" to true,
        )).entity("data.browse", "browsePage")
        return BrowsePage(uri, page.str("header.title.transformedLabel") ?: "", page.list("sections.items").mapNotNull(::shelf))
    }
}

