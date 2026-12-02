package com.liuli.music.player

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.net.Uri
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import com.liuli.music.data.LyricRepo
import com.liuli.music.data.LyricState
import com.liuli.music.data.Song
import com.liuli.music.data.SettingsRepo
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * 桌面歌词（悬浮窗）。App 切到后台且有歌时显示；
 * 锁定后整条歌词不再接收触摸（点击会穿透到下面的桌面 / 其它 App），回到 App 里解锁。
 */
class DesktopLyrics(
    private val context: Context,
    private val controller: PlayerController,
    private val lyrics: LyricRepo,
    private val settings: SettingsRepo,
    private val scope: CoroutineScope,
) {
    companion object {
        val colors = listOf(0xFFFF8FB8.toInt(), 0xFF7CC8FF.toInt(), 0xFF7FE0B8.toInt(), 0xFFFFC56B.toInt(), 0xFFC4A8FF.toInt(), Color.WHITE)

        fun canDraw(context: Context) = Settings.canDrawOverlays(context)

        fun permissionIntent(context: Context) = Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}"),
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    private val wm = context.getSystemService(WindowManager::class.java)
    private var root: FrameLayout? = null
    private var line1: TextView? = null
    private var line2: TextView? = null
    private var params: WindowManager.LayoutParams? = null
    private var tickJob: Job? = null
    @Volatile private var inBackground = false

    fun start() {
        ProcessLifecycleOwner.get().lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onStart(owner: LifecycleOwner) {
                inBackground = false
                refresh()
            }

            override fun onStop(owner: LifecycleOwner) {
                inBackground = true
                refresh()
            }
        })
        scope.launch {
            combine(settings.state, controller.current) { s, song ->
                Triple(s.desktopLyrics, s.desktopLyricsLocked, s.desktopLyricsColor to (song != null))
            }.distinctUntilChanged().collect { refresh() }
        }
    }

    private fun refresh() {
        val s = settings.value
        val shouldShow = s.desktopLyrics && inBackground && controller.current.value != null && canDraw(context)
        if (shouldShow) show() else hide()
        root?.let { applyLock(s.desktopLyricsLocked) }
        line1?.setTextColor(colors.getOrElse(s.desktopLyricsColor) { Color.WHITE })
    }

    private fun dp(v: Float) = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, context.resources.displayMetrics)

    @SuppressLint("ClickableViewAccessibility")
    private fun show() {
        if (root != null) return
        val s = settings.value
        val container = FrameLayout(context)
        // 纯透明：不画任何背景，只保留歌词文字 + 描边阴影
        val card = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(18f).toInt(), dp(8f).toInt(), dp(18f).toInt(), dp(8f).toInt())
            background = null
        }
        val t1 = TextView(context).apply {
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 19f)
            setTextColor(colors.getOrElse(s.desktopLyricsColor) { Color.WHITE })
            setShadowLayer(6f, 0f, 1f, 0xAA000000.toInt())
            gravity = Gravity.CENTER
            maxLines = 2
        }
        val t2 = TextView(context).apply {
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            setTextColor(0xCCFFFFFF.toInt())
            setShadowLayer(5f, 0f, 1f, 0xAA000000.toInt())
            gravity = Gravity.CENTER
            maxLines = 1
        }
        card.addView(t1)
        card.addView(t2)
        container.addView(card, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT))

        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            y = s.desktopLyricsY
            horizontalMargin = 0.04f
        }

        // 未锁定时可上下拖动
        var downY = 0f
        var startY = 0
        container.setOnTouchListener { _, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downY = e.rawY
                    startY = lp.y
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    lp.y = (startY + (e.rawY - downY)).toInt().coerceAtLeast(0)
                    runCatching { wm.updateViewLayout(container, lp) }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (abs(e.rawY - downY) > 4) settings.update { it.copy(desktopLyricsY = lp.y) }
                    true
                }
                else -> false
            }
        }

        runCatching { wm.addView(container, lp) }.onFailure { return }
        root = container
        line1 = t1
        line2 = t2
        params = lp
        applyLock(s.desktopLyricsLocked)
        tickJob = scope.launch {
            var lastIdx = -2
            var lastState: LyricState? = null
            var lastSong: Song? = null
            var lastTranslation = false
            while (isActive) {
                val st = lyrics.state.value
                val song = controller.current.value
                val idx = st.indexAt(controller.position)
                val showTranslation = settings.value.showTranslation
                if (idx != lastIdx || st !== lastState || song !== lastSong || showTranslation != lastTranslation) {
                    lastIdx = idx
                    lastState = st
                    lastSong = song
                    lastTranslation = showTranslation
                    val cur = st.lines.getOrNull(idx)
                    val text1 = when {
                        st.loading -> "歌词加载中…"
                        st.lines.isEmpty() || st.plainText -> "${song?.title ?: ""} - ${song?.artist ?: ""}"
                        cur == null -> song?.title ?: ""
                        else -> cur.text
                    }
                    val text2 = when {
                        cur?.trans != null && showTranslation -> cur.trans
                        else -> st.lines.getOrNull(idx + 1)?.text ?: ""
                    }
                    t1.text = text1
                    t2.text = text2
                }
                delay(200)
            }
        }
    }

    private fun applyLock(locked: Boolean) {
        val r = root ?: return
        val lp = params ?: return
        val flags = if (locked) {
            lp.flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        } else {
            lp.flags and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE.inv()
        }
        if (flags != lp.flags) {
            lp.flags = flags
            runCatching { wm.updateViewLayout(r, lp) }
        }
    }

    private fun hide() {
        tickJob?.cancel()
        tickJob = null
        root?.let { runCatching { wm.removeView(it) } }
        root = null
        line1 = null
        line2 = null
        params = null
    }
}
