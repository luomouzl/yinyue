package com.liuli.music.data

import android.content.Context
import coil.imageLoader
import com.liuli.music.player.AudioCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

data class CacheSizes(val audio: Long = 0, val image: Long = 0, val data: Long = 0) {
    val total get() = audio + image + data
}

/**
 * 缓存管理：
 *  - 音频缓存由 MutableLruEvictor 实时控制，超过上限的 80% 自动删最久没听的
 *  - 启动时检查一次总量，超过设置上限就清图片缓存并把音频压到 60%
 *  - 设置页可手动分项清理
 */
class CacheRepo(
    private val context: Context,
    private val audioCache: AudioCache,
    private val home: HomeRepo,
    private val settings: SettingsRepo,
) {
    private val imageDir get() = File(context.cacheDir, "image_cache")

    private fun dirSize(f: File): Long =
        if (!f.exists()) 0 else f.walkBottomUp().filter { it.isFile }.sumOf { it.length() }

    suspend fun sizes(): CacheSizes = withContext(Dispatchers.IO) {
        CacheSizes(audio = audioCache.size(), image = dirSize(imageDir), data = home.diskCacheSize())
    }

    fun applyLimit(mb: Int) {
        audioCache.setLimit(mb.toLong() * MB * 8 / 10)
    }

    suspend fun clear(audio: Boolean, images: Boolean, data: Boolean, keepKey: String? = null) = withContext(Dispatchers.IO) {
        if (audio) audioCache.clear(keepKey)
        if (images) {
            context.imageLoader.diskCache?.clear()
            context.imageLoader.memoryCache?.clear()
        }
        if (data) home.clearDiskCache()
    }

    /** 启动后低优先级执行 */
    suspend fun autoClean() = withContext(Dispatchers.IO) {
        val limit = settings.value.cacheLimitMb.toLong() * MB
        val s = sizes()
        if (s.total > limit) {
            context.imageLoader.diskCache?.clear()
            audioCache.setLimit(limit * 6 / 10)
            audioCache.setLimit(limit * 8 / 10)
        }
        // 清理下载中途退出残留的临时文件
        context.cacheDir.listFiles { f -> f.name.endsWith(".tmp") }?.forEach { it.delete() }
    }

    companion object {
        const val MB = 1024L * 1024L
    }
}

fun formatSize(bytes: Long): String = when {
    bytes >= 1024L * 1024 * 1024 -> "%.2f GB".format(bytes / 1024f / 1024f / 1024f)
    bytes >= 1024L * 1024 -> "%.1f MB".format(bytes / 1024f / 1024f)
    bytes >= 1024 -> "%.0f KB".format(bytes / 1024f)
    else -> "$bytes B"
}
