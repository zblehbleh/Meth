package com.meth.music.ui.screens

import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.Modifier
import androidx.compose.material3.Text
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.meth.music.R
import com.meth.music.data.settings.AppSettings
import com.meth.music.ui.icons.SfIcons

/**
 * METH: the main Settings page: the pages people open, in four groups (Listening, Your music,
 * Sharing and your data, App). Each row says what is set now, so a listener can read their
 * settings without opening anything (most people never change a default; the row is how they
 * see it). The rows only open pages: every setting itself lives on its page as before.
 */
internal class SettingsHomeRow(
    val icon: ImageVector,
    val title: String,
    val subtitle: String?,
    val onClick: () -> Unit,
    /** METH: draws the storage bar under the words (Downloads and storage). */
    val storageBar: Boolean = false,
)

internal class SettingsHomeGroup(val title: String, val rows: List<SettingsHomeRow>)

@Composable
internal fun SettingsHomeGroups(groups: List<SettingsHomeGroup>) {
    val storage = if (groups.any { g -> g.rows.any { it.storageBar } }) rememberStorageUse() else null
    groups.forEachIndexed { groupIndex, group ->
        // METH: Listening, the pages people open most, as four big tiles; the rest as cards.
        if (groupIndex == 0) {
            SettingsHomeTiles(group.title, group.rows)
            return@forEachIndexed
        }
        SettingsGroup(header = group.title) {
            group.rows.forEachIndexed { index, row ->
                if (index > 0) RowDivider()
                SettingsRow(
                    icon = row.icon,
                    title = row.title,
                    subtitle = row.subtitle,
                    subtitleContent = if (row.storageBar) {
                        {
                            Column {
                                row.subtitle?.let {
                                    Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Spacer(Modifier.height(6.dp))
                                StorageBar(storage, 6.dp, Modifier.fillMaxWidth(0.9f))
                            }
                        }
                    } else null,
                    value = if (row.storageBar) storage?.let { android.text.format.Formatter.formatShortFileSize(LocalContext.current, it.total) } else null,
                    onClick = row.onClick,
                )
            }
        }
    }
}

@Composable
internal fun settingsHomeGroups(
    wifiQuality: String,
    cellularQuality: String,
    smartFade: Boolean,
    crossfade: Int,
    syncedLyrics: Boolean,
    lyricsSources: String,
    extensionName: String?,
    homeHidden: Int,
    downloadQuality: String,
    wifiOnlyDownloads: Boolean,
    localFolder: String?,
    partyCode: String?,
    theme: String,
    onOpenSection: (SettingsCategory) -> Unit,
    onAppLanguage: () -> Unit,
    onCustomiseHome: () -> Unit,
    onListenTogether: () -> Unit,
): List<SettingsHomeGroup> {
    val discordToken by AppSettings.discordToken.collectAsStateWithLifecycle()
    val discordOn by AppSettings.discordRpcEnabled.collectAsStateWithLifecycle()
    @Composable
    fun page(category: SettingsCategory, subtitle: String?) = SettingsHomeRow(
        icon = category.icon,
        title = stringResource(category.title),
        subtitle = subtitle,
        onClick = { onOpenSection(category) },
    )

    val playback = when {
        smartFade -> stringResource(R.string.meth_set_s_automix)
        crossfade > 0 -> stringResource(R.string.meth_set_s_crossfade, crossfade)
        else -> stringResource(R.string.meth_set_s_no_crossfade)
    }
    val lyrics = if (!syncedLyrics) stringResource(R.string.meth_set_s_lyrics_off) else lyricsSources.ifBlank { null }
    val services = extensionName?.let { stringResource(R.string.meth_set_s_services, it) }
        ?: stringResource(R.string.meth_set_s_services_one)
    val home = if (homeHidden > 0) stringResource(R.string.kilex_home_hidden_count, homeHidden) else stringResource(R.string.meth_set_s_home)
    val storage = stringResource(R.string.meth_set_s_storage, downloadQuality) +
        if (wifiOnlyDownloads) stringResource(R.string.meth_set_s_wifi_only) else ""
    val connected = stringResource(if (discordToken.isNotBlank() && discordOn) R.string.meth_set_s_discord_on else R.string.meth_set_s_connected)
    val party = partyCode?.let { stringResource(R.string.listen_together_in_party, it) } ?: stringResource(R.string.listen_together_subtitle)

    return listOf(
        SettingsHomeGroup(
            stringResource(R.string.meth_set_h_listening),
            listOf(
                page(SettingsCategory.SOUND, stringResource(R.string.meth_set_s_sound, wifiQuality, cellularQuality)),
                page(SettingsCategory.PLAYBACK, playback),
                page(SettingsCategory.PLAYER, stringResource(R.string.meth_set_s_player)),
                page(SettingsCategory.LYRICS, lyrics),
            ),
        ),
        SettingsHomeGroup(
            stringResource(R.string.meth_set_h_music),
            listOf(
                page(SettingsCategory.SERVICES, services),
                SettingsHomeRow(SfIcons.Home, stringResource(R.string.meth_set_p_home), home, onCustomiseHome),
                page(SettingsCategory.LIBRARY, stringResource(R.string.meth_lib_row_sub)),
                page(SettingsCategory.NAV_BAR, stringResource(R.string.meth_navbar_row_sub)),
                page(SettingsCategory.STORAGE, storage).let {
                    SettingsHomeRow(it.icon, it.title, it.subtitle, it.onClick, storageBar = true)
                },
                page(SettingsCategory.LOCAL_MUSIC, localFolder ?: stringResource(R.string.all_audio_folders)),
            ),
        ),
        SettingsHomeGroup(
            stringResource(R.string.meth_set_h_sharing),
            listOf(
                SettingsHomeRow(SfIcons.Groups, stringResource(R.string.listen_together), party, onListenTogether),
                page(SettingsCategory.CONNECTED, connected),
                page(SettingsCategory.BACKUP, stringResource(R.string.meth_set_s_backup)),
            ),
        ),
        SettingsHomeGroup(
            stringResource(R.string.meth_set_h_app),
            listOf(
                page(SettingsCategory.LOOK, theme),
                SettingsHomeRow(SfIcons.Language, stringResource(R.string.app_language), currentLanguageName(), onAppLanguage),
                page(SettingsCategory.BETA, stringResource(R.string.meth_set_s_beta)),
            ),
        ),
    )
}

/** METH: Discord, on Settings → Connected apps: what it shows now, and the way to its page. */
@Composable
internal fun DiscordSettingsRow(onClick: () -> Unit) {
    val token by AppSettings.discordToken.collectAsStateWithLifecycle()
    val enabled by AppSettings.discordRpcEnabled.collectAsStateWithLifecycle()
    val username by AppSettings.discordUsername.collectAsStateWithLifecycle()
    SettingsRow(
        icon = ImageVector.vectorResource(R.drawable.ic_discord),
        iconBackground = BrandColors.Discord,
        title = "Discord",
        subtitle = when {
            token.isEmpty() -> stringResource(R.string.tap_to_connect)
            !enabled -> stringResource(R.string.connected_presence_off)
            username.isNotEmpty() -> stringResource(R.string.sharing_as, username)
            else -> stringResource(R.string.sharing_listens)
        },
        onClick = onClick,
    )
}

/** METH: the app's language as the main Settings page's Language row says it. */
@Composable
private fun currentLanguageName(): String {
    val tag = androidx.appcompat.app.AppCompatDelegate.getApplicationLocales().get(0)?.toLanguageTag()
        ?: java.util.Locale.getDefault().toLanguageTag()
    return stringResource(com.meth.music.ui.components.languageDisplayNameRes(tag))
}
