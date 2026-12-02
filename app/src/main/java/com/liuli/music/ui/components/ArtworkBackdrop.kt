package com.liuli.music.ui.components

import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Color as AndroidColor
import android.util.LruCache
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import com.liuli.music.AppGraph
import com.liuli.music.data.Song
import com.liuli.music.data.runCatchingNetwork
import com.liuli.music.data.sizedCover
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Immutable
private data class ArtworkColors(val first: Color, val second: Color, val third: Color)

private data class CachedArtwork(val url: String, val colors: ArtworkColors)

private val fallbackColors = ArtworkColors(Color(0xFFFA2D48), Color(0xFF754253), Color(0xFF303038))
private val artworkColors = LruCache<String, CachedArtwork>(80)
private const val SAMPLE_SIZE = 48

@Composable
internal fun ArtworkBackdrop(song: Song?, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val key = song?.key
    val url = song?.let {
        sizedCover(it.coverUrl?.takeIf(String::isNotBlank) ?: AppGraph.sources.cachedCover(it.key), 100)
    }
    var palette by remember {
        mutableStateOf(key?.let { artworkColors.get(it) }?.takeIf { it.url == url }?.colors ?: fallbackColors)
    }
    LaunchedEffect(key, url, context) {
        if (key == null || url == null) {
            palette = fallbackColors
            return@LaunchedEffect
        }
        palette = artworkColors.get(key)?.takeIf { it.url == url }?.colors ?: withContext(Dispatchers.IO) {
            val extracted = runCatchingNetwork {
                val request = ImageRequest.Builder(context).data(url).size(SAMPLE_SIZE).allowHardware(false).build()
                val result = context.imageLoader.execute(request) as? SuccessResult ?: return@runCatchingNetwork null
                val drawable = result.drawable
                val bitmap = Bitmap.createBitmap(SAMPLE_SIZE, SAMPLE_SIZE, Bitmap.Config.ARGB_8888)
                val oldBounds = drawable.copyBounds()
                try {
                    drawable.setBounds(0, 0, SAMPLE_SIZE, SAMPLE_SIZE)
                    drawable.draw(AndroidCanvas(bitmap))
                    val pixels = IntArray(SAMPLE_SIZE * SAMPLE_SIZE)
                    bitmap.getPixels(pixels, 0, SAMPLE_SIZE, 0, 0, SAMPLE_SIZE, SAMPLE_SIZE)
                    sampleColors(pixels)
                } finally {
                    drawable.setBounds(oldBounds)
                    bitmap.recycle()
                }
            }.getOrNull()
            extracted?.also { artworkColors.put(key, CachedArtwork(url, it)) } ?: fallbackColors
        }
    }
    val first by animateColorAsState(palette.first, tween(520), label = "art_top")
    val second by animateColorAsState(palette.second, tween(520), label = "art_middle")
    val third by animateColorAsState(palette.third, tween(520), label = "art_bottom")
    Canvas(modifier.fillMaxSize()) {
        drawRect(Brush.verticalGradient(0f to first, 0.46f to second, 1f to third))
        drawRect(Brush.verticalGradient(0f to Color(0x9C080810), 1f to Color(0xD0080810)))
    }
}

private fun sampleColors(pixels: IntArray): ArtworkColors? {
    // RGB 量化到 8 × 8 × 8 格。每个样本只累加一次，再挑分布较广的色块。
    val buckets = IntArray(512)
    for (pixel in pixels) {
        if (AndroidColor.alpha(pixel) < 192) continue
        val r = AndroidColor.red(pixel) shr 5
        val g = AndroidColor.green(pixel) shr 5
        val b = AndroidColor.blue(pixel) shr 5
        buckets[(r shl 6) or (g shl 3) or b]++
    }
    val candidates = buckets.indices.filter { buckets[it] > 0 }.sortedByDescending { index ->
        val r = index shr 6
        val g = index shr 3 and 7
        val b = index and 7
        val chroma = maxOf(r, g, b) - minOf(r, g, b)
        buckets[index] * (8 + chroma)
    }
    val primary = candidates.firstOrNull() ?: return null
    val secondary = candidates.firstOrNull { distance(primary, it) >= 9 }
    val third = candidates.firstOrNull { distance(primary, it) >= 9 && (secondary == null || distance(secondary, it) >= 9) }
    val firstColor = bucketColor(primary)
    val secondColor = secondary?.let(::bucketColor) ?: lerp(firstColor, Color(0xFF54545F), 0.36f)
    val thirdColor = third?.let(::bucketColor) ?: lerp(secondColor, Color(0xFF303039), 0.55f)
    return ArtworkColors(firstColor, secondColor, thirdColor)
}

private fun bucketColor(index: Int) = Color(
    red = (index shr 6) * 32 + 16,
    green = (index shr 3 and 7) * 32 + 16,
    blue = (index and 7) * 32 + 16,
)

private fun distance(a: Int, b: Int): Int {
    val r = (a shr 6) - (b shr 6)
    val g = (a shr 3 and 7) - (b shr 3 and 7)
    val blue = (a and 7) - (b and 7)
    return r * r + g * g + blue * blue
}
