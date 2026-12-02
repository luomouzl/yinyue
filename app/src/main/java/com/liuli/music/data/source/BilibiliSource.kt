package com.liuli.music.data.source

import com.liuli.music.data.Http
import com.liuli.music.data.ImportedPlaylist
import com.liuli.music.data.LyricText
import com.liuli.music.data.OriginTag
import com.liuli.music.data.Quality
import com.liuli.music.data.ResolvedUrl
import com.liuli.music.data.SearchPage
import com.liuli.music.data.Song
import com.liuli.music.data.Source
import com.liuli.music.data.a
import com.liuli.music.data.i
import com.liuli.music.data.l
import com.liuli.music.data.o
import com.liuli.music.data.path
import com.liuli.music.data.runCatchingNetwork
import com.liuli.music.data.s
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.ConcurrentHashMap

/**
 * B站音乐源（移植自 guohuiyuan/go-music-dl & music-lib/bilibili）：
 * - 通过 /x/frontend/finger/spi 自动获取匿名 buvid3，避免 412 风控；若已配置 B 站 Cookie 则优先使用。
 * - 搜索页不逐条拉 view 接口，点击播放时再懒查 pagelist 拿 cid，响应极快。
 * - 返回的 DASH 音频流自带 Referer 请求头供 ExoPlayer 与下载器直连播放/保存。
 */
class BilibiliSource(private val http: Http) : MusicSource {
    override val source = Source.BILIBILI

    private val cidCache = ConcurrentHashMap<String, String>()
    private val spiMutex = Mutex()
    @Volatile
    private var cachedBuvid: String? = null

    private companion object {
        const val BILI_UA =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36"
        const val REFERER = "https://www.bilibili.com/"
    }

    private suspend fun cookieHeader(forceRefresh: Boolean = false): String {
        val user = http.cookieProvider?.invoke("api.bilibili.com")?.trim()?.trimEnd(';')
        if (!user.isNullOrBlank()) return user
        if (!forceRefresh) cachedBuvid?.let { return it }
        return spiMutex.withLock {
            if (!forceRefresh) cachedBuvid?.let { return@withLock it }
            val fetched = runCatchingNetwork {
                val j = http.getJson("https://api.bilibili.com/x/frontend/finger/spi", mapOf("User-Agent" to BILI_UA))
                val b3 = j.path("data").s("b_3").orEmpty().trim()
                val b4 = j.path("data").s("b_4").orEmpty().trim()
                // 注意：B站风控对 Cookie 末尾多余的分号敏感（会直接返回 HTTP 412），必须用 "; " 干净拼接
                listOfNotNull(
                    b3.takeIf { it.isNotBlank() }?.let { "buvid3=$it" },
                    b4.takeIf { it.isNotBlank() }?.let { "buvid4=$it" },
                ).joinToString("; ")
            }.getOrNull().orEmpty()
            val final = fetched.ifBlank { "buvid3=2E109C72-251F-3827-FA8E-921FA0D7EC5291319infoc" }
            cachedBuvid = final
            final
        }
    }

    private suspend fun apiHeaders(forceRefresh: Boolean = false): Map<String, String> = mapOf(
        "User-Agent" to BILI_UA,
        "Referer" to REFERER,
        "Cookie" to cookieHeader(forceRefresh),
    )

    private fun normalizeCover(raw: String?): String? {
        val c = raw?.trim().orEmpty()
        if (c.isEmpty()) return null
        return when {
            c.startsWith("//") -> "https:$c"
            c.startsWith("http://") -> "https://" + c.removePrefix("http://")
            else -> c
        }
    }

    private fun parseDurationMs(raw: String?): Long {
        if (raw.isNullOrBlank()) return 0L
        val parts = raw.trim().split(':').mapNotNull { it.toLongOrNull() }
        return when (parts.size) {
            2 -> (parts[0] * 60 + parts[1]) * 1000L
            3 -> (parts[0] * 3600 + parts[1] * 60 + parts[2]) * 1000L
            1 -> parts[0] * 1000L
            else -> 0L
        }
    }

    override suspend fun search(keyword: String, page: Int, pageSize: Int): SearchPage {
        val ps = pageSize.coerceIn(1, 25)
        val url = "https://api.bilibili.com/x/web-interface/search/type" +
            "?search_type=video&keyword=${Text.enc(keyword)}&page=$page&page_size=$ps"
        val j = http.getJson(url, apiHeaders())
        val list = j.path("data").a("result") ?: emptyList()
        val songs = list.mapNotNull { item ->
            val bvid = item.s("bvid") ?: return@mapNotNull null
            val title = Text.clean(item.s("title") ?: return@mapNotNull null)
            if (title.isBlank()) return@mapNotNull null
            val artist = Text.clean(item.s("author") ?: "B站UP主")
            Song(
                source = Source.BILIBILI,
                id = bvid,
                title = title,
                artist = artist,
                album = bvid,
                durationMs = parseDurationMs(item.s("duration")),
                coverUrl = normalizeCover(item.s("pic")),
                extra = mapOf("bvid" to bvid),
                origin = OriginTag.guess(title),
            )
        }
        val numResults = j.path("data").i("numResults") ?: songs.size
        val numPages = j.path("data").i("numPages") ?: page
        return SearchPage(songs, numResults, page, page < numPages && songs.isNotEmpty())
    }

    private suspend fun resolveCid(song: Song): Pair<String, String>? {
        val bvid = song.extra["bvid"]?.takeIf { it.isNotBlank() }
            ?: song.id.substringBefore('|').takeIf { it.startsWith("BV", ignoreCase = true) }
            ?: return null
        val extraCid = song.extra["cid"]?.takeIf { it.isNotBlank() }
            ?: song.id.substringAfter('|', "").takeIf { it.isNotBlank() && it != bvid }
            ?: cidCache[bvid]
        if (!extraCid.isNullOrBlank()) return bvid to extraCid

        val j = http.getJson("https://api.bilibili.com/x/player/pagelist?bvid=$bvid", apiHeaders())
        val first = j.a("data")?.firstOrNull() ?: return null
        val cid = first.s("cid") ?: first.l("cid")?.toString() ?: return null
        cidCache[bvid] = cid
        return bvid to cid
    }

    override suspend fun resolveUrl(song: Song, quality: Quality): ResolvedUrl? {
        val (bvid, cid) = resolveCid(song) ?: return null
        val api = "https://api.bilibili.com/x/player/playurl?fnval=4048&qn=127&bvid=$bvid&cid=$cid"
        val j = runCatchingNetwork { http.getJson(api, apiHeaders()) }
            .getOrElse { http.getJson(api, apiHeaders(forceRefresh = true)) }
        if ((j.i("code") ?: -1) != 0) return null
        val data = j.o("data") ?: return null
        val playHeaders = mapOf(
            "Referer" to REFERER,
            "Origin" to "https://www.bilibili.com",
            "User-Agent" to BILI_UA,
        )

        fun pickStreamUrl(a: kotlinx.serialization.json.JsonElement): String? {
            val urls = buildList {
                a.s("baseUrl")?.let(::add)
                a.s("base_url")?.let(::add)
                (a.a("backupUrl") ?: a.a("backup_url"))?.forEach { elem ->
                    (elem as? kotlinx.serialization.json.JsonPrimitive)?.content
                        ?.takeIf { it.startsWith("http") }
                        ?.let(::add)
                }
            }.distinct()
            if (urls.isEmpty()) return null
            // 实测（2026-12）：akamaized 海外节点对开放区间 Range（bytes=N-，ExoPlayer 和下载用的就是这种）返回 403；
            // bilivideo.com 的 upos 节点（含 cosov）支持开放区间，我们每次都带 Range，所以不会遇到它对无 Range 请求返回的 567。
            // 优先 bilivideo upos 节点，其次其它非 mcdn/PCDN 节点，akamaized 放最后兜底。
            fun rank(u: String): Int {
                val host = u.substringAfter("://").substringBefore('/').substringBefore(':')
                return when {
                    "mcdn.bilivideo" in host || host.endsWith(".szbdyd.com") -> 3
                    "akamaized" in host -> 2
                    host.startsWith("upos-") && host.endsWith(".bilivideo.com") -> 0
                    else -> 1
                }
            }
            return urls.minByOrNull(::rank)
        }

        data class Cand(val url: String, val ext: String, val q: Quality, val id: Int)
        val cands = ArrayList<Cand>()

        // Hi-Res FLAC 音轨（大会员可见）
        data.path("dash", "flac", "audio")?.let { a ->
            val u = pickStreamUrl(a)
            if (!u.isNullOrBlank()) cands += Cand(u, "flac", Quality.HIRES, a.i("id") ?: 30251)
        }
        // 杜比全景声
        data.path("dash", "dolby").a("audio")?.forEach { a ->
            val u = pickStreamUrl(a)
            if (!u.isNullOrBlank()) cands += Cand(u, "m4a", Quality.LOSSLESS, a.i("id") ?: 30250)
        }
        // 标准 DASH 音频流（30280=192k / 30232=132k / 30216=64k）
        data.path("dash").a("audio")?.forEach { a ->
            val u = pickStreamUrl(a)
            val id = a.i("id") ?: 30232
            if (!u.isNullOrBlank()) {
                val q = when (id) {
                    30251 -> Quality.HIRES
                    30250 -> Quality.LOSSLESS
                    30280 -> Quality.EXHIGH
                    30232 -> Quality.HIGH
                    else -> Quality.STANDARD
                }
                cands += Cand(u, "m4a", q, id)
            }
        }

        if (cands.isNotEmpty()) {
            val best = cands.filter { it.q.rank <= quality.rank }.maxByOrNull { it.q.rank * 100000 + it.id }
                ?: cands.minByOrNull { it.q.rank }!!
            return ResolvedUrl(best.url, best.ext, best.q, Source.BILIBILI, headers = playHeaders)
        }

        // 回退 durl
        val durl = data.a("durl")?.firstOrNull()?.s("url")
        if (!durl.isNullOrBlank()) {
            return ResolvedUrl(durl, Text.extOf(durl).ifEmpty { "mp4" }, Quality.STANDARD, Source.BILIBILI, headers = playHeaders)
        }
        return null
    }

    override suspend fun lyric(song: Song): LyricText? = null

    override suspend fun playlist(id: String): ImportedPlaylist {
        val bvid = id.trim()
        val j = http.getJson("https://api.bilibili.com/x/web-interface/view?bvid=$bvid", apiHeaders())
        val data = j.o("data") ?: error("未找到 B 站视频信息")
        val rootTitle = Text.clean(data.s("title") ?: bvid)
        val owner = Text.clean(data.o("owner").s("name") ?: "B站UP主")
        val cover = normalizeCover(data.s("pic"))
        val pages = data.a("pages") ?: emptyList()
        val songs = pages.mapNotNull { p ->
            val cid = p.s("cid") ?: p.l("cid")?.toString() ?: return@mapNotNull null
            val part = Text.clean(p.s("part") ?: "")
            val title = when {
                pages.size <= 1 || part.isBlank() || part == rootTitle -> rootTitle
                else -> "$rootTitle - $part"
            }
            Song(
                source = Source.BILIBILI,
                id = "$bvid|$cid",
                title = title,
                artist = owner,
                album = bvid,
                durationMs = (p.l("duration") ?: 0L) * 1000L,
                coverUrl = cover,
                extra = mapOf("bvid" to bvid, "cid" to cid),
                origin = OriginTag.guess(title),
            )
        }
        return ImportedPlaylist(rootTitle, cover, songs, Source.BILIBILI)
    }

    override fun owns(url: String): Boolean = Text.hostMatches(url, "bilibili.com", "b23.tv")

    override fun extractPlaylistId(url: String, html: String): String? =
        Text.firstRegex(url, "(BV[0-9A-Za-z]{8,14})") ?: Text.firstRegex(html, "\"bvid\"\\s*:\\s*\"(BV[0-9A-Za-z]{8,14})\"")
}
