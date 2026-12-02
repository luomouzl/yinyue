package com.liuli.music.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** 自动换行的横向排列（搜索历史、标签等） */
@Composable
fun WrapRow(
    modifier: Modifier = Modifier,
    hSpacing: Dp = 8.dp,
    vSpacing: Dp = 8.dp,
    content: @Composable () -> Unit,
) {
    Layout(content = content, modifier = modifier) { measurables, constraints ->
        val hs = hSpacing.roundToPx()
        val vs = vSpacing.roundToPx()
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val placeables = measurables.map { it.measure(loose) }
        val positions = ArrayList<Pair<Int, Int>>(placeables.size)
        var x = 0
        var y = 0
        var rowH = 0
        val maxW = constraints.maxWidth
        for (p in placeables) {
            if (x > 0 && x + p.width > maxW) {
                x = 0
                y += rowH + vs
                rowH = 0
            }
            positions += x to y
            x += p.width + hs
            rowH = maxOf(rowH, p.height)
        }
        val h = (y + rowH).coerceIn(constraints.minHeight, constraints.maxHeight)
        layout(maxW, h) {
            placeables.forEachIndexed { i, p -> p.place(positions[i].first, positions[i].second) }
        }
    }
}
