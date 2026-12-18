package com.meth.music.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.meth.music.R
import com.meth.music.data.settings.AppSettings
import com.meth.music.ui.theme.methAccent
import kotlinx.coroutines.delay

/**
 * METH: the main Settings page's search: a round pill whose hint changes every few seconds
 * ("Try 'crossfade'") so people learn what they can find, an accent outline while typing,
 * and a clear button. [onFocus] tells the page when to show recent and popular searches.
 */
@Composable
internal fun SettingsSearchPill(
    query: String,
    onQueryChange: (String) -> Unit,
    onFocus: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val accent = methAccent()
    val focusManager = LocalFocusManager.current
    var focused by remember { mutableStateOf(false) }
    val hints = stringArrayResource(R.array.meth_settings_search_tries)
    var hintAt by remember { mutableIntStateOf(0) }
    LaunchedEffect(hints.size) {
        while (hints.isNotEmpty()) {
            delay(3_500)
            hintAt = (hintAt + 1) % hints.size
        }
    }
    Row(
        modifier
            .fillMaxWidth()
            .height(50.dp)
            .clip(RoundedCornerShape(50))
            .background(cardColor())
            .border(
                BorderStroke(1.dp, if (focused) accent.copy(alpha = 0.8f) else MaterialTheme.colorScheme.onBackground.copy(alpha = 0.08f)),
                RoundedCornerShape(50),
            )
            .padding(start = 16.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Rounded.Search, null, Modifier.size(22.dp), tint = if (focused) accent else MaterialTheme.colorScheme.onBackground)
        Spacer(Modifier.width(10.dp))
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            if (query.isEmpty()) {
                if (focused || hints.isEmpty()) {
                    Text(
                        stringResource(R.string.settings_search_hint),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                } else {
                    AnimatedContent(
                        targetState = hintAt,
                        transitionSpec = {
                            (slideInVertically { it / 2 } + fadeIn()) togetherWith (slideOutVertically { -it / 2 } + fadeOut())
                        },
                        label = "searchHint",
                    ) { i ->
                        Text(
                            stringResource(R.string.meth_settings_search_try, hints[i % hints.size]),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onBackground),
                cursorBrush = SolidColor(accent),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = {
                    AppSettings.addSettingsRecent(query)
                    focusManager.clearFocus()
                }),
                modifier = Modifier
                    .fillMaxWidth()
                    .onFocusChanged {
                        focused = it.isFocused
                        onFocus(it.isFocused)
                    },
            )
        }
        if (query.isNotEmpty()) {
            Box(
                Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .clickable { onQueryChange("") },
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.Close, stringResource(R.string.meth_settings_search_clear), Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** METH: under the pill while it is tapped and empty: your recent searches, then popular ones. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SettingsSearchSuggestions(onPick: (String) -> Unit) {
    val recent by AppSettings.settingsRecent.collectAsStateWithLifecycle()
    val popular = stringArrayResource(R.array.meth_settings_search_popular)
    Column(Modifier.fillMaxWidth().padding(horizontal = GROUP_INSET + 4.dp)) {
        if (recent.isNotEmpty()) {
            Row(Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.meth_settings_search_recent),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f).padding(start = 2.dp),
                )
                Text(
                    stringResource(R.string.meth_settings_search_clear_recent),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .clickable { AppSettings.clearSettingsRecent() }
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                recent.forEach { SearchChip(it, history = true) { onPick(it) } }
            }
        }
        Text(
            stringResource(R.string.meth_settings_search_popular),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(start = 2.dp, top = 16.dp, bottom = 8.dp),
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            popular.forEach { SearchChip(it, history = false) { onPick(it) } }
        }
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun SearchChip(text: String, history: Boolean, onClick: () -> Unit) {
    Row(
        Modifier
            .clip(RoundedCornerShape(50))
            .background(cardColor())
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (history) {
            Icon(Icons.Rounded.History, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.width(6.dp))
        }
        Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onBackground)
    }
}

/**
 * METH: [text] with every typed word lit in the accent (bold), for the search results. Words are
 * matched the way [SettingsSearch] matches them: anywhere, any case.
 */
internal fun highlightMatches(text: String, query: String, accent: Color): AnnotatedString {
    val words = query.trim().split(' ').filter { it.isNotBlank() }
    if (words.isEmpty()) return AnnotatedString(text)
    val lit = BooleanArray(text.length)
    words.forEach { w ->
        var from = 0
        while (true) {
            val at = text.indexOf(w, from, ignoreCase = true)
            if (at < 0) break
            for (i in at until (at + w.length).coerceAtMost(text.length)) lit[i] = true
            from = at + w.length
        }
    }
    return buildAnnotatedString {
        var i = 0
        while (i < text.length) {
            val on = lit[i]
            var j = i
            while (j < text.length && lit[j] == on) j++
            if (on) {
                pushStyle(SpanStyle(fontWeight = FontWeight.Bold, background = accent.copy(alpha = 0.28f)))
                append(text.substring(i, j))
                pop()
            } else {
                append(text.substring(i, j))
            }
            i = j
        }
    }
}
