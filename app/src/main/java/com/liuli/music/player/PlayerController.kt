package com.liuli.music.player

import android.content.ComponentName
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.SystemClock
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import coil.imageLoader
import coil.request.ImageRequest
import com.google.common.util.concurrent.ListenableFuture
import com.liuli.music.data.LibraryRepo
import com.liuli.music.data.LyricRepo
import com.liuli.music.data.PlaybackQueueSnapshot
import com.liuli.music.data.Quality
import com.liuli.music.data.RepeatMode
import com.liuli.music.data.SettingsRepo
import com.liuli.music.data.Song
import com.liuli.music.data.sizedCover
import com.liuli.music.data.source.SourceManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/** UI 和播放器之间的桥：把 ExoPlayer 的状态整理成 StateFlow，并负责定时关闭、淡入淡出、听歌统计等 */
class PlayerController(
    private val context: Context,
    private val engine: PlayerEngine,
    private val library: LibraryRepo,
    private val settings: SettingsRepo,
    private val lyrics: LyricRepo,
    private val sources: SourceManager,
    private val scope: CoroutineScope,
) {
    val player get() = engine.player

    private val _current = MutableStateFlow<Song?>(null)
    val current: StateFlow<Song?> = _current.asStateFlow()

    private val _queue = MutableStateFlow<List<Song>>(emptyList())
    val queue: StateFlow<List<Song>> = _queue.asStateFlow()

    private val _index = MutableStateFlow(-1)
    val index: StateFlow<Int> = _index.asStateFlow()

    private val _playing = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _playing.asStateFlow()

    private val _buffering = MutableStateFlow(false)
    val buffering: StateFlow<Boolean> = _buffering.asStateFlow()

    private val _duration = MutableStateFlow(0L)
    val duration: StateFlow<Long> = _duration.asStateFlow()

    private val _repeat = MutableStateFlow(settings.value.repeatMode)
    val repeat: StateFlow<RepeatMode> = _repeat.asStateFlow()

    private val _speed = MutableStateFlow(1f)
    val speed: StateFlow<Float> = _speed.asStateFlow()

    /** 定时关闭剩余毫秒；null 表示未开启 */
    private val _sleepLeft = MutableStateFlow<Long?>(null)
    val sleepLeft: StateFlow<Long?> = _sleepLeft.asStateFlow()
    private val _sleepAfterSong = MutableStateFlow(false)
    val sleepAfterSong: StateFlow<Boolean> = _sleepAfterSong.asStateFlow()

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val events: SharedFlow<String> = _events

    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var sleepJob: Job? = null
    private var fadeJob: Job? = null
    private var errorStreak = 0
    private var prefetchedItem: MediaItem? = null
    private var lastQueueSaveMs = 0L
    private var listeningSinceMs: Long? = null
    private var unreportedListenMs = 0L
    private var lastQueue = emptyList<Song>()
    private var lastIndex = -1

    val position: Long get() = player.currentPosition

    private val listener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _playing.value = isPlaying
            if (isPlaying) {
                recordRecent()
                val now = SystemClock.elapsedRealtime()
                lastQueueSaveMs = now
                listeningSinceMs = now
            } else {
                captureListening(SystemClock.elapsedRealtime())
                listeningSinceMs = null
            }
        }

        override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
            if (_sleepAfterSong.value && reason == Player.PLAY_WHEN_READY_CHANGE_REASON_END_OF_MEDIA_ITEM) {
                cancelSleep()
            }
        }

        override fun onPlaybackStateChanged(state: Int) {
            _buffering.value = state == Player.STATE_BUFFERING
            if (state == Player.STATE_READY) {
                _duration.value = player.duration.coerceAtLeast(0)
                errorStreak = 0
            }
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            syncCurrent()
            prefetchedItem = null
            val song = _current.value
            lyrics.load(song)
            if (song == null) {
                lastRecorded = null
                return
            }
            preloadCover(song)
            if (player.isPlaying) recordRecent()
            val skip = settings.value.skipIntroSec
            // 只在自动切歌 / 手动切歌时跳片头，恢复上次进度时不跳
            val switched = reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO || reason == Player.MEDIA_ITEM_TRANSITION_REASON_SEEK
            if (skip > 0 && switched) player.seekTo(skip * 1000L)
            if (_sleepAfterSong.value && reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO) {
                player.pause()
                cancelSleep()
            }
        }

        override fun onTimelineChanged(timeline: androidx.media3.common.Timeline, reason: Int) {
            if (reason == Player.TIMELINE_CHANGE_REASON_PLAYLIST_CHANGED) syncQueue()
            else _duration.value = player.duration.coerceAtLeast(0)
        }

        override fun onEvents(player: Player, events: Player.Events) {
            val songs = _queue.value
            val index = player.currentMediaItemIndex
            val paused = events.contains(Player.EVENT_PLAY_WHEN_READY_CHANGED) && !player.playWhenReady
            if (paused) reportListening()
            if (songs !== lastQueue || index != lastIndex || paused ||
                events.contains(Player.EVENT_MEDIA_ITEM_TRANSITION)
            ) {
                saveQueueSoon()
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            val song = _current.value
            // 解析失败已做负缓存。实际音频请求失败时才刷新地址。
            if (!error.isNoPlayableUrl()) {
                song?.let { sources.invalidate(it) }
            }
            _events.tryEmit("《${song?.title ?: "歌曲"}》播放失败：${error.cause?.message ?: error.errorCodeName}")
            errorStreak++
            if (settings.value.autoNextOnError && errorStreak < 4 && player.hasNextMediaItem()) {
                player.seekToNextMediaItem()
                player.prepare()
                player.play()
            }
        }
    }

    init {
        player.addListener(listener)
        applyRepeat(_repeat.value)
        if (settings.value.rememberSpeed) setSpeed(settings.value.speed)
        player.setHandleAudioBecomingNoisy(settings.value.pauseOnUnplug)
        applyEq()
        // 绑定 MediaSessionService，后台播放、通知栏、锁屏控制由它负责
        val token = SessionToken(context, ComponentName(context, PlaybackService::class.java))
        controllerFuture = MediaController.Builder(context, token).buildAsync()
        ProcessLifecycleOwner.get().lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onStop(owner: LifecycleOwner) {
                captureListening(SystemClock.elapsedRealtime())
                reportListening()
                saveQueueSoon()
            }
        })
        startTicker()
    }

    fun applyEq() {
        val s = settings.value
        engine.eq.update(s.eqEnabled, s.eqGains, s.eqPreamp)
    }

    fun applyUnplug() = player.setHandleAudioBecomingNoisy(settings.value.pauseOnUnplug)

    private var lastRecorded: String? = null

    /** 真正开始播放时才记入“最近播放”，冷启动恢复队列不算 */
    private fun recordRecent() {
        val song = player.currentMediaItem?.song() ?: return
        if (song.key == lastRecorded) return
        lastRecorded = song.key
        library.addRecent(song)
    }

    private fun syncCurrent() {
        _index.value = if (player.mediaItemCount == 0) -1 else player.currentMediaItemIndex
        val s = player.currentMediaItem?.song()
        _current.value = if (s != null && s.coverUrl.isNullOrBlank()) {
            sources.cachedCover(s.key)?.let { s.copy(coverUrl = it) } ?: s
        } else {
            s
        }
        _duration.value = player.duration.coerceAtLeast(0)
    }

    /** 封面与音频同权高优预载：切歌/起播/预缓存下一首时立即补全封面地址并预热 Coil 内存与磁盘缓存 */
    private fun preloadCover(song: Song, prefetchOnly: Boolean = false) {
        scope.launch(Dispatchers.IO) {
            val resolved = song.coverUrl?.takeIf { it.isNotBlank() } ?: sources.cover(song)
            if (!resolved.isNullOrBlank()) {
                if (!prefetchOnly && song.coverUrl.isNullOrBlank()) {
                    _current.update { cur ->
                        if (cur != null && cur.key == song.key && cur.coverUrl != resolved) cur.copy(coverUrl = resolved) else cur
                    }
                }
                val loader = context.imageLoader
                for (px in intArrayOf(150, 500, 800)) {
                    val u = sizedCover(resolved, px) ?: continue
                    loader.enqueue(ImageRequest.Builder(context).data(u).build())
                }
                sizedCover(resolved, 100)?.let { u ->
                    loader.enqueue(ImageRequest.Builder(context).data(u).size(48).build())
                }
            }
        }
    }

    private fun syncQueue() {
        val list = ArrayList<Song>(player.mediaItemCount)
        for (i in 0 until player.mediaItemCount) player.getMediaItemAt(i).song()?.let(list::add)
        _queue.value = list
        syncCurrent()
    }

    /** 当前真正会用于请求在线播放地址的目标音质（含省流模式降级） */
    fun quality(): Quality {
        val s = settings.value
        if (s.lowDataMode && isMetered()) return Quality.STANDARD
        return s.playQuality
    }

    private fun isMetered(): Boolean {
        val cm = context.getSystemService(ConnectivityManager::class.java) ?: return false
        val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return false
        return !caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
    }

    // ---------------- 播放控制 ----------------

    fun playList(songs: List<Song>, start: Int = 0) {
        if (songs.isEmpty()) return
        val startIdx = start.coerceIn(0, songs.lastIndex)
        val q = quality()
        val items = songs.map { engine.mediaItem(it, q) }
        player.setMediaItems(items, startIdx, 0)
        player.prepare()
        fadePlay()
    }

    fun playListWithMode(songs: List<Song>, shuffle: Boolean) {
        if (songs.isEmpty()) return
        val mode = if (shuffle) RepeatMode.SHUFFLE else RepeatMode.LIST
        applyRepeat(mode)
        settings.update { it.copy(repeatMode = mode) }
        playList(songs, if (shuffle) songs.indices.random() else 0)
    }

    /** 搜索结果点一首：插到当前歌曲后面并立即播放，不打乱已有队列 */
    fun playNow(song: Song) {
        val existing = _queue.value.indexOfFirst { it.key == song.key }
        if (existing >= 0) {
            player.seekTo(existing, 0)
        } else {
            val at = if (player.mediaItemCount == 0) 0 else player.currentMediaItemIndex + 1
            player.addMediaItem(at, engine.mediaItem(song, quality()))
            player.seekTo(at, 0)
        }
        if (player.playbackState == Player.STATE_IDLE) player.prepare()
        fadePlay()
    }

    fun playNext(song: Song) {
        val existing = _queue.value.indexOfFirst { it.key == song.key }
        if (existing >= 0 && existing != player.currentMediaItemIndex) player.removeMediaItem(existing)
        val at = if (player.mediaItemCount == 0) 0 else player.currentMediaItemIndex + 1
        player.addMediaItem(at, engine.mediaItem(song, quality()))
        if (player.mediaItemCount == 1) {
            player.prepare()
            fadePlay()
        }
    }

    fun addToQueue(songs: List<Song>) {
        val keys = _queue.value.map { it.key }.toHashSet()
        val q = quality()
        val items = songs.filter { keys.add(it.key) }.map { engine.mediaItem(it, q) }
        if (items.isEmpty()) return
        player.addMediaItems(items)
        if (player.playbackState == Player.STATE_IDLE && player.mediaItemCount == items.size) player.prepare()
    }

    fun playAt(index: Int) {
        if (index !in 0 until player.mediaItemCount) return
        player.seekTo(index, 0)
        if (player.playbackState == Player.STATE_IDLE) player.prepare()
        fadePlay()
    }

    fun removeAt(index: Int) = player.removeMediaItem(index)

    fun clearQueue() {
        player.stop()
        player.clearMediaItems()
    }

    fun toggle() {
        if (player.playWhenReady) fadePause() else {
            if (player.playbackState == Player.STATE_IDLE) player.prepare()
            if (player.playbackState == Player.STATE_ENDED) player.seekTo(0)
            fadePlay()
        }
    }

    fun next() {
        if (player.hasNextMediaItem()) player.seekToNextMediaItem() else if (player.mediaItemCount > 0) player.seekTo(0, 0)
        if (!player.isPlaying) fadePlay()
    }

    fun prev() {
        if (player.currentPosition > 5000 || !player.hasPreviousMediaItem()) player.seekTo(0) else player.seekToPreviousMediaItem()
    }

    fun seekTo(ms: Long) = player.seekTo(ms)

    fun setSpeed(speed: Float) {
        _speed.value = speed
        player.playbackParameters = PlaybackParameters(speed)
        if (settings.value.rememberSpeed) settings.update { it.copy(speed = speed) }
    }

    fun cycleRepeat() {
        val next = RepeatMode.entries[(_repeat.value.ordinal + 1) % RepeatMode.entries.size]
        applyRepeat(next)
        settings.update { it.copy(repeatMode = next) }
        _events.tryEmit(next.label)
    }

    private fun applyRepeat(mode: RepeatMode) {
        _repeat.value = mode
        when (mode) {
            RepeatMode.LIST -> {
                player.repeatMode = Player.REPEAT_MODE_ALL
                player.shuffleModeEnabled = false
            }
            RepeatMode.ONE -> {
                player.repeatMode = Player.REPEAT_MODE_ONE
                player.shuffleModeEnabled = false
            }
            RepeatMode.SHUFFLE -> {
                player.repeatMode = Player.REPEAT_MODE_ALL
                player.shuffleModeEnabled = true
            }
        }
    }

    // ---------------- 淡入淡出 ----------------

    private fun fadePlay() {
        fadeJob?.cancel()
        if (!settings.value.fadeInOut) {
            player.volume = 1f
            player.play()
            return
        }
        player.volume = 0f
        player.play()
        fadeJob = scope.launch {
            for (i in 1..10) {
                delay(40)
                player.volume = i / 10f
            }
        }
    }

    private fun fadePause() {
        fadeJob?.cancel()
        if (!settings.value.fadeInOut) {
            player.pause()
            return
        }
        fadeJob = scope.launch {
            val start = player.volume
            for (i in 9 downTo 0) {
                player.volume = start * i / 10f
                delay(30)
            }
            player.pause()
            player.volume = 1f
        }
    }

    // ---------------- 定时关闭 ----------------

    fun startSleep(minutes: Int, afterSong: Boolean) {
        cancelSleep()
        val end = SystemClock.elapsedRealtime() + minutes * 60_000L
        sleepJob = scope.launch {
            while (isActive) {
                val left = end - SystemClock.elapsedRealtime()
                if (left <= 0) break
                _sleepLeft.value = left
                delay(1000)
            }
            _sleepLeft.value = 0
            if (afterSong && player.isPlaying) {
                // 等这首播完再停
                _sleepAfterSong.value = true
                player.pauseAtEndOfMediaItems = true
            } else {
                fadePause()
                cancelSleep()
            }
        }
        _events.tryEmit(if (afterSong) "$minutes 分钟后，播完当前歌曲停止" else "$minutes 分钟后停止播放")
    }

    fun cancelSleep() {
        sleepJob?.cancel()
        sleepJob = null
        _sleepLeft.value = null
        _sleepAfterSong.value = false
        player.pauseAtEndOfMediaItems = false
    }

    // ---------------- 心跳：听歌统计 / 预缓存下一首 / 保存进度 ----------------

    private fun startTicker() = scope.launch {
        isPlaying.collectLatest { playing ->
            if (!playing) return@collectLatest
            while (isActive) {
                delay(1000)
                val now = SystemClock.elapsedRealtime()
                captureListening(now)
                if (unreportedListenMs >= 60_000) reportListening()
                if (now - lastQueueSaveMs >= 15_000) saveQueueSoon()

                val nextIndex = player.nextMediaItemIndex
                val duration = player.duration
                if (duration > 0 && player.currentPosition > duration * 0.6 &&
                    nextIndex in 0 until player.mediaItemCount && nextIndex != player.currentMediaItemIndex
                ) {
                    val item = player.getMediaItemAt(nextIndex)
                    if (item != prefetchedItem) {
                        prefetchedItem = item
                        item.song()?.let { preloadCover(it, prefetchOnly = true) }
                        scope.launch(Dispatchers.IO) { engine.prefetch(item) }
                    }
                }
            }
        }
    }

    private fun captureListening(now: Long) {
        val since = listeningSinceMs ?: return
        unreportedListenMs += now - since
        listeningSinceMs = now
    }

    private fun reportListening() {
        if (unreportedListenMs == 0L) return
        library.addListen(unreportedListenMs)
        unreportedListenMs = 0
    }

    private fun saveQueueSoon() {
        val songs = _queue.value
        val index = player.currentMediaItemIndex
        lastQueue = songs
        lastIndex = index
        lastQueueSaveMs = SystemClock.elapsedRealtime()
        val snapshot = if (songs.isEmpty()) {
            PlaybackQueueSnapshot()
        } else {
            val selected = index.coerceIn(songs.indices)
            // 保持原来的 500 首持久化上限，确保长队列也能恢复到当前曲目。
            val start = if (selected >= 500) (selected - 250).coerceAtMost(songs.size - 500) else 0
            val savedSongs = songs.subList(start, (start + 500).coerceAtMost(songs.size))
            PlaybackQueueSnapshot(savedSongs, selected - start, player.currentPosition.coerceAtLeast(0))
        }
        library.playbackQueue.save(snapshot)
    }

    /** 冷启动时恢复上次的播放队列，等用户点播放才解析音频地址。 */
    fun restoreLastQueue() {
        if (player.mediaItemCount > 0) return
        val saved = library.playbackQueue.restored
        if (saved.songs.isEmpty()) return
        val q = quality()
        player.setMediaItems(
            saved.songs.map { engine.mediaItem(it, q) },
            saved.index.coerceIn(saved.songs.indices),
            saved.positionMs.coerceAtLeast(0),
        )
    }

    fun emit(msg: String) {
        _events.tryEmit(msg)
    }
}
