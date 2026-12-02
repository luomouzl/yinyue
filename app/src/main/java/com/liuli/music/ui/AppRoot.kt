package com.liuli.music.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.media3.common.Player
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.liuli.music.AppGraph
import com.liuli.music.data.MiniStyle
import com.liuli.music.data.NavStyle
import com.liuli.music.data.Quality
import com.liuli.music.ui.components.Backdrop
import com.liuli.music.ui.components.CuteLoading
import com.liuli.music.ui.components.GlassBox
import com.liuli.music.ui.components.SheetHost
import com.liuli.music.ui.components.SmallTag
import com.liuli.music.ui.components.SongCover
import com.liuli.music.ui.components.ThemedToastOverlay
import com.liuli.music.ui.components.bounceClick
import com.liuli.music.ui.components.frostedColor
import com.liuli.music.ui.components.frostedDivider
import com.liuli.music.ui.screens.AppearanceScreen
import com.liuli.music.ui.screens.CatPlaylistsScreen
import com.liuli.music.ui.screens.CategoryScreen
import com.liuli.music.ui.screens.DownloadsScreen
import com.liuli.music.ui.screens.HomeScreen
import com.liuli.music.ui.screens.ImportScreen
import com.liuli.music.ui.screens.PlayerScreen
import com.liuli.music.ui.screens.PlaylistScreen
import com.liuli.music.ui.screens.ProfileScreen
import com.liuli.music.ui.screens.SearchScreen
import com.liuli.music.ui.screens.SettingsScreen
import com.liuli.music.ui.theme.LocalGlass
import com.liuli.music.ui.theme.LocalLayout
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.isActive

/** 页面底部需要让出的高度（底栏 + 迷你播放条 + 系统导航栏） */
val LocalBottomPad = staticCompositionLocalOf { 0.dp }

private data class Tab(val route: String, val label: String, val icon: ImageVector)

private val tabs = listOf(
    Tab(Routes.HOME, "推荐", Icons.Rounded.Explore),
    Tab(Routes.CATEGORY, "发现", Icons.Rounded.Category),
    Tab(Routes.MINE, "我的", Icons.Rounded.Person),
)
private val tabRoutes = tabs.map { it.route }.toSet()

@Composable
fun rememberPlayerPosition(intervalMs: Long = 250): State<Long> {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    return produceState(0L, lifecycle, intervalMs) {
        val position = this
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            val player = AppGraph.player.player
            val listener = object : Player.Listener {
                override fun onEvents(player: Player, events: Player.Events) {
                    position.value = player.currentPosition
                }
            }
            player.addListener(listener)
            try {
                position.value = player.currentPosition
                AppGraph.player.isPlaying.collectLatest { playing ->
                    while (playing && isActive) {
                        position.value = player.currentPosition
                        delay(intervalMs)
                    }
                }
            } finally {
                player.removeListener(listener)
            }
        }
    }
}

@Composable
fun AppRoot(shareText: MutableState<String?>, openPlayer: MutableState<Boolean>) {
    val L = LocalLayout.current
    val nav = rememberNavController()
    val ui = remember(nav) { UiState(nav) }
    val ready by AppGraph.home.ready.collectAsState()
    val cacheLoaded by AppGraph.home.cacheLoaded.collectAsState()
    val stage by AppGraph.home.stage.collectAsState()
    val current by AppGraph.player.current.collectAsState()
    LaunchedEffect(ready) {
        if (!ready) {
            delay(2_500)
            AppGraph.home.markReady()
        }
    }
    val loading = cacheLoaded && !ready

    LaunchedEffect(shareText.value) {
        shareText.value?.let {
            ui.navigate(Routes.importRoute(it))
            shareText.value = null
        }
    }
    LaunchedEffect(openPlayer.value) {
        if (openPlayer.value) {
            ui.showPlayer = true
            openPlayer.value = false
        }
    }
    LaunchedEffect(Unit) {
        AppGraph.player.events.collect { ui.toast(it) }
    }
    LaunchedEffect(Unit) {
        AppGraph.sources.notices.collect { ui.toast(it) }
    }

    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route
    val onTab = route in tabRoutes
    val navInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val bottomPad by animateDpAsState(
        (if (current == null) 0.dp else if (L.frostedBars) 66.dp else if (L.flatSurface) 56.dp else (L.miniHeightDp + 12).dp) + (if (onTab) L.bottomBarHeightDp.dp else 0.dp) + navInset,
        label = "pad",
    )

    BackHandler(enabled = ui.showPlayer) { ui.showPlayer = false }

    CompositionLocalProvider(LocalUi provides ui, LocalBottomPad provides bottomPad) {
        Box(Modifier.fillMaxSize()) {
            Backdrop(current, dim = 1.15f * L.backdropDim)
            NavHost(
                navController = nav,
                startDestination = Routes.HOME,
                enterTransition = {
                    if (initialState.destination.route in tabRoutes && targetState.destination.route in tabRoutes) fadeIn(tween(220))
                    else slideInHorizontally(tween(320)) { it / 3 } + fadeIn(tween(320))
                },
                exitTransition = {
                    if (initialState.destination.route in tabRoutes && targetState.destination.route in tabRoutes) fadeOut(tween(180))
                    else slideOutHorizontally(tween(320)) { -it / 6 } + fadeOut(tween(250))
                },
                popEnterTransition = { slideInHorizontally(tween(320)) { -it / 6 } + fadeIn(tween(320)) },
                popExitTransition = { slideOutHorizontally(tween(300)) { it / 3 } + fadeOut(tween(250)) },
            ) {
                composable(Routes.HOME) { HomeScreen() }
                composable(Routes.CATEGORY) { CategoryScreen() }
                composable(Routes.MINE) { ProfileScreen() }
                composable(
                    "search?q={q}",
                    arguments = listOf(navArgument("q") { type = NavType.StringType; defaultValue = "" }),
                ) { e -> SearchScreen(e.arguments?.getString("q") ?: "") }
                composable("playlist/{kind}/{id}") { e ->
                    PlaylistScreen(e.arguments?.getString("kind") ?: "", e.arguments?.getString("id") ?: "")
                }
                composable("catlist/{cat}") { e -> CatPlaylistsScreen(e.arguments?.getString("cat") ?: "华语") }
                composable(
                    "import?link={link}",
                    arguments = listOf(navArgument("link") { type = NavType.StringType; defaultValue = "" }),
                ) { e -> ImportScreen(e.arguments?.getString("link") ?: "") }
                composable(Routes.SETTINGS) { SettingsScreen() }
                composable(Routes.APPEARANCE) { AppearanceScreen() }
                composable(Routes.DOWNLOADS) { DownloadsScreen() }
            }

            Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth()) {
                AnimatedVisibility(current != null, enter = slideInVertically { it } + fadeIn(), exit = slideOutVertically { it } + fadeOut()) {
                    MiniPlayer(onOpen = { ui.showPlayer = true })
                }
                AnimatedVisibility(
                    onTab,
                    enter = expandVertically(
                        animationSpec = tween(280),
                        expandFrom = Alignment.Bottom,
                    ) + fadeIn(tween(180)),
                    exit = shrinkVertically(
                        animationSpec = tween(280),
                        shrinkTowards = Alignment.Bottom,
                    ) + fadeOut(tween(180)),
                ) {
                    BottomBar(route) { r ->
                        nav.navigate(r) {
                            popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    }
                }
                if (!onTab) {
                    // 扁平主题的迷你条贴底：把手势条区域也铺上同色背景，避免列表从下面透出来
                    val fill = when {
                        current == null -> Color.Transparent
                        L.frostedBars -> LocalGlass.current.frostedColor
                        L.flatSurface -> LocalGlass.current.glassStrong
                        else -> Color.Transparent
                    }
                    Spacer(Modifier.fillMaxWidth().background(fill).navigationBarsPadding())
                }
            }

            AnimatedVisibility(
                ui.showPlayer,
                enter = slideInVertically(spring(dampingRatio = 0.86f, stiffness = 380f)) { it } + fadeIn(tween(200)),
                exit = slideOutVertically(tween(320)) { it } + fadeOut(tween(300)),
            ) {
                PlayerScreen(onClose = { ui.showPlayer = false })
            }

            SheetHost()

            if (loading) CuteLoading(stage)

            if (ui.sheet == null) {
                ThemedToastOverlay(
                    toast = ui.toastMessage,
                    onDismiss = { ui.clearToast(it) },
                    modifier = Modifier.align(Alignment.BottomCenter),
                )
            }
        }
    }
}

@Composable
private fun BottomBar(route: String?, onSelect: (String) -> Unit) {
    val g = LocalGlass.current
    val L = LocalLayout.current
    if (L.frostedBars) {
        Row(
            Modifier.fillMaxWidth().background(g.frostedColor).frostedDivider(g.text.copy(alpha = 0.13f), top = true)
                .navigationBarsPadding().height(L.bottomBarHeightDp.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            tabs.forEach { tab ->
                val active = route == tab.route
                val tint = if (active) g.accent else g.textSub
                val label = when (tab.route) {
                    Routes.CATEGORY -> "浏览"
                    Routes.MINE -> "资料库"
                    else -> "推荐"
                }
                Column(
                    Modifier.weight(1f).fillMaxHeight().bounceClick { onSelect(tab.route) },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Icon(tab.icon, null, tint = tint, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.height(3.dp))
                    Text(label, color = tint, fontSize = 10.sp, fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal)
                }
            }
        }
        return
    }
    if (L.flatSurface) {
        GlassBox(Modifier.fillMaxWidth(), shape = RoundedCornerShape(0.dp), strong = true, underlay = g.base) {
            Row(
                Modifier.fillMaxWidth().navigationBarsPadding().height(L.bottomBarHeightDp.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                tabs.forEach { tab ->
                    val selected = route == tab.route
                    val tint = if (selected) g.accent else g.textHint
                    val scale by animateFloatAsState(if (selected) 1.09f else 1f, spring(), label = "tab_scale")
                    Column(
                        Modifier.weight(1f).fillMaxHeight().bounceClick { onSelect(tab.route) },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Icon(tab.icon, if (L.showTabLabels) null else tab.label, tint = tint,
                            modifier = Modifier.size(22.dp).graphicsLayer { scaleX = scale; scaleY = scale })
                        if (L.showTabLabels) {
                            Spacer(Modifier.height(4.dp))
                            Text(tab.label, color = tint, fontSize = 11.sp,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal)
                        }
                    }
                }
            }
        }
        return
    }
    val corner = L.bottomBarCornerDp.dp
    val retro = L.navStyle == NavStyle.RETRO
    val modern = L.navStyle == NavStyle.MODERN
    val tech = L.navStyle == NavStyle.TECH
    val floating = L.navStyle == NavStyle.FLOAT
    val minimal = L.navStyle == NavStyle.MINIMAL
    val navAccent = when {
        retro -> Color(0xFF8A4B2A)
        tech -> Color(0xFF4CE1FF)
        else -> g.accent
    }
    val navText = when {
        retro -> Color(0xFF6F523B)
        tech -> Color(0xFFA9E8F5)
        modern -> if (g.dark) Color(0xFFB7BDC8) else Color(0xFF707784)
        else -> g.textSub
    }
    val navBg = when {
        retro -> Color(0xFFF7E8CE)
        tech -> Color(0xFF050B16)
        modern -> if (g.dark) Color(0xFF101318) else Color(0xFFF8F9FC)
        else -> g.base
    }
    val barShape = when {
        retro -> RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp)
        modern -> RoundedCornerShape(26.dp)
        tech -> RoundedCornerShape(0.dp)
        floating -> RoundedCornerShape(corner)
        else -> RoundedCornerShape(topStart = corner, topEnd = corner)
    }
    val barModifier = when {
        modern -> Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)
        retro -> Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp)
        floating -> Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)
        else -> Modifier.fillMaxWidth()
    }
    GlassBox(barModifier, shape = barShape, strong = !(minimal || modern || retro || tech), underlay = navBg) {
        Column(Modifier.fillMaxWidth().background(navBg)) {
            when {
                retro -> Box(
                    Modifier.fillMaxWidth().height(2.dp).background(
                        Brush.horizontalGradient(
                            listOf(navAccent.copy(alpha = 0.35f), navAccent, navAccent.copy(alpha = 0.35f))
                        )
                    )
                )
                tech -> Box(Modifier.fillMaxWidth().height(1.dp).background(navAccent.copy(alpha = 0.8f)))
                modern -> Box(
                    Modifier.fillMaxWidth().height(1.dp).background(
                        Brush.horizontalGradient(
                            listOf(
                                Color.Transparent,
                                if (g.dark) Color.White.copy(alpha = 0.10f) else Color.Black.copy(alpha = 0.06f),
                                Color.Transparent,
                            )
                        )
                    )
                )
                !minimal -> Box(Modifier.fillMaxWidth().height(1.dp).background(
                    Brush.horizontalGradient(listOf(Color.Transparent, Color.White.copy(alpha = if (g.dark) 0.35f else 0.8f), Color.Transparent))
                ))
            }
            Row(Modifier.fillMaxWidth().height(L.bottomBarHeightDp.dp), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                tabs.forEach { t ->
                    val sel = route == t.route
                    val scale by animateFloatAsState(if (sel) 1.12f else 1f, spring(dampingRatio = 0.45f), label = "tab")
                    val itemShape = when {
                        retro -> RoundedCornerShape(10.dp)
                        modern -> RoundedCornerShape(18.dp)
                        tech -> RoundedCornerShape(4.dp)
                        L.navStyle == NavStyle.PILL -> RoundedCornerShape(18.dp)
                        else -> RoundedCornerShape(14.dp)
                    }
                    val itemBg = when {
                        retro -> if (sel) navAccent.copy(alpha = 0.14f) else Color.Transparent
                        modern -> if (sel) navAccent.copy(alpha = 0.14f) else Color.Transparent
                        tech -> if (sel) navAccent.copy(alpha = 0.16f) else Color.Transparent
                        sel && L.tabIconBg -> g.accent.copy(alpha = 0.18f)
                        else -> Color.Transparent
                    }
                    val itemBorder = when {
                        tech && sel -> Modifier.border(1.dp, navAccent.copy(alpha = 0.85f), itemShape)
                        retro && sel -> Modifier.border(0.8.dp, navAccent.copy(alpha = 0.45f), itemShape)
                        else -> Modifier
                    }
                    val labelFont = when {
                        retro -> FontFamily.Serif
                        tech -> FontFamily.Monospace
                        else -> null
                    }
                    Column(
                        Modifier
                            .width(L.tabWidthDp.dp)
                            .clip(itemShape)
                            .background(itemBg)
                            .then(itemBorder)
                            .bounceClick { onSelect(t.route) }
                            .padding(vertical = 5.dp, horizontal = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Icon(
                            t.icon,
                            t.label,
                            tint = if (sel) navAccent else navText,
                            modifier = Modifier
                                .size(22.dp)
                                .graphicsLayer { scaleX = scale; scaleY = scale },
                        )
                        if (L.showTabLabels) {
                            Spacer(Modifier.height(2.dp))
                            Text(
                                t.label,
                                color = if (sel) navAccent else navText,
                                fontSize = if (tech) 9.sp else 11.sp,
                                fontFamily = labelFont,
                                fontWeight = when {
                                    retro -> FontWeight.Bold
                                    modern -> FontWeight.Medium
                                    tech -> FontWeight.Normal
                                    sel -> FontWeight.SemiBold
                                    else -> FontWeight.Normal
                                },
                                letterSpacing = if (tech) 1.sp else 0.sp,
                            )
                            if (sel && retro) {
                                Spacer(Modifier.height(1.dp))
                                Box(Modifier.width(16.dp).height(1.dp).background(navAccent.copy(alpha = 0.9f)))
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.navigationBarsPadding())
        }
    }
}

@Composable
private fun MiniPlayer(onOpen: () -> Unit) {
    val g = LocalGlass.current
    val L = LocalLayout.current
    if (L.frostedBars) {
        FrostedMiniPlayer(onOpen)
        return
    }
    val ui = LocalUi.current
    val song by AppGraph.player.current.collectAsState()
    val playing by AppGraph.player.isPlaying.collectAsState()
    val duration by AppGraph.player.duration.collectAsState()
    val pos = rememberPlayerPosition(500)
    val appearance by AppGraph.settings.state.collectAsState()
    val qualityMap by AppGraph.sources.resolvedQuality.collectAsState()
    val s = song ?: return
    val targetQuality = AppGraph.player.quality()
    val q: Quality = qualityMap[s.key] ?: AppGraph.library.download(s.key)?.quality ?: targetQuality

    val rotation = remember { Animatable(0f) }
    LaunchedEffect(playing) {
        if (playing) while (isActive) rotation.animateTo(rotation.value + 360f, tween(16_000, easing = LinearEasing))
    }
    var dragX by remember { mutableFloatStateOf(0f) }
    val dragAnim by animateFloatAsState(dragX, spring(stiffness = 500f), label = "drag")
    val miniShape = RoundedCornerShape(if (L.flatSurface) 0.dp else L.miniCornerDp.dp)
    val hPad = if (L.flatSurface) 0.dp else if (L.miniStyle == MiniStyle.FLOAT) 20.dp else if (L.miniStyle == MiniStyle.COMPACT) 8.dp else 12.dp
    val vPad = if (L.flatSurface) 0.dp else if (L.miniStyle == MiniStyle.FLOAT) 10.dp else 6.dp

    GlassBox(
        Modifier.fillMaxWidth().padding(horizontal = hPad, vertical = vPad).height(if (L.flatSurface) 56.dp else L.miniHeightDp.dp),
        shape = miniShape,
        strong = L.flatSurface || L.miniStyle != MiniStyle.COMPACT,
        underlay = g.base,
    ) {
        Row(
            Modifier
                .fillMaxSize()
                .bounceClick(onClick = onOpen)
                .pointerInput(Unit) {
                    val threshold = 42.dp.toPx()
                    detectHorizontalDragGestures(
                        onDragEnd = {
                            if (dragX < -threshold) AppGraph.player.next() else if (dragX > threshold) AppGraph.player.prev()
                            dragX = 0f
                        },
                        onDragCancel = { dragX = 0f },
                    ) { _, d -> dragX = (dragX + d).coerceIn(-260f, 260f) }
                }
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SongCover(
                s, if (appearance.uiCustomized) L.miniCoverSizeDp.dp else 44.dp,
                shape = if (!appearance.uiCustomized || L.miniRoundCover) CircleShape else RoundedCornerShape(L.songCoverRadiusDp.dp),
                px = 150,
                modifier = Modifier.graphicsLayer { rotationZ = rotation.value % 360f },
            )
            Spacer(Modifier.width(10.dp))
            Column(
                Modifier.weight(1f).offset { IntOffset(dragAnim.roundToInt(), 0) }
                    .graphicsLayer { alpha = 1f - (abs(dragAnim) / 300f).coerceIn(0f, 0.7f) },
            ) {
                val label = remember(s.title, s.artist, g.textSub) {
                    buildAnnotatedString {
                        append(s.title)
                        if (s.artist.isNotBlank()) withStyle(SpanStyle(color = g.textSub, fontWeight = FontWeight.Normal)) {
                            append(" - ")
                            append(s.artist)
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(label, color = g.text, fontSize = 14.sp, fontWeight = FontWeight.Medium,
                        maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                    if (L.showMiniQuality) {
                        Spacer(Modifier.width(6.dp))
                        SmallTag(q.label, g.accent)
                    }
                }
            }
            if (L.showMiniProgress) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.size(42.dp)) {
                    CircularProgressIndicator(
                        progress = { if (duration > 0) (pos.value.toFloat() / duration).coerceIn(0f, 1f) else 0f }, modifier = Modifier.size(36.dp), color = g.accent,
                        trackColor = g.text.copy(alpha = 0.12f), strokeWidth = 1.5.dp,
                    )
                    IconButton(onClick = { AppGraph.player.toggle() }, modifier = Modifier.size(36.dp)) {
                        Icon(if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, "播放/暂停", tint = g.text)
                    }
                }
            } else {
                IconButton(onClick = { AppGraph.player.toggle() }) {
                    Icon(if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, "播放/暂停", tint = g.text)
                }
            }
            if (L.showMiniQueue) {
                IconButton(onClick = { ui.open(SheetReq.Queue) }) {
                    Icon(Icons.AutoMirrored.Rounded.QueueMusic, "播放队列", tint = g.text)
                }
            }
        }
    }
}

@Composable
private fun FrostedMiniPlayer(onOpen: () -> Unit) {
    val g = LocalGlass.current
    val layout = LocalLayout.current
    val ui = LocalUi.current
    val current by AppGraph.player.current.collectAsState()
    val playing by AppGraph.player.isPlaying.collectAsState()
    val duration by AppGraph.player.duration.collectAsState()
    val position = rememberPlayerPosition(300)
    val song = current ?: return
    val shape = RoundedCornerShape(layout.miniCornerDp.dp)
    var horizontalDrag by remember { mutableFloatStateOf(0f) }
    Box(
        Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp).height(58.dp)
            .shadow(5.dp, shape).clip(shape).background(g.frostedColor)
            .bounceClick(onClick = onOpen)
            .pointerInput(Unit) {
                val threshold = 42.dp.toPx()
                detectHorizontalDragGestures(
                    onDragEnd = {
                        if (horizontalDrag < -threshold) AppGraph.player.next()
                        else if (horizontalDrag > threshold) AppGraph.player.prev()
                        horizontalDrag = 0f
                    },
                    onDragCancel = { horizontalDrag = 0f },
                ) { _, delta -> horizontalDrag += delta }
            },
    ) {
        Row(
            Modifier.fillMaxSize().padding(start = 8.dp, end = 3.dp, bottom = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SongCover(song, 44.dp, shape = RoundedCornerShape(6.dp), px = 150)
            Spacer(Modifier.width(10.dp))
            Text(song.title, color = g.text, fontSize = 15.sp, maxLines = 1,
                overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            IconButton(onClick = { AppGraph.player.toggle() }, modifier = Modifier.size(40.dp)) {
                Icon(if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    "播放/暂停", tint = g.text, modifier = Modifier.size(25.dp))
            }
            IconButton(onClick = { AppGraph.player.next() }, modifier = Modifier.size(36.dp)) {
                Icon(Icons.Rounded.SkipNext, "下一首", tint = g.text, modifier = Modifier.size(23.dp))
            }
            IconButton(onClick = { ui.open(SheetReq.Queue) }, modifier = Modifier.size(34.dp)) {
                Icon(Icons.AutoMirrored.Rounded.QueueMusic, "播放队列", tint = g.textSub, modifier = Modifier.size(18.dp))
            }
        }
        val track = g.text.copy(alpha = 0.11f)
        Canvas(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(2.dp)) {
            val fraction = if (duration > 0) (position.value.toFloat() / duration).coerceIn(0f, 1f) else 0f
            val y = size.height / 2f
            drawLine(track, Offset(0f, y), Offset(size.width, y), size.height)
            if (fraction > 0f) drawLine(g.accent, Offset(0f, y), Offset(size.width * fraction, y), size.height)
        }
    }
}
