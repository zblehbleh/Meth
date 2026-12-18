package com.meth.music.ui.radio

import com.meth.music.data.settings.AppSettings
import com.meth.music.extension.ExtensionHost
import com.meth.music.ui.screens.RadioCustomisation
import com.meth.music.ui.screens.RadioStart
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/** Meth: Radio's Customise choices, kept in [AppSettings]. One object, so MainActivity passes no lambdas. */
object MethRadioPrefs : RadioCustomisation {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override val order: StateFlow<List<String>> get() = AppSettings.radioOrder

    override fun setOrder(keys: List<String>) = AppSettings.setRadioOrder(keys)

    override val start: StateFlow<RadioStart> by lazy {
        AppSettings.radioStart.map(::startOf).stateIn(scope, SharingStarted.Eagerly, startOf(AppSettings.radioStart.value))
    }

    override fun setStart(start: RadioStart) = AppSettings.setRadioStart(
        when (start) { RadioStart.BOTH -> "both"; RadioStart.YOUTUBE -> "youtube"; RadioStart.EXTENSION -> "extension" },
    )

    override val extensionName: String?
        get() = ExtensionHost.extensions.value.firstOrNull()?.name

    fun startOf(value: String): RadioStart = when (value) {
        "youtube" -> RadioStart.YOUTUBE
        "extension" -> RadioStart.EXTENSION
        else -> RadioStart.BOTH
    }
}
