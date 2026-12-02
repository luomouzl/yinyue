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
import kotlinx.serialization.json.JsonElement
import java.util.TreeMap

/**
 * 千千音乐源（移植自 guohuiyuan/go-music-dl & music-lib/qianqian）：
 * - music.91q.com 官方签名 API，支持搜索、歌词、歌单导入与多码率直链播放（最高 3000k FLAC / 320k MP3）。
 */
class QianqianSource(private val http: Http) : MusicSource {
    override val source = Source.QIANQIAN

    private companion object {
        const val APP_ID = "16073360"
        const val SECRET = "0b50b02fd0d73a9c4c8c3a781c30845f"
        const val REFERER = "https://music.91q.com/player"
    }

    private val headers = mapOf("Referer" to REFERER)

    private fun signedQuery(rawParams: Map<String, String>): String {
        val sorted = TreeMap<String, String>(rawParams)
        sorted["appid"] = APP_ID
        sorted["timestamp"] = (System.currentTimeMillis() / 1000L).toString()
        val toSign = sorted.entries.joinToString("&") { "${it.key}=${it.value}" } + SECRET
        sorted["sign"] = Text.md5(toSign)
        return sorted.entries.joinToString("&") { "${it.key}=${Text.enc(it.value)}" }
    }

    private fun joinArtists(item: JsonElement): String {
        val arr = item.a("artist") ?: return ""
        val primary = arr.filter { (it.i("artistType") ?: 0) == 38 }.mapNotNull { it.s("name")?.trim() }.distinct()
        val chosen = primary.ifEmpty { arr.mapNotNull { it.s("name")?.trim() }.distinct() }
        return chosen.joinToString("/")
    }

    override suspend fun search(keyword: String, page: Int, pageSize: Int): SearchPage {
        val qs = signedQuery(
            mapOf(
                "word" to keyword,
                "type" to "1",
                "pageNo" to page.toString(),
                "pageSize" to pageSize.coerceIn(1, 20).toString(),
            )
        )
        val j = http.getJson("https://music.91q.com/v1/search?$qs", headers)
        val list = j.path("data").a("typeTrack") ?: emptyList()
        val songs = list.mapNotNull { item ->
            val tsid = item.s("TSID") ?: item.s("assetId") ?: return@mapNotNull null
            val title = Text.clean(item.s("title") ?: return@mapNotNull null)
            val isVip = (item.i("isVip") ?: 0) != 0
            Song(
                source = Source.QIANQIAN,
                id = tsid,
                title = title,
                artist = joinArtists(item),
                album = Text.clean(item.s("albumTitle") ?: ""),
                durationMs = (item.l("duration") ?: 0L) * 1000L,
                coverUrl = item.s("pic")?.takeIf { it.startsWith("http") },
                extra = mapOf("tsid" to tsid),
                origin = OriginTag.guess(title),
                vip = isVip,
            )
        }
        val total = j.path("data").i("total") ?: songs.size
        return SearchPage(songs, total, page, songs.size >= pageSize.coerceAtMost(10))
    }

    override suspend fun resolveUrl(song: Song, quality: Quality): ResolvedUrl? {
        val tsid = song.extra["tsid"]?.takeIf { it.isNotBlank() } ?: song.id
        val rates = buildList {
            if (quality.rank >= Quality.LOSSLESS.rank) add("3000" to Quality.LOSSLESS)
            if (quality.rank >= Quality.EXHIGH.rank) add("320" to Quality.EXHIGH)
            add("128" to Quality.STANDARD)
            add("64" to Quality.STANDARD)
        }
        var trialCandidate: ResolvedUrl? = null
        for ((rate, q) in rates) {
            val qs = signedQuery(mapOf("TSID" to tsid, "rate" to rate))
            val j = runCatchingNetwork { http.getJson("https://music.91q.com/v1/song/tracklink?$qs", headers) }.getOrNull() ?: continue
            val data = j.o("data") ?: continue
            val fullPath = data.s("path")?.trim()
            if (!fullPath.isNullOrBlank()) {
                val ext = data.s("format")?.lowercase()?.takeIf { it.isNotBlank() } ?: Text.extOf(fullPath).ifEmpty { "mp3" }
                val actualQ = if (ext == "flac") Quality.LOSSLESS else q
                return ResolvedUrl(fullPath, ext, actualQ, Source.QIANQIAN, trial = false)
            }
            if (trialCandidate == null) {
                val trail = data.o("trail_audio_info")?.s("path")?.trim()
                if (!trail.isNullOrBlank()) {
                    trialCandidate = ResolvedUrl(trail, Text.extOf(trail).ifEmpty { "mp3" }, Quality.STANDARD, Source.QIANQIAN, trial = true)
                }
            }
        }
        return trialCandidate
    }

    override suspend fun lyric(song: Song): LyricText? {
        val tsid = song.extra["tsid"]?.takeIf { it.isNotBlank() } ?: song.id
        val qs = signedQuery(mapOf("TSID" to tsid))
        val j = http.getJson("https://music.91q.com/v1/song/info?$qs", headers)
        val lrcUrl = j.a("data")?.firstOrNull()?.s("lyric")?.takeIf { it.startsWith("http") } ?: return null
        val text = runCatchingNetwork { http.get(lrcUrl, headers) }.getOrNull()?.takeIf { it.isNotBlank() } ?: return null
        return LyricText(text)
    }

    override suspend fun playlist(id: String): ImportedPlaylist {
        val qs = signedQuery(mapOf("id" to id.trim(), "pageNo" to "1", "pageSize" to "200"))
        val j = http.getJson("https://music.91q.com/v1/tracklist/info?$qs", headers)
        val data = j.o("data") ?: error("未找到千千歌单")
        val title = Text.clean(data.s("title") ?: "千千歌单")
        val cover = data.s("pic")?.takeIf { it.startsWith("http") }
        val songs = (data.a("trackList") ?: emptyList()).mapNotNull { item ->
            val tsid = item.s("TSID") ?: item.s("assetId") ?: return@mapNotNull null
            val name = Text.clean(item.s("title") ?: return@mapNotNull null)
            Song(
                source = Source.QIANQIAN,
                id = tsid,
                title = name,
                artist = joinArtists(item),
                album = Text.clean(item.s("albumTitle") ?: ""),
                durationMs = (item.l("duration") ?: 0L) * 1000L,
                coverUrl = item.s("pic")?.takeIf { it.startsWith("http") } ?: cover,
                extra = mapOf("tsid" to tsid),
                origin = OriginTag.guess(name),
            )
        }
        return ImportedPlaylist(title, cover, songs, Source.QIANQIAN)
    }

    override fun owns(url: String): Boolean = Text.hostMatches(url, "music.91q.com", "music.taihe.com")

    override fun extractPlaylistId(url: String, html: String): String? =
        Text.firstRegex(url, "songlist/(\\d+)", "[?&]id=(\\d+)")
}
