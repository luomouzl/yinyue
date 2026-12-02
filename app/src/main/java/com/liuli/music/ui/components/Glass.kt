package com.liuli.music.ui.components

import androidx.compose.material3.ripple
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.animation.core.Animatable
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.liuli.music.AppGraph
import com.liuli.music.R
import com.liuli.music.data.BaseStyle
import com.liuli.music.data.Catalog
import com.liuli.music.data.OriginTag
import com.liuli.music.data.Song
import com.liuli.music.data.Source
import com.liuli.music.data.VisualAssets
import com.liuli.music.data.formatCount
import com.liuli.music.data.sizedCover
import com.liuli.music.ui.ToastMessage
import com.liuli.music.ui.theme.LocalGlass
import com.liuli.music.ui.theme.LocalLayout
import java.io.File
import kotlinx.coroutines.delay

/** 毛玻璃卡片：半透明卡片采用平滑通透渐变，避免 Android 阴影内核心透底形成发灰/留白方框；常驻不透明悬浮层保留柔和阴影 */
@Composable
fun GlassBox(
    modifier: Modifier = Modifier,
    shape: Shape? = null,
    strong: Boolean = false,
    // 常驻悬浮层（MiniPlayer / 底栏）传一个高不透明底色，把下面滚动内容挡住，分层才清楚
    underlay: Color? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val g = LocalGlass.current
    val L = LocalLayout.current
    val shp = shape ?: RoundedCornerShape(L.cornerDp.dp)
    if (L.flatSurface) {
        val color = if (strong) g.glassStrong else g.glass
        val divider = g.text.copy(alpha = 0.10f)
        Box(
            modifier.clip(shp).background(color, shp).then(
                if (underlay != null) Modifier.drawWithContent {
                    drawContent()
                    val thickness = 0.5.dp.toPx()
                    drawLine(divider, Offset(0f, thickness / 2), Offset(size.width, thickness / 2), thickness)
                } else Modifier,
            ),
            content = content,
        )
        return
    }
    val k = L.glassStrength.coerceIn(0f, 2f)
    val ba = L.borderAlpha.coerceIn(0f, 2f)
    fun Color.scaled() = copy(alpha = (alpha * k).coerceIn(0f, 1f))
    fun Color.bordered(f: Float) = copy(alpha = (alpha * f * ba).coerceIn(0f, 1f))
    val baseGlass = if (strong) g.glassStrong else g.glass
    val topFill = baseGlass.copy(alpha = (baseGlass.alpha * if (g.dark) 1.05f else 1.08f).coerceIn(0f, 1f)).scaled()
    val midFill = baseGlass.copy(alpha = (baseGlass.alpha * 0.88f).coerceIn(0f, 1f)).scaled()
    val botFill = baseGlass.copy(alpha = (baseGlass.alpha * 0.96f).coerceIn(0f, 1f)).scaled()
    Box(
        modifier
            .let { m ->
                // 仅在有不透明 underlay 的悬浮条（底栏/迷你播放器）上投影；
                // 半透明卡片禁用硬件 shadow，彻底消除按键内部矩形暗块和四周发白留白！
                if (underlay != null) {
                    m.shadow(
                        elevation = if (strong) 16.dp else 10.dp,
                        shape = shp,
                        clip = false,
                        ambientColor = Color.Black.copy(alpha = if (g.dark) 0.45f else 0.14f),
                        spotColor = Color.Black.copy(alpha = if (g.dark) 0.40f else 0.12f),
                    )
                } else {
                    m
                }
            }
            .clip(shp)
            .let { m -> if (underlay != null) m.background(underlay, shp) else m }
            .background(
                Brush.verticalGradient(0.00f to topFill, 0.50f to midFill, 1.00f to botFill),
                shp,
            )
            .background(
                Brush.verticalGradient(
                    0.00f to Color.White.copy(alpha = if (g.dark) 0.05f else 0.18f),
                    0.22f to Color.Transparent,
                    0.85f to Color.Transparent,
                    1.00f to Color.Black.copy(alpha = if (g.dark) 0.08f else 0.03f),
                ),
                shp,
            )
            .border(
                0.8.dp,
                Brush.linearGradient(
                    0.00f to g.border.bordered(1.15f),
                    0.45f to g.border.bordered(0.35f),
                    1.00f to g.border.bordered(0.85f),
                ),
                shp,
            ),
    ) {
        content()
    }
}

/** 按下时轻微缩小并回弹的点击效果 */
fun Modifier.bounceClick(enabled: Boolean = true, onClick: () -> Unit): Modifier = composed {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val flat = LocalLayout.current.flatSurface
    val g = LocalGlass.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    // 整行 / 大卡片只用按压底色，不缩放；小控件保留轻微缩放回弹
    var large by remember { mutableStateOf(false) }
    // 列表里快速轻点时系统来不及发出按下事件，这种情况在点击时补一次回弹
    var sawPress by remember { mutableStateOf(false) }
    val pulse = remember { Animatable(1f) }
    LaunchedEffect(source) {
        source.interactions.collect { if (it is PressInteraction.Press) sawPress = true }
    }
    val scale by animateFloatAsState(
        if (pressed && !large) 0.94f else 1f,
        spring(dampingRatio = 0.5f, stiffness = 700f),
        label = "press",
    )
    this
        .onSizeChanged { size ->
            large = with(density) { size.width.toDp() > 160.dp || size.height.toDp() > 120.dp }
        }
        .graphicsLayer {
            val s = scale * pulse.value
            scaleX = s
            scaleY = s
        }
        .clickable(
            interactionSource = source,
            // 扁平主题（网易云 / Apple Music 风格）用按压底色 + 波纹，快速点击也看得见
            indication = if (flat) ripple(color = g.text) else null,
            enabled = enabled,
        ) {
            if (!large && !sawPress) {
                scope.launch {
                    pulse.snapTo(0.92f)
                    pulse.animateTo(1f, spring(dampingRatio = 0.45f, stiffness = 600f))
                }
            }
            sawPress = false
            onClick()
        }
}

/**
 * 全屏背景：当前歌曲封面（低分辨率 + 高斯模糊）+ 缓慢流动的极光色块 + 暗色遮罩。
 * Android 12 以上用真正的 RenderEffect 模糊，以下靠 48px 小图放大得到柔和效果。
 */
@Composable
fun Backdrop(song: Song?, modifier: Modifier = Modifier, dim: Float = 1f, artwork: Boolean = false) {
    val g = LocalGlass.current
    val L = LocalLayout.current
    if (L.flatSurface && !artwork) {
        Box(modifier.fillMaxSize().background(g.base))
        return
    }
    val ctx = LocalContext.current
    val radius = L.blurRadiusDp.coerceAtLeast(if (artwork) 24 else 0)
    val coverUrl = song?.let { it.coverUrl ?: AppGraph.sources.cachedCover(it.key) }
    Box(modifier.fillMaxSize().background(if (artwork) Color(0xFF22232D) else g.base)) {
        Crossfade(targetState = song?.let { it.key to coverUrl }, animationSpec = tween(600), label = "backdrop") { pair ->
            if (pair != null) {
                val (songKey, url) = pair
                val fallback = painterResource(Catalog.fallbackCover(songKey))
                AsyncImage(
                    model = ImageRequest.Builder(ctx).data(sizedCover(url, 100)).size(48).build(),
                    contentDescription = null,
                    placeholder = fallback,
                    error = fallback,
                    fallback = fallback,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = 1.25f
                            scaleY = 1.25f
                            alpha = if (artwork) 0.95f else if (g.dark) 0.75f else 0.55f
                        }
                        .then(if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && radius > 0) Modifier.blur(radius.dp) else Modifier),
                )
            }
        }
        if (L.aurora && !artwork) Aurora(Modifier.fillMaxSize())
        if (artwork) {
            val opacity = (0.55f + 0.12f * dim).coerceIn(0.55f, 0.8f)
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(
                listOf(Color.Black.copy(alpha = opacity - 0.1f), Color.Black.copy(alpha = opacity)),
            )))
        } else {
            Box(Modifier.fillMaxSize().background(g.scrim.copy(alpha = (g.scrim.alpha * dim).coerceIn(0f, 1f))))
        }
    }
}

/** 三团缓慢漂移的渐变光斑 */
@Composable
fun Aurora(modifier: Modifier = Modifier) {
    val g = LocalGlass.current
    val t = rememberInfiniteTransition(label = "aurora")
    val p by t.animateFloat(0f, 1f, infiniteRepeatable(tween(14000, easing = LinearEasing), RepeatMode.Reverse), label = "p")
    val q by t.animateFloat(0f, 1f, infiniteRepeatable(tween(9000, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "q")
    val alpha = if (g.dark) 0.30f else 0.35f
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        fun blob(c: Color, x: Float, y: Float, r: Float) = drawCircle(
            Brush.radialGradient(listOf(c.copy(alpha = alpha), Color.Transparent), center = Offset(x, y), radius = r),
            radius = r, center = Offset(x, y),
        )
        blob(g.accent, w * (0.15f + 0.5f * p), h * (0.12f + 0.15f * q), w * 0.75f)
        blob(Color(0xFF6A5CFF), w * (0.9f - 0.4f * q), h * (0.45f + 0.2f * p), w * 0.7f)
        blob(Color(0xFF29C7C7), w * (0.3f + 0.3f * q), h * (0.85f - 0.1f * p), w * 0.65f)
    }
}

/** 歌曲封面：与歌曲强绑定即时同步，没有封面 / 加载失败时用古风默认图（按歌曲固定选一张，绝不串用上一首封面） */
@Composable
fun SongCover(song: Song, size: Dp, modifier: Modifier = Modifier, shape: Shape? = null, px: Int = 300) {
    val L = LocalLayout.current
    val ctx = LocalContext.current
    val shp = shape ?: RoundedCornerShape(L.songCoverRadiusDp.dp)
    val initialUrl = song.coverUrl?.takeIf { it.isNotBlank() } ?: AppGraph.sources.cachedCover(song.key)
    var url by remember(song.key, initialUrl) { mutableStateOf(initialUrl) }
    LaunchedEffect(song.key, initialUrl) {
        if (url.isNullOrBlank()) {
            AppGraph.sources.cover(song)?.let { url = it }
        }
    }
    val fallback = painterResource(Catalog.fallbackCover(song.key))
    val reqUrl = sizedCover(url, px)
    // 以 song.key 隔离组合槽位，切歌瞬间立刻清除旧歌 painter，杜绝封面与歌名错配
    key(song.key) {
        AsyncImage(
            model = ImageRequest.Builder(ctx)
                .data(reqUrl)
                .crossfade(false)
                .build(),
            contentDescription = song.title,
            placeholder = fallback,
            error = fallback,
            fallback = fallback,
            contentScale = ContentScale.Crop,
            modifier = modifier.size(size).clip(shp),
        )
    }
}

@Composable
fun NetCover(url: String?, seed: String, modifier: Modifier, px: Int = 300) {
    val fallback = painterResource(Catalog.fallbackCover(seed))
    AsyncImage(
        model = if (px > 0) sizedCover(url, px) else url,
        contentDescription = null,
        placeholder = fallback,
        error = fallback,
        fallback = fallback,
        contentScale = ContentScale.Crop,
        modifier = modifier,
    )
}

@Composable
fun OriginBadge(tag: OriginTag) {
    if (tag == OriginTag.UNKNOWN) return
    val g = LocalGlass.current
    val color = when (tag) {
        OriginTag.ORIGINAL -> g.accent
        OriginTag.COVER -> Color(0xFF8E9BFF)
        OriginTag.LIVE -> Color(0xFFFFA64D)
        else -> g.textHint
    }
    SmallTag(tag.label, color)
}

@Composable
fun SmallTag(text: String, color: Color, filled: Boolean = false) {
    val L = LocalLayout.current
    val r = L.smallTagRadiusDp.dp
    Box(
        Modifier
            .padding(end = 4.dp)
            .clip(RoundedCornerShape(r))
            .background(if (filled) color else color.copy(alpha = if (L.flatSurface) 0f else 0.12f))
            .border(0.6.dp, color.copy(alpha = 0.7f), RoundedCornerShape(r))
            .padding(horizontal = 4.dp, vertical = 0.5.dp),
    ) {
        Text(text, color = if (filled) Color.White else color, fontSize = 9.5.sp, fontWeight = FontWeight.Medium, maxLines = 1)
    }
}

@Composable
fun SourceBadge(source: Source) {
    val c = when (source) {
        Source.NETEASE -> Color(0xFFEC4141)
        Source.QQ -> Color(0xFF31C27C)
        Source.KUGOU -> Color(0xFF2CA2F9)
        Source.KUWO -> Color(0xFFFFB31A)
        Source.BILIBILI -> Color(0xFFFB7299)
        Source.MIGU -> Color(0xFFE91E63)
        Source.FIVESING -> Color(0xFF22B573)
        Source.QIANQIAN -> Color(0xFF3E8BFF)
        Source.QISHUI -> Color(0xFF7A5CFF)
        Source.LOCAL -> Color(0xFF9E9E9E)
    }
    SmallTag(source.short, c)
}

@Composable
fun GlassIconButton(icon: ImageVector, desc: String, modifier: Modifier = Modifier, size: Dp = 40.dp, tint: Color? = null, onClick: () -> Unit) {
    val g = LocalGlass.current
    Box(
        modifier
            .size(size)
            .clip(CircleShape)
            .background(if (g.dark) Color(0x66101828) else Color(0xB8FFFFFF))
            .background(g.glass)
            .border(
                0.8.dp,
                Brush.linearGradient(listOf(Color.White.copy(alpha = 0.55f), g.border.copy(alpha = 0.25f))),
                CircleShape,
            )
            .bounceClick(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, desc, tint = tint ?: g.text, modifier = Modifier.size(size * 0.52f))
    }
}

@Composable
fun SectionTitle(title: String, modifier: Modifier = Modifier, action: String? = null, loading: Boolean = false, onAction: (() -> Unit)? = null) {
    val g = LocalGlass.current
    val layout = LocalLayout.current
    if (layout.largeTitles) {
        Row(
            modifier.fillMaxWidth().then(if (onAction != null) Modifier.bounceClick(onClick = onAction) else Modifier)
                .padding(horizontal = 18.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(title, color = g.text, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            if (onAction != null) {
                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, action, tint = g.textSub, modifier = Modifier.size(18.dp))
            }
            if (loading) PulseDot()
        }
        return
    }
    val fontSize = layout.sectionFontSp.sp
    Row(modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, color = g.text, fontSize = fontSize, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
        if (loading) PulseDot()
        if (action != null && onAction != null) {
            Row(
                Modifier.bounceClick(onClick = onAction).padding(start = 8.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(action, color = g.textSub, fontSize = 12.sp)
                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = g.textHint, modifier = Modifier.size(16.dp))
            }
        }
    }
}

/** 不透明底色做轻微明暗变化，可让同组骨架共享一个动画。 */
@Composable
fun SkeletonGroup(content: @Composable (State<Float>) -> Unit) {
    val transition = rememberInfiniteTransition(label = "skeleton")
    val alpha = transition.animateFloat(
        initialValue = 0.55f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(850), RepeatMode.Reverse), label = "skeleton_alpha",
    )
    content(alpha)
}

@Composable
fun SkeletonBlock(modifier: Modifier, alpha: State<Float>, radius: Dp = 8.dp) {
    val g = LocalGlass.current
    Box(modifier.graphicsLayer { this.alpha = alpha.value }
        .background(if (g.dark) Color(0xFF34343E) else Color(0xFFE4E5EB), RoundedCornerShape(radius)))
}

@Composable
fun ProfileAvatar(path: String?, modifier: Modifier = Modifier) {
    val g = LocalGlass.current
    val L = LocalLayout.current
    Box(modifier.clip(CircleShape).background(g.accent.copy(alpha = 0.12f)), contentAlignment = Alignment.Center) {
        if (path.isNullOrBlank() && (L.baseStyle == BaseStyle.CLOUD || L.largeTitles)) {
            Icon(Icons.Rounded.Person, "头像", tint = g.accent, modifier = Modifier.fillMaxSize(0.60f))
        } else {
            val art = painterResource(R.drawable.avatar_default_celadon)
            AsyncImage(
                model = remember(path) { path?.let(::File) },
                contentDescription = "头像", fallback = art, placeholder = art, error = art,
                contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

@Composable
fun PlayCountBadge(count: Long, modifier: Modifier = Modifier) {
    if (count <= 0) return
    Row(
        modifier.clip(CircleShape).background(Color(0x80000000)).padding(horizontal = 5.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Rounded.PlayArrow, null, tint = Color.White, modifier = Modifier.size(11.dp))
        Text(formatCount(count), color = Color.White, fontSize = 10.sp)
    }
}

/** 区块正在后台刷新的小呼吸点 */
@Composable
fun PulseDot() {
    val g = LocalGlass.current
    val t = rememberInfiniteTransition(label = "dot")
    val a by t.animateFloat(0.25f, 1f, infiniteRepeatable(tween(700), RepeatMode.Reverse), label = "a")
    Box(Modifier.padding(end = 8.dp).size(7.dp).graphicsLayer { alpha = a }.clip(CircleShape).background(g.accent))
}

@Composable
fun EmptyHint(text: String, modifier: Modifier = Modifier) {
    val g = LocalGlass.current
    val L = LocalLayout.current
    Box(modifier.fillMaxWidth().padding(28.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            val artRes = when {
                L.whaleTheme && L.showBearEmpty -> R.drawable.whale_empty
                L.ragdollTheme && L.showBearEmpty -> R.drawable.ragdoll_empty
                L.catTheme && L.showBearEmpty -> R.drawable.badcat_empty
                L.bearTheme && L.showBearEmpty -> R.drawable.rilakkuma_sleep
                else -> R.drawable.ic_empty_music
            }
            Image(
                painter = painterResource(artRes),
                contentDescription = "空状态插画",
                modifier = Modifier
                    .size(116.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .border(1.dp, g.border.copy(alpha = 0.55f), RoundedCornerShape(24.dp)),
                contentScale = ContentScale.Crop,
            )
            Text(
                text, color = g.textHint, fontSize = 13.sp, maxLines = 3,
                overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 10.dp),
            )
        }
    }
}

/** 跟随当前主题配色与专属标志图案的全局浮层提示（替代系统 Toast 固定不变的紫色应用图标） */
@Composable
fun ThemedToastOverlay(
    toast: ToastMessage?,
    onDismiss: (Long) -> Unit,
    modifier: Modifier = Modifier,
    bottomPadding: Dp = 84.dp,
) {
    val g = LocalGlass.current
    val L = LocalLayout.current
    val bear = L.bearTheme || L.baseStyle == BaseStyle.BEAR
    val cat = L.catTheme || L.baseStyle == BaseStyle.CAT
    val whale = L.whaleTheme || L.baseStyle == BaseStyle.WHALE
    val ragdoll = L.ragdollTheme || L.baseStyle == BaseStyle.RAGDOLL
    val badgeRes = remember(L.iconPack, bear, cat, whale, ragdoll) {
        VisualAssets.toastBadge(L.iconPack, bear, cat, whale, ragdoll)
    }
    var lastShown by remember { mutableStateOf<ToastMessage?>(null) }
    if (toast != null) lastShown = toast

    LaunchedEffect(toast?.id) {
        val cur = toast ?: return@LaunchedEffect
        delay(2100L)
        onDismiss(cur.id)
    }

    Box(
        modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(start = 24.dp, end = 24.dp, bottom = bottomPadding),
        contentAlignment = Alignment.BottomCenter,
    ) {
        AnimatedVisibility(
            visible = toast != null,
            enter = fadeIn(tween(180)) + slideInVertically(spring(dampingRatio = 0.72f, stiffness = 520f)) { it / 2 } + scaleIn(tween(180), 0.92f),
            exit = fadeOut(tween(200)) + slideOutVertically(tween(200)) { it / 3 },
        ) {
            val msg = toast ?: lastShown ?: return@AnimatedVisibility
            if (L.frostedBars) {
                val capsule = RoundedCornerShape(50)
                Text(
                    msg.text, color = g.text, fontSize = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.shadow(4.dp, capsule).clip(capsule)
                        .background(g.frostedColor).padding(horizontal = 16.dp, vertical = 10.dp),
                )
                return@AnimatedVisibility
            }
            if (L.baseStyle == BaseStyle.CLOUD) {
                Text(
                    msg.text,
                    color = Color.White,
                    fontSize = 13.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.clip(RoundedCornerShape(50)).background(Color(0xDF222228))
                        .padding(horizontal = 18.dp, vertical = 10.dp),
                )
                return@AnimatedVisibility
            }
            val pillBg = when {
                whale -> Color(0xF7F1F7FF)
                ragdoll -> Color(0xF7FFF9F0)
                bear -> Color(0xF7FFF9EE)
                cat -> Color(0xF7F7F9FC)
                g.dark -> Color(0xF0171B26)
                else -> Color(0xF7FFFFFF)
            }
            val pillBorder = when {
                whale -> Color(0x994A7FE0)
                ragdoll -> Color(0x996E472F)
                bear -> Color(0x99E59A4B)
                cat -> Color(0x99303846)
                g.dark -> g.accent.copy(alpha = 0.45f)
                else -> g.accent.copy(alpha = 0.35f)
            }
            Row(
                Modifier
                    .shadow(14.dp, RoundedCornerShape(50), ambientColor = Color.Black.copy(alpha = 0.25f), spotColor = Color.Black.copy(alpha = 0.20f))
                    .clip(RoundedCornerShape(50))
                    .background(pillBg)
                    .border(1.dp, pillBorder, RoundedCornerShape(50))
                    .padding(start = 10.dp, end = 16.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Image(
                    painter = painterResource(badgeRes),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(26.dp).clip(RoundedCornerShape(8.dp)),
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = msg.text,
                    color = g.text,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
