package com.meth.music.data.hub

import android.content.Context
import com.meth.music.auth.SignedIn
import com.meth.music.data.model.Provider
import com.meth.music.data.settings.AppSettings

/**
 * Kilex Music: the app's one [MusicHub], answering from the phone's own settings and sign-ins.
 *
 * Reads two values already in memory each time it is asked (the Sources settings and the
 * sign-in states), so asking it is as cheap as reading a field.
 */
object Hub {
    @Volatile private var instance: MusicHub? = null

    /** Call once at start-up. Until then [get] answers as if nothing were signed in. */
    fun init(context: Context) {
        val youtube = SignedIn.state(context.applicationContext)
        instance = MusicHub(
            settings = { AppSettings.sourceSettings.value },
            signedIn = { provider ->
                when (provider) {
                    Provider.EXTENSION -> com.meth.music.extension.ExtensionHost.extensions.value.any { it.connected }
                    Provider.YOUTUBE_MUSIC -> youtube.value
                    Provider.DEVICE -> true
                }
            },
        )
    }

    fun get(): MusicHub = instance ?: signedOut

    private val signedOut = MusicHub({ AppSettings.sourceSettings.value }, { it == Provider.DEVICE })
}
