package com.liuli.music.data

import android.content.Context
import com.liuli.music.data.source.SourceManager
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer

@Serializable
private data class Timed<T>(val time: Long, val data: T)

/** 启动阶段，用于首次启动的加载动画文案 */
enum class LoadStage(val text: String) {
    LIBRARY("正在翻开你的收藏夹"),
    CACHE("正在读取上次的缓存"),
    BANNER("正在挂上首页的小横幅"),
    PLAYLISTS("正在挑选推荐歌单"),
    TOPLIST("正在刷新排行榜"),
    DAILY("正在为你挑每日 30 首"),
    DONE("准备好啦"),
}

/**
 * 首页数据 + 梯次预加载：
 *  1. 本地收藏（LibraryRepo.load）
 *  2. 读磁盘缓存，立刻展示上次的首页
 *  3. 按区块依次、错峰刷新过期的数据（横幅 → 推荐歌单逐个分类 → 排行榜 → 每日推荐）
 * 首次启动没有缓存时，UI 显示加载动画，等第一批区块到位后进入首页，其余继续后台补齐。
 */
class HomeRepo(
    context: Context,
    private val sources: SourceManager,
    private val recommend: RecommendEngine,
) {
    private val dir = File(context.filesDir, "home_cache").apply { mkdirs() }

    private val _banners = MutableStateFlow<List<Banner>>(emptyList())
    val banners: StateFlow<List<Banner>> = _banners.asStateFlow()

    private val _toplists = MutableStateFlow<List<PlaylistInfo>>(emptyList())
    val toplists: StateFlow<List<PlaylistInfo>> = _toplists.asStateFlow()

    private val _catPlaylists = MutableStateFlow<Map<String, List<PlaylistInfo>>>(emptyMap())
    val catPlaylists: StateFlow<Map<String, List<PlaylistInfo>>> = _catPlaylists.asStateFlow()

    private val _daily = MutableStateFlow<DailyData?>(null)
    val daily: StateFlow<DailyData?> = _daily.asStateFlow()

    private val _hot = MutableStateFlow<List<String>>(emptyList())
    val hotSearch: StateFlow<List<String>> = _hot.asStateFlow()

    private val _stage = MutableStateFlow(LoadStage.LIBRARY)
    val stage: StateFlow<LoadStage> = _stage.asStateFlow()

    /** 首页是否已有可展示的内容（缓存或首批网络数据） */
    private val _ready = MutableStateFlow(false)
    val ready: StateFlow<Boolean> = _ready.asStateFlow()

    private val _cacheLoaded = MutableStateFlow(false)
    val cacheLoaded: StateFlow<Boolean> = _cacheLoaded.asStateFlow()

    /** 正在刷新的区块名，UI 在对应区块上显示一个小的刷新指示 */
    private val _refreshing = MutableStateFlow<String?>(null)
    val refreshing: StateFlow<String?> = _refreshing.asStateFlow()

    @Volatile var hadCache = false
        private set

    private val refreshLock = Mutex()
    private val dailyLock = Mutex()
    private val activeSections = mutableListOf<String>()

    private val bannerSer = Timed.serializer(ListSerializer(Banner.serializer()))
    private val plSer = Timed.serializer(ListSerializer(PlaylistInfo.serializer()))
    private val dailySer = Timed.serializer(DailyData.serializer())
    private val strSer = Timed.serializer(ListSerializer(String.serializer()))

    private fun <T> read(name: String, ser: KSerializer<Timed<T>>): Timed<T>? {
        val f = File(dir, "$name.json")
        if (!f.exists()) return null
        return runCatching { AppJson.decodeFromString(ser, f.readText()) }.getOrNull()
    }

    private fun <T> write(name: String, ser: KSerializer<Timed<T>>, data: T) {
        runCatching { File(dir, "$name.json").writeText(AppJson.encodeToString(ser, Timed(System.currentTimeMillis(), data))) }
    }

    private fun fresh(t: Timed<*>?, ttlMs: Long) = t != null && System.currentTimeMillis() - t.time < ttlMs

    fun today(): String = SimpleDateFormat("yyyy-MM-dd", Locale.CHINA).format(Date())

    fun setStage(s: LoadStage) {
        _stage.value = s
    }

    /** 第二梯队：读磁盘缓存 */
    suspend fun loadCache() = withContext(Dispatchers.IO) {
        _stage.value = LoadStage.CACHE
        read("banners", bannerSer)?.let { _banners.value = it.data.filter(Banner::isHomeBanner).distinctBy(Banner::imageUrl) }
        read("toplists", plSer)?.let { _toplists.value = it.data.distinctBy(PlaylistInfo::id) }
        val cats = HashMap<String, List<PlaylistInfo>>()
        Catalog.homeCats.forEach { c -> read("cat_$c", plSer)?.let { cats[c] = it.data.distinctBy(PlaylistInfo::id) } }
        _catPlaylists.value = cats
        read("daily", dailySer)?.let { _daily.value = it.data }
        read("hot", strSer)?.let { _hot.value = it.data }
        hadCache = _banners.value.isNotEmpty() || cats.values.any { it.isNotEmpty() } ||
            _toplists.value.isNotEmpty() || _daily.value?.songs?.isNotEmpty() == true
        if (hadCache) _ready.value = true
        _cacheLoaded.value = true
    }

    /** 首屏请求优先，首页缓存只刷新过期区块。 */
    suspend fun refreshGradually(force: Boolean = false) = withContext(Dispatchers.IO) {
        refreshLock.withLock {
            val permits = Semaphore(3)
            suspend fun refreshCategory(cat: String): Unit = permits.withPermit {
                val key = "cat_$cat"
                if (force || !fresh(read(key, plSer), 12 * HOUR)) {
                    section(key) {
                        val (page, _) = sources.netease.topPlaylists(cat, 0, 12)
                        val list = page.distinctBy(PlaylistInfo::id)
                        if (list.isNotEmpty()) {
                            _catPlaylists.update { it + (cat to list) }
                            if (cat == Catalog.homeCats.first()) _ready.value = true
                            write(key, plSer, list)
                        }
                    }
                }
            }

            _stage.value = LoadStage.BANNER
            coroutineScope {
                listOf(
                    async {
                        permits.withPermit<Unit> {
                            if (force || _banners.value.isEmpty() || !fresh(read("banners", bannerSer), 6 * HOUR)) {
                                section("banners") {
                                    val list = sources.netease.banners()
                                    if (list.isNotEmpty()) {
                                        _banners.value = list
                                        _ready.value = true
                                        write("banners", bannerSer, list)
                                    }
                                }
                            }
                        }
                    },
                    async { refreshCategory(Catalog.homeCats.first()) },
                    async {
                        permits.withPermit<Unit> {
                            if (force || !fresh(read("toplists", plSer), 6 * HOUR)) {
                                section("toplists") {
                                    val list = sources.netease.toplists().distinctBy(PlaylistInfo::id)
                                    if (list.isNotEmpty()) {
                                        _toplists.value = list
                                        write("toplists", plSer, list)
                                    }
                                }
                            }
                        }
                    },
                ).awaitAll()
            }

            _ready.value = true
            _stage.value = LoadStage.PLAYLISTS
            coroutineScope {
                val categories = Catalog.homeCats.drop(1).map { cat -> async { refreshCategory(cat) } }
                val hot = async {
                    permits.withPermit<Unit> {
                        if (!fresh(read("hot", strSer), HOUR)) {
                            section("hot") {
                                val words = sources.netease.hotSearch()
                                if (words.isNotEmpty()) {
                                    _hot.value = words
                                    write("hot", strSer, words)
                                }
                            }
                        }
                    }
                }
                categories.awaitAll()
                hot.await()
            }

        }
        _stage.value = LoadStage.DAILY
        if (force || _daily.value?.date != today()) refreshDaily()
        _stage.value = LoadStage.DONE
    }

    suspend fun refreshDaily() = withContext(Dispatchers.IO) {
        if (!dailyLock.tryLock()) return@withContext
        try {
            section("daily") {
                val d = recommend.buildDaily(today())
                if (d.songs.isNotEmpty()) {
                    _daily.value = d
                    write("daily", dailySer, d)
                }
            }
        } finally {
            dailyLock.unlock()
        }
    }

    private suspend fun section(name: String, block: suspend () -> Unit) {
        synchronized(activeSections) {
            activeSections.add(name)
            _refreshing.value = name
        }
        try {
            runCatchingNetwork { block() }
        } finally {
            synchronized(activeSections) {
                activeSections.remove(name)
                _refreshing.value = activeSections.lastOrNull()
            }
        }
    }

    fun markReady() {
        _ready.value = true
    }

    // ---------- 风格推荐：每个风格每天缓存一份 ----------

    private val songListSer = Timed.serializer(ListSerializer(Song.serializer()))

    suspend fun cachedStyle(id: String): List<Song>? = withContext(Dispatchers.IO) {
        read("style_$id", songListSer)?.data
    }

    suspend fun loadStyle(style: StyleDef, force: Boolean = false): List<Song> = withContext(Dispatchers.IO) {
        val c = read("style_${style.id}", songListSer)
        if (!force && c != null && fresh(c, 20 * HOUR) && c.data.isNotEmpty()) return@withContext c.data
        val songs = recommend.buildStyle(style, today())
        if (songs.isNotEmpty()) write("style_${style.id}", songListSer, songs)
        songs
    }

    fun clearDiskCache() {
        dir.listFiles()?.forEach { it.delete() }
    }

    fun diskCacheSize(): Long = dir.listFiles()?.sumOf { it.length() } ?: 0

    companion object {
        private const val HOUR = 3_600_000L
    }
}
