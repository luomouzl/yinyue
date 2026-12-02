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
import com.liuli.music.data.runCatchingNetwork
import com.liuli.music.data.s
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive

class KugouSource(private val http: Http) : MusicSource {
    override val source = Source.KUGOU

    private val coverCache = java.util.concurrent.ConcurrentHashMap<String, String>()

    private fun parseSong(j: JsonElement): Song? {
        val hash = (j.s("hash") ?: j.s("FileHash") ?: return null).uppercase()
        var title = Text.clean(j.s("songname") ?: j.s("SongName") ?: "")
        var artist = Text.clean(j.s("singername") ?: j.s("SingerName") ?: "")
        val filename = Text.clean(j.s("filename") ?: j.s("FileName") ?: "")
        if ((title.isEmpty() || artist.isEmpty()) && " - " in filename) {
            if (artist.isEmpty()) artist = filename.substringBefore(" - ").trim()
            if (title.isEmpty()) title = filename.substringAfter(" - ").trim()
        }
        if (title.isEmpty()) title = filename.ifEmpty { return null }
        val durSec = j.l("duration") ?: j.l("Duration") ?: 0
        val dur = if (durSec > 100_000) durSec else durSec * 1000
        val cover = j.o("trans_param").s("union_cover")?.replace("{size}", "400")
            ?: j.s("album_img")?.replace("{size}", "400")
            ?: j.s("Image")?.replace("{size}", "400")
        val extra = buildMap {
            (j.s("320hash") ?: j.s("HQFileHash"))?.takeIf { it.isNotBlank() }?.let { put("hash320", it.uppercase()) }
            (j.s("sqhash") ?: j.s("SQFileHash"))?.takeIf { it.isNotBlank() }?.let { put("hashsq", it.uppercase()) }
            (j.s("album_id") ?: j.s("AlbumID"))?.let { put("albumId", it) }
        }
        val privilege = j.i("privilege") ?: 0
        return Song(
            source = Source.KUGOU,
            id = hash,
            title = title,
            artist = artist,
            album = Text.clean(j.s("album_name") ?: j.s("AlbumName") ?: ""),
            durationMs = dur,
            coverUrl = cover,
            extra = extra,
            origin = OriginTag.guess(title),
            vip = privilege == 10,
        )
    }

    override suspend fun search(keyword: String, page: Int, pageSize: Int): SearchPage {
        val url = "http://mobilecdn.kugou.com/api/v3/search/song?format=json&keyword=${Text.enc(keyword)}" +
            "&page=$page&pagesize=$pageSize&showtype=1"
        val j = http.getJson(url)
        val data = j.o("data")
        val songs = data.a("info")?.mapNotNull { parseSong(it) } ?: emptyList()
        val total = data.i("total") ?: songs.size
        return SearchPage(songs, total, page, page * pageSize < total && songs.isNotEmpty())
    }

    private suspend fun trackerUrl(hash: String, albumId: String?): Pair<String, String>? {
        val key = Text.md5(hash.lowercase() + "kgcloudv2")
        val url = "http://trackercdn.kugou.com/i/v2/?cmd=25&pid=2&behavior=play&hash=${hash.lowercase()}&key=$key" +
            (albumId?.let { "&album_id=$it" } ?: "")
        val j = runCatchingNetwork { http.getJson(url) }.getOrNull() ?: return null
        val u = j.a("url")?.firstOrNull()?.let { (it as? JsonPrimitive)?.content }?.takeIf { it.isNotBlank() }
            ?: return null
        return u to (j.s("extName") ?: Text.extOf(u).ifEmpty { "mp3" })
    }

    private suspend fun songInfo(hash: String): JsonElement? =
        runCatchingNetwork { http.getJson("https://m.kugou.com/app/i/getSongInfo.php?cmd=playInfo&hash=$hash") }.getOrNull()

    override suspend fun resolveUrl(song: Song, quality: Quality): ResolvedUrl? {
        // 实测（2026-11）：getSongInfo 对免费歌曲能直接给地址，trackercdn 目前一律返回 status=0，放在后面兜底
        songInfo(song.id)?.let { info ->
            val url = info.s("url")
            if (!url.isNullOrBlank()) {
                val ext = info.s("extName")?.lowercase() ?: Text.extOf(url).ifEmpty { "mp3" }
                return ResolvedUrl(url, ext, Quality.fromBitrate((info.l("bitRate") ?: 128) * 1000, ext), Source.KUGOU)
            }
        }
        val order = buildList {
            if (quality.rank >= Quality.HIRES.rank || quality.rank >= Quality.LOSSLESS.rank) song.extra["hashsq"]?.let { add(it to Quality.LOSSLESS) }
            if (quality.rank >= Quality.EXHIGH.rank) song.extra["hash320"]?.let { add(it to Quality.EXHIGH) }
            add(song.id to Quality.STANDARD)
        }
        for ((hash, q) in order) {
            trackerUrl(hash, song.extra["albumId"])?.let { (url, ext) ->
                return ResolvedUrl(url, ext.lowercase(), if (ext.equals("flac", true)) Quality.LOSSLESS else q, Source.KUGOU)
            }
        }
        return null
    }

    override suspend fun cover(song: Song): String? {
        song.coverUrl?.let { return it }
        coverCache[song.id]?.let { return it }
        val img = songInfo(song.id).s("imgUrl")?.replace("{size}", "400") ?: return null
        coverCache[song.id] = img
        return img
    }

    override suspend fun lyric(song: Song): LyricText? {
        val search = http.getJson(
            "http://krcs.kugou.com/search?ver=1&man=yes&client=mobi&keyword=${Text.enc(song.title)}" +
                "&duration=${song.durationMs}&hash=${song.id}",
        )
        val cand = search.a("candidates")?.firstOrNull() ?: return null
        val id = cand.s("id") ?: return null
        val key = cand.s("accesskey") ?: return null
        val j = http.getJson("http://lyrics.kugou.com/download?ver=1&client=pc&id=$id&accesskey=$key&fmt=lrc&charset=utf8")
        return Text.b64decode(j.s("content"))?.let { LyricText(it) }
    }

    override suspend fun playlist(id: String): ImportedPlaylist {
        if (id.startsWith("collection_") || id.startsWith("gcid_") || !id.all { it.isDigit() }) {
            return collectionPlaylist(id)
        }
        val info = runCatchingNetwork { http.getJson("http://mobilecdn.kugou.com/api/v3/special/info?specialid=$id") }.getOrNull()
        val name = info.path("data").s("specialname") ?: "酷狗歌单"
        val cover = info.path("data").s("imgurl")?.replace("{size}", "400")
        val songs = ArrayList<Song>()
        var page = 1
        while (page <= 10) {
            val j = http.getJson(
                "http://mobilecdn.kugou.com/api/v3/special/song?specialid=$id&page=$page&pagesize=300&plat=0&version=8000&area_code=1",
            )
            val list = j.path("data").a("info")?.mapNotNull { parseSong(it) } ?: emptyList()
            songs += list
            val total = j.path("data").i("total") ?: 0
            if (list.isEmpty() || songs.size >= total) break
            page++
        }
        if (songs.isEmpty()) error("酷狗歌单为空或无法访问")
        return ImportedPlaylist(name, cover, songs, Source.KUGOU)
    }

    /** 新版酷狗分享链接（global_collection_id），接口要签名，这里直接从分享页内嵌数据里扫歌曲 */
    private suspend fun collectionPlaylist(id: String): ImportedPlaylist {
        val pages = listOf(
            "https://m.kugou.com/songlist/$id/",
            "https://www.kugou.com/songlist/$id/",
        )
        for (p in pages) {
            val html = runCatchingNetwork { http.resolvePage(p).second }.getOrNull() ?: continue
            val songs = scanSongs(html)
            if (songs.isNotEmpty()) {
                val name = Text.firstRegex(html, "<title>(.*?)</title>")?.let { Text.clean(it).substringBefore("_") } ?: "酷狗歌单"
                return ImportedPlaylist(name, null, songs, Source.KUGOU)
            }
        }
        error("这个酷狗分享链接暂时解析不了，可以在酷狗里复制“歌单链接”再试")
    }

    /** 扫描页面中所有带 32 位 hash 的 JSON 小对象 */
    fun scanSongs(html: String): List<Song> {
        val objRegex = Regex("\\{[^{}]*\"(?:hash|FileHash)\"\\s*:\\s*\"[0-9A-Fa-f]{32}\"[^{}]*\\}")
        return objRegex.findAll(html).mapNotNull { m ->
            runCatching { parseSong(parseJson(m.value)) }.getOrNull()
        }.distinctBy { it.id }.toList()
    }

    override fun owns(url: String) = Text.hostMatches(url, "kugou.com")

    override fun extractPlaylistId(url: String, html: String): String? =
        Text.firstRegex(url, "special/single/(\\d+)", "specialid=(\\d+)", "global_collection_id=([\\w_]+)", "(collection_\\d+_\\d+_\\d+_\\d+)")
            ?: Text.firstRegex(html, "\"specialid\"\\s*:\\s*\"?(\\d+)", "(collection_\\d+_\\d+_\\d+_\\d+)", "global_collection_id\"?\\s*[:=]\\s*\"?([\\w_]+)")
}
