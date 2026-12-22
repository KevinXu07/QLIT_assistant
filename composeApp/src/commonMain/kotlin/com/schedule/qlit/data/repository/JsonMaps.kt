package com.schedule.qlit.data.repository

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.doubleOrNull

/**
 * Gson `Map<String, Any?>` 语义的 kotlinx 桥：数字→Double、嵌套 Map/List、
 * `null`→JsonNull。各仓库共用以保持与旧 Gson 读写路径的行为一致。
 */
internal val lenientJson = Json { ignoreUnknownKeys = true }

internal fun Any?.toJsonElement(): JsonElement = when (this) {
    null -> JsonNull
    is JsonElement -> this
    is Boolean -> JsonPrimitive(this)
    is Number -> JsonPrimitive(this)
    is String -> JsonPrimitive(this)
    is Map<*, *> -> JsonObject(
        entries.associate { (k, v) -> k.toString() to v.toJsonElement() }
    )
    is Iterable<*> -> JsonArray(map { it.toJsonElement() })
    else -> JsonPrimitive(toString())
}

internal fun JsonElement?.toAnyValue(): Any? = when (this) {
    null, JsonNull -> null
    is JsonObject -> entries.associate { (k, v) -> k to v.toAnyValue() }
    is JsonArray -> map { it.toAnyValue() }
    is JsonPrimitive -> when {
        isString -> content
        else -> booleanOrNull ?: doubleOrNull ?: content
    }
}

internal fun parseJsonMap(raw: String): Map<String, Any?> =
    (lenientJson.parseToJsonElement(raw) as? JsonObject)
        ?.entries?.associate { (k, v) -> k to v.toAnyValue() }
        ?: emptyMap()

/** `URLEncoder.encode(s, "UTF-8")` 的 common 等价：unreserved 原样，空格→`+`。 */
internal fun urlEncodeForm(value: String): String {
    val out = StringBuilder(value.length)
    for (byte in value.encodeToByteArray()) {
        // 必须按无符号处理：有符号 byte 会让 0x80 以上的 UTF-8 字节产出 "-80" 这种非法转义
        val c = byte.toInt() and 0xFF
        when {
            // 只放行 ASCII unreserved。原先用 Char.isLetterOrDigit() 会把中文等
            // Unicode 字母当成 unreserved 原样吐出，请求直接坏掉。
            (c in 0x30..0x39) || (c in 0x41..0x5A) || (c in 0x61..0x7A) ||
                c == '.'.code || c == '-'.code || c == '*'.code || c == '_'.code ->
                out.append(c.toChar())
            c == ' '.code -> out.append('+')
            // 注意：'+' 落到这里会被编成 %2B，这正是 Base64 密文必须的行为
            else -> out.append('%').append(c.toString(16).uppercase().padStart(2, '0'))
        }
    }
    return out.toString()
}
