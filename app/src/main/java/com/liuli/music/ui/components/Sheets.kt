package com.liuli.music.ui.components

import android.content.Context
import android.content.Intent
import android.media.AudioManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlaylistPlay
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.ViewCarousel
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.liuli.music.AppGraph
import com.liuli.music.data.CookieAccount
import com.liuli.music.data.LibraryRepo
import com.liuli.music.data.PlayerStyle
import com.liuli.music.data.Quality
import com.liuli.music.data.RepeatMode
import com.liuli.music.data.Song
import com.liuli.music.data.UiPreset
import com.liuli.music.data.source.CookieTestResult
import com.liuli.music.data.source.CookieTester
import com.liuli.music.player.DesktopLyrics
import com.liuli.music.player.EQ_LABELS
import com.liuli.music.player.EqCategory
import com.liuli.music.player.EqPreset
import com.liuli.music.player.EqPresets
import com.liuli.music.ui.LocalUi
import com.liuli.music.ui.SheetReq
import com.liuli.music.ui.WebLoginActivity
import com.liuli.music.ui.theme.Accents
import com.liuli.music.ui.theme.LocalGlass
import com.liuli.music.ui.theme.LocalLayout
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

@Composable
fun SheetHost() {
    val ui = LocalUi.current
    val req = ui.sheet ?: return
    val g = LocalGlass.current
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val dismiss: () -> Unit = {
        scope.launch { state.hide() }.invokeOnCompletion { if (ui.sheet == req) ui.close() }
    }
    ModalBottomSheet(
        onDismissRequest = { ui.close() },
        sheetState = state,
        containerColor = if (g.dark) Color(0xF5161724) else Color(0xF8FFFFFF),
        contentColor = g.text,
        scrimColor = Color.Black.copy(alpha = 0.45f),
        dragHandle = { BottomSheetDefaults.DragHandle(color = g.textHint) },
    ) {
        Box(Modifier.fillMaxWidth()) {
            Column(Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
                when (req) {
                    is SheetReq.SongMenu -> SongMenuSheet(req.song, req.playlistId, dismiss)
                    is SheetReq.AddToPlaylist -> AddToPlaylistSheet(req.songs, dismiss)
                    is SheetReq.Download -> DownloadSheet(req.songs, dismiss)
                    SheetReq.Speed -> SpeedSheet()
                    SheetReq.Volume -> VolumeSheet()
                    SheetReq.Sleep -> SleepSheet(dismiss)
                    SheetReq.Equalizer -> EqualizerSheet()
                    SheetReq.PlayerStyle -> PlayerStyleSheet(dismiss)
                    SheetReq.Queue -> QueueSheet()
                    SheetReq.Lyrics -> LyricsSheet()
                    SheetReq.Quality -> PlayQualitySheet(dismiss)
                    SheetReq.Accounts -> AccountsSheet()
                    SheetReq.UiSwitcher -> UiSwitcherSheet(dismiss)
                    SheetReq.VisualSwitcher -> VisualSwitcherSheet()
                }
            }
            ThemedToastOverlay(
                toast = ui.toastMessage,
                onDismiss = { ui.clearToast(it) },
                modifier = Modifier.align(Alignment.BottomCenter),
                bottomPadding = 16.dp,
            )
        }
    }
}

@Composable
private fun SheetTitle(text: String, sub: String? = null, trailing: @Composable (() -> Unit)? = null) {
    val g = LocalGlass.current
    Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(text, color = g.text, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            if (sub != null) Text(sub, color = g.textHint, fontSize = 12.sp)
        }
        trailing?.invoke()
    }
}

@Composable
private fun ActionRow(icon: ImageVector, label: String, tint: Color? = null, sub: String? = null, onClick: () -> Unit) {
    val g = LocalGlass.current
    Row(
        Modifier.fillMaxWidth().bounceClick(onClick = onClick).padding(horizontal = 20.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = tint ?: g.text, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(16.dp))
        Text(label, color = tint ?: g.text, fontSize = 15.sp, modifier = Modifier.weight(1f))
        if (sub != null) Text(sub, color = g.textHint, fontSize = 12.sp)
    }
}

@Composable
fun AccentSwitch(checked: Boolean, onChange: (Boolean) -> Unit) {
    val g = LocalGlass.current
    Switch(
        checked = checked, onCheckedChange = onChange,
        colors = SwitchDefaults.colors(
            checkedTrackColor = g.accent,
            checkedThumbColor = Color.White,
            uncheckedTrackColor = if (LocalLayout.current.flatSurface) g.text.copy(alpha = 0.14f) else g.glass,
            uncheckedThumbColor = if (LocalLayout.current.flatSurface) g.glassStrong else g.textHint,
            uncheckedBorderColor = if (LocalLayout.current.flatSurface) Color.Transparent else g.border,
        ),
    )
}

@Composable
fun SwitchRow(title: String, sub: String? = null, checked: Boolean, onChange: (Boolean) -> Unit) {
    val g = LocalGlass.current
    Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, color = g.text, fontSize = 15.sp)
            if (sub != null) Text(sub, color = g.textHint, fontSize = 12.sp)
        }
        AccentSwitch(checked, onChange)
    }
}

@Composable
fun accentSlider() = SliderDefaults.colors(
    thumbColor = LocalGlass.current.accent,
    activeTrackColor = LocalGlass.current.accent,
    inactiveTrackColor = LocalGlass.current.glassStrong,
)

@Composable
fun Chip(text: String, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val g = LocalGlass.current
    val bg by animateColorAsState(if (selected) g.accent else g.glass, label = "chip")
    Box(
        modifier
            .clip(RoundedCornerShape(50))
            .background(bg)
            .border(0.6.dp, if (selected) Color.Transparent else g.border, RoundedCornerShape(50))
            .bounceClick(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 7.dp),
    ) {
        Text(text, color = if (selected) Color.White else g.text, fontSize = 13.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal)
    }
}

// ---------------------------------------------------------------- 歌曲菜单

@Composable
private fun SongMenuSheet(song: Song, playlistId: String?, dismiss: () -> Unit) {
    val g = LocalGlass.current
    val ui = LocalUi.current
    val liked by AppGraph.library.likedKeys.collectAsState()
    val downloaded = AppGraph.library.download(song.key)
    Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        SongCover(song, 54.dp, shape = RoundedCornerShape(12.dp))
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(song.title, color = g.text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Row(verticalAlignment = Alignment.CenterVertically) {
                OriginBadge(song.origin)
                SourceBadge(song.source)
                Text(song.artist, color = g.textSub, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
    Spacer(Modifier.height(6.dp))
    ActionRow(Icons.Rounded.PlaylistPlay, "下一首播放") {
        AppGraph.player.playNext(song)
        ui.toast("已添加到下一首")
        dismiss()
    }
    ActionRow(Icons.AutoMirrored.Rounded.QueueMusic, "加入播放队列") {
        AppGraph.player.addToQueue(listOf(song))
        ui.toast("已加入播放队列")
        dismiss()
    }
    val isLiked = song.key in liked
    ActionRow(if (isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder, if (isLiked) "取消喜欢" else "喜欢", tint = if (isLiked) g.accent else null) {
        AppGraph.library.toggleLike(song)
    }
    ActionRow(Icons.AutoMirrored.Rounded.PlaylistAdd, "收藏到收藏夹") { ui.open(SheetReq.AddToPlaylist(listOf(song))) }
    if (downloaded != null) {
        ActionRow(Icons.Rounded.Delete, "删除下载", sub = "${downloaded.quality.label} · ${downloaded.ext.uppercase()}") {
            AppGraph.downloads.delete(downloaded)
            ui.toast("已删除本地文件")
            dismiss()
        }
    } else {
        ActionRow(Icons.Rounded.Download, "下载") { ui.download(listOf(song)) }
    }
    ActionRow(Icons.Rounded.Person, "搜索歌手：${song.firstArtist}") {
        dismiss()
        ui.navigate("search?q=${android.net.Uri.encode(song.firstArtist)}")
    }
    if (playlistId != null && AppGraph.library.playlist(playlistId) != null) {
        ActionRow(Icons.Rounded.Close, "从此收藏夹移除", tint = Color(0xFFFF6B6B)) {
            AppGraph.library.removeFromPlaylist(playlistId, listOf(song.key))
            dismiss()
        }
    }
}

// ---------------------------------------------------------------- 收藏到

@Composable
private fun AddToPlaylistSheet(songs: List<Song>, dismiss: () -> Unit) {
    val g = LocalGlass.current
    val ui = LocalUi.current
    val data by AppGraph.library.data.collectAsState()
    var creating by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    SheetTitle("收藏到收藏夹", "${songs.size} 首歌曲")
    if (creating) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = name, onValueChange = { name = it.take(30) }, singleLine = true,
                placeholder = { Text("收藏夹名称", color = g.textHint) },
                modifier = Modifier.weight(1f),
                colors = glassFieldColors(),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = {
                    AppGraph.library.createPlaylist(name, songs = songs)
                    ui.toast("已创建并收藏")
                    dismiss()
                }),
            )
            IconButton(onClick = {
                AppGraph.library.createPlaylist(name, songs = songs)
                ui.toast("已创建并收藏")
                dismiss()
            }) { Icon(Icons.Rounded.Check, "确定", tint = g.accent) }
        }
    } else {
        ActionRow(Icons.Rounded.Add, "新建收藏夹", tint = g.accent) { creating = true }
    }
    LazyColumn(Modifier.heightIn(max = 420.dp)) {
        items(data.playlists, key = { it.id }) { p ->
            Row(
                Modifier.fillMaxWidth().bounceClick {
                    AppGraph.library.addToPlaylist(p.id, songs)
                    ui.toast("已收藏到「${p.name}」")
                    dismiss()
                }.padding(horizontal = 20.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val first = p.songs.firstOrNull()
                if (first != null) SongCover(first, 48.dp, shape = RoundedCornerShape(10.dp))
                else Box(Modifier.size(48.dp).clip(RoundedCornerShape(10.dp)).background(g.accent.copy(alpha = 0.3f)), contentAlignment = Alignment.Center) {
                    Icon(if (p.id == LibraryRepo.LIKED_ID) Icons.Rounded.Favorite else Icons.AutoMirrored.Rounded.QueueMusic, null, tint = Color.White)
                }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(p.name, color = g.text, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("${p.songs.size} 首", color = g.textHint, fontSize = 12.sp)
                }
            }
        }
    }
}

@Composable
fun glassFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = LocalGlass.current.accent,
    unfocusedBorderColor = LocalGlass.current.border,
    focusedTextColor = LocalGlass.current.text,
    unfocusedTextColor = LocalGlass.current.text,
    cursorColor = LocalGlass.current.accent,
)

// ---------------------------------------------------------------- 下载音质

@Composable
private fun DownloadSheet(songs: List<Song>, dismiss: () -> Unit) {
    val g = LocalGlass.current
    val ui = LocalUi.current
    val settings by AppGraph.settings.state.collectAsState()
    SheetTitle("选择下载音质", "${songs.size} 首 · 按实际拿到的音质保存为对应格式")
    Quality.entries.forEach { q ->
        val selected = q == settings.downloadQuality
        Row(
            Modifier.fillMaxWidth().bounceClick {
                AppGraph.settings.update { it.copy(downloadQuality = q) }
                val n = AppGraph.downloads.enqueue(songs, q)
                ui.toast(if (n == 0) "这些歌已经下载过啦" else "已加入下载：$n 首（${q.label}）")
                dismiss()
            }.padding(horizontal = 20.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(q.label, color = if (selected) g.accent else g.text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.width(8.dp))
                    SmallTag(".${q.defaultExt}", if (q.rank >= Quality.LOSSLESS.rank) Color(0xFFFFB020) else g.textSub)
                }
                Text(q.desc, color = g.textHint, fontSize = 12.sp)
            }
            if (selected) Icon(Icons.Rounded.Check, null, tint = g.accent)
        }
    }
    Text(
        "提示：VIP / 无版权歌曲会自动去其它平台找免费版本；平台给不了所选音质时自动降一档，并按真实格式命名（不会把 mp3 改名成 flac）。",
        color = g.textHint, fontSize = 11.5.sp, modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
    )
    SwitchRow("每次下载都询问音质", checked = settings.askQualityOnDownload) { v -> AppGraph.settings.update { it.copy(askQualityOnDownload = v) } }
}

// ---------------------------------------------------------------- 倍速

@Composable
private fun SpeedSheet() {
    val g = LocalGlass.current
    val speed by AppGraph.player.speed.collectAsState()
    val settings by AppGraph.settings.state.collectAsState()
    SheetTitle("播放速度", "%.2fx".format(speed))
    LazyRow(contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(listOf(0.5f, 0.75f, 0.9f, 1f, 1.1f, 1.25f, 1.5f, 2f)) { s ->
            Chip("${s}x", kotlin.math.abs(speed - s) < 0.01f) { AppGraph.player.setSpeed(s) }
        }
    }
    Slider(
        value = speed, onValueChange = { AppGraph.player.setSpeed((it * 20).roundToInt() / 20f) },
        valueRange = 0.5f..3f, colors = accentSlider(),
        modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
    )
    SwitchRow("记住倍速", "下次打开 App 继续使用这个速度", settings.rememberSpeed) { v ->
        AppGraph.settings.update { it.copy(rememberSpeed = v, speed = speed) }
    }
    Text("变速不变调，听播客、学英语、跟唱都很好用", color = g.textHint, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 20.dp))
}

// ---------------------------------------------------------------- 音量

@Composable
private fun VolumeSheet() {
    val g = LocalGlass.current
    val ctx = LocalContext.current
    val am = remember { ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    val max = remember { am.getStreamMaxVolume(AudioManager.STREAM_MUSIC) }
    var vol by remember { mutableIntStateOf(am.getStreamVolume(AudioManager.STREAM_MUSIC)) }
    SheetTitle("音量", "${(vol * 100f / max).roundToInt()}%")
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = {
            vol = 0
            am.setStreamVolume(AudioManager.STREAM_MUSIC, 0, 0)
        }) { Icon(Icons.AutoMirrored.Rounded.VolumeOff, "静音", tint = g.textSub) }
        Slider(
            value = vol.toFloat(),
            onValueChange = {
                vol = it.roundToInt()
                am.setStreamVolume(AudioManager.STREAM_MUSIC, vol, 0)
            },
            valueRange = 0f..max.toFloat(), steps = (max - 1).coerceAtLeast(0),
            colors = accentSlider(), modifier = Modifier.weight(1f),
        )
        Icon(Icons.AutoMirrored.Rounded.VolumeUp, null, tint = g.textSub, modifier = Modifier.padding(horizontal = 12.dp))
    }
    Text("调节的是系统媒体音量，与音量键同步", color = g.textHint, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 20.dp))
}

// ---------------------------------------------------------------- 定时关闭

@Composable
private fun SleepSheet(dismiss: () -> Unit) {
    val g = LocalGlass.current
    val left by AppGraph.player.sleepLeft.collectAsState()
    var afterSong by remember { mutableStateOf(true) }
    var custom by remember { mutableFloatStateOf(25f) }
    SheetTitle("定时关闭", left?.let { "剩余 %d:%02d".format(it / 60000, it / 1000 % 60) } ?: "未开启") {
        if (left != null) Text(
            "取消定时", color = Color(0xFFFF6B6B), fontSize = 13.sp,
            modifier = Modifier.bounceClick { AppGraph.player.cancelSleep() }.padding(8.dp),
        )
    }
    LazyRow(contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(listOf(10, 15, 20, 30, 45, 60, 90, 120)) { m ->
            Chip("$m 分钟", false) {
                AppGraph.player.startSleep(m, afterSong)
                dismiss()
            }
        }
    }
    Spacer(Modifier.height(10.dp))
    Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("自定义", color = g.text, fontSize = 14.sp)
        Slider(value = custom, onValueChange = { custom = it }, valueRange = 1f..180f, colors = accentSlider(), modifier = Modifier.weight(1f).padding(horizontal = 10.dp))
        Chip("${custom.roundToInt()} 分", true) {
            AppGraph.player.startSleep(custom.roundToInt(), afterSong)
            dismiss()
        }
    }
    SwitchRow("播完整首歌再停", "到时间后不会把歌掐断", afterSong) { afterSong = it }
}

// ---------------------------------------------------------------- 均衡器

@Composable
private fun EqualizerSheet() {
    val g = LocalGlass.current
    val s by AppGraph.settings.state.collectAsState()
    // 点击类别再展开：默认全部收起保持整洁，点击某一类别卡片展开该类预设/调节器
    var expandedSection by remember { mutableStateOf<String?>(null) }
    fun save(enabled: Boolean = s.eqEnabled, preset: String = s.eqPreset, gains: List<Float> = s.eqGains, preamp: Float = s.eqPreamp) {
        AppGraph.settings.update { it.copy(eqEnabled = enabled, eqPreset = preset, eqGains = gains, eqPreamp = preamp) }
        AppGraph.player.applyEq()
    }
    val current = EqPresets.byId(s.eqPreset)
    val isCustom = s.eqPreset == "custom" || current == null
    val activeCategoryTag = when {
        !s.eqEnabled -> "已关闭"
        isCustom -> "自定义均衡"
        else -> "${current.category.label} · ${current.name}"
    }
    SheetTitle("均衡器", activeCategoryTag) {
        AccentSwitch(s.eqEnabled) { save(enabled = it) }
    }
    Text(
        if (!s.eqEnabled) "点击下方分类展开选择调音，优先推荐「音质提升」类。"
        else current?.desc ?: "当前使用手动微调的 10 段参量均衡与前级增益",
        color = g.textHint,
        fontSize = 12.sp,
        modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp),
    )

    Column(
        Modifier
            .fillMaxWidth()
            .heightIn(max = 540.dp)
            .verticalScroll(rememberScrollState())
            .padding(bottom = 8.dp),
    ) {
        // 1. 优先展示：音质提升类（点击展开）
        EqCategoryCard(
            icon = Icons.Rounded.HighQuality,
            title = EqCategory.ENHANCE.label,
            badge = "优先推荐",
            subtitle = EqCategory.ENHANCE.subtitle,
            activeStatus = if (s.eqEnabled && current?.category == EqCategory.ENHANCE) current.name else "${EqPresets.enhanceList.size} 项",
            highlighted = s.eqEnabled && current?.category == EqCategory.ENHANCE,
            expanded = expandedSection == "enhance",
            onToggle = { expandedSection = if (expandedSection == "enhance") null else "enhance" },
            presets = EqPresets.enhanceList,
            selectedId = if (s.eqEnabled) s.eqPreset else null,
            onSelect = { p -> save(enabled = true, preset = p.id, gains = p.gains, preamp = p.preamp) },
        )

        // 2. 风格化音质类（点击展开）
        EqCategoryCard(
            icon = Icons.Rounded.AutoAwesome,
            title = EqCategory.STYLE.label,
            badge = null,
            subtitle = EqCategory.STYLE.subtitle,
            activeStatus = if (s.eqEnabled && current?.category == EqCategory.STYLE) current.name else "${EqPresets.styleList.size} 项",
            highlighted = s.eqEnabled && current?.category == EqCategory.STYLE,
            expanded = expandedSection == "style",
            onToggle = { expandedSection = if (expandedSection == "style") null else "style" },
            presets = EqPresets.styleList,
            selectedId = if (s.eqEnabled) s.eqPreset else null,
            onSelect = { p -> save(enabled = true, preset = p.id, gains = p.gains, preamp = p.preamp) },
        )

        // 3. 专门的自定义均衡调节入口（点击展开 10 段滑块与前级）
        val showCustom = expandedSection == "custom"
        GlassBox(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 5.dp),
            shape = RoundedCornerShape(16.dp),
        ) {
            Column {
                Row(
                    Modifier.fillMaxWidth()
                        .bounceClick { expandedSection = if (showCustom) null else "custom" }
                        .padding(horizontal = 14.dp, vertical = 13.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        Modifier.size(34.dp).clip(RoundedCornerShape(10.dp))
                            .background(g.accent.copy(alpha = if (s.eqEnabled && isCustom) 0.22f else 0.12f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.Tune, null, tint = g.accent, modifier = Modifier.size(19.dp))
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text("自定义均衡调节", color = g.text, fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold)
                        Text(
                            if (showCustom) "点击收起 10 段参量与前级滑块" else "展开手动微调 10 段频点与前级增益",
                            color = g.textHint, fontSize = 11.5.sp,
                        )
                    }
                    Text(
                        if (s.eqEnabled && isCustom) "使用中" else "10 段",
                        color = if (s.eqEnabled && isCustom) g.accent else g.textHint,
                        fontSize = 11.5.sp,
                        fontWeight = if (s.eqEnabled && isCustom) FontWeight.SemiBold else FontWeight.Normal,
                    )
                    Spacer(Modifier.width(4.dp))
                    Icon(
                        if (showCustom) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        null,
                        tint = g.textHint,
                    )
                }
                AnimatedVisibility(
                    visible = showCustom,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut(),
                ) {
                    Column(Modifier.padding(bottom = 10.dp)) {
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("10 段参量均衡（dB）", color = g.textHint, fontSize = 11.5.sp, modifier = Modifier.weight(1f))
                            Chip("重置归零", false) {
                                save(enabled = true, preset = "custom", gains = List(10) { 0f }, preamp = 0f)
                            }
                        }
                        EQ_LABELS.forEachIndexed { i, label ->
                            val v = s.eqGains.getOrElse(i) { 0f }
                            Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(label, color = g.textSub, fontSize = 12.sp, modifier = Modifier.width(36.dp))
                                Slider(
                                    value = v,
                                    onValueChange = { nv ->
                                        val list = s.eqGains.toMutableList().also { while (it.size < 10) it.add(0f) }
                                        list[i] = (nv * 2).roundToInt() / 2f
                                        save(enabled = true, preset = "custom", gains = list)
                                    },
                                    valueRange = -12f..12f, colors = accentSlider(), modifier = Modifier.weight(1f).height(30.dp),
                                )
                                Text("%+.1f".format(v), color = g.textSub, fontSize = 11.sp, modifier = Modifier.width(40.dp))
                            }
                        }
                        Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("前级", color = g.textSub, fontSize = 12.sp, modifier = Modifier.width(36.dp))
                            Slider(
                                value = s.eqPreamp,
                                onValueChange = { save(enabled = true, preset = "custom", preamp = (it * 2).roundToInt() / 2f) },
                                valueRange = -12f..6f, colors = accentSlider(), modifier = Modifier.weight(1f),
                            )
                            Text("%+.1f".format(s.eqPreamp), color = g.textSub, fontSize = 11.sp, modifier = Modifier.width(40.dp))
                        }
                        Text(
                            "自研 10 段双二阶滤波，不依赖手机系统音效，所有机型听感一致。",
                            color = g.textHint, fontSize = 11.sp, modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EqCategoryCard(
    icon: ImageVector,
    title: String,
    badge: String?,
    subtitle: String,
    activeStatus: String,
    highlighted: Boolean,
    expanded: Boolean,
    onToggle: () -> Unit,
    presets: List<EqPreset>,
    selectedId: String?,
    onSelect: (EqPreset) -> Unit,
) {
    val g = LocalGlass.current
    val activeInGroup = presets.firstOrNull { it.id == selectedId }
    GlassBox(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 5.dp),
        shape = RoundedCornerShape(16.dp),
    ) {
        Column {
            Row(
                Modifier.fillMaxWidth()
                    .bounceClick(onClick = onToggle)
                    .padding(horizontal = 14.dp, vertical = 13.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier.size(34.dp).clip(RoundedCornerShape(10.dp))
                        .background(g.accent.copy(alpha = if (highlighted) 0.22f else 0.12f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(icon, null, tint = g.accent, modifier = Modifier.size(19.dp))
                }
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(title, color = g.text, fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold)
                        if (badge != null) {
                            Spacer(Modifier.width(6.dp))
                            Box(
                                Modifier.clip(RoundedCornerShape(50))
                                    .background(g.accent.copy(alpha = 0.16f))
                                    .padding(horizontal = 7.dp, vertical = 1.5.dp),
                            ) {
                                Text(badge, color = g.accent, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                    Text(subtitle, color = g.textHint, fontSize = 11.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Spacer(Modifier.width(6.dp))
                Text(
                    activeStatus,
                    color = if (highlighted) g.accent else g.textHint,
                    fontSize = 11.5.sp,
                    fontWeight = if (highlighted) FontWeight.SemiBold else FontWeight.Normal,
                )
                Spacer(Modifier.width(4.dp))
                Icon(
                    if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    null,
                    tint = g.textHint,
                )
            }
            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut(),
            ) {
                Column(Modifier.padding(start = 14.dp, end = 14.dp, bottom = 12.dp)) {
                    WrapRow {
                        presets.forEach { p ->
                            Chip(p.name, p.id == selectedId) { onSelect(p) }
                        }
                    }
                    if (activeInGroup != null) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "当前效果：${activeInGroup.desc}",
                            color = g.accent,
                            fontSize = 11.5.sp,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun UiSwitcherSheet(dismiss: () -> Unit) {
    val g = LocalGlass.current
    val ui = LocalUi.current
    val s by AppGraph.settings.state.collectAsState()
    Column(
        Modifier
            .fillMaxWidth()
            .heightIn(max = 520.dp)
            .verticalScroll(rememberScrollState())
    ) {
        SheetTitle("一键快捷切换主题", "点一下立即生效")
    Text(
        "插画主题会同步切换对应的双图背景。",
        color = g.textHint, fontSize = 11.sp, modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp),
    )
    UiPreset.featured.forEach { p ->
        val sel = !s.uiCustomized && s.uiPreset == p
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(if (sel) g.accent.copy(alpha = 0.15f) else g.glass)
                .bounceClick {
                    AppGraph.settings.update { p.applyTo(it) }
                    ui.toast("已切换「${p.label}」")
                    dismiss()
                }
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(34.dp).clip(CircleShape).background(Accents.getOrElse(p.accentIndex) { Accents[0] }.color))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(p.label, color = if (sel) g.accent else g.text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Text(p.desc, color = g.textHint, fontSize = 11.sp)
            }
            if (sel) Icon(Icons.Rounded.Check, null, tint = g.accent)
        }
    }
    Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun VisualSwitcherSheet() {
    val g = LocalGlass.current
    val ui = LocalUi.current
    val ctx = LocalContext.current
    val s by AppGraph.settings.state.collectAsState()
    Column(
        Modifier.fillMaxWidth().heightIn(max = 560.dp).verticalScroll(rememberScrollState())
    ) {
        SheetTitle("图标 / 背景 / 软件图标", "一键切换，立即生效")
        Text("功能图标包", color = g.accent, fontSize = 13.sp, modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp))
        WrapRow(Modifier.padding(horizontal = 16.dp)) {
            com.liuli.music.data.IconPack.entries.forEach { ip ->
                Chip(ip.label, s.ui.iconPack == ip) {
                    AppGraph.settings.update { st -> st.copy(ui = st.ui.copy(iconPack = ip), uiCustomized = true) }
                    ui.toast("功能图标：「${ip.label}」")
                }
            }
        }
        Text("个人页竖屏全屏双图背景", color = g.accent, fontSize = 13.sp, modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp))
        WrapRow(Modifier.padding(horizontal = 16.dp)) {
            listOf("暖咖小猫", "晴空晨曦", "海蓝鲸语", "奶油小熊", "灰白涂鸦猫").forEachIndexed { i, n ->
                Chip(n, s.bannerIndex == i) {
                    AppGraph.settings.update { st -> st.copy(bannerIndex = i, uiCustomized = true) }
                    ui.toast("全屏背景：「$n」")
                }
            }
        }
        Text("软件图标（桌面入口）", color = g.accent, fontSize = 13.sp, modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
            com.liuli.music.data.AppIconPack.entries.forEach { ip ->
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.bounceClick {
                        AppGraph.settings.update { st -> st.copy(appIcon = ip) }
                        com.liuli.music.data.LauncherIcon.apply(ctx, ip)
                        ui.toast("软件图标：「${ip.label}」（桌面稍后刷新）")
                    }.padding(6.dp),
                ) {
                    androidx.compose.foundation.Image(
                        painter = androidx.compose.ui.res.painterResource(com.liuli.music.data.VisualAssets.appIcon(ip)),
                        contentDescription = ip.label,
                        modifier = Modifier.size(52.dp).clip(RoundedCornerShape(12.dp)),
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(ip.label, color = if (s.appIcon == ip) g.accent else g.textSub, fontSize = 10.sp)
                }
            }
        }
        Text("切换软件图标会更新桌面入口；部分桌面需要返回主屏刷新一次。", color = g.textHint, fontSize = 11.sp, modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp))
        Spacer(Modifier.height(12.dp))
    }
}

// ---------------------------------------------------------------- 播放器样式

@Composable
private fun PlayerStyleSheet(dismiss: () -> Unit) {
    val g = LocalGlass.current
    val s by AppGraph.settings.state.collectAsState()
    SheetTitle("播放器样式", "共 ${PlayerStyle.entries.size} 套，点选即刻切换")
    Column(
        Modifier
            .fillMaxWidth()
            .heightIn(max = 520.dp)
            .verticalScroll(rememberScrollState())
            .padding(bottom = 10.dp),
    ) {
        PlayerStyle.entries.forEach { st ->
            val sel = st == s.playerStyle
            val icon = when (st) {
                PlayerStyle.VINYL -> Icons.Rounded.Album
                PlayerStyle.CARD, PlayerStyle.ARTWORK -> Icons.Rounded.Image
                PlayerStyle.PULSE -> Icons.Rounded.GraphicEq
                PlayerStyle.CASSETTE -> Icons.Rounded.Radio
                PlayerStyle.CD_CASE -> Icons.Rounded.Album
                PlayerStyle.WAVEFORM -> Icons.Rounded.Equalizer
                PlayerStyle.POSTER -> Icons.Rounded.ViewCarousel
                PlayerStyle.LYRIC -> Icons.Rounded.Subtitles
            }
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(if (sel) g.accent.copy(alpha = 0.15f) else g.glass)
                    .bounceClick {
                        AppGraph.settings.update { it.copy(playerStyle = st, uiCustomized = true) }
                        dismiss()
                    }
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier.size(36.dp).clip(RoundedCornerShape(11.dp))
                        .background(if (sel) g.accent.copy(alpha = 0.22f) else g.glassStrong),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(icon, null, tint = if (sel) g.accent else g.textSub, modifier = Modifier.size(20.dp))
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(st.label, color = if (sel) g.accent else g.text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    Text(st.desc, color = g.textHint, fontSize = 11.5.sp)
                }
                if (sel) Icon(Icons.Rounded.Check, null, tint = g.accent)
            }
        }
    }
}

// ---------------------------------------------------------------- 播放队列

@Composable
private fun QueueSheet() {
    val g = LocalGlass.current
    val queue by AppGraph.player.queue.collectAsState()
    val index by AppGraph.player.index.collectAsState()
    val playing by AppGraph.player.isPlaying.collectAsState()
    val repeat by AppGraph.player.repeat.collectAsState()
    val qualityMap by AppGraph.sources.resolvedQuality.collectAsState()
    val listState = rememberLazyListState()
    LaunchedEffect(Unit) { if (index > 2) listState.scrollToItem(index - 2) }
    SheetTitle("当前播放", "${queue.size} 首") {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Row(
                Modifier.clip(RoundedCornerShape(50)).background(g.glass).bounceClick { AppGraph.player.cycleRepeat() }.padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(repeatIcon(repeat), null, tint = g.text, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(repeat.label, color = g.text, fontSize = 12.sp)
            }
            IconButton(onClick = { AppGraph.player.clearQueue() }) { Icon(Icons.Rounded.DeleteSweep, "清空", tint = g.textSub) }
        }
    }
    LazyColumn(state = listState, modifier = Modifier.heightIn(max = 480.dp)) {
        itemsIndexed(queue, key = { i, s -> "$i-${s.key}" }) { i, song ->
            Row(
                Modifier.fillMaxWidth().bounceClick { AppGraph.player.playAt(i) }.padding(start = 20.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (i == index) {
                    PlayingBars(playing, g.accent)
                    Spacer(Modifier.width(10.dp))
                }
                Text(
                    song.title, color = if (i == index) g.accent else g.text, fontSize = 14.sp, maxLines = 1,
                    overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false),
                )
                Text(" · ${song.artist}", color = g.textHint, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                // 播放过的用实际音质，下载过的用本地音质，其余显示当前目标音质：每首歌都有标注
                SmallTag((qualityMap[song.key] ?: AppGraph.library.download(song.key)?.quality ?: AppGraph.player.quality()).label, g.accent)
                IconButton(onClick = { AppGraph.player.removeAt(i) }, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Rounded.Close, "移除", tint = g.textHint, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

fun repeatIcon(mode: RepeatMode): ImageVector = when (mode) {
    RepeatMode.LIST -> Icons.Rounded.Repeat
    RepeatMode.ONE -> Icons.Rounded.RepeatOne
    RepeatMode.SHUFFLE -> Icons.Rounded.Shuffle
}

// ---------------------------------------------------------------- 歌词 / 桌面歌词锁定

@Composable
private fun LyricsSheet() {
    val g = LocalGlass.current
    val ctx = LocalContext.current
    val ui = LocalUi.current
    val s by AppGraph.settings.state.collectAsState()
    SheetTitle("歌词设置")
    SwitchRow("桌面歌词", "切到后台时在屏幕上显示歌词（需要悬浮窗权限）", s.desktopLyrics) { v ->
        if (v && !DesktopLyrics.canDraw(ctx)) {
            ui.toast("请允许“显示在其他应用上层”，返回后再打开开关")
            ctx.startActivity(DesktopLyrics.permissionIntent(ctx))
        } else {
            AppGraph.settings.update { it.copy(desktopLyrics = v) }
        }
    }
    SwitchRow("锁定桌面歌词", "锁定后歌词不响应触摸，点击直接穿透到下面", s.desktopLyricsLocked) { v ->
        AppGraph.settings.update { it.copy(desktopLyricsLocked = v) }
    }
    Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("桌面歌词颜色", color = g.text, fontSize = 15.sp, modifier = Modifier.weight(1f))
        DesktopLyrics.colors.forEachIndexed { i, c ->
            Box(
                Modifier.padding(start = 8.dp).size(24.dp).clip(CircleShape).background(Color(c))
                    .border(if (i == s.desktopLyricsColor) 2.dp else 0.dp, g.text, CircleShape)
                    .bounceClick { AppGraph.settings.update { it.copy(desktopLyricsColor = i) } },
            )
        }
    }
    SwitchRow("显示翻译", "外语歌显示中文翻译", s.showTranslation) { v -> AppGraph.settings.update { it.copy(showTranslation = v) } }
    Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("播放页歌词字号", color = g.text, fontSize = 15.sp)
        Slider(
            value = s.lyricFontSp.toFloat(), onValueChange = { v -> AppGraph.settings.update { it.copy(lyricFontSp = v.roundToInt()) } },
            valueRange = 13f..26f, colors = accentSlider(), modifier = Modifier.weight(1f).padding(horizontal = 10.dp),
        )
        Text("${s.lyricFontSp}", color = g.textSub, fontSize = 13.sp)
    }
}

// ---------------------------------------------------------------- 在线播放音质

@Composable
private fun PlayQualitySheet(dismiss: () -> Unit) {
    val g = LocalGlass.current
    val s by AppGraph.settings.state.collectAsState()
    SheetTitle("在线播放音质", "切换后从下一首开始生效")
    Quality.entries.forEach { q ->
        val sel = q == s.playQuality
        Row(
            Modifier.fillMaxWidth().bounceClick {
                AppGraph.settings.update { it.copy(playQuality = q, playQualityCustomized = true) }
                dismiss()
            }.padding(horizontal = 20.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(q.label, color = if (sel) g.accent else g.text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Text(q.desc, color = g.textHint, fontSize = 12.sp)
            }
            if (sel) Icon(Icons.Rounded.Check, null, tint = g.accent)
        }
    }
    SwitchRow("省流模式", "使用移动数据时自动切到标准音质", s.lowDataMode) { v -> AppGraph.settings.update { it.copy(lowDataMode = v) } }
    Text(
        "默认使用最高音质 Hi-Res；平台拿不到 Hi-Res 时自动向下回退，并在播放器下方标注实际音质。手动改过音质后尊重你的选择。",
        color = g.textHint, fontSize = 11.sp, modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
    )
}

// ---------------------------------------------------------------- 账号登录（Cookie 账号池）

@Composable
private fun AccountsSheet() {
    val g = LocalGlass.current
    val ui = LocalUi.current
    val ctx = LocalContext.current
    val accounts by AppGraph.accounts.state.collectAsState()
    val scope = rememberCoroutineScope()

    val platforms = listOf(
        Triple("netease", "网易云音乐", "MUSIC_U=xxx; __csrf=xxx; ..."),
        Triple("qq", "QQ音乐", "uin=o123456; skey=xxx; ..."),
        Triple("kugou", "酷狗音乐", "kg_mid=xxx; ..."),
        Triple("kuwo", "酷我音乐", "kwmid=xxx; ..."),
        Triple("bilibili", "B站音乐", "SESSDATA=xxx; ..."),
    )

    // 点哪个第三方源就展开哪个账号池（同时只开一个）
    var expanded by remember { mutableStateOf("") }
    // 每个平台一份「待添加」输入
    val drafts = remember { mutableStateMapOf<String, String>() }
    // 测试中的标记：key = 账号 id 或 "<platform>_draft"
    val testing = remember { mutableStateMapOf<String, Boolean>() }

    fun mask(c: String): String {
        val t = c.trim()
        return if (t.length <= 14) t.take(8) else t.take(8) + "…" + t.takeLast(6)
    }

    fun statusColor(st: String): Color = when {
        st.startsWith("可用") || st.startsWith("通道可用") -> Color(0xFF7BE495)
        st == "未测试" -> g.textHint
        else -> Color(0xFFFF8080)
    }

    fun runTest(
        key: String,
        label: String,
        cookie: String,
        acc: CookieAccount?,
        after: (CookieTestResult) -> Unit = {},
    ) {
        if (cookie.isBlank()) {
            ui.toast("请先粘贴 $label 的 Cookie")
            return
        }
        val mark = acc?.id ?: (key + "_draft")
        if (testing[mark] == true) return
        scope.launch {
            testing[mark] = true
            val r = CookieTester.test(key, cookie)
            testing[mark] = false
            if (acc != null) {
                AppGraph.accounts.setStatus(key, acc.id, if (r.ok) "可用" else r.title)
            }
            ui.toast("$label：${r.title} — ${r.detail}")
            after(r)
        }
    }

    SheetTitle("账号与登录", "账号池 · 网页验证码登录 / 粘贴 Cookie，一键测试可用性")

    Column(
        Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp),
    ) {
        Text(
            "可以直接点「网页验证码登录」，在 App 内打开平台官方登录页完成短信验证码 / 扫码；登录成功后点右上角「保存登录」。" +
                "也可以继续用浏览器/客户端登录后粘贴整行 Cookie。点平台卡片展开账号池，可保存多个账号、切换当前生效、逐条测试。Cookie 只存本机。",
            color = g.textHint, fontSize = 12.sp, lineHeight = 18.sp,
            modifier = Modifier.padding(vertical = 8.dp),
        )

        platforms.forEach { (key, label, placeholder) ->
            val pool = accounts.pool(key)
            val actId = accounts.activeId(key)
            val open = expanded == key
            val draft = drafts[key] ?: ""

            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(vertical = 6.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(g.glass.copy(alpha = g.glass.alpha * 1.4f))
                    .border(1.dp, g.border, RoundedCornerShape(16.dp))
                    .padding(14.dp),
            ) {
                // 卡头：点击展开 / 收起账号池
                Row(
                    Modifier
                        .fillMaxWidth()
                        .bounceClick { expanded = if (open) "" else key },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            label,
                            color = if (pool.isNotEmpty()) g.accent else g.text,
                            fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
                        )
                        val cur = pool.firstOrNull { it.id == actId }
                        Text(
                            if (pool.isEmpty()) "0 个账号 · 未登录"
                            else "${pool.size} 个账号 · 当前：${cur?.label ?: "无"}",
                            color = g.textHint, fontSize = 11.5.sp,
                        )
                    }
                    Icon(
                        if (open) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = if (open) "收起" else "展开",
                        tint = g.textHint,
                    )
                }

                if (open) {
                    Spacer(Modifier.height(10.dp))

                    // ---- 账号池列表 ----
                    if (pool.isEmpty()) {
                        Text(
                            "账号池为空，先在下面粘贴一个 Cookie 添加。",
                            color = g.textHint, fontSize = 12.sp,
                            modifier = Modifier.padding(vertical = 4.dp),
                        )
                    } else {
                        pool.forEach { acc ->
                            val isActive = acc.id == actId
                            val busy = testing[acc.id] == true
                            Column(
                                Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 6.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (isActive) g.accent.copy(alpha = 0.12f) else Color.Transparent)
                                    .border(
                                        1.dp,
                                        if (isActive) g.accent.copy(alpha = 0.5f) else g.border.copy(alpha = 0.4f),
                                        RoundedCornerShape(12.dp),
                                    )
                                    .padding(10.dp),
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        acc.label,
                                        color = g.text, fontSize = 13.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.weight(1f),
                                    )
                                    if (isActive) Text("当前生效", color = g.accent, fontSize = 11.sp)
                                }
                                Text(
                                    mask(acc.cookie),
                                    color = g.textHint, fontSize = 11.sp,
                                    modifier = Modifier.padding(top = 2.dp),
                                )
                                Text(
                                    if (busy) "测试中…" else acc.status,
                                    color = if (busy) g.textHint else statusColor(acc.status),
                                    fontSize = 11.sp,
                                    modifier = Modifier.padding(top = 2.dp),
                                )
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = Modifier.padding(top = 6.dp),
                                ) {
                                    androidx.compose.material3.TextButton(
                                        enabled = !busy,
                                        onClick = { runTest(key, label, acc.cookie, acc) },
                                    ) { Text(if (busy) "测试中…" else "一键测试", fontSize = 12.sp) }
                                    if (!isActive) {
                                        androidx.compose.material3.TextButton(
                                            onClick = {
                                                AppGraph.accounts.activate(key, acc.id)
                                                ui.toast("$label 已切换到 ${acc.label}")
                                            },
                                        ) { Text("设为当前", fontSize = 12.sp) }
                                    }
                                    androidx.compose.material3.TextButton(
                                        onClick = {
                                            AppGraph.accounts.remove(key, acc.id)
                                            ui.toast("$label 已删除 ${acc.label}")
                                        },
                                    ) { Text("删除", fontSize = 12.sp, color = Color(0xFFFF6B6B)) }
                                }
                            }
                        }
                    }

                    Row(
                        Modifier.fillMaxWidth().padding(top = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        androidx.compose.material3.Button(
                            onClick = {
                                ctx.startActivity(
                                    Intent(ctx, WebLoginActivity::class.java)
                                        .putExtra("platform", key),
                                )
                            },
                        ) { Text("网页验证码登录", fontSize = 12.sp) }
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "在官方页面完成短信验证码/扫码，登录后回本页保存。",
                            color = g.textHint, fontSize = 11.sp, lineHeight = 16.sp,
                            modifier = Modifier.weight(1f),
                        )
                    }

                    Spacer(Modifier.height(8.dp))

                    // ---- 新增 Cookie：输入框 + 旁边的一键测试 ----
                    Text("添加新 Cookie", color = g.text, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(top = 4.dp),
                    ) {
                        OutlinedTextField(
                            value = draft,
                            onValueChange = { drafts[key] = it },
                            placeholder = { Text(placeholder, color = g.textHint, fontSize = 11.sp) },
                            colors = glassFieldColors(),
                            modifier = Modifier.weight(1f),
                            maxLines = 3,
                        )
                        androidx.compose.material3.Button(
                            enabled = testing[key + "_draft"] != true,
                            onClick = { runTest(key, label, draft, null) },
                        ) { Text(if (testing[key + "_draft"] == true) "测试中…" else "一键测试", fontSize = 12.sp) }
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(top = 6.dp),
                    ) {
                        androidx.compose.material3.Button(
                            onClick = {
                                if (draft.isBlank()) {
                                    ui.toast("请先粘贴 Cookie")
                                } else {
                                    val a = AppGraph.accounts.add(key, draft)
                                    drafts[key] = ""
                                    ui.toast("$label 已添加 ${a.label}")
                                }
                            },
                        ) { Text("添加", fontSize = 12.sp) }
                        androidx.compose.material3.TextButton(
                            enabled = testing[key + "_draft"] != true,
                            onClick = {
                                runTest(key, label, draft, null) { r ->
                                    if (draft.isNotBlank()) {
                                        val a = AppGraph.accounts.add(key, draft)
                                        AppGraph.accounts.setStatus(key, a.id, if (r.ok) "可用" else r.title)
                                        drafts[key] = ""
                                    }
                                }
                            },
                        ) { Text("测试并添加", fontSize = 12.sp) }
                    }
                }
            }
        }

        Text(
            "测试说明：网易云用 weapi 账号接口真判登录态（含黑胶VIP）；QQ 用 GetLoginUserInfo 判登录；" +
                "酷狗 / 酷我无公开用户信息接口，用真实搜索通道 + Cookie 关键字段判定，最终以试听 VIP 歌曲为准。",
            color = g.textHint, fontSize = 11.5.sp, lineHeight = 17.sp,
            modifier = Modifier.padding(vertical = 12.dp),
        )
        Spacer(Modifier.navigationBarsPadding())
    }
}
