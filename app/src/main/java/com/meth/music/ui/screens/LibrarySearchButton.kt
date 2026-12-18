package com.meth.music.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.meth.music.R

/**
 * METH: the Library tab's search button, beside History in the top bar. A tap opens the search
 * box over the Library list (see [LibrarySearch]); a second tap, Back, or leaving the tab closes it.
 * Kept out of MainActivity, whose BitChordApp is at the JVM method-size limit.
 */
@Composable
fun LibrarySearchButton() {
    val open by LibrarySearch.open.collectAsStateWithLifecycle()
    BackHandler(enabled = open) { LibrarySearch.close() }
    DisposableEffect(Unit) { onDispose { LibrarySearch.close() } }
    IconButton(onClick = { if (open) LibrarySearch.close() else LibrarySearch.open.value = true }) {
        Icon(
            androidx.compose.material.icons.Icons.Rounded.Search,
            contentDescription = stringResource(R.string.meth_library_search),
            tint = if (open) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
        )
    }
}
