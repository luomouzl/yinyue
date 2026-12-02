package com.liuli.music.data.source

import android.os.SystemClock
import android.util.LruCache
import com.liuli.music.data.AccountRepo
import com.liuli.music.data.Http
import com.liuli.music.data.ImportedPlaylist
import com.liuli.music.data.LyricText
import com.liuli.music.data.OriginTag
import com.liuli.music.data.Quality
import com.liuli.music.data.ResolvedUrl
import com.liuli.music.data.SearchPage
import com.liuli.music.data.SettingsRepo
import com.liuli.music.data.Song
import com.liuli.music.data.Source
import com.liuli.music.data.runCatchingNetwork
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs

class SourceManager(
    private val http: Http,
    private val accounts: AccountRepo,
    private val settings: SettingsRepo,
) {
    val netease = NeteaseSource(http)
    val qq = QQSource(http)
    val kugou = KugouSource(http)
    val kuwo = KuwoSource(http)
    val bilibili = BilibiliSource(http)
    val migu = MiguSource(http)
    val fivesing = FivesingSource(http)
    val qianqian = QianqianSource(http)
    val qishui = QishuiSource(http)

    private val primarySearchable: List<MusicSource> = listOf(netease, qq, kugou, kuwo)
    private val extraSearchable: List<MusicSource> = listOf(bilibili, fivesing, qianqian, migu)
    private val all: List<MusicSource> = primarySearchable + extraSearchable + listOf(qishui)

    fun of(source: Source): MusicSource? = all.firstOrNull { it.source == source }

    fun isEnabled(source: Source): Boolean = settings.value.isSourceEnabled(source)

    /** 返回按「已登录平台最优先 → 其余主流平台 → go-music-dl 扩展源」排序的【已启用】可搜索平台 */
    /** 聚合搜索 / 自动换源可用：已启用且没被「自动过滤不可用音源」临时屏蔽 */
    private fun isUsable(source: Source): Boolean =
        isEnabled(source) && !settings.value.isSourceAutoBlocked(source)

    fun orderedSearchSources(): List<MusicSource> {
        val loggedSet = accounts.value.loggedSources().toSet()
        val combined = (primarySearchable + extraSearchable).filter { isUsable(it.source) }
            .ifEmpty { primarySearchable + extraSearchable }
        return combined.filter { it.source in loggedSet } + combined.filter { it.source !in loggedSet }
    }

    private data class CachedUrl(val url: ResolvedUrl, val time: Long)

    private val urlCache = ConcurrentHashMap<String, CachedUrl>()
    private val failedUntil = LruCache<String, Long>(256)
    private val matchCache = ConcurrentHashMap<String, Song>()
    private val lyricCache = ConcurrentHashMap<String, LyricText>()
    private val coverCache = ConcurrentHashMap<String, String>()

    fun cachedCover(key: String): String? = coverCache[key]

    /** 每首歌实际解析到的音质（song.key → Quality），UI 用它标注「目前音质」 */
    private val _resolvedQuality = MutableStateFlow<Map<String, Quality>>(emptyMap())
    val resolvedQuality: StateFlow<Map<String, Quality>> = _resolvedQuality.asStateFlow()

    // ---------------- 搜索 ----------------

    /**
     * 分页搜索：
     * - 指定单平台时，直接查该平台（支持网易/QQ/酷狗/酷我 + go-music-dl 的 B站/咪咕/5sing/千千）。
     * - 聚合「全部平台」时，严格优先搜索并前置展示【已登录平台】结果（占比 ≥ 65%），
     *   再平滑补充未登录主流平台与 go-music-dl 扩展音源，兼顾覆盖面与手机渲染流畅度。
     */
    suspend fun search(keyword: String, source: Source?, page: Int, pageSize: Int): SearchPage {
        require(pageSize > 0)
        val page0 = if (source != null) {
            if (!isEnabled(source)) throw IllegalStateException("${source.label} 已在设置中暂停，请先到设置启用")
            val provider = of(source)?.takeIf { it.source.searchable } ?: error("该平台不支持搜索")
            provider.search(keyword, page, pageSize)
        } else coroutineScope {
            val loggedSet = accounts.value.loggedSources().filter { isUsable(it) }.toSet()
            val ordered = orderedSearchSources()
            val loggedSources = ordered.filter { it.source in loggedSet }
            val otherSources = ordered.filter { it.source !in loggedSet }

            if (loggedSources.isNotEmpty()) {
                // 已登录平台优先拿到足量高质量结果，其余已启用扩展源限时并发补位，不拖慢主搜索
                val loggedTarget = if (otherSources.isEmpty()) pageSize else ((pageSize * 65) / 100).coerceAtLeast(10).coerceAtMost(pageSize)
                val loggedEach = ((loggedTarget + loggedSources.size - 1) / loggedSources.size).coerceAtLeast(4).coerceAtMost(pageSize)
                val otherEach = if (otherSources.size <= 2) 6 else 3

                val loggedJobs = loggedSources.map { s ->
                    async { withTimeoutOrNull(6_500) { runCatchingNetwork { s.search(keyword, page, loggedEach) }.getOrNull() } }
                }
                val otherJobs = otherSources.map { s ->
                    async { withTimeoutOrNull(3_800) { runCatchingNetwork { s.search(keyword, page, otherEach) }.getOrNull() } }
                }
                val loggedPages = loggedJobs.map { it.await() }
                val otherPages = otherJobs.map { it.await() }
                val allPages = loggedPages + otherPages
                if (allPages.all { it == null }) throw IllegalStateException("所有已启用平台都没有响应，请检查网络")

                val merged = ArrayList<Song>(pageSize + 4)
                val seen = HashSet<String>()
                fun interleaveInto(pages: List<SearchPage?>, limit: Int) {
                    if (merged.size >= limit) return
                    val lists = pages.map { it?.songs ?: emptyList() }
                    val max = lists.maxOfOrNull { it.size } ?: 0
                    for (i in 0 until max) {
                        for (l in lists) {
                            val song = l.getOrNull(i) ?: continue
                            if (seen.add(song.key)) {
                                merged += song
                                if (merged.size >= limit) return
                            }
                        }
                    }
                }
                // 1. 已登录平台结果全部优先置顶
                interleaveInto(loggedPages, loggedTarget)
                // 2. 用未登录已启用平台 + go-music-dl 扩展源补齐至 pageSize
                interleaveInto(otherPages, pageSize)
                // 3. 若扩展源不足，继续用已登录平台剩余结果填满一页
                if (merged.size < pageSize) interleaveInto(loggedPages, pageSize)

                SearchPage(merged, allPages.sumOf { it?.total ?: 0 }, page, allPages.any { it?.hasMore == true })
            } else {
                // 尚未登录任何已启用平台：并发搜索所有已启用的主流源与扩展源，动态分配每源条数保证满页
                val enabledPrimary = primarySearchable.filter { isUsable(it.source) }
                    .ifEmpty { primarySearchable.filter { isEnabled(it.source) } }
                val enabledExtra = extraSearchable.filter { isUsable(it.source) }
                val totalCount = (enabledPrimary.size + enabledExtra.size).coerceAtLeast(1)
                val primaryEach = ((pageSize + totalCount - 1) / totalCount).coerceAtLeast(5).coerceAtMost(pageSize)
                val extraEach = ((pageSize + totalCount - 1) / totalCount).coerceAtLeast(3).coerceAtMost(pageSize)

                val primaryJobs = enabledPrimary.map { s ->
                    async { withTimeoutOrNull(6_500) { runCatchingNetwork { s.search(keyword, page, primaryEach) }.getOrNull() } }
                }
                val extraJobs = enabledExtra.map { s ->
                    async { withTimeoutOrNull(3_800) { runCatchingNetwork { s.search(keyword, page, extraEach) }.getOrNull() } }
                }
                val primaryPages = primaryJobs.map { it.await() }
                val extraPages = extraJobs.map { it.await() }
                val allPages = primaryPages + extraPages
                if (allPages.all { it == null }) throw IllegalStateException("所有已启用平台都没有响应，请检查网络")

                val merged = ArrayList<Song>(pageSize)
                val seen = HashSet<String>()
                val allLists = allPages.map { it?.songs ?: emptyList() }
                val max = allLists.maxOfOrNull { it.size } ?: 0
                outer@ for (i in 0 until max) {
                    for (l in allLists) {
                        val song = l.getOrNull(i) ?: continue
                        if (seen.add(song.key)) {
                            merged += song
                            if (merged.size >= pageSize) break@outer
                        }
                    }
                }
                SearchPage(merged, allPages.sumOf { it?.total ?: 0 }, page, allPages.any { it?.hasMore == true })
            }
        }
        // 已确认原平台和换源都放不出来的歌，不再出现在搜索结果里
        val songs = if (settings.value.autoFilterSources) page0.songs.filter { deadSongs.get(it.key) == null } else page0.songs
        return page0.copy(songs = markOrigins(songs))
    }

    /**
     * 原唱标注：网易云自带 originCoverType 直接用；
     * 其余按同名歌曲分组，排在最前、标题干净的版本视为原唱，其它歌手的同名版本视为翻唱。
     */
    private fun markOrigins(songs: List<Song>): List<Song> {
        val groups = songs.groupBy { Text.normTitle(it.title) }
        return songs.map { s ->
            if (s.origin != OriginTag.UNKNOWN) return@map s
            val group = groups[Text.normTitle(s.title)].orEmpty()
            val explicit = group.firstOrNull { it.origin == OriginTag.ORIGINAL }
            val originalArtist = explicit?.firstArtist
                ?: group.firstOrNull { it.origin == OriginTag.UNKNOWN }?.firstArtist
            when {
                group.size < 2 && explicit == null -> s
                originalArtist != null && sameArtist(s.firstArtist, originalArtist) -> s.copy(origin = OriginTag.ORIGINAL)
                originalArtist != null -> s.copy(origin = OriginTag.COVER)
                else -> s
            }
        }
    }

    private fun sameArtist(a: String, b: String): Boolean {
        val x = a.lowercase().replace(" ", "")
        val y = b.lowercase().replace(" ", "")
        return x.isNotEmpty() && y.isNotEmpty() && (x == y || x in y || y in x)
    }

    // ---------------- 播放地址 ----------------

    /**
     * 解析播放地址。顺序：内存缓存 → 原平台 → 其它平台的同一首歌（原平台是 VIP / 试听 / 无版权时）。
     */
    suspend fun resolve(song: Song, quality: Quality): ResolvedUrl? {
        val cacheKey = "${song.key}|${quality.name}"
        val now = SystemClock.elapsedRealtime()
        urlCache[cacheKey]?.let {
            if (now - it.time < 8 * 60_000) {
                publishQuality(song.key, it.url.quality)
                return it.url
            }
        }
        if ((failedUntil.get(cacheKey) ?: 0L) > now) return null

        val lower = Quality.entries.asReversed().filter { it.rank < quality.rank }
        var preview: ResolvedUrl? = null
        val resolved = withTimeoutOrNull(10_000) {
            coroutineScope {
                val alternative = async(start = CoroutineStart.LAZY) { findAlternative(song) }
                try {
                    val original = async { attempt(song, quality, 5_000) }
                    // 原平台响应慢时，提前开始搜索，给替代地址的请求留出时间。
                    if (withTimeoutOrNull(2_500) { original.join(); true } == null) alternative.start()
                    preview = original.await()
                    preview?.takeUnless { it.trial }?.let { return@coroutineScope it }
                    alternative.start()
                    resolveLower(song, lower)?.let { return@coroutineScope it }

                    val match = alternative.await() ?: return@coroutineScope null
                    val timeout = if (match.source == Source.NETEASE) 1_100L else 2_500L
                    attempt(match, quality, timeout)?.takeUnless { it.trial }
                        ?: resolveLower(match, lower)
                } finally {
                    alternative.cancel()
                }
            }
        } ?: preview
        val finished = SystemClock.elapsedRealtime()
        recordOutcome(song, resolved)
        if (resolved == null) {
            failedUntil.put(cacheKey, finished + 120_000)
        } else {
            failedUntil.remove(cacheKey)
            urlCache[cacheKey] = CachedUrl(resolved, finished)
            publishQuality(song.key, resolved.quality)
        }
        return resolved
    }

    private suspend fun attempt(song: Song, quality: Quality, timeoutMs: Long): ResolvedUrl? =
        withTimeoutOrNull(timeoutMs) {
            runCatchingNetwork { of(song.source)?.resolveUrl(song, quality) }.getOrNull()
        }

    private suspend fun resolveLower(song: Song, qualities: List<Quality>): ResolvedUrl? {
        // 网易云每次只请求一档，其余可播放音源已经在各自的 resolveUrl 内尝试低音质。
        if (song.source != Source.NETEASE) return null
        for (quality in qualities) {
            val url = attempt(song, quality, 700)?.takeUnless { it.trial }
            if (url != null) return url
        }
        return null
    }

    // ---------------- 音源健康度：自动过滤不可用的平台 / 歌曲 ----------------

    private val consecutiveFails = ConcurrentHashMap<Source, Int>()
    @Volatile private var lastSuccessMs = 0L
    /** 已确认放不出来的歌（原平台 + 换源都失败） */
    private val deadSongs = LruCache<String, Boolean>(500)
    private val _notices = MutableSharedFlow<String>(extraBufferCapacity = 4)
    /** 给界面弹提示用，例如某平台被自动屏蔽 */
    val notices: SharedFlow<String> = _notices

    private fun recordOutcome(song: Song, resolved: ResolvedUrl?) {
        if (!song.source.searchable) return
        val now = SystemClock.elapsedRealtime()
        if (resolved != null && !resolved.trial) {
            consecutiveFails.remove(song.source)
            deadSongs.remove(song.key)
            lastSuccessMs = now
            return
        }
        if (resolved == null) deadSongs.put(song.key, true)
        val fails = consecutiveFails.merge(song.source, 1) { a, b -> a + b } ?: 1
        // 最近 30 分钟内别的歌放成功过，才说明网络正常、确实是这个平台的问题
        val networkOk = lastSuccessMs > 0 && now - lastSuccessMs < 30 * 60_000L
        if (fails >= 5 && networkOk && settings.value.autoFilterSources) {
            consecutiveFails.remove(song.source)
            val wall = System.currentTimeMillis()
            settings.update {
                it.copy(blockedSources = it.blockedSources.filterValues { until -> until > wall } +
                    (song.source.name to wall + 24 * 3_600_000L))
            }
            _notices.tryEmit("${song.source.label}连续多首放不出来，24 小时内搜索会自动跳过（设置 → 搜索源服务 可恢复）")
        }
    }

    /** 清空自动屏蔽记录，立刻恢复所有平台 */
    fun resetSourceHealth() {
        consecutiveFails.clear()
        deadSongs.evictAll()
        settings.update { it.copy(blockedSources = emptyMap()) }
    }

    private fun publishQuality(key: String, q: Quality) {
        _resolvedQuality.update { if (it[key] == q) it else it + (key to q) }
    }

    fun invalidate(song: Song) {
        val prefix = "${song.key}|"
        urlCache.keys.removeAll { it.startsWith(prefix) }
        failedUntil.snapshot().keys.filter { it.startsWith(prefix) }.forEach { failedUntil.remove(it) }
        _resolvedQuality.update { it - song.key }
    }

    /** 在其它平台找同一首歌（歌名 + 歌手 + 时长打分），严格优先尝试已登录平台，再回退到免费可用音源 */
    suspend fun findAlternative(song: Song): Song? {
        matchCache[song.key]?.takeIf { isEnabled(it.source) }?.let { return it }
        val keyword = "${song.title.replace(Regex("[(（].*?[)）]"), "").trim()} ${song.firstArtist}".trim()
        val logged = accounts.value.loggedSources().filter { isUsable(it) }.mapNotNull { of(it) }
        val fallbackPool = listOf(kuwo, fivesing, qianqian, bilibili, migu, qq, kugou, netease).filter { isUsable(it.source) }
        val order = (logged + fallbackPool).distinctBy { it.source }.filter { it.source != song.source }
        val deadline = SystemClock.elapsedRealtime() + 4_500
        val matches = coroutineScope {
            order.map { source ->
                async {
                    withTimeoutOrNull(deadline - SystemClock.elapsedRealtime()) {
                        runCatchingNetwork {
                            val page = if (source === netease) netease.searchBasic(keyword, 1, 6)
                            else source.search(keyword, 1, 6)
                            page.songs
                        }.getOrNull().orEmpty()
                    }.orEmpty()
                }
            }.awaitAll()
        }
        // awaitAll 保留平台顺序，maxByOrNull 在同分时选先出现的结果。
        val best = matches.asSequence().flatten().map { it to score(song, it) }.maxByOrNull { it.second }
        return best?.takeIf { it.second >= 4.0 }?.first?.also { matchCache[song.key] = it }
    }

    private fun score(target: Song, c: Song): Double {
        var sc = 0.0
        val t1 = Text.normTitle(target.title)
        val t2 = Text.normTitle(c.title)
        if (t1.isBlank() || t2.isBlank()) return 0.0
        if (t1 == t2) sc += 3 else if (t1 in t2 || t2 in t1) sc += 1.5
        if (sameArtist(target.firstArtist, c.firstArtist)) sc += 2
        if (target.durationMs > 0 && c.durationMs > 0 && abs(target.durationMs - c.durationMs) < 5000) sc += 1
        if (c.origin == OriginTag.UNKNOWN || c.origin == OriginTag.ORIGINAL) sc += 0.5
        if (c.vip) sc -= 0.5
        return sc
    }

    // ---------------- 歌词 / 封面 ----------------

    suspend fun lyric(song: Song): LyricText? {
        lyricCache[song.key]?.let { return it }
        var l = runCatchingNetwork { of(song.source)?.lyric(song) }.getOrNull()
        if (l?.lrc.isNullOrBlank()) {
            val alt = findAlternative(song)
            if (alt != null) l = runCatchingNetwork { of(alt.source)?.lyric(alt) }.getOrNull()
        }
        if (l != null && !l.lrc.isNullOrBlank()) lyricCache[song.key] = l
        return l
    }

    suspend fun cover(song: Song): String? {
        song.coverUrl?.takeIf { it.isNotBlank() }?.let {
            coverCache[song.key] = it
            return it
        }
        coverCache[song.key]?.let { return it }
        val resolved = runCatchingNetwork { of(song.source)?.cover(song) }.getOrNull()?.takeIf { it.isNotBlank() }
        if (resolved != null) coverCache[song.key] = resolved
        return resolved
    }

    // ---------------- 分享链接导入 ----------------

    // 5sing 和酷狗共用根域，先认具体子域。
    private fun shareSource(url: String): MusicSource? =
        if (fivesing.owns(url)) fivesing else all.firstOrNull { it.owns(url) }

    private val urlRegex = Regex("https?://[\\w\\-._~:/?#\\[\\]@!$&'()*+,;=%]+")

    /** 从分享文本里提取链接 → 识别平台 → 跟随短链 → 取歌单 id → 拉取全部歌曲 */
    suspend fun importFromShare(text: String): ImportedPlaylist {
        val url = urlRegex.find(text)?.value ?: error("没有在文本里找到链接")
        val (finalUrl, html) = runCatchingNetwork { http.resolvePage(url) }.getOrElse { url to "" }
        val platform = shareSource(finalUrl) ?: shareSource(url) ?: error("暂不支持这个平台的链接")
        val id = platform.extractPlaylistId(finalUrl, html)
            ?: platform.extractPlaylistId(url, html)
            ?: error("没有在链接里找到歌单信息（${platform.source.label}）")
        if (platform is QishuiSource && id.startsWith("http")) {
            return platform.parseSharePage(html) ?: platform.playlist(id)
        }
        return platform.playlist(id)
    }
}
