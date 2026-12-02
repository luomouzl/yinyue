package com.liuli.music.data

import android.content.Context
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import java.io.File
import java.util.UUID

@OptIn(ExperimentalSerializationApi::class)
@Serializable
data class LibraryData(
    val playlists: List<UserPlaylist> = listOf(UserPlaylist(LibraryRepo.LIKED_ID, "我喜欢的音乐")),
    val recent: List<Song> = emptyList(),
    val downloads: List<DownloadedSong> = emptyList(),
    val listenMs: Long = 0,
    val playCount: Map<String, Int> = emptyMap(),
    @EncodeDefault(EncodeDefault.Mode.NEVER) val lastQueue: List<Song> = emptyList(),
    @EncodeDefault(EncodeDefault.Mode.NEVER) val lastIndex: Int = 0,
    @EncodeDefault(EncodeDefault.Mode.NEVER) val lastPositionMs: Long = 0,
)

/** 收藏夹 / 最近播放 / 已下载 / 听歌统计，全部存一个 JSON 文件，写入做了防抖 */
class LibraryRepo(context: Context, private val scope: CoroutineScope) {
    companion object {
        const val LIKED_ID = "liked"
    }

    private val file = File(context.filesDir, "library.json")
    val playbackQueue = PlaybackQueueStore(context, scope)
    private var unmigratedQueue: PlaybackQueueSnapshot? = null
    private val _data = MutableStateFlow(LibraryData())
    val data: StateFlow<LibraryData> = _data.asStateFlow()

    private val _liked = MutableStateFlow<Set<String>>(emptySet())
    val likedKeys: StateFlow<Set<String>> = _liked.asStateFlow()

    private val _downloadedKeys = MutableStateFlow<Set<String>>(emptySet())
    val downloadedKeys: StateFlow<Set<String>> = _downloadedKeys.asStateFlow()

    @Volatile var loaded = false
        private set

    private var saveJob: Job? = null
    private val writeLock = Any()

    /** 第一梯队加载：本地数据，几毫秒到几十毫秒 */
    suspend fun load() = withContext(Dispatchers.IO) {
        synchronized(writeLock) {
            val disk = runCatching {
                AppJson.decodeFromString(LibraryData.serializer(), file.readText())
            }.getOrNull()
            val legacy = disk?.let { PlaybackQueueSnapshot(it.lastQueue, it.lastIndex, it.lastPositionMs) }
                ?: PlaybackQueueSnapshot()
            if (!playbackQueue.load(legacy)) unmigratedQueue = legacy
            if (disk != null) {
                val playlists = if (disk.playlists.none { it.id == LIKED_ID }) {
                    listOf(UserPlaylist(LIKED_ID, "我喜欢的音乐")) + disk.playlists
                } else disk.playlists
                synchronized(lock) {
                    set(disk.copy(playlists = playlists, lastQueue = emptyList(), lastIndex = 0, lastPositionMs = 0), save = false)
                }
            }
            loaded = true
        }
    }

    private fun set(d: LibraryData, save: Boolean = true) {
        val previous = _data.value
        if (d == previous) return
        _data.value = d
        if (d.playlists !== previous.playlists) {
            _liked.value = d.playlists.firstOrNull { it.id == LIKED_ID }?.songs?.map { it.key }?.toHashSet() ?: emptySet()
        }
        if (d.downloads !== previous.downloads) _downloadedKeys.value = d.downloads.map { it.song.key }.toHashSet()
        if (save) scheduleSave()
    }

    private val lock = Any()

    private fun mutate(block: (LibraryData) -> LibraryData) = synchronized(lock) { set(block(_data.value)) }

    private fun scheduleSave() {
        saveJob?.cancel()
        saveJob = scope.launch(Dispatchers.IO) {
            delay(600)
            synchronized(writeLock) {
                ensureActive()
                runCatching { write(_data.value) }
                    .onFailure { Log.e("LibraryRepo", "Could not save library", it) }
            }
        }
    }

    private fun write(data: LibraryData, beforeCommit: () -> Unit = {}) {
        if (playbackQueue.hasPersisted) unmigratedQueue = null
        val disk = unmigratedQueue?.let {
            data.copy(lastQueue = it.songs, lastIndex = it.index, lastPositionMs = it.positionMs)
        } ?: data
        file.writeTextAtomically(AppJson.encodeToString(LibraryData.serializer(), disk), beforeCommit)
    }

    fun playlist(id: String): UserPlaylist? = _data.value.playlists.firstOrNull { it.id == id }

    fun isLiked(song: Song) = song.key in _liked.value

    fun toggleLike(song: Song): Boolean {
        val liked = isLiked(song)
        if (liked) removeFromPlaylist(LIKED_ID, listOf(song.key)) else addToPlaylist(LIKED_ID, listOf(song))
        return !liked
    }

    fun createPlaylist(name: String, desc: String = "", songs: List<Song> = emptyList(), cover: String? = null, from: String = ""): String {
        val id = UUID.randomUUID().toString()
        mutate { d -> d.copy(playlists = d.playlists + UserPlaylist(id, name.ifBlank { "新建收藏夹" }, desc, cover, songs.distinctBy { it.key }, importedFrom = from)) }
        return id
    }

    fun renamePlaylist(id: String, name: String, desc: String) = mutate { d ->
        d.copy(playlists = d.playlists.map { if (it.id == id) it.copy(name = name, desc = desc) else it })
    }

    fun deletePlaylist(id: String) {
        if (id == LIKED_ID) return
        mutate { d -> d.copy(playlists = d.playlists.filter { it.id != id }) }
    }

    fun addToPlaylist(id: String, songs: List<Song>) = mutate { d ->
        d.copy(playlists = d.playlists.map { p ->
            if (p.id != id) p else {
                val existing = p.songs.map { it.key }.toHashSet()
                // 新加的歌放最前面，和主流 App 一致
                p.copy(songs = songs.filter { it.key !in existing }.distinctBy { it.key } + p.songs)
            }
        })
    }

    fun removeFromPlaylist(id: String, keys: List<String>) = mutate { d ->
        val set = keys.toHashSet()
        d.copy(playlists = d.playlists.map { p -> if (p.id == id) p.copy(songs = p.songs.filter { it.key !in set }) else p })
    }

    fun addRecent(song: Song) = mutate { d ->
        d.copy(
            recent = (listOf(song) + d.recent.filter { it.key != song.key }).take(300),
            playCount = d.playCount + (song.key to (d.playCount[song.key] ?: 0) + 1),
        )
    }

    fun clearRecent() = mutate { it.copy(recent = emptyList()) }

    fun addListen(ms: Long) = mutate { it.copy(listenMs = it.listenMs + ms) }

    fun download(key: String): DownloadedSong? = _data.value.downloads.firstOrNull { it.song.key == key }

    /** 由下载线程调用。新记录落盘成功后才允许调用方删除旧文件。 */
    suspend fun addDownload(download: DownloadedSong): DownloadedSong? {
        val context = currentCoroutineContext()
        return synchronized(writeLock) {
            context.ensureActive()
            fun LibraryData.withDownload() = copy(
                downloads = listOf(download) + downloads.filter { it.song.key != download.song.key },
            )
            val original = _data.value
            val persisted = original.withDownload()
            write(persisted) { context.ensureActive() }
            synchronized(lock) {
                val current = _data.value
                val previous = current.downloads.firstOrNull { it.song.key == download.song.key }
                if (current === original) {
                    set(persisted, save = false)
                    saveJob?.cancel()
                } else {
                    // 序列化和写盘期间允许 UI 修改收藏，发布下载记录时保留这些改动。
                    set(current.withDownload())
                }
                previous
            }
        }
    }

    fun removeDownload(item: DownloadedSong) = mutate { d ->
        d.copy(downloads = d.downloads.filterNot { it.song.key == item.song.key && it.uri == item.uri })
    }

    /** 用于每日推荐：收藏 + 自建收藏夹 + 最近常听 */
    fun tasteSeeds(): List<Song> {
        val d = _data.value
        val fromPlaylists = d.playlists.flatMap { it.songs }
        val frequent = d.recent.sortedByDescending { d.playCount[it.key] ?: 0 }.take(50)
        return (fromPlaylists + frequent).distinctBy { it.key }
    }
}
