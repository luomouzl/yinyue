package com.liuli.music.ui.screens

import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.liuli.music.AppGraph
import com.liuli.music.R
import com.liuli.music.data.AppSettings
import com.liuli.music.data.BaseStyle
import com.liuli.music.data.DlState
import com.liuli.music.data.IconKey
import com.liuli.music.data.LibraryRepo
import com.liuli.music.data.UserPlaylist
import com.liuli.music.data.VisualAssets
import com.liuli.music.ui.LocalBottomPad
import com.liuli.music.ui.LocalUi
import com.liuli.music.ui.Routes
import com.liuli.music.ui.components.GlassBox
import com.liuli.music.ui.components.LargeTitlePage
import com.liuli.music.ui.components.NetCover
import com.liuli.music.ui.components.ProfileAvatar
import com.liuli.music.ui.components.SakuraListRow
import com.liuli.music.ui.components.SakuraShelfCard
import com.liuli.music.ui.components.SectionTitle
import com.liuli.music.ui.components.SongCover
import com.liuli.music.ui.components.bounceClick
import com.liuli.music.ui.components.glassFieldColors
import com.liuli.music.ui.theme.LocalGlass
import com.liuli.music.ui.theme.LocalLayout
import java.io.File
import kotlin.math.sin
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

@Composable
fun ProfileScreen() {
    val g = LocalGlass.current
    val ui = LocalUi.current
    val layout = LocalLayout.current
    val cloud = layout.baseStyle == BaseStyle.CLOUD
    val s by AppGraph.settings.state.collectAsState()
    val lib by AppGraph.library.data.collectAsState()
    val listState = rememberLazyListState()
    var editProfile by remember { mutableStateOf(false) }
    var createPl by remember { mutableStateOf(false) }
    var showStats by remember { mutableStateOf(false) }
    val scrollProgress by remember {
        derivedStateOf {
            when {
                listState.firstVisibleItemIndex == 0 -> (listState.firstVisibleItemScrollOffset / 460f).coerceIn(0f, 1f)
                else -> 1f
            }
        }
    }
    val (bgPrimary, bgSecondary) = VisualAssets.profilePair(s.bannerIndex)

    val hours = lib.listenMs / 3_600_000f
    val level = (1 + (hours / 5).toInt()).coerceAtMost(99)
    val liked = lib.playlists.firstOrNull { it.id == LibraryRepo.LIKED_ID }
    val (created, imported) = remember(lib.playlists) {
        lib.playlists.filterNot { it.id == LibraryRepo.LIKED_ID }.partition { it.importedFrom.isBlank() }
    }
    val runningTasks = remember {
        AppGraph.downloads.tasks.map { tasks ->
            tasks.count { it.state == DlState.RUNNING || it.state == DlState.QUEUED }
        }.distinctUntilChanged()
    }
    val running by runningTasks.collectAsState(initial = 0)

    if (layout.largeTitles) {
        SakuraLibrary(
            settings = s,
            playlists = lib.playlists,
            level = level,
            hours = hours,
            likedCount = liked?.songs?.size ?: 0,
            downloadCount = lib.downloads.size,
            running = running,
            onEdit = { editProfile = true },
            onCreate = { createPl = true },
            onStats = { showStats = true },
        )
    } else Box(Modifier.fillMaxSize()) {
        if (!cloud) {
            // 竖屏全屏双图背景：首屏展示主景，随列表滑动平滑渐变切换至同风格第二张深景
            val softBlur = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) Modifier.blur(4.dp) else Modifier

            Image(
                painter = painterResource(bgPrimary),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = 1.04f + scrollProgress * 0.04f
                        scaleY = 1.04f + scrollProgress * 0.04f
                        translationY = -scrollProgress * 42f
                        alpha = (1f - scrollProgress).coerceIn(0f, 1f)
                    },
            )
            Image(
                painter = painterResource(bgSecondary),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .then(softBlur)
                    .graphicsLayer {
                        scaleX = 1.08f - scrollProgress * 0.05f
                        scaleY = 1.08f - scrollProgress * 0.05f
                        translationY = (1f - scrollProgress) * 28f
                        alpha = scrollProgress.coerceIn(0f, 1f)
                    },
            )
            // 随滑动动态变化的渐变通透遮罩：顶部通透展示全屏竖图，中下段柔和渐浓以保证卡片与文字清晰
            Box(
                Modifier.fillMaxSize().background(
                    Brush.verticalGradient(
                        0.00f to g.base.copy(alpha = 0.08f + scrollProgress * 0.30f),
                        0.28f to g.base.copy(alpha = 0.06f + scrollProgress * 0.34f),
                        0.56f to g.base.copy(alpha = 0.42f + scrollProgress * 0.24f),
                        1.00f to g.base.copy(alpha = 0.72f + scrollProgress * 0.14f),
                    )
                )
            )
            FallingPetals(
                Modifier.fillMaxWidth().height(360.dp).graphicsLayer {
                    alpha = (1f - scrollProgress * 0.7f).coerceIn(0.2f, 1f)
                }
            )
        }

        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = LocalBottomPad.current + 16.dp),
        ) {
            item(key = "profile") {
                Column(Modifier.windowInsetsPadding(WindowInsets.statusBars)) {
                    if (!cloud) Spacer(Modifier.height(112.dp))
                    GlassBox(Modifier.padding(horizontal = 16.dp, vertical = 8.dp).fillMaxWidth(), strong = cloud) {
                        Column(Modifier.padding(14.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (cloud) {
                                    ProfileAvatar(s.avatarPath, Modifier.size(60.dp).bounceClick { editProfile = true })
                                } else {
                                    Box(Modifier.bounceClick { editProfile = true }) { Avatar(s.avatarPath, 66) }
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(s.nickname, color = g.text, fontSize = 20.sp, fontWeight = FontWeight.Bold,
                                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(s.signature, color = g.textSub, fontSize = 12.sp,
                                        maxLines = 2, overflow = TextOverflow.Ellipsis)
                                }
                                IconButton(onClick = { editProfile = true }) {
                                    Icon(Icons.Rounded.Edit, "编辑资料", tint = g.textSub, modifier = Modifier.size(19.dp))
                                }
                            }
                            Spacer(Modifier.height(12.dp))
                            Row(
                                Modifier.fillMaxWidth().bounceClick { showStats = true }.padding(vertical = 5.dp),
                                horizontalArrangement = Arrangement.SpaceEvenly,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Stat("Lv.$level", "听歌等级")
                                StatDivider()
                                Stat("%.1f".format(hours), "听歌小时")
                                StatDivider()
                                Stat("${liked?.songs?.size ?: 0}", "喜欢")
                                StatDivider()
                                Stat("${lib.downloads.size}", "已下载")
                            }
                        }
                    }
                }
            }
            item(key = "shortcuts") {
                GlassBox(Modifier.padding(horizontal = 16.dp, vertical = 6.dp).fillMaxWidth(), strong = true) {
                    Column(Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            TextButton(onClick = { ui.navigate(Routes.DOWNLOADS) }) {
                                Text(if (running > 0) "下载任务 ($running)" else "下载任务", color = g.textSub, fontSize = 12.sp)
                            }
                        }
                        Row(Modifier.fillMaxWidth()) {
                            ProfileShortcut("最近播放", IconKey.HISTORY, Icons.Outlined.History, Modifier.weight(1f)) {
                                ui.navigate(Routes.playlist("recent", "all"))
                            }
                            ProfileShortcut("本地下载", IconKey.DOWNLOAD, Icons.Outlined.Download, Modifier.weight(1f)) {
                                ui.navigate(Routes.playlist("downloads", "all"))
                            }
                            ProfileShortcut("导入歌单", IconKey.IMPORT, Icons.Outlined.Link, Modifier.weight(1f)) {
                                ui.navigate(Routes.importRoute())
                            }
                        }
                        Row(Modifier.fillMaxWidth()) {
                            ProfileShortcut("听歌统计", IconKey.CHART, Icons.Outlined.BarChart, Modifier.weight(1f)) { showStats = true }
                            ProfileShortcut("设置", IconKey.SETTINGS, Icons.Outlined.Settings, Modifier.weight(1f)) { ui.navigate(Routes.SETTINGS) }
                            ProfileShortcut("外观", IconKey.RADIO, Icons.Outlined.Palette, Modifier.weight(1f)) { ui.navigate(Routes.APPEARANCE) }
                        }
                    }
                }
            }
            item(key = "liked") {
                val tracks = liked?.songs.orEmpty()
                GlassBox(
                    Modifier.padding(horizontal = 16.dp, vertical = 6.dp).fillMaxWidth()
                        .bounceClick { ui.navigate(Routes.playlist("user", LibraryRepo.LIKED_ID)) },
                    strong = true,
                ) {
                    Row(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier.size(48.dp).clip(RoundedCornerShape(10.dp)).background(
                                Brush.linearGradient(listOf(g.accent.copy(alpha = 0.60f), g.accent)),
                            ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Rounded.Favorite, null, tint = Color.White, modifier = Modifier.size(24.dp))
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text("我喜欢的音乐", color = g.text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                            Text("${tracks.size} 首", color = g.textHint, fontSize = 12.sp)
                        }
                        IconButton(onClick = { AppGraph.player.playList(tracks) }, enabled = tracks.isNotEmpty()) {
                            Icon(Icons.Rounded.PlayArrow, "播放喜欢的音乐",
                                tint = if (tracks.isEmpty()) g.textHint else g.accent)
                        }
                    }
                }
            }
            item(key = "created_title") {
                Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("创建的歌单", color = g.text, fontSize = 17.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    IconButton(onClick = { createPl = true }) { Icon(Icons.Rounded.Add, "新建歌单", tint = g.accent) }
                }
            }
            if (created.isEmpty()) item(key = "created_empty") {
                Text("还没有创建歌单", color = g.textHint, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 16.dp))
            }
            items(created, key = { it.id }) { playlist ->
                PlaylistRow(playlist) { ui.navigate(Routes.playlist("user", playlist.id)) }
            }
            item(key = "imported_title") {
                SectionTitle("导入的歌单", action = "导入") { ui.navigate(Routes.importRoute()) }
            }
            if (imported.isEmpty()) item(key = "imported_empty") {
                Text("还没有导入歌单", color = g.textHint, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 16.dp))
            }
            items(imported, key = { it.id }) { playlist ->
                PlaylistRow(playlist) { ui.navigate(Routes.playlist("user", playlist.id)) }
            }
        }
    }

    if (showStats) {
        AlertDialog(
            onDismissRequest = { showStats = false },
            title = { Text("听歌统计") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("听歌等级 Lv.$level")
                    Text("累计听歌 %.1f 小时".format(hours))
                    Text("最近播放 ${lib.recent.size} 首 · 收藏夹 ${created.size + imported.size} 个")
                    Text("喜欢 ${liked?.songs?.size ?: 0} 首 · 已下载 ${lib.downloads.size} 首")
                }
            },
            confirmButton = { TextButton(onClick = { showStats = false }) { Text("关闭") } },
        )
    }
    if (createPl) {
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { createPl = false },
            title = { Text("新建收藏夹") },
            text = { OutlinedTextField(name, { name = it.take(30) }, singleLine = true, placeholder = { Text("给收藏夹起个名字") }, colors = glassFieldColors()) },
            confirmButton = {
                TextButton(onClick = {
                    AppGraph.library.createPlaylist(name)
                    createPl = false
                }) { Text("创建", color = g.accent) }
            },
            dismissButton = { TextButton(onClick = { createPl = false }) { Text("取消", color = g.textSub) } },
        )
    }
    if (editProfile) EditProfileDialog { editProfile = false }
}

@Composable
private fun SakuraLibrary(
    settings: AppSettings,
    playlists: List<UserPlaylist>,
    level: Int,
    hours: Float,
    likedCount: Int,
    downloadCount: Int,
    running: Int,
    onEdit: () -> Unit,
    onCreate: () -> Unit,
    onStats: () -> Unit,
) {
    val g = LocalGlass.current
    val ui = LocalUi.current
    val state = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val grid = remember(playlists) {
        playlists.filterNot { it.id == LibraryRepo.LIKED_ID }.sortedByDescending { it.createdAt }.chunked(2)
    }
    data class LibraryEntry(val label: String, val icon: ImageVector, val action: () -> Unit)
    val links = listOf(
        LibraryEntry("我喜欢的音乐", Icons.Rounded.FavoriteBorder) { ui.navigate(Routes.playlist("user", LibraryRepo.LIKED_ID)) },
        LibraryEntry("最近播放", Icons.Outlined.History) { ui.navigate(Routes.playlist("recent", "all")) },
        LibraryEntry("本地下载", Icons.Outlined.Download) { ui.navigate(Routes.playlist("downloads", "all")) },
        LibraryEntry("导入歌单", Icons.Outlined.Link) { ui.navigate(Routes.importRoute()) },
        LibraryEntry("听歌统计", Icons.Outlined.BarChart, onStats),
        LibraryEntry("设置", Icons.Outlined.Settings) { ui.navigate(Routes.SETTINGS) },
        LibraryEntry("外观", Icons.Outlined.Palette) { ui.navigate(Routes.APPEARANCE) },
        LibraryEntry(if (running == 0) "下载任务" else "下载任务 ($running)", Icons.Outlined.Download) { ui.navigate(Routes.DOWNLOADS) },
    )
    LargeTitlePage("资料库", state = state, action = {
        TextButton(onClick = onEdit) { Text("编辑资料", color = g.accent, fontSize = 13.sp) }
    }) {
        item(key = "sakura_profile_card") {
            GlassBox(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 8.dp)) {
                Column(Modifier.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        ProfileAvatar(settings.avatarPath, Modifier.size(54.dp).bounceClick(onClick = onEdit))
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(settings.nickname, color = g.text, fontSize = 17.sp, fontWeight = FontWeight.Bold,
                                maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(settings.signature, color = g.textSub, fontSize = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(Modifier.fillMaxWidth().bounceClick(onClick = onStats), horizontalArrangement = Arrangement.SpaceBetween) {
                        Stat("Lv.$level", "等级")
                        Stat("%.1f".format(hours), "听歌小时")
                        Stat("$likedCount", "喜欢")
                        Stat("$downloadCount", "已下载")
                    }
                }
            }
        }
        item(key = "sakura_playlist_link") {
            SakuraListRow("歌单", Icons.Outlined.LibraryMusic) {
                scope.launch { state.animateScrollToItem(3 + links.size) }
            }
        }
        items(links, key = { it.label.substringBefore(" (") }) { link ->
            SakuraListRow(link.label, link.icon, link.action)
        }
        item(key = "sakura_added_title") {
            Row(Modifier.fillMaxWidth().padding(start = 18.dp, end = 6.dp, top = 13.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Text("最近添加", color = g.text, fontSize = 22.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                TextButton(onClick = onCreate) { Text("新建歌单", color = g.accent) }
            }
        }
        if (grid.isEmpty()) item(key = "sakura_added_empty") {
            Text("还没有歌单", color = g.textSub, fontSize = 13.sp, modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp))
        }
        items(grid, key = { "sakura_added:" + it.first().id }) { row ->
            Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 7.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                row.forEach { playlist ->
                    SakuraShelfCard(
                        playlist.name, "${playlist.songs.size} 首",
                        { ui.navigate(Routes.playlist("user", playlist.id)) }, Modifier.weight(1f),
                    ) {
                        NetCover(playlist.coverUrl ?: playlist.songs.firstOrNull()?.coverUrl, playlist.id, Modifier.fillMaxSize())
                    }
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun Avatar(path: String?, sizeDp: Int) {
    val g = LocalGlass.current
    val t = rememberInfiniteTransition(label = "ring")
    val angle by t.animateFloat(0f, 360f, infiniteRepeatable(tween(7000, easing = LinearEasing)), label = "angle")
    Box(Modifier.size((sizeDp + 8).dp), contentAlignment = Alignment.Center) {
        // 柔和青瓷外晕光环
        Box(
            Modifier.fillMaxSize().clip(CircleShape).background(
                Brush.radialGradient(listOf(Color(0x555CE1E6), g.accent.copy(alpha = 0.22f), Color.Transparent))
            )
        )
        Canvas(Modifier.size(sizeDp.dp)) {
            rotate(angle) {
                drawCircle(Brush.sweepGradient(listOf(Color(0xFF5CE1E6), g.accent, Color(0xFFFFD166), Color(0xFFB388FF), Color(0xFF5CE1E6))))
            }
        }
        val fallback = painterResource(R.drawable.avatar_default_celadon)
        AsyncImage(
            model = path?.let { File(it) }, contentDescription = "头像",
            placeholder = fallback, error = fallback, fallback = fallback,
            contentScale = ContentScale.Crop,
            modifier = Modifier.size((sizeDp - 6).dp).clip(CircleShape).border(2.2.dp, g.base, CircleShape),
        )
    }
}

@Composable
private fun StatDivider() {
    val g = LocalGlass.current
    Box(Modifier.width(1.dp).height(24.dp).background(g.border.copy(alpha = 0.45f)))
}

/** 头图上缓缓飘落的花瓣 */
@Composable
private fun FallingPetals(modifier: Modifier) {
    val t = rememberInfiniteTransition(label = "petals")
    val p by t.animateFloat(0f, 1f, infiniteRepeatable(tween(9000, easing = LinearEasing)), label = "p")
    val seeds = remember { List(9) { i -> Triple((i * 0.113f + 0.05f) % 1f, (i * 0.37f) % 1f, 0.6f + (i % 3) * 0.25f) } }
    Canvas(modifier) {
        seeds.forEach { (x0, phase, sc) ->
            val k = (p + phase) % 1f
            val x = size.width * x0 + sin(k * 6.28f * 1.5f) * 18f
            val y = -20f + k * (size.height + 40f)
            val s = 7f * sc
            rotate(k * 360f * sc, Offset(x, y)) {
                drawOval(Color(0xCCFFC0D4), Offset(x - s, y - s * 0.55f), Size(s * 2, s * 1.1f))
            }
        }
    }
}

@Composable
private fun Stat(value: String, label: String) {
    val g = LocalGlass.current
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, color = g.text, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        Text(label, color = g.textHint, fontSize = 11.sp)
    }
}

@Composable
private fun ProfileShortcut(
    label: String,
    key: IconKey,
    icon: ImageVector,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    val g = LocalGlass.current
    val layout = LocalLayout.current
    Column(
        modifier.clip(RoundedCornerShape(8.dp)).bounceClick(onClick = onClick).padding(vertical = 9.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (layout.baseStyle == BaseStyle.CLOUD) {
            Icon(icon, null, tint = g.accent, modifier = Modifier.size(24.dp))
        } else {
            Image(painterResource(VisualAssets.icon(layout.iconPack, key)), null, contentScale = ContentScale.Crop,
                modifier = Modifier.size(28.dp).clip(RoundedCornerShape(8.dp)))
        }
        Spacer(Modifier.height(5.dp))
        Text(label, color = g.textSub, fontSize = 12.sp, maxLines = 1)
    }
}

@Composable
private fun PlaylistRow(p: UserPlaylist, onClick: () -> Unit) {
    val g = LocalGlass.current
    GlassBox(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 5.dp).bounceClick(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
    ) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            val first = p.songs.firstOrNull()
            val corner = RoundedCornerShape(8.dp)
            val cover = p.coverUrl
            if (!cover.isNullOrBlank()) NetCover(cover, p.id, Modifier.size(46.dp).clip(corner), px = 150)
            else if (first != null) SongCover(first, 46.dp, shape = corner, px = 150)
            else Box(Modifier.size(46.dp).clip(corner).background(g.accent.copy(alpha = 0.08f)), contentAlignment = Alignment.Center) {
                Icon(Icons.AutoMirrored.Rounded.QueueMusic, null, tint = g.textSub)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(p.name, color = g.text, fontSize = 15.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    "${p.songs.size} 首" + if (p.importedFrom.isNotBlank()) " · 导入自${p.importedFrom}" else "",
                    color = g.textHint, fontSize = 12.sp,
                )
            }
        }
    }
}

@Composable
private fun EditProfileDialog(onDismiss: () -> Unit) {
    val g = LocalGlass.current
    val ctx = LocalContext.current
    val s = AppGraph.settings.value
    var name by remember { mutableStateOf(s.nickname) }
    var sign by remember { mutableStateOf(s.signature) }
    var banner by remember { mutableStateOf(s.bannerIndex) }
    var avatar by remember { mutableStateOf(s.avatarPath) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            // 复制到 App 私有目录，系统相册里删了也不影响
            runCatching {
                val f = File(ctx.filesDir, "avatar_${System.currentTimeMillis()}.jpg")
                ctx.contentResolver.openInputStream(uri)?.use { input -> f.outputStream().use { input.copyTo(it) } }
                avatar?.let { old -> File(old).takeIf { it.name.startsWith("avatar_") }?.delete() }
                avatar = f.absolutePath
            }
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("编辑个人主页") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.bounceClick { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) { Avatar(avatar, 64) }
                    Spacer(Modifier.width(12.dp))
                    Text("点头像从相册选择", color = g.textHint, fontSize = 12.sp)
                }
                OutlinedTextField(name, { name = it.take(16) }, label = { Text("昵称") }, singleLine = true, colors = glassFieldColors())
                OutlinedTextField(sign, { sign = it.take(40) }, label = { Text("签名") }, singleLine = true, colors = glassFieldColors())
                Text("竖屏全屏双图背景（滑动渐变切换）", color = g.textSub, fontSize = 13.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    VisualAssets.profilePairs.forEachIndexed { i, (topRes, botRes) ->
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .aspectRatio(0.85f)
                                .clip(RoundedCornerShape(10.dp))
                                .border(if (i == banner) 2.dp else 0.8.dp, if (i == banner) g.accent else g.border, RoundedCornerShape(10.dp))
                                .bounceClick { banner = i },
                        ) {
                            Image(painterResource(topRes), null, contentScale = ContentScale.Crop, modifier = Modifier.weight(1f).fillMaxHeight())
                            Image(painterResource(botRes), null, contentScale = ContentScale.Crop, modifier = Modifier.weight(1f).fillMaxHeight())
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                AppGraph.settings.update { it.copy(nickname = name.ifBlank { "琉璃听众" }, signature = sign, bannerIndex = banner, avatarPath = avatar) }
                onDismiss()
            }) { Text("保存", color = g.accent) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消", color = g.textSub) } },
    )
}
