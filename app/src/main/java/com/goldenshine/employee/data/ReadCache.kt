package com.goldenshine.employee.data

import com.goldenshine.employee.core.GsJson
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import java.io.File

/**
 * The last good answer for each query, kept per account so a weak network shows the person his own
 * data instead of an empty screen. One account's reads are never served to another account: the file
 * is named after the signed-in user id, and it is deleted on sign-out.
 */
class ReadCache(
    private val dir: File,
) {
    private var userId: String? = null
    private val entries = LinkedHashMap<String, List<String>>()

    @Volatile
    var servedFromCache: Boolean = false
        private set

    private fun fileFor(id: String) = File(dir, "read_cache_$id.json")

    fun load(id: String) {
        userId = id
        entries.clear()
        servedFromCache = false
        val file = fileFor(id)
        if (!file.exists()) return
        // 23 Dec 2026 — الكاش بيتخزن مشفّر (TokenCrypto)، ومش بيتقرا لو الفتح فشل.
        val plain = TokenCrypto.open(file.readText()) ?: return
        val root = runCatching { GsJson.parseToJsonElement(plain).jsonObject }.getOrNull() ?: return
        for ((key, value) in root) {
            val list = value as? JsonArray ?: continue
            val rows = list.map { (it as? JsonPrimitive)?.takeIf { value -> value.isString }?.content }
            if (rows.all { it != null }) entries[key] = rows.filterNotNull()
        }
        // W15: filling `entries` from the file is not serving it to a screen. The flag stays false and
        // belongs to the load that follows: only a read that actually falls back raises it, so a load
        // where every read answered from the server ends with it false.
    }

    fun put(
        query: String,
        rows: List<JsonObject>,
    ) {
        entries[query] = rows.map { it.toString() }
    }

    fun get(query: String): List<JsonObject>? =
        entries[query]?.let { rows ->
            runCatching { rows.map { GsJson.parseToJsonElement(it).jsonObject } }.getOrNull()
        }

    fun markServedFromCache() {
        servedFromCache = true
    }

    fun save() {
        val id = userId ?: return
        val root =
            buildJsonObject {
                for ((key, rows) in entries) {
                    put(key, buildJsonArray { for (row in rows) add(JsonPrimitive(row)) })
                }
            }
        // 23 Dec 2026 — الكاش فيه بيانات الموظف، فبيتخزن مشفّر مش نص صريح.
        runCatching { TokenCrypto.seal(root.toString())?.let { fileFor(id).writeText(it) } }
    }

    fun wipe() {
        val id = userId
        entries.clear()
        if (id != null) runCatching { fileFor(id).delete() }
        userId = null
        servedFromCache = false
    }
}
