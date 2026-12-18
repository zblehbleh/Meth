package com.meth.music.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.unit.dp
import com.meth.music.data.model.ShelfItem
import com.meth.music.sharedui.resources.Res
import com.meth.music.sharedui.resources.cancel
import com.meth.music.sharedui.resources.library_search_hint
import com.meth.music.ui.components.PAGE_GUTTER
import com.meth.music.ui.components.SearchField
import kotlinx.coroutines.flow.MutableStateFlow
import org.jetbrains.compose.resources.stringResource

/**
 * METH: search inside the Library. The top bar's magnifier (Library tab only, beside History)
 * opens it; the list then shows only what matches, from every service and every kind (playlists,
 * mixes, albums, artists, podcasts, library songs, downloads, folders), by name or by who made it.
 * Nothing goes to the network: it reads what the Library already holds.
 */
object LibrarySearch {
    val open = MutableStateFlow(false)
    val query = MutableStateFlow("")

    fun close() {
        open.value = false
        query.value = ""
    }
}

/** Every word typed is found in the name or in the line under it (artist, creator), any case. */
internal fun ShelfItem.matchesLibrarySearch(query: String): Boolean {
    val words = query.trim().lowercase().split(Regex("\\s+")).filter { it.isNotEmpty() }
    if (words.isEmpty()) return true
    val text = (title + " " + subtitle).lowercase()
    return words.all { it in text }
}

/** The search box over the Library list, with Cancel beside it. The keyboard opens at once. */
@Composable
internal fun LibrarySearchBar(query: String, onQuery: (String) -> Unit) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.padding(start = PAGE_GUTTER, end = 8.dp, top = 4.dp, bottom = 12.dp),
    ) {
        SearchField(
            query = query,
            onQueryChange = onQuery,
            onSubmit = {},
            focusRequester = focus,
            placeholder = stringResource(Res.string.library_search_hint),
            modifier = Modifier.weight(1f),
        )
        Text(
            stringResource(Res.string.cancel),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier
                .padding(start = 4.dp)
                .clip(RoundedCornerShape(8.dp))
                .clickable { LibrarySearch.close() }
                .padding(horizontal = 10.dp, vertical = 8.dp),
        )
    }
}
