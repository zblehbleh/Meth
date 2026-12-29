package com.meth.music.ui.screens

import com.meth.music.ui.motion.methFlingBehavior
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.clip
import androidx.compose.ui.Alignment
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.clickable
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Spacer
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.meth.music.ui.rememberIsForeground
import com.meth.music.R
import com.meth.music.extension.ExtensionHost
import com.meth.music.extension.InstalledExtension
import com.meth.music.ui.icons.SfIcons
import kotlinx.coroutines.launch

/**
 * Kilex Music: Settings → Extensions. Add an extension file (.kxt) and what it brings —
 * Spotify's mixes on Home, its playlists in the Library — appears; remove it and it's gone.
 * Drawn with METH's own settings groups and rows.
 */
@Composable
fun ExtensionsScreen(
    contentPadding: PaddingValues,
    /** A short message at the foot of the screen ("Spotify added"). */
    onMessage: (String) -> Unit,
) {
    val extensions by ExtensionHost.extensions.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    var adding by remember { mutableStateOf(false) }
    var removing by remember { mutableStateOf<InstalledExtension?>(null) }
    val added = stringResource(R.string.kilex_extension_added)

    // Signed in somewhere else in Settings since this page was last open: ask again.
    LaunchedEffect(Unit) { ExtensionHost.refreshStatus() }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        adding = true
        scope.launch {
            ExtensionHost.add(uri)
                .onSuccess { name -> onMessage(added.format(name)) }
                .onFailure { onMessage(it.message ?: "") }
            adding = false
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState(), flingBehavior = methFlingBehavior())
            .padding(contentPadding),
    ) {
        // METH: each extension as its own big card (logo, name, version, whether it works), then a
        // dashed card to add another. The same actions as before: remove, and add from a file.
        Spacer(Modifier.height(14.dp))
        extensions.forEach { extension ->
            ExtensionBigCard(extension, onRemove = { removing = extension })
        }
        AddExtensionCard(adding = adding, onClick = { picker.launch(arrayOf("*/*")) })
        Text(
            stringResource(R.string.kilex_extensions_footer),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 6.dp),
        )
        // METH: what an extension does for you, under its own name, then how extensions update.
        extensions.firstOrNull {
            it.connected && it.has(com.meth.music.extension.ExtensionFeature.LISTENS)
        }?.let { extension ->
            if (extension.has(com.meth.music.extension.ExtensionFeature.LISTENS)) {
                SettingsGroup(header = extension.name) { SendListensRows(extension) }
            }
        }
        if (extensions.isNotEmpty()) {
            SettingsGroup(header = stringResource(R.string.meth_extensions_updates_header)) { ExtensionAutoUpdateRow(onMessage) }
        }
        Column(
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 18.dp),
        ) {
            Text(
                stringResource(R.string.kilex_extensions_safety),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }

    removing?.let { extension ->
        com.meth.music.ui.components.MethAlertDialog(
            onDismissRequest = { removing = null },
            title = { Text(stringResource(R.string.kilex_extension_remove_title, extension.name)) },
            text = { Text(stringResource(R.string.kilex_extension_remove_body, extension.name)) },
            confirmButton = {
                TextButton(onClick = {
                    ExtensionHost.remove(extension.id)
                    removing = null
                }) { Text(stringResource(R.string.kilex_extension_remove), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { removing = null }) { Text(stringResource(android.R.string.cancel)) }
            },
        )
    }
}

/**
 * METH: "Update automatically" (once a day from METH's releases page), and a tap on the row checks
 * now. Updates only ever replace an extension the listener added, with a newer copy signed for METH.
 */
@Composable
private fun ExtensionAutoUpdateRow(onMessage: (String) -> Unit) {
    val auto by com.meth.music.data.settings.AppSettings.extensionAutoUpdate.collectAsStateWithLifecycle()
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    var checking by remember { mutableStateOf(false) }
    val upToDate = stringResource(R.string.meth_extensions_up_to_date)
    val updated = stringResource(R.string.meth_extension_updated)
    SettingsRow(
        icon = SfIcons.Download,
        title = stringResource(R.string.meth_extensions_auto_update),
        subtitle = stringResource(if (checking) R.string.meth_extensions_checking else R.string.meth_extensions_auto_update_subtitle),
        enabled = !checking,
        onClick = {
            if (!auto) return@SettingsRow
            checking = true
            scope.launch {
                val done = com.meth.music.extension.ExtensionUpdater.check(context.applicationContext, now = true)
                checking = false
                onMessage(if (done.isEmpty()) upToDate else updated.format(done.joinToString(", ")))
            }
        },
        trailing = {
            com.meth.music.ui.components.IosSwitch(
                checked = auto,
                onCheckedChange = com.meth.music.data.settings.AppSettings::setExtensionAutoUpdate,
            )
        },
    )
}

/**
 * METH: "Send listens to Spotify" and "Only on Wi-Fi". While on, the row says what the last song
 * did ("Sending: Song", "Not on Spotify: Song"), asked every 2 seconds while this page is open.
 */
@Composable
private fun SendListensRows(extension: InstalledExtension) {
    val on by com.meth.music.data.settings.AppSettings.sendListens.collectAsStateWithLifecycle()
    val activity by com.meth.music.data.settings.AppSettings.listenActivity.collectAsStateWithLifecycle()
    val discordConnected by com.meth.music.data.settings.AppSettings.discordToken.collectAsStateWithLifecycle()
    val wifiOnly by com.meth.music.data.settings.AppSettings.sendListensWifiOnly.collectAsStateWithLifecycle()
    var status by remember { mutableStateOf<String?>(null) }
    val foreground = rememberIsForeground()
    LaunchedEffect(on, foreground, extension.id, extension.connected) {
        if (!on || !extension.connected) {
            status = null
            return@LaunchedEffect
        }
        if (!foreground) return@LaunchedEffect
        while (true) {
            status = com.meth.music.extension.ExtensionCalls.listenStatus(extension)
            kotlinx.coroutines.delay(2_000)
        }
    }
    SettingsRow(
        icon = SfIcons.Radio,
        title = stringResource(R.string.meth_send_listens, extension.name),
        // METH: the line says plainly what the switch does now. While on, a song-by-song status
        // shows once there is one; the extension's resting words ("Off", "Paused", "Playing
        // from Spotify") never show while on, so the line can't read as off when it's on.
        // A status that reads like a web address (an older extension's) is never shown.
        subtitle = when {
            !on -> stringResource(R.string.meth_send_listens_subtitle, extension.name)
            !activity -> stringResource(R.string.meth_send_listens_activity_off, extension.name)
            else -> status?.takeIf { sendStatusShown(it) } ?: stringResource(R.string.meth_send_listens_on, extension.name)
        },
        onClick = { com.meth.music.data.settings.AppSettings.setSendListens(!on) },
        trailing = {
            com.meth.music.ui.components.IosSwitch(
                checked = on,
                onCheckedChange = com.meth.music.data.settings.AppSettings::setSendListens,
            )
        },
    )
    if (on) {
        SettingsRow(
            icon = SfIcons.Sparkles,
            title = stringResource(R.string.meth_listen_activity),
            subtitle = stringResource(
                if (discordConnected.isBlank()) R.string.meth_listen_activity_needs_discord
                else R.string.meth_listen_activity_subtitle,
            ),
            onClick = { com.meth.music.data.settings.AppSettings.setListenActivity(!activity) },
            trailing = {
                com.meth.music.ui.components.IosSwitch(
                    checked = activity,
                    onCheckedChange = com.meth.music.data.settings.AppSettings::setListenActivity,
                )
            },
        )
        SettingsRow(
            icon = SfIcons.Wifi,
            title = stringResource(R.string.meth_send_listens_wifi, extension.name),
            subtitle = stringResource(R.string.meth_send_listens_wifi_subtitle),
            onClick = { com.meth.music.data.settings.AppSettings.setSendListensWifiOnly(!wifiOnly) },
            trailing = {
                com.meth.music.ui.components.IosSwitch(
                    checked = wifiOnly,
                    onCheckedChange = com.meth.music.data.settings.AppSettings::setSendListensWifiOnly,
                )
            },
        )
    }
    SentListensRows(extension)
}

/** METH: the plain list of songs METH sent to the service's history. Tap to show or hide it. */
@Composable
private fun SentListensRows(extension: InstalledExtension) {
    val context = androidx.compose.ui.platform.LocalContext.current
    LaunchedEffect(Unit) {
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { com.meth.music.extension.SentListens.load(context) }
    }
    val sent by com.meth.music.extension.SentListens.entries.collectAsStateWithLifecycle()
    var open by remember { mutableStateOf(false) }
    SettingsRow(
        icon = SfIcons.History,
        title = stringResource(R.string.meth_sent_listens, extension.name),
        subtitle = stringResource(R.string.meth_sent_listens_sub, extension.name),
        onClick = { open = !open },
    )
    if (!open) return
    if (sent.isEmpty()) {
        SettingsRow(icon = SfIcons.Info, title = stringResource(R.string.meth_sent_listens_empty))
        return
    }
    sent.take(100).forEach { entry ->
        SettingsRow(
            icon = SfIcons.Radio,
            title = entry.title,
            subtitle = entry.artist + " · " + android.text.format.DateUtils.getRelativeTimeSpanString(entry.atMs),
        )
    }
    SettingsRow(
        icon = SfIcons.Trash,
        title = stringResource(R.string.meth_sent_listens_clear),
        onClick = { com.meth.music.extension.SentListens.clear(context) },
    )
}

/** METH: one added extension as a big card: its logo, name and version, a dot that says if it works. */
@Composable
private fun ExtensionBigCard(extension: InstalledExtension, onRemove: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .clip(CardShape)
            .background(cardColor())
            .border(1.5.dp, colors.primary.copy(alpha = if (extension.connected) 0.55f else 0.15f), CardShape)
            .padding(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            com.meth.music.ui.components.SourceMark(
                com.meth.music.data.model.Provider.EXTENSION,
                extension.name,
                size = 46.dp,
            )
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(extension.name, style = MaterialTheme.typography.titleLarge, color = colors.onBackground)
                Text(
                    stringResource(R.string.meth_ext_version, extension.info.version),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant,
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            val ok = extension.connected
            Box(
                Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(if (ok) Color(0xFF23A55A) else colors.error),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                if (ok) stringResource(R.string.meth_ext_working)
                else extension.status.hint ?: stringResource(R.string.kilex_extension_not_ready),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onBackground,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = onRemove) {
                Text(stringResource(R.string.kilex_extension_remove), color = colors.error)
            }
        }
    }
}

/** METH: the dashed "Add an extension" card; tap to pick a .kxt file. */
@Composable
private fun AddExtensionCard(adding: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val dash = colors.onSurfaceVariant.copy(alpha = 0.5f)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .clip(CardShape)
            .drawBehind {
                val stroke = 1.5.dp.toPx()
                drawRoundRect(
                    color = dash,
                    topLeft = Offset(stroke / 2, stroke / 2),
                    size = Size(size.width - stroke, size.height - stroke),
                    cornerRadius = CornerRadius(24.dp.toPx() - stroke / 2),
                    style = Stroke(width = stroke, pathEffect = PathEffect.dashPathEffect(floatArrayOf(10.dp.toPx(), 7.dp.toPx()))),
                )
            }
            .clickable(enabled = !adding, onClick = onClick)
            .padding(16.dp),
    ) {
        IconWell(SfIcons.Add, size = 46.dp, tint = colors.primary)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(
                stringResource(if (adding) R.string.kilex_extension_adding else R.string.kilex_extension_add),
                style = MaterialTheme.typography.titleMedium,
                color = colors.onBackground,
            )
            Text(
                stringResource(R.string.kilex_extension_add_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant,
            )
        }
    }
}

/** METH: whether the extension's listen status is worth showing under the switch while it is on. */
private fun sendStatusShown(status: String): Boolean {
    val plain = status.trim()
    if (plain.isEmpty() || "://" in plain || "http" in plain || ".com" in plain) return false
    return plain !in setOf("Off", "Paused", "Playing from Spotify")
}
