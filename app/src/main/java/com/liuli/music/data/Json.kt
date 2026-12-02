package com.liuli.music.data

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/** 宽松 JSON：各平台接口字段经常增减，统一忽略未知字段 */
val AppJson = Json {
    ignoreUnknownKeys = true
    isLenient = true
    explicitNulls = false
    coerceInputValues = true
    encodeDefaults = true
}

fun parseJson(text: String): JsonElement = AppJson.parseToJsonElement(stripJsonp(text.trim()))

/** 去掉 QQ 等接口的 JSONP 包裹：callback({...}) */
fun stripJsonp(text: String): String {
    if (text.startsWith("{") || text.startsWith("[")) return text
    val start = text.indexOf('(')
    val end = text.lastIndexOf(')')
    return if (start in 0 until end) text.substring(start + 1, end) else text
}

fun JsonElement?.o(key: String): JsonObject? = (this as? JsonObject)?.get(key) as? JsonObject
fun JsonElement?.a(key: String): JsonArray? = (this as? JsonObject)?.get(key) as? JsonArray
fun JsonElement?.s(key: String): String? {
    val p = (this as? JsonObject)?.get(key) as? JsonPrimitive ?: return null
    if (p is JsonNull) return null
    return p.content.takeIf { it.isNotEmpty() }
}
fun JsonElement?.l(key: String): Long? = s(key)?.toDoubleOrNull()?.toLong()
fun JsonElement?.i(key: String): Int? = l(key)?.toInt()

/** 按路径取值，例如 path("req", "data", "body") */
fun JsonElement?.path(vararg keys: String): JsonElement? {
    var cur: JsonElement? = this
    for (k in keys) cur = (cur as? JsonObject)?.get(k) ?: return null
    return cur
}

/** 递归遍历所有 JsonObject（用于解析结构不稳定的分享页面） */
fun JsonElement.walkObjects(visit: (JsonObject) -> Unit) {
    when (this) {
        is JsonObject -> {
            visit(this)
            values.forEach { it.walkObjects(visit) }
        }
        is JsonArray -> forEach { it.walkObjects(visit) }
        else -> Unit
    }
}
