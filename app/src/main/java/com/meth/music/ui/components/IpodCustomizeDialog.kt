package com.meth.music.ui.components

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.meth.music.R
import com.meth.music.data.settings.AppSettings
import com.meth.music.data.settings.IpodColor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * METH: customization for the iPod player theme — the body colour and a sticker
 * (any image the picker can open, PNG included) copied into the app's files so
 * it survives the picker's temporary permission. Where the sticker sits on the
 * screen is set by dragging it on the player itself.
 */
@Composable
internal fun IpodCustomizeDialog(onClose: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val color by AppSettings.ipodColor.collectAsStateWithLifecycle()
    val sticker by AppSettings.ipodSticker.collectAsStateWithLifecycle()
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val copied = withContext(Dispatchers.IO) {
                runCatching {
                    val dir = File(context.filesDir, "ipod").apply { mkdirs() }
                    val out = File(dir, "sticker-${System.currentTimeMillis()}.img")
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        out.outputStream().use { output -> input.copyTo(output) }
                    } ?: return@runCatching null
                    out.absolutePath
                }.getOrNull()
            } ?: return@launch
            AppSettings.setIpodSticker(sticker.copy(path = copied))
        }
    }
    MethAlertDialog(
        onDismissRequest = onClose,
        title = { Text(stringResource(R.string.ipod_customize_title)) },
        text = {
            Column {
                Text(
                    text = stringResource(R.string.ipod_color_label),
                    modifier = Modifier.padding(bottom = 8.dp),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    IpodColor.entries.forEach { entry ->
                        val swatch = when (entry) {
                            IpodColor.GRAPHITE -> Color(0xFF3A3A3C)
                            IpodColor.SILVER -> Color(0xFFD6D9DE)
                            IpodColor.BLACK -> Color(0xFF111113)
                            IpodColor.PURPLE -> Color(0xFF5A3D9C)
                            IpodColor.GOLD -> Color(0xFFC9A860)
                            IpodColor.PRODUCT_RED -> Color(0xFFB42A33)
                        }
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(swatch)
                                .border(
                                    if (entry == color) 2.dp else 1.dp,
                                    if (entry == color) Color.White else Color.White.copy(alpha = 0.25f),
                                    CircleShape,
                                )
                                .clickable { AppSettings.setIpodColor(entry) },
                        )
                    }
                }
                Spacer(Modifier.height(16.dp))
                Text(
                    text = stringResource(R.string.ipod_sticker_label),
                    modifier = Modifier.padding(bottom = 6.dp),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = { picker.launch(arrayOf("image/*")) }) {
                        Text(stringResource(R.string.ipod_sticker_pick))
                    }
                    if (sticker.path != null) {
                        TextButton(onClick = { AppSettings.setIpodSticker(sticker.copy(path = null)) }) {
                            Text(stringResource(R.string.ipod_sticker_remove))
                        }
                    }
                }
                Text(
                    text = stringResource(R.string.ipod_sticker_help),
                    style = androidx.compose.material3.MaterialTheme.typography.bodySmall,
                )
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text(stringResource(R.string.close)) } },
    )
}
