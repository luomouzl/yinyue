package com.liuli.music.data.source

import com.liuli.music.data.AccountRepo
import com.liuli.music.data.UA_PC
import com.liuli.music.data.a
import com.liuli.music.data.o
import com.liuli.music.data.i
import com.liuli.music.data.hasLoginMarker
import com.liuli.music.data.parseJson
import com.liuli.music.data.s
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import okhttp3.FormBody
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

data class CookieTestResult(val ok: Boolean, val title: String, val detail: String)

/**
 * 一键检测某条 Cookie 是否可用。
 * 用独立 OkHttpClient 显式带 Cookie，绕开 AppGraph 注入的「当前生效账号」，
 * 这样账号池里没被选中的那条也能单独测。
 */
object CookieTester {
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .addNetworkInterceptor { chain ->
            val original = chain.call().request()
            val request = chain.request()
            chain.proceed(
                if (request.url.host == original.url.host && request.url.scheme == original.url.scheme) request
                else request.newBuilder().removeHeader("Cookie").build(),
            )
        }
        .retryOnConnectionFailure(true)
        .build()

    suspend fun test(platform: String, cookie: String): CookieTestResult = withContext(Dispatchers.IO) {
        val c = cookie.trim()
        if (c.isBlank()) return@withContext CookieTestResult(false, "Cookie 为空", "先粘贴完整 Cookie 再测试")
        return@withContext try {
            when (platform) {
                "netease" -> netease(c)
                "qq" -> qq(c)
                "kugou" -> kugou(c)
                "kuwo" -> kuwo(c)
                "bilibili" -> bilibili(c)
                else -> CookieTestResult(false, "未知平台", "platform=$platform")
            }
        } catch (e: Exception) {
            CookieTestResult(false, "网络失败", e.message?.take(80) ?: e.javaClass.simpleName)
        }
    }

    private fun request(
        url: String,
        cookie: String,
        headers: Map<String, String> = emptyMap(),
        form: Map<String, String>? = null,
        json: String? = null,
    ): String {
        val b = Request.Builder().url(url)
            .header("User-Agent", UA_PC)
            .header("Cookie", cookie)
        headers.forEach { (k, v) -> b.header(k, v) }
        val body = when {
            form != null -> FormBody.Builder().apply { form.forEach { (k, v) -> add(k, v) } }.build()
            json != null -> json.toRequestBody("application/json; charset=utf-8".toMediaType())
            else -> null
        }
        if (body != null) {
            if (form != null) b.post(body) else b.post(body)
        }
        client.newCall(b.build()).execute().use { resp ->
            if (!resp.isSuccessful) throw IllegalStateException("HTTP ${resp.code}")
            return resp.body?.string() ?: ""
        }
    }

    // ------------------------------------------------ 网易云：weapi 账号信息，可真判登录态
    private fun netease(cookie: String): CookieTestResult {
        val csrf = AccountRepo.neteaseCsrf(cookie)
        val data = buildJsonObject { put("csrf_token", csrf) }
        val text = request(
            "https://music.163.com/weapi/w/nuser/account/get",
            cookie,
            headers = mapOf("Referer" to "https://music.163.com/", "Origin" to "https://music.163.com"),
            form = Weapi.encrypt(data.toString()),
        )
        val j = parseJson(text)
        val code = j.i("code")
        val profile = j.o("profile")
        val account = j.o("account")
        if (profile == null && account == null) {
            return CookieTestResult(false, "未登录 / Cookie 已失效", "接口返回 account=null、profile=null（code=$code），请重新登录网页版复制 Cookie")
        }
        val nick = profile?.s("nickname") ?: account?.s("userName") ?: "已登录"
        val vip = profile?.i("vipType") ?: 0
        val vipText = if (vip > 0) " · 黑胶VIP" else " · 非会员"
        val uid = account?.i("id") ?: profile?.i("userId")
        return CookieTestResult(true, "可用 · $nick", "登录态有效$vipText" + (uid?.let { " · uid=$it" } ?: ""))
    }

    // ------------------------------------------------ QQ：musicu.fcg 查登录用户信息
    private fun qq(cookie: String): CookieTestResult {
        val uin = AccountRepo.qqUin(cookie) ?: "0"
        val body = """{"comm":{"ct":19,"cv":1859,"uin":"$uin"},"req":{"module":"music.UserInfo.Server","method":"GetLoginUserInfo","param":{}}}"""
        val text = request(
            "https://u.y.qq.com/cgi-bin/musicu.fcg",
            cookie,
            headers = mapOf("Referer" to "https://y.qq.com/", "Origin" to "https://y.qq.com"),
            json = body,
        )
        val j = parseJson(text)
        val req = j.o("req")
        val code = req?.i("code")
        if (code == null || code != 0) {
            return CookieTestResult(false, "未登录 / Cookie 已失效", "GetLoginUserInfo 返回 code=$code（uin=$uin），请重新登录 QQ音乐网页版复制 Cookie")
        }
        val nick = req?.o("data")?.s("nick") ?: req?.o("data")?.s("nickname")
        return CookieTestResult(true, "可用 · ${nick ?: "QQ 账号"}", "登录态有效 · uin=$uin；VIP 歌曲请点播放确认")
    }

    // ------------------------------------------------ 酷狗：无稳定用户信息接口，用真实搜索通道 + 关键字段判定
    private fun kugou(cookie: String): CookieTestResult {
        val url = "http://mobilecdn.kugou.com/api/v3/search/song?format=json&keyword=" +
            URLEncoder.encode("晴天", "UTF-8") + "&page=1&pagesize=2&showtype=1"
        val text = request(url, cookie)
        val j = parseJson(text)
        val status = j.i("status")
        val err = j.i("errcode")
        val data = j.o("data")
        val ok = (status == 1 || err == 0) && data != null
        return if (ok && hasLoginMarker("kugou", cookie)) {
            CookieTestResult(true, "通道可用 · 含登录字段", "搜索接口带 Cookie 返回正常（status=$status）；酷狗无公开用户信息接口，VIP 歌曲请点播放确认")
        } else if (ok) {
            CookieTestResult(false, "缺少关键字段", "搜索通道正常但 Cookie 里未找到 KuGoo 或 t + KugooID，可能是游客态；请复制登录后的完整 Cookie")
        } else {
            CookieTestResult(false, "通道异常", "搜索接口返回 status=$status errcode=$err，网络或被拦截")
        }
    }

    private fun bilibili(cookie: String): CookieTestResult {
        val data = parseJson(request(
            "https://api.bilibili.com/x/web-interface/nav",
            cookie,
            headers = mapOf("Referer" to "https://www.bilibili.com/"),
        )).o("data")
        return if (data.s("isLogin") == "true") {
            CookieTestResult(true, "可用 · ${data.s("uname") ?: "B站账号"}", "登录态有效")
        } else {
            CookieTestResult(false, "未登录 / Cookie 已失效", "请重新登录 B 站后保存 Cookie")
        }
    }

    // ------------------------------------------------ 酷我：同上
    private fun kuwo(cookie: String): CookieTestResult {
        val url = "http://search.kuwo.cn/r.s?client=kt&all=" +
            URLEncoder.encode("晴天", "UTF-8") + "&pn=0&rn=2"
        val text = request(url, cookie)
        val j = parseJson(text)
        val total = j.s("TOTAL") ?: j.s("HIT")
        val list = j.a("abslist")
        val ok = (total != null && total != "0") || (list != null && list.isNotEmpty())
        return if (ok && hasLoginMarker("kuwo", cookie)) {
            CookieTestResult(true, "通道可用 · 含登录字段", "搜索接口带 Cookie 返回 $total 条结果；酷我无公开用户信息接口，VIP 歌曲请点播放确认")
        } else if (ok) {
            CookieTestResult(false, "缺少关键字段", "搜索通道正常但 Cookie 里未找到 有效的 userid，可能是游客态；请复制登录后的完整 Cookie")
        } else {
            CookieTestResult(false, "通道异常", "搜索接口未返回有效结果（TOTAL=$total），网络或被拦截")
        }
    }
}
