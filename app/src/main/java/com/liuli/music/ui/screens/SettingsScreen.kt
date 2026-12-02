package com.liuli.music.ui.screens

import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayCircleFilled
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.liuli.music.AppGraph
import com.liuli.music.BuildConfig
import com.liuli.music.data.BaseStyle
import com.liuli.music.data.CacheSizes
import com.liuli.music.data.Quality
import com.liuli.music.data.Source
import com.liuli.music.data.ThemeMode
import com.liuli.music.data.formatSize
import com.liuli.music.player.DesktopLyrics
import com.liuli.music.player.EqPresets
import com.liuli.music.player.PlaybackService
import com.liuli.music.ui.LocalBottomPad
import com.liuli.music.ui.LocalUi
import com.liuli.music.ui.LockScreenActivity
import com.liuli.music.ui.SheetReq
import com.liuli.music.ui.components.AccentSwitch
import com.liuli.music.ui.components.Chip
import com.liuli.music.ui.components.GlassBox
import com.liuli.music.ui.components.SourceBadge
import com.liuli.music.ui.components.SwitchRow
import com.liuli.music.ui.components.WrapRow
import com.liuli.music.ui.components.accentSlider
import com.liuli.music.ui.components.bounceClick
import com.liuli.music.ui.theme.Accents
import com.liuli.music.ui.theme.LocalGlass
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen() {
    val g = LocalGlass.current
    val ui = LocalUi.current
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val s by AppGraph.settings.state.collectAsState()
    val lib by AppGraph.library.data.collectAsState()
    val scope = rememberCoroutineScope()
    var sizes by remember { mutableStateOf(CacheSizes()) }
    var refreshTick by remember { mutableIntStateOf(0) }
    var overlayGranted by remember(ctx) { mutableStateOf(Settings.canDrawOverlays(ctx)) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        overlayGranted = Settings.canDrawOverlays(ctx)
    }
    var batteryIgnored by remember { mutableStateOf(PlaybackService.isIgnoringBatteryOptimizations(ctx)) }
    LaunchedEffect(refreshTick) {
        sizes = AppGraph.cache.sizes()
        batteryIgnored = PlaybackService.isIgnoringBatteryOptimizations(ctx)
    }

    Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars)) {
        Row(Modifier.padding(horizontal = 4.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { ui.nav.popBackStack() }) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "返回", tint = g.text) }
            Text("设置", color = g.text, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        }
        LazyColumn(contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = LocalBottomPad.current + 24.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item(key = "look") {
                Group(
                    Icons.Rounded.Palette,
                    "外观与主题",
                    summary = if (s.uiCustomized) "自定义" else s.uiPreset.label,
                    initiallyOpen = true,
                ) {
                    NavRow("一键快捷切换主题", if (s.uiCustomized) "自定义 · ${s.uiPreset.label}" else s.uiPreset.label) { ui.open(SheetReq.UiSwitcher) }
                    NavRow("图标 / 双图背景 / 软件图标", "功能 ${s.ui.iconPack.label} · 桌面 ${s.appIcon.label}") { ui.open(SheetReq.VisualSwitcher) }
                    NavRow("播放器样式", s.playerStyle.label) { ui.open(SheetReq.PlayerStyle) }
                    NavRow("更多外观自定义", "主题色 / 导航 / 布局") { ui.navigate("appearance") }
                }
            }
            item(key = "play") {
                var morePlayOpen by rememberSaveable { mutableStateOf(false) }
                Group(
                    Icons.Rounded.PlayCircleFilled,
                    "播放",
                    summary = s.playQuality.label,
                    initiallyOpen = true,
                ) {
                    NavRow("在线播放音质", s.playQuality.label + " · " + s.playQuality.desc) { ui.open(SheetReq.Quality) }
                    NavRow("均衡器", if (s.eqEnabled) EqPresets.byId(s.eqPreset)?.name ?: "自定义" else "关闭") { ui.open(SheetReq.Equalizer) }
                    Row(
                        Modifier.fillMaxWidth().bounceClick { morePlayOpen = !morePlayOpen }.padding(horizontal = 20.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("更多播放与防杀保活", color = g.textSub, fontSize = 13.5.sp, modifier = Modifier.weight(1f))
                        Text(if (morePlayOpen) "收起" else "后台防杀 · 淡入淡出 · 容错", color = g.textHint, fontSize = 11.5.sp)
                        Spacer(Modifier.width(4.dp))
                        Icon(
                            Icons.Rounded.ExpandMore,
                            null,
                            tint = g.textHint,
                            modifier = Modifier.size(18.dp).graphicsLayer { rotationZ = if (morePlayOpen) 180f else 0f },
                        )
                    }
                    AnimatedVisibility(morePlayOpen, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
                        Column {
                            SwitchRow(
                                "后台播放防系统杀保护",
                                "播放时持有唤醒锁与网络锁，划掉卡片保持后台不断播",
                                s.keepAliveEnabled,
                            ) { v ->
                                AppGraph.settings.update { it.copy(keepAliveEnabled = v) }
                                ui.toast(if (v) "已开启后台防杀保护" else "已关闭后台防杀保护")
                            }
                            NavRow(
                                "电池优化白名单",
                                if (batteryIgnored) "已豁免 · 防杀生效" else "未豁免 · 点此一键开启",
                            ) {
                                PlaybackService.requestIgnoreBatteryOptimizations(ctx)
                                refreshTick++
                            }
                            NavRow("系统后台权限设置", "自启动 / 允许后台高耗电") {
                                PlaybackService.openAppSettings(ctx)
                            }
                            SwitchRow("淡入淡出", "播放 / 暂停时音量平滑过渡", s.fadeInOut) { v -> AppGraph.settings.update { it.copy(fadeInOut = v) } }
                            SwitchRow("拔出耳机自动暂停", null, s.pauseOnUnplug) { v ->
                                AppGraph.settings.update { it.copy(pauseOnUnplug = v) }
                                AppGraph.player.applyUnplug()
                            }
                            SwitchRow("播放失败自动下一首", "遇到无版权 / 地址失效的歌自动跳过", s.autoNextOnError) { v -> AppGraph.settings.update { it.copy(autoNextOnError = v) } }
                            Hint("国产系统建议同时打开「电池优化白名单」并在系统设置允许后台自启动与高耗电，防止息屏久播被系统清理。")
                        }
                    }
                }
            }
            item(key = "account") {
                val acc = AppGraph.accounts.state.collectAsState().value
                val logged = acc.loggedPlatforms()
                val total = acc.accountCount()
                Group(
                    Icons.Rounded.Person,
                    "账号与登录",
                    summary = if (total > 0) "已登录 $logged 个平台" else "未登录",
                    initiallyOpen = false,
                ) {
                    NavRow(
                        "平台账号",
                        if (total > 0) "已登录 $logged 个平台 · $total 个 Cookie 账号" else "未登录 · 粘贴 Cookie 听 VIP",
                    ) {
                        ui.open(SheetReq.Accounts)
                    }
                    Hint("每个平台可保存多个 Cookie 账号，点平台展开账号池；一键测试可用性，切换当前生效账号。Cookie 只存在本机。")
                }
            }
            item(key = "search_sources") {
                val acc = AppGraph.accounts.state.collectAsState().value
                val loggedSet = remember(acc) { acc.loggedSources().toSet() }
                val allSearchable = remember(loggedSet) {
                    val base = Source.entries.filter { it.searchable }
                    base.filter { it in loggedSet } + base.filter { it !in loggedSet }
                }
                val disabledSet = s.disabledSources.toSet()
                val enabledCount = allSearchable.count { it.name !in disabledSet }
                val extraSet = remember { setOf(Source.BILIBILI, Source.MIGU, Source.FIVESING, Source.QIANQIAN) }
                Group(
                    Icons.Rounded.Search,
                    "搜索源服务",
                    summary = "$enabledCount/${allSearchable.size} 已启用",
                    initiallyOpen = false,
                ) {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            "已启用 $enabledCount / ${allSearchable.size} 个搜索源",
                            color = g.textSub,
                            fontSize = 13.sp,
                            modifier = Modifier.weight(1f),
                        )
                        if (disabledSet.isNotEmpty()) {
                            Chip("全部启用", false) {
                                AppGraph.settings.update { it.copy(disabledSources = emptyList()) }
                                ui.toast("已启用全部 ${allSearchable.size} 个搜索源")
                            }
                        }
                    }
                    SwitchRow(
                        "自动过滤不可用的音源",
                        "某平台连续多首放不出来时，24 小时内聚合搜索自动跳过；确认放不了的歌不再出现在搜索结果里",
                        s.autoFilterSources,
                    ) { v -> AppGraph.settings.update { it.copy(autoFilterSources = v) } }
                    if (s.blockedSources.values.any { it > System.currentTimeMillis() }) {
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("有平台被暂时跳过", color = g.textSub, fontSize = 13.sp, modifier = Modifier.weight(1f))
                            Chip("立即恢复", false) {
                                AppGraph.sources.resetSourceHealth()
                                ui.toast("已恢复所有搜索源")
                            }
                        }
                    }
                    allSearchable.forEach { src ->
                        val enabled = src.name !in disabledSet
                        val isLogged = src in loggedSet
                        val statusText = when {
                            !enabled -> "已暂停 · 搜索、推荐与自动换源将跳过"
                            s.isSourceAutoBlocked(src) -> "暂不可用 · 连续放不出来，聚合搜索暂时跳过"
                            isLogged -> "已启用 · 已登录优先展示"
                            src in extraSet -> "已启用 · go-music-dl 扩展源"
                            else -> "已启用"
                        }
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    SourceBadge(src)
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        src.label,
                                        color = if (enabled) g.text else g.textHint,
                                        fontSize = 15.sp,
                                        fontWeight = if (enabled) FontWeight.Medium else FontWeight.Normal,
                                    )
                                }
                                Spacer(Modifier.height(2.dp))
                                Text(statusText, color = g.textHint, fontSize = 12.sp)
                            }
                            AccentSwitch(enabled) { wantEnable ->
                                if (!wantEnable && enabledCount <= 1) {
                                    ui.toast("至少保留 1 个已启用的搜索源")
                                    return@AccentSwitch
                                }
                                AppGraph.settings.update { cur ->
                                    val next = if (wantEnable) {
                                        cur.disabledSources.filter { it != src.name }
                                    } else {
                                        (cur.disabledSources + src.name).distinct()
                                    }
                                    val nextSearchSource = if (!wantEnable && cur.searchSource == src.name) "ALL" else cur.searchSource
                                    cur.copy(disabledSources = next, searchSource = nextSearchSource)
                                }
                                ui.toast(if (wantEnable) "已启用 ${src.label}" else "已暂停 ${src.label}")
                            }
                        }
                    }
                    Hint("可按需单独暂停或启用任意平台服务；暂停暂不使用的源可让聚合搜索更快更清爽。")
                }
            }
            item(key = "download") {
                Group(Icons.Rounded.Download, "下载", summary = s.downloadQuality.label, initiallyOpen = false) {
                    Text("默认下载音质", color = g.text, fontSize = 15.sp, modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp))
                    WrapRow(Modifier.padding(horizontal = 20.dp)) {
                        Quality.entries.forEach { q -> Chip(q.label, q == s.downloadQuality) { AppGraph.settings.update { it.copy(downloadQuality = q) } } }
                    }
                    SwitchRow("每次下载询问音质", null, s.askQualityOnDownload) { v -> AppGraph.settings.update { it.copy(askQualityOnDownload = v) } }
                    SwitchRow("同时保存歌词", "离线播放也有歌词", s.downloadLyric) { v -> AppGraph.settings.update { it.copy(downloadLyric = v) } }
                    Hint("保存位置：手机存储 / Music / 琉璃音乐（Android 10 以下为 App 专属音乐目录）。无损保存为 .flac，320k / 128k 保存为 .mp3，部分 QQ 音源为 .m4a。")
                }
            }
            item(key = "lyric") {
                Group(
                    Icons.Rounded.Subtitles,
                    "歌词与锁屏",
                    summary = when {
                        s.lockScreenLyrics && s.desktopLyrics -> "锁屏 + 桌面歌词已开"
                        s.lockScreenLyrics -> "锁屏歌词已开"
                        s.desktopLyrics -> "桌面歌词已开"
                        else -> "已关闭"
                    },
                    initiallyOpen = false,
                ) {
                    SwitchRow(
                        "主题风格锁屏歌词",
                        "需要悬浮窗权限 · " + if (overlayGranted) "已授权" else "未授权",
                        s.lockScreenLyrics,
                    ) { v ->
                        AppGraph.settings.update { it.copy(lockScreenLyrics = v) }
                        overlayGranted = Settings.canDrawOverlays(ctx)
                        if (v && !overlayGranted) {
                            ui.toast("请授予悬浮窗权限，以便在锁屏时显示歌词")
                            runCatching { ctx.startActivity(DesktopLyrics.permissionIntent(ctx)) }
                                .onFailure { ui.toast("无法打开悬浮窗授权页面") }
                        } else {
                            ui.toast(if (v) "已开启主题锁屏歌词" else "已关闭主题锁屏歌词")
                        }
                    }
                    if (s.lockScreenLyrics) {
                        val cloud = s.ui.baseStyle == BaseStyle.CLOUD
                        val sakura = s.ui.baseStyle == BaseStyle.MINIMAL_PINK
                        if (!cloud && !sakura) {
                            Text("锁屏版式（默认 4 套轮换）", color = g.text, fontSize = 14.5.sp, modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp))
                            WrapRow(Modifier.padding(horizontal = 20.dp)) {
                                Chip("自动轮换", s.lockScreenStyle !in 0..3) {
                                    AppGraph.settings.update { it.copy(lockScreenStyle = -1) }
                                }
                                LockScreenActivity.STYLE_NAMES.forEachIndexed { idx, label ->
                                    Chip(label, s.lockScreenStyle == idx) {
                                        AppGraph.settings.update { it.copy(lockScreenStyle = idx) }
                                    }
                                }
                            }
                        }
                        NavRow("预览当前锁屏歌词", when {
                            sakura -> "封面取色与大字歌词"
                            cloud -> "模糊封面与简洁歌词"
                            else -> "立即查看 4 套轮换效果"
                        }) {
                            LockScreenActivity.launchPreview(ctx)
                        }
                    }
                    NavRow("桌面歌词 / 歌词锁定", (if (s.desktopLyrics) "已开启" else "关闭") + if (s.desktopLyricsLocked) " · 已锁定" else "") { ui.open(SheetReq.Lyrics) }
                    SwitchRow("显示翻译", null, s.showTranslation) { v -> AppGraph.settings.update { it.copy(showTranslation = v) } }
                }
            }
            item(key = "cache") {
                Group(Icons.Rounded.Storage, "缓存", summary = formatSize(sizes.total), initiallyOpen = false) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        CacheStat("歌曲", sizes.audio)
                        CacheStat("封面", sizes.image)
                        CacheStat("首页数据", sizes.data)
                        CacheStat("合计", sizes.total)
                    }
                    Text("缓存上限（超出后自动清理最久没听的）", color = g.text, fontSize = 15.sp, modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp))
                    WrapRow(Modifier.padding(horizontal = 20.dp)) {
                        listOf(256, 512, 1024, 2048, 4096).forEach { mb ->
                            Chip(if (mb >= 1024) "${mb / 1024} GB" else "$mb MB", mb == s.cacheLimitMb) {
                                AppGraph.settings.update { it.copy(cacheLimitMb = mb) }
                                AppGraph.cache.applyLimit(mb)
                                refreshTick++
                            }
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    WrapRow(Modifier.padding(horizontal = 20.dp)) {
                        val keep = AppGraph.player.current.value?.let { "${it.key}|${s.playQuality.name}" }
                        Chip("清理歌曲缓存", false) {
                            scope.launch { AppGraph.cache.clear(audio = true, images = false, data = false, keepKey = keep); refreshTick++; ui.toast("歌曲缓存已清理") }
                        }
                        Chip("清理封面缓存", false) {
                            scope.launch { AppGraph.cache.clear(audio = false, images = true, data = false); refreshTick++; ui.toast("封面缓存已清理") }
                        }
                        Chip("全部清理", false) {
                            scope.launch { AppGraph.cache.clear(audio = true, images = true, data = true, keepKey = keep); refreshTick++; ui.toast("缓存已全部清理，首页会重新加载") }
                        }
                    }
                    Hint("已下载的歌曲和收藏夹不属于缓存，不会被清理。")
                }
            }
            item(key = "tools") {
                // 实用工具箱：默认收起，点开才展开
                Group(Icons.Rounded.Build, "实用工具箱", summary = "定时 · 倍速 · 统计", initiallyOpen = false) {
                    NavRow("定时关闭", AppGraph.player.sleepLeft.value?.let { "剩余 ${it / 60000} 分钟" } ?: "未开启") { ui.open(SheetReq.Sleep) }
                    NavRow("播放速度", "%.2fx".format(AppGraph.player.speed.value)) { ui.open(SheetReq.Speed) }
                    SwitchRow("记住播放速度", null, s.rememberSpeed) { v -> AppGraph.settings.update { it.copy(rememberSpeed = v) } }
                    SwitchRow("省流模式", "移动数据下自动使用标准音质", s.lowDataMode) { v -> AppGraph.settings.update { it.copy(lowDataMode = v) } }
                    Column(Modifier.padding(horizontal = 20.dp, vertical = 6.dp)) {
                        Text("自动跳过片头：${if (s.skipIntroSec == 0) "关闭" else "${s.skipIntroSec} 秒"}", color = g.text, fontSize = 15.sp)
                        Slider(
                            value = s.skipIntroSec.toFloat(),
                            onValueChange = { v -> AppGraph.settings.update { it.copy(skipIntroSec = v.roundToInt()) } },
                            valueRange = 0f..30f, colors = accentSlider(),
                        )
                    }
                    NavRow("听歌统计", "累计 %.1f 小时 · 最近播放 %d 首".format(lib.listenMs / 3_600_000f, lib.recent.size)) { }
                    NavRow("清空搜索历史", "${s.searchHistory.size} 条") {
                        AppGraph.settings.update { it.copy(searchHistory = emptyList()) }
                        ui.toast("已清空")
                    }
                    NavRow("重新生成每日推荐", lib.playlists.sumOf { it.songs.size }.let { "参考收藏里的 $it 首歌" }) {
                        scope.launch { AppGraph.home.refreshDaily() }
                        ui.toast("正在后台重新挑选…")
                    }
                }
            }
            item(key = "about") {
                Group(Icons.Rounded.Info, "关于", summary = "v${BuildConfig.VERSION_NAME}", initiallyOpen = false) {
                    NavRow("版本", "v${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})") {
                        ui.toast("当前版本：v${BuildConfig.VERSION_NAME}（第 ${BuildConfig.VERSION_CODE - 1} 次更新）")
                    }
                    Hint("最新更新（v1.1.9）：新增「Apple Music 风格」主题与「大封面」播放器样式；网易云风格点击反馈优化；播放全部显示加载状态；搜索自动过滤不可用的音源。")
                    Hint(
                        "琉璃音乐只是一个聚合播放器，本身不存储任何音乐。搜索、歌词、封面和播放地址均来自各平台对外公开的网页 / 客户端接口。" +
                            "在「账号与登录」里粘贴你自己的平台登录 Cookie 后，可用你本人的会员账号收听 VIP 歌曲。" +
                            "歌曲版权归原平台及权利人所有，请支持正版，下载内容仅供个人学习交流。",
                    )
                }
            }
        }
    }
}

@Composable
private fun Group(
    icon: ImageVector,
    title: String,
    summary: String? = null,
    initiallyOpen: Boolean = false,
    content: @Composable () -> Unit,
) {
    val g = LocalGlass.current
    var open by rememberSaveable(title) { mutableStateOf(initiallyOpen) }
    val rot by animateFloatAsState(if (open) 180f else 0f, label = "chev")
    GlassBox(Modifier.fillMaxWidth()) {
        Column {
            Row(
                Modifier.fillMaxWidth().bounceClick { open = !open }.padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(icon, null, tint = g.accent, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(12.dp))
                Text(title, color = g.text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                if (!open && !summary.isNullOrBlank()) {
                    Text(summary, color = g.textHint, fontSize = 12.sp)
                    Spacer(Modifier.width(6.dp))
                }
                Icon(Icons.Rounded.ExpandMore, null, tint = g.textHint, modifier = Modifier.graphicsLayer { rotationZ = rot })
            }
            AnimatedVisibility(open, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
                Column(Modifier.padding(bottom = 10.dp)) { content() }
            }
        }
    }
}

@Composable
private fun NavRow(title: String, value: String, onClick: () -> Unit) {
    val g = LocalGlass.current
    Row(Modifier.fillMaxWidth().bounceClick(onClick = onClick).padding(horizontal = 20.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, color = g.text, fontSize = 15.sp, modifier = Modifier.weight(1f))
        Text(value, color = g.textHint, fontSize = 12.sp)
        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = g.textHint)
    }
}

@Composable
private fun CacheStat(label: String, bytes: Long) {
    val g = LocalGlass.current
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(formatSize(bytes), color = g.text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        Text(label, color = g.textHint, fontSize = 11.sp)
    }
}

@Composable
private fun Hint(text: String) {
    Text(text, color = LocalGlass.current.textHint, fontSize = 11.5.sp, lineHeight = 17.sp, modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp))
}
