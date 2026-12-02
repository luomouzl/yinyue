package com.liuli.music.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Equalizer
import androidx.compose.material.icons.outlined.Headset
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.liuli.music.AppGraph
import com.liuli.music.data.Banner
import com.liuli.music.data.Catalog
import com.liuli.music.data.HomeBlock
import com.liuli.music.data.Song
import com.liuli.music.data.formatCount
import com.liuli.music.data.runCatchingNetwork
import com.liuli.music.ui.LocalUi
import com.liuli.music.ui.Routes
import com.liuli.music.ui.components.Chip
import com.liuli.music.ui.components.LargeTitlePage
import com.liuli.music.ui.components.NetCover
import com.liuli.music.ui.components.ProfileAvatar
import com.liuli.music.ui.components.SakuraListRow
import com.liuli.music.ui.components.SakuraSearchEntry
import com.liuli.music.ui.components.SakuraShelfCard
import com.liuli.music.ui.components.SectionTitle
import com.liuli.music.ui.components.SkeletonBlock
import com.liuli.music.ui.components.SkeletonGroup
import com.liuli.music.ui.components.SongCover
import com.liuli.music.ui.components.bounceClick
import com.liuli.music.ui.theme.LocalGlass
import com.liuli.music.ui.theme.LocalLayout
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val shelfPadding = PaddingValues(horizontal = 18.dp)

@Composable
internal fun SakuraHomeScreen() {
    val home = AppGraph.home
    val ui = LocalUi.current
    val g = LocalGlass.current
    val scope = rememberCoroutineScope()
    val layout = LocalLayout.current
    val settings by AppGraph.settings.state.collectAsState()
    val banners by home.banners.collectAsState()
    val cats by home.catPlaylists.collectAsState()
    val ranks by home.toplists.collectAsState()
    val daily by home.daily.collectAsState()
    var category by remember { mutableStateOf(Catalog.homeCats.first()) }
    var refreshing by remember { mutableStateOf(false) }
    val blocks = remember(layout.homeBlocks) { layout.homeBlocks.distinct() }
    LargeTitlePage(
        title = "推荐",
        action = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(enabled = !refreshing, onClick = {
                    refreshing = true
                    ui.toast("正在刷新")
                    scope.launch {
                        try { home.refreshGradually(force = true) } finally { refreshing = false }
                    }
                }, modifier = Modifier.size(37.dp)) {
                    Icon(Icons.Rounded.Refresh, "刷新", tint = g.textSub, modifier = Modifier.size(19.dp))
                }
                ProfileAvatar(settings.avatarPath, Modifier.size(32.dp).bounceClick { ui.navigate(Routes.MINE) })
            }
        },
    ) {
        if (layout.showSearchBar) item(key = "sakura_search") {
            SakuraSearchEntry({ ui.navigate("search?q=") }, Modifier.padding(horizontal = 18.dp, vertical = 6.dp))
        }
        blocks.forEach { block ->
            when (block) {
                HomeBlock.BANNER -> item(key = "sakura_banner") { SakuraBannerPager(banners) }
                HomeBlock.DAILY -> item(key = "sakura_daily") { DailyShelf(daily?.songs.orEmpty()) }
                HomeBlock.PLAYLISTS -> item(key = "sakura_lists") {
                    Column {
                        SectionTitle("推荐歌单", action = "浏览推荐歌单") { ui.navigate(Routes.catList(category)) }
                        LazyRow(contentPadding = shelfPadding, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                            items(Catalog.homeCats, key = { it }) { tag -> Chip(tag, tag == category) { category = tag } }
                        }
                        Spacer(Modifier.height(9.dp))
                        val playlists = cats[category].orEmpty()
                        if (playlists.isEmpty()) ShelfSkeleton() else {
                            LazyRow(contentPadding = shelfPadding, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                items(playlists, key = { it.id }) { playlist ->
                                    val subtitle = if (playlist.playCount > 0) "${formatCount(playlist.playCount)} 次播放" else playlist.source.label
                                    SakuraShelfCard(playlist.name, subtitle, { ui.navigate(Routes.playlist("netease", playlist.id)) }) {
                                        NetCover(playlist.coverUrl, playlist.id, Modifier.fillMaxSize())
                                    }
                                }
                            }
                        }
                    }
                }
                HomeBlock.TOPLISTS -> item(key = "sakura_ranks") {
                    Column {
                        SectionTitle("排行榜", action = "浏览排行榜") { ui.navigate(Routes.CATEGORY) }
                        if (ranks.isEmpty()) ShelfSkeleton() else {
                            LazyRow(contentPadding = shelfPadding, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                items(ranks, key = { it.id }) { rank ->
                                    SakuraShelfCard(rank.name, rank.updateText.ifBlank { "官方榜单" },
                                        { ui.navigate(Routes.playlist("netease", rank.id)) }) {
                                        NetCover(rank.coverUrl, rank.id, Modifier.fillMaxSize())
                                    }
                                }
                            }
                        }
                    }
                }
                HomeBlock.STYLES -> item(key = "sakura_styles") {
                    Column {
                        SectionTitle("风格电台", action = "浏览风格") { ui.navigate(Routes.CATEGORY) }
                        LazyRow(contentPadding = shelfPadding, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            items(Catalog.styles, key = { it.id }) { style ->
                                SakuraShelfCard(style.name, style.slogan, { ui.navigate(Routes.playlist("style", style.id)) }) {
                                    Image(painterResource(style.cover), null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                                }
                            }
                        }
                    }
                }
                HomeBlock.ENTRIES -> shortcutRows()
            }
        }
    }
}

@Composable
private fun SakuraBannerPager(banners: List<Banner>) {
    val ui = LocalUi.current
    val g = LocalGlass.current
    val scope = rememberCoroutineScope()
    if (banners.isEmpty()) {
        SkeletonGroup { alpha ->
            Column(Modifier.padding(18.dp)) {
                SkeletonBlock(Modifier.width(70.dp).height(10.dp), alpha)
                Spacer(Modifier.height(8.dp))
                SkeletonBlock(Modifier.width(148.dp).height(21.dp), alpha)
                Spacer(Modifier.height(10.dp))
                SkeletonBlock(Modifier.fillMaxWidth().aspectRatio(1.6f), alpha, 10.dp)
            }
        }
        return
    }
    val pager = rememberPagerState { banners.size }
    val dragged by pager.interactionSource.collectIsDraggedAsState()
    LaunchedEffect(pager, banners.size, dragged) {
        if (banners.size <= 1 || dragged) return@LaunchedEffect
        while (true) {
            delay(4_000)
            if (!pager.isScrollInProgress) launch {
                pager.animateScrollToPage((pager.currentPage + 1) % banners.size)
            }.join()
        }
    }
    HorizontalPager(
        pager, contentPadding = PaddingValues(start = 18.dp, end = if (banners.size > 1) 42.dp else 18.dp),
        pageSpacing = 10.dp, key = { banners[it].imageUrl },
        modifier = Modifier.padding(top = 12.dp, bottom = 8.dp),
    ) { page ->
        val banner = banners[page]
        val click = {
            when (banner.targetType) {
                1 -> {
                    scope.launch {
                        val song = runCatchingNetwork { AppGraph.sources.netease.songDetails(listOf(banner.targetId)) }
                            .getOrNull()?.firstOrNull()
                        if (song == null) ui.toast("这首歌暂时打不开") else AppGraph.player.playNow(song)
                    }
                    Unit
                }
                10 -> ui.navigate(Routes.playlist("album", banner.targetId))
                1000 -> ui.navigate(Routes.playlist("netease", banner.targetId))
                else -> Unit
            }
        }
        Column(Modifier.bounceClick(onClick = click)) {
            Text("精选", color = g.textSub, fontSize = 11.sp, letterSpacing = 1.sp, fontWeight = FontWeight.SemiBold)
            Text(banner.title.ifBlank {
                when (banner.targetType) { 10 -> "专辑精选"; 1000 -> "歌单精选"; else -> "单曲精选" }
            }, color = g.text, fontSize = 22.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(7.dp))
            NetCover(banner.imageUrl, banner.imageUrl,
                Modifier.fillMaxWidth().aspectRatio(1.6f).clip(RoundedCornerShape(10.dp)), px = 0)
        }
    }
}

@Composable
private fun DailyShelf(songs: List<Song>) {
    val ui = LocalUi.current
    val g = LocalGlass.current
    val date = remember { SimpleDateFormat("M月d日", Locale.CHINA).format(Date()) }
    val tracks = remember(songs) { songs.distinctBy(Song::key) }
    val openDaily = { ui.navigate(Routes.playlist("daily", "today")) }
    Column {
        SectionTitle("每日推荐", action = "打开每日推荐", onAction = openDaily)
        LazyRow(contentPadding = shelfPadding, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            item(key = "daily_mix") {
                SakuraShelfCard("每日推荐", "根据你的收藏生成", openDaily) {
                    Column(
                        Modifier.fillMaxSize().background(Brush.linearGradient(listOf(g.accent, Color(0xFFC93670))))
                            .padding(15.dp),
                        verticalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(date, color = Color.White, fontSize = 13.sp)
                        Text("每日\n推荐", color = Color.White, fontSize = 27.sp, fontWeight = FontWeight.Bold, lineHeight = 29.sp)
                    }
                }
            }
            itemsIndexed(tracks, key = { _, song -> song.key }) { index, song ->
                SakuraShelfCard(song.title, song.artist, { AppGraph.player.playList(tracks, index) }) {
                    SongCover(song, 160.dp, px = 300)
                }
            }
        }
    }
}

@Composable
private fun ShelfSkeleton() {
    SkeletonGroup { alpha ->
        LazyRow(contentPadding = shelfPadding, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            items(3, key = { it }) {
                Column {
                    SkeletonBlock(Modifier.size(160.dp), alpha)
                    Spacer(Modifier.height(7.dp))
                    SkeletonBlock(Modifier.size(126.dp, 12.dp), alpha, 5.dp)
                    Spacer(Modifier.height(4.dp))
                    SkeletonBlock(Modifier.size(96.dp, 11.dp), alpha, 5.dp)
                }
            }
        }
    }
}

private fun LazyListScope.shortcutRows() {
    item(key = "sakura_shortcut_header") { SectionTitle("快捷入口") }
    item(key = "sakura_daily_link") {
        val ui = LocalUi.current
        SakuraListRow("每日推荐", Icons.Outlined.CalendarToday) { ui.navigate(Routes.playlist("daily", "today")) }
    }
    item(key = "sakura_radio_link") {
        val ui = LocalUi.current
        SakuraListRow("风格电台", Icons.Outlined.Headset) { ui.navigate(Routes.CATEGORY) }
    }
    item(key = "sakura_list_link") {
        val ui = LocalUi.current
        SakuraListRow("歌单广场", Icons.Outlined.LibraryMusic) { ui.navigate(Routes.CATEGORY) }
    }
    item(key = "sakura_rank_link") {
        val ui = LocalUi.current
        SakuraListRow("排行榜", Icons.Outlined.Equalizer) { ui.navigate(Routes.playlist("netease", Catalog.hotToplists.first())) }
    }
    item(key = "sakura_local_link") {
        val ui = LocalUi.current
        SakuraListRow("本地下载", Icons.Outlined.Download) { ui.navigate(Routes.playlist("downloads", "all")) }
    }
    item(key = "sakura_import_link") {
        val ui = LocalUi.current
        SakuraListRow("导入歌单", Icons.Outlined.Link) { ui.navigate(Routes.importRoute()) }
    }
}
