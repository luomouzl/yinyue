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
import com.liuli.music.data.o
import com.liuli.music.data.path
import com.liuli.music.data.runCatchingNetwork
import com.liuli.music.data.s
import kotlinx.serialization.json.JsonElement

/**
 * 咪咕音乐源（移植自 guohuiyuan/go-music-dl & music-lib/migu）：
 * - 华语流行与周杰伦等曲库丰富；部分地区网络可能限速，由 SourceManager 独立超时保护不影响主搜索。
 */
class MiguSource(private val http: Http) : MusicSource {
    override val source = Source.MIGU

    private companion object {
        const val MOBILE_UA =
            "Mozilla/5.0 (iPhone; CPU iPhone OS 15_0 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/15.0 Mobile/15E148 Safari/604.1"
        const val ANDROID_UA = "Android_migu/7.41.13 okhttp/3.12.13"
        const val CHANNEL = "0146832"
        const val VERSION = "7.41.13"
    }

    private fun normalizeImage(raw: String?): String? {
        val s = raw?.trim().orEmpty()
        if (s.isEmpty()) return null
        return when {
            s.startsWith("https://") -> s
            s.startsWith("http://") -> s
            s.startsWith("//") -> "https:$s"
            s.startsWith("/") -> "https://d.musicapp.migu.cn$s"
            else -> s
        }
    }

    private fun normalizeDownloadUrl(raw: String?): String? {
        val u = raw?.trim().orEmpty()
        if (u.isEmpty()) return null
        return when {
            u.startsWith("//") -> "https:$u"
            u.startsWith("ftp://218.200.160.122:21/") ->
                "https://freetyst.nf.migu.cn/" + u.removePrefix("ftp://218.200.160.122:21/")
            else -> u
        }
    }

    private fun parseItem(item: JsonElement): Song? {
        val cid = item.s("contentId") ?: return null
        val name = Text.clean(item.s("name") ?: item.s("songName") ?: return null)
        if (name.isBlank()) return null
        val artists = (item.a("singers") ?: item.a("artists"))
            ?.mapNotNull { it.s("name")?.trim() }
            ?.filter { it.isNotEmpty() }
            ?.distinct()
            ?.joinToString("/")
            .orEmpty()
        val album = item.a("albums")?.firstOrNull()?.s("name") ?: item.s("album") ?: ""
        val crid = item.s("copyrightId").orEmpty()
        val songId = item.s("id").orEmpty()
        val rtype = item.s("resourceType") ?: "2"
        val cover = normalizeImage(
            item.a("imgItems")?.firstOrNull { it.s("imgSizeType") == "02" }?.s("img")
                ?: item.a("imgItems")?.firstOrNull()?.s("img")
                ?: item.a("albumImgs")?.firstOrNull()?.s("img")
                ?: item.s("img1")
        )
        val extra = buildMap {
            put("content_id", cid)
            put("resource_type", rtype)
            if (crid.isNotBlank()) put("copyright_id", crid)
            if (songId.isNotBlank()) put("song_id", songId)
        }
        return Song(
            source = Source.MIGU,
            id = cid,
            title = name,
            artist = artists,
            album = Text.clean(album),
            coverUrl = cover,
            extra = extra,
            origin = OriginTag.guess(name),
            vip = item.s("chargeAuditions") == "1",
        )
    }

    override suspend fun search(keyword: String, page: Int, pageSize: Int): SearchPage {
        val sw = """{"song":1,"album":0,"singer":0,"tagSong":0,"mvSong":0,"songlist":0,"bestShow":1}"""
        val url = "http://pd.musicapp.migu.cn/MIGUM2.0/v1.0/content/search_all.do" +
            "?ua=Android_migu&version=5.0.1&text=${Text.enc(keyword)}&pageNo=$page&pageSize=${pageSize.coerceIn(1, 20)}&searchSwitch=${Text.enc(sw)}"
        val j = http.getJson(url, mapOf("User-Agent" to MOBILE_UA, "Referer" to "http://music.migu.cn/"))
        val data = j.o("songResultData")
        val list = data.a("result") ?: emptyList()
        val songs = list.mapNotNull { parseItem(it) }
        val total = data.s("totalCount")?.toIntOrNull() ?: songs.size
        return SearchPage(songs, total, page, page * pageSize < total && songs.isNotEmpty())
    }

    override suspend fun resolveUrl(song: Song, quality: Quality): ResolvedUrl? {
        val cid = song.extra["content_id"]?.takeIf { it.isNotBlank() } ?: song.id.substringBefore('|')
        val rtype = song.extra["resource_type"]?.takeIf { it.isNotBlank() } ?: "2"
        val crid = song.extra["copyright_id"].orEmpty()
        val sid = song.extra["song_id"].orEmpty()

        val tones = buildList {
            if (quality.rank >= Quality.LOSSLESS.rank) add("SQ" to Quality.LOSSLESS)
            if (quality.rank >= Quality.EXHIGH.rank) add("HQ" to Quality.EXHIGH)
            add("PQ" to Quality.STANDARD)
            add("LQ" to Quality.STANDARD)
        }
        val hdrs = mapOf(
            "User-Agent" to ANDROID_UA,
            "channel" to CHANNEL,
            "version" to VERSION,
            "Referer" to "https://music.migu.cn/",
        )
        val playHdrs = mapOf("User-Agent" to ANDROID_UA, "Referer" to "https://music.migu.cn/")

        for ((tone, q) in tones) {
            val qs = buildString {
                append("netType=01&resourceType=").append(Text.enc(rtype))
                append("&contentId=").append(Text.enc(cid))
                append("&toneFlag=").append(tone)
                if (crid.isNotBlank()) append("&copyrightId=").append(Text.enc(crid))
                if (sid.isNotBlank()) append("&songId=").append(Text.enc(sid))
            }
            val j = runCatchingNetwork {
                http.getJson("https://c.musicapp.migu.cn/MIGUM2.0/v2.1/content/listen-url?$qs", hdrs)
            }.getOrNull() ?: continue
            val rawUrl = normalizeDownloadUrl(j.path("data").s("url")) ?: continue
            if ("wav_3d/" in rawUrl && "wav_3d_60s/" !in rawUrl) continue
            val fmt = j.path("data").s("formatType")?.uppercase().orEmpty()
            val ext = Text.extOf(rawUrl).ifEmpty { if (fmt == "SQ" || fmt == "ZQ" || fmt == "ZQ24") "flac" else "mp3" }
            val actualQ = when (fmt) {
                "ZQ24", "ZQ" -> Quality.HIRES
                "SQ" -> Quality.LOSSLESS
                "HQ" -> Quality.EXHIGH
                "PQ", "LQ" -> Quality.STANDARD
                else -> q
            }
            return ResolvedUrl(rawUrl, ext, actualQ, Source.MIGU, headers = playHdrs)
        }
        return null
    }

    override suspend fun lyric(song: Song): LyricText? {
        val cid = song.extra["content_id"]?.takeIf { it.isNotBlank() } ?: song.id.substringBefore('|')
        val j = http.getJson(
            "http://c.musicapp.migu.cn/MIGUM2.0/v1.0/content/resourceinfo.do?resourceId=${Text.enc(cid)}&resourceType=2",
            mapOf("User-Agent" to MOBILE_UA, "Referer" to "http://music.migu.cn/"),
        )
        val res = j.a("resource")?.firstOrNull() ?: return null
        val lrcUrl = (res.s("lrcUrl") ?: res.s("lyricUrl"))?.replace("http://", "https://") ?: return null
        val lrc = runCatchingNetwork { http.get(lrcUrl, mapOf("Referer" to "https://y.migu.cn/")) }.getOrNull()
        return lrc?.takeIf { it.isNotBlank() }?.let { LyricText(it) }
    }

    override suspend fun playlist(id: String): ImportedPlaylist {
        val pid = id.trim()
        val j = http.getJson(
            "https://app.c.nf.migu.cn/MIGUM2.0/v1.0/content/resourceinfo.do?needSimple=00&resourceType=2021&resourceId=${Text.enc(pid)}",
            mapOf("User-Agent" to MOBILE_UA, "Referer" to "http://music.migu.cn/"),
        )
        val info = j.a("resource")?.firstOrNull()
        val title = Text.clean(info?.s("title") ?: "咪咕歌单")
        val cover = normalizeImage(info?.s("originalImgUrl") ?: info?.o("imgItem")?.s("img"))
        val sj = http.getJson(
            "https://app.c.nf.migu.cn/MIGUM2.0/v1.0/user/queryMusicListSongs.do?musicListId=${Text.enc(pid)}&pageNo=1&pageSize=100",
            mapOf("User-Agent" to MOBILE_UA, "Referer" to "http://music.migu.cn/"),
        )
        val songs = (sj.a("list") ?: emptyList()).mapNotNull { parseItem(it) }
        return ImportedPlaylist(title, cover, songs, Source.MIGU)
    }

    override fun owns(url: String): Boolean = Text.hostMatches(url, "migu.cn")

    override fun extractPlaylistId(url: String, html: String): String? =
        Text.firstRegex(url, "playlistId=(\\d+)", "playlist/(\\d+)", "[?&]id=(\\d+)")
}
