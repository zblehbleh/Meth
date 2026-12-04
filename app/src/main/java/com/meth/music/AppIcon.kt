package com.meth.music

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager

/**
 * The home-screen icon choices. Each is an `<activity-alias>` in the manifest
 * carrying the launcher intent filter; exactly one is enabled at a time.
 *
 * METH: the skull icons (Default is the blue one). The old Glass and Neon icons are gone; their
 * aliases stay in the manifest ([RETIRED]) so a phone that had one picked keeps a launcher entry
 * until [migrate] moves it to Default.
 */
enum class AppIcon(val alias: String, val iconRes: Int, val labelRes: Int, val previewRes: Int? = null) {
    // METH: the black skull is the default icon now; the first icon lives on as "Classic".
    // (Swapped on the same launcher entries, so everyone's saved pick keeps working.)
    Default("LauncherDefault", R.mipmap.ic_skull_black, R.string.app_icon_default),
    Black("LauncherMonochrome", R.mipmap.ic_launcher, R.string.meth_icon_classic),
    Grey("LauncherSkullGrey", R.mipmap.ic_skull_grey, R.string.meth_icon_grey),
    White("LauncherSkullWhite", R.mipmap.ic_skull_white, R.string.meth_icon_white),
    Purple("LauncherSkullPurple", R.mipmap.ic_skull_purple, R.string.meth_icon_purple),
    Pixel("LauncherSkullPixel", R.mipmap.ic_skull_pixel, R.string.meth_icon_pixel),
    Bricks("LauncherSkullBricks", R.mipmap.ic_skull_bricks, R.string.meth_icon_bricks),
    Liquid("LauncherSkullLiquid", R.mipmap.ic_skull_liquid, R.string.meth_icon_liquid);

    private fun component(context: Context) =
        ComponentName(context.packageName, "com.meth.music.$alias")

    companion object {
        /** Aliases of the retired Glass and Neon icons (see the manifest). */
        private val RETIRED = listOf("LauncherGlassLight", "LauncherGlassDark", "LauncherGlassClear", "LauncherGlassClearDark", "LauncherSamsungGlass", "LauncherSamsungGlassDark", "LauncherSamsungGlassClear", "LauncherSamsungGlassClearDark", "LauncherPixelGlass", "LauncherPixelGlassDark", "LauncherPixelGlassClear", "LauncherPixelGlassClearDark", "LauncherNeonSilver", "LauncherNeonCyan", "LauncherNeonViolet", "LauncherSamsungNeonSilver", "LauncherSamsungNeonCyan", "LauncherSamsungNeonViolet", "LauncherPixelNeonSilver", "LauncherPixelNeonCyan", "LauncherPixelNeonViolet")

        /** METH: a phone still on a retired icon moves to Default (run once at every start; cheap). */
        fun migrate(context: Context) {
            val pm = context.packageManager
            val onRetired = RETIRED.any {
                pm.getComponentEnabledSetting(ComponentName(context.packageName, "com.meth.music.$it")) ==
                    PackageManager.COMPONENT_ENABLED_STATE_ENABLED
            }
            if (onRetired) apply(context, Default)
        }

        fun current(context: Context): AppIcon {
            val pm = context.packageManager
            return entries.firstOrNull {
                pm.getComponentEnabledSetting(it.component(context)) ==
                    PackageManager.COMPONENT_ENABLED_STATE_ENABLED
            } ?: Default
        }

        /** Enables [icon] before disabling the rest so there is never a moment with no launcher entry. */
        fun apply(context: Context, icon: AppIcon) {
            val pm = context.packageManager
            pm.setComponentEnabledSetting(
                icon.component(context),
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                PackageManager.DONT_KILL_APP,
            )
            entries.filter { it != icon }.forEach {
                pm.setComponentEnabledSetting(
                    it.component(context),
                    PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                    PackageManager.DONT_KILL_APP,
                )
            }
            // METH: and the retired icons, so a phone never shows two METH icons.
            RETIRED.forEach {
                pm.setComponentEnabledSetting(
                    ComponentName(context.packageName, "com.meth.music.$it"),
                    PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                    PackageManager.DONT_KILL_APP,
                )
            }
        }
    }
}
