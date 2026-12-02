package com.liuli.music.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.serialization.Serializable

@Serializable
enum class PlayerStyle(val label: String, val desc: String) {
    VINYL("黑胶唱片", "唱针 + 旋转黑胶唱片"),
    CARD("封面卡片", "大封面卡片，暂停时轻微收缩"),
    PULSE("律动光环", "圆形旋转封面 + 呼吸扩散光环"),
    CASSETTE("复古磁带", "半透卡带外壳 + 双卷轴同步旋转"),
    CD_CASE("透明 CD 盒", "亚克力唱片盒 + 半露光盘流光旋转"),
    WAVEFORM("律动频谱", "柔和封面卡 + 实时跳跃均衡音浪"),
    POSTER("极简画报", "画廊留白相框 + 唱片信息铭牌"),
    LYRIC("沉浸歌词", "满屏滚动歌词，封面作柔和背景"),
    ARTWORK("大封面", "方形大封面，暂停时缩小，背景随封面取色"),
}

@Serializable
enum class ThemeMode(val label: String) { DARK("深色琉璃"), LIGHT("浅色琉璃"), SYSTEM("跟随系统") }

@Serializable
enum class RepeatMode(val label: String) { LIST("列表循环"), ONE("单曲循环"), SHUFFLE("随机播放") }

/** 播放器快捷栏 / 工具箱可用的功能项，支持在工具栏自由编辑固定到快捷栏 */
@Serializable
enum class PlayerShortcut(val shortLabel: String, val fullLabel: String) {
    LIKE("喜欢", "喜欢"),
    DOWNLOAD("下载", "本地下载"),
    COLLECT("收藏", "收藏到歌单"),
    LYRICS_TOGGLE("歌词", "歌词/封面"),
    SPEED("倍速", "倍速"),
    VOLUME("音量", "音量"),
    SLEEP("定时", "定时关闭"),
    EQUALIZER("均衡器", "均衡器"),
    DESKTOP_LYRICS("桌面歌词", "桌面歌词"),
    LYRIC_LOCK("歌词锁", "歌词锁定"),
    QUALITY("音质", "播放音质"),
    STYLE("样式", "播放器样式"),
    COVER_HD("封面原图", "封面原图"),
    SHARE("分享", "分享"),
}

val DefaultPlayerShortcuts: List<PlayerShortcut> = listOf(
    PlayerShortcut.LIKE,
    PlayerShortcut.DOWNLOAD,
    PlayerShortcut.COLLECT,
    PlayerShortcut.LYRICS_TOGGLE,
)

@Serializable
data class AppSettings(
    // 播放
    val playQuality: Quality = Quality.HIRES,
    /** 用户是否手动选过在线播放音质；false 时旧配置自动迁移到最高音质 */
    val playQualityCustomized: Boolean = false,
    val lowDataMode: Boolean = false,
    val fadeInOut: Boolean = true,
    val pauseOnUnplug: Boolean = true,
    val skipIntroSec: Int = 0,
    val autoNextOnError: Boolean = true,
    /** 后台播放防系统杀保护（默认开启：WakeLock + WifiLock + 划卡保活） */
    val keepAliveEnabled: Boolean = true,
    val rememberSpeed: Boolean = false,
    val speed: Float = 1f,
    val repeatMode: RepeatMode = RepeatMode.LIST,
    // 下载
    val downloadQuality: Quality = Quality.EXHIGH,
    val askQualityOnDownload: Boolean = true,
    val downloadLyric: Boolean = true,
    // 歌词与锁屏
    val showTranslation: Boolean = true,
    val lyricFontSp: Int = 17,
    val desktopLyrics: Boolean = false,
    val desktopLyricsLocked: Boolean = false,
    val desktopLyricsY: Int = 300,
    val desktopLyricsColor: Int = 0,
    /** 主题风格锁屏歌词显示（默认开启，可在设置关闭） */
    val lockScreenLyrics: Boolean = true,
    /** 锁屏显示版式：-1 表示多版式自动轮换，0..3 表示固定某一版式 */
    val lockScreenStyle: Int = -1,
    // 外观
    val playerStyle: PlayerStyle = PlayerStyle.VINYL,
    val themeMode: ThemeMode = ThemeMode.LIGHT,
    val accentIndex: Int = CLOUD_ACCENT_INDEX,
    /** 当前整套 UI 预设 */
    val uiPreset: UiPreset = UiPreset.CLOUD,
    /** 是否手动改过任意单项 / 主题；true 时显示「自定义」 */
    val uiCustomized: Boolean = false,
    /** 全部可单独调整的布局参数 */
    val ui: UiLayout = UiPreset.CLOUD.spec,
    val cloudMigrated: Boolean = false,
    /** 桌面软件图标（独立保存，切换后影响启动器入口） */
    val appIcon: AppIconPack = AppIconPack.NEON,
    // 均衡器
    val eqEnabled: Boolean = false,
    val eqPreset: String = "flat",
    val eqGains: List<Float> = List(10) { 0f },
    val eqPreamp: Float = 0f,
    // 缓存
    val cacheLimitMb: Int = 1024,
    // 个人主页
    val nickname: String = "琉璃听众",
    val signature: String = "把喜欢的歌，都藏进琉璃里。",
    val avatarPath: String? = null,
    val bannerIndex: Int = 4,
    // 搜索
    val searchSource: String = "ALL",
    val searchHistory: List<String> = emptyList(),
    /** 已暂停的搜索源（存 Source.name，空列表表示全部启用） */
    val disabledSources: List<String> = emptyList(),
    /** 自动过滤不可用音源：连续多首放不出来的平台 24 小时内不参与聚合搜索，已确认放不了的歌不出现在结果里 */
    val autoFilterSources: Boolean = true,
    /** 被自动屏蔽的平台：Source.name → 屏蔽截止时间（毫秒时间戳） */
    val blockedSources: Map<String, Long> = emptyMap(),
    // 播放器快捷栏自定义（最多 4 项，固定第 5 项为工具箱展开键）
    val playerShortcuts: List<PlayerShortcut> = DefaultPlayerShortcuts,
) {
    fun isSourceEnabled(source: Source): Boolean = source.name !in disabledSources

    /** 该平台当前是否被「自动过滤不可用音源」屏蔽 */
    fun isSourceAutoBlocked(source: Source, now: Long = System.currentTimeMillis()): Boolean =
        autoFilterSources && (blockedSources[source.name] ?: 0L) > now

    fun enabledSearchSources(): List<Source> =
        Source.entries.filter { it.searchable && isSourceEnabled(it) }
            .ifEmpty { Source.entries.filter { it.searchable } }
}

class SettingsRepo(context: Context) {
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
    private val _state = MutableStateFlow(load())
    val state: StateFlow<AppSettings> = _state.asStateFlow()
    val value: AppSettings get() = _state.value

    private fun load(): AppSettings {
        val raw = prefs.getString("json", null) ?: return AppSettings(cloudMigrated = true)
        val s = runCatching { AppJson.decodeFromString(AppSettings.serializer(), raw) }.getOrElse { return AppSettings() }
        // 旧版本默认「极高」：用户没手动选过就自动升到最高音质 Hi-Res
        val migrated = if (!s.playQualityCustomized && s.playQuality != Quality.HIRES) s.copy(playQuality = Quality.HIRES) else s
        // 无预设字段的早期配置可能只保存了单独调过的主题或样式。
        val hasPreset = raw.contains("\"uiPreset\"")
        val changedLegacyAppearance = !raw.contains("\"uiCustomized\"") && (
            raw.contains("\"ui\"") ||
                (raw.contains("\"accentIndex\"") && migrated.accentIndex != UiPreset.NEON.accentIndex) ||
                (raw.contains("\"playerStyle\"") && migrated.playerStyle != UiPreset.NEON.playerStyle) ||
                migrated.themeMode != UiPreset.NEON.themeMode
            )
        val legacy = if (!hasPreset && (migrated.uiCustomized || changedLegacyAppearance)) migrated.copy(
            uiCustomized = true,
            uiPreset = UiPreset.NEON,
            ui = if (raw.contains("\"ui\"")) migrated.ui else UiPreset.NEON.spec,
            accentIndex = if (raw.contains("\"accentIndex\"")) migrated.accentIndex else UiPreset.NEON.accentIndex,
            playerStyle = if (raw.contains("\"playerStyle\"")) migrated.playerStyle else UiPreset.NEON.playerStyle,
        ) else migrated
        if (legacy.cloudMigrated) return legacy
        val cloud = (if (legacy.uiCustomized) legacy else UiPreset.CLOUD.applyTo(legacy)).copy(cloudMigrated = true)
        persist(cloud)
        return cloud
    }

    fun update(block: (AppSettings) -> AppSettings) {
        _state.update(block)
        persist(_state.value)
    }

    private fun persist(settings: AppSettings) {
        prefs.edit().putString("json", AppJson.encodeToString(AppSettings.serializer(), settings)).apply()
    }

    fun addSearchHistory(keyword: String) = update { s ->
        s.copy(searchHistory = (listOf(keyword) + s.searchHistory.filter { it != keyword }).take(15))
    }
}
