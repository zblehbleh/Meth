package com.meth.music.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.meth.music.R
import com.meth.music.auth.GoogleAccountSession
import com.meth.music.auth.YouTubeProfile
import com.meth.music.data.model.Provider
import com.meth.music.ui.icons.SfIcons
import dev.chrisbanes.haze.HazeState

/**
 * The account sheet the avatar opens (approved in meth-home-mock / meth-fixes-mock): the active
 * picture big, the name, who is signed in, then the places you go from here.
 * Switch account opens the profile list in place, with Add account and Manage accounts under it.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountProfileSelector(
    accounts: List<GoogleAccountSession>,
    activeAccountId: String?,
    activeProfileId: String?,
    @Suppress("UNUSED_PARAMETER") hazeState: HazeState,
    onSelect: (GoogleAccountSession, YouTubeProfile) -> Unit,
    onAddAccount: () -> Unit,
    onRemoveAccount: (GoogleAccountSession) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenHistory: () -> Unit,
    onCustomiseHome: () -> Unit,
    onDismiss: () -> Unit,
) {
    var switching by remember { mutableStateOf(false) }
    var managing by remember { mutableStateOf(false) }
    val colors = methSheetColors()
    val vm: com.meth.music.ui.MainViewModel = androidx.lifecycle.viewmodel.compose.viewModel()
    val spotify = com.meth.music.extension.ExtensionHost.serving(com.meth.music.extension.ExtensionFeature.RADIO)
        .firstOrNull { it.connected }
    val active = accounts.firstOrNull { it.accountId == activeAccountId }
        ?.profiles?.firstOrNull { it.profileId == activeProfileId }
        ?: accounts.firstOrNull()?.profiles?.firstOrNull()
    val youTube = Provider.YOUTUBE_MUSIC.label(null)
    // METH: the sheet opens with or without a YouTube Music account (only Spotify, or none),
    // so the profile button always shows it instead of jumping to Settings.
    val youTubeIn = accounts.isNotEmpty()

    MethModalSheet(onDismissRequest = onDismiss) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 14.dp)
                .padding(bottom = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // The picture, big, with no ring.
            Box(
                Modifier.size(86.dp).clip(CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                if (active?.avatar != null) {
                    AsyncImage(active.avatar, null, Modifier.size(86.dp).clip(CircleShape))
                } else {
                    Icon(SfIcons.AccountPlaceholder, null, Modifier.size(80.dp), tint = colors.sub)
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(
                active?.name ?: stringResource(R.string.accounts),
                color = colors.label, fontSize = 22.sp, fontWeight = FontWeight.Bold,
                maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
            )
            Row(Modifier.padding(top = 4.dp, bottom = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                if (youTubeIn) SourceMark(Provider.YOUTUBE_MUSIC, null, size = 16.dp)
                if (spotify != null) {
                    if (youTubeIn) Spacer(Modifier.width(3.dp))
                    SourceMark(Provider.EXTENSION, spotify.name, size = 16.dp)
                }
                if (youTubeIn || spotify != null) Spacer(Modifier.width(7.dp))
                Text(
                    when {
                        youTubeIn && spotify != null -> stringResource(R.string.meth_signed_in_both, youTube, spotify.name)
                        youTubeIn -> stringResource(R.string.meth_signed_in_one, youTube)
                        spotify != null -> stringResource(R.string.meth_signed_in_one, spotify.name)
                        else -> stringResource(R.string.meth_not_signed_in)
                    },
                    color = colors.sub, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }

            MethGroup {
                if (spotify != null) {
                    MethRow(SfIcons.Person, stringResource(R.string.meth_your_profile), onClick = {
                        vm.openExtensionProfile(spotify.id); onDismiss()
                    }, description = stringResource(R.string.meth_profile_on, spotify.name), iconTint = Color(0xFF5E5CE6),
                        trailing = { Chevron() })
                }
                MethRow(SfIcons.Settings, stringResource(R.string.settings), onClick = onOpenSettings,
                    trailing = { Chevron() })
                MethRow(SfIcons.History, stringResource(R.string.history), onClick = onOpenHistory,
                    iconTint = Color(0xFFFF9F0A), trailing = { Chevron() })
                MethRow(SfIcons.Sliders, stringResource(R.string.kilex_customise_home), onClick = onCustomiseHome,
                    iconTint = colors.red, trailing = { Chevron() })
            }

            // Switch account: a row of its own, opening the profiles in place.
            val turn by animateFloatAsState(if (switching) 90f else 0f, label = "switch")
            if (!youTubeIn) MethGroup {
                MethRow(SfIcons.SwitchAccount, stringResource(R.string.sign_in_youtube_music), onClick = onAddAccount,
                    iconTint = Color(0xFF30B0C7), trailing = { Chevron() })
            } else MethGroup {
                MethRow(SfIcons.SwitchAccount, stringResource(R.string.switch_account), onClick = {
                    switching = !switching
                    if (!switching) managing = false
                }, iconTint = Color(0xFF30B0C7), trailing = { Chevron(Modifier.rotate(turn)) })
                AnimatedVisibility(switching, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
                    Column(Modifier.fillMaxWidth()) {
                        accounts.forEach { account ->
                            if (accounts.size > 1 && account.email.isNotBlank()) {
                                Text(
                                    account.email, color = colors.sub, fontSize = 12.sp,
                                    modifier = Modifier.padding(start = 16.dp, top = 10.dp, end = 16.dp),
                                )
                            }
                            account.profiles.forEach { profile ->
                                ProfileRow(
                                    profile,
                                    account.accountId == activeAccountId && profile.profileId == activeProfileId,
                                    managing,
                                    { onSelect(account, profile); onDismiss() },
                                    { onRemoveAccount(account) },
                                )
                            }
                        }
                        Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), horizontalArrangement = Arrangement.Center) {
                            SmallAction(stringResource(R.string.add_account), colors.sub, onAddAccount)
                            SmallAction(
                                stringResource(if (managing) R.string.done else R.string.manage_accounts),
                                if (managing) colors.label else colors.sub,
                            ) { managing = !managing }
                        }
                    }
                }
            }
        }
    }
}

@Composable private fun Chevron(modifier: Modifier = Modifier) {
    Icon(Icons.Rounded.ChevronRight, null, modifier, tint = methSheetColors().sub)
}

@Composable private fun SmallAction(label: String, color: Color, onClick: () -> Unit) {
    Text(
        label, color = color, fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
        modifier = Modifier.clip(CircleShape).clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp),
    )
}

@Composable private fun ProfileRow(profile: YouTubeProfile, selected: Boolean, managing: Boolean,
    onClick: () -> Unit, onRemove: () -> Unit) {
    val colors = methSheetColors()
    val description = stringResource(if (selected) R.string.selected_account else R.string.switch_account)
    Row(Modifier.fillMaxWidth().heightIn(min = 60.dp).clickable(role = Role.RadioButton, onClick = if (managing) onRemove else onClick)
        .semantics { contentDescription = description }
        .padding(horizontal = 14.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        if (profile.avatar != null) AsyncImage(profile.avatar, null, Modifier.size(40.dp).clip(CircleShape))
        else Icon(SfIcons.AccountPlaceholder, null, Modifier.size(40.dp), tint = colors.sub)
        Spacer(Modifier.width(12.dp)); Column(Modifier.weight(1f)) {
            Text(profile.name, color = colors.label, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(profile.handle.ifBlank { stringResource(if (profile.isBrandAccount) R.string.brand_account else R.string.personal) },
                color = colors.sub, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        when {
            managing -> Text(
                stringResource(R.string.sign_out), color = colors.red, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.clip(CircleShape).background(colors.red.copy(alpha = 0.14f))
                    .padding(horizontal = 12.dp, vertical = 6.dp),
            )
            selected -> Box(
                Modifier.size(24.dp).clip(CircleShape).background(colors.label),
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Rounded.Check, stringResource(R.string.selected_account), Modifier.size(16.dp), tint = colors.sheet) }
        }
    }
}
