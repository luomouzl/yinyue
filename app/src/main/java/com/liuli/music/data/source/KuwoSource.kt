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
import com.liuli.music.data.parseJson
import com.liuli.music.data.path
import com.liuli.music.data.runCatchingNetwork
import com.liuli.music.data.s
import kotlinx.serialization.json.JsonElement
import java.util.concurrent.ConcurrentHashMap

class KuwoSource(private val http: Http) : MusicSource {
    override val source = Source.KUWO

    private val coverCache = ConcurrentHashMap<String, String>()

    private fun albumCover(short: String?): String? {
        if (short.isNullOrBlank()) return null
        val path = short.replaceFirst(Regex("^\\d+/"), "")
        return "https://img4.kuwo.cn/star/albumcover/300/$path"
    }

    private fun parseSearchItem(j: JsonElement): Song? {
        val rid = j.s("MUSICRID") ?: return null
        val id = rid.removePrefix("MUSIC_")
        val title = Text.clean(j.s("SONGNAME") ?: j.s("NAME") ?: return null)
        val payInfo = j.s("PAY") ?: ""
        return Song(
            source = Source.KUWO,
            id = id,
            title = title,
            artist = Text.clean(j.s("ARTIST") ?: ""),
            album = Text.clean(j.s("ALBUM") ?: ""),
            durationMs = (j.l("DURATION") ?: 0) * 1000,
            coverUrl = albumCover(j.s("web_albumpic_short")),
            origin = OriginTag.guess(title),
            vip = payInfo.startsWith("16515324") || j.s("tpay") == "1",
        )
    }

    private fun parseListItem(j: JsonElement): Song? {
        val id = j.s("id") ?: j.s("rid") ?: j.s("musicrid")?.removePrefix("MUSIC_") ?: return null
        val title = Text.clean(j.s("name") ?: j.s("songName") ?: return null)
        val dur = j.l("duration") ?: 0
        return Song(
            source = Source.KUWO,
            id = id,
            title = title,
            artist = Text.clean(j.s("artist") ?: j.s("artistName") ?: ""),
            album = Text.clean(j.s("album") ?: j.s("albumName") ?: ""),
            durationMs = if (dur > 100_000) dur else dur * 1000,
            coverUrl = j.s("pic")?.takeIf { it.startsWith("http") } ?: albumCover(j.s("web_albumpic_short")),
            origin = OriginTag.guess(title),
        )
    }

    override suspend fun search(keyword: String, page: Int, pageSize: Int): SearchPage {
        val url = "http://search.kuwo.cn/r.s?client=kt&all=${Text.enc(keyword)}&pn=${page - 1}&rn=$pageSize" +
            "&uid=794762570&ver=kwplayer_ar_9.2.2.1&vipver=1&show_copyright_off=1&newver=1&ft=music&cluster=0" +
            "&strategy=2012&encoding=utf8&rformat=json&vermerge=1&mobi=1&issubtitle=1"
        val text = http.get(url)
        // 老接口偶尔返回单引号伪 JSON
        val j = runCatching { parseJson(text) }.getOrElse { parseJson(text.replace('\'', '"')) }
        val songs = j.a("abslist")?.mapNotNull { parseSearchItem(it) } ?: emptyList()
        val total = j.s("TOTAL")?.toIntOrNull() ?: songs.size
        return SearchPage(songs, total, page, page * pageSize < total && songs.isNotEmpty())
    }

    override suspend fun resolveUrl(song: Song, quality: Quality): ResolvedUrl? {
        val tries = buildList {
            if (quality.rank >= Quality.LOSSLESS.rank) add(Triple("2000kflac", "flac", Quality.LOSSLESS))
            if (quality.rank >= Quality.EXHIGH.rank) add(Triple("320kmp3", "mp3", Quality.EXHIGH))
            if (quality.rank >= Quality.HIGH.rank) add(Triple("192kmp3", "mp3", Quality.HIGH))
            add(Triple("128kmp3", "mp3", Quality.STANDARD))
        }
        for ((br, format, q) in tries) {
            val api = "http://antiserver.kuwo.cn/anti.s?type=convert_url3&rid=${song.id}&format=$format&response=url&br=$br"
            val url = runCatchingNetwork {
                val text = http.get(api).trim()
                if (text.startsWith("{")) parseJson(text).s("url") else text.takeIf { it.startsWith("http") }
            }.getOrNull()
            if (!url.isNullOrBlank()) {
                val ext = Text.extOf(url).ifEmpty { format }
                // q 就是这一档实际拿到的音质（2000kflac→无损 / 320kmp3→极高 / 128kmp3→标准）
                return ResolvedUrl(url, ext, q, Source.KUWO)
            }
        }
        val legacy = runCatchingNetwork {
            http.get("http://antiserver.kuwo.cn/anti.s?type=convert_url&rid=MUSIC_${song.id}&format=mp3&response=url").trim()
        }.getOrNull()
        if (legacy != null && legacy.startsWith("http")) {
            return ResolvedUrl(legacy, Text.extOf(legacy).ifEmpty { "mp3" }, Quality.STANDARD, Source.KUWO)
        }
        return null
    }

    private suspend fun songInfoAndLrc(id: String): JsonElement? = runCatchingNetwork {
        http.getJson("http://m.kuwo.cn/newh5/singles/songinfoandlrc?musicId=$id&httpsStatus=1")
    }.getOrNull()

    override suspend fun cover(song: Song): String? {
        song.coverUrl?.let { return it }
        coverCache[song.id]?.let { return it }
        val pic = songInfoAndLrc(song.id).path("data", "songinfo").s("pic") ?: return null
        coverCache[song.id] = pic
        return pic
    }

    override suspend fun lyric(song: Song): LyricText? {
        // 实测（2026-11）：老的 m.kuwo.cn 歌词接口已 301 失效，新接口 openapi 可用，老接口留作兜底
        val newApi = runCatchingNetwork {
            http.getJson("https://www.kuwo.cn/openapi/v1/www/lyric/getlyric?musicId=${song.id}", mapOf("Referer" to "https://www.kuwo.cn/"))
        }.getOrNull()
        val list = newApi.path("data").a("lrclist")?.takeIf { it.isNotEmpty() }
            ?: songInfoAndLrc(song.id).path("data").a("lrclist")
            ?: return null
        val sb = StringBuilder()
        for (line in list) {
            val t = line.s("time")?.toDoubleOrNull() ?: continue
            val ms = (t * 1000).toLong()
            sb.append("[%02d:%02d.%02d]".format(ms / 60000, ms / 1000 % 60, ms % 1000 / 10))
                .append(Text.clean(line.s("lineLyric") ?: "")).append('\n')
        }
        return if (sb.isEmpty()) null else LyricText(sb.toString())
    }

    override suspend fun playlist(id: String): ImportedPlaylist {
        val songs = ArrayList<Song>()
        var name = "酷我歌单"
        var cover: String? = null
        var pn = 0
        while (pn < 10) {
            val url = "http://nplserver.kuwo.cn/pl.svc?op=getlistinfo&pid=$id&pn=$pn&rn=100&encode=utf8&keyset=pl2012" +
                "&identity=kuwo&pcmp4=1&vipver=MUSIC_9.0.5.0_W1&newver=1"
            val j = http.getJson(url)
            if (pn == 0) {
                name = Text.clean(j.s("title") ?: name)
                cover = j.s("pic")
            }
            val list = j.a("musiclist")?.mapNotNull { parseListItem(it) } ?: emptyList()
            songs += list
            val total = j.i("total") ?: 0
            if (list.isEmpty() || songs.size >= total) break
            pn++
        }
        if (songs.isEmpty()) error("酷我歌单为空或无法访问")
        return ImportedPlaylist(name, cover, songs, Source.KUWO)
    }

    override fun owns(url: String) = Text.hostMatches(url, "kuwo.cn")

    override fun extractPlaylistId(url: String, html: String): String? =
        Text.firstRegex(url, "playlist_detail/(\\d+)", "playlist/(\\d+)", "[?&]pid=(\\d+)", "[?&]id=(\\d+)")
            ?: Text.firstRegex(html, "playlist_detail/(\\d+)", "\"pid\"\\s*:\\s*\"?(\\d+)")
}
