package com.meth.music.data.hub

import com.meth.music.data.model.HomeShelf
import com.meth.music.data.model.ShelfItem
import com.meth.music.data.model.ShelfLayout
import com.meth.music.data.model.Song

/**
 * Kilex Music: the two rows Kilex adds to Home itself, when the service's own feed has none.
 *
 * - **Speed dial**: the places you go back to — pinned playlists first, then the rest of your
 *   Library, from every service on it (YouTube Music and extensions alike), as a tile grid.
 * - **Quick picks**: songs to play right now, picked from a radio of what you played last,
 *   without the songs already in Recents.
 *
 * Both have fixed ids, so Customise Home can move or hide them like any other row.
 */
object HomeExtras {
    const val SPEED_DIAL_ID = "kilex:speed-dial"
    const val QUICK_PICKS_ID = "kilex:quick-picks"
    const val FORGOTTEN_ID = "kilex:forgotten"
    const val SPEED_DIAL_TITLE = "Speed dial"
    const val QUICK_PICKS_TITLE = "Quick picks"
    const val FORGOTTEN_TITLE = "Forgotten favourites"

    /** Two pages of nine. */
    const val SPEED_DIAL_MAX = 18
    const val QUICK_PICKS_MAX = 20
    private const val MIN_ITEMS = 4

    /** Speed dial from the Library's cards; null with too few to make a grid worth showing. */
    fun speedDial(library: List<HomeShelf>, pinned: List<String>): HomeShelf? {
        val cards = library.flatMap { it.items }.filter { it.browseId != null }.distinctBy { it.browseId }
        if (cards.size < MIN_ITEMS) return null
        val pinnedRank = pinned.withIndex().associate { (i, id) -> id to i }
        val ordered = cards.withIndex()
            .sortedWith(compareBy({ pinnedRank[it.value.browseId] ?: Int.MAX_VALUE }, { it.index }))
            .map { it.value }
            .take(SPEED_DIAL_MAX)
        return HomeShelf(SPEED_DIAL_TITLE, ordered, layout = ShelfLayout.SPEED_DIAL, id = SPEED_DIAL_ID)
    }

    /** Quick picks from a radio's [songs], leaving out [played] (Recents' songs). */
    fun quickPicks(songs: List<Song>, played: Set<String>): HomeShelf? {
        val items = songs.asSequence()
            .filter { it.videoId !in played }
            .distinctBy { it.videoId }
            .take(QUICK_PICKS_MAX)
            .map { ShelfItem(it.title, it.artist, it.thumbnailUrl, it.videoId, null, isVideo = it.isVideo) }
            .toList()
        if (items.size < MIN_ITEMS) return null
        return HomeShelf(QUICK_PICKS_TITLE, items, layout = ShelfLayout.LIST, id = QUICK_PICKS_ID)
    }

    /**
     * Songs played a lot and then left alone for months, as [forgotten] found
     * them. Null below [MIN_ITEMS]: three rows of a shelf that claims you miss
     * them reads as a bug, not a memory.
     */
    fun forgotten(songs: List<Song>): HomeShelf? {
        val items = songs.distinctBy { it.videoId }
            .map { ShelfItem(it.title, it.artist, it.thumbnailUrl, it.videoId, null, isVideo = it.isVideo) }
        if (items.size < MIN_ITEMS) return null
        return HomeShelf(FORGOTTEN_TITLE, items, layout = ShelfLayout.LIST, id = FORGOTTEN_ID)
    }

    /**
     * Quick picks for a chosen mood: songs from the mood's own rows, taken a row at a time in
     * turn (so one row doesn't fill it), with no song twice. Null when the mood has too few.
     */
    fun moodQuickPicks(moodShelves: List<HomeShelf>): HomeShelf? {
        val rows = moodShelves.filter { it.layout != ShelfLayout.SPEED_DIAL }
            .map { shelf -> shelf.items.filter { it.videoId != null } }
            .filter { it.isNotEmpty() }
        val seen = mutableSetOf<String>()
        val items = mutableListOf<ShelfItem>()
        var depth = 0
        while (items.size < QUICK_PICKS_MAX && rows.any { depth < it.size }) {
            rows.forEach { row -> row.getOrNull(depth)?.let { if (items.size < QUICK_PICKS_MAX && seen.add(it.videoId!!)) items += it } }
            depth++
        }
        if (items.size < MIN_ITEMS) return null
        return HomeShelf(QUICK_PICKS_TITLE, items, layout = ShelfLayout.LIST, id = QUICK_PICKS_ID)
    }

    /**
     * A mood's Home: Speed dial on top, tuned to the mood, then the mood's Quick picks, then its
     * rows.
     */
    fun forMood(moodShelves: List<HomeShelf>, speedDial: HomeShelf?, moodTitle: String = ""): List<HomeShelf> =
        place(moodShelves, moodSpeedDial(moodShelves, speedDial, moodTitle), moodQuickPicks(moodShelves), recentsTitle = "")

    /**
     * Speed dial for a chosen mood, so it changes with the mood instead of standing still: your
     * own playlists that name the mood first ("Workout mix" under Workout), then the mood's own
     * playlists and albums, taken a row at a time in turn — so with both services on Home, both
     * services' picks are in it. Null when there is too little to fill a grid; the usual Speed
     * dial then stays.
     */
    fun moodSpeedDial(moodShelves: List<HomeShelf>, speedDial: HomeShelf?, moodTitle: String): HomeShelf? {
        val words = moodTitle.lowercase().split(' ', '&', '/', '-').filter { it.length >= 3 }
        val mine = speedDial?.items.orEmpty().filter { item ->
            words.isNotEmpty() && words.any { item.title.contains(it, ignoreCase = true) }
        }
        val rows = moodShelves.filter { it.layout != ShelfLayout.SPEED_DIAL }
            .map { shelf -> shelf.items.filter { it.browseId != null } }
            .filter { it.isNotEmpty() }
        val picks = mutableListOf<ShelfItem>()
        var depth = 0
        while (picks.size < SPEED_DIAL_MAX && rows.any { depth < it.size }) {
            rows.forEach { row -> row.getOrNull(depth)?.let { picks += it } }
            depth++
        }
        val items = (mine + picks).distinctBy { it.browseId }.take(SPEED_DIAL_MAX)
        if (items.size < MIN_ITEMS) return speedDial
        return HomeShelf(SPEED_DIAL_TITLE, items, layout = ShelfLayout.SPEED_DIAL, id = SPEED_DIAL_ID)
    }

    /** The song a Quick picks radio starts from: the newest played, or else the first one on Home. */
    fun quickPicksSeed(shelves: List<HomeShelf>, recentsTitle: String): ShelfItem? =
        (shelves.firstOrNull { it.title == recentsTitle } ?: shelves.firstOrNull { it.layout == ShelfLayout.LIST })
            ?.items?.firstOrNull { it.videoId != null }

    /**
     * [shelves] with Speed dial at the top and Quick picks just after Recents. Either is left out
     * when the feed already has its own (YouTube sends Speed dial and Quick picks to some
     * accounts), so Home never shows two.
     */
    fun place(
        shelves: List<HomeShelf>,
        speedDial: HomeShelf?,
        quickPicks: HomeShelf?,
        recentsTitle: String,
        forgotten: HomeShelf? = null,
        nearYou: HomeShelf? = null,
    ): List<HomeShelf> {
        val dial = speedDial?.takeIf { shelves.none { it.layout == ShelfLayout.SPEED_DIAL } }
        val picks = quickPicks?.takeIf { shelves.none { it.title.contains("quick pick", ignoreCase = true) } }
        val old = forgotten?.takeIf { shelves.none { it.id == FORGOTTEN_ID } }
        val gigs = nearYou?.takeIf { shelves.none { it.id == nearYou.id } }
        if (dial == null && picks == null && old == null && gigs == null) return shelves
        val out = shelves.toMutableList()
        if (picks != null) {
            val recents = out.indexOfFirst { it.title == recentsTitle }
            out.add(recents + 1, picks)
        }
        // Gigs sit just above the service's rows: a night out is timely.
        if (gigs != null) out.add(0, gigs)
        // Under the service's own rows: a memory is worth less than today's music.
        if (old != null) out.add(old)
        if (dial != null) out.add(0, dial)
        return out
    }
}
