package com.meth.music.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.meth.music.R
import com.meth.music.data.settings.AppSettings

/**
 * METH: the genres the listener never wants to hear, one per line. Whole-line
 * editing rather than a row of switches because the genre names come from the
 * music databases ("bongo flava", "afro house") and cannot all be listed up
 * front. Saving replaces the set in Settings.
 */
@Composable
internal fun BlockedGenresDialog(blocked: Set<String>, onClose: () -> Unit) {
    var input by remember { mutableStateOf(blocked.sorted().joinToString("\n")) }
    MethAlertDialog(
        onDismissRequest = onClose,
        title = { Text(stringResource(R.string.blocked_genres_title)) },
        text = {
            Column {
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    label = { Text(stringResource(R.string.blocked_genres_hint)) },
                    minLines = 3,
                    maxLines = 6,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val next = input.split('\n', ',').map { it.trim().lowercase() }.filter { it.isNotEmpty() }.toSet()
                // Replace rather than diff: what is typed is exactly what is blocked.
                blocked.forEach { if (it !in next) AppSettings.setGenreBlocked(it, false) }
                next.forEach { AppSettings.setGenreBlocked(it, true) }
                onClose()
            }) {
                Text(stringResource(R.string.save))
            }
        },
        dismissButton = {
            TextButton(onClick = onClose) {
                Text(stringResource(R.string.cancel))
            }
        },
    )
}
