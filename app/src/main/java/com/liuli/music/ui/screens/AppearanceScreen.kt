package com.liuli.music.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.liuli.music.AppGraph
import com.liuli.music.data.BaseStyle
import com.liuli.music.data.HomeBlock
import com.liuli.music.data.MiniStyle
import com.liuli.music.data.NavStyle
import com.liuli.music.data.PlayerStyle
import com.liuli.music.data.ThemeMode
import com.liuli.music.data.UiLayout
import com.liuli.music.data.UiPreset
import com.liuli.music.ui.LocalBottomPad
import com.liuli.music.ui.LocalUi
import com.liuli.music.ui.components.Chip
import com.liuli.music.ui.components.GlassBox
import com.liuli.music.ui.components.SwitchRow
import com.liuli.music.ui.components.WrapRow
import com.liuli.music.ui.components.accentSlider
import com.liuli.music.ui.components.bounceClick
import com.liuli.music.ui.theme.Accents
import com.liuli.music.ui.theme.LocalGlass

/** 一键主题预设与常用外观设置。 */
@Composable
fun AppearanceScreen() {
    val g = LocalGlass.current
    val ui = LocalUi.current
    val s by AppGraph.settings.state.collectAsState()
    val L = s.ui
    val appCtx = androidx.compose.ui.platform.LocalContext.current

    fun edit(block: (UiLayout) -> UiLayout) {
        AppGraph.settings.update { it.copy(ui = block(it.ui), uiCustomized = true) }
    }

    Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars)) {
        Row(Modifier.padding(horizontal = 4.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { ui.nav.popBackStack() }) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "返回", tint = g.text) }
            Text("外观主题", color = g.text, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        }
        LazyColumn(
            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = LocalBottomPad.current + 32.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                GlassBox(Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
                    Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                if (s.uiCustomized) "当前：自定义（基于「${s.uiPreset.label}」）" else "当前主题：${s.uiPreset.label}",
                                color = g.text, fontSize = 15.5.sp, fontWeight = FontWeight.Bold,
                            )
                            Text(
                                "选择主题后，可在下方调整外观。",
                                color = g.textHint, fontSize = 12.sp, modifier = Modifier.padding(top = 3.dp),
                            )
                        }
                        if (s.uiCustomized) {
                            Chip("还原", false) {
                                AppGraph.settings.update { s.uiPreset.applyTo(it) }
                                ui.toast("已还原「${s.uiPreset.label}」")
                            }
                        }
                    }
                }
            }

            item {
                Text("精选一键主题", color = g.accent, fontSize = 14.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
            }
            items(UiPreset.featured, key = { it.name }) { p ->
                val sel = !s.uiCustomized && s.uiPreset == p
                GlassBox(
                    Modifier.fillMaxWidth().bounceClick {
                        AppGraph.settings.update { p.applyTo(it) }
                        ui.toast("已一键切换「${p.label}」")
                    },
                    shape = RoundedCornerShape(16.dp),
                    strong = sel,
                ) {
                    Row(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(34.dp).clip(CircleShape).background(Accents.getOrElse(p.accentIndex) { Accents[0] }.color))
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(p.label, color = if (sel) g.accent else g.text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                            Text(p.desc, color = g.textHint, fontSize = 11.sp)
                        }
                        if (sel) Icon(Icons.Rounded.Check, null, tint = g.accent)
                    }
                }
            }

            item {
                Text("常用快捷修改", color = g.accent, fontSize = 14.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
            }

            item {
                LabSection("常用外观微调（展开修改）", initialOpen = false) {
                    ChoiceCtl("主题模式", ThemeMode.entries, s.themeMode, { it.label }) { m ->
                        AppGraph.settings.update { it.copy(themeMode = m, uiCustomized = true) }
                    }
                    ChoiceCtl("主题色（自动同步图标配色）", Accents.indices.toList(), s.accentIndex.coerceIn(0, Accents.lastIndex), { Accents[it].name }) { i ->
                        AppGraph.settings.update {
                            it.copy(
                                accentIndex = i,
                                ui = it.ui.copy(iconPack = com.liuli.music.data.VisualAssets.iconPackForAccent(i)),
                                uiCustomized = true,
                            )
                        }
                    }
                    ChoiceCtl("底部导航风格", NavStyle.entries, L.navStyle, { it.label }) { edit { c -> c.copy(navStyle = it) } }
                    ChoiceCtl("播放器样式", PlayerStyle.entries, s.playerStyle, { it.label }) { st ->
                        AppGraph.settings.update { it.copy(playerStyle = st, uiCustomized = true) }
                    }
                    ChoiceCtl(
                        "个人页全屏双图背景",
                        listOf(0, 1, 2, 3, 4),
                        s.bannerIndex.coerceIn(0, 4),
                        { listOf("暖咖小猫", "晴空晨曦", "海蓝鲸语", "奶油小熊", "灰白涂鸦猫")[it] },
                    ) { idx ->
                        AppGraph.settings.update { st -> st.copy(bannerIndex = idx, uiCustomized = true) }
                    }
                    ChoiceCtl("功能图标包", com.liuli.music.data.IconPack.entries, L.iconPack, { it.label }) { ip -> edit { c -> c.copy(iconPack = ip) } }
                    ChoiceCtl("桌面软件图标", com.liuli.music.data.AppIconPack.entries, s.appIcon, { it.label }) { ip ->
                        AppGraph.settings.update { st -> st.copy(appIcon = ip) }
                        com.liuli.music.data.LauncherIcon.apply(appCtx, ip)
                    }
                    BoolCtl("启用海蓝鲸语插画", L.whaleTheme) {
                        edit { c -> c.copy(whaleTheme = it, ragdollTheme = if (it) false else c.ragdollTheme, bearTheme = if (it) false else c.bearTheme, catTheme = if (it) false else c.catTheme) }
                    }
                    BoolCtl("启用暖咖小猫插画", L.ragdollTheme) {
                        edit { c -> c.copy(ragdollTheme = it, whaleTheme = if (it) false else c.whaleTheme, bearTheme = if (it) false else c.bearTheme, catTheme = if (it) false else c.catTheme) }
                    }
                    BoolCtl("启用奶油小熊插画", L.bearTheme) {
                        edit { c -> c.copy(bearTheme = it, whaleTheme = if (it) false else c.whaleTheme, ragdollTheme = if (it) false else c.ragdollTheme, catTheme = if (it) false else c.catTheme) }
                    }
                    BoolCtl("启用灰白涂鸦猫插画", L.catTheme) {
                        edit { c -> c.copy(catTheme = it, whaleTheme = if (it) false else c.whaleTheme, ragdollTheme = if (it) false else c.ragdollTheme, bearTheme = if (it) false else c.bearTheme) }
                    }
                }
            }

            item {
                LabSection("更多细节微调（选调）", initialOpen = false) {
                    ChoiceCtl("底色风格", BaseStyle.entries, L.baseStyle, { it.label }) { edit { c -> c.copy(baseStyle = it) } }
                    ChoiceCtl("迷你播放条形态", MiniStyle.entries, L.miniStyle, { it.label }) { edit { c -> c.copy(miniStyle = it) } }
                    BoolCtl("动态极光光晕", L.aurora) { edit { c -> c.copy(aurora = it) } }
                    IntCtl("全局圆角", L.cornerDp, 6, 34) { edit { c -> c.copy(cornerDp = it) } }
                    FloatCtl("毛玻璃强度", L.glassStrength, 0.3f, 1.5f) { edit { c -> c.copy(glassStrength = it) } }
                    IntCtl("歌单列数", L.gridColumns, 2, 4, "列") { edit { c -> c.copy(gridColumns = it) } }
                }
            }
        }
    }
}

@Composable
private fun LabSection(title: String, initialOpen: Boolean = false, content: @Composable ColumnScope.() -> Unit) {
    val g = LocalGlass.current
    var open by rememberSaveable { mutableStateOf(initialOpen) }
    GlassBox(Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
        Column(Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
            Row(
                Modifier.fillMaxWidth().bounceClick { open = !open }.padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(title, color = g.text, fontSize = 15.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Icon(if (open) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown, null, tint = g.textSub)
            }
            if (open) content()
        }
    }
}

@Composable
private fun BoolCtl(label: String, value: Boolean, onChange: (Boolean) -> Unit) {
    SwitchRow(label, null, value, onChange)
}

@Composable
private fun IntCtl(label: String, value: Int, min: Int, max: Int, suffix: String = "dp", onChange: (Int) -> Unit) {
    val g = LocalGlass.current
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, color = g.text, fontSize = 13.sp, modifier = Modifier.weight(1f))
            Text("$value $suffix", color = g.accent, fontSize = 12.sp)
        }
        Slider(
            value = value.toFloat().coerceIn(min.toFloat(), max.toFloat()),
            onValueChange = { onChange(it.toInt().coerceIn(min, max)) },
            valueRange = min.toFloat()..max.toFloat(),
            steps = (max - min - 1).coerceAtLeast(0),
            colors = accentSlider(),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun FloatCtl(label: String, value: Float, min: Float, max: Float, onChange: (Float) -> Unit) {
    val g = LocalGlass.current
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, color = g.text, fontSize = 13.sp, modifier = Modifier.weight(1f))
            Text("%.2f".format(value), color = g.accent, fontSize = 12.sp)
        }
        Slider(
            value = value.coerceIn(min, max),
            onValueChange = onChange,
            valueRange = min..max,
            colors = accentSlider(),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun <T> ChoiceCtl(label: String, options: List<T>, selected: T, name: (T) -> String, onChange: (T) -> Unit) {
    val g = LocalGlass.current
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)) {
        Text(label, color = g.text, fontSize = 13.sp, modifier = Modifier.padding(bottom = 6.dp))
        WrapRow {
            options.forEach { o -> Chip(name(o), o == selected) { onChange(o) } }
        }
    }
}
