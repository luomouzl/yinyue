package com.liuli.music.data

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.serialization.json.JsonElement
import okhttp3.Call
import okhttp3.Callback
import okhttp3.FormBody
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

const val UA_PC = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36"
const val UA_MOBILE = "Mozilla/5.0 (Linux; Android 13; Pixel 7) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36"

/** 网络回退可以处理请求错误，协程取消必须传回调用方。 */
internal inline fun <T> runCatchingNetwork(block: () -> T): Result<T> = try {
    Result.success(block())
} catch (e: CancellationException) {
    throw e
} catch (e: Exception) {
    Result.failure(e)
}

class Http {
    private object SkipLoginCookie

    /** 由 AppGraph 注入：按域名返回用户配置的登录 Cookie */
    @Volatile var cookieProvider: ((host: String) -> String?)? = null

    val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .retryOnConnectionFailure(true)
        .addInterceptor { chain ->
            val req = chain.request()
            val request = if (req.header("User-Agent") == null) {
                req.newBuilder().header("User-Agent", UA_PC).build()
            } else req
            chain.proceed(request)
        }
        .addNetworkInterceptor { chain ->
            val req = chain.request()
            val original = chain.call().request()
            val request = when {
                req.tag(SkipLoginCookie::class.java) != null ->
                    req.newBuilder().removeHeader("Cookie").build()
                req.header("Cookie") != null -> {
                    if (req.url.host == original.url.host && req.url.scheme == original.url.scheme) req
                    else req.newBuilder().removeHeader("Cookie").build()
                }
                else -> cookieProvider?.invoke(req.url.host)?.let {
                    req.newBuilder().header("Cookie", it).build()
                } ?: req
            }
            chain.proceed(request)
        }
        .build()

    private fun Request.Builder.withHeaders(h: Map<String, String>): Request.Builder {
        h.forEach { (k, v) -> header(k, v) }
        return this
    }

    /** 可随协程取消/超时立刻中断底层连接的异步 OkHttp 执行器，防止慢速音源阻塞聚合搜索 */
    private suspend fun executeAsync(req: Request, requireSuccess: Boolean = true): Pair<String, String> =
        suspendCancellableCoroutine { cont ->
            val call = client.newCall(req)
            cont.invokeOnCancellation { runCatching { call.cancel() } }
            call.enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) {
                    if (cont.isActive) cont.resumeWithException(e)
                }

                override fun onResponse(call: Call, response: Response) {
                    try {
                        response.use { resp ->
                            if (requireSuccess && !resp.isSuccessful) {
                                if (cont.isActive) cont.resumeWithException(IOException("HTTP ${resp.code}"))
                                return
                            }
                            val finalUrl = resp.request.url.toString()
                            val body = resp.body?.string() ?: ""
                            if (cont.isActive) cont.resume(finalUrl to body)
                        }
                    } catch (e: Throwable) {
                        if (cont.isActive) cont.resumeWithException(e)
                    }
                }
            })
        }

    suspend fun get(url: String, headers: Map<String, String> = emptyMap()): String =
        executeAsync(Request.Builder().url(url).withHeaders(headers).build()).second

    suspend fun postForm(url: String, form: Map<String, String>, headers: Map<String, String> = emptyMap()): String {
        val body = FormBody.Builder().apply { form.forEach { (k, v) -> add(k, v) } }.build()
        return executeAsync(Request.Builder().url(url).post(body).withHeaders(headers).build()).second
    }

    suspend fun postJson(url: String, json: String, headers: Map<String, String> = emptyMap()): String {
        val body = json.toRequestBody("application/json; charset=utf-8".toMediaType())
        return executeAsync(Request.Builder().url(url).post(body).withHeaders(headers).build()).second
    }

    suspend fun getJson(url: String, headers: Map<String, String> = emptyMap()): JsonElement =
        parseJson(get(url, headers))

    /** 跟随短链跳转，返回最终地址和页面内容（用于解析分享链接） */
    suspend fun resolvePage(url: String, headers: Map<String, String> = emptyMap()): Pair<String, String> {
        val req = Request.Builder().url(url).header("User-Agent", UA_MOBILE).withHeaders(headers)
            .tag(SkipLoginCookie::class.java, SkipLoginCookie)
            .build()
        return executeAsync(req, requireSuccess = false)
    }
}
