package com.liuli.music.ui.screens

import android.database.ContentObserver
import android.media.AudioManager
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.liuli.music.AppGraph
import com.liuli.music.data.LyricState
import com.liuli.music.data.Quality
import com.liuli.music.data.Song
import com.liuli.music.ui.LocalUi
import com.liuli.music.ui.SheetReq
import com.liuli.music.ui.components.ArtworkBackdrop
import com.liuli.music.ui.components.SongCover
import com.liuli.music.ui.components.bounceClick
import com.liuli.music.ui.theme.LocalGlass
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

@Composable
internal fun SakuraNowPlaying(
    song: Song,
    playing: Boolean,
    buffering: Boolean,
    duration: Long,
    position: State<Long>,
    quality: Quality,
    liked: Boolean,
    lyricsMode: Boolean,
    toolsOpen: Boolean,
    onClose: () -> Unit,
    onToggleLyrics: () -> Unit,
    onToolsChange: (Boolean) -> Unit,
    artwork: @Composable () -> Unit,
    lyrics: @Composable () -> Unit,
    tools: @Composable () -> Unit,
) {
    val g = LocalGlass.current
    val ui = LocalUi.current
    Box(Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { } }) {
        ArtworkBackdrop(song)
        Column(
            Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars)
                .windowInsetsPadding(WindowInsets.navigationBars),
        ) {
            Box(
                Modifier.fillMaxWidth().height(36.dp).dismissOnDownSwipe(onClose).bounceClick(onClick = onClose)
                    .semantics { contentDescription = "收起播放器" },
                contentAlignment = Alignment.Center,
            ) {
                Spacer(Modifier.size(width = 38.dp, height = 5.dp).clip(CircleShape).background(Color(0x88FFFFFF)))
            }

            Box(
                Modifier.fillMaxWidth().weight(1f).clipToBounds().then(
                    if (lyricsMode) Modifier else Modifier.dismissOnDownSwipe(onClose)
                        .bounceClick(onClick = onToggleLyrics),
                ),
                contentAlignment = Alignment.Center,
            ) {
                if (lyricsMode) lyrics() else artwork()
            }

            Row(Modifier.fillMaxWidth().padding(start = 24.dp, end = 14.dp, top = 7.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(song.title, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(song.artist, color = g.textSub, fontSize = 18.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.bounceClick(enabled = song.firstArtist.isNotBlank()) {
                            ui.navigate("search?q=" + Uri.encode(song.firstArtist))
                        })
                }
                IconButton(onClick = { AppGraph.library.toggleLike(song) }, modifier = Modifier.size(44.dp)) {
                    Icon(if (liked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        if (liked) "取消喜欢" else "喜欢", tint = if (liked) g.accent else Color.White)
                }
                IconButton(onClick = { onToolsChange(!toolsOpen) }, modifier = Modifier.size(40.dp)
                    .clip(CircleShape).background(Color(0x26FFFFFF))) {
                    Icon(Icons.Rounded.MoreHoriz, "快捷工具箱", tint = Color.White)
                }
            }

            PlayerTimeline(duration, position, 4.dp, quality)

            Row(
                Modifier.fillMaxWidth().padding(horizontal = 26.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TransportButton(Icons.Rounded.SkipPrevious, "上一首", 32.dp) { AppGraph.player.prev() }
                TransportButton(
                    if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    if (playing) "暂停" else "播放", 46.dp, buffering,
                ) { AppGraph.player.toggle() }
                TransportButton(Icons.Rounded.SkipNext, "下一首", 32.dp) { AppGraph.player.next() }
            }

            MediaVolumeSlider()

            Row(
                Modifier.fillMaxWidth().padding(horizontal = 24.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val lyricLabel = if (lyricsMode) "封面" else "歌词"
                IconButton(onClick = onToggleLyrics, modifier = Modifier.semantics { contentDescription = lyricLabel }) {
                    LyricBubble(if (lyricsMode) g.accent else g.textSub)
                }
                IconButton(onClick = { ui.open(SheetReq.PlayerStyle) }) {
                    Icon(Icons.Rounded.Style, "播放器样式", tint = g.textSub)
                }
                IconButton(onClick = { ui.open(SheetReq.Queue) }) {
                    Icon(Icons.AutoMirrored.Rounded.QueueMusic, "播放队列", tint = g.textSub)
                }
            }
        }
        AnimatedVisibility(
            visible = toolsOpen, modifier = Modifier.align(Alignment.BottomCenter),
            enter = slideInVertically { it / 3 } + fadeIn(), exit = slideOutVertically { it / 3 } + fadeOut(),
        ) {
            Column(
                Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.navigationBars).padding(8.dp)
                    .clip(RoundedCornerShape(18.dp)).background(Color(0xFE22222A)).padding(vertical = 7.dp),
            ) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("快捷操作", color = Color.White, fontSize = 15.sp, modifier = Modifier.weight(1f))
                    IconButton(onClick = { onToolsChange(false) }, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.Rounded.Close, "关闭工具箱", tint = g.textSub)
                    }
                }
                tools()
            }
        }
    }
}

@Composable
private fun LyricBubble(color: Color) {
    Canvas(Modifier.size(23.dp)) {
        val w = size.width
        val h = size.height
        val stroke = 1.5.dp.toPx()
        drawRoundRect(color, Offset(w * 0.10f, h * 0.18f), Size(w * 0.80f, h * 0.59f),
            CornerRadius(4.dp.toPx()), style = Stroke(stroke))
        drawLine(color, Offset(w * 0.31f, h * 0.76f), Offset(w * 0.21f, h * 0.90f), stroke, StrokeCap.Round)
        drawLine(color, Offset(w * 0.30f, h * 0.41f), Offset(w * 0.70f, h * 0.41f), stroke, StrokeCap.Round)
        drawLine(color, Offset(w * 0.30f, h * 0.55f), Offset(w * 0.59f, h * 0.55f), stroke, StrokeCap.Round)
    }
}

@Composable
private fun Modifier.dismissOnDownSwipe(onClose: () -> Unit): Modifier {
    val close by rememberUpdatedState(onClose)
    return pointerInput(Unit) {
        var drag = 0f
        val threshold = 58.dp.toPx()
        detectVerticalDragGestures(
            onDragStart = { drag = 0f },
            onDragEnd = { if (drag > threshold) close() },
            onDragCancel = { drag = 0f },
        ) { _, delta -> drag += delta }
    }
}

@Composable
internal fun SakuraArtworkCover(song: Song, playing: Boolean, modifier: Modifier = Modifier) {
    val scale by animateFloatAsState(
        targetValue = if (playing) 1f else 0.82f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 210f),
        label = "artwork_scale",
    )
    BoxWithConstraints(modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        val side = minOf(maxWidth * 0.84f, (maxHeight - 12.dp).coerceAtLeast(0.dp), 420.dp)
        if (side > 0.dp) {
            val shape = RoundedCornerShape(10.dp)
            SongCover(song, side, shape = shape, px = 700,
                modifier = Modifier.graphicsLayer { scaleX = scale; scaleY = scale }.shadow(13.dp, shape))
        }
    }
}

@Composable
private fun TransportButton(icon: ImageVector, label: String, iconSize: Dp, buffering: Boolean = false, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val highlight by animateFloatAsState(if (pressed) 0.20f else 0f, tween(if (pressed) 80 else 190), label = "transport")
    IconButton(
        onClick = onClick, interactionSource = source,
        modifier = Modifier.size(62.dp).clip(CircleShape).background(Color.White.copy(alpha = highlight)),
    ) {
        if (buffering) CircularProgressIndicator(Modifier.size(28.dp), color = Color.White, strokeWidth = 2.dp)
        else Icon(icon, label, tint = Color.White, modifier = Modifier.size(iconSize))
    }
}

@Composable
private fun MediaVolumeSlider() {
    val context = LocalContext.current
    val manager = remember(context) { context.getSystemService(AudioManager::class.java) } ?: return
    val stream = AudioManager.STREAM_MUSIC
    val maximum = remember(manager) { manager.getStreamMaxVolume(stream).coerceAtLeast(1) }
    var volume by remember(manager) { mutableIntStateOf(manager.getStreamVolume(stream)) }
    fun syncVolume() {
        volume = manager.getStreamVolume(stream).coerceIn(0, maximum)
    }
    DisposableEffect(context, manager) {
        val resolver = context.contentResolver
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) = syncVolume()
        }
        val registered = runCatching { resolver.registerContentObserver(Settings.System.CONTENT_URI, true, observer) }.isSuccess
        onDispose {
            if (registered) resolver.unregisterContentObserver(observer)
        }
    }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { syncVolume() }
    Row(
        Modifier.fillMaxWidth().height(42.dp).padding(horizontal = 23.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(9.dp),
    ) {
        Icon(Icons.AutoMirrored.Rounded.VolumeUp, null, tint = Color.White.copy(alpha = 0.58f), modifier = Modifier.size(14.dp))
        Slider(
            value = volume.toFloat(),
            onValueChange = {
                val next = it.roundToInt()
                if (next != volume) {
                    runCatching { manager.setStreamVolume(stream, next, 0) }
                    syncVolume()
                }
            },
            modifier = Modifier.weight(1f),
            valueRange = 0f..maximum.toFloat(),
            colors = SliderDefaults.colors(
                thumbColor = Color.White,
                activeTrackColor = Color.White.copy(alpha = 0.78f),
                inactiveTrackColor = Color.White.copy(alpha = 0.24f),
            ),
        )
        Icon(Icons.AutoMirrored.Rounded.VolumeUp, null, tint = Color.White.copy(alpha = 0.72f), modifier = Modifier.size(19.dp))
    }
}

@Composable
internal fun SakuraLyrics(state: LyricState, position: State<Long>, showTranslation: Boolean, onSeek: (Long) -> Unit) {
    if (state.loading || state.lines.isEmpty()) {
        Box(Modifier.fillMaxSize().padding(horizontal = 24.dp), contentAlignment = Alignment.CenterStart) {
            Text(if (state.loading) "歌词加载中…" else "暂无歌词", color = Color(0xA6FFFFFF),
                fontSize = 25.sp, fontWeight = FontWeight.Bold)
        }
        return
    }
    val index by remember(state, position) {
        derivedStateOf { if (state.plainText) -1 else state.indexAt(position.value).coerceAtLeast(0) }
    }
    val listState = rememberLazyListState()
    val dragging by listState.interactionSource.collectIsDraggedAsState()
    var holdScroll by remember(state.songKey) { mutableStateOf(false) }
    LaunchedEffect(dragging, state.songKey) {
        if (dragging) {
            holdScroll = true
        } else if (holdScroll) {
            delay(2_300)
            holdScroll = false
        }
    }
    LaunchedEffect(index, dragging, holdScroll, state.songKey) {
        if (!dragging && !holdScroll && index in state.lines.indices) listState.animateScrollToItem(index)
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val upperThird = maxHeight / 3f
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            state = listState,
            contentPadding = PaddingValues(
                start = 24.dp, end = 24.dp, top = if (state.plainText) 12.dp else upperThird,
                bottom = if (state.plainText) 12.dp else maxHeight - upperThird,
            ),
        ) {
            itemsIndexed(state.lines, key = { i, line -> "$i-${line.timeMs}" }) { i, line ->
                val active = i == index && !state.plainText
                val opacity = when {
                    active -> 1f
                    state.plainText -> 0.82f
                    else -> (0.48f - 0.08f * abs(i - index)).coerceIn(0.13f, 0.40f)
                }
                val alpha by animateFloatAsState(opacity, tween(230), label = "lyric_opacity")
                Column(
                    Modifier.fillMaxWidth().then(
                        if (state.plainText) Modifier else Modifier.bounceClick { onSeek(line.timeMs) },
                    ).padding(vertical = 9.dp).graphicsLayer { this.alpha = alpha },
                ) {
                    Text(line.text, color = Color.White, fontSize = 28.sp, lineHeight = 35.sp, fontWeight = FontWeight.Bold)
                    val translation = line.trans
                    if (showTranslation && !translation.isNullOrBlank()) {
                        Text(translation, color = Color.White.copy(alpha = 0.77f), fontSize = 15.sp, lineHeight = 20.sp,
                            modifier = Modifier.padding(top = 2.dp))
                    }
                }
            }
        }
    }
}
