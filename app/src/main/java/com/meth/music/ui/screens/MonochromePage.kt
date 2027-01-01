package com.meth.music.ui.screens

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import com.meth.music.data.sources.MonochromeSession
import com.meth.music.ui.motion.methFlingBehavior
import com.meth.music.playback.toMediaItem
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.meth.music.R
import com.meth.music.data.sources.MonochromeSource
import com.meth.music.data.sources.SourceKind
import com.meth.music.data.sources.SourceRegistry
import com.meth.music.ui.components.IosSwitch
import com.meth.music.ui.icons.SfIcons
import kotlinx.coroutines.launch

private val Good = Color(0xFF34C759)
private val Bad = Color(0xFFFF453A)

/**
 * METH: the Monochrome page, opened from the Lossless card in Settings → Sources. Like a
 * module's own page: what it is and whether it works, an on/off switch, its servers (checked
 * with one tap; a dead one hands over to the next on its own, and more can be added), and
 * "Test the module", which searches a song and shows every step the player would take.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MonochromeSheet(onDismiss: () -> Unit) {
    com.meth.music.ui.components.MethModalSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        MonochromeContent()
    }
}

@Composable
private fun MonochromeContent() {
    val configs by SourceRegistry.configs.collectAsStateWithLifecycle()
    val config = configs.firstOrNull { it.kind == SourceKind.MONOCHROME } ?: return
    val servers = MonochromeSource.serversOf(config)
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var sessionTick by remember { mutableIntStateOf(0) }
    val sessionToken = remember(sessionTick) { MonochromeSession.token() }
    val sessionExpires = remember(sessionTick) { MonochromeSession.expires() }
    val sessionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        sessionTick++
    }
    val pings = remember { mutableStateMapOf<String, MonochromeSource.Ping>() }
    var checking by remember { mutableStateOf(false) }
    val accent = MaterialTheme.colorScheme.primary
    val onSurface = MaterialTheme.colorScheme.onSurface
    val muted = MaterialTheme.colorScheme.onSurfaceVariant

    fun checkAll() {
        if (checking) return
        checking = true
        pings.clear()
        scope.launch {
            servers.map { s -> launch { pings[s] = MonochromeSource.ping(s) } }.forEach { it.join() }
            checking = false
        }
    }

    val anyWorking = pings.values.any { it.ok }
    val (statusText, statusColor) = when {
        !config.enabled -> stringResource(R.string.meth_mono_status_off) to muted
        checking -> stringResource(R.string.checking) to muted
        pings.isEmpty() -> stringResource(R.string.meth_mono_status_unknown) to muted
        anyWorking -> stringResource(R.string.meth_mono_status_ok) to Good
        else -> stringResource(R.string.meth_mono_status_down) to Bad
    }

    Column(
        Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState(), flingBehavior = methFlingBehavior())
            .imePadding()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp)
            .padding(bottom = 24.dp),
    ) {
        // Logo, name, status, switch.
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Brush.linearGradient(listOf(accent.copy(alpha = 0.45f), accent.copy(alpha = 0.12f)))),
                contentAlignment = Alignment.Center,
            ) {
                Icon(SfIcons.GraphicEq, contentDescription = null, tint = onSurface, modifier = Modifier.size(28.dp))
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text("Monochrome", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = onSurface)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(8.dp).clip(CircleShape).background(statusColor))
                    Spacer(Modifier.width(6.dp))
                    Text(statusText, style = MaterialTheme.typography.bodyMedium, color = muted)
                }
            }
            IosSwitch(checked = config.enabled, onCheckedChange = { SourceRegistry.setEnabled(config.id, it) })
        }

        Spacer(Modifier.height(18.dp))
        Card {
            InfoRow(stringResource(R.string.meth_mono_info_what), stringResource(R.string.meth_mono_info_what_value))
            InfoRow(stringResource(R.string.meth_mono_info_format), "FLAC · up to 24-bit / 192 kHz")
            InfoRow(stringResource(R.string.meth_mono_info_account), stringResource(R.string.meth_mono_info_account_value))
            InfoRow(stringResource(R.string.meth_mono_info_when), stringResource(R.string.meth_mono_info_when_value))
            InfoRow(stringResource(R.string.meth_mono_info_credit), "Mochy Music module (GPL-3.0)")
        }

        SectionTitle(stringResource(R.string.meth_mono_session))
        Card {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 4.dp, bottom = 4.dp),
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = if (sessionToken != null) {
                            stringResource(R.string.meth_mono_session_connected)
                        } else {
                            stringResource(R.string.meth_mono_session_missing)
                        },
                        style = MaterialTheme.typography.bodyLarge,
                        color = if (sessionToken != null) Good else onSurface,
                    )
                    if (sessionToken != null && sessionExpires > 0) {
                        val minutesLeft = ((sessionExpires - System.currentTimeMillis() / 1000L) / 60L).coerceAtLeast(1L)
                        Text(
                            text = stringResource(R.string.meth_mono_session_expires, minutesLeft),
                            style = MaterialTheme.typography.bodySmall,
                            color = muted,
                        )
                    }
                }
                Text(
                    stringResource(if (sessionToken != null) R.string.meth_mono_session_reconnect else R.string.meth_mono_session_connect),
                    style = MaterialTheme.typography.labelLarge,
                    color = accent,
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable {
                            sessionLauncher.launch(Intent(context, MonochromeSessionActivity::class.java))
                        }
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                )
            }
        }
        Text(
            stringResource(R.string.meth_mono_session_footer),
            style = MaterialTheme.typography.bodySmall,
            color = muted,
            modifier = Modifier.padding(start = 4.dp, top = 6.dp),
        )

        ComingUp()

        // Servers.
        SectionTitle(stringResource(R.string.meth_mono_servers))
        Card {
            servers.forEachIndexed { i, server ->
                val ping = pings[server]
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                ) {
                    Box(
                        Modifier.size(9.dp).clip(CircleShape).background(
                            when {
                                ping == null -> muted.copy(alpha = 0.4f)
                                ping.ok -> Good
                                else -> Bad
                            },
                        ),
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(MonochromeSource.hostOf(server), style = MaterialTheme.typography.bodyLarge, color = onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        val line = when {
                            ping != null -> "${ping.note} · ${ping.ms} ms"
                            i == 0 -> stringResource(R.string.meth_mono_server_first)
                            server == MonochromeSource.DEFAULT_SERVER -> stringResource(R.string.meth_mono_server_default)
                            else -> stringResource(R.string.meth_mono_server_backup)
                        }
                        Text(line, style = MaterialTheme.typography.bodySmall, color = muted)
                    }
                    if (server != MonochromeSource.DEFAULT_SERVER) {
                        Text(
                            stringResource(R.string.meth_mono_remove),
                            style = MaterialTheme.typography.labelLarge,
                            color = Bad,
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable {
                                    SourceRegistry.update(config.copy(baseUrl = MonochromeSource.storedServers(servers - server)))
                                }
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                        )
                    }
                }
            }
            // Add a server.
            var adding by remember { mutableStateOf("") }
            // METH: "server.example.com" is taken as https://server.example.com, the way people type it.
            val addingLink = com.meth.music.data.discord.PresenceButton.webLink(adding)
            val valid = addingLink != null && addingLink.length > 10
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 4.dp, bottom = 10.dp),
            ) {
                Field(
                    value = adding,
                    onChange = { adding = it },
                    hint = stringResource(R.string.meth_mono_add_hint),
                    keyboard = KeyboardType.Uri,
                    modifier = Modifier.weight(1f),
                    onDone = {},
                )
                Text(
                    stringResource(R.string.meth_mono_add),
                    style = MaterialTheme.typography.labelLarge,
                    color = if (valid) accent else muted,
                    modifier = Modifier
                        .alpha(if (valid) 1f else 0.5f)
                        .clip(CircleShape)
                        .clickable(enabled = valid) {
                            val list = servers.filter { it != MonochromeSource.DEFAULT_SERVER } + (addingLink ?: return@clickable)
                            SourceRegistry.update(config.copy(baseUrl = MonochromeSource.storedServers(list)))
                            adding = ""
                        }
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                )
            }
        }
        Text(
            stringResource(R.string.meth_mono_servers_footer),
            style = MaterialTheme.typography.bodySmall,
            color = muted,
            modifier = Modifier.padding(start = 4.dp, top = 6.dp),
        )
        Spacer(Modifier.height(10.dp))
        PillButton(
            text = stringResource(if (checking) R.string.checking else R.string.meth_mono_check),
            busy = checking,
            onClick = ::checkAll,
        )

        // Test the module.
        SectionTitle(stringResource(R.string.meth_mono_test))
        val steps = remember { mutableStateListOf<MonochromeSource.TestStep>() }
        var testing by remember { mutableStateOf(false) }
        var query by remember { mutableStateOf("") }
        // METH: the songs the search found (pick one to check it instead), and the one ready to play.
        val results = remember { mutableStateListOf<MonochromeSource.Found>() }
        var picked by remember { mutableStateOf<MonochromeSource.Found?>(null) }
        var playable by remember { mutableStateOf<MonochromeSource.Found?>(null) }
        val controller = com.meth.music.playback.rememberMediaController()
        fun runTest(chosen: MonochromeSource.Found? = null) {
            if (testing || (chosen == null && query.isBlank())) return
            testing = true
            steps.clear()
            playable = null
            picked = chosen
            if (chosen == null) results.clear()
            scope.launch {
                val ready = MonochromeSource.test(
                    config, query.trim(), { step -> scope.launch { steps.add(step) } },
                    chosen = chosen,
                    results = { found -> scope.launch { results.clear(); results.addAll(found) } },
                )
                playable = ready
                if (chosen == null) picked = ready ?: results.firstOrNull()
                testing = false
            }
        }
        Card {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
            ) {
                Field(
                    value = query,
                    onChange = { query = it },
                    hint = stringResource(R.string.meth_mono_test_hint),
                    keyboard = KeyboardType.Text,
                    modifier = Modifier.weight(1f),
                    onDone = { runTest() },
                )
                if (testing) {
                    CircularProgressIndicator(Modifier.padding(10.dp).size(18.dp), strokeWidth = 2.dp)
                } else {
                    Text(
                        stringResource(R.string.meth_mono_test_run),
                        style = MaterialTheme.typography.labelLarge,
                        color = if (query.isNotBlank()) accent else muted,
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable(enabled = query.isNotBlank(), onClick = { runTest() })
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                    )
                }
            }
            steps.forEach { step ->
                Row(
                    verticalAlignment = Alignment.Top,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                ) {
                    Text(
                        when (step.ok) {
                            true -> "✓"
                            false -> "✕"
                            null -> "•"
                        },
                        color = when (step.ok) {
                            true -> Good
                            false -> Bad
                            null -> muted
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.width(22.dp),
                    )
                    Text(step.text, style = MaterialTheme.typography.bodyMedium, color = onSurface)
                }
            }
            // METH: play the checked song straight from Monochrome, to hear it.
            playable?.let { song ->
                Text(
                    stringResource(R.string.meth_mono_test_play),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                        .clip(CircleShape)
                        .background(accent)
                        .clickable(enabled = controller != null) {
                            val track = com.meth.music.data.model.Song(
                                videoId = SourceRegistry.trackKey(config.id, song.id),
                                title = song.title,
                                artist = song.artist,
                                thumbnailUrl = song.artwork,
                                durationText = song.durationSec?.let { "${it / 60}:${"%02d".format(java.util.Locale.ROOT, it % 60)}" },
                            )
                            controller?.run {
                                setMediaItem(track.toMediaItem())
                                prepare()
                                play()
                            }
                        }
                        .padding(horizontal = 18.dp, vertical = 9.dp),
                )
            }
            // METH: the other songs the search found; tap one to check (and play) it instead.
            if (results.size > 1) {
                Text(
                    stringResource(R.string.meth_mono_test_pick),
                    style = MaterialTheme.typography.labelMedium,
                    color = muted,
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 2.dp),
                )
                results.forEach { found ->
                    val on = found.id == picked?.id
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = !testing) { runTest(found) }
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                    ) {
                        Text(
                            if (on) "●" else "○",
                            color = if (on) accent else muted,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.width(22.dp),
                        )
                        Text(
                            "${found.title} - ${found.artist}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (on) onSurface else muted,
                            maxLines = 1,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            if (steps.isNotEmpty()) Spacer(Modifier.height(8.dp))
        }
        Text(
            stringResource(R.string.meth_mono_test_footer),
            style = MaterialTheme.typography.bodySmall,
            color = muted,
            modifier = Modifier.padding(start = 4.dp, top = 6.dp),
        )
    }
}

/**
 * METH: what the look-ahead knows about the next songs, so it can be seen working: being
 * checked, found in FLAC (and whether its opening is already on the phone), or not there.
 */
@Composable
private fun ComingUp() {
    val allAhead by com.meth.music.playback.DirectSourceGate.ahead.collectAsStateWithLifecycle()
    val configs by SourceRegistry.configs.collectAsStateWithLifecycle()
    val monochromeId = configs.firstOrNull { it.kind == SourceKind.MONOCHROME }?.id
    // The look-ahead asks every direct source, so this page must not report another
    // source's find as Monochrome's. Only rows Monochrome itself answered belong here.
    val ahead = allAhead.filter { it.sourceConfigId == monochromeId }
    if (ahead.isEmpty()) return
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    SectionTitle(stringResource(R.string.meth_mono_coming_up))
    Card {
        ahead.forEach { song ->
            val (text, color) = when (song.state) {
                com.meth.music.playback.DirectSourceGate.Ahead.CHECKING -> stringResource(R.string.checking) to muted
                com.meth.music.playback.DirectSourceGate.Ahead.FOUND ->
                    stringResource(if (song.cached) R.string.meth_mono_ahead_ready else R.string.meth_mono_ahead_found) to Good
                com.meth.music.playback.DirectSourceGate.Ahead.NOT_THERE -> stringResource(R.string.meth_mono_ahead_youtube) to muted
                com.meth.music.playback.DirectSourceGate.Ahead.FAILED -> stringResource(R.string.meth_mono_ahead_failed) to Bad
            }
            InfoRow(song.title, text, valueColor = color)
        }
    }
    Text(
        stringResource(R.string.meth_mono_coming_up_footer),
        style = MaterialTheme.typography.bodySmall,
        color = muted,
        modifier = Modifier.padding(start = 4.dp, top = 6.dp),
    )
}

@Composable
private fun Card(content: @Composable () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(CardShape)
            .background(cardColor())
            .padding(vertical = 4.dp),
    ) { content() }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 4.dp, top = 24.dp, bottom = 8.dp),
    )
}

@Composable
private fun InfoRow(label: String, value: String, valueColor: Color = MaterialTheme.colorScheme.onSurface) {
    Row(
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 9.dp),
    ) {
        Text(
            label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
        )
        Spacer(Modifier.width(16.dp))
        Text(
            value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            color = valueColor,
            textAlign = androidx.compose.ui.text.style.TextAlign.End,
        )
    }
}

@Composable
private fun Field(
    value: String,
    onChange: (String) -> Unit,
    hint: String,
    keyboard: KeyboardType,
    modifier: Modifier,
    onDone: () -> Unit,
) {
    Box(modifier.padding(vertical = 8.dp)) {
        if (value.isEmpty()) {
            Text(hint, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f))
        }
        BasicTextField(
            value = value,
            onValueChange = onChange,
            singleLine = true,
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
            keyboardOptions = KeyboardOptions(keyboardType = keyboard, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { onDone() }),
            // Room for Paste, so a long link never runs under it.
            modifier = Modifier.fillMaxWidth().padding(end = if (keyboard == KeyboardType.Uri) 64.dp else 0.dp),
        )
        // Drawn after the box so it takes the tap, not the text under it.
        if (keyboard == KeyboardType.Uri) {
            Box(Modifier.align(Alignment.CenterEnd)) { com.meth.music.ui.components.PasteLinkButton(onPaste = onChange) }
        }
    }
}

@Composable
private fun PillButton(text: String, busy: Boolean, onClick: () -> Unit) {
    Row(
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primary)
            .clickable(enabled = !busy, onClick = onClick)
            .padding(vertical = 13.dp),
    ) {
        if (busy) {
            CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
            Spacer(Modifier.width(8.dp))
        }
        Text(text, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onPrimary)
    }
}
