package com.meth.music.ui.library

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.meth.music.R
import com.meth.music.data.settings.AppSettings
import com.meth.music.extension.ExtensionFeature
import com.meth.music.extension.ExtensionHost
import com.meth.music.ui.MainViewModel

/**
 * METH: the Spotify add-on is installed but no Spotify account is in. A card at the head of the
 * Library says so, with one button to the Spotify sign-in (where a new listener can also sign up,
 * free). Closing it hides it until the app is opened again. Null when there is nothing to say.
 */
@Composable
fun connectSpotifyCard(viewModel: MainViewModel, onConnect: () -> Unit): (@Composable () -> Unit)? {
    val extensions by ExtensionHost.extensions.collectAsStateWithLifecycle()
    val token by AppSettings.spotifySpdcToken.collectAsStateWithLifecycle()
    // A sign-in just finished: ask the add-on again, then fill the Library with it.
    LaunchedEffect(token) {
        if (token.isNotBlank()) {
            ExtensionHost.refreshStatus()
            kotlinx.coroutines.delay(REFRESH_AFTER_SIGN_IN_MS)
            viewModel.loadLibrary()
        }
    }
    val waiting = extensions.firstOrNull { !it.connected && it.has(ExtensionFeature.LIBRARY) } ?: return null
    var closed by rememberSaveable { mutableStateOf(false) }
    if (closed) return null
    return { ConnectCard(name = waiting.name, onConnect = onConnect, onClose = { closed = true }) }
}

@Composable
private fun ConnectCard(name: String, onConnect: () -> Unit, onClose: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
    ) {
        Column(Modifier.padding(start = 18.dp, end = 6.dp, top = 6.dp, bottom = 16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.meth_connect_title, name),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f).padding(top = 8.dp),
                )
                IconButton(onClick = onClose) {
                    Icon(
                        Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.meth_connect_close),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
            Text(
                stringResource(R.string.meth_connect_body, name),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(end = 12.dp),
            )
            Spacer(Modifier.size(12.dp))
            Row(horizontalArrangement = Arrangement.Start) {
                Button(onClick = onConnect, shape = RoundedCornerShape(50)) {
                    Text(stringResource(R.string.meth_connect_button, name))
                }
                Spacer(Modifier.width(8.dp))
            }
        }
    }
}

private const val REFRESH_AFTER_SIGN_IN_MS = 1_200L
