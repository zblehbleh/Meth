package com.meth.music.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.meth.music.R
import com.meth.music.data.settings.AppSettings
import com.meth.music.ui.icons.SfIcons
import kotlinx.coroutines.launch

/**
 * METH: the artist page's three dots, beside Share at the top (kept off the page itself so its
 * big buttons stay clean). Opens the artist sheet (docs/design/approved-menus/13-artist-menu.png):
 * the artist on top, Artist radio / Share / Copy link as tiles for an artist from the extension's
 * service (Spotify), then "Don't play this artist" in red with what it does under it. A person's
 * profile ([profile]) gets Block or Unblock instead (Block asks by a second tap): a person isn't
 * an artist, so nothing about playing them.
 */
@Composable
fun ArtistMoreButton(
    artist: String,
    browseId: String? = null,
    profile: com.meth.music.data.model.ServiceProfileInfo? = null,
    thumbnailUrl: String? = null,
) {
    if (artist.isBlank()) return
    var open by remember { mutableStateOf(false) }
    var confirmBlock by remember { mutableStateOf(false) }
    val blocked by AppSettings.blockedArtists.collectAsStateWithLifecycle()
    val on = blocked.any { it.equals(artist.trim(), ignoreCase = true) }
    val ref = remember(browseId) { com.meth.music.extension.ExtRef.parse(browseId) }
    val isProfile = ref?.kind == com.meth.music.extension.CardKind.PROFILE
    val vm: com.meth.music.ui.MainViewModel = androidx.lifecycle.viewmodel.compose.viewModel()
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    fun sendLink(copy: Boolean) {
        val id = browseId ?: return
        scope.launch {
            val link = vm.serviceLinkOf(id) ?: return@launch
            if (copy) {
                val clipboard = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                clipboard.setPrimaryClip(android.content.ClipData.newPlainText(artist, link))
                android.widget.Toast.makeText(context, R.string.meth_link_copied, android.widget.Toast.LENGTH_SHORT).show()
            } else {
                val send = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(android.content.Intent.EXTRA_TEXT, link)
                }
                context.startActivity(android.content.Intent.createChooser(send, artist))
            }
        }
    }
    // The service's page shares its own link, as YouTube's artist page shares its channel.
    if (ref != null) {
        IconButton(onClick = { sendLink(copy = false) }) {
            Icon(Icons.Rounded.IosShare, contentDescription = stringResource(R.string.share), tint = MaterialTheme.colorScheme.onSurface)
        }
    }
    IconButton(onClick = { confirmBlock = false; open = true }) {
        Icon(Icons.Rounded.MoreHoriz, contentDescription = stringResource(R.string.more), tint = MaterialTheme.colorScheme.onSurface)
    }
    MethSheetDialog(visible = open, onDismiss = { open = false }) {
        MethItemHeader(
            artwork = thumbnailUrl,
            title = artist,
            subtitle = profile?.let { null } ?: stringResource(R.string.artist),
            onClose = { open = false },
            round = true,
        )
        val isArtist = ref?.kind == com.meth.music.extension.CardKind.ARTIST
        if (ref != null) {
            MethTiles {
                if (isArtist) {
                    MethTile(SfIcons.Radio, stringResource(R.string.meth_artist_radio), onClick = {
                        vm.goToServiceRadio(com.meth.music.extension.CardKind.ARTIST, ref.cardId, ref.extensionId)
                        open = false
                    })
                }
                MethTile(SfIcons.Share, stringResource(R.string.share), onClick = { sendLink(copy = false); open = false })
                MethTile(SfIcons.Link, stringResource(R.string.meth_copy_link), onClick = { sendLink(copy = true); open = false })
            }
        }
        if (isProfile && profile != null && !profile.me) {
            MethGroup {
                MethRow(
                    Icons.Rounded.Block,
                    stringResource(if (profile.blocked) R.string.meth_unblock else R.string.meth_block),
                    red = !profile.blocked,
                    onClick = {
                        if (profile.blocked) {
                            browseId?.let(vm::toggleProfileBlock)
                            open = false
                        } else {
                            confirmBlock = true
                        }
                    },
                )
            }
            MethConfirm(
                visible = confirmBlock,
                title = stringResource(R.string.meth_block_title, artist),
                message = stringResource(R.string.meth_block_message),
                confirmLabel = stringResource(R.string.meth_block),
                onConfirm = {
                    browseId?.let(vm::toggleProfileBlock)
                    open = false
                },
                onDismiss = { confirmBlock = false },
            )
        }
        if (!isProfile) {
            MethGroup {
                MethRow(
                    if (on) SfIcons.Play else SfIcons.VisibilityOff,
                    stringResource(if (on) R.string.meth_play_artist_again else R.string.meth_dont_play_artist),
                    red = !on,
                    onClick = {
                        AppSettings.setArtistBlocked(artist, !on)
                        open = false
                    },
                )
            }
            if (!on) MethNote(stringResource(R.string.meth_dont_play_note))
        }
    }
}
