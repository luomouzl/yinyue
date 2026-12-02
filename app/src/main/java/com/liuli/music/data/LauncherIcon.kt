package com.liuli.music.data

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager

/** 切换桌面入口图标：启用对应 activity-alias，禁用其余 */
object LauncherIcon {
    private const val PKG = "com.liuli.music"
    private val ALIASES = listOf("aliasGlass", "aliasCream", "aliasNeon", "aliasMono", "aliasBear")

    private fun alias(pack: AppIconPack): String = when (pack) {
        AppIconPack.GLASS -> "aliasGlass"
        AppIconPack.CREAM -> "aliasCream"
        AppIconPack.NEON -> "aliasNeon"
        AppIconPack.MONO -> "aliasMono"
        AppIconPack.BEAR -> "aliasBear"
    }

    fun apply(ctx: Context, pack: AppIconPack) {
        val pm = ctx.packageManager
        val chosen = alias(pack)
        ALIASES.forEach { n ->
            val cn = ComponentName(ctx, "$PKG.$n")
            val enabled = when (pm.getComponentEnabledSetting(cn)) {
                PackageManager.COMPONENT_ENABLED_STATE_DEFAULT -> n == "aliasNeon"
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED -> true
                else -> false
            }
            val shouldEnable = n == chosen
            if (enabled != shouldEnable) {
                pm.setComponentEnabledSetting(
                    cn,
                    if (shouldEnable) PackageManager.COMPONENT_ENABLED_STATE_ENABLED
                    else PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                    PackageManager.DONT_KILL_APP,
                )
            }
        }
    }
}
