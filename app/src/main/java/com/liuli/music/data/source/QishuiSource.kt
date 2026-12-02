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
import com.liuli.music.data.l
import com.liuli.music.data.o
import com.liuli.music.data.parseJson
import com.liuli.music.data.s
import com.liuli.music.data.walkObjects
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * 汽水音乐（字节跳动）没有公开的搜索 / 播放接口。
 * 这里只做“分享歌单导入”：解析分享页内嵌的数据拿到歌名和歌手，
 * 播放和下载时由 SourceManager 去其它平台匹配同一首歌。
 */
class QishuiSource(private val http: Http) : MusicSource {
    override val source = Source.QISHUI

    override suspend fun search(keyword: String, page: Int, pageSize: Int): SearchPage =
        SearchPage(emptyList(), 0, page, false)

    override suspend fun resolveUrl(song: Song, quality: Quality): ResolvedUrl? = null

    override suspend fun lyric(song: Song): LyricText? = null

    override suspend fun playlist(id: String): ImportedPlaylist {
        val url = if (id.startsWith("http")) id
        else "https://music.douyin.com/qishui/share/playlist?playlist_id=$id"
        val html = http.resolvePage(url).second
        return parseSharePage(html) ?: error("汽水音乐分享页解析失败，请确认链接是“分享歌单”复制出来的")
    }

    fun parseSharePage(html: String): ImportedPlaylist? {
        val json = extractRouterData(html) ?: return null
        val root = runCatching { parseJson(json) }.getOrNull() ?: return null
        val songs = LinkedHashMap<String, Song>()
        var title: String? = null
        var cover: String? = null
        root.walkObjects { obj ->
            val track = toSong(obj)
            if (track != null) {
                songs.putIfAbsent(track.id, track)
            } else if (title == null && obj.s("title") != null && (obj.has("cover_url") || obj.has("url_cover"))) {
                title = obj.s("title")
                cover = coverOf(obj.o("url_cover") ?: obj.o("cover_url"))
            }
        }
        if (songs.isEmpty()) return null
        val name = title ?: Text.firstRegex(html, "<title>(.*?)</title>")?.let { Text.clean(it) } ?: "汽水音乐歌单"
        return ImportedPlaylist(name, cover, songs.values.toList(), Source.QISHUI)
    }

    private fun JsonObject.has(key: String) = containsKey(key)

    private fun extractRouterData(html: String): String? {
        val marker = listOf("_ROUTER_DATA = ", "_ROUTER_DATA=", "__INITIAL_STATE__ = ", "__INITIAL_STATE__=")
            .firstOrNull { it in html } ?: return null
        val start = html.indexOf(marker) + marker.length
        val end = html.indexOf("</script>", start).takeIf { it > 0 } ?: return null
        return html.substring(start, end).trim().trimEnd(';')
    }

    private fun coverOf(o: JsonObject?): String? {
        if (o == null) return null
        val base = (o.a("urls")?.firstOrNull() as? JsonPrimitive)?.content ?: return null
        val uri = o.s("uri") ?: return base
        return if (base.endsWith(".jpg") || base.endsWith(".png") || base.endsWith(".webp")) base
        else "$base$uri~c5_375x375.jpg"
    }

    /** 形如 {id, name, artists:[{name}], album:{...}, duration} 的对象视为一首歌 */
    private fun toSong(obj: JsonObject): Song? {
        val artists = obj.a("artists") ?: return null
        val name = obj.s("name") ?: return null
        val id = obj.s("id") ?: return null
        if (!obj.containsKey("duration") && !obj.containsKey("album")) return null
        val artistNames = artists.mapNotNull { (it as? JsonObject).s("name") }
        if (artistNames.isEmpty()) return null
        val album = obj.o("album")
        val dur = obj.l("duration") ?: 0
        return Song(
            source = Source.QISHUI,
            id = id,
            title = Text.clean(name),
            artist = artistNames.joinToString("/"),
            album = album.s("name") ?: "",
            durationMs = if (dur in 1..10_000) dur * 1000 else dur,
            coverUrl = coverOf(album.o("url_cover")),
            origin = OriginTag.guess(name),
        )
    }

    override fun owns(url: String) = "qishui" in url || "music.douyin.com" in url

    override fun extractPlaylistId(url: String, html: String): String? {
        Text.firstRegex(url, "playlist_id=(\\d+)")?.let { return it }
        // 单曲或其它形式的分享页：直接用最终地址整页解析
        return if (parseSharePage(html) != null) url else null
    }
}
