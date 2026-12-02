package com.liuli.music.data.source

import android.util.Base64
import com.liuli.music.data.Banner
import com.liuli.music.data.Http
import com.liuli.music.data.ImportedPlaylist
import com.liuli.music.data.LyricText
import com.liuli.music.data.OriginTag
import com.liuli.music.data.PlaylistInfo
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
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.math.BigInteger
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec
import kotlin.random.Random

/** 网易云 weapi 加密（与网页版一致：两次 AES-CBC + RSA 无填充） */
internal object Weapi {
    private const val PRESET_KEY = "0CoJUm6Qyw8W8jud"
    private const val IV = "0102030405060708"
    private const val PUB = "010001"
    private const val MODULUS =
        "00e0b509f6259df8642dbc35662901477df22677ec152b5ff68ace615bb7b725152b3ab17a876aea8a5aa76d2e417629" +
            "ec4ee341f56135fccf695280104e0312ecbda92557c93870114af6c9d05c4f7f0c3685b7a46bee255932575cce10b4" +
            "24d813cfe4875d3e82047b97ddef52741d546b8e289dc6935b3ece0462db0a22b8e7"
    private const val CHARS = "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789"

    private fun aes(text: String, key: String): String {
        val cipher = Cipher.getInstance("AES/CBC/PKCS5Padding")
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key.toByteArray(), "AES"), IvParameterSpec(IV.toByteArray()))
        return Base64.encodeToString(cipher.doFinal(text.toByteArray()), Base64.NO_WRAP)
    }

    private fun rsa(text: String): String {
        val hex = text.toByteArray().joinToString("") { "%02x".format(it) }
        val r = BigInteger(hex, 16).modPow(BigInteger(PUB, 16), BigInteger(MODULUS, 16))
        return r.toString(16).padStart(256, '0')
    }

    fun encrypt(json: String): Map<String, String> {
        val secKey = (1..16).map { CHARS[Random.nextInt(CHARS.length)] }.joinToString("")
        val params = aes(aes(json, PRESET_KEY), secKey)
        return mapOf("params" to params, "encSecKey" to rsa(secKey.reversed()))
    }
}

class NeteaseSource(private val http: Http) : MusicSource {
    override val source = Source.NETEASE

    private val headers = mapOf(
        "Referer" to "https://music.163.com/",
        "Origin" to "https://music.163.com",
    )

    private suspend fun weapi(path: String, build: JsonObjectBuilder.() -> Unit): JsonElement {
        val cookie = http.cookieProvider?.invoke("music.163.com") ?: ""
        val csrf = com.liuli.music.data.AccountRepo.neteaseCsrf(cookie)
        val data = buildJsonObject {
            build()
            put("csrf_token", csrf)
        }
        val body = http.postForm("https://music.163.com$path", Weapi.encrypt(data.toString()), headers)
        return parseJson(body)
    }

    internal fun parseSong(j: JsonElement): Song? {
        val id = j.s("id") ?: return null
        val name = j.s("name") ?: return null
        val artists = (j.a("ar") ?: j.a("artists"))?.mapNotNull { it.s("name") }?.joinToString("/") ?: ""
        val al: JsonObject? = j.o("al") ?: j.o("album")
        val dt = j.l("dt") ?: j.l("duration") ?: 0L
        val fee = j.l("fee")?.toInt() ?: 0
        val origin = when (j.l("originCoverType")?.toInt()) {
            1 -> OriginTag.guess(name).takeIf { it != OriginTag.UNKNOWN } ?: OriginTag.ORIGINAL
            2 -> OriginTag.COVER
            else -> OriginTag.guess(name)
        }
        return Song(
            source = Source.NETEASE,
            id = id,
            title = name,
            artist = artists,
            album = al.s("name") ?: "",
            durationMs = dt,
            coverUrl = al.s("picUrl"),
            origin = origin,
            vip = fee == 1 || fee == 4,
        )
    }

    /**
     * 实测（2026-11）：新版 /weapi/cloudsearch 对未登录请求返回 50000005，
     * 旧版 /weapi/search/get 仍可用，但旧版结果不带封面和原唱标记，
     * 所以再用 song/detail 批量补全（一页 20 首只多 1 次请求）。
     */
    override suspend fun search(keyword: String, page: Int, pageSize: Int): SearchPage {
        val basic = searchBasic(keyword, page, pageSize)
        if (basic.songs.isEmpty()) return basic
        val detailed = runCatchingNetwork { songDetails(basic.songs.map { it.id }) }.getOrNull()
        return if (detailed != null && detailed.size == basic.songs.size) basic.copy(songs = detailed) else basic
    }

    internal suspend fun searchBasic(keyword: String, page: Int, pageSize: Int): SearchPage {
        val j = weapi("/weapi/search/get") {
            put("s", keyword)
            put("type", 1)
            put("limit", pageSize)
            put("offset", (page - 1) * pageSize)
        }
        val result = j.o("result")
        val songs = result.a("songs")?.mapNotNull { parseSong(it) }.orEmpty()
        val total = result.l("songCount")?.toInt() ?: songs.size
        return SearchPage(songs, total, page, page * pageSize < total && songs.isNotEmpty())
    }

    override suspend fun resolveUrl(song: Song, quality: Quality): ResolvedUrl? {
        val level = when (quality) {
            Quality.STANDARD -> "standard"
            Quality.HIGH -> "higher"
            Quality.EXHIGH -> "exhigh"
            Quality.LOSSLESS -> "lossless"
            Quality.HIRES -> "hires"
        }
        val j = weapi("/weapi/song/enhance/player/url/v1") {
            put("ids", "[${song.id}]")
            put("level", level)
            put("encodeType", "flac")
        }
        val d = j.a("data")?.firstOrNull() ?: return null
        val url = d.s("url") ?: return null
        val type = d.s("type")?.lowercase() ?: Text.extOf(url).ifEmpty { "mp3" }
        val br = d.l("br") ?: 0L
        val trial = d.o("freeTrialInfo") != null
        return ResolvedUrl(url, type, Quality.fromBitrate(br, type), Source.NETEASE, trial)
    }

    override suspend fun lyric(song: Song): LyricText? {
        val j = http.getJson("https://music.163.com/api/song/lyric?id=${song.id}&lv=1&kv=1&tv=-1", headers)
        val lrc = j.o("lrc").s("lyric")
        val t = j.o("tlyric").s("lyric")
        return if (lrc == null) null else LyricText(lrc, t)
    }

    override suspend fun playlist(id: String): ImportedPlaylist {
        val (info, ids) = playlistMeta(id)
        return ImportedPlaylist(info.name, info.coverUrl, songDetails(ids), Source.NETEASE)
    }

    /** 歌单基本信息 + 全部歌曲 id（歌曲详情由调用方分批拉取，避免一次性加载上千首） */
    suspend fun playlistMeta(id: String): Pair<PlaylistInfo, List<String>> {
        val j = weapi("/weapi/v6/playlist/detail") {
            put("id", id)
            put("n", 100000)
            put("s", 8)
        }
        val pl = j.o("playlist") ?: error("歌单不存在、已删除或是私密歌单")
        val ids = pl.a("trackIds")?.mapNotNull { it.s("id") } ?: emptyList()
        val info = PlaylistInfo(
            source = Source.NETEASE,
            id = id,
            name = pl.s("name") ?: "网易云歌单",
            coverUrl = pl.s("coverImgUrl"),
            playCount = pl.l("playCount") ?: 0,
            desc = pl.s("description") ?: "",
            creator = pl.o("creator").s("nickname").orEmpty(),
        )
        return info to ids
    }

    suspend fun songDetails(ids: List<String>): List<Song> {
        val out = ArrayList<Song>(ids.size)
        for (chunk in ids.chunked(300)) {
            val c = chunk.joinToString(",", "[", "]") { "{\"id\":$it}" }
            val j = weapi("/weapi/v3/song/detail") { put("c", c) }
            val songs = j.a("songs")?.mapNotNull { parseSong(it) } ?: emptyList()
            // 按原顺序返回
            val map = songs.associateBy { it.id }
            chunk.mapNotNullTo(out) { map[it] }
        }
        return out
    }

    suspend fun album(id: String): Pair<PlaylistInfo, List<Song>> {
        require(id.isNotEmpty() && id.all { it in '0'..'9' })
        val result = http.getJson("https://music.163.com/api/album/$id", headers)
        val album = result.o("album") ?: error("这张专辑暂时打不开")
        val songs = (result.a("songs") ?: album.a("songs")).orEmpty().mapNotNull(::parseSong)
        return PlaylistInfo(
            source = Source.NETEASE,
            id = id,
            name = album.s("name") ?: "网易云专辑",
            coverUrl = album.s("picUrl"),
            desc = album.s("description").orEmpty(),
            creator = album.o("artist").s("name").orEmpty(),
        ) to songs
    }

    suspend fun banners(): List<Banner> {
        val j = http.getJson("https://music.163.com/api/v2/banner/get?clientType=pc", headers)
        return j.a("banners")?.mapNotNull { b ->
            val img = b.s("imageUrl") ?: return@mapNotNull null
            Banner(img, b.s("typeTitle").orEmpty(), b.i("targetType") ?: 0, b.s("targetId").orEmpty())
                .takeIf { it.isHomeBanner() }
        }?.distinctBy(Banner::imageUrl).orEmpty()
    }

    suspend fun topPlaylists(cat: String, offset: Int, limit: Int): Pair<List<PlaylistInfo>, Boolean> {
        val j = weapi("/weapi/playlist/list") {
            put("cat", cat)
            put("order", "hot")
            put("limit", limit)
            put("offset", offset)
            put("total", true)
        }
        val list = j.a("playlists")?.mapNotNull { p ->
            PlaylistInfo(
                source = Source.NETEASE,
                id = p.s("id") ?: return@mapNotNull null,
                name = p.s("name") ?: "",
                coverUrl = p.s("coverImgUrl"),
                playCount = p.l("playCount") ?: 0,
                desc = p.s("description") ?: "",
            )
        } ?: emptyList()
        val more = j.s("more")?.toBooleanStrictOrNull() ?: (list.size >= limit)
        return list to more
    }

    suspend fun toplists(): List<PlaylistInfo> {
        val j = weapi("/weapi/toplist") {}
        return j.a("list")?.mapNotNull { p ->
            PlaylistInfo(
                source = Source.NETEASE,
                id = p.s("id") ?: return@mapNotNull null,
                name = p.s("name") ?: "",
                coverUrl = p.s("coverImgUrl"),
                playCount = p.l("playCount") ?: 0,
                updateText = p.s("updateFrequency") ?: "",
            )
        } ?: emptyList()
    }

    suspend fun simiSongs(songId: String): List<Song> {
        val j = weapi("/weapi/v1/discovery/simiSong") {
            put("songid", songId)
            put("limit", 20)
            put("offset", 0)
        }
        return j.a("songs")?.mapNotNull { parseSong(it) } ?: emptyList()
    }

    suspend fun hotSearch(): List<String> {
        val j = runCatchingNetwork { http.getJson("https://music.163.com/api/search/hot?type=1111", headers) }.getOrNull()
        val hots = j.path("result").a("hots")?.mapNotNull { it.s("first") }
        if (!hots.isNullOrEmpty()) return hots
        val w = weapi("/weapi/search/hot") { put("type", 1111) }
        return w.path("result").a("hots")?.mapNotNull { it.s("first") } ?: emptyList()
    }

    override fun owns(url: String) = Text.hostMatches(url, "163.com", "163cn.tv")

    override fun extractPlaylistId(url: String, html: String): String? =
        Text.firstRegex(url, "playlist[/?][^\\s]*?id=(\\d+)", "/playlist/(\\d+)", "[?&]id=(\\d+)")
            ?: Text.firstRegex(html, "playlist\\?id=(\\d+)", "\"playlistId\"\\s*:\\s*\"?(\\d+)")
}
