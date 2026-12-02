package com.liuli.music.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.liuli.music.data.BaseStyle
import com.liuli.music.data.ThemeMode
import com.liuli.music.data.UiLayout

data class Accent(val name: String, val color: Color, val soft: Color)

/** 追加新色时保留已保存的色号。 */
val Accents = listOf(
    Accent("海鲸蓝", Color(0xFF3B6FD8), Color(0xFFA8C6FF)),
    Accent("暖咖棕", Color(0xFF8C5B3C), Color(0xFFE0C3A8)),
    Accent("晴空蓝", Color(0xFF4A9BFF), Color(0xFFAAD2FF)),
    Accent("雾灰蓝", Color(0xFF5A6F8E), Color(0xFFB7C8E0)),
    Accent("焦糖橙", Color(0xFFF08C3A), Color(0xFFFFCFA3)),
    Accent("云音红", Color(0xFFEC4141), Color(0xFFFFD9D9)),
    Accent("樱桃粉", Color(0xFFFA2D48), Color(0xFFFFD3DA)),
)

/** 毛玻璃配色 */
@Immutable
data class GlassColors(
    val dark: Boolean,
    val accent: Color,
    val accentSoft: Color,
    val text: Color,
    val textSub: Color,
    val textHint: Color,
    val glass: Color,
    val glassStrong: Color,
    val border: Color,
    val base: Color,
    val scrim: Color,
)

internal fun GlassColors.onArtwork() = copy(
    dark = true, text = Color.White, textSub = Color(0xBFFFFFFF), textHint = Color(0x8FFFFFFF),
    glass = Color(0x24FFFFFF), glassStrong = Color(0x38FFFFFF), border = Color(0x52FFFFFF),
    base = Color(0xFF22232D),
)

val LocalGlass = compositionLocalOf {
    GlassColors(true, Accents[0].color, Accents[0].soft, Color.White, Color(0xB3FFFFFF), Color(0x66FFFFFF),
        Color(0x1AFFFFFF), Color(0x33FFFFFF), Color(0x33FFFFFF), Color(0xFF0E0F1A), Color(0x99000000))
}

/** 当前细粒度布局参数：任意页面 / 组件都能单独读取 */
val LocalLayout = staticCompositionLocalOf { UiLayout() }

@Composable
fun LiuliTheme(mode: ThemeMode, accentIndex: Int, layout: UiLayout = UiLayout(), content: @Composable () -> Unit) {
    val dark = when (mode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val accent = Accents.getOrElse(accentIndex.coerceIn(0, Accents.lastIndex)) { Accents[0] }
    val animAccent by animateColorAsState(accent.color, tween(500), label = "accent")
    val baseColor = when (layout.baseStyle) {
        BaseStyle.DEFAULT -> if (dark) Color(0xFF0E0F1A) else Color(0xFFF3F1F8)
        BaseStyle.PURE_BLACK -> if (dark) Color(0xFF000000) else Color(0xFFECECF0)
        BaseStyle.WARM -> if (dark) Color(0xFF1C1510) else Color(0xFFFBF1E4)
        BaseStyle.PAPER -> if (dark) Color(0xFF16161C) else Color(0xFFFAF8F2)
        BaseStyle.BEAR -> if (dark) Color(0xFF2A1C12) else Color(0xFFFFF6E7)
        BaseStyle.CAT -> if (dark) Color(0xFF1D2028) else Color(0xFFF3F5F8)
        BaseStyle.WHALE -> if (dark) Color(0xFF101B2E) else Color(0xFFEEF5FF)
        BaseStyle.RAGDOLL -> if (dark) Color(0xFF231A14) else Color(0xFFFAF4EA)
        BaseStyle.CLOUD -> if (dark) Color(0xFF121218) else Color(0xFFF6F7F9)
        BaseStyle.MINIMAL_PINK -> if (dark) Color.Black else Color.White
    }
    val bear = layout.baseStyle == BaseStyle.BEAR
    val cat = layout.baseStyle == BaseStyle.CAT
    val whale = layout.baseStyle == BaseStyle.WHALE
    val ragdoll = layout.baseStyle == BaseStyle.RAGDOLL
    val cloud = layout.baseStyle == BaseStyle.CLOUD
    val sakura = layout.baseStyle == BaseStyle.MINIMAL_PINK
    val glass = if (sakura) {
        val card = if (dark) Color(0xFF1C1C1E) else Color(0xFFF2F2F7)
        GlassColors(
            dark = dark, accent = animAccent, accentSoft = accent.soft,
            text = if (dark) Color.White else Color.Black,
            textSub = if (dark) Color(0xFF98989F) else Color(0xFF8A8A8E),
            textHint = if (dark) Color(0xFF636366) else Color(0xFFB5B5BA),
            glass = card, glassStrong = if (dark) card else Color.White,
            border = Color.Transparent, base = baseColor,
            scrim = Color.Black.copy(alpha = if (dark) 0.32f else 0.06f),
        )
    } else if (cloud) {
        val card = if (dark) Color(0xFF1C1C24) else Color.White
        GlassColors(
            dark = dark, accent = animAccent, accentSoft = accent.soft,
            text = if (dark) Color(0xFFEDEDF2) else Color(0xFF1A1A1F),
            textSub = if (dark) Color(0xFFA5A5B0) else Color(0xFF66666E),
            textHint = if (dark) Color(0xFF6E6E78) else Color(0xFFA0A0A8),
            glass = card, glassStrong = card, border = Color.Transparent, base = baseColor,
            scrim = Color.Black.copy(alpha = if (dark) 0.12f else 0.04f),
        )
    } else if (bear) {
        GlassColors(
            dark = dark, accent = animAccent, accentSoft = accent.soft,
            text = if (dark) Color(0xFFFFF3DF) else Color(0xFF4A2D18),
            textSub = if (dark) Color(0xCCFFF3DF) else Color(0x994A2D18),
            textHint = if (dark) Color(0x99FFF3DF) else Color(0x804A2D18),
            glass = if (dark) Color(0x33FFF0D2) else Color(0xCCFFF9EC),
            glassStrong = if (dark) Color(0x55FFE9C2) else Color(0xE6FFFBF2),
            border = Color(0x80C9792F), base = baseColor,
            scrim = if (dark) Color(0x6625160C) else Color(0x33FFF3D2),
        )
    } else if (whale) {
        GlassColors(
            dark = dark, accent = animAccent, accentSoft = accent.soft,
            text = if (dark) Color(0xFFEAF2FF) else Color(0xFF1A2B4C),
            textSub = if (dark) Color(0xCCEAF2FF) else Color(0xA61A2B4C),
            textHint = if (dark) Color(0x99EAF2FF) else Color(0x801A2B4C),
            glass = if (dark) Color(0x30C2DAFF) else Color(0xD6FFFFFF),
            glassStrong = if (dark) Color(0x4DC2DAFF) else Color(0xF0FFFFFF),
            border = if (dark) Color(0x6684AEF2) else Color(0x664A7FE0),
            base = baseColor,
            scrim = if (dark) Color(0x660E182B) else Color(0x33DCEBFF),
        )
    } else if (ragdoll) {
        GlassColors(
            dark = dark, accent = animAccent, accentSoft = accent.soft,
            text = if (dark) Color(0xFFFAF0E2) else Color(0xFF4A2E1B),
            textSub = if (dark) Color(0xCCFAF0E2) else Color(0xA64A2E1B),
            textHint = if (dark) Color(0x99FAF0E2) else Color(0x804A2E1B),
            glass = if (dark) Color(0x30F2DEC4) else Color(0xD8FFFDF8),
            glassStrong = if (dark) Color(0x4DF2DEC4) else Color(0xF2FFFDF9),
            border = if (dark) Color(0x66C79F79) else Color(0x736E472F),
            base = baseColor,
            scrim = if (dark) Color(0x661C140E) else Color(0x33F4E7D4),
        )
    } else if (cat) {
        GlassColors(
            dark = dark, accent = animAccent, accentSoft = accent.soft,
            text = if (dark) Color(0xFFF1F3F8) else Color(0xFF20242C),
            textSub = if (dark) Color(0xCCF1F3F8) else Color(0xA620242C),
            textHint = if (dark) Color(0x99F1F3F8) else Color(0x8020242C),
            glass = if (dark) Color(0x30DCE3F0) else Color(0xD8FFFFFF),
            glassStrong = if (dark) Color(0x4DDCE3F0) else Color(0xF0FFFFFF),
            border = if (dark) Color(0x66A4B1C6) else Color(0x66303846),
            base = baseColor,
            scrim = if (dark) Color(0x66161922) else Color(0x33E7ECF4),
        )
    } else if (dark) {
        GlassColors(
            dark = true, accent = animAccent, accentSoft = accent.soft,
            text = Color(0xFFF7F7FB), textSub = Color(0xB3F2F2F8), textHint = Color(0x73F2F2F8),
            glass = Color(0x24FFFFFF), glassStrong = Color(0x40FFFFFF), border = Color(0x4DFFFFFF),
            base = baseColor, scrim = Color(0x7307070D),
        )
    } else {
        GlassColors(
            dark = false, accent = animAccent, accentSoft = accent.soft,
            text = Color(0xFF1C1B26), textSub = Color(0xB31C1B26), textHint = Color(0x731C1B26),
            glass = Color(0x8CFFFFFF), glassStrong = Color(0xD9FFFFFF), border = Color(0xB3FFFFFF),
            base = baseColor, scrim = Color(0x4DF7F5FB),
        )
    }
    val scheme = if (dark) {
        darkColorScheme(primary = animAccent, secondary = accent.soft, background = glass.base, surface = if (sakura || cloud) glass.glass else Color(0xFF181926),
            onSurface = glass.text, onBackground = glass.text, surfaceVariant = if (sakura) glass.glass else if (cloud) Color(0xFF26262E) else Color(0xFF242536))
    } else {
        lightColorScheme(primary = animAccent, secondary = accent.soft, background = glass.base, surface = Color(0xFFFFFFFF),
            onSurface = glass.text, onBackground = glass.text, surfaceVariant = if (sakura) glass.glass else if (cloud) Color(0xFFEFEFF3) else Color(0xFFECE9F3))
    }
    val typography = Typography(
        titleLarge = TextStyle(fontSize = 22.sp, fontWeight = FontWeight.Bold),
        titleMedium = TextStyle(fontSize = 17.sp, fontWeight = FontWeight.SemiBold),
        bodyLarge = TextStyle(fontSize = 15.sp),
        bodyMedium = TextStyle(fontSize = 14.sp),
        labelSmall = TextStyle(fontSize = 11.sp),
    )
    CompositionLocalProvider(LocalGlass provides glass, LocalLayout provides layout) {
        MaterialTheme(colorScheme = scheme, typography = typography, content = content)
    }
}
