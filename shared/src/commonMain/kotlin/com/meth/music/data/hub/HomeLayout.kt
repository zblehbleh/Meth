package com.meth.music.data.hub

import com.meth.music.data.model.HomeShelf
import com.meth.music.data.model.Provider

/**
 * Kilex Music: how the listener arranged Home — which rows go first, and which are hidden.
 *
 * Only the rows the listener touched are written down ([order] holds every row they could see
 * when they last moved one). A row the service adds later has no place in [order]; it stays
 * just after the row it followed in the service's own feed, so a new row turns up near where
 * the service meant it, instead of everything new piling up at the bottom.
 */
data class HomeLayout(
    val order: List<String> = emptyList(),
    val hidden: Set<String> = emptySet(),
) {
    val isDefault: Boolean get() = order.isEmpty() && hidden.isEmpty()

    /** [shelves] in the listener's order, hidden ones included (Customise Home lists them). */
    fun arrange(shelves: List<HomeShelf>): List<HomeShelf> {
        if (order.isEmpty()) return shelves
        val rankOf = order.withIndex().associate { (i, key) -> key to i.toDouble() }
        var previous = -1.0
        var step = 0
        val ranked = shelves.map { shelf ->
            val known = rankOf[shelf.layoutKey]
            val rank = if (known != null) {
                step = 0
                known
            } else {
                // Just after the row before it, in feed order.
                step++
                previous + step / 1000.0
            }
            if (known != null) previous = known
            rank to shelf
        }
        return ranked.sortedBy { it.first }.map { it.second }
    }

    /** What Home draws: arranged, without the hidden rows. */
    fun apply(shelves: List<HomeShelf>): List<HomeShelf> =
        arrange(shelves).filterNot { it.layoutKey in hidden }

    /** After a drag: [keys] is the list as the listener now sees it. Rows not on screen keep their place. */
    fun reordered(keys: List<String>): HomeLayout {
        val shown = keys.toSet()
        return copy(order = keys + order.filterNot { it in shown })
    }

    fun toggled(key: String): HomeLayout =
        copy(hidden = if (key in hidden) hidden - key else hidden + key)
}

/** A row's name in [HomeLayout]: its service, and its own id or else its title. */
val HomeShelf.layoutKey: String
    get() = provider.name + ":" + (id ?: title.trim().lowercase())

/**
 * Kilex Music: one Home from the services in [providers], first one first.
 *
 * Two services take turns, a row each, so the top of Home has both without one burying the
 * other; when one runs out, the other's rows follow. A service whose feed isn't here yet (null)
 * simply adds nothing, so Home fills in as each answers.
 */
object HomeMix {
    fun mix(feeds: Map<Provider, List<HomeShelf>?>, providers: List<Provider>): List<HomeShelf> {
        val lists = providers.mapNotNull { feeds[it] }.filter { it.isNotEmpty() }
        if (lists.size <= 1) return lists.firstOrNull().orEmpty()
        val out = ArrayList<HomeShelf>(lists.sumOf { it.size })
        val longest = lists.maxOf { it.size }
        for (i in 0 until longest) lists.forEach { list -> list.getOrNull(i)?.let(out::add) }
        return out
    }
}
