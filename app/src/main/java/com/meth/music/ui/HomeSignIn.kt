package com.meth.music.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.meth.music.data.settings.AppSettings

/**
 * METH: the "Sign in to YouTube Music" card on Home can be closed with its ✕. Once closed it stays
 * gone ([AppSettings.homeSignInHidden]); Customise Home has the switch that brings it back. Signing
 * in stays open from Library and Settings. Kept out of MainActivity, which is full.
 */
object HomeSignIn {
    /** [open] while the card may show; null once the listener closed it (Home then draws no card). */
    @Composable
    fun action(open: () -> Unit): (() -> Unit)? {
        val hidden by AppSettings.homeSignInHidden.collectAsStateWithLifecycle()
        return if (hidden) null else open
    }

    fun hide() = AppSettings.setHomeSignInHidden(true)
}
