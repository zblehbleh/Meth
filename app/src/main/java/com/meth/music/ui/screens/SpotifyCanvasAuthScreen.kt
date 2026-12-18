package com.meth.music.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.meth.music.R
import com.meth.music.data.settings.AppSettings
import com.meth.music.ui.components.IosSwitch
import com.meth.music.ui.components.PasteLinkButton
import com.meth.music.ui.components.PillTextField
import com.meth.music.ui.icons.SfIcons
import com.meth.music.ui.theme.stableStatusBarInsets

/**
 * Spotify Canvas: the short looping videos Spotify shows behind a song.
 *
 * METH: in the settings pages' own look (cards, rows, switches) rather than Material's boxes.
 * - One switch said the positive way, "Use Spotify Canvas" (on = used). It is the same saved
 *   value as before ([AppSettings.disableSpotifyCanvas]), only shown the other way round.
 * - Canvas uses the one Spotify sign-in the app already has (Settings → Your accounts → Spotify),
 *   so someone signed in sees "Using your Spotify sign-in" and has nothing to do. Someone who is
 *   not gets one button to sign in; the old copy-a-cookie way stays, folded under "Other way".
 * - Works with or without the Spotify extension: Canvas is the app's own feature.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SpotifyCanvasAuthScreen(
    onNavigateUp: () -> Unit,
    onSignIn: () -> Unit = {},
) {
    val currentToken by AppSettings.spotifySpdcToken.collectAsStateWithLifecycle()
    val disableSpotify by AppSettings.disableSpotifyCanvas.collectAsStateWithLifecycle()
    val autoHidePlayer by AppSettings.spotifyCanvasAutoHide.collectAsStateWithLifecycle()
    val prioritizeSpotify by AppSettings.prioritizeSpotifyCanvas.collectAsStateWithLifecycle()
    var tokenInput by remember(currentToken) { mutableStateOf(currentToken) }
    var otherWayOpen by rememberSaveable { mutableStateOf(false) }
    val signedIn = currentToken.isNotBlank()
    val useCanvas = !disableSpotify

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.integrate_spotify_canvas)) },
                navigationIcon = {
                    IconButton(onClick = onNavigateUp) {
                        Icon(SfIcons.ArrowBack, contentDescription = stringResource(R.string.back))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                // Kept clear of the status bar even while the player has it hidden.
                windowInsets = stableStatusBarInsets(),
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState()),
        ) {
            SettingsGroup(topSpacing = 8.dp, footer = stringResource(R.string.meth_canvas_footer)) {
                SettingsRow(
                    icon = SfIcons.MotionPhotosOn,
                    title = stringResource(R.string.meth_canvas_use),
                    subtitle = stringResource(R.string.meth_canvas_use_sub),
                    trailing = {
                        IosSwitch(checked = useCanvas, onCheckedChange = { AppSettings.setDisableSpotifyCanvas(!it) })
                    },
                    onClick = { AppSettings.setDisableSpotifyCanvas(useCanvas) },
                )
                RowDivider()
                SettingsRow(
                    icon = SfIcons.Clock,
                    title = stringResource(R.string.spotify_canvas_auto_hide),
                    subtitle = stringResource(R.string.spotify_canvas_auto_hide_subtitle),
                    enabled = useCanvas,
                    trailing = {
                        IosSwitch(
                            checked = autoHidePlayer,
                            onCheckedChange = AppSettings::setSpotifyCanvasAutoHide,
                            enabled = useCanvas,
                        )
                    },
                    onClick = { AppSettings.setSpotifyCanvasAutoHide(!autoHidePlayer) },
                )
                RowDivider()
                SettingsRow(
                    icon = SfIcons.StarFill,
                    title = stringResource(R.string.prioritize_spotify_canvas),
                    subtitle = stringResource(R.string.prioritize_spotify_canvas_subtitle),
                    enabled = useCanvas,
                    trailing = {
                        IosSwitch(
                            checked = prioritizeSpotify,
                            onCheckedChange = AppSettings::setPrioritizeSpotifyCanvas,
                            enabled = useCanvas,
                        )
                    },
                    onClick = { AppSettings.setPrioritizeSpotifyCanvas(!prioritizeSpotify) },
                )
            }

            SettingsGroup(header = stringResource(R.string.meth_canvas_g_signin)) {
                if (signedIn) {
                    SettingsRow(
                        icon = SfIcons.Downloaded,
                        title = stringResource(R.string.meth_canvas_signed_in),
                        subtitle = stringResource(R.string.meth_canvas_signed_in_sub),
                    )
                } else {
                    SettingsRow(
                        icon = SfIcons.Login,
                        title = stringResource(R.string.meth_canvas_sign_in),
                        subtitle = stringResource(R.string.meth_canvas_sign_in_sub),
                        enabled = useCanvas,
                        onClick = onSignIn,
                    )
                }
                RowDivider()
                SettingsRow(
                    icon = SfIcons.Key,
                    title = stringResource(R.string.meth_canvas_other),
                    subtitle = stringResource(R.string.meth_canvas_other_sub),
                    enabled = useCanvas,
                    onClick = { otherWayOpen = !otherWayOpen },
                )
                AnimatedVisibility(visible = otherWayOpen && useCanvas) {
                    Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 14.dp)) {
                        Text(
                            text = stringResource(R.string.spotify_canvas_setup_steps),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(bottom = 10.dp),
                        )
                        PillTextField(
                            value = tokenInput,
                            onValueChange = { tokenInput = it },
                            placeholder = stringResource(R.string.spdc_token),
                            container = MaterialTheme.colorScheme.surface,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                            // METH: Paste always shows; it replaces what is there.
                            trailing = { PasteLinkButton(onPaste = { tokenInput = it }) },
                        )
                    }
                }
                AnimatedVisibility(visible = otherWayOpen && useCanvas) {
                    Column {
                        RowDivider()
                        SettingsRow(
                            title = stringResource(R.string.save),
                            enabled = tokenInput.isNotBlank() && tokenInput.trim() != currentToken,
                            onClick = {
                                AppSettings.setSpotifySpdcToken(tokenInput.trim())
                                otherWayOpen = false
                            },
                        )
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}
