package com.liuli.music.ui

import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.liuli.music.AppGraph
import com.liuli.music.R
import com.liuli.music.data.BaseStyle
import com.liuli.music.data.IconPack
import com.liuli.music.data.LyricLine
import com.liuli.music.data.Song
import com.liuli.music.data.UiLayout
import com.liuli.music.data.VisualAssets
import com.liuli.music.data.formatDuration
import com.liuli.music.ui.components.ArtworkBackdrop
import com.liuli.music.ui.components.Backdrop
import com.liuli.music.ui.components.GlassBox
import com.liuli.music.ui.components.SongCover
import com.liuli.music.ui.components.bounceClick
import com.liuli.music.ui.theme.LiuliTheme
import com.liuli.music.ui.theme.LocalGlass
import com.liuli.music.ui.theme.onArtwork
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

/**
 * 主题风格多版式轮换锁屏歌词页：
 * - 默认开启，可在「设置 → 歌词」中关闭或固定版式；
 * - 4 套风格版式自动随切歌与亮屏轮换（灵动插画 / 黑胶歌词 / 杂志诗笺 / 全屏竖图），
 *   配色、角标与壁纸完全跟随当前主题包，实时同步显示歌词与翻译。
 */
class LockScreenActivity : ComponentActivity() {

    private var unlockReceiver: BroadcastReceiver? = null
    private var wakeNonce by mutableIntStateOf(0)
    private var previewMode by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED)
        }
        enableEdgeToEdge()
        wakeNonce = intent?.getIntExtra(EXTRA_STYLE_OVERRIDE, -1)?.takeIf { it in 0..3 }
            ?: ((System.currentTimeMillis() / 1000L).toInt() and 0x7FFF)

        updatePreviewMode(intent)

        setContent {
            val s by AppGraph.settings.state.collectAsState()
            LiuliTheme(s.themeMode, s.accentIndex, s.ui) {
                LockScreenRoot(
                    wakeNonce = wakeNonce,
                    previewMode = previewMode,
                    onDismiss = { finishAndClean() },
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        if (!previewMode && getSystemService(KeyguardManager::class.java)?.isKeyguardLocked == false) {
            finish()
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        updatePreviewMode(intent)
        wakeNonce++
    }

    override fun onDestroy() {
        unregisterUnlockDismiss()
        super.onDestroy()
    }

    private fun updatePreviewMode(intent: Intent?) {
        previewMode = intent?.getBooleanExtra(EXTRA_PREVIEW, false) == true
        if (previewMode) unregisterUnlockDismiss()
        else if (unlockReceiver == null) registerUnlockDismiss()
    }

    private fun unregisterUnlockDismiss() {
        unlockReceiver?.let { runCatching { unregisterReceiver(it) } }
        unlockReceiver = null
    }

    private fun registerUnlockDismiss() {
        val r = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                if (intent?.action == Intent.ACTION_USER_PRESENT) {
                    finishAndClean()
                }
            }
        }
        runCatching {
            val filter = IntentFilter(Intent.ACTION_USER_PRESENT)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                registerReceiver(r, filter, Context.RECEIVER_NOT_EXPORTED)
            } else {
                @Suppress("DEPRECATION")
                registerReceiver(r, filter)
            }
            unlockReceiver = r
        }
    }

    private fun finishAndClean() {
        finish()
        @Suppress("DEPRECATION")
        overridePendingTransition(0, android.R.anim.fade_out)
    }

    companion object {
        const val EXTRA_PREVIEW = "preview"
        const val EXTRA_STYLE_OVERRIDE = "style_override"
        val STYLE_NAMES = listOf("灵动插画", "黑胶歌词", "杂志诗笺", "竖图景深")

        fun launchPreview(ctx: Context) {
            val i = Intent(ctx, LockScreenActivity::class.java).apply {
                putExtra(EXTRA_PREVIEW, true)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            ctx.startActivity(i)
        }
    }
}

private data class LockThemeVisuals(
    @DrawableRes val heroRes: Int,
    @DrawableRes val portraitRes: Int,
    @DrawableRes val badgeRes: Int,
    val tagLine: String,
    val gradientColors: List<Color>,
)

private fun resolveLockVisuals(layout: UiLayout, dark: Boolean, accent: Color, base: Color): LockThemeVisuals {
    return when {
        layout.whaleTheme || layout.baseStyle == BaseStyle.WHALE || layout.iconPack == IconPack.GLASS -> LockThemeVisuals(
            heroRes = R.drawable.whale_hero_wide,
            portraitRes = R.drawable.bg_profile_sakura_1,
            badgeRes = R.drawable.ic_toast_whale,
            tagLine = "深海鲸语 · 静听时光",
            gradientColors = if (dark) listOf(Color(0xFF101D34), Color(0xFF1A2D4F), Color(0xFF0E182B))
            else listOf(Color(0xFFE6F1FF), Color(0xFFF3F8FF), Color(0xFFDCEBFF)),
        )
        layout.ragdollTheme || layout.baseStyle == BaseStyle.RAGDOLL || layout.iconPack == IconPack.CREAM -> LockThemeVisuals(
            heroRes = R.drawable.ragdoll_hero_wide,
            portraitRes = R.drawable.bg_profile_night_1,
            badgeRes = R.drawable.ic_toast_ragdoll,
            tagLine = "暖咖手绘 · 悠闲旋律",
            gradientColors = if (dark) listOf(Color(0xFF231A14), Color(0xFF33251B), Color(0xFF1A130F))
            else listOf(Color(0xFFFAF1E4), Color(0xFFFFFAF2), Color(0xFFF3E5D2)),
        )
        layout.catTheme || layout.baseStyle == BaseStyle.CAT || layout.iconPack == IconPack.NEON -> LockThemeVisuals(
            heroRes = R.drawable.badcat_hero_wide,
            portraitRes = R.drawable.bg_profile_cat_1,
            badgeRes = R.drawable.ic_toast_cat,
            tagLine = "灰白涂鸦 · 偷闲听歌",
            gradientColors = if (dark) listOf(Color(0xFF1A1E26), Color(0xFF262D3A), Color(0xFF151820))
            else listOf(Color(0xFFECEFF5), Color(0xFFF7F9FC), Color(0xFFE3E8F0)),
        )
        layout.bearTheme || layout.baseStyle == BaseStyle.BEAR || layout.iconPack == IconPack.BEAR -> LockThemeVisuals(
            heroRes = R.drawable.rilakkuma_hero_wide,
            portraitRes = R.drawable.bg_profile_bear_1,
            badgeRes = R.drawable.ic_toast_bear,
            tagLine = "奶油暖白 · 温柔放空",
            gradientColors = if (dark) listOf(Color(0xFF291B12), Color(0xFF3B271A), Color(0xFF1F140D))
            else listOf(Color(0xFFFFF4E0), Color(0xFFFFFAF0), Color(0xFFFFE9C9)),
        )
        else -> LockThemeVisuals(
            heroRes = R.drawable.bg_profile_dawn_1,
            portraitRes = R.drawable.bg_profile_dawn_1,
            badgeRes = VisualAssets.toastBadge(layout.iconPack, layout.bearTheme, layout.catTheme, layout.whaleTheme, layout.ragdollTheme),
            tagLine = "纸感晴空 · 轻盈聆听",
            gradientColors = if (dark) listOf(Color(0xFF151924), Color(0xFF1E2638), Color(0xFF121620))
            else listOf(Color(0xFFF5F8FE), Color(0xFFE9F2FF), Color(0xFFF8FAFF)),
        )
    }
}

@Composable
private fun LockScreenRoot(wakeNonce: Int, previewMode: Boolean, onDismiss: () -> Unit) {
    val g = LocalGlass.current
    val settings by AppGraph.settings.state.collectAsState()
    val cloud = settings.ui.baseStyle == BaseStyle.CLOUD
    val sakura = settings.ui.baseStyle == BaseStyle.MINIMAL_PINK
    val song by AppGraph.player.current.collectAsState()
    val playing by AppGraph.player.isPlaying.collectAsState()
    val duration by AppGraph.player.duration.collectAsState()
    val lyricState by AppGraph.lyrics.state.collectAsState()
    val favKeys by AppGraph.library.likedKeys.collectAsState()

    // 实时时钟（每秒刷新）
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val posMs by rememberPlayerPosition(250)
    LaunchedEffect(Unit) {
        while (isActive) {
            nowMs = System.currentTimeMillis()
            delay(1_000)
        }
    }

    // 确保当前歌曲已加载歌词
    LaunchedEffect(song?.key) {
        song?.let { AppGraph.lyrics.load(it) }
    }

    // 4 套版式自动轮换：切歌或重新亮屏自动切下一套，也支持右上角手动点按切换
    var manualOffset by remember { mutableIntStateOf(0) }
    val styleIdx = remember(settings.lockScreenStyle, song?.key, wakeNonce, manualOffset) {
        val baseIdx = if (settings.lockScreenStyle in 0..3) {
            settings.lockScreenStyle
        } else {
            val seed = abs((song?.key?.hashCode() ?: 0) + wakeNonce)
            seed % 4
        }
        (baseIdx + manualOffset) % 4
    }

    val visuals = remember(settings.ui, g.dark, g.accent, g.base) {
        resolveLockVisuals(settings.ui, g.dark, g.accent, g.base)
    }

    val timeStr = remember(nowMs / 1000L) { SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(nowMs)) }
    val dateStr = remember(nowMs / 60000L) { SimpleDateFormat("M月d日 EEEE", Locale.CHINESE).format(Date(nowMs)) }

    // 解析当前歌词上下文（上一句 / 当前句 / 下一句）
    val lines = lyricState.lines
    val curIdx = remember(lyricState, posMs) {
        when {
            lines.isEmpty() -> -1
            lyricState.plainText -> 0
            else -> lyricState.indexAt(posMs).coerceAtLeast(0)
        }
    }
    val prevLine = if (!lyricState.plainText && curIdx > 0) lines[curIdx - 1] else null
    val curLine = if (curIdx in lines.indices) lines[curIdx] else null
    val nextLine = if (curIdx >= 0 && curIdx + 1 < lines.size) lines[curIdx + 1] else null
    val plainHint = when {
        song == null -> "暂无正在播放的歌曲"
        lyricState.loading -> "歌词加载中…"
        curLine != null -> null
        else -> "纯音乐，请静心欣赏"
    }

    // 右滑 / 上滑关闭锁屏手势
    var dragX by remember { mutableFloatStateOf(0f) }
    var dragY by remember { mutableFloatStateOf(0f) }
    val slideAlpha = (1f - (abs(dragX) + abs(dragY.coerceAtMost(0f))) / 520f).coerceIn(0.35f, 1f)

    Box(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(visuals.gradientColors))
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragEnd = {
                        if (dragX > 180f || dragY < -180f) {
                            onDismiss()
                        } else {
                            dragX = 0f
                            dragY = 0f
                        }
                    },
                    onDragCancel = { dragX = 0f; dragY = 0f },
                ) { _, dragAmount ->
                    dragX = (dragX + dragAmount.x).coerceAtLeast(0f)
                    dragY = (dragY + dragAmount.y).coerceAtMost(0f)
                }
            }
            .offset { IntOffset((dragX * 0.45f).roundToInt(), (dragY * 0.45f).roundToInt()) }
            .alpha(slideAlpha),
    ) {
        if (sakura) {
            ArtworkBackdrop(song)
            val artworkColors = remember(g) { g.onArtwork() }
            CompositionLocalProvider(LocalGlass provides artworkColors) {
                SakuraLockLyrics(
                    time = timeStr, date = dateStr, song = song, current = curLine, next = nextLine,
                    hint = plainHint, showTranslation = settings.showTranslation, preview = previewMode,
                    onDismiss = onDismiss, playing = playing, position = posMs, duration = duration,
                    liked = song?.let { it.key in favKeys } == true,
                )
            }
            return@Box
        }
        if (cloud) {
            Backdrop(song, artwork = true)
            val artworkColors = remember(g) { g.onArtwork() }
            CompositionLocalProvider(LocalGlass provides artworkColors) {
                CloudLockLyrics(
                    time = timeStr, date = dateStr, song = song,
                    prev = prevLine, current = curLine, next = nextLine, hint = plainHint,
                    showTranslation = settings.showTranslation, preview = previewMode, onDismiss = onDismiss,
                    playing = playing, position = posMs, duration = duration,
                    liked = song?.let { it.key in favKeys } == true,
                )
            }
            return@Box
        }
        // 版式 4 使用当前主题专属 9:16 全屏竖图做柔光景深底
        if (styleIdx == 3) {
            Image(
                painter = painterResource(visuals.portraitRes),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            Box(
                Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                g.base.copy(alpha = if (g.dark) 0.45f else 0.25f),
                                g.base.copy(alpha = if (g.dark) 0.70f else 0.55f),
                                g.base.copy(alpha = if (g.dark) 0.88f else 0.82f),
                            ),
                        ),
                    ),
            )
        }

        Column(
            Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = 22.dp, vertical = 12.dp),
        ) {
            // 顶部状态栏：主题小标 + 轮换版式切换键 + 关闭键
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Image(
                    painter = painterResource(visuals.badgeRes),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(26.dp).clip(CircleShape),
                )
                Spacer(Modifier.width(8.dp))
                Text(visuals.tagLine, color = g.textSub, fontSize = 12.sp, modifier = Modifier.weight(1f))
                Row(
                    Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(g.glassStrong)
                        .border(0.8.dp, g.border, RoundedCornerShape(14.dp))
                        .bounceClick { manualOffset = (manualOffset + 1) % 4 }
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.Style, null, tint = g.accent, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(
                        "${LockScreenActivity.STYLE_NAMES[styleIdx]} ${styleIdx + 1}/4",
                        color = g.text, fontSize = 11.sp, fontWeight = FontWeight.Medium,
                    )
                }
                if (previewMode) {
                    Spacer(Modifier.width(6.dp))
                    IconButton(onClick = onDismiss, modifier = Modifier.size(30.dp)) {
                        Icon(Icons.Rounded.Close, "关闭预览", tint = g.textSub, modifier = Modifier.size(18.dp))
                    }
                }
            }

            // 中部：4 套风格版式动画切换
            AnimatedContent(
                targetState = styleIdx,
                transitionSpec = { fadeIn(tween(360)) togetherWith fadeOut(tween(260)) },
                label = "lock_style",
                modifier = Modifier.weight(1f).fillMaxWidth(),
            ) { idx ->
                when (idx) {
                    0 -> StyleHeroCard(
                        timeStr, dateStr, visuals, song, prevLine, curLine, nextLine, plainHint, settings.showTranslation,
                    )
                    1 -> StyleVinylLyrics(
                        timeStr, dateStr, song, playing, prevLine, curLine, nextLine, plainHint, settings.showTranslation,
                    )
                    2 -> StyleEditorialPoster(
                        timeStr, dateStr, visuals, song, curLine, nextLine, plainHint, settings.showTranslation,
                    )
                    else -> StyleFullArt(
                        timeStr, dateStr, song, prevLine, curLine, nextLine, plainHint, settings.showTranslation,
                    )
                }
            }

            // 底部：歌曲进度条 + 控制栏 + 滑动解锁提示
            LockControlsBar(
                song = song,
                playing = playing,
                posMs = posMs,
                durationMs = duration,
                liked = song != null && song!!.key in favKeys,
                onLike = { song?.let { AppGraph.library.toggleLike(it) } },
            )
            Spacer(Modifier.height(8.dp))
            Text(
                if (previewMode) "预览模式 · 点击右上角可切换 4 套锁屏版式，右滑或上滑退出" else "右滑或上滑关闭锁屏歌词",
                color = g.textHint,
                fontSize = 11.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp),
            )
        }
    }
}

@Composable
private fun CloudLockLyrics(
    time: String,
    date: String,
    song: Song?,
    prev: LyricLine?,
    current: LyricLine?,
    next: LyricLine?,
    hint: String?,
    showTranslation: Boolean,
    preview: Boolean,
    onDismiss: () -> Unit,
    playing: Boolean,
    position: Long,
    duration: Long,
    liked: Boolean,
) {
    val g = LocalGlass.current
    Column(
        Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars)
            .windowInsetsPadding(WindowInsets.navigationBars).padding(horizontal = 24.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (preview) {
            IconButton(onClick = onDismiss, modifier = Modifier.align(Alignment.End)) {
                Icon(Icons.Rounded.Close, "关闭预览", tint = Color.White)
            }
        }
        Spacer(Modifier.height(18.dp))
        Text(time, color = Color.White, fontSize = 56.sp, fontWeight = FontWeight.Light)
        Text(date, color = g.textSub, fontSize = 14.sp)
        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                if (song != null) {
                    Text(song.title, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(song.artist, color = g.textSub, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Spacer(Modifier.height(24.dp))
                }
                CompositionLocalProvider(LocalGlass provides g.copy(accent = Color.White)) {
                    LockLyricBlock(prev, current, next, hint, showTranslation)
                }
            }
        }
        LockControlsBar(song, playing, position, duration, liked,
            onLike = { song?.let { AppGraph.library.toggleLike(it) } })
        Spacer(Modifier.height(8.dp))
        Text("右滑或上滑关闭锁屏歌词", color = g.textHint, fontSize = 11.sp, textAlign = TextAlign.Center)
    }
}

@Composable
private fun SakuraLockLyrics(
    time: String,
    date: String,
    song: Song?,
    current: LyricLine?,
    next: LyricLine?,
    hint: String?,
    showTranslation: Boolean,
    preview: Boolean,
    onDismiss: () -> Unit,
    playing: Boolean,
    position: Long,
    duration: Long,
    liked: Boolean,
) {
    val g = LocalGlass.current
    Column(
        Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars)
            .windowInsetsPadding(WindowInsets.navigationBars).padding(horizontal = 24.dp, vertical = 13.dp),
    ) {
        if (preview) IconButton(onClick = onDismiss, modifier = Modifier.align(Alignment.End)) {
            Icon(Icons.Rounded.Close, "关闭预览", tint = Color.White)
        }
        Text(time, color = Color.White, fontSize = 50.sp, fontWeight = FontWeight.SemiBold)
        Text(date, color = g.textSub, fontSize = 14.sp)
        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.CenterStart) {
            Column {
                if (song != null) {
                    Text(song.title, color = g.textSub, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Spacer(Modifier.height(14.dp))
                }
                Text(current?.text ?: hint.orEmpty(), color = Color.White, fontSize = 30.sp, lineHeight = 38.sp,
                    fontWeight = FontWeight.Bold, maxLines = 3, overflow = TextOverflow.Ellipsis)
                val translation = current?.trans
                if (showTranslation && !translation.isNullOrBlank()) {
                    Text(translation, color = g.textSub, fontSize = 15.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
                if (next != null) {
                    Spacer(Modifier.height(12.dp))
                    Text(next.text, color = Color.White.copy(alpha = 0.40f), fontSize = 23.sp, lineHeight = 30.sp,
                        fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        LockControlsBar(song, playing, position, duration, liked,
            onLike = { song?.let { AppGraph.library.toggleLike(it) } })
        Spacer(Modifier.height(7.dp))
        Text("右滑或上滑关闭锁屏歌词", color = g.textHint, fontSize = 11.sp, modifier = Modifier.align(Alignment.CenterHorizontally))
    }
}

/** 版式 1 · 灵动插画卡片 */
@Composable
private fun StyleHeroCard(
    timeStr: String,
    dateStr: String,
    visuals: LockThemeVisuals,
    song: Song?,
    prev: LyricLine?,
    cur: LyricLine?,
    next: LyricLine?,
    plainHint: String?,
    showTrans: Boolean,
) {
    val g = LocalGlass.current
    Column(
        Modifier.fillMaxSize().padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceEvenly,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(timeStr, color = g.text, fontSize = 54.sp, fontWeight = FontWeight.Light, letterSpacing = 2.sp)
            Text(dateStr, color = g.textSub, fontSize = 13.sp)
        }
        GlassBox(Modifier.fillMaxWidth().aspectRatio(1.78f), shape = RoundedCornerShape(24.dp), strong = true) {
            Box(Modifier.fillMaxSize()) {
                Image(
                    painter = painterResource(visuals.heroRes),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                if (song != null) {
                    Row(
                        Modifier
                            .align(Alignment.BottomStart)
                            .padding(14.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(g.glassStrong)
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        SongCover(song, 34.dp, shape = RoundedCornerShape(10.dp), px = 150)
                        Spacer(Modifier.width(8.dp))
                        Column(Modifier.width(150.dp)) {
                            Text(song.title, color = g.text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(song.artist, color = g.textSub, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
        GlassBox(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), strong = true) {
            LockLyricBlock(
                prev, cur, next, plainHint, showTrans,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 16.dp),
            )
        }
    }
}

/** 版式 2 · 沉浸黑胶歌词 */
@Composable
private fun StyleVinylLyrics(
    timeStr: String,
    dateStr: String,
    song: Song?,
    playing: Boolean,
    prev: LyricLine?,
    cur: LyricLine?,
    next: LyricLine?,
    plainHint: String?,
    showTrans: Boolean,
) {
    val g = LocalGlass.current
    val spin = remember { Animatable(0f) }
    LaunchedEffect(playing) {
        if (playing) while (isActive) spin.animateTo(spin.value + 360f, tween(20_000, easing = LinearEasing))
    }
    Column(
        Modifier.fillMaxSize().padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceEvenly,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(timeStr, color = g.text, fontSize = 44.sp, fontWeight = FontWeight.Light, letterSpacing = 1.5.sp)
            Text(dateStr, color = g.textSub, fontSize = 12.5.sp)
        }
        Box(
            Modifier
                .size(214.dp)
                .clip(CircleShape)
                .background(Brush.radialGradient(listOf(Color(0xFF282B36), Color(0xFF101218), Color(0xFF222530))))
                .border(2.5.dp, g.accent.copy(alpha = 0.45f), CircleShape)
                .graphicsLayer { rotationZ = spin.value % 360f },
            contentAlignment = Alignment.Center,
        ) {
            if (song != null) {
                SongCover(song, 138.dp, shape = CircleShape, px = 500)
            }
            Box(Modifier.size(16.dp).clip(CircleShape).background(g.base).border(2.dp, g.accent, CircleShape))
        }
        if (song != null) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(song.title, color = g.text, fontSize = 17.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(song.artist, color = g.textSub, fontSize = 12.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        LockLyricBlock(
            prev, cur, next, plainHint, showTrans,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
        )
    }
}

/** 版式 3 · 杂志大字诗笺 */
@Composable
private fun StyleEditorialPoster(
    timeStr: String,
    dateStr: String,
    visuals: LockThemeVisuals,
    song: Song?,
    cur: LyricLine?,
    next: LyricLine?,
    plainHint: String?,
    showTrans: Boolean,
) {
    val g = LocalGlass.current
    Column(
        Modifier.fillMaxSize().padding(vertical = 14.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f)) {
                Text(timeStr, color = g.text, fontSize = 66.sp, fontWeight = FontWeight.ExtraLight, letterSpacing = 2.sp)
                Text(dateStr, color = g.textSub, fontSize = 14.sp, modifier = Modifier.padding(start = 4.dp))
            }
            Image(
                painter = painterResource(visuals.badgeRes),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(64.dp).clip(RoundedCornerShape(18.dp)).border(1.5.dp, g.border, RoundedCornerShape(18.dp)),
            )
        }

        // 大字左对齐杂志诗笺歌词
        Row(Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
            Box(Modifier.width(4.dp).height(112.dp).clip(RoundedCornerShape(2.dp)).background(g.accent))
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                val mainText = cur?.text?.takeIf { it.isNotBlank() } ?: plainHint ?: "正在聆听…"
                Text(
                    mainText,
                    color = g.text,
                    fontSize = 24.sp,
                    lineHeight = 33.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
                if (showTrans && !cur?.trans.isNullOrBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Text(cur!!.trans!!, color = g.textSub, fontSize = 14.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
                if (!next?.text.isNullOrBlank()) {
                    Spacer(Modifier.height(10.dp))
                    Text(next!!.text, color = g.textHint, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }

        if (song != null) {
            GlassBox(Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp), strong = true) {
                Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    SongCover(song, 46.dp, shape = RoundedCornerShape(12.dp), px = 200)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(song.title, color = g.text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(song.artist, color = g.textSub, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

/** 版式 4 · 全屏竖图景深 */
@Composable
private fun StyleFullArt(
    timeStr: String,
    dateStr: String,
    song: Song?,
    prev: LyricLine?,
    cur: LyricLine?,
    next: LyricLine?,
    plainHint: String?,
    showTrans: Boolean,
) {
    val g = LocalGlass.current
    Column(
        Modifier.fillMaxSize().padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Bottom,
    ) {
        Spacer(Modifier.weight(1f))
        GlassBox(Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp), strong = true) {
            Column(Modifier.padding(18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Row(
                    Modifier.fillMaxWidth().padding(bottom = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(timeStr, color = g.text, fontSize = 32.sp, fontWeight = FontWeight.Light, letterSpacing = 1.sp)
                    Text(dateStr, color = g.textSub, fontSize = 12.5.sp)
                }
                if (song != null) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        SongCover(song, 42.dp, shape = CircleShape, px = 200)
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(song.title, color = g.text, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(song.artist, color = g.textSub, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                }
                LockLyricBlock(prev, cur, next, plainHint, showTrans, modifier = Modifier.fillMaxWidth())
            }
        }
        Spacer(Modifier.height(10.dp))
    }
}

@Composable
private fun LockLyricBlock(
    prev: LyricLine?,
    cur: LyricLine?,
    next: LyricLine?,
    plainHint: String?,
    showTrans: Boolean,
    modifier: Modifier = Modifier,
) {
    val g = LocalGlass.current
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        if (!prev?.text.isNullOrBlank()) {
            Text(
                prev!!.text,
                color = g.textHint,
                fontSize = 13.sp,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(6.dp))
        }
        Text(
            cur?.text?.takeIf { it.isNotBlank() } ?: plainHint ?: "正在聆听…",
            color = g.accent,
            fontSize = 17.5.sp,
            lineHeight = 24.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        if (showTrans && !cur?.trans.isNullOrBlank()) {
            Spacer(Modifier.height(3.dp))
            Text(
                cur!!.trans!!,
                color = g.textSub,
                fontSize = 12.5.sp,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (!next?.text.isNullOrBlank()) {
            Spacer(Modifier.height(6.dp))
            Text(
                next!!.text,
                color = g.textHint,
                fontSize = 13.sp,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun LockControlsBar(
    song: Song?,
    playing: Boolean,
    posMs: Long,
    durationMs: Long,
    liked: Boolean,
    onLike: () -> Unit,
) {
    val g = LocalGlass.current
    val progress = if (durationMs > 0) (posMs.toFloat() / durationMs).coerceIn(0f, 1f) else 0f
    GlassBox(Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp), strong = true) {
        Column(Modifier.padding(horizontal = 18.dp, vertical = 12.dp)) {
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier.fillMaxWidth().height(3.5.dp).clip(RoundedCornerShape(2.dp)),
                color = g.accent,
                trackColor = g.accent.copy(alpha = 0.20f),
            )
            Spacer(Modifier.height(4.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(formatDuration(posMs), color = g.textHint, fontSize = 10.5.sp)
                Text(formatDuration(durationMs), color = g.textHint, fontSize = 10.5.sp)
            }
            Spacer(Modifier.height(4.dp))
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onLike, enabled = song != null) {
                    Icon(
                        if (liked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        "喜欢",
                        tint = if (liked) g.accent else g.textSub,
                    )
                }
                IconButton(onClick = { AppGraph.player.prev() }) {
                    Icon(Icons.Rounded.SkipPrevious, "上一首", tint = g.text, modifier = Modifier.size(30.dp))
                }
                Box(
                    Modifier
                        .size(54.dp)
                        .clip(CircleShape)
                        .background(g.accent)
                        .bounceClick { AppGraph.player.toggle() },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        "播放/暂停",
                        tint = Color.White,
                        modifier = Modifier.size(30.dp),
                    )
                }
                IconButton(onClick = { AppGraph.player.next() }) {
                    Icon(Icons.Rounded.SkipNext, "下一首", tint = g.text, modifier = Modifier.size(30.dp))
                }
                Spacer(Modifier.size(48.dp))
            }
        }
    }
}
