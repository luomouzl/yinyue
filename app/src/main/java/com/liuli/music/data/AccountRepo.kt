package com.liuli.music.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import java.util.UUID

/**
 * 各音乐平台的登录 Cookie 账号池，由用户在「设置 → 账号与登录」里粘贴自己的登录态。
 * 一个平台可保存多个 Cookie（多账号），点平台卡片展开账号池、切换当前生效账号。
 * 只保存在本机 SharedPreferences，不上传。
 */
@Serializable
data class CookieAccount(
    val id: String,
    val label: String,
    val cookie: String,
    val status: String = "未测试",
    val lastTest: Long = 0L,
)

/** 持久化快照（只存构造参数，computed getter 不参与序列化） */
@Serializable
private data class PoolSnapshot(
    val pools: Map<String, List<CookieAccount>> = emptyMap(),
    val active: Map<String, String> = emptyMap(),
)

fun hasLoginMarker(platform: String, cookie: String): Boolean {
    fun has(key: String) = AccountRepo.cookieValue(cookie, key) != null
    return when (platform) {
        "netease" -> has("MUSIC_U")
        "qq" -> (has("qqmusic_key") || has("qm_keyst") || has("skey")) && (has("uin") || has("p_uin"))
        "kugou" -> has("KuGoo") || (has("t") && has("KugooID"))
        "kuwo" -> AccountRepo.cookieValue(cookie, "userid")?.let { it != "0" } == true
        "bilibili" -> has("SESSDATA")
        else -> false
    }
}

data class PlatformAccounts(
    val pools: Map<String, List<CookieAccount>> = emptyMap(),
    val active: Map<String, String> = emptyMap(),
) {
    // 兼容旧调用：每个平台「当前生效」的 Cookie
    val netease: String get() = activeCookie("netease")
    val qq: String get() = activeCookie("qq")
    val kugou: String get() = activeCookie("kugou")
    val kuwo: String get() = activeCookie("kuwo")

    fun pool(platform: String): List<CookieAccount> = pools[platform].orEmpty()

    /** 当前生效账号 id：优先取 active 指向的，否则取池里第一个 */
    fun activeId(platform: String): String =
        pool(platform).firstOrNull { it.id == active[platform] }?.id
            ?: pool(platform).firstOrNull()?.id
            ?: ""

    fun activeCookie(platform: String): String =
        pool(platform).firstOrNull { it.id == activeId(platform) }?.cookie ?: ""

    fun accountCount(): Int = pools.values.sumOf { it.size }

    fun loggedPlatforms(): Int = loggedSources().size

    /** 返回当前已登录（配置了有效 Cookie）的音乐平台列表，用于优先搜索、推荐与音源解析 */
    fun loggedSources(): List<Source> = Source.entries.filter(::isLogged)

    fun isLogged(source: Source): Boolean {
        val platform = source.name.lowercase()
        return hasLoginMarker(platform, activeCookie(platform))
    }

    /** 按请求域名返回对应平台「当前生效」的 Cookie。 */
    fun cookieFor(host: String): String? {
        val name = host.lowercase()
        fun matches(root: String) = name == root || name.endsWith(".$root")
        val platform = when {
            matches("163.com") || matches("163cn.tv") -> "netease"
            matches("qq.com") -> "qq"
            matches("kugou.com") -> "kugou"
            matches("kuwo.cn") -> "kuwo"
            matches("bilibili.com") -> "bilibili"
            else -> return null
        }
        return activeCookie(platform).takeIf { cookie ->
            cookie.isNotBlank() && cookie.all { it in ' '..'~' || it == '\t' }
        }
    }
}

class AccountRepo(context: Context) {
    private val prefs = context.getSharedPreferences("accounts", Context.MODE_PRIVATE)
    private val _state = MutableStateFlow(load())
    val state: StateFlow<PlatformAccounts> = _state.asStateFlow()
    val value: PlatformAccounts get() = _state.value

    private fun load(): PlatformAccounts {
        val raw = prefs.getString("pools_v2", null)
        if (!raw.isNullOrBlank()) {
            runCatching { AppJson.decodeFromString<PoolSnapshot>(raw) }
                .getOrNull()?.let { return PlatformAccounts(it.pools, it.active) }
        }
        // 迁移旧版 4 个「单 Cookie」key，非空各建 1 条账号
        val pools = mutableMapOf<String, List<CookieAccount>>()
        val active = mutableMapOf<String, String>()
        listOf("netease", "qq", "kugou", "kuwo").forEach { key ->
            val old = prefs.getString(key, "") ?: ""
            if (old.isNotBlank()) {
                val a = CookieAccount(id = "legacy_$key", label = "默认账号", cookie = old)
                pools[key] = listOf(a)
                active[key] = a.id
            }
        }
        val migrated = PlatformAccounts(pools, active)
        save(migrated)
        return migrated
    }

    private fun save(s: PlatformAccounts) {
        prefs.edit().putString("pools_v2", AppJson.encodeToString(PoolSnapshot(s.pools, s.active))).apply()
    }

    private fun mutate(block: (PlatformAccounts) -> PlatformAccounts) {
        val next = block(_state.value)
        save(next)
        _state.value = next
    }

    fun pool(platform: String): List<CookieAccount> = _state.value.pool(platform)

    /** 添加一个 Cookie 到账号池；首次添加自动设为当前生效 */
    fun add(platform: String, cookie: String, label: String? = null): CookieAccount {
        val a = CookieAccount(
            id = "acc_" + UUID.randomUUID().toString(),
            label = label?.takeIf { it.isNotBlank() } ?: "账号 ${pool(platform).size + 1}",
            cookie = cookie.trim(),
        )
        mutate { s ->
            s.copy(
                pools = s.pools + (platform to (s.pool(platform) + a)),
                active = if (s.activeId(platform).isBlank()) s.active + (platform to a.id) else s.active,
            )
        }
        return a
    }

    fun remove(platform: String, id: String) = mutate { s ->
        val list = s.pool(platform).filterNot { it.id == id }
        val act = if (s.active[platform] == id) list.firstOrNull()?.id ?: "" else s.active[platform] ?: ""
        s.copy(pools = s.pools + (platform to list), active = s.active + (platform to act))
    }

    fun activate(platform: String, id: String) = mutate { s ->
        s.copy(active = s.active + (platform to id))
    }

    fun rename(platform: String, id: String, label: String) = mutate { s ->
        s.copy(
            pools = s.pools + (platform to s.pool(platform).map {
                if (it.id == id) it.copy(label = label) else it
            }),
        )
    }

    fun setStatus(platform: String, id: String, status: String) = mutate { s ->
        s.copy(
            pools = s.pools + (platform to s.pool(platform).map {
                if (it.id == id) it.copy(status = status, lastTest = System.currentTimeMillis()) else it
            }),
        )
    }

    /** 兼容旧调用：写入该平台当前账号的 Cookie（池空则新增） */
    fun set(platform: String, cookie: String) {
        val v = cookie.trim()
        if (v.isBlank()) {
            clear(platform)
            return
        }
        val id = _state.value.activeId(platform)
        if (id.isBlank()) {
            add(platform, v)
        } else {
            mutate { s ->
                s.copy(
                    pools = s.pools + (platform to s.pool(platform).map {
                        if (it.id == id) it.copy(cookie = v, status = "未测试") else it
                    }),
                )
            }
        }
    }

    /** 兼容旧调用：清空该平台整个账号池 */
    fun clear(platform: String) = mutate { s ->
        s.copy(pools = s.pools - platform, active = s.active - platform)
    }

    companion object {
        /** 从完整 Cookie 串里取某个 key 的值 */
        fun cookieValue(cookie: String, key: String): String? =
            cookie.split(';').map { it.trim() }
                .firstOrNull { it.startsWith(key + "=") }
                ?.substringAfter('=')?.trim()
                ?.takeIf { it.isNotBlank() }

        /** 网易云 weapi 需要把 __csrf 放进 csrf_token 字段 */
        fun neteaseCsrf(cookie: String): String = cookieValue(cookie, "__csrf") ?: ""

        /** QQ 的 uin 常带前缀 o（如 o123456789），接口里要用纯数字 */
        fun qqUin(cookie: String): String? =
            (cookieValue(cookie, "uin") ?: cookieValue(cookie, "p_uin"))
                ?.removePrefix("o")
                ?.takeIf { it.isNotBlank() }
    }
}
