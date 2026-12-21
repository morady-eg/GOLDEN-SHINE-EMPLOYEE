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
 * Thin PostgREST access, the same shape the Flutter repository uses: the query string is written
 * out (`select=`, `eq.`, `order=`, `limit=`, `offset=`) rather than hidden behind a DSL, so a reader
 * can compare a Kotlin read with the Flutter read line for line. That matters more than elegance
 * while the two apps must return identical screens.
 */

/**
 * The seam the repository talks to. Production has exactly one implementation, [Postgrest]; a test
 * can supply another so the repository's own refusal path can be driven with a chosen server answer
 * without touching the network. Nothing here branches on being under test.
 */
interface RestClient {
    suspend fun rows(query: String): List<JsonObject>

    suspend fun rowsPaged(
        query: String,
        page: Int = 1000,
        maxPages: Int = 40,
    ): List<JsonObject>

    suspend fun rpc(
        name: String,
        body: JsonObject = JsonObject(emptyMap()),
    ): String

    suspend fun rpcJson(
        name: String,
        body: JsonObject = JsonObject(emptyMap()),
    ): JsonElement?

    suspend fun rpcRows(
        name: String,
        body: JsonObject = JsonObject(emptyMap()),
    ): List<JsonObject>
}

class Postgrest(
    private val http: GsHttp,
) : RestClient {
    override suspend fun rows(query: String): List<JsonObject> = parseRows(http.get("rest/v1/$query"))

    override suspend fun rowsPaged(
        query: String,
        page: Int,
        maxPages: Int,
    ): List<JsonObject> {
        val out = ArrayList<JsonObject>()
        for (i in 0 until maxPages) {
            val separator = if (query.contains('?')) '&' else '?'
            val part = rows("$query$separator" + "limit=$page&offset=${i * page}")
            out.addAll(part)
            if (part.size < page) break
        }
        return out
    }

    override suspend fun rpc(
        name: String,
        body: JsonObject,
    ): String = http.post("rest/v1/rpc/$name", body.toString())

    override suspend fun rpcJson(
        name: String,
        body: JsonObject,
    ): JsonElement? {
        val text = rpc(name, body)
        return parseResponseJson(text).takeUnless { it == JsonNull }
    }

    override suspend fun rpcRows(
        name: String,
        body: JsonObject,
    ): List<JsonObject> = parseRows(rpc(name, body))
}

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
