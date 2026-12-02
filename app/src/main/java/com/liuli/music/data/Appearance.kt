package com.liuli.music.data

import kotlinx.serialization.Serializable

const val CLOUD_ACCENT_INDEX = 5
const val SAKURA_ACCENT_INDEX = 6

/** 底部导航形态 */
@Serializable
enum class NavStyle(val label: String) {
    GLASS("玻璃一体"), FLOAT("悬浮卡片"), MINIMAL("极简直条"), PILL("胶囊指示"),
    RETRO("复古"), MODERN("现代"), TECH("科技"),
}

/** 迷你播放条形态 */
@Serializable
enum class MiniStyle(val label: String) {
    ROUND("圆润条"), RECT("方形条"), FLOAT("悬浮条"), COMPACT("紧凑条"),
}

/** 底色风格（影响整屏背景，让不同预设一眼可分） */
@Serializable
enum class BaseStyle(val label: String) {
    DEFAULT("默认"), PURE_BLACK("纯黑"), WARM("暖调"), PAPER("纸白"), BEAR("奶油暖白"), CAT("灰白涂鸦"), WHALE("海蓝鲸语"), RAGDOLL("暖咖手绘"), CLOUD("云音纯白"), MINIMAL_PINK("樱粉留白"),
}

/** 首页可独立开关 / 排序的模块 */
@Serializable
enum class HomeBlock(val label: String) {
    BANNER("轮播横幅"), ENTRIES("快捷入口"), DAILY("每日推荐"), STYLES("风格电台"), PLAYLISTS("歌单广场"), TOPLISTS("排行榜"),
}

val DefaultHomeBlocks = listOf(
    HomeBlock.BANNER, HomeBlock.ENTRIES, HomeBlock.PLAYLISTS, HomeBlock.DAILY, HomeBlock.TOPLISTS, HomeBlock.STYLES,
)

/**
 * 全量可单独调整的布局参数。所有字段都是基础类型，可序列化、可逐项覆盖。
 * 每个字段都能在「外观实验室」里单独改，改任意一项即进入「自定义」状态。
 */
@Serializable
data class UiLayout(
    // ---- 全局材质 ----
    val cornerDp: Int = 20,
    val glassStrength: Float = 1f,
    val borderAlpha: Float = 1f,
    val blurRadiusDp: Int = 60,
    val backdropDim: Float = 1f,
    val aurora: Boolean = true,
    val baseStyle: BaseStyle = BaseStyle.DEFAULT,
    val sectionFontSp: Int = 17,
    val smallTagRadiusDp: Int = 4,
    val songCoverRadiusDp: Int = 10,
    // ---- 底部导航 ----
    val navStyle: NavStyle = NavStyle.GLASS,
    val bottomBarHeightDp: Int = 64,
    val bottomBarCornerDp: Int = 22,
    val showTabLabels: Boolean = true,
    val tabIconBg: Boolean = true,
    val tabWidthDp: Int = 80,
    // ---- 迷你播放条 ----
    val miniStyle: MiniStyle = MiniStyle.ROUND,
    val miniHeightDp: Int = 60,
    val miniCornerDp: Int = 30,
    val miniRoundCover: Boolean = true,
    val miniCoverSizeDp: Int = 44,
    val showMiniQuality: Boolean = true,
    val showMiniProgress: Boolean = true,
    val showMiniQueue: Boolean = true,
    // ---- 首页 ----
    val homePaddingDp: Int = 16,
    val headerFontSp: Int = 22,
    val showGreeting: Boolean = true,
    val showSearchBar: Boolean = true,
    val searchBarHeightDp: Int = 36,
    val bannerRatio: Float = 2.4f,
    val bannerCornerDp: Int = 18,
    val quickEntryWidthDp: Int = 66,
    val gridColumns: Int = 3,
    val playlistCardRatio: Float = 1f,
    val playlistCardCornerDp: Int = 14,
    val rankCoverSizeDp: Int = 64,
    val homeBlocks: List<HomeBlock> = DefaultHomeBlocks,
    // ---- 播放器 ----
    val playerControlSizeDp: Int = 70,
    val playerLyricFontSp: Int = 17,
    val lyricLineSpacingSp: Int = 8,
    val lyricPaddingHorizontalDp: Int = 30,
    val showPlayerQuality: Boolean = true,
    val seekBarHeightDp: Int = 4,
    val playerBackdropDim: Float = 0.85f,
    // ---- 主题专属插画 ----
    val bearTheme: Boolean = false,
    val catTheme: Boolean = false,
    val whaleTheme: Boolean = false,
    val ragdollTheme: Boolean = false,
    val showBearHero: Boolean = true,
    val showBearEmpty: Boolean = true,
    // ---- 功能图标包 ----
    val iconPack: IconPack = IconPack.GLASS,
    val flatSurface: Boolean = false,
    val largeTitles: Boolean = false,
    val frostedBars: Boolean = false,
)

/** 开箱即用的 UI 预设，每套 = 主题 + 强调色 + 播放器样式 + 一整套布局参数 */
@Serializable
enum class UiPreset(
    val label: String,
    val desc: String,
    val themeMode: ThemeMode,
    val accentIndex: Int,
    val playerStyle: PlayerStyle,
    val iconPack: IconPack,
) {
    GLASS("海蓝鲸语", "静谧海蓝 · 蓝发鲸尾插画与柔光图标", ThemeMode.LIGHT, 0, PlayerStyle.CARD, IconPack.GLASS),
    VINYL_NIGHT("黑胶夜航", "暖调深色 · 海蓝 · 大圆角", ThemeMode.DARK, 0, PlayerStyle.VINYL, IconPack.GLASS),
    PAPER("纸感清爽", "浅色纸白 · 晴空蓝极简图标 · 轻玻璃", ThemeMode.LIGHT, 2, PlayerStyle.CARD, IconPack.LINE),
    NEON("灰白涂鸦猫", "浅灰涂鸦 · 圆眼小猫专属插画与图标", ThemeMode.LIGHT, 3, PlayerStyle.CARD, IconPack.NEON),
    MINIMAL("极简留白", "浅色极简 · 隐藏冗余模块", ThemeMode.LIGHT, 2, PlayerStyle.CARD, IconPack.LINE),
    MAGAZINE("卡片杂志", "浅色大图 · 海蓝 · 两列排版", ThemeMode.LIGHT, 0, PlayerStyle.CARD, IconPack.GLASS),
    RETRO("复古暖橙", "暖调深色 · 焦糖橙 · 黑胶", ThemeMode.DARK, 4, PlayerStyle.VINYL, IconPack.BEAR),
    OLED("纯黑沉浸", "纯黑无光晕 · 雾灰蓝 · 沉浸歌词", ThemeMode.DARK, 3, PlayerStyle.LYRIC, IconPack.GLASS),
    RILAKKUMA("奶油小熊", "奶油暖白 · 软萌棕熊双图与专属图标", ThemeMode.LIGHT, 4, PlayerStyle.CARD, IconPack.BEAR),
    CELADON("暖咖小猫", "暖咖手绘 · 蓝眼小猫涂鸦与暖调图标", ThemeMode.LIGHT, 1, PlayerStyle.CARD, IconPack.CREAM),
    CLOUD("网易云风格", "白底红调 · 简洁卡片 · 黑胶唱片播放页", ThemeMode.LIGHT, CLOUD_ACCENT_INDEX, PlayerStyle.VINYL, IconPack.LINE),
    SAKURA("Apple Music 风格", "纯白大标题 · 磨砂底栏 · 大封面播放页", ThemeMode.SYSTEM, SAKURA_ACCENT_INDEX, PlayerStyle.ARTWORK, IconPack.LINE),
    ;

    private val base get() = UiLayout(iconPack = iconPack)

    val spec: UiLayout
        get() = when (this) {
            SAKURA -> base.copy(
                baseStyle = BaseStyle.MINIMAL_PINK, largeTitles = true, frostedBars = true,
                flatSurface = true, aurora = false, borderAlpha = 0f, cornerDp = 10,
                songCoverRadiusDp = 6, playlistCardCornerDp = 8, bannerCornerDp = 10,
                smallTagRadiusDp = 4, showGreeting = false, miniCornerDp = 14,
                homeBlocks = listOf(HomeBlock.BANNER, HomeBlock.DAILY, HomeBlock.PLAYLISTS,
                    HomeBlock.TOPLISTS, HomeBlock.STYLES, HomeBlock.ENTRIES),
            )
            CLOUD -> base.copy(
                baseStyle = BaseStyle.CLOUD, flatSurface = true, aurora = false, glassStrength = 1f,
                borderAlpha = 0f, cornerDp = 12, navStyle = NavStyle.MINIMAL, miniStyle = MiniStyle.RECT,
                miniHeightDp = 56, miniCornerDp = 0, bottomBarCornerDp = 0, homePaddingDp = 16, showMiniQuality = false,
                headerFontSp = 20, sectionFontSp = 17, searchBarHeightDp = 36, bannerRatio = 2.6f,
                bannerCornerDp = 10, gridColumns = 3, playlistCardRatio = 1f, playlistCardCornerDp = 10,
                songCoverRadiusDp = 6, smallTagRadiusDp = 3, rankCoverSizeDp = 64, playerControlSizeDp = 66,
                seekBarHeightDp = 2, showGreeting = false,
                homeBlocks = listOf(HomeBlock.BANNER, HomeBlock.ENTRIES, HomeBlock.PLAYLISTS,
                    HomeBlock.DAILY, HomeBlock.TOPLISTS, HomeBlock.STYLES),
            )
            GLASS -> base.copy(
                baseStyle = BaseStyle.WHALE, glassStrength = 0.68f, borderAlpha = 0.85f,
                blurRadiusDp = 22, aurora = false, cornerDp = 24, navStyle = NavStyle.FLOAT,
                miniStyle = MiniStyle.ROUND, miniCornerDp = 26, bottomBarCornerDp = 28,
                homePaddingDp = 18, headerFontSp = 23, bannerRatio = 1.85f, bannerCornerDp = 22,
                quickEntryWidthDp = 70, gridColumns = 2, playlistCardRatio = 0.85f,
                playlistCardCornerDp = 20, rankCoverSizeDp = 70, songCoverRadiusDp = 16,
                smallTagRadiusDp = 10, playerControlSizeDp = 72, playerLyricFontSp = 18,
                lyricLineSpacingSp = 10, seekBarHeightDp = 5,
                whaleTheme = true, showBearHero = true, showBearEmpty = true,
            )
            VINYL_NIGHT -> base.copy(
                baseStyle = BaseStyle.WARM, glassStrength = 0.82f, blurRadiusDp = 80,
                backdropDim = 0.92f, cornerDp = 26, miniStyle = MiniStyle.FLOAT,
                bottomBarCornerDp = 28, navStyle = NavStyle.FLOAT,
            )
            PAPER -> base.copy(
                baseStyle = BaseStyle.PAPER, glassStrength = 0.5f, borderAlpha = 0.6f,
                blurRadiusDp = 24, aurora = false, cornerDp = 12, navStyle = NavStyle.MINIMAL,
                miniStyle = MiniStyle.RECT, miniCornerDp = 12, bannerRatio = 2.0f,
                songCoverRadiusDp = 8, sectionFontSp = 17,
            )
            NEON -> base.copy(
                baseStyle = BaseStyle.CAT, glassStrength = 0.65f, borderAlpha = 0.9f,
                blurRadiusDp = 18, aurora = false, cornerDp = 24, navStyle = NavStyle.FLOAT,
                miniStyle = MiniStyle.ROUND, miniCornerDp = 26, bottomBarCornerDp = 28,
                homePaddingDp = 18, headerFontSp = 23, bannerRatio = 1.85f, bannerCornerDp = 22,
                quickEntryWidthDp = 70, gridColumns = 2, playlistCardRatio = 0.85f,
                playlistCardCornerDp = 20, rankCoverSizeDp = 70, songCoverRadiusDp = 16,
                smallTagRadiusDp = 10, playerControlSizeDp = 72, playerLyricFontSp = 18,
                lyricLineSpacingSp = 10, seekBarHeightDp = 5,
                catTheme = true, showBearHero = true, showBearEmpty = true,
            )
            MINIMAL -> base.copy(
                baseStyle = BaseStyle.PAPER, glassStrength = 0.3f, borderAlpha = 0.4f,
                aurora = false, blurRadiusDp = 20, cornerDp = 8, navStyle = NavStyle.MINIMAL,
                showTabLabels = false, tabIconBg = false, sectionFontSp = 16,
                showMiniProgress = false, showMiniQueue = false,
                homeBlocks = listOf(HomeBlock.DAILY, HomeBlock.PLAYLISTS, HomeBlock.TOPLISTS),
                showGreeting = false, bannerRatio = 2.8f,
            )
            MAGAZINE -> base.copy(
                baseStyle = BaseStyle.PAPER, glassStrength = 0.7f, blurRadiusDp = 30,
                cornerDp = 10, headerFontSp = 26, sectionFontSp = 20, gridColumns = 2,
                playlistCardRatio = 0.72f, bannerRatio = 1.8f, rankCoverSizeDp = 88,
                playlistCardCornerDp = 10, songCoverRadiusDp = 8,
            )
            RETRO -> base.copy(
                baseStyle = BaseStyle.WARM, glassStrength = 0.9f, aurora = true,
                blurRadiusDp = 70, cornerDp = 28, backdropDim = 1.0f,
                miniStyle = MiniStyle.ROUND, miniCornerDp = 28, bottomBarCornerDp = 30,
            )
            OLED -> base.copy(
                baseStyle = BaseStyle.PURE_BLACK, glassStrength = 0.4f, borderAlpha = 0.5f,
                aurora = false, blurRadiusDp = 20, cornerDp = 6, navStyle = NavStyle.MINIMAL,
                showTabLabels = false, miniStyle = MiniStyle.COMPACT, playerBackdropDim = 0.6f,
                homeBlocks = listOf(HomeBlock.ENTRIES, HomeBlock.DAILY, HomeBlock.PLAYLISTS),
            )
            RILAKKUMA -> base.copy(
                baseStyle = BaseStyle.BEAR, glassStrength = 0.6f, borderAlpha = 0.8f,
                blurRadiusDp = 18, aurora = false, cornerDp = 28, navStyle = NavStyle.FLOAT,
                miniStyle = MiniStyle.ROUND, miniCornerDp = 28, bottomBarCornerDp = 30,
                homePaddingDp = 18, headerFontSp = 23, bannerRatio = 1.8f, bannerCornerDp = 24,
                quickEntryWidthDp = 72, gridColumns = 2, playlistCardRatio = 0.82f,
                playlistCardCornerDp = 22, rankCoverSizeDp = 72, songCoverRadiusDp = 18,
                smallTagRadiusDp = 10, playerControlSizeDp = 74, playerLyricFontSp = 18,
                lyricLineSpacingSp = 10, seekBarHeightDp = 5,
                bearTheme = true, showBearHero = true, showBearEmpty = true,
            )
            CELADON -> base.copy(
                baseStyle = BaseStyle.RAGDOLL, glassStrength = 0.62f, borderAlpha = 0.9f,
                blurRadiusDp = 18, aurora = false, cornerDp = 24, navStyle = NavStyle.FLOAT,
                miniStyle = MiniStyle.ROUND, miniCornerDp = 26, bottomBarCornerDp = 28,
                homePaddingDp = 18, headerFontSp = 23, bannerRatio = 1.85f, bannerCornerDp = 22,
                quickEntryWidthDp = 70, gridColumns = 2, playlistCardRatio = 0.85f,
                playlistCardCornerDp = 20, rankCoverSizeDp = 70, songCoverRadiusDp = 16,
                smallTagRadiusDp = 10, playerControlSizeDp = 72, playerLyricFontSp = 18,
                lyricLineSpacingSp = 10, seekBarHeightDp = 5,
                ragdollTheme = true, showBearHero = true, showBearEmpty = true,
            )
        }

    /** 精选展示的一键预设。 */
    companion object {
        val featured: List<UiPreset> = listOf(CLOUD, SAKURA, NEON, GLASS, CELADON, PAPER, RILAKKUMA)
    }

    /** 一键套用整套预设，同步匹配对应竖屏双图背景，回到「未自定义」状态 */
    fun applyTo(s: AppSettings): AppSettings = s.copy(
        themeMode = themeMode,
        accentIndex = accentIndex,
        playerStyle = playerStyle,
        bannerIndex = when (this) {
            CELADON, OLED, VINYL_NIGHT -> 0
            PAPER, MINIMAL, MAGAZINE -> 1
            GLASS, RETRO -> 2
            RILAKKUMA -> 3
            NEON, CLOUD -> 4
            SAKURA -> s.bannerIndex
        },
        ui = spec,
        uiPreset = this,
        uiCustomized = false,
    )
}
