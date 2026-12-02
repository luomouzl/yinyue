package com.liuli.music.ui.screens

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.liuli.music.AppGraph
import com.liuli.music.data.Catalog
import com.liuli.music.data.PlaylistInfo
import com.liuli.music.ui.LocalBottomPad
import com.liuli.music.ui.LocalUi
import com.liuli.music.ui.Routes
import com.liuli.music.ui.components.Chip
import com.liuli.music.ui.components.EmptyHint
import com.liuli.music.ui.components.GlassBox
import com.liuli.music.ui.components.LargeTitlePage
import com.liuli.music.ui.components.SectionTitle
import com.liuli.music.ui.components.SongSkeleton
import com.liuli.music.ui.components.WrapRow
import com.liuli.music.ui.components.bounceClick
import com.liuli.music.ui.theme.LocalGlass
import com.liuli.music.ui.theme.LocalLayout
import kotlinx.coroutines.launch

@Composable
fun CategoryScreen() {
    if (LocalLayout.current.largeTitles) {
        SakuraBrowseScreen()
        return
    }
    val g = LocalGlass.current
    val ui = LocalUi.current
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = LocalBottomPad.current + 16.dp)) {
        item(key = "head") {
            Column(Modifier.windowInsetsPadding(WindowInsets.statusBars).padding(16.dp)) {
                Text("分类", color = g.text, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(10.dp))
                GlassBox(Modifier.fillMaxWidth().height(42.dp).bounceClick { ui.navigate("search?q=") }, shape = RoundedCornerShape(21.dp)) {
                    Row(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Search, null, tint = g.textHint, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("搜索", color = g.textHint, fontSize = 14.sp)
                    }
                }
            }
        }
        item(key = "styleTitle") { SectionTitle("风格推荐") }
        item(key = "styles") {
            Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Catalog.styles.chunked(2).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        row.forEach { st ->
                            Box(Modifier.weight(1f)) { StyleCard(st, wide = true) { ui.navigate(Routes.playlist("style", st.id)) } }
                        }
                    }
                }
            }
        }
        Catalog.categoryGroups.forEach { (group, cats) ->
            item(key = "g_$group") {
                Column {
                    SectionTitle(group)
                    WrapRow(Modifier.padding(horizontal = 16.dp)) {
                        cats.forEach { c -> Chip(c, false) { ui.navigate(Routes.catList(c)) } }
                    }
                }
            }
        }
    }
}

private val browseGradients = listOf(
    Color(0xFFFFCCD7) to Color(0xFFF5AFC8),
    Color(0xFFE1D6FA) to Color(0xFFC9BDF0),
    Color(0xFFCFE6FF) to Color(0xFFAECDF4),
    Color(0xFFD4EEE2) to Color(0xFFA8DCC9),
    Color(0xFFFFE5C6) to Color(0xFFF5C990),
    Color(0xFFF1DDF4) to Color(0xFFDFB6EC),
)

@Composable
private fun SakuraBrowseScreen() {
    val g = LocalGlass.current
    val ui = LocalUi.current
    LargeTitlePage("浏览", action = {
        IconButton(onClick = { ui.navigate("search?q=") }) {
            Icon(Icons.Rounded.Search, "搜索", tint = g.accent)
        }
    }) {
        Catalog.categoryGroups.forEach { (group, categories) ->
            item(key = "sakura_group_$group") { SectionTitle(group) }
            items(categories.chunked(2), key = { "$group:${it[0]}" }) { row ->
                Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    row.forEach { category ->
                        BrowseTile(category, Modifier.weight(1f)) { ui.navigate(Routes.catList(category)) }
                    }
                    if (row.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
        item(key = "sakura_radio_title") { SectionTitle("风格电台") }
        items(Catalog.styles.chunked(2), key = { "radio:${it[0].id}" }) { row ->
            Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 5.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { style ->
                    Box(Modifier.weight(1f)) { StyleCard(style, wide = true) { ui.navigate(Routes.playlist("style", style.id)) } }
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun BrowseTile(label: String, modifier: Modifier, onClick: () -> Unit) {
    val g = LocalGlass.current
    val gradient = remember(label, g.dark) {
        val (first, second) = browseGradients[Math.floorMod(label.hashCode(), browseGradients.size)]
        if (g.dark) Brush.linearGradient(listOf(lerp(first, Color.Black, 0.62f), lerp(second, Color.Black, 0.68f)))
        else Brush.linearGradient(listOf(first, second))
    }
    Box(
        modifier.height(72.dp).clip(RoundedCornerShape(10.dp)).background(gradient)
            .bounceClick(onClick = onClick).padding(12.dp),
        contentAlignment = Alignment.BottomStart,
    ) {
        Text(label, color = if (g.dark) Color.White else Color(0xFF25212D), fontSize = 16.sp,
            fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

class CatListVM(private val cat: String) : ViewModel() {
    var list by mutableStateOf<List<PlaylistInfo>>(emptyList())
    var loading by mutableStateOf(false)
    var more by mutableStateOf(true)
    var errorMsg by mutableStateOf<String?>(null)

    init {
        loadMore()
    }

    fun loadMore() {
        if (loading || !more) return
        loading = true
        viewModelScope.launch {
            try {
                val (page, hasMore) = AppGraph.sources.netease.topPlaylists(cat, list.size, 30)
                list = (list + page).distinctBy { it.id }
                more = hasMore && page.isNotEmpty()
                errorMsg = null
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                errorMsg = e.message ?: "加载失败"
            } finally {
                loading = false
            }
        }
    }
}

@Composable
fun CatPlaylistsScreen(cat: String) {
    val g = LocalGlass.current
    val ui = LocalUi.current
    val vm: CatListVM = viewModel(key = "cat_$cat") { CatListVM(cat) }
    Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars)) {
        Row(Modifier.padding(horizontal = 4.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { ui.nav.popBackStack() }) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "返回", tint = g.text) }
            Text("$cat · 精选歌单", color = g.text, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        }
        LazyColumn(contentPadding = PaddingValues(bottom = LocalBottomPad.current + 16.dp)) {
            items(vm.list.chunked(3), key = { row -> row.first().id }) { row ->
                Row(Modifier.padding(horizontal = 16.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    row.forEach { p -> PlaylistCard(p, Modifier.weight(1f)) { ui.navigate(Routes.playlist("netease", p.id)) } }
                    repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
            item(key = "footer") {
                when {
                    vm.loading -> SongSkeleton(2)
                    vm.errorMsg != null -> EmptyHint("加载失败：${vm.errorMsg}")
                    vm.more -> Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                        // 点击才加载更多，不一次性全部拉下来
                        Text(
                            "加载更多", color = g.text, fontSize = 14.sp,
                            modifier = Modifier.clip(RoundedCornerShape(50)).background(g.glassStrong).bounceClick { vm.loadMore() }
                                .padding(horizontal = 24.dp, vertical = 10.dp),
                        )
                    }
                    else -> EmptyHint("没有更多了")
                }
            }
        }
    }
}
