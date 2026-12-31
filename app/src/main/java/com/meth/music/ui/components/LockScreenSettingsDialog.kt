package com.meth.music.ui.components

import com.meth.music.ui.motion.methFlingBehavior
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.meth.music.R
import com.meth.music.data.settings.AppSettings
import com.meth.music.ui.icons.SfIcons
import com.meth.music.ui.screens.RowDivider
import com.meth.music.ui.screens.SettingsGroup
import com.meth.music.ui.screens.SettingsPageTitle
import com.meth.music.ui.screens.SettingsRow

/**
 * Lightweight customisation for the full-screen lock screen player. The flags already drive
 * [com.meth.music.ui.lockscreen.LockScreenPlayer] and [com.meth.music.ui.lockscreen.LockScreenActivity];
 * this sheet only exposes them without adding another settings layer.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LockScreenSettingsDialog(onClose: () -> Unit) {
    val largeClock by AppSettings.lockScreenLargeClock.collectAsStateWithLifecycle()
    val animatedArtwork by AppSettings.lockScreenAnimatedArtwork.collectAsStateWithLifecycle()
    val tallArtwork by AppSettings.lockScreenTallArtwork.collectAsStateWithLifecycle()
    val quickActions by AppSettings.lockScreenQuickActions.collectAsStateWithLifecycle()
    val keepAwake by AppSettings.lockScreenKeepAwake.collectAsStateWithLifecycle()
    val showArtwork by AppSettings.lockScreenShowArtwork.collectAsStateWithLifecycle()
    val showDate by AppSettings.lockScreenShowDate.collectAsStateWithLifecycle()
    val glassClock by AppSettings.lockScreenGlassClock.collectAsStateWithLifecycle()
    val homeIndicator by AppSettings.lockScreenHomeIndicator.collectAsStateWithLifecycle()

    MethModalSheet(
        onDismissRequest = onClose,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            Modifier
                .verticalScroll(rememberScrollState(), flingBehavior = methFlingBehavior())
                .navigationBarsPadding()
                .padding(bottom = 16.dp),
        ) {
            SettingsPageTitle(stringResource(R.string.lock_screen_settings_title))
            SettingsGroup {
                SettingsRow(
                    icon = SfIcons.Clock,
                    title = stringResource(R.string.lock_screen_large_clock),
                    subtitle = stringResource(R.string.lock_screen_large_clock_sub),
                    trailing = {
                        IosSwitch(checked = largeClock, onCheckedChange = AppSettings::setLockScreenLargeClock)
                    },
                    onClick = { AppSettings.setLockScreenLargeClock(!largeClock) },
                )
                RowDivider()
                SettingsRow(
                    icon = SfIcons.MotionPhotosOn,
                    title = stringResource(R.string.lock_screen_animated_artwork),
                    subtitle = stringResource(R.string.lock_screen_animated_artwork_sub),
                    trailing = {
                        IosSwitch(checked = animatedArtwork, onCheckedChange = AppSettings::setLockScreenAnimatedArtwork)
                    },
                    onClick = { AppSettings.setLockScreenAnimatedArtwork(!animatedArtwork) },
                )
                RowDivider()
                SettingsRow(
                    icon = SfIcons.Fullscreen,
                    title = stringResource(R.string.lock_screen_tall_artwork),
                    subtitle = stringResource(R.string.lock_screen_tall_artwork_sub),
                    trailing = {
                        IosSwitch(checked = tallArtwork, onCheckedChange = AppSettings::setLockScreenTallArtwork)
                    },
                    onClick = { AppSettings.setLockScreenTallArtwork(!tallArtwork) },
                )
                RowDivider()
                SettingsRow(
                    icon = SfIcons.Sparkles,
                    title = stringResource(R.string.lock_screen_quick_actions),
                    subtitle = stringResource(R.string.lock_screen_quick_actions_sub),
                    trailing = {
                        IosSwitch(checked = quickActions, onCheckedChange = AppSettings::setLockScreenQuickActions)
                    },
                    onClick = { AppSettings.setLockScreenQuickActions(!quickActions) },
                )
                RowDivider()
                SettingsRow(
                    icon = SfIcons.Photo,
                    title = stringResource(R.string.lock_screen_show_artwork),
                    subtitle = stringResource(R.string.lock_screen_show_artwork_sub),
                    trailing = {
                        IosSwitch(checked = showArtwork, onCheckedChange = AppSettings::setLockScreenShowArtwork)
                    },
                    onClick = { AppSettings.setLockScreenShowArtwork(!showArtwork) },
                )
                RowDivider()
                SettingsRow(
                    icon = SfIcons.Clock,
                    title = stringResource(R.string.lock_screen_show_date),
                    subtitle = stringResource(R.string.lock_screen_show_date_sub),
                    trailing = {
                        IosSwitch(checked = showDate, onCheckedChange = AppSettings::setLockScreenShowDate)
                    },
                    onClick = { AppSettings.setLockScreenShowDate(!showDate) },
                )
                RowDivider()
                SettingsRow(
                    icon = SfIcons.AutoAwesome,
                    title = stringResource(R.string.lock_screen_glass_clock),
                    subtitle = stringResource(R.string.lock_screen_glass_clock_sub),
                    trailing = {
                        IosSwitch(checked = glassClock, onCheckedChange = AppSettings::setLockScreenGlassClock)
                    },
                    onClick = { AppSettings.setLockScreenGlassClock(!glassClock) },
                )
                RowDivider()
                SettingsRow(
                    icon = SfIcons.Home,
                    title = stringResource(R.string.lock_screen_home_indicator),
                    subtitle = stringResource(R.string.lock_screen_home_indicator_sub),
                    trailing = {
                        IosSwitch(checked = homeIndicator, onCheckedChange = AppSettings::setLockScreenHomeIndicator)
                    },
                    onClick = { AppSettings.setLockScreenHomeIndicator(!homeIndicator) },
                )
                RowDivider()
                SettingsRow(
                    icon = SfIcons.Brightness,
                    title = stringResource(R.string.lock_screen_keep_awake),
                    subtitle = stringResource(R.string.lock_screen_keep_awake_sub),
                    trailing = {
                        IosSwitch(checked = keepAwake, onCheckedChange = AppSettings::setLockScreenKeepAwake)
                    },
                    onClick = { AppSettings.setLockScreenKeepAwake(!keepAwake) },
                )
            }
        }
    }
}
