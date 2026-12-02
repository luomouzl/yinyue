package com.liuli.music.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.liuli.music.AppGraph
import com.liuli.music.data.ImportedPlaylist
import com.liuli.music.data.Source
import com.liuli.music.ui.LocalBottomPad
import com.liuli.music.ui.LocalUi
import com.liuli.music.ui.Routes
import com.liuli.music.ui.components.GlassBox
import com.liuli.music.ui.components.NetCover
import com.liuli.music.ui.components.SongRow
import com.liuli.music.ui.components.SourceBadge
import com.liuli.music.ui.components.bounceClick
import com.liuli.music.ui.components.glassFieldColors
import com.liuli.music.ui.theme.LocalGlass
import kotlinx.coroutines.launch

@Composable
fun ImportScreen(initialLink: String) {
    val g = LocalGlass.current
    val ui = LocalUi.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    var text by rememberSaveable { mutableStateOf(initialLink) }
    var parsing by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<ImportedPlaylist?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var name by remember { mutableStateOf("") }

    fun parse() {
        if (text.isBlank() || parsing) return
        parsing = true
        error = null
        result = null
        scope.launch {
            try {
                val r = AppGraph.sources.importFromShare(text)
                result = r
                name = r.name
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                error = e.message ?: "解析失败"
            } finally {
                parsing = false
            }
        }
    }
    LaunchedEffect(Unit) { if (initialLink.isNotBlank()) parse() }

    Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars)) {
        Row(Modifier.padding(horizontal = 4.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { ui.nav.popBackStack() }) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "返回", tint = g.text) }
            Text("导入歌单", color = g.text, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        }
        LazyColumn(contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = LocalBottomPad.current + 24.dp)) {
            item(key = "input") {
                GlassBox(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp)) {
                        Text("粘贴分享链接或整段分享文字", color = g.text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(
                            value = text, onValueChange = { text = it },
                            placeholder = { Text("例如：分享XXX创建的歌单「…」https://…", color = g.textHint, fontSize = 13.sp) },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 90.dp),
                            colors = glassFieldColors(),
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Row(
                                Modifier.clip(RoundedCornerShape(50)).background(g.glassStrong).bounceClick {
                                    clipboard.getText()?.text?.let { text = it }
                                }.padding(horizontal = 14.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(Icons.Rounded.ContentPaste, null, tint = g.text, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("粘贴", color = g.text, fontSize = 13.sp)
                            }
                            Row(
                                Modifier.weight(1f).clip(RoundedCornerShape(50)).background(g.accent).bounceClick { parse() }
                                    .padding(vertical = 9.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                if (parsing) CircularProgressIndicator(Modifier.size(16.dp), color = Color.White, strokeWidth = 2.dp)
                                else Text("解析歌单", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
            }
            item(key = "state") {
                AnimatedContent(Triple(result != null, error, parsing), transitionSpec = { fadeIn() togetherWith fadeOut() }, label = "imp") { (hasResult, err, busy) ->
                    when {
                        busy -> Tip("正在解析链接并拉取全部歌曲，大歌单可能要十几秒…")
                        err != null -> Tip("解析失败：$err", Color(0xFFFF7A7A))
                        !hasResult -> SupportedPlatforms()
                        else -> Unit
                    }
                }
            }
            result?.let { r ->
                item(key = "preview") {
                    GlassBox(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(14.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                NetCover(r.coverUrl ?: r.songs.firstOrNull()?.coverUrl, r.name, Modifier.size(72.dp).clip(RoundedCornerShape(14.dp)))
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        SourceBadge(r.source)
                                        Text("共 ${r.songs.size} 首", color = g.textSub, fontSize = 12.sp)
                                    }
                                    OutlinedTextField(name, { name = it.take(30) }, singleLine = true, label = { Text("收藏夹名称") }, colors = glassFieldColors())
                                }
                            }
                            if (r.source == Source.QISHUI) {
                                Tip("汽水音乐没有公开播放接口：歌曲会在播放 / 下载时自动匹配到其它平台的同名歌曲。")
                            }
                            Spacer(Modifier.height(10.dp))
                            Row(
                                Modifier.fillMaxWidth().clip(RoundedCornerShape(50)).background(g.accent).bounceClick {
                                    val id = AppGraph.library.createPlaylist(name.ifBlank { r.name }, "", r.songs, r.coverUrl, from = r.source.label)
                                    ui.toast("已导入 ${r.songs.size} 首")
                                    ui.nav.popBackStack()
                                    ui.navigate(Routes.playlist("user", id))
                                }.padding(vertical = 11.dp),
                                horizontalArrangement = Arrangement.Center,
                            ) { Text("保存为我的收藏夹", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold) }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                }
                itemsIndexed(r.songs.take(100), key = { i, s -> "$i${s.key}" }) { i, s ->
                    SongRow(s, index = i + 1) { AppGraph.player.playList(r.songs, i) }
                }
                if (r.songs.size > 100) item(key = "moreTip") { Tip("预览前 100 首，保存后可查看全部 ${r.songs.size} 首") }
            }
        }
    }
}

@Composable
private fun Tip(text: String, color: Color? = null) {
    val g = LocalGlass.current
    Text(text, color = color ?: g.textHint, fontSize = 12.sp, lineHeight = 18.sp, modifier = Modifier.padding(vertical = 8.dp))
}

@Composable
private fun SupportedPlatforms() {
    val g = LocalGlass.current
    val rows = listOf(
        Source.NETEASE to "歌单页 → 分享 → 复制链接（163cn.tv 短链也可以）",
        Source.QQ to "歌单页 → 分享 → 复制链接",
        Source.KUGOU to "歌单页 → 分享 → 复制链接",
        Source.KUWO to "歌单页 → 分享 → 复制链接",
        Source.BILIBILI to "视频 / 多P 音乐合集页 → 分享 → 复制 BV 链接",
        Source.FIVESING to "5sing 歌单页 → 复制链接",
        Source.QIANQIAN to "千千音乐歌单页 → 复制链接",
        Source.MIGU to "咪咕音乐歌单页 → 复制链接",
        Source.QISHUI to "歌单页 → 分享 → 复制链接（播放时自动匹配其它平台）",
    )
    GlassBox(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("支持的平台", color = g.text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            rows.forEach { (s, how) ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SourceBadge(s)
                    Text(how, color = g.textSub, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
            Text("也可以在其它音乐 App 里直接“分享 → 琉璃音乐”，会自动打开这个页面。", color = g.textHint, fontSize = 11.sp)
        }
    }
}
