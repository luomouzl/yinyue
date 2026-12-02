package com.liuli.music.data

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.liuli.music.data.source.SourceManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.IOException
import java.io.OutputStream
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import kotlin.coroutines.coroutineContext

enum class DlState(val label: String) { QUEUED("等待中"), RUNNING("下载中"), DONE("已完成"), FAILED("失败") }

data class DownloadTask(
    val id: String,
    val song: Song,
    val quality: Quality,
    val state: DlState = DlState.QUEUED,
    val progress: Float = 0f,
    val error: String? = null,
    val result: String? = null,
)

/**
 * 下载：按选择的音质请求地址，按“实际拿到的格式”保存（无损 → .flac，320k/128k → .mp3，QQ 部分 → .m4a）。
 * Android 10+ 存到系统“音乐/琉璃音乐”目录，其它文件管理器 / 播放器也能看到；更老的系统存到应用专属音乐目录。
 * 同时下载 2 首，其余排队。
 */
class DownloadRepo(
    private val context: Context,
    private val client: OkHttpClient,
    private val sources: SourceManager,
    private val library: LibraryRepo,
    private val settings: SettingsRepo,
    private val scope: CoroutineScope,
) {
    private val _tasks = MutableStateFlow<List<DownloadTask>>(emptyList())
    val tasks: StateFlow<List<DownloadTask>> = _tasks.asStateFlow()

    private companion object {
        val FULL_RANGE = Regex("bytes 0-(\\d+)/(\\d+)")
    }

    private val semaphore = Semaphore(2)
    private val jobs = ConcurrentHashMap<String, Job>()

    /** 返回真正加入队列的数量（已下载、已在队列的会跳过） */
    @Synchronized
    fun enqueue(songs: List<Song>, quality: Quality): Int {
        var added = 0
        val running = _tasks.value.filter { it.state == DlState.QUEUED || it.state == DlState.RUNNING }.map { it.song.key }.toMutableSet()
        for (song in songs) {
            val done = library.download(song.key)
            if (done != null && done.quality.rank >= quality.rank) continue
            if (!running.add(song.key)) continue
            val task = DownloadTask(UUID.randomUUID().toString(), song, quality)
            _tasks.update { it + task }
            start(task)
            added++
        }
        return added
    }

    private fun start(task: DownloadTask) {
        val job = scope.launch(Dispatchers.IO, start = CoroutineStart.LAZY) {
            semaphore.withPermit { run(task) }
        }
        jobs[task.id] = job
        job.invokeOnCompletion { jobs.remove(task.id, job) }
        job.start()
    }

    @Synchronized
    fun retry(id: String) {
        val t = _tasks.value.firstOrNull { it.id == id && it.state == DlState.FAILED } ?: return
        if (_tasks.value.any {
                it.song.key == t.song.key && (it.state == DlState.RUNNING || it.state == DlState.QUEUED)
            }) return
        val fresh = t.copy(state = DlState.QUEUED, progress = 0f, error = null)
        set(fresh)
        sources.invalidate(t.song)
        start(fresh)
    }

    @Synchronized
    fun cancel(id: String) {
        jobs.remove(id)?.cancel()
        _tasks.update { list -> list.filter { it.id != id } }
    }

    fun clearFinished() = _tasks.update { list -> list.filter { it.state == DlState.QUEUED || it.state == DlState.RUNNING } }

    private fun set(t: DownloadTask) = _tasks.update { list -> list.map { if (it.id == t.id) t else it } }

    private suspend fun run(task: DownloadTask) {
        var t = task.copy(state = DlState.RUNNING)
        set(t)
        var output: Output? = null
        try {
            val r = sources.resolve(task.song, task.quality)
                ?: throw IOException("没有可下载的地址（可能是 VIP 专享或无版权）")
            if (r.trial) throw IOException("该歌曲只提供试听片段，无法下载完整版")
            val reqBuilder = Request.Builder().url(r.url)
            r.headers.forEach { (k, v) -> reqBuilder.header(k, v) }
            if (r.from == Source.BILIBILI) reqBuilder.header("Range", "bytes=0-")
            coroutineContext.ensureActive()
            val file = client.newCall(reqBuilder.build()).execute().use { resp ->
                if (!resp.isSuccessful) throw IOException("下载失败 HTTP ${resp.code}")
                val body = resp.body ?: throw IOException("空响应")
                val subtype = body.contentType()?.subtype
                if (subtype == "html" || subtype == "json") throw IOException("下载响应不是音频")
                val ext = pickExt(r.ext, resp.header("Content-Type"), r.url, r.quality)
                val name = sanitize("${task.song.artist} - ${task.song.title}") + ".$ext"
                val out = openOutput(name, mimeOf(ext))
                output = out
                val total = body.contentLength()
                var read = 0L
                var lastEmit = 0L
                out.stream.use { os ->
                    body.byteStream().use { input ->
                        val buf = ByteArray(64 * 1024)
                        while (true) {
                            coroutineContext.ensureActive()
                            val n = input.read(buf)
                            if (n < 0) break
                            os.write(buf, 0, n)
                            read += n
                            val now = System.currentTimeMillis()
                            if (now - lastEmit > 250 && total > 0) {
                                lastEmit = now
                                t = t.copy(progress = read.toFloat() / total)
                                set(t)
                            }
                        }
                    }
                }
                if (read == 0L || (total >= 0 && read != total)) throw IOException("下载文件不完整")
                if (resp.code == 206) {
                    val range = resp.header("Content-Range")?.let { FULL_RANGE.matchEntire(it) }
                    if (range?.groupValues?.get(1)?.toLongOrNull() != read - 1 ||
                        range?.groupValues?.get(2)?.toLongOrNull() != read
                    ) throw IOException("下载只收到部分音频")
                }
                val actual = if (ext == "flac" && r.quality.rank < Quality.LOSSLESS.rank) Quality.LOSSLESS else r.quality
                DownloadedSong(task.song, out.uri.toString(), actual, ext, read, System.currentTimeMillis())
            }
            val lyric = if (settings.value.downloadLyric) {
                runCatchingNetwork { sources.lyric(task.song) }.getOrNull()
            } else null
            val downloaded = file.copy(lyric = lyric?.lrc, tlyric = lyric?.tlrc)
            val out = checkNotNull(output)
            coroutineContext.ensureActive()
            out.finish()
            coroutineContext.ensureActive()
            val old = library.addDownload(downloaded)
            output = null
            if (old != null && old.uri != downloaded.uri) deleteFile(old.uri)
            val result = "${downloaded.quality.label} · ${downloaded.ext.uppercase()} · ${downloaded.size / 1024 / 1024}MB"
            set(t.copy(state = DlState.DONE, progress = 1f, result = result))
        } catch (e: Exception) {
            runCatching { output?.abort() }
            if (e is kotlinx.coroutines.CancellationException) throw e
            set(t.copy(state = DlState.FAILED, error = e.message ?: "未知错误"))
        }
    }

    private class Output(val uri: Uri, val stream: OutputStream, val finish: () -> Unit, val abort: () -> Unit)

    private fun openOutput(name: String, mime: String): Output {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val resolver = context.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.Audio.Media.DISPLAY_NAME, name)
                put(MediaStore.Audio.Media.MIME_TYPE, mime)
                put(MediaStore.Audio.Media.RELATIVE_PATH, Environment.DIRECTORY_MUSIC + "/琉璃音乐")
                put(MediaStore.Audio.Media.IS_PENDING, 1)
            }
            val uri = resolver.insert(MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY), values)
                ?: throw IOException("无法在音乐目录创建文件")
            val os = try {
                resolver.openOutputStream(uri) ?: throw IOException("无法写入文件")
            } catch (e: Exception) {
                deleteFile(uri.toString())
                throw e
            }
            return Output(
                uri, os,
                finish = {
                    val v = ContentValues().apply { put(MediaStore.Audio.Media.IS_PENDING, 0) }
                    if (resolver.update(uri, v, null, null) != 1) throw IOException("无法发布下载文件")
                },
                abort = { runCatching { resolver.delete(uri, null, null) } },
            )
        }
        val musicDir = context.getExternalFilesDir(Environment.DIRECTORY_MUSIC)
            ?: throw IOException("音乐存储目录不可用")
        val dir = File(musicDir, "琉璃音乐").apply { mkdirs() }
        val named = File(dir, name)
        val file = if (named.createNewFile()) named else
            File.createTempFile(name.substringBeforeLast('.').padEnd(3, '_') + "-", "." + name.substringAfterLast('.'), dir)
        val stream = try {
            file.outputStream()
        } catch (e: Exception) {
            file.delete()
            throw e
        }
        return Output(Uri.fromFile(file), stream, finish = {}, abort = { file.delete() })
    }

    fun delete(item: DownloadedSong) {
        deleteFile(item.uri)
        library.removeDownload(item)
    }

    private fun deleteFile(uri: String) {
        runCatching {
            val u = Uri.parse(uri)
            if (u.scheme == "content") context.contentResolver.delete(u, null, null)
            else u.path?.let { File(it).delete() }
        }
    }

    private fun pickExt(apiExt: String?, contentType: String?, url: String, q: Quality): String {
        val ct = contentType?.lowercase() ?: ""
        val fromCt = when {
            "flac" in ct -> "flac"
            "mpeg" in ct || "mp3" in ct -> "mp3"
            "mp4" in ct || "m4a" in ct || "aac" in ct -> "m4a"
            "ogg" in ct -> "ogg"
            "wav" in ct -> "wav"
            else -> null
        }
        val known = setOf("mp3", "flac", "m4a", "ogg", "wav", "ape", "aac")
        return fromCt
            ?: apiExt?.lowercase()?.takeIf { it in known }
            ?: url.substringBefore('?').substringAfterLast('.', "").lowercase().takeIf { it in known }
            ?: q.defaultExt
    }

    private fun mimeOf(ext: String) = when (ext) {
        "flac" -> "audio/flac"
        "m4a", "aac" -> "audio/mp4"
        "ogg" -> "audio/ogg"
        "wav" -> "audio/wav"
        else -> "audio/mpeg"
    }

    private fun sanitize(s: String) = s.replace(Regex("[\\\\/:*?\"<>|]"), "_").take(120)
}
