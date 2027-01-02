package com.meth.music.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Share
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil3.compose.AsyncImage
import com.meth.music.R
import com.meth.music.extension.ExtFriendActivity
import com.meth.music.extension.ExtensionCalls
import com.meth.music.ui.MainViewModel

/**
 * METH: what the people the Spotify account follows are listening to, read from the same
 * buddylist Quackify uses, plus the mobile feed when that is empty. A row opens the person's
 * profile (follow/unfollow lives there) and its share button sends the track they are playing.
 */
@Composable
fun FriendActivityScreen(
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    var friends by remember { mutableStateOf<List<ExtFriendActivity>>(emptyList()) }
    var extensionId by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(true) }
    var failed by remember { mutableStateOf(false) }
    var reload by remember { mutableStateOf(0) }
    val viewModel: MainViewModel = viewModel()
    val context = LocalContext.current

    LaunchedEffect(reload) {
        loading = true
        failed = false
        val result = runCatching { ExtensionCalls.friendActivity() }.getOrNull()
        extensionId = result?.first?.id
        friends = result?.second.orEmpty()
        failed = result == null
        loading = false
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = contentPadding,
    ) {
        item(key = "friend-activity:title") {
            SettingsPageTitle(
                text = stringResource(R.string.meth_friend_activity),
                lead = stringResource(R.string.meth_friend_activity_lead),
            )
        }
        when {
            loading && friends.isEmpty() -> item(key = "friend-activity:loading") {
                Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
            friends.isEmpty() -> item(key = "friend-activity:empty") {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = stringResource(
                            if (failed) R.string.meth_friend_activity_failed
                            else R.string.meth_friend_activity_empty,
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (failed) {
                        Spacer(Modifier.height(12.dp))
                        TextButton(onClick = { reload++ }) { Text(stringResource(R.string.retry)) }
                    }
                }
            }
            else -> items(friends, key = { it.userId + it.timestampMs }) { friend ->
                FriendActivityRow(
                    friend = friend,
                    onOpenProfile = {
                        val id = extensionId ?: return@FriendActivityRow
                        viewModel.openExtensionProfile(id, friend.userId.removePrefix("spotify:user:"))
                    },
                    onShare = {
                        val link = friend.trackId?.let { "https://open.spotify.com/track/$it" } ?: return@FriendActivityRow
                        val send = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(android.content.Intent.EXTRA_TEXT, link)
                        }
                        context.startActivity(android.content.Intent.createChooser(send, friend.trackTitle).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
                    },
                )
            }
        }
    }
}

@Composable
private fun FriendActivityRow(
    friend: ExtFriendActivity,
    onOpenProfile: () -> Unit,
    onShare: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 10.dp)
            .clickable { onOpenProfile() },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        val avatar = friend.userImageUrl
        if (!avatar.isNullOrBlank()) {
            AsyncImage(
                model = avatar,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(44.dp).clip(CircleShape).clickable { onOpenProfile() },
            )
        } else {
            Box(Modifier.size(44.dp).clip(CircleShape), contentAlignment = Alignment.Center) {
                Text(friend.userName.take(1).uppercase(), style = MaterialTheme.typography.titleMedium)
            }
        }
        Column(Modifier.weight(1f).clickable { onOpenProfile() }) {
            Text(
                text = friend.userName,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val line = listOf(friend.trackTitle, friend.artist).filter { it.isNotBlank() }.joinToString(" · ")
            Text(
                text = line,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            friend.contextName?.takeIf { it.isNotBlank() }?.let { context ->
                Text(
                    text = context,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (!friend.trackId.isNullOrBlank()) {
            IconButton(onClick = onShare) {
                Icon(
                    imageVector = androidx.compose.material.icons.Icons.Rounded.Share,
                    contentDescription = stringResource(R.string.share),
                )
            }
        }
        val cover = friend.trackImageUrl
        if (!cover.isNullOrBlank()) {
            Spacer(Modifier.width(4.dp))
            AsyncImage(
                model = cover,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(44.dp).clip(MaterialTheme.shapes.small),
            )
        }
    }
}
