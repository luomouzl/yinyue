package com.liuli.music.data

import androidx.annotation.DrawableRes
import com.liuli.music.AppGraph
import com.liuli.music.R
import kotlinx.serialization.Serializable

/** 功能图标包：5 套主题各自 1对1 专属生图图标包（首页快捷入口 / 我的页大卡小卡统一适配） */
@Serializable
enum class IconPack(val label: String) {
    GLASS("海蓝鲸语"), CREAM("暖咖手绘"), LINE("纸感晴蓝"), NEON("灰白涂鸦"), BEAR("奶油小熊"),
}

/** 桌面软件图标包：5 套差异化桌面图标 */
@Serializable
enum class AppIconPack(val label: String) {
    GLASS("蓝鲸头像"), CREAM("暖咖猫头像"), NEON("涂鸦猫头像"), MONO("极简留声"), BEAR("奶油熊头像"),
}

enum class IconKey { DAILY, RADIO, CHART, IMPORT, DOWNLOAD, HISTORY, FAVORITE, TASK, AVATAR, EDIT, SETTINGS }

object VisualAssets {
    /** 4 张默认横幅背景 */
    val allBanners = intArrayOf(
        R.drawable.bg_default_night,
        R.drawable.bg_default_dawn,
        R.drawable.bg_default_sakura,
        R.drawable.bg_default_bear,
    )

    /** 5 套个人主页竖屏全屏双图（首屏主景 + 下滑渐变延展深景） */
    val profilePairs: List<Pair<Int, Int>> = listOf(
        R.drawable.bg_profile_night_1 to R.drawable.bg_profile_night_2,
        R.drawable.bg_profile_dawn_1 to R.drawable.bg_profile_dawn_2,
        R.drawable.bg_profile_sakura_1 to R.drawable.bg_profile_sakura_2,
        R.drawable.bg_profile_bear_1 to R.drawable.bg_profile_bear_2,
        R.drawable.bg_profile_cat_1 to R.drawable.bg_profile_cat_2,
    )

    fun profilePair(index: Int): Pair<Int, Int> = profilePairs.getOrElse(index) { profilePairs[0] }

    /** 按 5 大主题色自动匹配最协调的功能图标包 */
    fun iconPackForAccent(accentIndex: Int): IconPack = when (accentIndex) {
        0 -> IconPack.GLASS
        1 -> IconPack.CREAM
        2 -> IconPack.LINE
        3 -> IconPack.NEON
        4 -> IconPack.BEAR
        else -> IconPack.GLASS
    }

    @DrawableRes
    fun background(index: Int): Int = allBanners.getOrElse(index) { allBanners[0] }

    @DrawableRes
    fun appIcon(pack: AppIconPack): Int = when (pack) {
        AppIconPack.GLASS -> R.mipmap.ic_launcher_glass
        AppIconPack.CREAM -> R.mipmap.ic_launcher_cream
        AppIconPack.NEON -> R.mipmap.ic_launcher_neon
        AppIconPack.MONO -> R.mipmap.ic_launcher_mono
        AppIconPack.BEAR -> R.mipmap.ic_launcher_bear
    }

    /** 跟随当前主题变化的提示弹窗标志图案 */
    @DrawableRes
    fun toastBadge(
        pack: IconPack,
        bearTheme: Boolean,
        catTheme: Boolean = false,
        whaleTheme: Boolean = false,
        ragdollTheme: Boolean = false,
    ): Int = when {
        whaleTheme || pack == IconPack.GLASS -> R.drawable.ic_toast_whale
        ragdollTheme || pack == IconPack.CREAM -> R.drawable.ic_toast_ragdoll
        catTheme || pack == IconPack.NEON -> R.drawable.ic_toast_cat
        bearTheme || pack == IconPack.BEAR -> R.drawable.ic_toast_bear
        pack == IconPack.LINE -> R.drawable.ic_line_daily
        else -> R.drawable.ic_toast_cat
    }

    private val cache = HashMap<String, Int>()

    /** 资源名 ic_<pack>_<key>.webp；keep.xml 保证 release 不被 shrinker 删掉 */
    @DrawableRes
    fun icon(pack: IconPack, key: IconKey): Int {
        val name = "ic_" + pack.name.lowercase() + "_" + key.name.lowercase()
        return cache.getOrPut(name) {
            val app = AppGraph.app
            val id = app.resources.getIdentifier(name, "drawable", app.packageName)
            if (id != 0) id else R.drawable.ic_glass_daily
        }
    }
}
