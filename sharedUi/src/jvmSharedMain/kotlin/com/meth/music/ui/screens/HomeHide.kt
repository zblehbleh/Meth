package com.meth.music.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.meth.music.data.model.HomeShelf
import com.meth.music.data.model.ShelfItem
import com.meth.music.ui.AppUi
import kotlinx.coroutines.delay
import com.meth.music.sharedui.resources.Res
import com.meth.music.sharedui.resources.meth_home_removed
import com.meth.music.sharedui.resources.meth_undo
import kotlinx.coroutines.flow.MutableStateFlow
import org.jetbrains.compose.resources.stringResource

/**
 * METH: "Remove from Home" (a listener's request: Spotify's app can drop a tile from Jump back in).
 * Spotify gives other apps no way to change your recents, so METH keeps its own list of hidden
 * Home items on the phone ([AppUi.host] stores it). Works on every Home row, YouTube and Spotify.
 * Only items with a page (playlists, albums, artists) can be hidden: keyed by their browse id.
 */
object HomeHide {
    /** The Home item whose long-press menu is open, and when; the menu offers Remove for it. */
    @Volatile private var menuKey: String? = null
    @Volatile private var menuAt = 0L

    /** The item just removed, for the Undo bar; null when there is nothing to undo. */
    val justRemoved = MutableStateFlow<String?>(null)

    fun noteMenu(item: ShelfItem) {
        menuKey = item.browseId
        menuAt = System.currentTimeMillis()
    }

    /** True when the menu for [browseId] was opened from Home a moment ago. */
    fun menuIsFromHome(browseId: String?): Boolean =
        browseId != null && browseId == menuKey && System.currentTimeMillis() - menuAt < MENU_WINDOW_MS

    fun remove(browseId: String) {
        AppUi.host.setHomeHidden(AppUi.host.homeHidden.value + browseId)
        menuKey = null
        justRemoved.value = browseId
    }

    fun undo() {
        val id = justRemoved.value ?: return
        AppUi.host.setHomeHidden(AppUi.host.homeHidden.value - id)
        justRemoved.value = null
    }

    /** [shelves] without the hidden items; a shelf left empty goes too. */
    fun filter(shelves: List<HomeShelf>, hidden: Set<String>): List<HomeShelf> =
        if (hidden.isEmpty()) shelves
        else shelves.mapNotNull { shelf ->
            val kept = shelf.items.filterNot { it.browseId != null && it.browseId in hidden }
            when {
                kept.size == shelf.items.size -> shelf
                kept.isEmpty() -> null
                else -> shelf.copy(items = kept)
            }
        }

    private const val MENU_WINDOW_MS = 5 * 60_000L
}

/** METH: "Removed from Home · Undo", for a few seconds after Remove from Home. */
@Composable
internal fun HomeHideUndoBar(modifier: Modifier = Modifier) {
    val removed by HomeHide.justRemoved.collectAsStateWithLifecycle()
    LaunchedEffect(removed) {
        if (removed != null) {
            delay(5_000)
            HomeHide.justRemoved.value = null
        }
    }
    AnimatedVisibility(
        removed != null,
        modifier = modifier,
        enter = fadeIn() + slideInVertically { it },
        exit = fadeOut() + slideOutVertically { it },
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp)
                .clip(RoundedCornerShape(16.dp)).background(Color(0xF0222226))
                .padding(start = 18.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(stringResource(Res.string.meth_home_removed), color = Color.White, fontSize = 14.sp, modifier = Modifier.weight(1f))
            Spacer(Modifier.width(8.dp))
            Text(
                stringResource(Res.string.meth_undo), color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.clip(CircleShape).clickable { HomeHide.undo() }
                    .padding(horizontal = 14.dp, vertical = 8.dp),
            )
        }
    }
}
