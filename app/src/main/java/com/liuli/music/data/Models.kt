package com.liuli.music.data

import kotlinx.serialization.Serializable

@Serializable
enum class Source(val label: String, val short: String, val searchable: Boolean) {
    NETEASE("网易云音乐", "网易", true),
    QQ("QQ音乐", "QQ", true),
    KUGOU("酷狗音乐", "酷狗", true),
    KUWO("酷我音乐", "酷我", true),
    BILIBILI("B站音乐", "B站", true),
    MIGU("咪咕音乐", "咪咕", true),
    FIVESING("5sing原创", "5sing", true),
    QIANQIAN("千千音乐", "千千", true),
    QISHUI("汽水音乐", "汽水", false),
    LOCAL("本地", "本地", false),
}

/** 音质：下载时按实际拿到的音质决定保存格式（mp3 / flac / m4a） */
@Serializable
enum class Quality(val label: String, val desc: String, val defaultExt: String, val rank: Int) {
    STANDARD("标准", "128kbps · MP3", "mp3", 0),
    HIGH("较高", "192kbps · MP3", "mp3", 1),
    EXHIGH("极高", "320kbps · MP3", "mp3", 2),
    LOSSLESS("无损", "16bit · FLAC", "flac", 3),
    HIRES("Hi-Res", "24bit · FLAC", "flac", 4);

    companion object {
        fun fromBitrate(br: Long, ext: String?): Quality = when {
            ext.equals("flac", true) && br > 1_500_000 -> HIRES
            ext.equals("flac", true) || ext.equals("ape", true) || ext.equals("wav", true) -> LOSSLESS
            br >= 300_000 -> EXHIGH
            br >= 180_000 -> HIGH
            else -> STANDARD
        }
    }
}

/** 原唱 / 翻唱等版本标注 */
@Serializable
enum class OriginTag(val label: String) {
    UNKNOWN(""), ORIGINAL("原唱"), COVER("翻唱"), LIVE("Live"), REMIX("DJ/混音"), INSTRUMENTAL("伴奏");

    companion object {
        private val live = Regex("(?i)\\(live\\)|（live）|live版|现场|演唱会")
        private val cover = Regex("(?i)翻唱|翻自|\\bcover\\b|女声版|男声版|合唱版")
        private val inst = Regex("(?i)伴奏|纯音乐版|instrumental|karaoke|off vocal|消音")
        private val remix = Regex("(?i)\\bdj\\b|remix|抖音|慢摇|加速版|0\\.8x|降调|升调|电音版")

        fun guess(title: String): OriginTag = when {
            inst.containsMatchIn(title) -> INSTRUMENTAL
            remix.containsMatchIn(title) -> REMIX
            live.containsMatchIn(title) -> LIVE
            cover.containsMatchIn(title) -> COVER
            else -> UNKNOWN
        }
    }
}

@Serializable
data class Song(
    val source: Source,
    val id: String,
    val title: String,
    val artist: String,
    val album: String = "",
    val durationMs: Long = 0,
    val coverUrl: String? = null,
    val extra: Map<String, String> = emptyMap(),
    val origin: OriginTag = OriginTag.UNKNOWN,
    val vip: Boolean = false,
) {
    val key: String get() = "${source.name}:$id"
    val firstArtist: String get() = artist.split('/', '、', '&', ',', '，').first().trim()
}

@Serializable
data class PlaylistInfo(
    val source: Source,
    val id: String,
    val name: String,
    val coverUrl: String? = null,
    val playCount: Long = 0,
    val desc: String = "",
    val updateText: String = "",
    val creator: String = "",
)

@Serializable
data class Banner(val imageUrl: String, val title: String, val targetType: Int, val targetId: String) {
    fun isHomeBanner(): Boolean = imageUrl.isNotBlank() &&
        (targetType == 1 || targetType == 10 || targetType == 1000) &&
        targetId.any { it != '0' } && targetId.all { it in '0'..'9' } &&
        "广告" !in title && "推广" !in title
}

@Serializable
data class UserPlaylist(
    val id: String,
    val name: String,
    val desc: String = "",
    val coverUrl: String? = null,
    val songs: List<Song> = emptyList(),
    val createdAt: Long = System.currentTimeMillis(),
    val importedFrom: String = "",
)

@Serializable
data class DownloadedSong(
    val song: Song,
    val uri: String,
    val quality: Quality,
    val ext: String,
    val size: Long,
    val time: Long,
    val lyric: String? = null,
    val tlyric: String? = null,
)

@Serializable
data class DailyData(val date: String, val songs: List<Song>, val basedOn: String)

data class SearchPage(val songs: List<Song>, val total: Int, val page: Int, val hasMore: Boolean)

data class ResolvedUrl(
    val url: String,
    val ext: String,
    val quality: Quality,
    val from: Source,
    val trial: Boolean = false,
    val headers: Map<String, String> = emptyMap(),
)

data class LyricText(val lrc: String?, val tlrc: String? = null)

data class ImportedPlaylist(val name: String, val coverUrl: String?, val songs: List<Song>, val source: Source)

fun formatDuration(ms: Long): String {
    if (ms <= 0) return "--:--"
    val s = ms / 1000
    return "%d:%02d".format(s / 60, s % 60)
}

fun formatCount(n: Long): String = when {
    n >= 100_000_000 -> "%.1f亿".format(n / 100_000_000f)
    n >= 10_000 -> "%.1f万".format(n / 10_000f)
    else -> n.toString()
}

/** 按平台规则把封面地址换成指定尺寸，识别不了就返回原地址 */
fun sizedCover(url: String?, size: Int): String? {
    if (url.isNullOrBlank()) return null
    return when {
        "music.126.net" in url -> url.substringBefore('?') + "?param=${size}y$size"
        "y.gtimg.cn" in url -> url.replace(Regex("R\\d+x\\d+"), if (size > 300) "R800x800" else "R300x300")
        "kuwo.cn" in url && "albumcover/" in url ->
            url.replace(Regex("albumcover/\\d+/"), if (size > 300) "albumcover/500/" else "albumcover/300/")
        "{size}" in url -> url.replace("{size}", if (size > 240) "480" else "240")
        else -> url
    }
}

/** 获取各平台可拿到的最高分辨率封面原图地址（去除网易云缩略图参数、升级 QQ/酷我/酷狗清晰度） */
fun originalCoverUrl(url: String?): String? {
    if (url.isNullOrBlank()) return null
    val normalized = if (url.startsWith("http://") && ("music.126.net" in url || "y.gtimg.cn" in url)) {
        "https://" + url.removePrefix("http://")
    } else url
    return when {
        "music.126.net" in normalized -> normalized.substringBefore('?')
        "y.gtimg.cn" in normalized -> normalized.replace(Regex("R\\d+x\\d+"), "R800x800")
        "kuwo.cn" in normalized && "albumcover/" in normalized ->
            normalized.replace(Regex("albumcover/\\d+/"), "albumcover/500/")
        "{size}" in normalized -> normalized.replace("{size}", "480")
        "kugou.com" in normalized -> normalized.replace(Regex("/(150|200|240|300)/"), "/480/")
        else -> normalized
    }
}
