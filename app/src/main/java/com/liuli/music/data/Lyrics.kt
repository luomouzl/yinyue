package com.liuli.music.data

import com.liuli.music.data.source.SourceManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs

data class LyricLine(val timeMs: Long, val text: String, val trans: String? = null)

data class LyricState(
    val songKey: String? = null,
    val lines: List<LyricLine> = emptyList(),
    val loading: Boolean = false,
    val plainText: Boolean = false,
) {
    /** 二分查找当前行 */
    fun indexAt(positionMs: Long): Int {
        if (lines.isEmpty() || plainText) return -1
        var lo = 0
        var hi = lines.lastIndex
        var ans = -1
        while (lo <= hi) {
            val mid = (lo + hi) ushr 1
            if (lines[mid].timeMs <= positionMs + 150) {
                ans = mid
                lo = mid + 1
            } else hi = mid - 1
        }
        return ans
    }
}

object LrcParser {
    private val tag = Regex("\\[(\\d{1,3}):(\\d{1,2})(?:[.:](\\d{1,3}))?]")

    private fun parseRaw(lrc: String?): List<Pair<Long, String>> {
        if (lrc.isNullOrBlank()) return emptyList()
        val out = ArrayList<Pair<Long, String>>()
        for (raw in lrc.lineSequence()) {
            val matches = tag.findAll(raw).toList()
            if (matches.isEmpty()) continue
            val text = raw.substring(matches.last().range.last + 1).trim()
            for (m in matches) {
                val min = m.groupValues[1].toLong()
                val sec = m.groupValues[2].toLong()
                val fracStr = m.groupValues[3]
                val frac = when (fracStr.length) {
                    0 -> 0L
                    1 -> fracStr.toLong() * 100
                    2 -> fracStr.toLong() * 10
                    else -> fracStr.take(3).toLong()
                }
                out += (min * 60_000 + sec * 1000 + frac) to text
            }
        }
        return out.sortedBy { it.first }
    }

    fun parse(lrc: String?, tlrc: String?): Pair<List<LyricLine>, Boolean> {
        val main = parseRaw(lrc)
        if (main.isEmpty()) {
            // 没有时间轴的纯文本歌词
            val plain = lrc?.lines()?.map { it.trim() }?.filter { it.isNotEmpty() } ?: emptyList()
            return plain.mapIndexed { i, t -> LyricLine(i.toLong(), t) } to true
        }
        val trans = parseRaw(tlrc).filter { it.second.isNotBlank() && it.second != "//" }
        var j = 0
        val lines = main.filter { it.second.isNotBlank() }.map { (t, text) ->
            while (j < trans.size && trans[j].first < t - 300) j++
            val tr = trans.getOrNull(j)?.takeIf { abs(it.first - t) <= 300 }?.second
            LyricLine(t, text, tr)
        }
        return lines to false
    }
}

/** 跟随当前歌曲加载歌词：已下载的歌优先用本地歌词 */
class LyricRepo(
    private val sources: SourceManager,
    private val library: LibraryRepo,
    private val scope: CoroutineScope,
) {
    private val _state = MutableStateFlow(LyricState())
    val state: StateFlow<LyricState> = _state.asStateFlow()
    private var job: Job? = null

    fun load(song: Song?) {
        if (song == null) {
            job?.cancel()
            _state.value = LyricState()
            return
        }
        val current = _state.value
        if (current.songKey == song.key && (current.loading || current.lines.isNotEmpty())) return
        job?.cancel()
        _state.value = LyricState(song.key, emptyList(), loading = true)
        job = scope.launch {
            val local = library.download(song.key)
            val text = if (local?.lyric != null) LyricText(local.lyric, local.tlyric)
            else runCatchingNetwork { sources.lyric(song) }.getOrNull()
            val (lines, plain) = withContext(Dispatchers.Default) { LrcParser.parse(text?.lrc, text?.tlrc) }
            _state.value = LyricState(song.key, lines, loading = false, plainText = plain)
        }
    }
}
