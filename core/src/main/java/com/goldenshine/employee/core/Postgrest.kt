package com.goldenshine.employee.core

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull

/*
 * 23 Dec 2026 — قراءة الردود JSON. ده اللي فضل من ملف PostgREST القديم بعد ما عميل السيرفر القديم
 * اتشال خالص: `RestClient` و`Postgrest` اتمسحوا، والدوال دي هي اللي بيستعملها التطبيق في قراءة أي رد.
 */

fun badBusinessReply(): GsError = GsError("رد السيرفر مش كامل. جرّب تاني.", status = 502)

internal fun parseResponseJson(text: String): JsonElement =
    try {
        GsJson.parseToJsonElement(text)
    } catch (_: IllegalArgumentException) {
        throw badBusinessReply()
    }

fun parseRows(text: String): List<JsonObject> =
    (parseResponseJson(text) as? JsonArray ?: throw badBusinessReply()).map {
        it as? JsonObject ?: throw badBusinessReply()
    }

// ---- defensive readers: a missing or null column must never crash a screen ----

fun JsonObject.str(
    key: String,
    fallback: String = "",
): String {
    val value = this[key] ?: return fallback
    if (value is JsonNull) return fallback
    return (value as? JsonPrimitive)?.content ?: fallback
}

fun JsonObject.int(
    key: String,
    fallback: Int = 0,
): Int = (this[key] as? JsonPrimitive)?.intOrNull ?: fallback

fun JsonObject.dbl(
    key: String,
    fallback: Double = 0.0,
): Double = (this[key] as? JsonPrimitive)?.doubleOrNull ?: fallback

fun JsonObject.bool(
    key: String,
    fallback: Boolean = false,
): Boolean = (this[key] as? JsonPrimitive)?.booleanOrNull ?: fallback

/** A number that may be absent or null: null keeps the caller from inventing a zero. */
fun JsonObject.numberOrNull(key: String): Double? = (this[key] as? JsonPrimitive)?.doubleOrNull

fun JsonObject.obj(key: String): JsonObject? = this[key] as? JsonObject

fun JsonObject.arr(key: String): JsonArray? = this[key] as? JsonArray

fun JsonObject.intList(key: String): List<Int> = arr(key)?.mapNotNull { (it as? JsonPrimitive)?.intOrNull } ?: emptyList()

fun JsonObject.stringList(key: String): List<String> = arr(key)?.mapNotNull { (it as? JsonPrimitive)?.content } ?: emptyList()
