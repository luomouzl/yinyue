package com.liuli.music.data

import android.content.Context
import android.system.Os
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import java.io.File

@Serializable
data class PlaybackQueueSnapshot(
    val songs: List<Song> = emptyList(),
    val index: Int = 0,
    val positionMs: Long = 0,
)

/** 队列由播放器线程提交，磁盘读写在 IO 线程串行完成。 */
class PlaybackQueueStore(context: Context, private val scope: CoroutineScope) {
    private val file = File(context.filesDir, "queue.json")
    private val lock = Any()
    @Volatile private var saved: PlaybackQueueSnapshot? = null
    internal val hasPersisted: Boolean get() = saved != null
    @Volatile var restored = PlaybackQueueSnapshot()
        private set
    private var pending: PlaybackQueueSnapshot? = null
    private var saveJob: Job? = null

    /** 返回旧数据是否已安全迁移，可从 library.json 中去除。 */
    internal fun load(legacy: PlaybackQueueSnapshot): Boolean = synchronized(lock) {
        val existing = runCatching {
            AppJson.decodeFromString(PlaybackQueueSnapshot.serializer(), file.readText())
        }.getOrNull()
        restored = existing ?: legacy
        saved = existing
        existing != null || legacy == PlaybackQueueSnapshot() || write(legacy)
    }

    fun save(snapshot: PlaybackQueueSnapshot) {
        if (snapshot == pending && saveJob?.isActive == true) return
        if (saveJob?.isActive != true && snapshot == (saved ?: PlaybackQueueSnapshot())) return
        saveJob?.cancel()
        pending = snapshot
        saveJob = scope.launch(Dispatchers.IO) {
            delay(350)
            synchronized(lock) {
                ensureActive()
                if (snapshot != saved) write(snapshot)
            }
        }
    }

    private fun write(snapshot: PlaybackQueueSnapshot): Boolean = runCatching {
        file.writeTextAtomically(AppJson.encodeToString(PlaybackQueueSnapshot.serializer(), snapshot))
        saved = snapshot
    }.onFailure { Log.e("PlaybackQueueStore", "Could not save queue", it) }.isSuccess
}

internal fun File.writeTextAtomically(text: String, beforeCommit: () -> Unit = {}) {
    val temporary = File(parentFile, "$name.tmp")
    try {
        temporary.outputStream().use { stream ->
            stream.write(text.encodeToByteArray())
            stream.fd.sync()
        }
        beforeCommit()
        Os.rename(temporary.path, path)
    } catch (e: Exception) {
        temporary.delete()
        throw e
    }
}
