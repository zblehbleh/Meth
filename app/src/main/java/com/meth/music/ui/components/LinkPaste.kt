package com.meth.music.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.meth.music.R

/**
 * METH: the Paste button at the end of a link box. Most links are copied from a browser or a chat,
 * and pasting by long-press on a small phone box is fiddly, so the box offers it itself. Shown only
 * while the box is empty, so it never covers what is typed.
 */
@Composable
fun PasteLinkButton(onPaste: (String) -> Unit) {
    val clipboard = LocalClipboardManager.current
    Text(
        text = stringResource(R.string.meth_paste),
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable {
                val text = clipboard.getText()?.text.orEmpty()
                if (text.isNotBlank()) onPaste(cleanLink(text))
            }
            .padding(horizontal = 10.dp, vertical = 6.dp),
    )
}

/**
 * A copied link, tidied: no spaces or line breaks around or inside it, and none of the <> or
 * quotes chat apps sometimes wrap a link in. Never adds or removes anything else, so a local
 * address (192.168…, smb://…) stays exactly as it was.
 */
fun cleanLink(raw: String): String =
    raw.trim().trim('<', '>', '"', '\'', '“', '”').replace(Regex("\\s+"), "")
