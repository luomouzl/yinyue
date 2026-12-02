package com.liuli.music.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.liuli.music.data.LoadStage
import com.liuli.music.ui.theme.LocalGlass
import kotlin.math.PI
import kotlin.math.sin

/**
 * 首次启动的加载页：一只戴耳机的糯米团子在弹跳（带挤压拉伸），会眨眼，
 * 头顶飘出音符；下面的文案跟随真实加载阶段变化。
 */
@Composable
fun CuteLoading(stage: LoadStage, modifier: Modifier = Modifier) {
    val g = LocalGlass.current
    val t = rememberInfiniteTransition(label = "cute")
    val bounce by t.animateFloat(0f, 1f, infiniteRepeatable(tween(900, easing = LinearEasing)), label = "bounce")
    val blinkClock by t.animateFloat(0f, 1f, infiniteRepeatable(tween(3200, easing = LinearEasing)), label = "blink")
    // 每 3.2 秒眨一次眼
    val blink = if (blinkClock in 0.91f..0.97f) 0.1f else 1f
    val notes by t.animateFloat(0f, 1f, infiniteRepeatable(tween(2400, easing = LinearEasing)), label = "notes")
    val sway by t.animateFloat(-1f, 1f, infiniteRepeatable(tween(1800, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "sway")
    val dots by t.animateFloat(0f, 3.99f, infiniteRepeatable(tween(1600, easing = LinearEasing)), label = "dots")

    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Backdrop(song = null)
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Canvas(Modifier.size(220.dp)) {
                drawMascot(bounce, blink, notes, sway, g.accent, g.accentSoft)
            }
            Spacer(Modifier.height(8.dp))
            Text("琉璃音乐", color = g.text, fontSize = 24.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                AnimatedContent(
                    targetState = stage.text,
                    transitionSpec = {
                        (slideInVertically { it / 2 } + fadeIn()) togetherWith (slideOutVertically { -it / 2 } + fadeOut())
                    },
                    label = "stage",
                ) { text ->
                    Text(text, color = g.textSub, fontSize = 14.sp)
                }
                Text(".".repeat(dots.toInt()), color = g.textSub, fontSize = 14.sp, modifier = Modifier.width(18.dp))
            }
            Spacer(Modifier.height(18.dp))
            StageBar(stage)
        }
    }
}

@Composable
private fun StageBar(stage: LoadStage) {
    val g = LocalGlass.current
    val total = LoadStage.entries.size - 1
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        for (i in 0 until total) {
            val done = i <= stage.ordinal
            Canvas(Modifier.size(width = 22.dp, height = 6.dp)) {
                drawRoundRect(
                    if (done) g.accent else g.textHint.copy(alpha = 0.25f),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(size.height / 2),
                )
            }
        }
    }
}

private fun DrawScope.drawMascot(bounce: Float, blink: Float, notes: Float, sway: Float, accent: Color, soft: Color) {
    val w = size.width
    val h = size.height
    // 弹跳曲线：抛物线 + 落地时挤压
    val phase = bounce
    val jump = sin(phase * PI).toFloat()
    val squash = if (phase < 0.12f || phase > 0.88f) 1f - 0.18f * (1f - jump * 4).coerceIn(0f, 1f) else 1f
    val bodyW = w * 0.46f * (2f - squash)
    val bodyH = w * 0.40f * squash
    val groundY = h * 0.80f
    val cx = w / 2 + sway * 4f
    val bottom = groundY - jump * h * 0.16f
    val top = bottom - bodyH

    // 影子
    val shadowScale = 1f - jump * 0.45f
    drawOval(Color.Black.copy(alpha = 0.18f), Offset(cx - bodyW * 0.45f * shadowScale, groundY - 6f), Size(bodyW * 0.9f * shadowScale, 14f))

    // 音符
    for (i in 0 until 3) {
        val p = (notes + i / 3f) % 1f
        val nx = cx + (i - 1) * w * 0.22f + sin(p * 2 * PI).toFloat() * 10f
        val ny = top - 10f - p * h * 0.30f
        val alpha = (1f - p) * 0.9f
        drawNote(Offset(nx, ny), w * 0.05f, (if (i == 1) accent else soft).copy(alpha = alpha))
    }

    // 身体（糯米团子）
    val body = Path().apply {
        moveTo(cx - bodyW / 2, bottom)
        cubicTo(cx - bodyW / 2, top + bodyH * 0.15f, cx - bodyW * 0.30f, top, cx, top)
        cubicTo(cx + bodyW * 0.30f, top, cx + bodyW / 2, top + bodyH * 0.15f, cx + bodyW / 2, bottom)
        close()
    }
    drawPath(body, Brush.verticalGradient(listOf(Color(0xFFFFFFFF), Color(0xFFF1ECFF)), startY = top, endY = bottom))
    drawPath(body, Color.White.copy(alpha = 0.6f), style = Stroke(2f))

    // 耳机
    val band = Path().apply {
        moveTo(cx - bodyW * 0.48f, top + bodyH * 0.45f)
        cubicTo(cx - bodyW * 0.48f, top - bodyH * 0.25f, cx + bodyW * 0.48f, top - bodyH * 0.25f, cx + bodyW * 0.48f, top + bodyH * 0.45f)
    }
    drawPath(band, accent, style = Stroke(w * 0.025f, cap = StrokeCap.Round))
    drawRoundRect(accent, Offset(cx - bodyW * 0.56f, top + bodyH * 0.32f), Size(bodyW * 0.14f, bodyH * 0.32f),
        androidx.compose.ui.geometry.CornerRadius(12f))
    drawRoundRect(accent, Offset(cx + bodyW * 0.42f, top + bodyH * 0.32f), Size(bodyW * 0.14f, bodyH * 0.32f),
        androidx.compose.ui.geometry.CornerRadius(12f))

    // 眼睛（会眨）
    val eyeY = top + bodyH * 0.52f
    val eyeR = w * 0.026f
    for (dx in listOf(-0.15f, 0.15f)) {
        drawOval(Color(0xFF3A3150), Offset(cx + bodyW * dx - eyeR, eyeY - eyeR * blink), Size(eyeR * 2, eyeR * 2 * blink))
        if (blink > 0.5f) drawCircle(Color.White, eyeR * 0.35f, Offset(cx + bodyW * dx + eyeR * 0.3f, eyeY - eyeR * 0.3f))
    }
    // 腮红
    drawOval(Color(0x66FF8FB8), Offset(cx - bodyW * 0.31f, eyeY + eyeR * 0.8f), Size(w * 0.07f, w * 0.035f))
    drawOval(Color(0x66FF8FB8), Offset(cx + bodyW * 0.31f - w * 0.07f, eyeY + eyeR * 0.8f), Size(w * 0.07f, w * 0.035f))
    // 小嘴
    val mouth = Path().apply {
        moveTo(cx - w * 0.02f, eyeY + eyeR * 1.4f)
        quadraticBezierTo(cx, eyeY + eyeR * 2.6f, cx + w * 0.02f, eyeY + eyeR * 1.4f)
    }
    drawPath(mouth, Color(0xFF3A3150), style = Stroke(2.5f, cap = StrokeCap.Round))
}

private fun DrawScope.drawNote(at: Offset, s: Float, color: Color) {
    withTransform({ rotate(-12f, at) }) {
        drawOval(color, Offset(at.x - s, at.y - s * 0.6f), Size(s * 1.6f, s * 1.2f))
        drawLine(color, Offset(at.x + s * 0.5f, at.y), Offset(at.x + s * 0.5f, at.y - s * 2.6f), strokeWidth = s * 0.28f)
        drawLine(color, Offset(at.x + s * 0.5f, at.y - s * 2.6f), Offset(at.x + s * 1.4f, at.y - s * 2.0f), strokeWidth = s * 0.28f)
    }
}
