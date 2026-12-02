package com.liuli.music

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache

class App : Application(), ImageLoaderFactory {
    override fun onCreate() {
        super.onCreate()
        AppGraph.init(this)
        runCatching { com.liuli.music.data.LauncherIcon.apply(this, AppGraph.settings.value.appIcon) }
    }

    /** 封面图：内存缓存 + 200MB 磁盘缓存，第二次打开直接读本地 */
    override fun newImageLoader(): ImageLoader = ImageLoader.Builder(this)
        .okHttpClient(AppGraph.http.client)
        .memoryCache { MemoryCache.Builder(this).maxSizePercent(0.2).build() }
        .diskCache {
            DiskCache.Builder()
                .directory(cacheDir.resolve("image_cache"))
                .maxSizeBytes(200L * 1024 * 1024)
                .build()
        }
        .respectCacheHeaders(false)
        .crossfade(220)
        .build()
}
