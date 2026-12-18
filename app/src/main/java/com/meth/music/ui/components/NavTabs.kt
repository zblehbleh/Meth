package com.meth.music.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.meth.music.data.settings.AppSettings

/**
 * METH: which tabs the nav bar shows, and in what order (Settings → Nav bar).
 *
 * A tab's number is its place in the app's own list (Home 0, Explore 1, Radio 2, Library 3,
 * Search 4), the same numbers MainActivity's TAB_ constants use. The listener can move Home,
 * Explore, Radio and Library, and turn Explore and Radio off. Home and Library always stay, so
 * nobody is locked out of their music, and Search stays last: the glass bar draws the last tab
 * as its own circle.
 */
object NavTabs {
    /** The tabs that can move, by key, in the usual order; a key's index is its tab number. */
    val KEYS = listOf("home", "explore", "radio", "library")

    /** Tabs that can't be turned off. */
    val FIXED = setOf("home", "library")

    /** Search's tab number: always shown, always last. */
    const val SEARCH = 4

    /** The saved [order] with any missing tab put back at its usual place, and unknown keys left out. */
    fun ordered(order: List<String>): List<String> {
        val known = order.filter { it in KEYS }.distinct()
        return known + KEYS.filter { it !in known }
    }

    /** The tab numbers the bar shows, left to right. */
    fun shown(order: List<String>, hidden: Set<String>): List<Int> =
        ordered(order).filter { it in FIXED || it !in hidden }.map { KEYS.indexOf(it) } + SEARCH
}

/** METH: [NavTabs.shown] from the saved settings, kept current. */
@Composable
fun rememberShownTabs(): List<Int> {
    val order by AppSettings.navTabOrder.collectAsStateWithLifecycle()
    val hidden by AppSettings.navTabHidden.collectAsStateWithLifecycle()
    return remember(order, hidden) { NavTabs.shown(order, hidden) }
}

/** METH: the bar's tabs after Settings → Nav bar, with the picked one and a tap mapped back. */
class BarTabs(val tabs: List<BottomTab>, val selected: Int, val select: (Int) -> Unit)

/**
 * METH: [all] (the app's full list, by tab number) cut down and ordered as Settings → Nav bar says.
 * A tab turned off while it is open stays in the bar until the listener leaves it, so nothing
 * moves under them. Lists that are not the app's five tabs are left as they are.
 */
@Composable
fun rememberBarTabs(all: List<BottomTab>, selectedTab: Int, onTabSelected: (Int) -> Unit): BarTabs {
    val saved = rememberShownTabs()
    val shown = when {
        all.size != NavTabs.SEARCH + 1 -> all.indices.toList()
        selectedTab in saved || selectedTab !in all.indices -> saved
        else -> saved.dropLast(1) + selectedTab + NavTabs.SEARCH
    }
    val select by androidx.compose.runtime.rememberUpdatedState(onTabSelected)
    return remember(all, shown, selectedTab) {
        BarTabs(shown.map { all[it] }, shown.indexOf(selectedTab).coerceAtLeast(0)) { select(shown[it]) }
    }
}
