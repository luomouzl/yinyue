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
import com.liuli.music.data.parseJson
import com.liuli.music.data.path
import com.liuli.music.data.s
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import kotlin.random.Random

class QQSource(private val http: Http) : MusicSource {
    override val source = Source.QQ

    private val headers = mapOf("Referer" to "https://y.qq.com/", "Origin" to "https://y.qq.com")

    private fun cover(albumMid: String?, singerMid: String?): String? = when {
        !albumMid.isNullOrBlank() -> "https://y.gtimg.cn/music/photo_new/T002R300x300M000$albumMid.jpg"
        !singerMid.isNullOrBlank() -> "https://y.gtimg.cn/music/photo_new/T001R300x300M000$singerMid.jpg"
        else -> null
    }

    /** 兼容新旧两种歌曲结构 */
    private fun parseSong(j: JsonElement): Song? {
        val mid = j.s("mid") ?: j.s("songmid") ?: return null
        val title = Text.clean(j.s("title") ?: j.s("name") ?: j.s("songname") ?: return null)
        val singers = j.a("singer")
        val artist = singers?.mapNotNull { it.s("name") }?.joinToString("/") ?: ""
        val singerMid = singers?.firstOrNull()?.s("mid")
        val album = j.o("album")
        val albumMid = album.s("mid") ?: j.s("albummid")
        val albumName = album.s("name") ?: j.s("albumname") ?: ""
        val mediaMid = j.o("file").s("media_mid") ?: j.s("strMediaMid") ?: mid
        val pay = j.o("pay")
        val vip = (pay.i("pay_play") ?: pay.i("payplay") ?: 0) == 1
        return Song(
            source = Source.QQ,
            id = mid,
            title = title,
            artist = artist,
            album = albumName,
            durationMs = (j.l("interval") ?: 0) * 1000,
            coverUrl = cover(albumMid, singerMid),
            extra = mapOf("mediaMid" to mediaMid),
            origin = OriginTag.guess(title),
            vip = vip,
        )
    }

    override suspend fun search(keyword: String, page: Int, pageSize: Int): SearchPage {
        val uin = com.liuli.music.data.AccountRepo.qqUin(
            http.cookieProvider?.invoke("y.qq.com") ?: "") ?: "0"
        val body = buildJsonObject {
            putJsonObject("comm") {
                put("ct", "19")
                put("cv", "1859")
                put("uin", uin)
            }
            putJsonObject("req") {
                put("method", "DoSearchForQQMusicDesktop")
                put("module", "music.search.SearchCgiService")
                putJsonObject("param") {
                    put("grp", 1)
                    put("num_per_page", pageSize)
                    put("page_num", page)
                    put("query", keyword)
                    put("search_type", 0)
                }
            }
        }
        val j = parseJson(http.postJson("https://u.y.qq.com/cgi-bin/musicu.fcg", body.toString(), headers))
        val data = j.path("req", "data")
        val list = data.path("body", "song").a("list")
        if (list == null) return legacySearch(keyword, page, pageSize)
        val songs = list.mapNotNull { parseSong(it) }
        val total = data.path("meta").i("sum") ?: songs.size
        return SearchPage(songs, total, page, page * pageSize < total && songs.isNotEmpty())
    }

    private suspend fun legacySearch(keyword: String, page: Int, pageSize: Int): SearchPage {
        val url = "https://c.y.qq.com/soso/fcgi-bin/client_search_cp?p=$page&n=$pageSize&w=${Text.enc(keyword)}" +
            "&format=json&cr=1&new_json=1&aggr=1&t=0"
        val j = http.getJson(url, headers)
        val song = j.path("data", "song")
        val songs = song.a("list")?.mapNotNull { parseSong(it) } ?: emptyList()
        val total = song.i("totalnum") ?: songs.size
        return SearchPage(songs, total, page, page * pageSize < total && songs.isNotEmpty())
    }

    private data class FileType(val quality: Quality, val prefix: String, val ext: String)

    private val fileTypes = listOf(
        FileType(Quality.HIRES, "RS01", ".flac"),
        FileType(Quality.LOSSLESS, "F000", ".flac"),
        FileType(Quality.EXHIGH, "M800", ".mp3"),
        FileType(Quality.HIGH, "C600", ".m4a"),
        FileType(Quality.STANDARD, "M500", ".mp3"),
        FileType(Quality.STANDARD, "C400", ".m4a"),
    )

    override suspend fun resolveUrl(song: Song, quality: Quality): ResolvedUrl? {
        val mediaMid = song.extra["mediaMid"] ?: song.id
        // 同时请求多个音质 / 文件名写法，取不高于目标音质里最好的那个
        val candidates = if (quality.rank >= Quality.HIRES.rank) {
            // 默认最高音质：同时把全部档位塞进同一次 musicu.fcg，接口按顺序返回第一个可用档
            fileTypes
        } else {
            fileTypes.filter { it.quality.rank <= quality.rank }
        }
        val names = ArrayList<Pair<FileType, String>>()
        for (t in candidates) {
            names += t to "${t.prefix}${song.id}$mediaMid${t.ext}"
            if (mediaMid != song.id) names += t to "${t.prefix}$mediaMid${t.ext}"
        }
        val guid = Random.nextLong(1_000_000_000L, 9_999_999_999L).toString()
        val uin = com.liuli.music.data.AccountRepo.qqUin(
            http.cookieProvider?.invoke("y.qq.com") ?: "") ?: "0"
        val body = buildJsonObject {
            putJsonObject("req_0") {
                put("module", "vkey.GetVkeyServer")
                put("method", "CgiGetVkey")
                putJsonObject("param") {
                    put("guid", guid)
                    putJsonArray("songmid") { names.forEach { add(JsonPrimitive(song.id)) } }
                    putJsonArray("songtype") { names.forEach { add(JsonPrimitive(0)) } }
                    put("uin", uin)
                    put("loginflag", 1)
                    put("platform", "20")
                    putJsonArray("filename") { names.forEach { add(JsonPrimitive(it.second)) } }
                }
            }
            putJsonObject("comm") {
                put("uin", uin.toLongOrNull() ?: 0L)
                put("format", "json")
                put("ct", 24)
                put("cv", 0)
            }
        }
        val j = parseJson(http.postJson("https://u.y.qq.com/cgi-bin/musicu.fcg", body.toString(), headers))
        val data = j.path("req_0", "data")
        val sip = data.a("sip")?.firstOrNull()?.let { (it as? JsonPrimitive)?.content }
            ?: "https://isure.stream.qqmusic.qq.com/"
        val infos = data.a("midurlinfo") ?: return null
        val byName = infos.associate { (it.s("filename") ?: "") to (it.s("purl") ?: "") }
        for ((type, name) in names) {
            val purl = byName[name]
            if (!purl.isNullOrBlank()) {
                return ResolvedUrl(sip + purl, type.ext.trimStart('.'), type.quality, Source.QQ)
            }
        }
        // 有些接口版本不回传 filename，按顺序找第一个有地址的
        val any = infos.firstOrNull { !it.s("purl").isNullOrBlank() } ?: return null
        val purl = any.s("purl")!!
        val ext = Text.extOf(purl).ifEmpty { "m4a" }
        return ResolvedUrl(sip + purl, ext, if (ext == "flac") Quality.LOSSLESS else Quality.STANDARD, Source.QQ)
    }

    override suspend fun lyric(song: Song): LyricText? {
        val url = "https://c.y.qq.com/lyric/fcgi-bin/fcg_query_lyric_new.fcg?songmid=${song.id}&format=json&g_tk=5381"
        val j = http.getJson(url, mapOf("Referer" to "https://y.qq.com/portal/player.html"))
        val lrc = Text.b64decode(j.s("lyric")) ?: return null
        return LyricText(lrc, Text.b64decode(j.s("trans")))
    }

    override suspend fun playlist(id: String): ImportedPlaylist {
        val url = "https://c.y.qq.com/qzone/fcg-bin/fcg_ucc_getcdinfo_byids_cp.fcg?type=1&json=1&utf8=1&onlysong=0" +
            "&new_format=1&disstid=$id&loginUin=0&hostUin=0&format=json&inCharset=utf8&outCharset=utf-8" +
            "&notice=0&platform=yqq.json&needNewCode=0"
        val j = http.getJson(url, mapOf("Referer" to "https://y.qq.com/n/yqq/playlist"))
        val cd = j.a("cdlist")?.firstOrNull() ?: error("QQ 歌单不存在或无权访问")
        val songs = cd.a("songlist")?.mapNotNull { parseSong(it) } ?: emptyList()
        return ImportedPlaylist(Text.clean(cd.s("dissname") ?: "QQ音乐歌单"), cd.s("logo"), songs, Source.QQ)
    }

    override fun owns(url: String) = Text.hostMatches(url, "qq.com")

    override fun extractPlaylistId(url: String, html: String): String? =
        Text.firstRegex(url, "playlist/(\\d+)", "[?&]id=(\\d+)", "disstid=(\\d+)", "dissid=(\\d+)")
            ?: Text.firstRegex(html, "\"disstid\"\\s*:\\s*\"?(\\d+)", "\"tid\"\\s*:\\s*\"?(\\d+)", "dissid=(\\d+)")
}
