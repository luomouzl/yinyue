package com.liuli.music.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.liuli.music.AppGraph
import com.liuli.music.data.Quality
import com.liuli.music.data.Song
import com.liuli.music.ui.theme.LocalGlass
import com.liuli.music.ui.theme.LocalLayout
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

@Composable
fun SongRow(
    song: Song,
    modifier: Modifier = Modifier,
    index: Int? = null,
    isCurrent: Boolean = false,
    isPlaying: Boolean = false,
    downloaded: Boolean = false,
    showSource: Boolean = true,
    onMore: (() -> Unit)? = null,
    onClick: () -> Unit,
) {
    val g = LocalGlass.current
    val titleColor by animateColorAsState(if (isCurrent) g.accent else g.text, label = "title")
    val layout = LocalLayout.current
    val spacious = layout.largeTitles
    val qualityFlow = remember(song.key) { AppGraph.sources.resolvedQuality.map { it[song.key] }.distinctUntilChanged() }
    val resolved by qualityFlow.collectAsState(AppGraph.sources.resolvedQuality.value[song.key])
    val targetFlow = remember { AppGraph.settings.state.map { it.playQuality to it.lowDataMode }.distinctUntilChanged() }
    val target by targetFlow.collectAsState(AppGraph.settings.value.let { it.playQuality to it.lowDataMode })
    val q: Quality = resolved ?: remember(song.key, downloaded, target) {
        AppGraph.library.download(song.key)?.quality ?: AppGraph.player.quality()
    }
    val subtitle = remember(song.artist, song.album) {
        listOf(song.artist, song.album).filter { it.isNotBlank() }.joinToString(" - ")
    }
    val rule = g.text.copy(alpha = 0.11f)
    val titleInset = if (index != null) 50.dp else 70.dp
    Row(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(layout.songCoverRadiusDp.dp))
            .background(if (isCurrent) g.accent.copy(alpha = 0.08f) else Color.Transparent)
            .bounceClick(onClick = onClick)
            .then(if (spacious) Modifier.drawWithContent {
                drawContent()
                val y = size.height - 0.25.dp.toPx()
                val start = titleInset.toPx().coerceAtMost(size.width)
                drawLine(rule, Offset(start, y), Offset((size.width - 12.dp.toPx()).coerceAtLeast(start), y), 0.5.dp.toPx())
            } else Modifier)
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (index != null) {
            Box(Modifier.width(30.dp), contentAlignment = Alignment.Center) {
                if (isCurrent) PlayingBars(isPlaying, g.accent)
                else Text("$index", color = g.textHint, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            }
            Spacer(Modifier.width(8.dp))
        } else {
            SongCover(song, if (spacious) 48.dp else 42.dp, shape = RoundedCornerShape(layout.songCoverRadiusDp.dp), px = 150)
            Spacer(Modifier.width(10.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(song.title, color = titleColor, fontSize = if (spacious) 16.sp else 15.sp,
                fontWeight = if (spacious) FontWeight.Normal else FontWeight.Medium,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(3.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                SmallTag(q.label, g.accent)
                OriginBadge(song.origin)
                if (song.vip) SmallTag("VIP", g.textHint)
                if (showSource) SourceBadge(song.source)
                Spacer(Modifier.width(6.dp))
                if (downloaded) Icon(Icons.Rounded.DownloadDone, "已下载", tint = g.accent, modifier = Modifier.padding(end = 3.dp).size(13.dp))
                Text(
                    subtitle,
                    color = if (spacious) g.textSub else g.textHint, fontSize = if (spacious) 13.sp else 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (onMore != null) {
            IconButton(onClick = onMore, modifier = Modifier.size(36.dp)) {
                Icon(if (spacious) Icons.Rounded.MoreHoriz else Icons.Rounded.MoreVert, "更多", tint = g.textHint)
            }
        }
    }
}

/** 正在播放的跳动小柱子 */
@Composable
fun PlayingBars(playing: Boolean, color: Color, modifier: Modifier = Modifier) {
    val transition = if (playing) rememberInfiniteTransition(label = "bars") else null
    val a = transition?.animateFloat(0.3f, 1f, infiniteRepeatable(tween(420), RepeatMode.Reverse), label = "a")
    val b = transition?.animateFloat(1f, 0.35f, infiniteRepeatable(tween(520), RepeatMode.Reverse), label = "b")
    val c = transition?.animateFloat(0.5f, 0.9f, infiniteRepeatable(tween(360), RepeatMode.Reverse), label = "c")
    Canvas(modifier.size(16.dp)) {
        val bw = size.width / 5
        for (i in 0..2) {
            val level = when (i) {
                0 -> a?.value ?: 0.3f
                1 -> b?.value ?: 0.5f
                else -> c?.value ?: 0.3f
            }
            val height = size.height * level
            drawRoundRect(color, Offset(bw * i * 2, size.height - height), Size(bw, height), CornerRadius(bw / 2))
        }
    }
}

/** 列表加载中的占位骨架 */
@Composable
fun SongSkeleton(count: Int = 6) {
    val corner = LocalLayout.current.songCoverRadiusDp.dp
    SkeletonGroup { alpha ->
        Column(Modifier.padding(horizontal = 12.dp)) {
            repeat(count) {
                Row(Modifier.fillMaxWidth().padding(vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                    SkeletonBlock(Modifier.size(42.dp), alpha, corner)
                    Spacer(Modifier.width(10.dp))
                    Column {
                        SkeletonBlock(Modifier.size(154.dp, 12.dp), alpha, 6.dp)
                        Spacer(Modifier.height(8.dp))
                        SkeletonBlock(Modifier.size(96.dp, 10.dp), alpha, 5.dp)
                    }
                }
            }
        }
    }
}
