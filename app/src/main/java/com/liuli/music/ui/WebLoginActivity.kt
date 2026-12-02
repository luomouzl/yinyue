package com.liuli.music.ui

import android.annotation.SuppressLint
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.ComponentActivity
import com.liuli.music.AppGraph
import com.liuli.music.data.hasLoginMarker

/**
 * 在 App 内打开音乐平台的官方登录页，支持平台自己的短信验证码 / 扫码登录。
 * 登录成功后由用户点「保存登录」，把 WebView 的 Cookie 写入现有账号池。
 */
class WebLoginActivity : ComponentActivity() {

    private data class LoginConfig(
        val label: String,
        val url: String,
        val cookieUrl: String,
    )

    private val configs = mapOf(
        "netease" to LoginConfig("网易云音乐", "https://music.163.com/login?targetUrl=%2F", "https://music.163.com"),
        "qq" to LoginConfig("QQ音乐", "https://y.qq.com/portal/profile.html", "https://y.qq.com"),
        "kugou" to LoginConfig("酷狗音乐", "https://www.kugou.com/", "https://www.kugou.com"),
        "kuwo" to LoginConfig("酷我音乐", "https://www.kuwo.cn/", "https://www.kuwo.cn"),
        "bilibili" to LoginConfig("B站", "https://passport.bilibili.com/login", "https://www.bilibili.com"),
    )

    private lateinit var web: WebView
    private lateinit var platform: String
    private lateinit var cfg: LoginConfig

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        platform = intent.getStringExtra("platform") ?: "netease"
        cfg = configs[platform] ?: configs.getValue("netease")

        CookieManager.getInstance().setAcceptCookie(true)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.WHITE)
        }

        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(8), dp(6), dp(8), dp(6))
            setBackgroundColor(Color.rgb(255, 246, 231))
        }

        val close = TextView(this).apply {
            text = "关闭"
            textSize = 14f
            setTextColor(Color.rgb(120, 82, 48))
            setPadding(dp(10), dp(8), dp(10), dp(8))
            setOnClickListener { finish() }
        }
        bar.addView(close, LinearLayout.LayoutParams(dp(54), dp(44)))

        val title = TextView(this).apply {
            text = "${cfg.label} · 验证码登录"
            textSize = 16f
            gravity = Gravity.CENTER
            setTextColor(Color.rgb(74, 45, 24))
        }
        bar.addView(title, LinearLayout.LayoutParams(0, dp(44), 1f))

        val save = Button(this).apply {
            text = "保存登录"
            textSize = 12f
            setOnClickListener { saveCookie() }
        }
        bar.addView(save, LinearLayout.LayoutParams(dp(88), dp(44)))
        root.addView(bar, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(56)))

        web = WebView(this)
        CookieManager.getInstance().setAcceptThirdPartyCookies(web, true)
        web.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            databaseEnabled = true
            mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
            allowFileAccess = false
            allowContentAccess = false
            userAgentString = userAgentString + " LiuliMusic/1.0"
        }
        web.webViewClient = WebViewClient()
        web.webChromeClient = WebChromeClient()
        root.addView(web, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))

        setContentView(root)
        web.loadUrl(cfg.url)
    }

    private fun saveCookie() {
        CookieManager.getInstance().flush()
        val cookie = CookieManager.getInstance().getCookie(cfg.cookieUrl)
            .orEmpty()
            .trim()
        if (cookie.isBlank() || !cookie.contains('=')) {
            Toast.makeText(this, "还没检测到登录 Cookie，请在页面完成登录后再点保存", Toast.LENGTH_LONG).show()
            return
        }
        if (!hasLoginMarker(platform, cookie)) {
            Toast.makeText(
                this,
                "未检测到平台登录态，请确认已登录成功；也可以在设置里粘贴浏览器 Cookie",
                Toast.LENGTH_LONG,
            ).show()
            return
        }
        val existing = AppGraph.accounts.pool(platform).firstOrNull { it.cookie == cookie }
        if (existing != null) {
            AppGraph.accounts.activate(platform, existing.id)
            Toast.makeText(this, "这个 ${cfg.label} 账号已在账号池中，已切换为当前账号", Toast.LENGTH_LONG).show()
        } else {
            val a = AppGraph.accounts.add(platform, cookie, "网页登录")
            Toast.makeText(this, "已保存到 ${cfg.label} 账号池：${a.label}，可在设置里一键测试", Toast.LENGTH_LONG).show()
        }
        finish()
    }

    override fun onDestroy() {
        runCatching {
            web.stopLoading()
            web.loadUrl("about:blank")
            web.destroy()
        }
        super.onDestroy()
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()
}
