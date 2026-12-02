package com.liuli.music.ui.screens

import android.content.Intent
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.LibraryAdd
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.liuli.music.AppGraph
import com.liuli.music.data.Catalog
import com.liuli.music.data.LibraryRepo
import com.liuli.music.data.PlaylistInfo
import com.liuli.music.data.Song
import com.liuli.music.data.runCatchingNetwork
import com.liuli.music.ui.LocalBottomPad
import com.liuli.music.ui.LocalUi
import com.liuli.music.ui.SheetReq
import com.liuli.music.ui.components.EmptyHint
import com.liuli.music.ui.components.NetCover
import com.liuli.music.ui.components.PlayCountBadge
import com.liuli.music.ui.components.SmallTag
import com.liuli.music.ui.components.SongRow
import com.liuli.music.ui.components.SongSkeleton
import com.liuli.music.ui.components.bounceClick
import com.liuli.music.ui.components.frostedColor
import com.liuli.music.ui.components.glassFieldColors
import com.liuli.music.ui.theme.LocalGlass
import com.liuli.music.ui.theme.LocalLayout
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** 远程歌单（网易云歌单 / 风格推荐）：先拿全部 id，滚动到底部再分批拉详情，每批 50 首 */
class RemotePlaylistVM(private val kind: String, private val id: String) : ViewModel() {
    var title by mutableStateOf("")
        private set
    var desc by mutableStateOf("")
        private set
    var cover by mutableStateOf<String?>(null)
        private set
    var creator by mutableStateOf("")
        private set
    var playCount by mutableStateOf(0L)
        private set
    var songs by mutableStateOf<List<Song>>(emptyList())
        private set
    var total by mutableIntStateOf(0)
        private set
    var loading by mutableStateOf(false)
        private set
    var errorMsg by mutableStateOf<String?>(null)
        private set
    private var ids = emptyList<String>()
    var nextOffset by mutableIntStateOf(0)
        private set
    private val requests = Mutex()

    init {
        load()
    }

    val hasMore: Boolean get() = kind == "netease" && nextOffset < total

    fun load(force: Boolean = false) = request {
        when (kind) {
            "style" -> {
                val style = Catalog.style(id) ?: error("未知风格")
                title = style.name
                desc = style.slogan
                if (!force) {
                    AppGraph.home.cachedStyle(id)?.takeIf { it.isNotEmpty() }?.let {
                        songs = it.distinctBy(Song::key)
                        total = songs.size
                    }
                }
                val fresh = AppGraph.home.loadStyle(style, force)
                if (fresh.isNotEmpty()) {
                    songs = fresh.distinctBy(Song::key)
                    total = songs.size
                }
            }
            "album" -> {
                val (info, tracks) = AppGraph.sources.netease.album(id)
                setInfo(info)
                songs = tracks.distinctBy(Song::key)
                total = songs.size
            }
            else -> {
                val (info, trackIds) = AppGraph.sources.netease.playlistMeta(id)
                setInfo(info)
                ids = trackIds
                total = trackIds.size
                nextOffset = 0
                songs = emptyList()
                appendPage()
            }
        }
    }

    fun loadMore() {
        if (hasMore) request { appendPage() }
    }

    private fun request(block: suspend () -> Unit) {
        if (loading) return
        loading = true
        errorMsg = null
        viewModelScope.launch {
            try {
                requests.withLock { block() }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                errorMsg = e.message ?: "加载失败"
            } finally {
                loading = false
            }
        }
    }

    private fun setInfo(info: PlaylistInfo) {
        title = info.name
        desc = info.desc
        cover = info.coverUrl
        creator = info.creator
        playCount = info.playCount
    }

    private suspend fun appendPage() {
        val requested = ids.drop(nextOffset).take(50)
        if (requested.isEmpty()) return
        val returned = AppGraph.sources.netease.songDetails(requested)
        songs = (songs + returned).distinctBy(Song::key)
        nextOffset += requested.size
    }

    suspend fun allSongs(): List<Song> = requests.withLock {
        if (hasMore) {
            val remaining = ids.drop(nextOffset)
            val returned = AppGraph.sources.netease.songDetails(remaining)
            songs = (songs + returned).distinctBy(Song::key)
            nextOffset += remaining.size
        }
        songs
    }

    suspend fun saveAll(): Int {
        val tracks = allSongs()
        if (tracks.isNotEmpty()) {
            val from = if (kind == "album") "网易云专辑" else "网易云歌单"
            AppGraph.library.createPlaylist(title, desc.take(80), tracks, cover, from = from)
        }
        return tracks.size
    }
}

@Composable
fun PlaylistScreen(kind: String, id: String) {
    val g = LocalGlass.current
    val ui = LocalUi.current
    val context = LocalContext.current
    val lib by AppGraph.library.data.collectAsState()
    val daily by AppGraph.home.daily.collectAsState()
    val current by AppGraph.player.current.collectAsState()
    val playing by AppGraph.player.isPlaying.collectAsState()
    val downloadedKeys by AppGraph.library.downloadedKeys.collectAsState()
    val remote: RemotePlaylistVM? = if (kind == "netease" || kind == "style" || kind == "album") {
        viewModel(key = "pl_$kind/$id") { RemotePlaylistVM(kind, id) }
    } else null
    val scope = rememberCoroutineScope()
    var editing by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var showDescription by remember { mutableStateOf(false) }
    var batch by remember(kind, id) { mutableStateOf(false) }
    var selected by remember(kind, id) { mutableStateOf<Set<String>>(emptySet()) }
    var actionBusy by remember(kind, id) { mutableStateOf(false) }

    fun closeBatch() {
        selected = emptySet()
        batch = false
    }
    BackHandler(enabled = batch) { closeBatch() }

    val userPl = if (kind == "user") lib.playlists.firstOrNull { it.id == id } else null
    val title: String
    val desc: String
    var coverUrl: String? = null
    val songs: List<Song>
    when (kind) {
        "user" -> {
            title = userPl?.name ?: "收藏夹"
            desc = userPl?.desc?.ifBlank { null } ?: (if (userPl?.importedFrom?.isNotBlank() == true) "导入自 ${userPl.importedFrom}" else "我的收藏夹")
            songs = userPl?.songs ?: emptyList()
            coverUrl = userPl?.coverUrl
        }
        "daily" -> {
            title = "每日推荐"
            desc = daily?.basedOn ?: "正在为你挑选…"
            songs = daily?.songs ?: emptyList()
        }
        "downloads" -> {
            title = "本地下载"
            desc = "下载完成的歌曲都在这里，离线也能听"
            songs = lib.downloads.map { it.song }
        }
        "recent" -> {
            title = "最近播放"
            desc = "最近听过的 ${lib.recent.size} 首"
            songs = lib.recent
        }
        else -> {
            title = remote?.title ?: ""
            desc = remote?.desc ?: ""
            songs = remote?.songs ?: emptyList()
            coverUrl = remote?.cover
        }
    }
    val total = remote?.total ?: songs.size
    val trackSource = when (kind) {
        "netease" -> "网易云音乐 · 歌单"
        "album" -> "网易云音乐 · 专辑"
        "style" -> "琉璃音乐 · 风格电台"
        "daily" -> "琉璃音乐 · 每日推荐"
        "user" -> userPl?.importedFrom?.takeIf { it.isNotBlank() } ?: "我的收藏夹"
        else -> "琉璃音乐"
    }
    val artwork = coverUrl ?: songs.firstOrNull()?.coverUrl
    val styleArt = if (kind == "style") Catalog.style(id)?.cover else null
    val listState = rememberLazyListState()
    val sakura = LocalLayout.current.largeTitles
    val card = if (sakura) g.base else if (g.dark && g.glassStrong.alpha < 1f) lerp(g.base, g.text, 0.06f)
        else g.glassStrong.copy(alpha = 1f)

    fun loadAll(action: (List<Song>) -> Unit) {
        if (actionBusy) return
        actionBusy = true
        if (remote?.hasMore == true) ui.toast("正在加载歌单")
        scope.launch {
            try {
                val tracks = remote?.allSongs() ?: songs
                if (tracks.isEmpty()) ui.toast("这里还没有可用歌曲") else action(tracks)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                ui.toast(e.message ?: "加载歌曲失败")
            } finally {
                actionBusy = false
            }
        }
    }

    fun share() {
        val link = when (kind) {
            "netease" -> "https://music.163.com/playlist?id=$id"
            "album" -> "https://music.163.com/album?id=$id"
            else -> ""
        }
        val text = listOf(title, link, "来自琉璃音乐").filter { it.isNotBlank() }.joinToString("\n")
        val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
        runCatching { context.startActivity(Intent.createChooser(send, "分享歌单")) }
            .onFailure { ui.toast("找不到可以分享的应用") }
    }

    LaunchedEffect(listState, remote) {
        if (remote == null) return@LaunchedEffect
        snapshotFlow {
            val layout = listState.layoutInfo
            val nearEnd = (layout.visibleItemsInfo.lastOrNull()?.index ?: -1) >= layout.totalItemsCount - 6
            if (layout.totalItemsCount > 0 && nearEnd && remote.hasMore && !remote.loading &&
                remote.errorMsg == null && !actionBusy
            ) remote.nextOffset else null
        }.collect { offset -> if (offset != null) remote.loadMore() }
    }
    val collapsed by remember {
        derivedStateOf { listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 82 }
    }
    val barAlpha by animateFloatAsState(if (collapsed) 1f else 0f, label = "playlist_bar")
    val backTint by animateColorAsState(if (sakura || collapsed) g.text else Color.White, label = "playlist_back")

    val headerActions: @Composable () -> Unit = {
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(
                start = 16.dp, end = 16.dp, top = 8.dp, bottom = 18.dp,
            ),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            HeaderAction(Icons.Rounded.Share, "分享") { share() }
            HeaderAction(Icons.Rounded.Download, "下载全部") { loadAll(ui::download) }
            if (kind != "netease" && kind != "album") {
                HeaderAction(Icons.Rounded.LibraryAdd, "收藏") {
                    loadAll { tracks -> ui.open(SheetReq.AddToPlaylist(tracks)) }
                }
            }
            when (kind) {
                "netease", "album" -> HeaderAction(Icons.Rounded.LibraryAdd, "收藏") {
                    if (!actionBusy) {
                        actionBusy = true
                        scope.launch {
                            try {
                                val count = runCatchingNetwork { remote?.saveAll() ?: 0 }.getOrDefault(0)
                                ui.toast(if (count > 0) "已收藏 $count 首" else "收藏失败")
                            } finally {
                                actionBusy = false
                            }
                        }
                    }
                }
                "style", "daily" -> HeaderAction(Icons.Rounded.Refresh, "换一批") {
                    if (kind == "style") remote?.load(force = true) else scope.launch { AppGraph.home.refreshDaily() }
                    ui.toast("正在刷新")
                }
                "user" -> if (id != LibraryRepo.LIKED_ID) {
                    HeaderAction(Icons.Rounded.Edit, "编辑") { editing = true }
                    HeaderAction(Icons.Rounded.Delete, "删除") { confirmDelete = true }
                }
                "recent" -> HeaderAction(Icons.Rounded.Delete, "清空") { AppGraph.library.clearRecent() }
                else -> Unit
            }
        }
    }
    val tracksToolbar: @Composable () -> Unit = {
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp))
                .background(card).padding(horizontal = 14.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (batch) {
                Text("已选 ${selected.size} 首", color = g.text, fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                TextButton(onClick = { selected = songs.mapTo(mutableSetOf()) { it.key } }) { Text("全选", color = g.textSub) }
                TextButton(onClick = { closeBatch() }) { Text("完成", color = g.accent) }
            } else {
                if (sakura) {
                    Text("共 $total 首", color = g.textSub, fontSize = 13.sp, modifier = Modifier.weight(1f))
                } else Row(
                    Modifier.weight(1f).clip(RoundedCornerShape(8.dp))
                        .bounceClick(enabled = !actionBusy && (songs.isNotEmpty() || remote?.hasMore == true)) {
                            loadAll { AppGraph.player.playList(it) }
                        }.padding(vertical = 9.dp, horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // 长歌单要先拉完整首列表，这段时间显示转圈，避免看起来没反应
                    Box(Modifier.size(23.dp), contentAlignment = Alignment.Center) {
                        if (actionBusy) {
                            androidx.compose.material3.CircularProgressIndicator(
                                Modifier.size(18.dp), color = g.accent, strokeWidth = 2.dp,
                            )
                        } else {
                            Icon(Icons.Rounded.PlayArrow, null, tint = g.accent, modifier = Modifier.size(23.dp))
                        }
                    }
                    Spacer(Modifier.width(6.dp))
                    Text("播放全部", color = g.text, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    Text("（共 $total 首）", color = g.textHint, fontSize = 12.sp)
                }
                TextButton(onClick = { batch = true }, enabled = songs.isNotEmpty()) { Text("多选", color = g.textSub) }
            }
        }
    }

    Box(Modifier.fillMaxSize().background(card)) {
        LazyColumn(state = listState, contentPadding = PaddingValues(bottom = LocalBottomPad.current + 16.dp)) {
            item(key = "header") {
                if (sakura) {
                    Column(Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.statusBars).padding(top = 52.dp)) {
                        SakuraPlaylistHeader(
                            id = id, title = title, source = trackSource, creator = remote?.creator.orEmpty(),
                            desc = desc, artwork = artwork, styleArt = styleArt,
                            playable = !actionBusy && (songs.isNotEmpty() || remote?.hasMore == true), showDesc = { showDescription = true },
                            onPlay = { loadAll { AppGraph.player.playListWithMode(it, shuffle = false) } },
                            onShuffle = { loadAll { AppGraph.player.playListWithMode(it, shuffle = true) } },
                        )
                        headerActions()
                        tracksToolbar()
                    }
                } else Box(Modifier.fillMaxWidth().background(Color(0xFF272832))) {
                    val blurred = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) Modifier.blur(30.dp) else Modifier
                    if (styleArt != null) {
                        Image(painterResource(styleArt), null, contentScale = ContentScale.Crop,
                            modifier = Modifier.matchParentSize().then(blurred))
                    } else {
                        NetCover(artwork, id, Modifier.matchParentSize().then(blurred), px = 48)
                    }
                    Box(Modifier.matchParentSize().background(Brush.verticalGradient(
                        listOf(Color(0x80090A10), Color(0xDA181A23)),
                    )))
                    Column(Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.statusBars).padding(top = 52.dp)) {
                        Row(Modifier.padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(120.dp).clip(RoundedCornerShape(12.dp))) {
                                if (styleArt != null) {
                                    Image(painterResource(styleArt), null, contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize())
                                } else {
                                    NetCover(artwork, id, Modifier.fillMaxSize(), px = 400)
                                }
                                PlayCountBadge(remote?.playCount ?: 0L, Modifier.align(Alignment.TopEnd).padding(5.dp))
                            }
                            Spacer(Modifier.width(16.dp))
                            Column(Modifier.weight(1f)) {
                                Text(title.ifBlank { if (kind == "album") "专辑" else "歌单" }, color = Color.White,
                                    fontSize = 20.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                Spacer(Modifier.height(6.dp))
                                val creator = remote?.creator.orEmpty()
                                Text(if (creator.isBlank()) trackSource else "$creator · $trackSource",
                                    color = Color(0xD9FFFFFF), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                if (desc.isNotBlank()) {
                                    Spacer(Modifier.height(8.dp))
                                    Text(desc, color = Color(0xB3FFFFFF), fontSize = 12.sp, maxLines = 1,
                                        overflow = TextOverflow.Ellipsis, modifier = Modifier.bounceClick { showDescription = true })
                                }
                            }
                        }
                        headerActions()
                        tracksToolbar()
                    }
                }
            }
            if (batch) item(key = "batch_actions") {
                Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = { ui.download(songs.filter { it.key in selected }) }, enabled = selected.isNotEmpty()) {
                        Text("下载")
                    }
                    TextButton(onClick = { ui.open(SheetReq.AddToPlaylist(songs.filter { it.key in selected })) },
                        enabled = selected.isNotEmpty()) { Text("加入歌单") }
                    if (kind == "user") TextButton(onClick = {
                        AppGraph.library.removeFromPlaylist(id, selected.toList())
                        closeBatch()
                    }, enabled = selected.isNotEmpty()) { Text("移出歌单") }
                }
            }
            if (songs.isEmpty()) {
                item(key = "empty") {
                    val error = remote?.errorMsg
                    when {
                        remote?.loading == true || (remote?.hasMore == true && error == null) -> SongSkeleton(8)
                        remote != null && error != null -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            EmptyHint(error)
                            TextButton(onClick = { if (remote.hasMore) remote.loadMore() else remote.load() }) { Text("重试") }
                        }
                        kind == "daily" -> EmptyHint("每日推荐正在生成")
                        else -> EmptyHint("这里还没有歌曲")
                    }
                }
            }
            itemsIndexed(songs, key = { i, song -> if (remote != null) song.key else "$i-${song.key}" }) { i, song ->
                val dl = if (kind == "downloads") lib.downloads.getOrNull(i) else null
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (batch) {
                            Checkbox(
                                checked = song.key in selected,
                                onCheckedChange = { checked -> selected = if (checked) selected + song.key else selected - song.key },
                                colors = CheckboxDefaults.colors(checkedColor = g.accent),
                            )
                        }
                        val more: (() -> Unit)? = if (batch) null else {
                            { ui.open(SheetReq.SongMenu(song, if (kind == "user") id else null)) }
                        }
                        SongRow(
                            song, Modifier.weight(1f), index = i + 1,
                            isCurrent = current?.key == song.key, isPlaying = playing,
                            downloaded = song.key in downloadedKeys,
                            onMore = more,
                        ) {
                            if (batch) selected = if (song.key in selected) selected - song.key else selected + song.key
                            else AppGraph.player.playList(songs, i)
                        }
                    }
                    if (dl != null) {
                        Row(Modifier.padding(start = 50.dp, bottom = 4.dp)) {
                            SmallTag(dl.quality.label, g.accent)
                            SmallTag(dl.ext.uppercase(), g.textSub)
                            SmallTag("%.1f MB".format(dl.size / 1024f / 1024f), g.textHint)
                        }
                    }
                }
            }
            if (songs.isNotEmpty() && remote != null && remote.hasMore) item(key = "more") {
                if (remote.errorMsg != null) TextButton(onClick = { remote.loadMore() }) { Text("重试加载更多") }
                else SongSkeleton(2)
            }
        }

        Box(Modifier.fillMaxWidth()) {
            Spacer(Modifier.fillMaxWidth().graphicsLayer { alpha = barAlpha }.background(if (sakura) g.frostedColor else card)
                .windowInsetsPadding(WindowInsets.statusBars).height(52.dp))
            Row(
                Modifier.windowInsetsPadding(WindowInsets.statusBars).height(52.dp).padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = { if (batch) closeBatch() else ui.nav.popBackStack() }) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, "返回", tint = backTint)
                }
                Text(title, color = g.text.copy(alpha = barAlpha), fontSize = 17.sp, fontWeight = FontWeight.SemiBold,
                    maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(end = 12.dp))
            }
        }
    }

    if (showDescription) {
        AlertDialog(
            onDismissRequest = { showDescription = false },
            title = { Text("简介") },
            text = { Text(desc, modifier = Modifier.verticalScroll(rememberScrollState())) },
            confirmButton = { TextButton(onClick = { showDescription = false }) { Text("关闭") } },
        )
    }
    if (editing && userPl != null) {
        var name by remember { mutableStateOf(userPl.name) }
        var d by remember { mutableStateOf(userPl.desc) }
        AlertDialog(
            onDismissRequest = { editing = false },
            title = { Text("编辑收藏夹") },
            text = {
                Column {
                    OutlinedTextField(name, { name = it.take(30) }, label = { Text("名称") }, singleLine = true, colors = glassFieldColors())
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(d, { d = it.take(100) }, label = { Text("简介") }, colors = glassFieldColors())
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    AppGraph.library.renamePlaylist(id, name.ifBlank { userPl.name }, d)
                    editing = false
                }) { Text("保存", color = g.accent) }
            },
            dismissButton = { TextButton(onClick = { editing = false }) { Text("取消", color = g.textSub) } },
        )
    }
    if (confirmDelete && userPl != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("删除收藏夹") },
            text = { Text("确定删除「${userPl.name}」吗？里面的 ${userPl.songs.size} 首歌会从这个收藏夹移除（已下载的文件不受影响）。") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    AppGraph.library.deletePlaylist(id)
                    ui.nav.popBackStack()
                }) { Text("删除", color = Color(0xFFFF6B6B)) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("取消", color = g.textSub) } },
        )
    }
}

@Composable
private fun HeaderAction(icon: ImageVector, label: String, onClick: () -> Unit) {
    val sakura = LocalLayout.current.largeTitles
    val g = LocalGlass.current
    val tint = if (sakura) g.accent else Color.White
    Row(
        Modifier.clip(CircleShape).background(if (sakura) g.glass else Color(0x35FFFFFF)).bounceClick(onClick = onClick)
            .padding(horizontal = 11.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(5.dp))
        Text(label, color = tint, fontSize = 12.sp)
    }
}

@Composable
private fun SakuraPlaylistHeader(
    id: String,
    title: String,
    source: String,
    creator: String,
    desc: String,
    artwork: String?,
    styleArt: Int?,
    playable: Boolean,
    showDesc: () -> Unit,
    onPlay: () -> Unit,
    onShuffle: () -> Unit,
) {
    val g = LocalGlass.current
    val coverShape = RoundedCornerShape(10.dp)
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            val coverSize = (maxWidth * 0.84f).coerceAtMost(240.dp)
            Box(Modifier.size(coverSize).shadow(9.dp, coverShape).clip(coverShape)) {
                if (styleArt != null) Image(painterResource(styleArt), null, contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize())
                else NetCover(artwork, id, Modifier.fillMaxSize(), px = 500)
            }
        }
        Spacer(Modifier.height(13.dp))
        Text(title.ifBlank { "歌单" }, color = g.text, fontWeight = FontWeight.Bold, fontSize = 22.sp,
            maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
        Text(if (creator.isNotBlank()) "$creator · $source" else source, color = g.accent, fontSize = 14.sp,
            maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
        if (desc.isNotBlank()) {
            Text(desc, color = g.textSub, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.bounceClick(onClick = showDesc).padding(top = 7.dp))
        }
        Row(Modifier.fillMaxWidth().padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SakuraPlaylistPlayButton(Modifier.weight(1f), Icons.Rounded.PlayArrow, "播放", playable, onPlay)
            SakuraPlaylistPlayButton(Modifier.weight(1f), Icons.Rounded.Shuffle, "随机播放", playable, onShuffle)
        }
    }
}

@Composable
private fun SakuraPlaylistPlayButton(modifier: Modifier, icon: ImageVector, title: String, enabled: Boolean, onClick: () -> Unit) {
    val g = LocalGlass.current
    val color = if (enabled) g.accent else g.textHint
    Row(
        modifier.heightIn(min = 46.dp).clip(RoundedCornerShape(10.dp)).background(g.glass)
            .bounceClick(enabled = enabled, onClick = onClick).padding(horizontal = 8.dp, vertical = 7.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = color, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(5.dp))
        Text(title, color = color, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1,
            overflow = TextOverflow.Ellipsis)
    }
}
