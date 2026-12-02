package com.liuli.music.data

import com.liuli.music.data.source.SourceManager
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.random.Random

/**
 * 每日推荐 30 首 & 风格推荐：优先推荐【已登录平台】的歌曲，并贴近收藏夹口味。
 *  - 若已登录任意平台（网易/QQ/酷狗/酷我/B站），优先从已登录平台拉取收藏歌手与热门曲目置顶推荐；
 *  - 若已登录网易云，同时补充网易云「相似歌曲」；
 *  - 不足 30 首时先在已登录平台补热门歌，再由热歌榜 / 飙升榜兜底；
 *  - 排除已收藏的歌，同一歌手最多 4 首，用日期做随机种子保证当天结果稳定。
 */
class RecommendEngine(
    private val sources: SourceManager,
    private val library: LibraryRepo,
    private val accounts: AccountRepo,
    private val settings: SettingsRepo,
) {

    suspend fun buildDaily(date: String): DailyData {
        val rnd = Random(date.hashCode())
        val seeds = library.tasteSeeds()
        val exclude = seeds.map { it.key }.toHashSet()
        val seenTitles = seeds.map { it.title.lowercase() + "|" + it.firstArtist.lowercase() }.toHashSet()
        val loggedSources = accounts.value.loggedSources().filter { settings.value.isSourceEnabled(it) }
        val loggedImpls = loggedSources.mapNotNull { sources.of(it) }
        val primaryPools = ArrayList<List<Song>>()
        val fallbackPools = ArrayList<List<Song>>()

        val loggedPrefix = if (loggedSources.isNotEmpty()) {
            "优先已登录(${loggedSources.joinToString("/") { it.short }}) · "
        } else ""
        var basedOn = if (loggedPrefix.isNotEmpty()) "${loggedPrefix}热门精选" else "热门榜单"

        if (seeds.isNotEmpty()) {
            val artists = seeds.flatMap { s -> s.artist.split('/', '、', '&', ',', '，').map { it.trim() } }
                .filter { it.isNotEmpty() }
                .groupingBy { it }.eachCount()
                .entries.sortedByDescending { it.value }
                .take(10).map { it.key }
            basedOn = "${loggedPrefix}根据你收藏的 " + artists.take(3).joinToString("、")
            val picked = (artists.take(3) + artists.drop(3).shuffled(rnd).take(3)).distinct()
            val queryTargets = loggedImpls.ifEmpty { sources.orderedSearchSources().take(1) }
            for (a in picked) {
                for (src in queryTargets) {
                    val page = withTimeoutOrNull(8_000) { runCatchingNetwork { src.search(a, 1, 16) }.getOrNull() } ?: continue
                    val matched = page.songs.filter { sameArtist(it, a) }.shuffled(rnd).take(6)
                    if (matched.isNotEmpty()) {
                        if (src.source in loggedSources) primaryPools += matched else fallbackPools += matched
                    }
                    delay(180)
                }
            }
            val neteaseSeeds = seeds.filter { it.source == Source.NETEASE }.shuffled(rnd).take(4)
            for (s in neteaseSeeds) {
                val simi = withTimeoutOrNull(8_000) { runCatchingNetwork { sources.netease.simiSongs(s.id) }.getOrNull() } ?: continue
                val pickedSimi = simi.shuffled(rnd).take(6)
                if (Source.NETEASE in loggedSources) primaryPools += pickedSimi else fallbackPools += pickedSimi
                delay(200)
            }
        } else if (loggedImpls.isNotEmpty()) {
            // 无收藏种子但已登录平台时，直接用已登录平台搜索精选热词，优先推送已登录平台音源
            val hotTerms = listOf("华语流行", "周杰伦", "薛之谦", "林俊杰", "邓紫棋", "毛不易", "陈奕迅", "古风").shuffled(rnd).take(4)
            for (term in hotTerms) {
                for (src in loggedImpls) {
                    val page = withTimeoutOrNull(8_000) { runCatchingNetwork { src.search(term, 1, 12) }.getOrNull() } ?: continue
                    if (page.songs.isNotEmpty()) primaryPools += page.songs.shuffled(rnd).take(6)
                    delay(180)
                }
            }
        }

        val result = LinkedHashMap<String, Song>()
        val perArtist = HashMap<String, Int>()
        fun offer(s: Song): Boolean {
            if (s.key in exclude || s.key in result) return false
            if (s.origin == OriginTag.INSTRUMENTAL || s.origin == OriginTag.REMIX) return false
            val n = perArtist[s.firstArtist] ?: 0
            if (n >= 4 || !seenTitles.add(s.title.lowercase() + "|" + s.firstArtist.lowercase())) return false
            perArtist[s.firstArtist] = n + 1
            result[s.key] = s
            return true
        }

        fun drainInterleaved(pools: List<List<Song>>) {
            val maxLen = pools.maxOfOrNull { it.size } ?: 0
            for (i in 0 until maxLen) {
                for (p in pools) {
                    p.getOrNull(i)?.let { offer(it) }
                    if (result.size >= TARGET) return
                }
            }
        }

        // 1. 优先装填【已登录平台】候选歌曲
        drainInterleaved(primaryPools)
        // 2. 不足时用其余个性化候选补齐
        if (result.size < TARGET) drainInterleaved(fallbackPools)

        // 3. 若仍不足且已登录了非网易平台，先在已登录平台补热门流行歌
        if (result.size < TARGET && loggedImpls.any { it.source != Source.NETEASE }) {
            val fillTerms = listOf("热歌", "流行金曲", "抖音热歌", "治愈").shuffled(rnd).take(2)
            for (term in fillTerms) {
                for (src in loggedImpls) {
                    val page = withTimeoutOrNull(7_000) { runCatchingNetwork { src.search(term, 1, 15) }.getOrNull() } ?: continue
                    for (s in page.songs.shuffled(rnd)) {
                        offer(s)
                        if (result.size >= TARGET) break
                    }
                    if (result.size >= TARGET) break
                }
                if (result.size >= TARGET) break
            }
        }

        // 4. 最终热歌榜 / 飙升榜兜底
        if (result.size < TARGET) {
            for (id in Catalog.hotToplists.shuffled(rnd)) {
                val ids = runCatchingNetwork { sources.netease.playlistMeta(id).second }.getOrNull() ?: continue
                val pick = ids.take(120).shuffled(rnd).take(TARGET * 2)
                val songs = runCatchingNetwork { sources.netease.songDetails(pick) }.getOrNull() ?: continue
                for (s in songs) {
                    offer(s)
                    if (result.size >= TARGET) break
                }
                if (result.size >= TARGET) break
            }
        }

        // 分层打乱：保证已登录平台歌曲始终排在推荐列表前列
        val finalList = if (loggedSources.isNotEmpty()) {
            val (topLogged, rest) = result.values.partition { it.source in loggedSources }
            topLogged.shuffled(rnd) + rest.shuffled(rnd)
        } else {
            result.values.toList().shuffled(rnd)
        }
        return DailyData(date, finalList, basedOn)
    }

    private fun sameArtist(s: Song, artist: String): Boolean =
        s.artist.split('/', '、', '&', ',', '，').any { it.trim().equals(artist, ignoreCase = true) }

    /** 风格推荐：优先融合已登录平台的同风格曲目，再与精选歌单混合取 40 首 */
    suspend fun buildStyle(style: StyleDef, date: String): List<Song> {
        val rnd = Random((date + style.id).hashCode())
        val loggedSources = accounts.value.loggedSources().filter { settings.value.isSourceEnabled(it) }
        val loggedSongs = ArrayList<Song>()
        val nonNeteaseLogged = loggedSources.filter { it != Source.NETEASE }.mapNotNull { sources.of(it) }
        for (src in nonNeteaseLogged) {
            val page = withTimeoutOrNull(8_000) { runCatchingNetwork { src.search(style.cat, 1, 20) }.getOrNull() } ?: continue
            loggedSongs += page.songs.shuffled(rnd).take(16)
            delay(150)
        }
        val neteaseEnabled = settings.value.isSourceEnabled(Source.NETEASE)
        val neteaseSongs = if (neteaseEnabled) runCatchingNetwork {
            val (lists, _) = sources.netease.topPlaylists(style.cat, 0, 6)
            val chosen = lists.shuffled(rnd).take(3)
            val ids = ArrayList<String>()
            for (pl in chosen) {
                val meta = runCatchingNetwork { sources.netease.playlistMeta(pl.id) }.getOrNull() ?: continue
                ids += meta.second.take(60).shuffled(rnd).take(20)
                delay(200)
            }
            sources.netease.songDetails(ids.distinct())
        }.getOrDefault(emptyList()) else {
            val fallback = sources.orderedSearchSources().firstOrNull { it.source != Source.NETEASE }
            if (fallback != null) {
                withTimeoutOrNull(7_000) { runCatchingNetwork { fallback.search(style.cat, 1, 25).songs }.getOrNull() }.orEmpty()
            } else emptyList()
        }

        val combined = (loggedSongs + neteaseSongs).distinctBy { it.title.lowercase() + "|" + it.firstArtist.lowercase() }
        return if (loggedSources.isNotEmpty()) {
            val (topLogged, rest) = combined.partition { it.source in loggedSources }
            (topLogged.shuffled(rnd) + rest.shuffled(rnd)).take(40)
        } else {
            combined.shuffled(rnd).take(40)
        }
    }

    companion object {
        const val TARGET = 30
    }
}
