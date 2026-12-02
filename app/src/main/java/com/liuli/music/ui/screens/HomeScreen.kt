package com.liuli.music.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Equalizer
import androidx.compose.material.icons.outlined.Headset as HeadsetOutline
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.rounded.Headset
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.liuli.music.AppGraph
import com.liuli.music.R
import com.liuli.music.data.Banner
import com.liuli.music.data.BaseStyle
import com.liuli.music.data.Catalog
import com.liuli.music.data.HomeBlock
import com.liuli.music.data.IconKey
import com.liuli.music.data.PlaylistInfo
import com.liuli.music.data.Song
import com.liuli.music.data.StyleDef
import com.liuli.music.data.VisualAssets
import com.liuli.music.data.runCatchingNetwork
import com.liuli.music.ui.LocalBottomPad
import com.liuli.music.ui.LocalUi
import com.liuli.music.ui.Routes
import com.liuli.music.ui.SheetReq
import com.liuli.music.ui.components.GlassBox
import com.liuli.music.ui.components.NetCover
import com.liuli.music.ui.components.PlayCountBadge
import com.liuli.music.ui.components.ProfileAvatar
import com.liuli.music.ui.components.SectionTitle
import com.liuli.music.ui.components.SkeletonBlock
import com.liuli.music.ui.components.SkeletonGroup
import com.liuli.music.ui.components.SongRow
import com.liuli.music.ui.components.SongSkeleton
import com.liuli.music.ui.components.bounceClick
import com.liuli.music.ui.theme.LocalGlass
import com.liuli.music.ui.theme.LocalLayout
import java.util.Calendar
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun HomeScreen() {
    if (LocalLayout.current.largeTitles) {
        SakuraHomeScreen()
        return
    }
    val g = LocalGlass.current
    val ui = LocalUi.current
    val home = AppGraph.home
    val banners by home.banners.collectAsState()
    val cats by home.catPlaylists.collectAsState()
    val toplists by home.toplists.collectAsState()
    val daily by home.daily.collectAsState()
    val refreshing by home.refreshing.collectAsState()
    val settings by AppGraph.settings.state.collectAsState()
    val L = LocalLayout.current
    var cat by remember { mutableStateOf(Catalog.homeCats.first()) }
    val scope = rememberCoroutineScope()
    var manualRefreshing by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()
    val blocks = remember(L.homeBlocks) { L.homeBlocks.distinct() }
    val hasHero = L.baseStyle != BaseStyle.CLOUD && L.showBearHero &&
        (L.whaleTheme || L.ragdollTheme || L.bearTheme || L.catTheme)
    val scrolled by remember { derivedStateOf { listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 12 } }
    val headerColor by animateColorAsState(
        if (scrolled || L.flatSurface) g.glassStrong else g.base.copy(alpha = 0.92f), label = "home_header",
    )

    fun goTo(block: HomeBlock) {
        val index = blocks.indexOf(block)
        if (index < 0) ui.navigate(Routes.CATEGORY)
        else scope.launch { listState.animateScrollToItem(index + if (hasHero) 1 else 0) }
    }

    Column(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxWidth().background(headerColor).windowInsetsPadding(WindowInsets.statusBars)) {
            Row(
                Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                ProfileAvatar(settings.avatarPath, Modifier.size(32.dp).bounceClick { ui.navigate(Routes.MINE) })
                if (L.showSearchBar) {
                    val searchFill = if (L.flatSurface) {
                        if (g.dark) Color(0xFF26262E) else Color(0xFFEFEFF3)
                    } else g.text.copy(alpha = 0.07f)
                    Row(
                        Modifier.weight(1f).height(L.searchBarHeightDp.dp).clip(CircleShape).background(searchFill)
                            .bounceClick { ui.navigate("search?q=") }.padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Rounded.Search, null, tint = g.textHint, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(7.dp))
                        Text("搜索歌曲、歌手", color = g.textHint, fontSize = 13.sp,
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                } else Spacer(Modifier.weight(1f))
                IconButton(onClick = {
                    if (!manualRefreshing) {
                        manualRefreshing = true
                        ui.toast("正在刷新")
                        scope.launch {
                            try {
                                home.refreshGradually(force = true)
                            } finally {
                                manualRefreshing = false
                            }
                        }
                    }
                }) {
                    Icon(Icons.Rounded.Refresh, "刷新", tint = g.textSub, modifier = Modifier.size(21.dp))
                }
            }
            if (L.showGreeting) {
                Text(
                    remember(settings.nickname) { greeting() + "，" + settings.nickname },
                    color = g.text, fontSize = L.headerFontSp.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(start = L.homePaddingDp.dp, bottom = 7.dp),
                )
            }
        }

        LazyColumn(
            Modifier.weight(1f),
            state = listState,
            contentPadding = PaddingValues(bottom = LocalBottomPad.current + 16.dp),
        ) {
            if (hasHero && L.whaleTheme) {
                item(key = "whale_hero") {
                    Box(
                        Modifier.fillMaxWidth()
                            .padding(horizontal = L.homePaddingDp.dp, vertical = 6.dp)
                            .height(216.dp)
                            .clip(RoundedCornerShape(L.bannerCornerDp.dp))
                            .background(g.glass)
                            .border(1.dp, g.border.copy(alpha = 0.5f), RoundedCornerShape(L.bannerCornerDp.dp))
                            .bounceClick { ui.toast("深海鲸语陪你一起听歌～") },
                    ) {
                        Image(
                            painter = painterResource(R.drawable.whale_hero_wide),
                            contentDescription = "海蓝鲸语主题插画",
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop,
                        )
                        Column(Modifier.align(Alignment.TopStart).fillMaxWidth(0.50f).padding(18.dp)) {
                            Text("海蓝鲸语\n静心听歌", color = g.text, fontSize = 20.sp, lineHeight = 25.sp, fontWeight = FontWeight.Bold)
                            Text("静谧海蓝主题已开启，\n听见深海温柔回响～", color = g.textSub, fontSize = 12.sp, lineHeight = 17.sp, modifier = Modifier.padding(top = 6.dp))
                        }
                    }
                }
            } else if (hasHero && L.ragdollTheme) {
                item(key = "ragdoll_hero") {
                    Box(
                        Modifier.fillMaxWidth()
                            .padding(horizontal = L.homePaddingDp.dp, vertical = 6.dp)
                            .height(216.dp)
                            .clip(RoundedCornerShape(L.bannerCornerDp.dp))
                            .background(g.glass)
                            .border(1.dp, g.border.copy(alpha = 0.5f), RoundedCornerShape(L.bannerCornerDp.dp))
                            .bounceClick { ui.toast("蓝眼小猫陪你悠闲听歌～") },
                    ) {
                        Image(
                            painter = painterResource(R.drawable.ragdoll_hero_wide),
                            contentDescription = "暖咖小猫主题插画",
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop,
                        )
                        Column(Modifier.align(Alignment.TopStart).fillMaxWidth(0.50f).padding(18.dp)) {
                            Text("暖咖小猫\n悠闲听歌", color = g.text, fontSize = 20.sp, lineHeight = 25.sp, fontWeight = FontWeight.Bold)
                            Text("暖咖手绘主题已开启，\n戴上耳机轻松一下～", color = g.textSub, fontSize = 12.sp, lineHeight = 17.sp, modifier = Modifier.padding(top = 6.dp))
                        }
                    }
                }
            } else if (hasHero && L.bearTheme) {
                item(key = "bear_hero") {
                    Box(
                        Modifier.fillMaxWidth()
                            .padding(horizontal = L.homePaddingDp.dp, vertical = 6.dp)
                            .height(220.dp)
                            .clip(RoundedCornerShape(L.bannerCornerDp.dp))
                            .background(g.glass)
                            .bounceClick { ui.toast("奶油小熊陪你听歌～") },
                    ) {
                        Image(
                            painter = painterResource(R.drawable.rilakkuma_hero_wide),
                            contentDescription = "奶油小熊主题插画",
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop,
                        )
                        Column(Modifier.align(Alignment.TopStart).padding(18.dp)) {
                            Text("和奶油小熊一起听歌", color = g.text, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                            Text("奶油色主题已开启，软软地放空一下。", color = g.textSub, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
                        }
                    }
                }
            } else if (hasHero && L.catTheme) {
                item(key = "cat_hero") {
                    Box(
                        Modifier.fillMaxWidth()
                            .padding(horizontal = L.homePaddingDp.dp, vertical = 6.dp)
                            .height(216.dp)
                            .clip(RoundedCornerShape(L.bannerCornerDp.dp))
                            .background(g.glass)
                            .border(1.dp, g.border.copy(alpha = 0.5f), RoundedCornerShape(L.bannerCornerDp.dp))
                            .bounceClick { ui.toast("涂鸦小猫陪你偷偷听歌～") },
                    ) {
                        Image(
                            painter = painterResource(R.drawable.badcat_hero_wide),
                            contentDescription = "灰白涂鸦猫主题插画",
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop,
                        )
                        Column(Modifier.align(Alignment.TopStart).fillMaxWidth(0.52f).padding(18.dp)) {
                            Text("涂鸦小猫\n一起听歌", color = g.text, fontSize = 20.sp, lineHeight = 25.sp, fontWeight = FontWeight.Bold)
                            Text("灰白涂鸦主题已开启，\n今天也要轻松听歌～", color = g.textSub, fontSize = 12.sp, lineHeight = 17.sp, modifier = Modifier.padding(top = 6.dp))
                        }
                    }
                }
            }

            blocks.forEach { block ->
                item(key = "home_${block.name}") {
                    when (block) {
                        HomeBlock.BANNER -> BannerPager(banners, settings.uiCustomized)
                        HomeBlock.ENTRIES -> QuickEntries(
                            customized = settings.uiCustomized,
                            onStyles = { goTo(HomeBlock.STYLES) },
                            onCharts = { goTo(HomeBlock.TOPLISTS) },
                        )
                        HomeBlock.DAILY -> DailyCard(daily?.songs.orEmpty(), daily?.basedOn, refreshing == "daily")
                        HomeBlock.STYLES -> Column {
                            SectionTitle("风格电台", action = "更多") { ui.navigate(Routes.CATEGORY) }
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = L.homePaddingDp.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                items(Catalog.styles, key = { it.id }) { style ->
                                    StyleCard(style) { ui.navigate(Routes.playlist("style", style.id)) }
                                }
                            }
                        }
                        HomeBlock.PLAYLISTS -> Column {
                            SectionTitle("推荐歌单", action = "更多", loading = refreshing?.startsWith("cat_") == true) {
                                ui.navigate(Routes.catList(cat))
                            }
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = L.homePaddingDp.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                items(Catalog.homeCats, key = { it }) { category ->
                                    Text(
                                        category, color = if (category == cat) g.accent else g.textSub, fontSize = 12.sp,
                                        modifier = Modifier.clip(CircleShape).background(
                                            if (category == cat) g.accent.copy(alpha = 0.10f) else g.text.copy(alpha = 0.045f),
                                        ).bounceClick { cat = category }.padding(horizontal = 12.dp, vertical = 5.dp),
                                    )
                                }
                            }
                            Spacer(Modifier.height(10.dp))
                            val playlists = cats[cat].orEmpty()
                            if (playlists.isEmpty()) {
                                SkeletonGroup { alpha ->
                                    LazyRow(
                                        contentPadding = PaddingValues(horizontal = L.homePaddingDp.dp),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        items(4, key = { it }) {
                                            Column(Modifier.width(110.dp)) {
                                                SkeletonBlock(Modifier.fillMaxWidth().aspectRatio(1f), alpha, 10.dp)
                                                Spacer(Modifier.height(6.dp))
                                                SkeletonBlock(Modifier.width(94.dp).height(12.dp), alpha, 5.dp)
                                                Spacer(Modifier.height(4.dp))
                                                SkeletonBlock(Modifier.width(66.dp).height(12.dp), alpha, 5.dp)
                                            }
                                        }
                                    }
                                }
                            } else key(cat) {
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = L.homePaddingDp.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    items(playlists, key = { it.id }) { playlist ->
                                        PlaylistCard(playlist, Modifier.width(110.dp), square = true) {
                                            ui.navigate(Routes.playlist("netease", playlist.id))
                                        }
                                    }
                                }
                            }
                        }
                        HomeBlock.TOPLISTS -> Column {
                            SectionTitle("排行榜", action = "更多", loading = refreshing == "toplists") {
                                ui.navigate(Routes.CATEGORY)
                            }
                            val rankCover = L.rankCoverSizeDp.dp
                            if (toplists.isEmpty()) {
                                SkeletonGroup { alpha ->
                                    SkeletonBlock(
                                        Modifier.padding(horizontal = L.homePaddingDp.dp).fillMaxWidth(0.82f).height(rankCover + 24.dp),
                                        alpha, 12.dp,
                                    )
                                }
                            } else {
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = L.homePaddingDp.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    items(toplists, key = { it.id }) { playlist ->
                                        GlassBox(
                                            Modifier.fillParentMaxWidth(0.82f).height(rankCover + 24.dp).bounceClick {
                                                ui.navigate(Routes.playlist("netease", playlist.id))
                                            },
                                            strong = true,
                                        ) {
                                            Row(Modifier.fillMaxSize().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                                NetCover(playlist.coverUrl, playlist.id,
                                                    Modifier.size(rankCover).clip(RoundedCornerShape(8.dp)), px = 200)
                                                Spacer(Modifier.width(12.dp))
                                                Column(Modifier.weight(1f)) {
                                                    Text(playlist.name, color = g.text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
                                                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                    Text(playlist.updateText.ifBlank { "官方榜单" }, color = g.textHint, fontSize = 12.sp)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun greeting(): String {
    val h = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    return when (h) {
        in 5..10 -> "早上好"
        in 11..13 -> "中午好"
        in 14..18 -> "下午好"
        in 19..23 -> "晚上好"
        else -> "夜深了"
    }
}

@Composable
private fun BannerPager(banners: List<Banner>, customized: Boolean) {
    val g = LocalGlass.current
    val L = LocalLayout.current
    val ui = LocalUi.current
    val scope = rememberCoroutineScope()
    val corners = if (customized) L.bannerCornerDp.dp else 10.dp
    val aspect = if (customized) L.bannerRatio else 2.6f
    val corner = RoundedCornerShape(corners)
    if (banners.isEmpty()) {
        SkeletonGroup { alpha ->
            SkeletonBlock(
                Modifier.padding(horizontal = L.homePaddingDp.dp, vertical = 8.dp).fillMaxWidth().aspectRatio(aspect),
                alpha, corners,
            )
        }
        return
    }
    val pager = rememberPagerState { banners.size }
    val dragging by pager.interactionSource.collectIsDraggedAsState()
    LaunchedEffect(pager, banners.size, dragging) {
        if (banners.size > 1 && !dragging) {
            while (true) {
                delay(4_000)
                if (!pager.isScrollInProgress) {
                    // 用户抢占正在运行的翻页动画时，只取消本次翻页。
                    launch { pager.animateScrollToPage((pager.currentPage + 1) % banners.size) }.join()
                }
            }
        }
    }
    Box(Modifier.padding(vertical = 8.dp)) {
        HorizontalPager(
            pager,
            contentPadding = PaddingValues(horizontal = L.homePaddingDp.dp),
            pageSpacing = 10.dp,
            key = { page -> banners[page].imageUrl },
        ) { page ->
            val banner = banners[page]
            Box(
                Modifier.fillMaxWidth().aspectRatio(aspect).clip(corner).bounceClick {
                    when (banner.targetType) {
                        1 -> scope.launch {
                            val song = runCatchingNetwork { AppGraph.sources.netease.songDetails(listOf(banner.targetId)) }
                                .getOrNull()?.firstOrNull()
                            if (song != null) AppGraph.player.playNow(song) else ui.toast("这首歌暂时打不开")
                        }
                        10 -> ui.navigate(Routes.playlist("album", banner.targetId))
                        1000 -> ui.navigate(Routes.playlist("netease", banner.targetId))
                        else -> Unit
                    }
                },
            ) {
                NetCover(banner.imageUrl, banner.imageUrl, Modifier.fillMaxSize(), px = 0)
                val label = when {
                    banner.targetType == 1000 -> "歌单"
                    banner.targetType == 10 -> "专辑"
                    "独家" in banner.title -> "独家"
                    "首发" in banner.title -> "新歌首发"
                    else -> "单曲"
                }
                Text(label, color = Color.White, fontSize = 10.sp,
                    modifier = Modifier.align(Alignment.BottomStart).clip(RoundedCornerShape(topEnd = 8.dp))
                        .background(g.accent.copy(alpha = 0.92f)).padding(horizontal = 8.dp, vertical = 3.dp))
            }
        }
        if (banners.size > 1) {
            Row(Modifier.align(Alignment.BottomCenter).padding(bottom = 7.dp), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                repeat(banners.size) { i ->
                    Box(Modifier.size(5.dp).clip(CircleShape)
                        .background(if (i == pager.currentPage) Color.White else Color.White.copy(alpha = 0.45f)))
                }
            }
        }
    }
}

@Composable
private fun QuickEntries(customized: Boolean, onStyles: () -> Unit, onCharts: () -> Unit) {
    val g = LocalGlass.current
    val L = LocalLayout.current
    val ui = LocalUi.current
    val day = remember { Calendar.getInstance().get(Calendar.DAY_OF_MONTH) }
    data class Entry(val label: String, val key: IconKey, val icon: ImageVector, val onClick: () -> Unit)
    val entries = listOf(
        Entry("每日推荐", IconKey.DAILY, Icons.Outlined.CalendarToday) { ui.navigate(Routes.playlist("daily", "today")) },
        Entry("风格电台", IconKey.RADIO, Icons.Outlined.HeadsetOutline, onStyles),
        Entry("歌单广场", IconKey.CHART, Icons.Outlined.LibraryMusic) { ui.navigate(Routes.CATEGORY) },
        Entry("排行榜", IconKey.CHART, Icons.Outlined.Equalizer, onCharts),
        Entry("本地下载", IconKey.DOWNLOAD, Icons.Outlined.Download) { ui.navigate(Routes.playlist("downloads", "all")) },
        Entry("导入歌单", IconKey.IMPORT, Icons.Outlined.Link) { ui.navigate(Routes.importRoute()) },
    )
    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        val padding = L.homePaddingDp.dp
        val cell = if (customized) L.quickEntryWidthDp.dp
            else ((maxWidth - padding * 2f) / entries.size.toFloat()).coerceAtLeast(53.dp)
        LazyRow(contentPadding = PaddingValues(horizontal = padding)) {
            items(entries, key = { it.label }) { entry ->
                Column(Modifier.width(cell).bounceClick(onClick = entry.onClick), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.size(48.dp).clip(CircleShape).background(g.accent.copy(alpha = 0.10f)),
                        contentAlignment = Alignment.Center) {
                        if (L.baseStyle != BaseStyle.CLOUD) {
                            Image(painterResource(VisualAssets.icon(L.iconPack, entry.key)), null,
                                contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                            if (entry.key == IconKey.DAILY) Text("$day", color = Color.White,
                                modifier = Modifier.align(Alignment.BottomEnd).background(g.accent).padding(horizontal = 4.dp),
                                fontSize = 10.sp)
                        } else if (entry.key == IconKey.DAILY) {
                            Text("$day", color = g.accent, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                        } else {
                            Icon(entry.icon, null, tint = g.accent, modifier = Modifier.size(23.dp))
                        }
                    }
                    Spacer(Modifier.height(5.dp))
                    Text(entry.label, color = g.textSub, fontSize = 12.sp, maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun DailyCard(songs: List<Song>, basedOn: String?, loading: Boolean) {
    val g = LocalGlass.current
    val L = LocalLayout.current
    val ui = LocalUi.current
    val current by AppGraph.player.current.collectAsState()
    val playing by AppGraph.player.isPlaying.collectAsState()
    val downloaded by AppGraph.library.downloadedKeys.collectAsState()
    val liked by AppGraph.library.likedKeys.collectAsState()
    GlassBox(Modifier.padding(horizontal = L.homePaddingDp.dp, vertical = 10.dp).fillMaxWidth(), strong = true) {
        Column(Modifier.padding(vertical = 6.dp)) {
            SectionTitle("每日推荐", action = "更多", loading = loading) {
                ui.navigate(Routes.playlist("daily", "today"))
            }
            Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (liked.isEmpty()) "收藏喜欢的歌曲，推荐会更贴合你的口味"
                    else basedOn ?: "根据你的收藏生成",
                    color = g.textHint, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (songs.isNotEmpty()) {
                    Row(Modifier.clip(CircleShape).background(g.accent.copy(alpha = 0.10f))
                        .bounceClick { AppGraph.player.playList(songs) }.padding(horizontal = 8.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.PlayArrow, null, tint = g.accent, modifier = Modifier.size(16.dp))
                        Text("播放全部", color = g.accent, fontSize = 12.sp)
                    }
                }
            }
            Spacer(Modifier.height(5.dp))
            if (songs.isEmpty()) SongSkeleton(4)
            else songs.take(4).forEachIndexed { index, song ->
                key(song.key) {
                    SongRow(song, isCurrent = current?.key == song.key, isPlaying = playing,
                        downloaded = song.key in downloaded, onMore = { ui.open(SheetReq.SongMenu(song)) }) {
                        AppGraph.player.playList(songs, index)
                    }
                }
            }
        }
    }
}

@Composable
fun StyleCard(st: StyleDef, wide: Boolean = false, onClick: () -> Unit) {
    val g = LocalGlass.current
    val corner = LocalLayout.current.bannerCornerDp.dp
    Box(
        Modifier.width(if (wide) 170.dp else 136.dp)
            .aspectRatio(if (wide) 1.5f else 0.78f)
            .clip(RoundedCornerShape(corner))
            .border(
                1.dp,
                Brush.linearGradient(listOf(Color.White.copy(alpha = 0.48f), g.accent.copy(alpha = 0.35f), Color.Transparent)),
                RoundedCornerShape(corner),
            )
            .bounceClick(onClick = onClick),
    ) {
        Image(painterResource(st.cover), st.name, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    0.0f to Color.Transparent,
                    0.45f to Color.Transparent,
                    1.0f to Color(0xCC070C16),
                )
            )
        )
        Column(Modifier.align(Alignment.BottomStart).padding(12.dp)) {
            Text(st.name, color = Color.White, fontSize = 15.5.sp, fontWeight = FontWeight.Bold)
            Text(st.slogan, color = Color.White.copy(alpha = 0.84f), fontSize = 10.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Box(
            Modifier.align(Alignment.TopEnd).padding(9.dp)
                .size(28.dp)
                .clip(CircleShape)
                .background(Color(0x55091220))
                .border(0.7.dp, Color.White.copy(alpha = 0.4f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Rounded.Headset, null, tint = Color.White.copy(alpha = 0.92f), modifier = Modifier.size(15.dp))
        }
    }
}

@Composable
fun PlaylistGrid(list: List<PlaylistInfo>, onClick: (PlaylistInfo) -> Unit) {
    val L = LocalLayout.current
    val cols = L.gridColumns.coerceIn(1, 4)
    Column(Modifier.padding(horizontal = L.homePaddingDp.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        list.chunked(cols).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { p -> PlaylistCard(p, Modifier.weight(1f)) { onClick(p) } }
                repeat(cols - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
fun PlaylistCard(p: PlaylistInfo, modifier: Modifier = Modifier, square: Boolean = false, onClick: () -> Unit) {
    val g = LocalGlass.current
    val L = LocalLayout.current
    Column(modifier.bounceClick(onClick = onClick)) {
        Box(
            Modifier.fillMaxWidth()
                .aspectRatio(if (square) 1f else L.playlistCardRatio)
                .clip(RoundedCornerShape(if (square) 10.dp else L.playlistCardCornerDp.dp))
                .border(0.8.dp, g.border.copy(alpha = 0.45f), RoundedCornerShape(L.playlistCardCornerDp.dp)),
        ) {
            NetCover(p.coverUrl, p.id, Modifier.fillMaxSize(), px = 300)
            PlayCountBadge(p.playCount, Modifier.align(Alignment.TopEnd).padding(5.dp))
        }
        Spacer(Modifier.height(5.dp))
        Text(p.name, color = g.text, fontSize = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, lineHeight = 16.sp)
    }
}
