package com.liuli.music.ui.screens

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.liuli.music.AppGraph
import com.liuli.music.data.DlState
import com.liuli.music.data.DownloadTask
import com.liuli.music.ui.LocalBottomPad
import com.liuli.music.ui.LocalUi
import com.liuli.music.ui.Routes
import com.liuli.music.ui.components.EmptyHint
import com.liuli.music.ui.components.GlassBox
import com.liuli.music.ui.components.SmallTag
import com.liuli.music.ui.components.SongCover
import com.liuli.music.ui.components.bounceClick
import com.liuli.music.ui.theme.LocalGlass

@Composable
fun DownloadsScreen() {
    val g = LocalGlass.current
    val ui = LocalUi.current
    val tasks by AppGraph.downloads.tasks.collectAsState()
    val lib by AppGraph.library.data.collectAsState()
    Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars)) {
        Row(Modifier.padding(horizontal = 4.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { ui.nav.popBackStack() }) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "返回", tint = g.text) }
            Text("下载任务", color = g.text, fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            IconButton(onClick = { AppGraph.downloads.clearFinished() }) { Icon(Icons.Rounded.DeleteSweep, "清除已结束", tint = g.textSub) }
        }
        LazyColumn(contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = LocalBottomPad.current + 24.dp)) {
            item(key = "local") {
                GlassBox(Modifier.fillMaxWidth().bounceClick { ui.navigate(Routes.playlist("downloads", "all")) }) {
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.FolderOpen, null, tint = g.accent)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text("本地下载收藏夹", color = g.text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                            Text("已下载 ${lib.downloads.size} 首 · 音乐/琉璃音乐", color = g.textHint, fontSize = 12.sp)
                        }
                        Text("查看 ›", color = g.textSub, fontSize = 12.sp)
                    }
                }
                Spacer(Modifier.height(12.dp))
            }
            if (tasks.isEmpty()) item(key = "empty") { EmptyHint("暂时没有下载任务") }
            items(tasks.asReversed(), key = { it.id }) { t -> TaskRow(t) }
        }
    }
}

@Composable
private fun TaskRow(t: DownloadTask) {
    val g = LocalGlass.current
    val progress by animateFloatAsState(t.progress, label = "p")
    Column(Modifier.fillMaxWidth().padding(vertical = 6.dp).animateContentSize()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SongCover(t.song, 44.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(t.song.title, color = g.text, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SmallTag(t.quality.label, g.accent)
                    val stateColor = when (t.state) {
                        DlState.DONE -> Color(0xFF3DD68C)
                        DlState.FAILED -> Color(0xFFFF6B6B)
                        else -> g.textSub
                    }
                    Text(
                        when (t.state) {
                            DlState.RUNNING -> "下载中 ${(t.progress * 100).toInt()}%"
                            DlState.DONE -> "完成 · ${t.result ?: ""}"
                            DlState.FAILED -> t.error ?: "失败"
                            DlState.QUEUED -> "排队中"
                        },
                        color = stateColor, fontSize = 11.sp, maxLines = 2, overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            when (t.state) {
                DlState.FAILED -> IconButton(onClick = { AppGraph.downloads.retry(t.id) }) { Icon(Icons.Rounded.Refresh, "重试", tint = g.text) }
                DlState.DONE -> Unit
                else -> IconButton(onClick = { AppGraph.downloads.cancel(t.id) }) { Icon(Icons.Rounded.Close, "取消", tint = g.textHint) }
            }
        }
        if (t.state == DlState.RUNNING || t.state == DlState.QUEUED) {
            Spacer(Modifier.height(6.dp))
            Box(Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(50)).background(g.glassStrong)) {
                Box(
                    Modifier.fillMaxWidth(progress.coerceIn(0f, 1f)).height(4.dp).clip(RoundedCornerShape(50))
                        .background(Brush.horizontalGradient(listOf(g.accentSoft, g.accent))),
                )
            }
        }
    }
}

