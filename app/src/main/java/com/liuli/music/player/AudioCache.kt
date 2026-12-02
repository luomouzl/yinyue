package com.liuli.music.player

import android.content.Context
import android.net.Uri
import androidx.media3.common.C
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.TransferListener
import androidx.media3.datasource.cache.Cache
import androidx.media3.datasource.cache.CacheEvictor
import androidx.media3.datasource.cache.CacheSpan
import androidx.media3.datasource.cache.SimpleCache
import java.io.File
import java.util.TreeSet

/**
 * 可在运行时修改上限的 LRU 淘汰器：缓存达到上限后自动删掉最久没播放的歌曲片段。
 * （Media3 自带的 LeastRecentlyUsedCacheEvictor 上限是写死的，设置里改上限需要重启）
 */
class MutableLruEvictor(@Volatile var maxBytes: Long) : CacheEvictor {
    private val spans = TreeSet<CacheSpan> { a, b ->
        val t = a.lastTouchTimestamp.compareTo(b.lastTouchTimestamp)
        if (t != 0) t else a.compareTo(b)
    }
    private var currentSize = 0L

    val size: Long get() = currentSize

    override fun requiresCacheSpanTouches() = true
    override fun onCacheInitialized() = Unit

    override fun onStartFile(cache: Cache, key: String, position: Long, length: Long) {
        if (length != C.LENGTH_UNSET.toLong()) evict(cache, length)
    }

    override fun onSpanAdded(cache: Cache, span: CacheSpan) {
        spans.add(span)
        currentSize += span.length
        evict(cache, 0)
    }

    override fun onSpanRemoved(cache: Cache, span: CacheSpan) {
        spans.remove(span)
        currentSize -= span.length
    }

    override fun onSpanTouched(cache: Cache, oldSpan: CacheSpan, newSpan: CacheSpan) {
        onSpanRemoved(cache, oldSpan)
        onSpanAdded(cache, newSpan)
    }

    fun evict(cache: Cache, required: Long) {
        while (currentSize + required > maxBytes && spans.isNotEmpty()) {
            runCatching { cache.removeSpan(spans.first()) }.onFailure { spans.pollFirst() }
        }
    }
}

class AudioCache(context: Context, limitBytes: Long) {
    val evictor = MutableLruEvictor(limitBytes)
    val cache = SimpleCache(File(context.cacheDir, "audio_cache"), evictor, StandaloneDatabaseProvider(context))

    fun setLimit(bytes: Long) {
        evictor.maxBytes = bytes
        synchronized(cache) { evictor.evict(cache, 0) }
    }

    fun size(): Long = cache.cacheSpace

    fun clear(keepKey: String? = null) {
        cache.keys.toList().forEach { key -> if (key != keepKey) runCatching { cache.removeResource(key) } }
    }
}

/**
 * 按 URI 选择数据源：在线歌曲（lmusic://）走 “缓存 → 解析真实地址 → 网络”，
 * 本地已下载的歌直接读文件，不进缓存。
 */
class RoutingDataSourceFactory(
    private val online: DataSource.Factory,
    private val direct: DataSource.Factory,
) : DataSource.Factory {
    override fun createDataSource(): DataSource = RoutingDataSource(online.createDataSource(), direct.createDataSource())
}

private class RoutingDataSource(private val online: DataSource, private val direct: DataSource) : DataSource {
    private var active: DataSource? = null

    override fun addTransferListener(transferListener: TransferListener) {
        online.addTransferListener(transferListener)
        direct.addTransferListener(transferListener)
    }

    override fun open(dataSpec: DataSpec): Long {
        val ds = if (dataSpec.uri.scheme == SongUri.SCHEME) online else direct
        active = ds
        return ds.open(dataSpec)
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int =
        active?.read(buffer, offset, length) ?: C.RESULT_END_OF_INPUT

    override fun getUri(): Uri? = active?.uri

    override fun getResponseHeaders(): Map<String, List<String>> = active?.responseHeaders ?: emptyMap()

    override fun close() {
        try {
            active?.close()
        } finally {
            active = null
        }
    }
}
