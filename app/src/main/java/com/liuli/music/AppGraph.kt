package com.liuli.music

import android.app.Application
import com.liuli.music.data.AccountRepo
import com.liuli.music.data.CacheRepo
import com.liuli.music.data.DownloadRepo
import com.liuli.music.data.HomeRepo
import com.liuli.music.data.Http
import com.liuli.music.data.LibraryRepo
import com.liuli.music.data.LoadStage
import com.liuli.music.data.LyricRepo
import com.liuli.music.data.RecommendEngine
import com.liuli.music.data.SettingsRepo
import com.liuli.music.data.source.SourceManager
import com.liuli.music.player.AudioCache
import com.liuli.music.player.DesktopLyrics
import com.liuli.music.player.PlayerController
import com.liuli.music.player.PlayerEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** 简单的依赖容器，所有单例在这里创建 */
object AppGraph {
    lateinit var app: Application
        private set

    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    lateinit var http: Http
    lateinit var accounts: AccountRepo
    lateinit var settings: SettingsRepo
    lateinit var library: LibraryRepo
    lateinit var sources: SourceManager
    lateinit var recommend: RecommendEngine
    lateinit var home: HomeRepo
    lateinit var audioCache: AudioCache
    lateinit var engine: PlayerEngine
    lateinit var lyrics: LyricRepo
    lateinit var player: PlayerController
    lateinit var downloads: DownloadRepo
    lateinit var cache: CacheRepo
    lateinit var desktopLyrics: DesktopLyrics

    fun init(app: Application) {
        this.app = app
        accounts = AccountRepo(app)
        http = Http()
        http.cookieProvider = { host -> accounts.value.cookieFor(host) }
        settings = SettingsRepo(app)
        library = LibraryRepo(app, scope)
        sources = SourceManager(http, accounts, settings)
        recommend = RecommendEngine(sources, library, accounts, settings)
        home = HomeRepo(app, sources, recommend)
        audioCache = AudioCache(app, settings.value.cacheLimitMb.toLong() * CacheRepo.MB * 8 / 10)
        engine = PlayerEngine(app, sources, library, audioCache)
        lyrics = LyricRepo(sources, library, scope)
        player = PlayerController(app, engine, library, settings, lyrics, sources, scope)
        downloads = DownloadRepo(app, http.client, sources, library, settings, scope)
        cache = CacheRepo(app, audioCache, home, settings)
        desktopLyrics = DesktopLyrics(app, player, lyrics, settings, scope)
        startup()
    }

    /**
     * 梯次启动（优先级从高到低）：
     *  0. 本地收藏夹、设置（几十毫秒，界面马上可用）
     *  1. 首页磁盘缓存（立即展示上次的内容）
     *  2. 恢复上次播放队列（不联网）
     *  3. 并发刷新首页首屏区块，再补全其它分类和每日推荐
     *  4. 缓存自动清理（最后、最低优先级）
     */
    private fun startup() = scope.launch {
        home.setStage(LoadStage.LIBRARY)
        library.load()
        home.loadCache()
        player.restoreLastQueue()
        desktopLyrics.start()
        launch { home.refreshGradually() }
        delay(15_000)
        cache.autoClean()
    }
}
