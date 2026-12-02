package com.liuli.music.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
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
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.liuli.music.ui.LocalBottomPad
import com.liuli.music.ui.theme.GlassColors
import com.liuli.music.ui.theme.LocalGlass

internal val GlassColors.frostedColor: Color
    get() = if (dark) Color.Black.copy(alpha = 0.88f) else Color.White.copy(alpha = 0.92f)

internal fun Modifier.frostedDivider(color: Color, top: Boolean = false) = drawWithContent {
    drawContent()
    val width = 0.5.dp.toPx()
    val y = if (top) width / 2f else size.height - width / 2f
    drawLine(color, Offset(0f, y), Offset(size.width, y), width)
}

@Composable
internal fun LargeTitlePage(
    title: String,
    state: LazyListState = rememberLazyListState(),
    action: @Composable () -> Unit = {},
    content: LazyListScope.() -> Unit,
) {
    val g = LocalGlass.current
    val titleHeight = with(LocalDensity.current) { 62.dp.toPx() }
    val collapse by remember(state, titleHeight) {
        derivedStateOf {
            if (state.firstVisibleItemIndex == 0) {
                (state.firstVisibleItemScrollOffset / titleHeight).coerceIn(0f, 1f)
            } else 1f
        }
    }
    val compact by remember(state, titleHeight) {
        derivedStateOf { state.firstVisibleItemIndex > 0 || state.firstVisibleItemScrollOffset >= titleHeight * 0.70f }
    }
    Box(Modifier.fillMaxSize().background(g.base).windowInsetsPadding(WindowInsets.statusBars)) {
        LazyColumn(
            Modifier.fillMaxSize(), state = state,
            contentPadding = PaddingValues(bottom = LocalBottomPad.current + 16.dp),
        ) {
            item(key = "large_title") {
                Row(
                    Modifier.fillMaxWidth().height(62.dp).padding(start = 18.dp, end = 12.dp)
                        .graphicsLayer { alpha = (1f - collapse * 1.3f).coerceIn(0f, 1f) },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(title, color = g.text, fontSize = 34.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    action()
                }
            }
            content()
        }
        AnimatedVisibility(
            visible = compact, modifier = Modifier.align(Alignment.TopCenter),
            enter = fadeIn(tween(160)), exit = fadeOut(tween(120)),
        ) {
            Box(
                Modifier.fillMaxWidth().height(48.dp).background(g.frostedColor)
                    .frostedDivider(g.text.copy(alpha = 0.13f)),
                contentAlignment = Alignment.Center,
            ) {
                Text(title, color = g.text, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                Box(Modifier.align(Alignment.CenterEnd).padding(end = 8.dp)) { action() }
            }
        }
    }
}

@Composable
internal fun SakuraSearchEntry(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val g = LocalGlass.current
    val shape = RoundedCornerShape(10.dp)
    Row(
        modifier.fillMaxWidth().height(36.dp).clip(shape)
            .background(if (g.dark) Color(0xFF1C1C1E) else Color(0xFFEEEEF0))
            .bounceClick(onClick = onClick).padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Rounded.Search, null, tint = g.textSub, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text("搜索歌曲、歌手、歌单", color = g.textSub, fontSize = 14.sp,
            maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
internal fun SakuraListRow(title: String, icon: ImageVector, onClick: () -> Unit) {
    val g = LocalGlass.current
    Row(
        Modifier.fillMaxWidth().height(50.dp).bounceClick(onClick = onClick).padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = g.accent, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(12.dp))
        Row(
            Modifier.weight(1f).height(50.dp).frostedDivider(g.text.copy(alpha = 0.10f)),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(title, color = g.text, fontSize = 16.sp, modifier = Modifier.weight(1f))
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = g.textHint, modifier = Modifier.size(19.dp))
        }
    }
}

@Composable
internal fun SakuraShelfCard(
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier.width(160.dp),
    artwork: @Composable BoxScope.() -> Unit,
) {
    val g = LocalGlass.current
    Column(modifier.bounceClick(onClick = onClick)) {
        Box(
            Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(8.dp)).background(g.glass),
            content = artwork,
        )
        Spacer(Modifier.height(6.dp))
        Text(title, color = g.text, fontSize = 13.sp, lineHeight = 17.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Text(subtitle, color = g.textSub, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
