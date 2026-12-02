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
import com.liuli.music.data.runCatchingNetwork
import com.liuli.music.data.s
import java.util.concurrent.ConcurrentHashMap

/**
 * 5sing 原创音乐源（移植自 guohuiyuan/go-music-dl & music-lib/fivesing）：
 * - 古风、原创、翻唱曲库极全，公开免登录直链播放（支持 SQ / HQ / LQ 多档位 MP3）。
 */
class FivesingSource(private val http: Http) : MusicSource {
    override val source = Source.FIVESING

    private data class Meta(val cover: String?, val lyric: String?)
    private val metaCache = ConcurrentHashMap<String, Meta>()

    private fun songParts(song: Song): Pair<String, String>? {
        val sid = song.extra["songid"]?.takeIf { it.isNotBlank() }
            ?: song.id.substringBefore('|').takeIf { it.isNotBlank() }
            ?: return null
        val stype = song.extra["songtype"]?.takeIf { it.isNotBlank() }
            ?: song.id.substringAfter('|', "yc").ifBlank { "yc" }
        return sid to stype
    }

    override suspend fun search(keyword: String, page: Int, pageSize: Int): SearchPage {
        val url = "http://search.5sing.kugou.com/home/json?keyword=${Text.enc(keyword)}&sort=1&page=$page&filter=0&type=0"
        val j = http.getJson(url)
        val list = j.a("list") ?: emptyList()
        val songs = list.take(pageSize).mapNotNull { item ->
            val sid = item.s("songId") ?: item.l("songId")?.toString() ?: return@mapNotNull null
            val stype = item.s("typeEname") ?: "yc"
            val title = Text.clean(item.s("songName") ?: return@mapNotNull null)
            if (title.isBlank()) return@mapNotNull null
            val artist = Text.clean(item.s("singer") ?: "")
            val size = item.l("songSize") ?: 0L
            val durMs = if (size > 0) ((size * 8L) / 320_000L) * 1000L else 0L
            val origin = when (stype.lowercase()) {
                "yc" -> OriginTag.ORIGINAL
                "fc" -> OriginTag.COVER
                "bz" -> OriginTag.INSTRUMENTAL
                else -> OriginTag.guess(title)
            }
            Song(
                source = Source.FIVESING,
                id = "$sid|$stype",
                title = title,
                artist = artist,
                album = when (stype.lowercase()) {
                    "yc" -> "5sing原创"
                    "fc" -> "5sing翻唱"
                    else -> "5sing音乐"
                },
                durationMs = durMs,
                extra = mapOf("songid" to sid, "songtype" to stype),
                origin = origin,
            )
        }
        val total = j.o("pageInfo")?.i("totalCount") ?: songs.size
        val hasMore = list.size >= 10
        return SearchPage(songs, total, page, hasMore)
    }

    override suspend fun resolveUrl(song: Song, quality: Quality): ResolvedUrl? {
        val (sid, stype) = songParts(song) ?: return null
        val j = http.getJson("http://mobileapi.5sing.kugou.com/song/getSongUrl?songid=$sid&songtype=$stype")
        if ((j.i("code") ?: 0) != 1000) return null
        val data = j.o("data") ?: return null

        val sq = data.s("squrl") ?: data.s("squrl_backup")
        val hq = data.s("hqurl") ?: data.s("hqurl_backup")
        val lq = data.s("lqurl") ?: data.s("lqurl_backup")

        val picked: Pair<String, Quality>? = when {
            quality.rank >= Quality.LOSSLESS.rank && !sq.isNullOrBlank() -> sq to Quality.EXHIGH
            quality.rank >= Quality.HIGH.rank && !hq.isNullOrBlank() -> hq to Quality.EXHIGH
            !hq.isNullOrBlank() -> hq to Quality.HIGH
            !sq.isNullOrBlank() -> sq to Quality.EXHIGH
            !lq.isNullOrBlank() -> lq to Quality.STANDARD
            else -> null
        }
        val (rawUrl, q) = picked ?: return null
        val cleanUrl = rawUrl.trim()
        val ext = Text.extOf(cleanUrl).ifEmpty { "mp3" }
        val finalQ = if (ext.equals("flac", true) || ext.equals("wav", true)) Quality.LOSSLESS else q
        return ResolvedUrl(cleanUrl, ext, finalQ, Source.FIVESING)
    }

    private suspend fun fetchMeta(song: Song): Meta? {
        metaCache[song.id]?.let { return it }
        val (sid, stype) = songParts(song) ?: return null
        val j = runCatchingNetwork {
            http.getJson("http://mobileapi.5sing.kugou.com/song/newget?songid=$sid&songtype=$stype")
        }.getOrNull() ?: return null
        val data = j.o("data") ?: return null
        val cover = data.o("user")?.s("I")?.takeIf { it.startsWith("http") }
        val lrc = data.s("dynamicWords") ?: data.s("SW")
        return Meta(cover, lrc).also { metaCache[song.id] = it }
    }

    override suspend fun cover(song: Song): String? = song.coverUrl ?: fetchMeta(song)?.cover

    override suspend fun lyric(song: Song): LyricText? {
        val raw = fetchMeta(song)?.lyric?.takeIf { it.isNotBlank() } ?: return null
        return LyricText(raw)
    }

    override suspend fun playlist(id: String): ImportedPlaylist {
        val infoJson = http.getJson("http://mobileapi.5sing.kugou.com/song/getsonglist?id=$id&songfields=ID,user")
        val data = infoJson.o("data") ?: error("未找到 5sing 歌单")
        val title = Text.clean(data.s("T") ?: "5sing 歌单")
        val cover = data.s("P")?.takeIf { it.startsWith("http") }
        val uid = data.o("user")?.s("ID") ?: data.o("user")?.l("ID")?.toString() ?: error("歌单作者信息缺失")
        val html = http.get("http://5sing.kugou.com/$uid/dj/$id.html")
        val blockRe = Regex("<li class=\"p_rel\">([\\s\\S]*?)</li>")
        val songRe = Regex("href=\"https?://5sing\\.kugou\\.com/(yc|fc|bz)/(\\d+)\\.html\"[^>]*>([^<]+)</a>")
        val artistRe = Regex("class=\"s_soner[^\"]*\"[^>]*>([^<]+)</a>")
        val seen = HashSet<String>()
        val songs = ArrayList<Song>()
        for (m in blockRe.findAll(html)) {
            val block = m.groupValues[1]
            val sm = songRe.find(block) ?: continue
            val kind = sm.groupValues[1]
            val sid = sm.groupValues[2]
            if (!seen.add("$sid|$kind")) continue
            val name = Text.clean(sm.groupValues[3])
            val artist = Text.clean(artistRe.find(block)?.groupValues?.getOrNull(1) ?: "")
            songs += Song(
                source = Source.FIVESING,
                id = "$sid|$kind",
                title = name,
                artist = artist,
                extra = mapOf("songid" to sid, "songtype" to kind),
                origin = if (kind == "yc") OriginTag.ORIGINAL else if (kind == "fc") OriginTag.COVER else OriginTag.UNKNOWN,
            )
        }
        return ImportedPlaylist(title, cover, songs, Source.FIVESING)
    }

    override fun owns(url: String): Boolean = Text.hostMatches(url, "5sing.kugou.com")

    override fun extractPlaylistId(url: String, html: String): String? =
        Text.firstRegex(url, "/dj/(\\d+)\\.html", "[?&]id=(\\d+)")
}
