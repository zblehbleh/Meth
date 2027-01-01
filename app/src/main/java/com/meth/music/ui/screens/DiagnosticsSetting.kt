package com.meth.music.ui.screens

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.content.FileProvider
import com.meth.music.BuildConfig
import com.meth.music.CrashCatcher
import com.meth.music.R
import com.meth.music.data.NerdStats
import com.meth.music.data.TrackLog
import com.meth.music.data.settings.AppSettings
import com.meth.music.ui.icons.SfIcons
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.Instant

private const val DIAGNOSTICS_FILENAME = "meth-diagnostics.txt"
private const val DIAGNOSTICS_MIME = "text/plain"
private val audioMime = Regex("""audio/[a-zA-Z0-9.+_-]{1,48}""")

@Composable
internal fun DiagnosticsSetting() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var showExport by rememberSaveable { mutableStateOf(false) }
    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(DIAGNOSTICS_MIME)) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val report = diagnosticsReport(context)
                    checkNotNull(context.contentResolver.openOutputStream(uri, "wt")).use { output ->
                        output.write(report.toByteArray(Charsets.UTF_8))
                    }
                }
            }
            Toast.makeText(
                context,
                if (result.isSuccess) R.string.diagnostics_saved else R.string.diagnostics_export_failed,
                Toast.LENGTH_SHORT,
            ).show()
        }
    }

    SettingsRow(
        icon = SfIcons.Info,
        title = stringResource(R.string.diagnostics_export),
        subtitle = stringResource(R.string.diagnostics_export_subtitle),
        onClick = { showExport = true },
    )

    if (showExport) {
        AlertDialog(
            onDismissRequest = { showExport = false },
            title = { Text(stringResource(R.string.diagnostics_export)) },
            text = { Text(stringResource(R.string.diagnostics_export_summary)) },
            confirmButton = {
                TextButton(onClick = {
                    showExport = false
                    scope.launch {
                        val result = withContext(Dispatchers.IO) { runCatching { diagnosticsShareIntent(context) } }
                            .mapCatching { context.startActivity(Intent.createChooser(it, null)) }
                        if (result.isFailure) {
                            Toast.makeText(context, R.string.diagnostics_export_failed, Toast.LENGTH_SHORT).show()
                        }
                    }
                }) { Text(stringResource(R.string.diagnostics_share)) }
            },
            dismissButton = {
                TextButton(onClick = {
                    showExport = false
                    runCatching { save.launch(DIAGNOSTICS_FILENAME) }.onFailure {
                        Toast.makeText(context, R.string.diagnostics_export_failed, Toast.LENGTH_SHORT).show()
                    }
                }) { Text(stringResource(R.string.diagnostics_save)) }
            },
        )
    }
}

private fun diagnosticsShareIntent(context: Context): Intent {
    val directory = File(context.cacheDir, "shared").apply { mkdirs() }
    val expiry = System.currentTimeMillis() - 24 * 60 * 60 * 1000L
    directory.listFiles { file -> file.name.startsWith("meth-diagnostics-") && file.lastModified() < expiry }
        ?.forEach { it.delete() }
    val file = File.createTempFile("meth-diagnostics-", ".txt", directory)
    file.writeText(diagnosticsReport(context))
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    return Intent(Intent.ACTION_SEND)
        .setType(DIAGNOSTICS_MIME)
        .putExtra(Intent.EXTRA_STREAM, uri)
        .apply { clipData = ClipData.newRawUri(DIAGNOSTICS_FILENAME, uri) }
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
}

private fun diagnosticsReport(context: Context): String = buildString {
    appendLine("METH diagnostics")
    appendLine("Generated: ${Instant.now()}")
    appendLine("Build: ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE}, ${BuildConfig.BUILD_TYPE})")
    appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL}, Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
    appendLine("Quality ceiling: ${AppSettings.effectiveAudioQuality.name}")
    appendLine("Network: " + when (AppSettings.meteredConnection.value) {
        true -> "metered"
        false -> "unmetered"
        null -> "unavailable"
    })
    appendLine("AutoMix: ${AppSettings.smartFadeEnabled.value}")
    appendLine("Animated artwork: ${AppSettings.animatedCanvas.value}")
    appendLine("High performance mode: ${AppSettings.highPerformanceMode.value}")
    appendLine("Reduce motion: ${AppSettings.reduceAnimation.value}")
    appendLine("Reduce blur: ${AppSettings.reduceDynamicBlur.value}")
    NerdStats.current.value?.let { audio ->
        appendLine("Audio: " + listOfNotNull(
            audio.mimeType?.takeIf(audioMime::matches),
            audio.bitrateKbps?.let { "$it kbps" },
            audio.sampleRateHz?.let { "$it Hz" },
            audio.channels?.let { "$it channels" },
            audio.bitDepth?.let { "$it-bit" },
        ).joinToString(", ").ifBlank { "unavailable" })
    }
    appendLine()
    appendLine("Recent warnings and errors (up to 10 minutes)")
    val events = TrackLog.diagnosticEvents()
    if (events.isEmpty()) appendLine("None recorded in this session") else events.forEach { appendLine(it) }
    appendLine()
    appendLine("Last recorded crash")
    appendLine(CrashCatcher.diagnosticReport(context) ?: "None recorded")
    appendLine()
    appendLine("Device and playback")
    appendLine(deviceAndPlayback(context))
    appendLine()
    appendLine("Every log line held this session (redacted)")
    val every = TrackLog.allLines()
    if (every.isEmpty()) appendLine("None recorded in this session") else every.forEach { appendLine(it) }
    appendLine()
    appendLine("Recent system log for METH (last 400 lines, redacted)")
    appendLine(systemLog() ?: "Unavailable: Android does not let an app read its own system log")
}

/**
 * The state a bug report needs to be acted on: the device, the running
 * process, what the player is doing, and what the app is set to. Deliberately
 * no account, token or location.
 */
private fun deviceAndPlayback(context: Context): String {
    val runtime = Runtime.getRuntime()
    val settings = listOf(
        "Audio quality" to AppSettings.effectiveAudioQuality.name,
        "Source priority" to AppSettings.sourceSettings.value.toString(),
        "Lyrics sources" to AppSettings.lyricsSources.value.sorted().joinToString(","),
        "Blocked artist count" to AppSettings.blockedArtists.value.size.toString(),
        "Blocked genre list" to AppSettings.blockedGenres.value.sorted().joinToString(","),
        "Gig city" to AppSettings.gigCity.value,
        "Resume card" to AppSettings.resumeCard.value.toString(),
        "AutoMix" to AppSettings.smartFadeEnabled.value.toString(),
        "High performance mode" to AppSettings.highPerformanceMode.value.toString(),
        "Reduce motion" to AppSettings.reduceAnimation.value.toString(),
        "Reduce blur" to AppSettings.reduceDynamicBlur.value.toString(),
        "Theme" to AppSettings.themeMode.value.name,
        "Accent" to AppSettings.accentColor.value,
    )
    return buildString {
        appendLine("ABIs: ${Build.SUPPORTED_ABIS.joinToString(", ")}")
        appendLine("Heap: ${(runtime.totalMemory() - runtime.freeMemory()) / 1_048_576} MB used of ${runtime.maxMemory() / 1_048_576} MB")
        appendLine("Process uptime: ${android.os.Process.getElapsedCpuTime()} ms CPU")
        settings.forEach { (name, value) -> appendLine("$name: $value") }
    }
}

private val LOG_SECRET = Regex(
    """(?i)((?:access_token|token|sig|lsig|signature|api_?key|auth|proof|cookie|pot|session|secret|code|password)["']?\s*[:=]\s*["']?)[^&\s,;"']+""",
)

/** Logcat lines never leave the phone unredacted: the same secrets TrackLog strips, for text it did not write. */
private fun safeLogLine(line: String): String = LOG_SECRET.replace(line, "$1<redacted>")

/** The last stretch of the system log for this app, when Android allows reading logs at all. */
private fun systemLog(): String? = runCatching {
    val process = ProcessBuilder("logcat", "-d", "-v", "time", "-t", "400", "--pid", android.os.Process.myPid().toString())
        .redirectErrorStream(true)
        .start()
    val text = process.inputStream.bufferedReader().use { it.readText() }
    process.waitFor()
    if (text.isBlank()) null else text.lines().takeLast(400).joinToString("\n") { safeLogLine(it) }
}.getOrNull()
