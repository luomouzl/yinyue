package com.liuli.music.data.source

import android.util.Base64
import com.liuli.music.data.ImportedPlaylist
import com.liuli.music.data.LyricText
import com.liuli.music.data.Quality
import com.liuli.music.data.ResolvedUrl
import com.liuli.music.data.SearchPage
import com.liuli.music.data.Song
import com.liuli.music.data.Source
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import java.security.MessageDigest

/**
 * 一个音乐平台。所有接口都是各平台网页 / 客户端公开使用的接口：
 * 只能拿到平台对未登录用户开放的内容（VIP 专享歌曲一般只给试听或拿不到地址，
 * 这时 SourceManager 会去其它平台找同一首歌的免费版本）。
 */
interface MusicSource {
    val source: Source

    suspend fun search(keyword: String, page: Int, pageSize: Int): SearchPage

    suspend fun resolveUrl(song: Song, quality: Quality): ResolvedUrl?

    suspend fun lyric(song: Song): LyricText?

    /** 列表接口没带封面时再单独查一次 */
    suspend fun cover(song: Song): String? = song.coverUrl

    suspend fun playlist(id: String): ImportedPlaylist

    /** 判断分享链接是否属于本平台 */
    fun owns(url: String): Boolean

    /** 从（已跟随跳转的）分享地址和页面内容里取出歌单 id */
    fun extractPlaylistId(url: String, html: String): String?
}

internal object Text {
    private val tag = Regex("<[^>]+>")
    private val numEntity = Regex("&#(\\d+);")
    private val hexEntity = Regex("&#x([0-9a-fA-F]+);")

    fun clean(s: String?): String {
        if (s.isNullOrEmpty()) return ""
        var r = tag.replace(s, "")
        r = numEntity.replace(r) { m -> decodeEntity(m, 10) }
        r = hexEntity.replace(r) { m -> decodeEntity(m, 16) }
        return r.replace("&nbsp;", " ").replace("&amp;", "&").replace("&quot;", "\"")
            .replace("&apos;", "'").replace("&#39;", "'").replace("&lt;", "<").replace("&gt;", ">")
            .trim()
    }

    private fun decodeEntity(match: MatchResult, radix: Int): String {
        val codePoint = match.groupValues[1].toIntOrNull(radix)
        return if (codePoint != null && Character.isValidCodePoint(codePoint)) {
            String(Character.toChars(codePoint))
        } else match.value
    }

    fun hostMatches(url: String, vararg roots: String): Boolean {
        val host = url.toHttpUrlOrNull()?.host ?: return false
        return roots.any { root -> host == root || host.endsWith(".$root") }
    }

    fun md5(s: String): String =
        MessageDigest.getInstance("MD5").digest(s.toByteArray()).joinToString("") { "%02x".format(it) }

    fun b64decode(s: String?): String? {
        if (s.isNullOrBlank()) return null
        return runCatching { String(Base64.decode(s, Base64.DEFAULT), Charsets.UTF_8) }.getOrNull()
    }

    fun enc(s: String): String = java.net.URLEncoder.encode(s, "UTF-8")

    /** 用于比较歌名：去掉括号内容、空白和标点 */
    fun normTitle(s: String): String =
        s.lowercase()
            .replace(Regex("[(（\\[【].*?[)）\\]】]"), "")
            .replace(Regex("[\\s\\p{Punct}·・，。！？、]"), "")

    fun firstRegex(text: String, vararg patterns: String): String? {
        for (p in patterns) {
            Regex(p).find(text)?.let { return it.groupValues[1] }
        }
        return null
    }

    fun extOf(url: String): String =
        url.substringBefore('?').substringAfterLast('/').substringAfterLast('.', "").lowercase()
            .takeIf { it.length in 2..4 } ?: ""
}
