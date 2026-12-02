package com.liuli.music.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.NavigateBefore
import androidx.compose.material.icons.automirrored.rounded.NavigateNext
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.PlayCircleFilled
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.liuli.music.AppGraph
import com.liuli.music.data.SearchPage
import com.liuli.music.data.Source
import com.liuli.music.ui.LocalBottomPad
import com.liuli.music.ui.LocalUi
import com.liuli.music.ui.SheetReq
import com.liuli.music.ui.components.Chip
import com.liuli.music.ui.components.EmptyHint
import com.liuli.music.ui.components.SectionTitle
import com.liuli.music.ui.components.SkeletonBlock
import com.liuli.music.ui.components.SkeletonGroup
import com.liuli.music.ui.components.SongRow
import com.liuli.music.ui.components.SongSkeleton
import com.liuli.music.ui.components.WrapRow
import com.liuli.music.ui.components.bounceClick
import com.liuli.music.ui.components.frostedDivider
import com.liuli.music.ui.theme.LocalGlass
import com.liuli.music.ui.theme.LocalLayout
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

class SearchViewModel : ViewModel() {
    companion object {
        /** 每页 20 首，翻页才加载下一批，手机端只保留当前页 */
        const val PAGE_SIZE = 20
    }

    var input by mutableStateOf("")
    var keyword by mutableStateOf("")
        private set
    var source by mutableStateOf(
        AppGraph.settings.value.let { cfg ->
            Source.entries.firstOrNull { it.name == cfg.searchSource && it.searchable && cfg.isSourceEnabled(it) }
        },
    )
        private set
    var page by mutableIntStateOf(1)
        private set
    var result by mutableStateOf<SearchPage?>(null)
        private set
    var loading by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set

    private var job: Job? = null
    /** 只缓存最近 4 页，来回翻页不重复请求，也不会越积越多 */
    private val pageCache = object : LinkedHashMap<String, SearchPage>(8, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, SearchPage>?) = size > 4
    }

    fun submit(text: String = input) {
        val k = text.trim()
        if (k.isEmpty()) return
        input = k
        keyword = k
        page = 1
        AppGraph.settings.addSearchHistory(k)
        load()
    }

    fun goPage(p: Int) {
        if (p < 1 || loading) return
        page = p
        load()
    }

    fun changeSource(s: Source?) {
        source = s
        AppGraph.settings.update { it.copy(searchSource = s?.name ?: "ALL") }
        if (keyword.isNotEmpty()) {
            page = 1
            load()
        }
    }

    fun clearResult() {
        keyword = ""
        result = null
        error = null
    }

    private fun load() {
        job?.cancel()
        val loggedTag = AppGraph.accounts.value.loggedSources().joinToString(",") { it.name }
        val disabledTag = AppGraph.settings.value.disabledSources.sorted().joinToString(",")
        val cacheKey = "$keyword|${source?.name}|$page|$loggedTag|$disabledTag"
        pageCache[cacheKey]?.let {
            result = it
            error = null
            return
        }
        loading = true
        error = null
        val k = keyword
        val s = source
        val p = page
        job = viewModelScope.launch {
            try {
                val r = AppGraph.sources.search(k, s, p, PAGE_SIZE)
                pageCache[cacheKey] = r
                result = r
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                error = e.message ?: "搜索失败"
            } finally {
                loading = false
            }
        }
    }
}

@Composable
fun SearchScreen(initial: String) {
    val g = LocalGlass.current
    val ui = LocalUi.current
    val vm: SearchViewModel = viewModel()
    val largeTitles = LocalLayout.current.largeTitles
    val focus = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val settings by AppGraph.settings.state.collectAsState()
    val hot by AppGraph.home.hotSearch.collectAsState()
    var hotLocal by remember { mutableStateOf<List<String>>(emptyList()) }
    val current by AppGraph.player.current.collectAsState()
    val playing by AppGraph.player.isPlaying.collectAsState()
    val downloaded by AppGraph.library.downloadedKeys.collectAsState()
    val listState = rememberLazyListState()

    LaunchedEffect(Unit) {
        if (initial.isNotBlank() && vm.keyword != initial) vm.submit(initial)
        else if (vm.keyword.isEmpty() && !largeTitles) runCatching { focus.requestFocus() }
        // 进入搜索页才去拉热搜，首页不做
        if (hot.isEmpty() && hotLocal.isEmpty()) {
            hotLocal = runCatching { AppGraph.sources.netease.hotSearch() }.getOrDefault(emptyList())
        }
    }
    LaunchedEffect(vm.page, vm.keyword, vm.source) { listState.scrollToItem(0) }

    Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            if (!largeTitles) {
                IconButton(onClick = { ui.nav.popBackStack() }) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, "返回", tint = g.text)
                }
            }
            val searchFill = if (largeTitles) {
                if (g.dark) Color(0xFF1C1C1E) else Color(0xFFEEEEF0)
            } else if (LocalLayout.current.flatSurface) {
                if (g.dark) Color(0xFF26262E) else Color(0xFFEFEFF3)
            } else g.text.copy(alpha = 0.08f)
            Box(Modifier.weight(1f).height(36.dp).clip(if (largeTitles) RoundedCornerShape(10.dp) else CircleShape).background(searchFill)) {
                Row(Modifier.fillMaxSize().padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Rounded.Search, if (largeTitles) "搜索" else null, tint = g.textHint,
                        modifier = Modifier.size(18.dp).then(if (largeTitles) Modifier.bounceClick {
                            focusManager.clearFocus()
                            vm.submit()
                        } else Modifier),
                    )
                    Spacer(Modifier.width(8.dp))
                    Box(Modifier.weight(1f)) {
                        if (vm.input.isEmpty()) Text("搜索歌曲、歌手", color = g.textHint, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        BasicTextField(
                            value = vm.input,
                            onValueChange = { vm.input = it },
                            singleLine = true,
                            textStyle = TextStyle(color = g.text, fontSize = 14.sp),
                            cursorBrush = SolidColor(g.accent),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(onSearch = {
                                focusManager.clearFocus()
                                vm.submit()
                            }),
                            modifier = Modifier.fillMaxWidth().focusRequester(focus),
                        )
                    }
                    if (vm.input.isNotEmpty()) {
                        Icon(
                            Icons.Rounded.Close, "清空", tint = g.textHint,
                            modifier = Modifier.size(18.dp).bounceClick {
                                vm.input = ""
                                vm.clearResult()
                                runCatching { focus.requestFocus() }
                            },
                        )
                    }
                }
            }
            Text(
                if (largeTitles) "取消" else "搜索", color = g.accent, fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 10.dp).bounceClick {
                    focusManager.clearFocus()
                    if (largeTitles) ui.nav.popBackStack() else vm.submit()
                },
            )
        }
        val accounts by AppGraph.accounts.state.collectAsState()
        val enabledSearchable = remember(settings.disabledSources) { settings.enabledSearchSources() }
        val loggedSources = remember(accounts, enabledSearchable) {
            accounts.loggedSources().filter { it in enabledSearchable }
        }
        val loggedSet = remember(loggedSources) { loggedSources.toSet() }
        val hasPaused = settings.disabledSources.isNotEmpty()
        LaunchedEffect(settings.disabledSources) {
            val cur = vm.source
            if (cur != null && !settings.isSourceEnabled(cur)) {
                vm.changeSource(null)
            }
        }
        val sourceOptions = remember(loggedSources, enabledSearchable) {
            val prioritized = enabledSearchable.filter { it in loggedSet } + enabledSearchable.filter { it !in loggedSet }
            listOf<Source?>(null) + prioritized
        }
        if (vm.keyword.isNotEmpty()) LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(sourceOptions, key = { it?.name ?: "ALL" }) { s ->
                val text = when {
                    s == null -> when {
                        loggedSources.isNotEmpty() && hasPaused -> "已启用平台（优先已登录）"
                        loggedSources.isNotEmpty() -> "全部平台（优先已登录）"
                        hasPaused -> "全部已启用"
                        else -> "全部平台"
                    }
                    settings.isSourceAutoBlocked(s) -> "${s.label} · 暂不可用"
                    s in loggedSet -> "${s.label} · 已登录"
                    else -> s.label
                }
                Chip(text, vm.source == s) { vm.changeSource(s) }
            }
        }

        AnimatedContent(
            targetState = vm.keyword.isEmpty(),
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "search", modifier = Modifier.weight(1f),
        ) { idle ->
            if (idle) {
                SearchIdle(settings.searchHistory, hot.ifEmpty { hotLocal }) { k ->
                    focusManager.clearFocus()
                    vm.submit(k)
                }
            } else {
                val r = vm.result
                LazyColumn(state = listState, contentPadding = PaddingValues(bottom = LocalBottomPad.current + 16.dp)) {
                    if (r != null && r.songs.isNotEmpty() && !vm.loading) {
                        item(key = "head") {
                            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                                Row(
                                    Modifier.bounceClick { AppGraph.player.playList(r.songs) },
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(Icons.Rounded.PlayCircleFilled, null, tint = g.accent, modifier = Modifier.size(22.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("播放本页", color = g.text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                                }
                                Spacer(Modifier.weight(1f))
                                Text("约 ${r.total} 条结果", color = g.textHint, fontSize = 12.sp)
                            }
                        }
                    }
                    when {
                        vm.loading -> item(key = "loading") { SongSkeleton(8) }
                        vm.error != null -> item(key = "err") { EmptyHint("${vm.error}\n点下一页或换个平台试试") }
                        r != null && r.songs.isEmpty() -> item(key = "none") { EmptyHint("没有找到相关歌曲") }
                        r != null -> itemsIndexed(r.songs, key = { i, s -> "$i-${s.key}" }) { i, s ->
                            SongRow(
                                s,
                                    isCurrent = current?.key == s.key,
                                isPlaying = playing,
                                downloaded = s.key in downloaded,
                                onMore = { ui.open(SheetReq.SongMenu(s)) },
                            ) { AppGraph.player.playNow(s) }
                        }
                    }
                    item(key = "pager") { Pager(vm) }
                }
            }
        }
    }
}

@Composable
private fun Pager(vm: SearchViewModel) {
    val g = LocalGlass.current
    val r = vm.result
    val totalPages = r?.let { ((it.total + SearchViewModel.PAGE_SIZE - 1) / SearchViewModel.PAGE_SIZE).coerceAtLeast(1) }
    Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
        PageButton("上一页", Icons.AutoMirrored.Rounded.NavigateBefore, enabled = vm.page > 1 && !vm.loading, leading = true) { vm.goPage(vm.page - 1) }
        Text(
            "第 ${vm.page} 页" + (totalPages?.let { " / $it" } ?: ""),
            color = g.textSub, fontSize = 13.sp, modifier = Modifier.padding(horizontal = 16.dp),
        )
        val hasMore = (r?.hasMore ?: false) || vm.error != null
        PageButton("下一页", Icons.AutoMirrored.Rounded.NavigateNext, enabled = hasMore && !vm.loading, leading = false) { vm.goPage(vm.page + 1) }
    }
}

@Composable
private fun PageButton(text: String, icon: androidx.compose.ui.graphics.vector.ImageVector, enabled: Boolean, leading: Boolean, onClick: () -> Unit) {
    val g = LocalGlass.current
    val c = if (enabled) g.text else g.textHint.copy(alpha = 0.4f)
    Row(
        Modifier.clip(RoundedCornerShape(50)).background(if (enabled) g.glassStrong else g.glass)
            .bounceClick(enabled = enabled, onClick = onClick).padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leading) Icon(icon, null, tint = c, modifier = Modifier.size(18.dp))
        Text(text, color = c, fontSize = 13.sp)
        if (!leading) Icon(icon, null, tint = c, modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun SearchIdle(history: List<String>, hot: List<String>, onPick: (String) -> Unit) {
    if (LocalLayout.current.largeTitles) {
        SakuraSearchIdle(history, hot, onPick)
        return
    }
    val g = LocalGlass.current
    val words = remember(hot) { hot.distinct().take(20) }
    val card = if (LocalLayout.current.flatSurface) g.glassStrong else g.glassStrong.copy(alpha = 0.90f)
    LazyColumn(contentPadding = PaddingValues(bottom = LocalBottomPad.current + 16.dp)) {
        if (history.isNotEmpty()) {
            item(key = "histTitle") {
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("搜索历史", color = g.text, fontSize = 17.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    Text("清空", color = g.textHint, fontSize = 12.sp, modifier = Modifier.bounceClick {
                        AppGraph.settings.update { it.copy(searchHistory = emptyList()) }
                    }.padding(8.dp))
                }
            }
            item(key = "hist") {
                WrapRow(Modifier.padding(horizontal = 16.dp)) {
                    history.forEach { word ->
                        Text(
                            word, color = g.textSub, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.clip(CircleShape).background(g.text.copy(alpha = 0.06f))
                                .bounceClick { onPick(word) }.padding(horizontal = 12.dp, vertical = 6.dp),
                        )
                    }
                }
            }
        }
        item(key = "hotTitle") {
            Box(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 12.dp)
                .clip(RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp)).background(card)) {
                SectionTitle("热搜榜")
            }
        }
        if (words.isEmpty()) item(key = "hotEmpty") {
            Column(Modifier.padding(horizontal = 16.dp).fillMaxWidth()
                .clip(RoundedCornerShape(bottomStart = 12.dp, bottomEnd = 12.dp))
                .background(card).padding(horizontal = 16.dp, vertical = 8.dp)) {
                SkeletonGroup { alpha ->
                    repeat(5) {
                        SkeletonBlock(Modifier.padding(vertical = 10.dp).fillMaxWidth(0.55f).height(14.dp), alpha, 6.dp)
                    }
                }
            }
        }
        itemsIndexed(words, key = { _, word -> "hot_$word" }) { i, word ->
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp)
                    .clip(RoundedCornerShape(
                        bottomStart = if (i == words.lastIndex) 12.dp else 0.dp,
                        bottomEnd = if (i == words.lastIndex) 12.dp else 0.dp,
                    )).background(card).bounceClick { onPick(word) }.padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "${i + 1}", color = if (i < 3) Color(0xFFEC4141) else g.textHint, fontSize = 15.sp,
                    fontWeight = if (i < 3) FontWeight.Bold else FontWeight.Medium,
                    modifier = Modifier.width(28.dp),
                )
                Text(word, color = g.text, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun SakuraSearchIdle(history: List<String>, hot: List<String>, onPick: (String) -> Unit) {
    val g = LocalGlass.current
    val hotWords = remember(hot) { hot.distinct().take(20) }
    LazyColumn(
        modifier = Modifier.fillMaxSize().background(g.base),
        contentPadding = PaddingValues(bottom = LocalBottomPad.current + 16.dp),
    ) {
        item(key = "recent_title") {
            Row(Modifier.fillMaxWidth().padding(start = 18.dp, end = 16.dp, top = 12.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Text("最近搜索", color = g.text, fontSize = 22.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                if (history.isNotEmpty()) Text(
                    "清除", color = g.accent, fontSize = 13.sp, modifier = Modifier.bounceClick {
                        AppGraph.settings.update { it.copy(searchHistory = emptyList()) }
                    }.padding(6.dp),
                )
            }
        }
        itemsIndexed(history, key = { _, query -> "recent_$query" }) { _, query ->
            SakuraSearchTerm(query, null, onPick)
        }
        item(key = "popular_title") { SectionTitle("热门搜索") }
        itemsIndexed(hotWords, key = { _, query -> "popular_$query" }) { index, query ->
            SakuraSearchTerm(query, index + 1, onPick)
        }
    }
}

@Composable
private fun SakuraSearchTerm(query: String, rank: Int?, onPick: (String) -> Unit) {
    val g = LocalGlass.current
    Row(
        Modifier.fillMaxWidth().bounceClick { onPick(query) }.padding(horizontal = 18.dp)
            .height(44.dp).frostedDivider(g.text.copy(alpha = 0.11f)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (rank == null) Icon(Icons.Rounded.Search, null, tint = g.textSub, modifier = Modifier.size(17.dp))
        else Text("$rank", color = g.textSub, fontSize = 13.sp, modifier = Modifier.width(20.dp))
        Spacer(Modifier.width(9.dp))
        Text(query, color = g.text, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
