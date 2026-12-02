package com.liuli.music.player

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.net.wifi.WifiManager
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.media3.common.Player
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.liuli.music.AppGraph
import com.liuli.music.ui.LockScreenActivity
import com.liuli.music.ui.MainActivity
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * 后台播放与防系统杀保活服务：
 * - Media3 自动维护前台媒体通知、蓝牙/耳机线控与系统媒体控制；
 * - 开启「后台防杀保护」时，播放期间自动持有部分唤醒锁 (PARTIAL_WAKE_LOCK) 与 Wi-Fi 锁，
 *   并在划掉后台任务卡片时维持播放不被系统误杀；暂停/空闲时立刻释放锁以节省电量；
 * - 开启「锁屏歌词显示」时，息屏且正在播放音乐自动拉起主题风格锁屏歌词页。
 */
class PlaybackService : MediaSessionService() {
    private var session: MediaSession? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var wifiLock: WifiManager.WifiLock? = null
    private var screenReceiver: BroadcastReceiver? = null
    private var settingsJob: Job? = null

    private val playerListener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) {
            if (events.containsAny(
                    Player.EVENT_IS_PLAYING_CHANGED,
                    Player.EVENT_PLAY_WHEN_READY_CHANGED,
                    Player.EVENT_PLAYBACK_STATE_CHANGED,
                    Player.EVENT_PLAYBACK_SUPPRESSION_REASON_CHANGED,
                )
            ) updateLocks(player)
        }
    }

    override fun onCreate() {
        super.onCreate()
        val intent = Intent(this, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
            .putExtra(MainActivity.EXTRA_OPEN_PLAYER, true)
        val pending = PendingIntent.getActivity(
            this, 0, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val player = AppGraph.engine.player
        player.addListener(playerListener)
        session = MediaSession.Builder(this, player)
            .setSessionActivity(pending)
            .build()
        initLocks()
        settingsJob = AppGraph.scope.launch {
            AppGraph.settings.state.map { it.keepAliveEnabled }.distinctUntilChanged().collect {
                updateLocks(player)
            }
        }
        registerScreenReceiver()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        return if (AppGraph.settings.value.keepAliveEnabled) START_STICKY else START_NOT_STICKY
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = session

    override fun onTaskRemoved(rootIntent: Intent?) {
        val p = session?.player
        val keepAlive = AppGraph.settings.value.keepAliveEnabled
        // 开启防杀且正在播放时保持后台服务存活；未在播放或关闭防杀则正常回收
        if (p == null || !p.playWhenReady || p.mediaItemCount == 0 || !keepAlive) {
            if (!keepAlive) p?.pause()
            releaseLocks()
            stopSelf()
        }
    }

    override fun onDestroy() {
        settingsJob?.cancel()
        settingsJob = null
        session?.player?.removeListener(playerListener)
        unregisterScreenReceiver()
        releaseLocks()
        session?.release()
        session = null
        super.onDestroy()
    }

    private fun initLocks() {
        runCatching {
            val pm = getSystemService(Context.POWER_SERVICE) as? PowerManager
            wakeLock = pm?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "liuli:PlaybackKeepAlive")?.apply {
                setReferenceCounted(false)
            }
        }
        runCatching {
            val wm = applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
            @Suppress("DEPRECATION")
            val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                WifiManager.WIFI_MODE_FULL_LOW_LATENCY
            } else {
                WifiManager.WIFI_MODE_FULL_HIGH_PERF
            }
            wifiLock = wm?.createWifiLock(mode, "liuli:WifiKeepAlive")?.apply {
                setReferenceCounted(false)
            }
        }
    }

    @SuppressLint("WakelockTimeout")
    private fun updateLocks(player: Player) {
        val playing = player.isPlaying || (player.playWhenReady &&
            player.playbackState == Player.STATE_BUFFERING &&
            player.playbackSuppressionReason == Player.PLAYBACK_SUPPRESSION_REASON_NONE)
        val keepAlive = AppGraph.settings.value.keepAliveEnabled
        if (playing && keepAlive) {
            runCatching { if (wakeLock?.isHeld == false) wakeLock?.acquire() }
            runCatching { if (wifiLock?.isHeld == false) wifiLock?.acquire() }
        } else {
            releaseLocks()
        }
    }

    private fun releaseLocks() {
        runCatching { if (wakeLock?.isHeld == true) wakeLock?.release() }
        runCatching { if (wifiLock?.isHeld == true) wifiLock?.release() }
    }

    private fun registerScreenReceiver() {
        if (screenReceiver != null) return
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                if (intent?.action != Intent.ACTION_SCREEN_OFF) return
                val cfg = AppGraph.settings.value
                val p = session?.player ?: return
                if (!cfg.lockScreenLyrics) return
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && !Settings.canDrawOverlays(this@PlaybackService)) return
                if (!p.isPlaying && !p.playWhenReady) return
                if (p.currentMediaItem == null) return
                runCatching {
                    val launch = Intent(this@PlaybackService, LockScreenActivity::class.java).apply {
                        addFlags(
                            Intent.FLAG_ACTIVITY_NEW_TASK or
                                Intent.FLAG_ACTIVITY_SINGLE_TOP or
                                Intent.FLAG_ACTIVITY_NO_ANIMATION,
                        )
                    }
                    startActivity(launch)
                }
            }
        }
        val filter = IntentFilter(Intent.ACTION_SCREEN_OFF)
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
            } else {
                @Suppress("DEPRECATION")
                registerReceiver(receiver, filter)
            }
            screenReceiver = receiver
        }
    }

    private fun unregisterScreenReceiver() {
        screenReceiver?.let { r -> runCatching { unregisterReceiver(r) } }
        screenReceiver = null
    }

    companion object {
        fun isIgnoringBatteryOptimizations(ctx: Context): Boolean {
            val pm = ctx.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return false
            return pm.isIgnoringBatteryOptimizations(ctx.packageName)
        }

        @SuppressLint("BatteryLife")
        fun requestIgnoreBatteryOptimizations(ctx: Context) {
            val ok = runCatching {
                val i = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                    data = Uri.parse("package:${ctx.packageName}")
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                ctx.startActivity(i)
            }.isSuccess
            if (!ok) openAppSettings(ctx)
        }

        fun openAppSettings(ctx: Context) {
            runCatching {
                val i = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                    data = Uri.parse("package:${ctx.packageName}")
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                ctx.startActivity(i)
            }
        }
    }
}
