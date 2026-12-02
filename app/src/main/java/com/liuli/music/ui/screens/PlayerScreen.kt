package com.liuli.music.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.SystemClock
import android.provider.MediaStore
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Size as CoilSize
import com.liuli.music.AppGraph
import com.liuli.music.R
import com.liuli.music.data.BaseStyle
import com.liuli.music.data.Catalog
import com.liuli.music.data.DefaultPlayerShortcuts
import com.liuli.music.data.LyricState
import com.liuli.music.data.PlayerShortcut
import com.liuli.music.data.PlayerStyle
import com.liuli.music.data.Quality
import com.liuli.music.data.Song
import com.liuli.music.data.formatDuration
import com.liuli.music.data.originalCoverUrl
import com.liuli.music.player.AudioLevels
import com.liuli.music.player.EqPresets
import com.liuli.music.ui.LocalUi
import com.liuli.music.ui.SheetReq
import com.liuli.music.ui.components.ArtworkBackdrop
import com.liuli.music.ui.components.Backdrop
import com.liuli.music.ui.components.OriginBadge
import com.liuli.music.ui.components.SmallTag
import com.liuli.music.ui.components.SongCover
import com.liuli.music.ui.components.SourceBadge
import com.liuli.music.ui.components.ThemedToastOverlay
import com.liuli.music.ui.components.bounceClick
import com.liuli.music.ui.components.repeatIcon
import com.liuli.music.ui.rememberPlayerPosition
import com.liuli.music.ui.theme.LocalGlass
import com.liuli.music.ui.theme.LocalLayout
import com.liuli.music.ui.theme.onArtwork
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.Request

@Composable
fun PlayerScreen(onClose: () -> Unit) {
    val palette = LocalGlass.current
    val g = remember(palette) { palette.onArtwork() }
    val L = LocalLayout.current
    val ui = LocalUi.current
    val ctx = LocalContext.current
    val songState by AppGraph.player.current.collectAsState()
    val song = songState
    if (song == null) {
        LaunchedEffect(Unit) { onClose() }
        return
    }
    val playing by AppGraph.player.isPlaying.collectAsState()
    val buffering by AppGraph.player.buffering.collectAsState()
    val duration by AppGraph.player.duration.collectAsState()
    val repeat by AppGraph.player.repeat.collectAsState()
    val liked by AppGraph.library.likedKeys.collectAsState()
    val downloaded by AppGraph.library.downloadedKeys.collectAsState()
    val settings by AppGraph.settings.state.collectAsState()
    val lyricState by AppGraph.lyrics.state.collectAsState()
    val position = rememberPlayerPosition(200)
    val qualityMap by AppGraph.sources.resolvedQuality.collectAsState()
    var showLyrics by rememberSaveable { mutableStateOf(false) }
    var toolsOpen by rememberSaveable { mutableStateOf(false) }
    var editingTools by rememberSaveable { mutableStateOf(false) }
    var showCoverDialog by rememberSaveable { mutableStateOf(false) }
    val speed by AppGraph.player.speed.collectAsState()
    val sleep by AppGraph.player.sleepLeft.collectAsState()
    val style = settings.playerStyle
    val sakura = L.baseStyle == BaseStyle.MINIMAL_PINK
    var coverOverride by rememberSaveable(song.key, style) { mutableStateOf(false) }
    val lyricsMode = !coverOverride && (style == PlayerStyle.LYRIC || showLyrics)
    fun toCover() { coverOverride = true; showLyrics = false }
    fun toLyrics() { coverOverride = false; showLyrics = true }
    LaunchedEffect(song.key, style) { coverOverride = false; showLyrics = false }
    LaunchedEffect(toolsOpen) { if (!toolsOpen) editingTools = false }
    val downloadedQuality = AppGraph.library.download(song.key)?.quality
    val targetQuality = remember(settings.playQuality, settings.lowDataMode) { AppGraph.player.quality() }
    val currentQuality: Quality = qualityMap[song.key] ?: downloadedQuality ?: targetQuality
    val isLiked = song.key in liked
    val isDownloaded = song.key in downloaded
    val pinnedShortcuts = remember(settings.playerShortcuts) { settings.playerShortcuts.distinct().take(4) }

    fun shareSong() {
        val send = Intent(Intent.ACTION_SEND).setType("text/plain")
            .putExtra(Intent.EXTRA_TEXT, "分享歌曲：${song.title} - ${song.artist}（来自琉璃音乐 · ${song.source.label}）")
        ctx.startActivity(Intent.createChooser(send, "分享到").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    fun togglePin(shortcut: PlayerShortcut) {
        val cur = settings.playerShortcuts.distinct().take(4)
        if (shortcut in cur) {
            AppGraph.settings.update { it.copy(playerShortcuts = cur - shortcut) }
        } else if (cur.size >= 4) {
            ui.toast("快捷栏最多固定 4 项，请先点一项取消")
        } else {
            AppGraph.settings.update { it.copy(playerShortcuts = cur + shortcut) }
        }
    }

    fun specOf(shortcut: PlayerShortcut): PlayerToolSpec = when (shortcut) {
        PlayerShortcut.LIKE -> PlayerToolSpec(
            shortcut = shortcut,
            icon = if (isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
            shortLabel = if (isLiked) "已喜欢" else "喜欢",
            panelLabel = "喜欢",
            value = if (isLiked) "已收藏" else "点击收藏",
            active = isLiked,
            isLike = true,
            action = { AppGraph.library.toggleLike(song) },
        )
        PlayerShortcut.DOWNLOAD -> PlayerToolSpec(
            shortcut = shortcut,
            icon = if (isDownloaded) Icons.Rounded.DownloadDone else Icons.Rounded.Download,
            shortLabel = if (isDownloaded) "已下载" else "下载",
            panelLabel = "本地下载",
            value = if (isDownloaded) "已下载" else settings.downloadQuality.label,
            active = isDownloaded,
            action = { if (!isDownloaded) ui.download(listOf(song)) else ui.toast("已下载到本地") },
        )
        PlayerShortcut.COLLECT -> PlayerToolSpec(
            shortcut = shortcut,
            icon = Icons.AutoMirrored.Rounded.PlaylistAdd,
            shortLabel = "收藏",
            panelLabel = "收藏歌单",
            value = "加入歌单",
            action = { ui.open(SheetReq.AddToPlaylist(listOf(song))) },
        )
        PlayerShortcut.LYRICS_TOGGLE -> PlayerToolSpec(
            shortcut = shortcut,
            icon = Icons.Rounded.Subtitles,
            shortLabel = if (lyricsMode) "封面" else "歌词",
            panelLabel = "歌词/封面",
            value = if (lyricsMode) "切回封面" else "查看歌词",
            active = lyricsMode,
            action = { if (lyricsMode) toCover() else toLyrics() },
        )
        PlayerShortcut.SPEED -> {
            val spText = "%.2f".format(speed).trimEnd('0').trimEnd('.') + "x"
            PlayerToolSpec(
                shortcut = shortcut,
                icon = Icons.Rounded.Speed,
                shortLabel = if (speed != 1f) spText else "倍速",
                panelLabel = "倍速",
                value = spText,
                active = speed != 1f,
                action = { ui.open(SheetReq.Speed) },
            )
        }
        PlayerShortcut.VOLUME -> PlayerToolSpec(
            shortcut = shortcut,
            icon = Icons.AutoMirrored.Rounded.VolumeUp,
            shortLabel = "音量",
            panelLabel = "音量",
            value = "系统媒体",
            action = { ui.open(SheetReq.Volume) },
        )
        PlayerShortcut.SLEEP -> {
            val slText = sleep?.let { "%d:%02d".format(it / 60000, it / 1000 % 60) }
            PlayerToolSpec(
                shortcut = shortcut,
                icon = Icons.Rounded.Timer,
                shortLabel = slText ?: "定时",
                panelLabel = "定时关闭",
                value = slText ?: "未开启",
                active = sleep != null,
                action = { ui.open(SheetReq.Sleep) },
            )
        }
        PlayerShortcut.EQUALIZER -> PlayerToolSpec(
            shortcut = shortcut,
            icon = Icons.Rounded.Equalizer,
            shortLabel = "均衡器",
            panelLabel = "均衡器",
            value = if (settings.eqEnabled) EqPresets.byId(settings.eqPreset)?.name ?: "自定义" else "关闭",
            active = settings.eqEnabled,
            action = { ui.open(SheetReq.Equalizer) },
        )
        PlayerShortcut.DESKTOP_LYRICS -> PlayerToolSpec(
            shortcut = shortcut,
            icon = Icons.Rounded.Subtitles,
            shortLabel = "桌面歌词",
            panelLabel = "桌面歌词",
            value = if (settings.desktopLyrics) "已开启" else "关闭",
            active = settings.desktopLyrics,
            action = { ui.open(SheetReq.Lyrics) },
        )
        PlayerShortcut.LYRIC_LOCK -> PlayerToolSpec(
            shortcut = shortcut,
            icon = if (settings.desktopLyricsLocked) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
            shortLabel = if (settings.desktopLyricsLocked) "已锁定" else "歌词锁",
            panelLabel = "歌词锁定",
            value = if (settings.desktopLyricsLocked) "已锁定" else "未锁定",
            active = settings.desktopLyricsLocked,
            action = {
                AppGraph.settings.update { it.copy(desktopLyricsLocked = !it.desktopLyricsLocked) }
                ui.toast(if (!settings.desktopLyricsLocked) "桌面歌词已锁定（点击穿透）" else "桌面歌词已解锁，可拖动位置")
            },
        )
        PlayerShortcut.QUALITY -> PlayerToolSpec(
            shortcut = shortcut,
            icon = Icons.Rounded.HighQuality,
            shortLabel = "音质",
            panelLabel = "播放音质",
            value = currentQuality.label,
            action = { ui.open(SheetReq.Quality) },
        )
        PlayerShortcut.STYLE -> PlayerToolSpec(
            shortcut = shortcut,
            icon = Icons.Rounded.GraphicEq,
            shortLabel = "样式",
            panelLabel = "播放器样式",
            value = settings.playerStyle.label,
            action = { ui.open(SheetReq.PlayerStyle) },
        )
        PlayerShortcut.COVER_HD -> PlayerToolSpec(
            shortcut = shortcut,
            icon = Icons.Rounded.Image,
            shortLabel = "封面原图",
            panelLabel = "封面原图",
            value = "查看/保存",
            action = { showCoverDialog = true },
        )
        PlayerShortcut.SHARE -> PlayerToolSpec(
            shortcut = shortcut,
            icon = Icons.Rounded.Share,
            shortLabel = "分享",
            panelLabel = "分享",
            value = "发给朋友",
            action = { shareSong() },
        )
    }

    if (sakura) {
        CompositionLocalProvider(LocalGlass provides g) {
            SakuraNowPlaying(
                song = song,
                playing = playing,
                buffering = buffering,
                duration = duration,
                position = position,
                quality = currentQuality,
                liked = isLiked,
                lyricsMode = lyricsMode,
                toolsOpen = toolsOpen,
                onClose = onClose,
                onToggleLyrics = { if (lyricsMode) toCover() else toLyrics() },
                onToolsChange = { toolsOpen = it },
                artwork = {
                    when (style) {
                        PlayerStyle.ARTWORK -> SakuraArtworkCover(song, playing)
                        PlayerStyle.VINYL -> VinylView(song, playing, Modifier.fillMaxSize())
                        PlayerStyle.CARD, PlayerStyle.LYRIC -> CardView(song, playing)
                        PlayerStyle.PULSE -> PulseView(song, playing)
                        PlayerStyle.CASSETTE -> CassetteView(song, playing)
                        PlayerStyle.CD_CASE -> CdCaseView(song, playing)
                        PlayerStyle.WAVEFORM -> WaveformView(song, playing)
                        PlayerStyle.POSTER -> PosterView(song, playing)
                    }
                },
                lyrics = { SakuraLyrics(lyricState, position, settings.showTranslation) { AppGraph.player.seekTo(it) } },
                tools = {
                    if (pinnedShortcuts.isNotEmpty()) {
                        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
                            pinnedShortcuts.forEach { shortcut ->
                                val spec = specOf(shortcut)
                                QuickBarSlot(spec, editingTools, Modifier.weight(1f)) {
                                    if (editingTools) togglePin(shortcut) else spec.action()
                                }
                            }
                        }
                    }
                    ToolsPanel(
                        pinned = pinnedShortcuts, editing = editingTools,
                        onToggleEdit = { editingTools = !editingTools },
                        onReset = {
                            AppGraph.settings.update { it.copy(playerShortcuts = DefaultPlayerShortcuts) }
                            ui.toast("已恢复默认快捷栏")
                        },
                        onTogglePin = { togglePin(it) }, specOf = { specOf(it) },
                    )
                },
            )
            if (showCoverDialog) OriginalCoverDialog(song = song, onDismiss = { showCoverDialog = false })
        }
        return
    }

    CompositionLocalProvider(LocalGlass provides g) {
        Box(
            Modifier.fillMaxSize().pointerInput(Unit) {
                // 吃掉点击，避免点穿到下层页面
                detectTapGestures { }
            },
        ) {
            if (style == PlayerStyle.ARTWORK) ArtworkBackdrop(song)
            else Backdrop(song, dim = L.playerBackdropDim, artwork = true)
            Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars).windowInsetsPadding(WindowInsets.navigationBars)) {
                // 顶栏
                Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onClose) { Icon(Icons.Rounded.KeyboardArrowDown, "收起", tint = g.text, modifier = Modifier.size(30.dp)) }
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            song.title, color = g.text, fontSize = 17.sp, fontWeight = FontWeight.Bold, maxLines = 1,
                            modifier = Modifier.basicMarquee(),
                        )
                        Text(
                            song.artist, color = g.textSub, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.bounceClick(enabled = song.firstArtist.isNotBlank()) {
                                ui.navigate("search?q=" + Uri.encode(song.firstArtist))
                            },
                        )
                    }
                    IconButton(onClick = { shareSong() }) { Icon(Icons.Rounded.Share, "分享", tint = g.text) }
                }

                // 主体：封面样式 / 歌词；展开工具箱时自动收拢为精致小封面，避免遮挡顶栏与快捷栏
                BoxWithConstraints(Modifier.weight(1f).fillMaxWidth().clipToBounds(), contentAlignment = Alignment.Center) {
                    val availH = maxHeight
                    AnimatedContent(
                        targetState = Triple(lyricsMode, toolsOpen, style),
                        transitionSpec = { (fadeIn(tween(260)) + scaleIn(tween(260), 0.94f)) togetherWith (fadeOut(tween(180)) + scaleOut(tween(180), 0.96f)) },
                        label = "main",
                    ) { (lm, compact, st) ->
                        when {
                            lm -> LyricsPanel(
                                lyricState, position.value, L.playerLyricFontSp, settings.showTranslation,
                                onSeek = { ms -> AppGraph.player.seekTo(ms) },
                                onTap = { toCover() },
                                modifier = Modifier.fillMaxSize(),
                            )
                            compact -> {
                                Box(
                                    Modifier.fillMaxSize().clickable(interactionSource = null, indication = null) { toolsOpen = false },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    // 仅在修长屏幕顶部空间充足（>= 72dp）时展示迷你封面，避免 16:9 屏幕被裁切出细条
                                    if (availH >= 72.dp) {
                                        val d = (availH - 18.dp).coerceIn(54.dp, 128.dp)
                                        val shp = when (st) {
                                            PlayerStyle.VINYL, PlayerStyle.PULSE -> CircleShape
                                            else -> RoundedCornerShape(16.dp)
                                        }
                                        SongCover(song, d, shape = shp, px = 300)
                                    }
                                }
                            }
                            else -> Column(
                                Modifier.fillMaxSize().clickable(interactionSource = null, indication = null) { toLyrics() },
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                            ) {
                                when (st) {
                                    PlayerStyle.VINYL -> VinylView(song, playing, Modifier.weight(1f))
                                    PlayerStyle.CARD -> CardView(song, playing)
                                    PlayerStyle.PULSE -> PulseView(song, playing)
                                    PlayerStyle.CASSETTE -> CassetteView(song, playing)
                                    PlayerStyle.CD_CASE -> CdCaseView(song, playing)
                                    PlayerStyle.WAVEFORM -> WaveformView(song, playing)
                                    PlayerStyle.POSTER -> PosterView(song, playing)
                                    PlayerStyle.LYRIC -> CardView(song, playing)
                                    PlayerStyle.ARTWORK -> SakuraArtworkCover(song, playing, Modifier.weight(1f))
                                }
                                Spacer(Modifier.height(18.dp))
                                CurrentLine(lyricState, position.value) { toLyrics() }
                            }
                        }
                    }
                }

                // 快捷操作栏（每个按钮下方清晰标注名称，支持在工具栏自由编辑最多 4 个快捷方式）
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val slotCount = if (editingTools) 4 else pinnedShortcuts.size
                    for (i in 0 until slotCount) {
                        val sc = pinnedShortcuts.getOrNull(i)
                        if (sc != null) {
                            val spec = specOf(sc)
                            QuickBarSlot(
                                spec = spec,
                                editing = editingTools,
                                modifier = Modifier.weight(1f),
                                onClick = { if (editingTools) togglePin(sc) else spec.action() },
                            )
                        } else {
                            // 编辑模式下的空槽位提示
                            Column(
                                Modifier.weight(1f).padding(vertical = 4.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Box(
                                    Modifier.size(36.dp).clip(CircleShape)
                                        .background(g.glassStrong.copy(alpha = 0.25f))
                                        .border(1.dp, g.border.copy(alpha = 0.55f), CircleShape),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(Icons.Rounded.Add, "空位", tint = g.textHint, modifier = Modifier.size(16.dp))
                                }
                                Spacer(Modifier.height(3.dp))
                                Text("空位", color = g.textHint, fontSize = 10.5.sp, maxLines = 1)
                            }
                        }
                    }
                    IconButton(onClick = { toolsOpen = !toolsOpen }, modifier = Modifier.weight(1f)) {
                        Icon(
                            if (toolsOpen) Icons.Rounded.Close else Icons.Rounded.MoreHoriz,
                            if (toolsOpen) "收起工具箱" else "更多",
                            tint = if (toolsOpen) g.accent else Color.White,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                }

                AnimatedVisibility(
                    toolsOpen,
                    enter = expandVertically(spring(dampingRatio = 0.8f, stiffness = 400f)) + fadeIn(),
                    exit = shrinkVertically(tween(220)) + fadeOut(tween(180)),
                ) {
                    ToolsPanel(
                        pinned = pinnedShortcuts,
                        editing = editingTools,
                        onToggleEdit = { editingTools = !editingTools },
                        onReset = {
                            AppGraph.settings.update { it.copy(playerShortcuts = DefaultPlayerShortcuts) }
                            ui.toast("已恢复默认快捷栏")
                        },
                        onTogglePin = { togglePin(it) },
                        specOf = { specOf(it) },
                    )
                }

                PlayerTimeline(duration, position, if (settings.uiCustomized) L.seekBarHeightDp.dp else 2.dp)

                // 播放控制
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = { AppGraph.player.cycleRepeat() }) { Icon(repeatIcon(repeat), repeat.label, tint = g.text) }
                    IconButton(onClick = { AppGraph.player.prev() }, modifier = Modifier.size(52.dp)) {
                        Icon(Icons.Rounded.SkipPrevious, "上一首", tint = g.text, modifier = Modifier.size(36.dp))
                    }
                    PlayButton(playing, buffering) { AppGraph.player.toggle() }
                    IconButton(onClick = { AppGraph.player.next() }, modifier = Modifier.size(52.dp)) {
                        Icon(Icons.Rounded.SkipNext, "下一首", tint = g.text, modifier = Modifier.size(36.dp))
                    }
                    IconButton(onClick = { ui.open(SheetReq.Queue) }) { Icon(Icons.AutoMirrored.Rounded.QueueMusic, "播放队列", tint = g.text) }
                }

                // 播放器下方：每首歌的目前音质（已解析用实际音质，未解析显示目标音质）
                if (L.showPlayerQuality) {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 2.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val source = when {
                            qualityMap.containsKey(song.key) -> "实际"
                            downloadedQuality != null -> "本地"
                            else -> "目标"
                        }
                        OriginBadge(song.origin)
                        SourceBadge(song.source)
                        SmallTag("${source}音质 · ${currentQuality.label}", g.textSub)
                        Text(currentQuality.desc, color = g.textSub, fontSize = 10.sp, modifier = Modifier.padding(start = 6.dp))
                    }
                }
                Spacer(Modifier.height(8.dp))
            }

            if (showCoverDialog) {
                OriginalCoverDialog(song = song, onDismiss = { showCoverDialog = false })
            }
        }
    }
}

private data class PlayerToolSpec(
    val shortcut: PlayerShortcut,
    val icon: ImageVector,
    val shortLabel: String,
    val panelLabel: String,
    val value: String,
    val active: Boolean = false,
    val isLike: Boolean = false,
    val action: () -> Unit,
)

@Composable
private fun QuickBarSlot(
    spec: PlayerToolSpec,
    editing: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val g = LocalGlass.current
    val scale = remember { Animatable(1f) }
    LaunchedEffect(spec.isLike, spec.active) {
        if (spec.isLike && spec.active) {
            scale.animateTo(1.32f, tween(120))
            scale.animateTo(1f, spring(dampingRatio = 0.35f, stiffness = 500f))
        }
    }
    Column(
        modifier
            .clip(RoundedCornerShape(14.dp))
            .then(
                if (editing) Modifier.background(g.accent.copy(alpha = 0.14f)).border(0.8.dp, g.accent.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                else Modifier
            )
            .bounceClick(onClick = onClick)
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.size(36.dp), contentAlignment = Alignment.Center) {
            Icon(
                spec.icon,
                spec.shortLabel,
                tint = when {
                    spec.isLike && spec.active -> Color(0xFFEC4141)
                    spec.active -> g.accent
                    else -> g.text
                },
                modifier = Modifier.size(23.dp).graphicsLayer { scaleX = scale.value; scaleY = scale.value },
            )
            if (editing) {
                Box(
                    Modifier.align(Alignment.TopEnd).size(15.dp).clip(CircleShape).background(Color(0xFFE55365)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.Close, "移除", tint = Color.White, modifier = Modifier.size(10.dp))
                }
            }
        }
        Spacer(Modifier.height(3.dp))
        Text(
            spec.shortLabel,
            color = if (spec.active || editing) g.accent else g.textSub,
            fontSize = 10.5.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun PlayButton(playing: Boolean, buffering: Boolean, onClick: () -> Unit) {
    val d = LocalLayout.current.playerControlSizeDp.dp
    Box(
        Modifier.size(d).clip(CircleShape)
            .border(1.6.dp, Color.White.copy(alpha = 0.78f), CircleShape)
            .bounceClick(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        AnimatedContent(playing, transitionSpec = { scaleIn(tween(200)) + fadeIn() togetherWith scaleOut(tween(150)) + fadeOut() }, label = "pp") { p ->
            Icon(if (p) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, "播放/暂停", tint = Color.White, modifier = Modifier.size(d * 0.54f))
        }
        if (buffering) CircularProgressIndicator(Modifier.size(d), color = Color.White.copy(alpha = 0.7f), strokeWidth = 2.dp)
    }
}

@Composable
internal fun PlayerTimeline(duration: Long, position: State<Long>, trackHeight: Dp, quality: Quality? = null) {
    val g = LocalGlass.current
    var dragFraction by remember { mutableStateOf<Float?>(null) }
    val elapsed = position.value
    Column(Modifier.padding(horizontal = 24.dp)) {
        SeekBar(
            fraction = if (duration > 0) (elapsed.toFloat() / duration).coerceIn(0f, 1f) else 0f,
            baseHeight = trackHeight,
            dragIncrease = if (quality != null) 4.dp else 3.dp,
            onDrag = { dragFraction = it },
            onSeek = { fraction ->
                dragFraction = null
                if (duration > 0) AppGraph.player.seekTo((fraction * duration).toLong())
            },
        )
        val shown = dragFraction?.let { (it * duration).toLong() } ?: elapsed
        if (quality != null) {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(formatDuration(shown), color = g.textSub, fontSize = 11.sp)
                    Text(formatDuration(duration), color = g.textSub, fontSize = 11.sp)
                }
                SmallTag("音质 · ${quality.label}", Color.White.copy(alpha = 0.72f))
            }
        } else {
            Row(Modifier.fillMaxWidth()) {
                Text(formatDuration(shown), color = g.textSub, fontSize = 11.sp)
                Spacer(Modifier.weight(1f))
                Text(formatDuration(duration), color = g.textHint, fontSize = 11.sp)
            }
        }
    }
}

/** 自绘进度条：拖动时加粗、显示拖动时间，松手才跳转 */
@Composable
private fun SeekBar(fraction: Float, baseHeight: Dp, dragIncrease: Dp, onDrag: (Float?) -> Unit, onSeek: (Float) -> Unit) {
    var drag by remember { mutableStateOf<Float?>(null) }
    val seek by rememberUpdatedState(onSeek)
    val dragCb by rememberUpdatedState(onDrag)
    val shown = drag ?: fraction
    val h by animateDpAsState(if (drag != null) baseHeight + dragIncrease else baseHeight, label = "h")
    BoxWithConstraints(
        Modifier.fillMaxWidth().height(30.dp)
            .pointerInput(Unit) { detectTapGestures { o -> seek((o.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)) } }
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { o -> drag = (o.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f); dragCb(drag) },
                    onDragEnd = {
                        drag?.let { seek(it) }
                        drag = null
                    },
                    onDragCancel = { drag = null; dragCb(null) },
                ) { change, _ ->
                    val f = (change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                    drag = f
                    dragCb(f)
                }
            },
        contentAlignment = Alignment.CenterStart,
    ) {
        val w = maxWidth
        Box(Modifier.fillMaxWidth().height(h).clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = 0.27f)))
        Box(Modifier.width(w * shown).height(h).clip(RoundedCornerShape(50)).background(Color.White))
        val thumb: Dp = if (drag != null) 12.dp else 7.dp
        Box(
            Modifier.offset(x = w * shown - thumb / 2).size(thumb).shadow(4.dp, CircleShape).clip(CircleShape).background(Color.White),
        )
    }
}

// ---------------------------------------------------------------- 播放器样式

@Composable
private fun rememberSpin(playing: Boolean, periodMs: Int): Animatable<Float, *> {
    val rotation = remember { Animatable(0f) }
    LaunchedEffect(playing) {
        if (playing) while (isActive) rotation.animateTo(rotation.value + 360f, tween(periodMs, easing = LinearEasing))
    }
    return rotation
}

@Composable
private fun VinylView(song: Song, playing: Boolean, modifier: Modifier = Modifier) {
    val rotation = rememberSpin(playing, 25_000)
    val arm by animateFloatAsState(if (playing) 0f else -25f, tween(300), label = "vinyl_needle")
    BoxWithConstraints(modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        val tray = minOf(maxWidth * 0.82f, maxHeight / 1.16f, 330.dp)
        if (tray < 56.dp) return@BoxWithConstraints
        val lead = tray * 0.16f
        val disc = tray * 0.93f
        Box(Modifier.size(width = tray, height = tray + lead)) {
            Box(
                Modifier.align(Alignment.BottomCenter).size(tray).clip(CircleShape)
                    .background(Color(0x23FFFFFF)).border(0.7.dp, Color(0x42FFFFFF), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Box(Modifier.size(disc).graphicsLayer { rotationZ = rotation.value % 360f }, contentAlignment = Alignment.Center) {
                    Canvas(Modifier.fillMaxSize()) {
                        val radius = size.minDimension / 2
                        drawCircle(Brush.radialGradient(listOf(Color(0xFF29292D), Color(0xFF101015)), radius = radius))
                        for (i in 0..6) {
                            val line = radius * (0.71f + i * 0.039f)
                            drawCircle(Color(0x25FFFFFF), line, style = Stroke(0.55.dp.toPx()))
                        }
                        drawArc(
                            brush = Brush.sweepGradient(listOf(Color.Transparent, Color(0x19FFFFFF), Color.Transparent)),
                            startAngle = 0f, sweepAngle = 360f, useCenter = false, style = Stroke(radius * 0.22f),
                            topLeft = Offset(radius * 0.15f, radius * 0.15f),
                            size = androidx.compose.ui.geometry.Size(radius * 1.7f, radius * 1.7f),
                        )
                    }
                    androidx.compose.animation.Crossfade(targetState = song, animationSpec = tween(240), label = "vinyl_cover") { item ->
                        SongCover(item, disc * 0.64f, shape = CircleShape, px = 500)
                    }
                }
            }
            Canvas(
                Modifier.align(Alignment.TopCenter).offset(x = tray * 0.23f)
                    .size(width = tray * 0.42f, height = tray * 0.50f)
                    .graphicsLayer {
                        transformOrigin = TransformOrigin(0.78f, 0.10f)
                        rotationZ = arm
                    },
            ) {
                val pivot = Offset(size.width * 0.78f, size.height * 0.10f)
                val elbow = Offset(size.width * 0.66f, size.height * 0.64f)
                val tip = Offset(size.width * 0.53f, size.height * 0.75f)
                drawCircle(Color(0x40FFFFFF), size.width * 0.12f, pivot)
                drawCircle(Color(0xFFE8E8EE), size.width * 0.085f, pivot)
                drawLine(Color(0xFFDBDCE3), pivot, elbow, strokeWidth = 5.dp.toPx(), cap = StrokeCap.Round)
                drawLine(Color(0xFFDBDCE3), elbow, tip, strokeWidth = 5.dp.toPx(), cap = StrokeCap.Round)
                drawLine(Color(0xFF9799A5), tip, Offset(tip.x - 7.dp.toPx(), tip.y + 4.dp.toPx()),
                    strokeWidth = 9.dp.toPx(), cap = StrokeCap.Round)
                drawCircle(Color(0xFF999CA8), size.width * 0.032f, pivot)
            }
        }
    }
}

@Composable
private fun CardView(song: Song, playing: Boolean) {
    val scale by animateFloatAsState(if (playing) 1f else 0.86f, spring(dampingRatio = 0.55f, stiffness = 200f), label = "card")
    BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        val d = maxWidth * 0.82f
        Box(
            Modifier.size(d).graphicsLayer {
                scaleX = scale
                scaleY = scale
            }.shadow(30.dp, RoundedCornerShape(26.dp)),
        ) {
            SongCover(song, d, shape = RoundedCornerShape(26.dp), px = 800)
        }
    }
}

@Composable
private fun PulseView(song: Song, playing: Boolean) {
    val g = LocalGlass.current
    val rotation = rememberSpin(playing, 30_000)
    val t = rememberInfiniteTransition(label = "pulse")
    val wave by t.animateFloat(0f, 1f, infiniteRepeatable(tween(2400, easing = LinearEasing)), label = "wave")
    val breathe by t.animateFloat(0.97f, 1.03f, infiniteRepeatable(tween(1600), RepeatMode.Reverse), label = "breathe")
    BoxWithConstraints(Modifier.fillMaxWidth().aspectRatio(1f), contentAlignment = Alignment.Center) {
        val d = maxWidth * 0.60f
        Canvas(Modifier.fillMaxSize()) {
            val base = d.toPx() / 2
            for (i in 0 until 3) {
                val p = (wave + i / 3f) % 1f
                val alpha = if (playing) (1f - p) * 0.45f else 0.08f
                drawCircle(g.accent.copy(alpha = alpha), base + p * base * 0.6f, style = Stroke(3f + (1 - p) * 6f))
            }
        }
        Box(Modifier.graphicsLayer {
            scaleX = if (playing) breathe else 1f
            scaleY = if (playing) breathe else 1f
            rotationZ = rotation.value % 360f
        }) {
            SongCover(song, d, shape = CircleShape, px = 500)
        }
    }
}

/** 复古磁带：半透卡带外壳 + 封面贴纸标签 + 双卷轴同步旋转 */
@Composable
private fun CassetteView(song: Song, playing: Boolean) {
    val g = LocalGlass.current
    val reelSpin = rememberSpin(playing, 6_500)
    val scale by animateFloatAsState(if (playing) 1f else 0.96f, spring(dampingRatio = 0.65f, stiffness = 240f), label = "cass_scale")
    val shellBg = if (g.dark) Color(0xCC1E2230) else Color(0xECFFFFFF)
    val shellBorder = if (g.dark) Color.White.copy(alpha = 0.22f) else g.accent.copy(alpha = 0.28f)
    val windowBg = if (g.dark) Color(0xE60B0E17) else Color(0xFF1A202C)
    val screwColor = if (g.dark) Color(0xFF8C94A8) else Color(0xFF9EA6B8)

    BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        val w = (maxWidth * 0.88f).coerceAtMost(332.dp)
        val h = w * 0.65f
        Box(
            Modifier
                .size(w, h)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
                .shadow(24.dp, RoundedCornerShape(22.dp))
                .clip(RoundedCornerShape(22.dp))
                .background(shellBg)
                .border(1.2.dp, shellBorder, RoundedCornerShape(22.dp))
                .padding(horizontal = 14.dp, vertical = 12.dp),
        ) {
            // 四角复古螺丝
            Canvas(Modifier.fillMaxSize()) {
                val r = 3.2.dp.toPx()
                val pad = 3.dp.toPx()
                val pts = listOf(
                    Offset(pad, pad),
                    Offset(size.width - pad, pad),
                    Offset(pad, size.height - pad),
                    Offset(size.width - pad, size.height - pad),
                )
                pts.forEach { pt ->
                    drawCircle(screwColor.copy(alpha = 0.55f), r, pt)
                    drawLine(
                        Color.Black.copy(alpha = 0.28f),
                        Offset(pt.x - r * 0.55f, pt.y - r * 0.55f),
                        Offset(pt.x + r * 0.55f, pt.y + r * 0.55f),
                        strokeWidth = 1.2f,
                    )
                }
            }

            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
                // 上半部分：贴纸标签 + 迷你封面 + 曲名
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    g.accent.copy(alpha = if (g.dark) 0.28f else 0.16f),
                                    g.accentSoft.copy(alpha = if (g.dark) 0.16f else 0.24f),
                                ),
                            ),
                        )
                        .border(0.8.dp, g.accent.copy(alpha = 0.25f), RoundedCornerShape(12.dp))
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SongCover(song, 42.dp, shape = RoundedCornerShape(8.dp), px = 200)
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "SIDE A",
                                color = g.accent,
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 1.sp,
                            )
                            Text(
                                " · HI-FI STEREO",
                                color = g.textHint,
                                fontSize = 9.sp,
                                letterSpacing = 0.6.sp,
                            )
                        }
                        Spacer(Modifier.height(1.dp))
                        Text(
                            song.title,
                            color = g.text,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            song.artist,
                            color = g.textSub,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                // 中央透明磁带窗口 + 双旋转卷轴
                Box(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp)
                        .height(h * 0.34f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(windowBg)
                        .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(14.dp)),
                ) {
                    Canvas(Modifier.fillMaxSize()) {
                        val cy = size.height / 2f
                        val lx = size.width * 0.24f
                        val rx = size.width * 0.76f
                        val hubR = size.height * 0.25f
                        val leftTapeR = size.height * 0.42f
                        val rightTapeR = size.height * 0.36f
                        val angleRad = (reelSpin.value % 360f) * PI / 180.0

                        // 连接带基
                        drawLine(
                            Color(0xFF4A3B32),
                            Offset(lx, cy + leftTapeR * 0.68f),
                            Offset(rx, cy + rightTapeR * 0.68f),
                            strokeWidth = 3f,
                        )
                        // 左右磁带卷
                        drawCircle(Color(0xFF3E2E26), leftTapeR, Offset(lx, cy))
                        drawCircle(Color(0xFF281E19), leftTapeR, Offset(lx, cy), style = Stroke(2f))
                        drawCircle(Color(0xFF3E2E26), rightTapeR, Offset(rx, cy))
                        drawCircle(Color(0xFF281E19), rightTapeR, Offset(rx, cy), style = Stroke(2f))

                        // 中央透明刻度窗
                        val slitW = size.width * 0.26f
                        val slitH = size.height * 0.46f
                        drawRoundRect(
                            Color.White.copy(alpha = 0.08f),
                            Offset((size.width - slitW) / 2f, (size.height - slitH) / 2f),
                            androidx.compose.ui.geometry.Size(slitW, slitH),
                            androidx.compose.ui.geometry.CornerRadius(6f),
                        )
                        for (i in 1..4) {
                            val tx = (size.width - slitW) / 2f + slitW * i / 5f
                            drawLine(
                                Color.White.copy(alpha = 0.22f),
                                Offset(tx, cy - slitH * 0.24f),
                                Offset(tx, cy + slitH * 0.24f),
                                strokeWidth = 1.4f,
                            )
                        }

                        // 双旋转齿轮卷轴
                        listOf(lx, rx).forEach { cx ->
                            drawCircle(Color(0xFFF3F4F8), hubR, Offset(cx, cy))
                            drawCircle(g.accent.copy(alpha = 0.85f), hubR * 0.56f, Offset(cx, cy))
                            drawCircle(windowBg, hubR * 0.34f, Offset(cx, cy))
                            for (k in 0 until 6) {
                                val a = angleRad + k * PI / 3.0
                                val x1 = cx + (hubR * 0.44f * cos(a)).toFloat()
                                val y1 = cy + (hubR * 0.44f * sin(a)).toFloat()
                                val x2 = cx + (hubR * 0.92f * cos(a)).toFloat()
                                val y2 = cy + (hubR * 0.92f * sin(a)).toFloat()
                                drawLine(windowBg, Offset(x1, y1), Offset(x2, y2), strokeWidth = 3f, cap = StrokeCap.Round)
                            }
                        }
                    }
                }

                // 底部梯形卡槽压轮区
                Row(
                    Modifier
                        .fillMaxWidth(0.70f)
                        .align(Alignment.CenterHorizontally)
                        .height(22.dp)
                        .clip(RoundedCornerShape(topStart = 10.dp, topEnd = 10.dp, bottomStart = 4.dp, bottomEnd = 4.dp))
                        .background(if (g.dark) Color.White.copy(alpha = 0.08f) else g.accent.copy(alpha = 0.10f))
                        .padding(horizontal = 18.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.size(7.dp).clip(CircleShape).background(windowBg.copy(alpha = 0.65f)))
                    Box(Modifier.size(18.dp, 5.dp).clip(RoundedCornerShape(50)).background(g.accent.copy(alpha = 0.55f)))
                    Box(Modifier.size(7.dp).clip(CircleShape).background(windowBg.copy(alpha = 0.65f)))
                }
            }
        }
    }
}

/** 透明 CD 盒：左侧亚克力唱片盒 + 右侧半露流光旋转光盘 */
@Composable
private fun CdCaseView(song: Song, playing: Boolean) {
    val g = LocalGlass.current
    val discSpin = rememberSpin(playing, 16_000)
    BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        val caseSize = (maxWidth * 0.60f).coerceAtMost(228.dp)
        val discSize = caseSize * 0.90f
        val peekOffset by animateDpAsState(
            targetValue = if (playing) caseSize * 0.34f else caseSize * 0.22f,
            animationSpec = spring(dampingRatio = 0.65f, stiffness = 220f),
            label = "cd_peek",
        )
        Box(
            Modifier.size(caseSize + peekOffset + 8.dp, caseSize + 8.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            // 右侧旋转光盘
            Box(
                Modifier
                    .offset(x = peekOffset)
                    .size(discSize)
                    .shadow(18.dp, CircleShape)
                    .clip(CircleShape)
                    .graphicsLayer { rotationZ = discSpin.value % 360f },
                contentAlignment = Alignment.Center,
            ) {
                Canvas(Modifier.fillMaxSize()) {
                    val r = size.minDimension / 2f
                    // 金属镭射流光底盘
                    drawCircle(
                        Brush.sweepGradient(
                            listOf(
                                Color(0xFFDDE5F4),
                                Color(0xFFF6D9EC),
                                Color(0xFFCDE9F6),
                                Color(0xFFE7ECF8),
                                Color(0xFFF5E6D3),
                                Color(0xFFD5E4F7),
                                Color(0xFFDDE5F4),
                            ),
                        ),
                        radius = r,
                    )
                    // 细密光盘轨纹
                    for (i in 1..6) {
                        drawCircle(
                            Color.White.copy(alpha = 0.22f),
                            radius = r * (0.48f + i * 0.075f),
                            style = Stroke(1.2f),
                        )
                    }
                    drawCircle(Color.Black.copy(alpha = 0.14f), radius = r - 1f, style = Stroke(2f))
                }
                // 盘面中心封面标签
                SongCover(song, discSize * 0.56f, shape = CircleShape, px = 320)
                // 中心透明卡环与主轴孔
                Canvas(Modifier.fillMaxSize()) {
                    val r = size.minDimension / 2f
                    drawCircle(Color.White.copy(alpha = 0.55f), radius = r * 0.22f, style = Stroke(4f))
                    drawCircle(Color(0x44000000), radius = r * 0.14f)
                    drawCircle(if (g.dark) Color(0xFF141824) else Color(0xFFF2F5FA), radius = r * 0.10f)
                }
            }

            // 左侧透明亚克力唱片盒
            Box(
                Modifier
                    .size(caseSize)
                    .shadow(24.dp, RoundedCornerShape(16.dp))
                    .clip(RoundedCornerShape(16.dp))
                    .background(if (g.dark) Color(0xFF1C202B) else Color.White)
                    .border(1.4.dp, Color.White.copy(alpha = if (g.dark) 0.28f else 0.85f), RoundedCornerShape(16.dp)),
            ) {
                Row(Modifier.fillMaxSize()) {
                    // 透明侧脊条
                    Box(
                        Modifier
                            .width(15.dp)
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    listOf(
                                        Color.White.copy(alpha = if (g.dark) 0.20f else 0.72f),
                                        g.accent.copy(alpha = 0.22f),
                                        Color.White.copy(alpha = if (g.dark) 0.14f else 0.58f),
                                    ),
                                ),
                            ),
                    )
                    Box(Modifier.weight(1f).fillMaxSize()) {
                        SongCover(song, caseSize, shape = RoundedCornerShape(topEnd = 16.dp, bottomEnd = 16.dp), px = 600)
                        // 亚克力斜向反光高光
                        Canvas(Modifier.fillMaxSize()) {
                            drawRect(
                                Brush.linearGradient(
                                    colors = listOf(
                                        Color.White.copy(alpha = 0.24f),
                                        Color.Transparent,
                                        Color.Transparent,
                                        Color.White.copy(alpha = 0.10f),
                                    ),
                                    start = Offset(0f, 0f),
                                    end = Offset(size.width, size.height),
                                ),
                            )
                            drawLine(
                                Color.White.copy(alpha = 0.45f),
                                Offset(0f, 0f),
                                Offset(0f, size.height),
                                strokeWidth = 2.2f,
                            )
                        }
                    }
                }
            }
        }
    }
}

/** 律动频谱：柔和封面卡片 + 20 段实时跳跃对称音浪 */
@Composable
private fun WaveformView(song: Song, playing: Boolean) {
    val g = LocalGlass.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var levels by remember(song.key) { mutableStateOf(AudioLevels()) }
    var phase by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(lifecycle, song.key, playing) {
        if (!playing) return@LaunchedEffect
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (isActive) {
                levels = AppGraph.engine.audioLevels
                phase = (SystemClock.elapsedRealtime() % 2200L) / 2200f * (2 * PI).toFloat()
                delay(32)
            }
        }
    }
    val energy by animateFloatAsState(
        targetValue = if (playing) 1f else 0f,
        animationSpec = tween(360),
        label = "wave_energy",
    )
    BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        val coverSize = (maxWidth * 0.58f).coerceAtMost(212.dp)
        val waveWidth = (maxWidth * 0.80f).coerceAtMost(290.dp)
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(contentAlignment = Alignment.Center) {
                // 背后柔光光晕
                Box(
                    Modifier
                        .size(coverSize + 18.dp)
                        .clip(RoundedCornerShape(28.dp))
                        .background(
                            Brush.radialGradient(
                                listOf(
                                    g.accent.copy(alpha = if (playing) 0.30f else 0.10f),
                                    Color.Transparent,
                                ),
                            ),
                        ),
                )
                Box(Modifier.shadow(22.dp, RoundedCornerShape(22.dp))) {
                    SongCover(song, coverSize, shape = RoundedCornerShape(22.dp), px = 600)
                }
            }
            Spacer(Modifier.height(18.dp))
            Canvas(Modifier.width(waveWidth).height(48.dp)) {
                val bars = 20
                val step = size.width / bars
                val barW = (step * 0.48f).coerceIn(4f, 10f)
                val maxH = size.height
                val barBrush = Brush.verticalGradient(listOf(g.accent, g.accentSoft))
                val meter = levels
                val wavePhase = phase
                val playbackEnergy = energy
                for (i in 0 until bars) {
                    val norm = (i - (bars - 1) / 2f) / ((bars - 1) / 2f)
                    val envelope = (1f - norm * norm * 0.58f).coerceIn(0.32f, 1f)
                    val wave1 = sin(wavePhase * 2f + i * 0.65f) * 0.5f + 0.5f
                    val wave2 = sin(wavePhase * 3f - i * 0.42f + 1.1f) * 0.5f + 0.5f
                    val band = when {
                        norm in -0.33f..0.33f -> meter.low * 3f
                        norm in -0.67f..0.67f -> meter.mid * 4f
                        else -> meter.high * 6f
                    }
                    val raw = (meter.rms * 0.8f + band).coerceIn(0f, 1f)
                    val overlay = 0.78f + wave1 * 0.12f + wave2 * 0.10f
                    val h = maxH * (0.14f + raw * envelope * overlay * 0.84f * playbackEnergy)
                    val x = i * step + (step - barW) / 2f
                    val y = (maxH - h) / 2f
                    drawRoundRect(
                        brush = barBrush,
                        topLeft = Offset(x, y),
                        size = androidx.compose.ui.geometry.Size(barW, h),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(barW / 2f, barW / 2f),
                    )
                }
            }
        }
    }
}

/** 极简画报：美术馆留白相框 + 唱片信息铭牌 */
@Composable
private fun PosterView(song: Song, playing: Boolean) {
    val g = LocalGlass.current
    val scale by animateFloatAsState(if (playing) 1f else 0.96f, spring(dampingRatio = 0.65f, stiffness = 240f), label = "poster_s")
    val frameBg = if (g.dark) Color(0xE81C202B) else Color(0xFAFCFBF8)
    val frameBorder = if (g.dark) Color.White.copy(alpha = 0.16f) else Color.Black.copy(alpha = 0.08f)
    BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        val cardW = (maxWidth * 0.62f).coerceAtMost(232.dp)
        val innerCover = cardW - 22.dp
        Column(
            Modifier
                .width(cardW)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
                .shadow(22.dp, RoundedCornerShape(16.dp))
                .clip(RoundedCornerShape(16.dp))
                .background(frameBg)
                .border(1.dp, frameBorder, RoundedCornerShape(16.dp))
                .padding(11.dp),
        ) {
            Box(Modifier.size(innerCover)) {
                SongCover(song, innerCover, shape = RoundedCornerShape(10.dp), px = 700)
                Box(
                    Modifier
                        .align(Alignment.TopEnd)
                        .padding(7.dp)
                        .clip(RoundedCornerShape(50))
                        .background(Color.Black.copy(alpha = 0.45f))
                        .padding(horizontal = 7.dp, vertical = 2.5.dp),
                ) {
                    Text(
                        if (playing) "ON AIR" else "PAUSED",
                        color = Color.White,
                        fontSize = 8.5.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp,
                    )
                }
            }
            Spacer(Modifier.height(9.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.width(3.dp).height(26.dp).clip(RoundedCornerShape(2.dp)).background(g.accent))
                Spacer(Modifier.width(9.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        song.title,
                        color = g.text,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        song.artist,
                        color = g.textSub,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.width(8.dp))
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        "HI-FI",
                        color = g.accent,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 0.8.sp,
                    )
                    Text(
                        "33⅓ RPM",
                        color = g.textHint,
                        fontSize = 8.5.sp,
                        letterSpacing = 0.5.sp,
                    )
                }
            }
        }
    }
}

@Composable
private fun CurrentLine(state: LyricState, position: Long, onTap: () -> Unit) {
    val g = LocalGlass.current
    val idx = state.indexAt(position)
    val text = when {
        state.loading -> "歌词加载中…"
        state.lines.isEmpty() -> "纯音乐 / 暂无歌词 · 点击查看歌词"
        idx < 0 -> state.lines.firstOrNull()?.text ?: ""
        else -> state.lines[idx].text
    }
    AnimatedContent(text, transitionSpec = { fadeIn(tween(300)) togetherWith fadeOut(tween(200)) }, label = "line") { t ->
        Text(
            t, color = g.textSub, fontSize = 15.sp, fontWeight = FontWeight.Medium, textAlign = TextAlign.Center, maxLines = 2,
            modifier = Modifier.padding(horizontal = 32.dp)
                .clickable(interactionSource = null, indication = null, onClick = onTap),
        )
    }
}

/** 当前行高亮，点行跳转，点空白或封面按钮切回。 */
@Composable
private fun LyricsPanel(
    state: LyricState,
    position: Long,
    fontSp: Int,
    showTrans: Boolean,
    onSeek: (Long) -> Unit,
    onTap: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val g = LocalGlass.current
    val L = LocalLayout.current
    if (state.loading || state.lines.isEmpty()) {
        Box(modifier.clickable(interactionSource = null, indication = null, onClick = onTap), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                if (L.whaleTheme && L.showBearEmpty) {
                    Image(
                        painter = painterResource(R.drawable.whale_empty),
                        contentDescription = "海蓝鲸语听歌插画",
                        modifier = Modifier.size(126.dp).clip(RoundedCornerShape(24.dp)),
                    )
                } else if (L.ragdollTheme && L.showBearEmpty) {
                    Image(
                        painter = painterResource(R.drawable.ragdoll_empty),
                        contentDescription = "暖咖小猫听歌插画",
                        modifier = Modifier.size(126.dp).clip(RoundedCornerShape(24.dp)),
                    )
                } else if (L.catTheme && L.showBearEmpty) {
                    Image(
                        painter = painterResource(R.drawable.badcat_empty),
                        contentDescription = "涂鸦小猫听歌插画",
                        modifier = Modifier.size(126.dp).clip(RoundedCornerShape(24.dp)),
                    )
                } else if (L.bearTheme && L.showBearEmpty) {
                    Image(
                        painter = painterResource(R.drawable.rilakkuma_sleep),
                        contentDescription = "奶油小熊听歌插画",
                        modifier = Modifier.size(126.dp).clip(RoundedCornerShape(24.dp)),
                    )
                }
                Text(
                    if (state.loading) "歌词加载中…" else "暂无歌词，请欣赏",
                    color = g.textSub, fontSize = 16.sp, modifier = Modifier.padding(top = 8.dp),
                )
            }
        }
        return
    }
    if (state.plainText) {
        Column(
            modifier.verticalScroll(rememberScrollState()).clickable(interactionSource = null, indication = null, onClick = onTap).padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            state.lines.forEach { Text(it.text, color = g.text, fontSize = fontSp.sp, textAlign = TextAlign.Center, modifier = Modifier.padding(vertical = 6.dp)) }
        }
        return
    }
    val idx = state.indexAt(position)
    val listState = rememberLazyListState()
    val dragged by listState.interactionSource.collectIsDraggedAsState()
    var lastDrag by remember { mutableLongStateOf(0L) }
    LaunchedEffect(dragged) { if (dragged) lastDrag = System.currentTimeMillis() }
    LaunchedEffect(idx, state.songKey) {
        if (idx >= 0 && !dragged && System.currentTimeMillis() - lastDrag > 3000) listState.animateScrollToItem(idx)
    }
    BoxWithConstraints(
        modifier
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithContent {
                drawContent()
                // 上下边缘渐隐
                drawRect(
                    Brush.verticalGradient(0f to Color.Transparent, 0.18f to Color.Black, 0.82f to Color.Black, 1f to Color.Transparent),
                    blendMode = BlendMode.DstIn,
                )
            },
    ) {
        val half = (maxHeight / 2 - 30.dp).coerceAtLeast(0.dp)
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(top = half, bottom = half),
            modifier = Modifier.fillMaxSize().clickable(interactionSource = null, indication = null, onClick = onTap),
        ) {
            itemsIndexed(state.lines, key = { i, l -> "$i-${l.timeMs}" }) { i, line ->
                val active = i == idx
                val scale by animateFloatAsState(if (active) 1.08f else 1f, spring(dampingRatio = 0.7f), label = "s")
                val alpha by animateFloatAsState(if (active) 1f else 0.42f, tween(300), label = "a")
                Column(
                    Modifier.fillMaxWidth()
                        .clickable(interactionSource = null, indication = null) {
                            onSeek(line.timeMs)
                        }
                        .padding(horizontal = L.lyricPaddingHorizontalDp.dp, vertical = 9.dp)
                        .graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                            this.alpha = alpha
                        },
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        line.text, color = Color.White, fontSize = fontSp.sp,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Normal, textAlign = TextAlign.Center,
                        lineHeight = (fontSp + L.lyricLineSpacingSp).sp,
                    )
                    if (showTrans && !line.trans.isNullOrBlank()) {
                        Text(line.trans, color = g.textSub, fontSize = (fontSp - 3).sp, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 2.dp))
                    }
                }
            }
        }
        // 右上角：点一下回到封面
        Box(Modifier.align(Alignment.TopEnd).padding(12.dp).clip(RoundedCornerShape(50)).background(g.glass).clickable(onClick = onTap).padding(horizontal = 10.dp, vertical = 4.dp)) {
            Text("封面", color = g.textSub, fontSize = 11.sp)
        }
    }
}

// ---------------------------------------------------------------- 功能面板 & 快捷栏编辑器

private val CorePanelTools = listOf(
    PlayerShortcut.SPEED,
    PlayerShortcut.VOLUME,
    PlayerShortcut.SLEEP,
    PlayerShortcut.EQUALIZER,
    PlayerShortcut.DESKTOP_LYRICS,
    PlayerShortcut.LYRIC_LOCK,
    PlayerShortcut.QUALITY,
    PlayerShortcut.STYLE,
    PlayerShortcut.COVER_HD,
    PlayerShortcut.SHARE,
)

@Composable
private fun ToolsPanel(
    pinned: List<PlayerShortcut>,
    editing: Boolean,
    onToggleEdit: () -> Unit,
    onReset: () -> Unit,
    onTogglePin: (PlayerShortcut) -> Unit,
    specOf: (PlayerShortcut) -> PlayerToolSpec,
) {
    val g = LocalGlass.current
    // 编辑模式展示全部 14 项可固定工具；普通模式展示核心 10 项 + 被移出快捷栏的常规项，确保功能永不丢失
    val displayList = remember(editing, pinned) {
        if (editing) {
            PlayerShortcut.entries.toList()
        } else {
            val unpinnedClassic = DefaultPlayerShortcuts.filter { it !in pinned }
            CorePanelTools + unpinnedClassic
        }
    }

    Column(
        Modifier
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(g.glass)
            .border(0.7.dp, g.border.copy(alpha = 0.45f), RoundedCornerShape(22.dp))
            .padding(horizontal = 10.dp, vertical = 10.dp),
    ) {
        // 顶部栏：标题 + 编辑快捷栏按钮
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                if (editing) "编辑快捷栏（已选 ${pinned.size}/4）" else "快捷工具箱",
                color = if (editing) g.accent else g.text,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
            )
            if (editing) {
                Row(
                    Modifier.clip(RoundedCornerShape(50))
                        .background(g.glassStrong)
                        .bounceClick(onClick = onReset)
                        .padding(horizontal = 9.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.Refresh, "恢复默认", tint = g.textSub, modifier = Modifier.size(12.dp))
                    Spacer(Modifier.width(3.dp))
                    Text("默认", color = g.textSub, fontSize = 11.sp)
                }
                Spacer(Modifier.width(6.dp))
                Row(
                    Modifier.clip(RoundedCornerShape(50))
                        .background(g.accent)
                        .bounceClick(onClick = onToggleEdit)
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.Check, "完成", tint = Color.White, modifier = Modifier.size(12.dp))
                    Spacer(Modifier.width(3.dp))
                    Text("完成", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                }
            } else {
                Row(
                    Modifier.clip(RoundedCornerShape(50))
                        .background(g.glassStrong)
                        .bounceClick(onClick = onToggleEdit)
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.Edit, "编辑快捷栏", tint = g.accent, modifier = Modifier.size(12.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("编辑快捷栏", color = g.text, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                }
            }
        }
        Spacer(Modifier.height(6.dp))

        // 4 列网格（编辑模式紧凑排布以一屏看全 14 项；小屏自动平滑滚动）
        Column(
            Modifier.fillMaxWidth().heightIn(max = if (editing) 316.dp else 264.dp).verticalScroll(rememberScrollState()),
        ) {
            displayList.chunked(4).forEach { row ->
                Row(Modifier.fillMaxWidth()) {
                    row.forEach { sc ->
                        val t = specOf(sc)
                        val pinIdx = pinned.indexOf(sc)
                        val isPinned = pinIdx >= 0
                        Column(
                            Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .bounceClick {
                                    if (editing) onTogglePin(sc) else t.action()
                                }
                                .padding(vertical = if (editing) 4.5.dp else 7.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Box(Modifier.size(if (editing) 38.dp else 42.dp), contentAlignment = Alignment.Center) {
                                Box(
                                    Modifier.size(if (editing) 34.dp else 38.dp).clip(CircleShape)
                                        .background(
                                            when {
                                                editing && isPinned -> g.accent.copy(alpha = 0.22f)
                                                !editing && t.active -> g.accent
                                                else -> g.glassStrong
                                            }
                                        )
                                        .then(
                                            if (editing && isPinned) Modifier.border(1.4.dp, g.accent, CircleShape)
                                            else Modifier
                                        ),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        t.icon,
                                        t.panelLabel,
                                        tint = when {
                                            editing && isPinned -> g.accent
                                            !editing && t.active -> Color.White
                                            else -> g.text
                                        },
                                        modifier = Modifier.size(if (editing) 17.dp else 19.dp),
                                    )
                                }
                                if (editing) {
                                    Box(
                                        Modifier.align(Alignment.TopEnd).size(15.dp).clip(CircleShape)
                                            .background(if (isPinned) g.accent else g.glassStrong),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        if (isPinned) {
                                            Text("${pinIdx + 1}", color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                        } else {
                                            Icon(Icons.Rounded.Add, "固定", tint = g.text, modifier = Modifier.size(10.dp))
                                        }
                                    }
                                }
                            }
                            Spacer(Modifier.height(if (editing) 2.dp else 3.dp))
                            Text(
                                t.panelLabel,
                                color = if (editing && isPinned) g.accent else g.text,
                                fontSize = if (editing) 10.5.sp else 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                if (editing) (if (isPinned) "快捷 #${pinIdx + 1}" else "点击添加") else t.value,
                                color = if (editing && isPinned) g.accent.copy(alpha = 0.85f) else g.textHint,
                                fontSize = 9.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

// ---------------------------------------------------------------- 获取封面原图弹窗与相册保存

@Composable
private fun OriginalCoverDialog(song: Song, onDismiss: () -> Unit) {
    val g = LocalGlass.current
    val ui = LocalUi.current
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val origUrl = remember(song.key, song.coverUrl) { originalCoverUrl(song.coverUrl) }
    val fallbackRes = remember(song.key) { Catalog.fallbackCover(song.key) }
    var loading by remember(origUrl) { mutableStateOf(origUrl != null) }
    var loadFailed by remember(origUrl) { mutableStateOf(false) }
    var resolution by remember(origUrl) { mutableStateOf(if (origUrl != null) "正在加载原图…" else "内置高清古风封面") }
    var saving by remember { mutableStateOf(false) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            Modifier.fillMaxSize().clickable(interactionSource = null, indication = null, onClick = onDismiss),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                Modifier
                    .fillMaxWidth(0.90f)
                    .clip(RoundedCornerShape(24.dp))
                    .background(if (g.dark) Color(0xF0151824) else Color(0xF5FFFFFF))
                    .border(0.8.dp, g.border.copy(alpha = 0.55f), RoundedCornerShape(24.dp))
                    .pointerInput(Unit) { detectTapGestures { } }
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("封面原图", color = g.text, fontSize = 16.5.sp, fontWeight = FontWeight.Bold)
                    Text(
                        "${song.title} · ${song.artist}",
                        color = g.textSub,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Box(
                    Modifier.size(32.dp).clip(CircleShape).background(g.glassStrong).bounceClick(onClick = onDismiss),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.Close, "关闭", tint = g.text, modifier = Modifier.size(18.dp))
                }
            }
            Spacer(Modifier.height(12.dp))

            Box(
                Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(18.dp)).background(g.glass),
                contentAlignment = Alignment.Center,
            ) {
                if (origUrl != null && !loadFailed) {
                    AsyncImage(
                        model = ImageRequest.Builder(ctx)
                            .data(origUrl)
                            .size(CoilSize.ORIGINAL)
                            .crossfade(true)
                            .build(),
                        contentDescription = "封面原图",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                        onSuccess = { st ->
                            loading = false
                            val w = st.result.drawable.intrinsicWidth
                            val h = st.result.drawable.intrinsicHeight
                            resolution = if (w > 0 && h > 0) "${w} × ${h} · 原图" else "高清原图"
                        },
                        onError = {
                            loading = false
                            loadFailed = true
                            resolution = "网络原图不可用，已切内置高清封面"
                        },
                    )
                } else {
                    Image(
                        painter = painterResource(fallbackRes),
                        contentDescription = "内置高清封面",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                if (loading) {
                    CircularProgressIndicator(color = g.accent, strokeWidth = 2.5.dp, modifier = Modifier.size(34.dp))
                }
            }

            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.weight(1f)) { SmallTag(resolution, g.accent) }
                Text(song.source.label, color = g.textHint, fontSize = 11.sp, maxLines = 1)
            }
            Spacer(Modifier.height(14.dp))

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (origUrl != null) {
                    Row(
                        Modifier
                            .weight(1f)
                            .height(44.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(g.glassStrong)
                            .bounceClick {
                                val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cm.setPrimaryClip(ClipData.newPlainText("cover_url", origUrl))
                                ui.toast("已复制封面原图链接")
                            },
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Rounded.ContentCopy, null, tint = g.text, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("复制链接", color = g.text, fontSize = 13.5.sp, fontWeight = FontWeight.Medium)
                    }
                }
                Row(
                    Modifier
                        .weight(1.3f)
                        .height(44.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(g.accent)
                        .bounceClick(enabled = !saving) {
                            saving = true
                            scope.launch {
                                val ok = saveOriginalCoverToGallery(ctx, song, if (loadFailed) null else origUrl, fallbackRes)
                                saving = false
                                ui.toast(if (ok) "封面原图已保存到相册（Pictures/琉璃音乐）" else "保存失败，请检查网络或存储空间")
                            }
                        },
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (saving) {
                        CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("保存中…", color = Color.White, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold)
                    } else {
                        Icon(Icons.Rounded.Download, null, tint = Color.White, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("保存到相册", color = Color.White, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
            }
            ThemedToastOverlay(
                toast = ui.toastMessage,
                onDismiss = { ui.clearToast(it) },
                modifier = Modifier.align(Alignment.BottomCenter),
                bottomPadding = 28.dp,
            )
        }
    }
}

private suspend fun saveOriginalCoverToGallery(
    ctx: Context,
    song: Song,
    origUrl: String?,
    fallbackRes: Int,
): Boolean = withContext(Dispatchers.IO) {
    runCatching {
        var bytes: ByteArray? = null
        var mime = "image/jpeg"
        var ext = "jpg"
        if (!origUrl.isNullOrBlank()) {
            val req = Request.Builder().url(origUrl).build()
            AppGraph.http.client.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) {
                    val ct = resp.header("Content-Type")?.lowercase().orEmpty()
                    when {
                        "png" in ct || origUrl.endsWith(".png", true) -> { mime = "image/png"; ext = "png" }
                        "webp" in ct || origUrl.endsWith(".webp", true) -> { mime = "image/webp"; ext = "webp" }
                    }
                    bytes = resp.body?.bytes()
                }
            }
        }
        if (bytes == null || bytes!!.isEmpty()) {
            val bmp = BitmapFactory.decodeResource(ctx.resources, fallbackRes) ?: return@runCatching false
            val bos = ByteArrayOutputStream()
            bmp.compress(Bitmap.CompressFormat.JPEG, 96, bos)
            bytes = bos.toByteArray()
            mime = "image/jpeg"
            ext = "jpg"
        }
        val safeName = "${song.title}_${song.artist}".replace(Regex("[\\\\/:*?\"<>|\\s]+"), "_").take(42).ifBlank { "cover" }
        val fileName = "${safeName}_${System.currentTimeMillis() % 10000}.$ext"
        val data = bytes!!

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Images.Media.MIME_TYPE, mime)
                put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/琉璃音乐")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
            val resolver = ctx.contentResolver
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return@runCatching false
            resolver.openOutputStream(uri)?.use { it.write(data) } ?: return@runCatching false
            values.clear()
            values.put(MediaStore.Images.Media.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            true
        } else {
            @Suppress("DEPRECATION")
            val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), "琉璃音乐").apply { mkdirs() }
            val outFile = File(dir, fileName)
            FileOutputStream(outFile).use { it.write(data) }
            MediaScannerConnection.scanFile(ctx, arrayOf(outFile.absolutePath), arrayOf(mime), null)
            true
        }
    }.getOrDefault(false)
}
