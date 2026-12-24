package com.goldenshine.employee.data

import com.goldenshine.employee.core.GsJson
import com.goldenshine.employee.domain.OutboxEntry
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

/**
 * Store-and-forward queue for writes made without internet, the same contract as the Flutter
 * `OfflineQueue`: an entry is written to disk BEFORE any network attempt, carries its own id and the
 * moment the phone captured it, and is removed only after the server took it.
 *
 * A refused entry (4xx) is dropped from the queue and reported back, because retrying a refusal
 * forever is how one "no" becomes a queue that never drains.
 */
class Outbox(
    private val file: File,
) {
    private val rejectedFile = File(file.parentFile, file.name + ".rejected")

    /** Item 7: what housekeeping removed, owner by owner, so a pruned entry is never just gone. */
    private val prunedFile = File(file.parentFile, file.name + ".pruned")

    companion object {
        const val REJECTED_LIMIT = 50

        /** The one place the pruning age lives. */
        const val DEFAULT_PRUNE_DAYS = 3L
    }

    private val items = ArrayList<OutboxEntry>()
    private val lock = Any()

    fun load() {
        synchronized(lock) {
            items.clear()
            if (!file.exists()) return
            val text = runCatching { file.readText() }.getOrNull() ?: return
            val root = runCatching { GsJson.parseToJsonElement(text).jsonObject }.getOrNull() ?: return
            val list = root["items"] as? kotlinx.serialization.json.JsonArray ?: return
            for (element in list) {
                val row = element as? JsonObject ?: continue
                val payload =
                    (row["payload"] as? JsonObject)?.entries?.associate { (key, value) ->
                        key to ((value as? JsonPrimitive)?.content ?: "")
                    } ?: emptyMap()
                items.add(
                    OutboxEntry(
                        id = row["id"]?.jsonPrimitive?.content ?: continue,
                        kind = row["kind"]?.jsonPrimitive?.content ?: "",
                        payload = payload,
                        createdAtMillis = row["createdAt"]?.jsonPrimitive?.content?.toLongOrNull() ?: 0L,
                        attempts = row["attempts"]?.jsonPrimitive?.content?.toIntOrNull() ?: 0,
                    ),
                )
            }
        }
    }

    fun all(): List<OutboxEntry> = synchronized(lock) { items.toList() }

    fun pendingFor(userId: String): Int =
        synchronized(lock) {
            items.count { ownerOf(it.id) == userId }
        }

    private var lastStamp: Long = 0

    /**
     * 3.7: a millisecond stamp that is never handed out twice.
     *
     * Queue ids are `<owner>-<millis>`, and `add` ignores an id it already holds — so two writes in
     * the same millisecond silently lost the second one, which is exactly a technician tapping twice.
     * Every id in the queue now comes from here, so uniqueness is settled before the entry exists and
     * `ownerOf` keeps working (it reads everything before the last dash).
     */
    fun nextStamp(): Long =
        synchronized(lock) {
            var stamp = System.currentTimeMillis()
            if (stamp <= lastStamp) stamp = lastStamp + 1
            lastStamp = stamp
            stamp
        }

    fun add(entry: OutboxEntry) {
        synchronized(lock) {
            if (items.any { it.id == entry.id }) return
            mutate { items.add(entry) }
        }
    }

    /*
     * 3.5: another account's entries are never sent for the current one — the ownership filter already
     * guarantees that — but nothing ever removed them either, so an abandoned account's queue lived in
     * the shared file forever. Entries belonging to someone else and older than [olderThanDays] are
     * dropped; the current account's entries are never touched by this, whatever their age.
     */

    /** How old another account's entries must be before housekeeping removes them. One value, read
     *  by the screen that reports the removal so its sentence cannot go stale. */
    val pruneAfterDays: Long get() = DEFAULT_PRUNE_DAYS

    fun pruneOtherOwners(
        keepOwner: String,
        olderThanDays: Long = DEFAULT_PRUNE_DAYS,
        nowMillis: Long = System.currentTimeMillis(),
    ) {
        val cutoff = nowMillis - olderThanDays * 24L * 60L * 60L * 1000L
        synchronized(lock) {
            val removed =
                items.filter { entry ->
                    ownerOf(entry.id) != keepOwner && entry.createdAtMillis in 1..cutoff
                }
            if (removed.isEmpty()) return
            items.removeAll(removed.toSet())
            persist()
            // Item 7: a removed entry leaves a record, scoped to the owner it belonged to, with its
            // kind and the moment it was captured — attendance included, because a lost check-in is
            // the one that matters most.
            recordPruned(removed, nowMillis)
        }
    }

    /** Appends to the pruned history, newest last, capped so the file cannot grow without end. */
    private fun recordPruned(
        removed: List<OutboxEntry>,
        nowMillis: Long,
    ) {
        val history = ArrayList(pruned())
        for (entry in removed) {
            history.add(
                PrunedEntry(
                    owner = ownerOf(entry.id),
                    kind = entry.kind,
                    capturedAtMillis = entry.createdAtMillis,
                    prunedAtMillis = nowMillis,
                ),
            )
        }
        while (history.size > REJECTED_LIMIT) history.removeAt(0)
        val root =
            buildJsonObject {
                put(
                    "items",
                    buildJsonArray {
                        for (row in history) {
                            add(
                                buildJsonObject {
                                    put("owner", JsonPrimitive(row.owner))
                                    put("kind", JsonPrimitive(row.kind))
                                    put("capturedAt", JsonPrimitive(row.capturedAtMillis))
                                    put("prunedAt", JsonPrimitive(row.prunedAtMillis))
                                },
                            )
                        }
                    },
                )
            }
        // A record nobody can see is the same as no record. If the write fails, the failure is kept
        // and shown, rather than swallowed inside a runCatching.
        pruneWriteFailed = runCatching { prunedFile.writeText(root.toString()) }.isFailure
    }

    /** True when the last attempt to write the pruned history failed. Surfaced on الإشعارات. */
    var pruneWriteFailed: Boolean = false
        private set

    /** The pruned history, oldest first. Empty when housekeeping has removed nothing. */
    fun pruned(): List<PrunedEntry> {
        if (!prunedFile.exists()) return emptyList()
        val text = runCatching { prunedFile.readText() }.getOrNull() ?: return emptyList()
        val root = runCatching { GsJson.parseToJsonElement(text).jsonObject }.getOrNull() ?: return emptyList()
        val list = root["items"] as? kotlinx.serialization.json.JsonArray ?: return emptyList()
        return list.mapNotNull { element ->
            val row = element as? JsonObject ?: return@mapNotNull null
            PrunedEntry(
                owner = row["owner"]?.jsonPrimitive?.content ?: return@mapNotNull null,
                kind = row["kind"]?.jsonPrimitive?.content ?: "",
                capturedAtMillis = row["capturedAt"]?.jsonPrimitive?.content?.toLongOrNull() ?: 0L,
                prunedAtMillis = row["prunedAt"]?.jsonPrimitive?.content?.toLongOrNull() ?: 0L,
            )
        }
    }

    fun remove(id: String) {
        synchronized(lock) {
            mutate { items.removeAll { it.id == id } }
        }
    }

    private inline fun mutate(change: () -> Unit) {
        val before = items.toList()
        try {
            change()
            persist()
        } catch (e: Exception) {
            items.clear()
            items.addAll(before)
            throw e
        }
    }

    fun replace(entry: OutboxEntry): Boolean =
        synchronized(lock) {
            val index = items.indexOfFirst { it.id == entry.id }
            if (index < 0) return@synchronized false
            mutate { items[index] = entry }
            true
        }

    /** 23 Dec 2026 — عدد المحاولات اللي الطلب استناها، عشان الحد الأقصى يتحسب من غير ما يتخزن مرتين. */
    fun attemptsOf(id: String): Int =
        synchronized(lock) {
            items.firstOrNull { it.id == id }?.attempts ?: 0
        }

    fun bumpAttempts(id: String) {
        synchronized(lock) {
            val index = items.indexOfFirst { it.id == id }
            if (index < 0) return
            items[index] = items[index].copy(attempts = items[index].attempts + 1)
            persist()
        }
    }

    /**
     * N5: an entry the server refused is kept, with the reason, in a separate history file next to the
     * queue, capped at the newest 50. The queue itself stays clean, but a refused check-in leaves a
     * record on the phone instead of vanishing, which is what a technician needs when he asks why his
     * day is missing.
     */
    fun reject(
        entry: OutboxEntry,
        reason: String,
        reasonCode: String? = null,
    ) {
        synchronized(lock) {
            val history = ArrayList(rejected().filterNot { it.id == entry.id })
            history.add(
                RejectedEntry(
                    entry.id,
                    entry.kind,
                    entry.createdAtMillis,
                    reason.take(300),
                    System.currentTimeMillis(),
                    reasonCode,
                ),
            )
            while (history.size > REJECTED_LIMIT) history.removeAt(0)
            val root =
                buildJsonObject {
                    put(
                        "items",
                        buildJsonArray {
                            for (row in history) {
                                add(
                                    buildJsonObject {
                                        put("id", JsonPrimitive(row.id))
                                        put("kind", JsonPrimitive(row.kind))
                                        put("createdAt", JsonPrimitive(row.createdAtMillis.toString()))
                                        put("reason", JsonPrimitive(row.reason))
                                        put("rejectedAt", JsonPrimitive(row.rejectedAtMillis.toString()))
                                        row.reasonCode?.let { put("reasonCode", JsonPrimitive(it)) }
                                    },
                                )
                            }
                        },
                    )
                }
            val temp = File(file.parentFile, rejectedFile.name + ".tmp")
            temp.writeText(root.toString())
            replaceFile(temp, rejectedFile)
            mutate { items.removeAll { it.id == entry.id } }
        }
    }

    /** The refusals still on the phone, oldest first. */
    fun rejected(): List<RejectedEntry> {
        if (!rejectedFile.exists()) return emptyList()
        val text = runCatching { rejectedFile.readText() }.getOrNull() ?: return emptyList()
        val root = runCatching { GsJson.parseToJsonElement(text).jsonObject }.getOrNull() ?: return emptyList()
        val list = root["items"] as? kotlinx.serialization.json.JsonArray ?: return emptyList()
        return list.mapNotNull { element ->
            val row = element as? JsonObject ?: return@mapNotNull null
            RejectedEntry(
                id = row["id"]?.jsonPrimitive?.content ?: return@mapNotNull null,
                kind = row["kind"]?.jsonPrimitive?.content ?: "",
                createdAtMillis = row["createdAt"]?.jsonPrimitive?.content?.toLongOrNull() ?: 0L,
                reason = row["reason"]?.jsonPrimitive?.content ?: "",
                rejectedAtMillis = row["rejectedAt"]?.jsonPrimitive?.content?.toLongOrNull() ?: 0L,
                // Absent on every row written before this field existed: the row still reads.
                reasonCode = row["reasonCode"]?.jsonPrimitive?.content,
            )
        }
    }

    private val acknowledgedRejects = File(file.parentFile, file.name + ".rejected-seen")

    private fun seenRejectionIds(): Set<String> =
        if (acknowledgedRejects.exists()) {
            acknowledgedRejects.readLines().filter { it.isNotBlank() }.toSet()
        } else {
            emptySet()
        }

    /** Acknowledgments never edit the rejection history. Account isolation is by queue owner. */
    fun unreadRejections(owner: String): List<RejectedEntry> =
        synchronized(lock) {
            val seen = seenRejectionIds()
            rejected()
                .filter { ownerOf(it.id) == owner && it.id !in seen }
                .sortedByDescending { it.rejectedAtMillis }
        }

    fun acknowledgeRejections(
        owner: String,
        ids: Set<String>,
    ): Boolean =
        synchronized(lock) {
            runCatching {
                val retained = rejected().map { it.id }.toSet()
                val selected = ids.filter { it in retained && ownerOf(it) == owner }
                val seen = (seenRejectionIds() + selected).intersect(retained)
                val temp = File(acknowledgedRejects.parentFile, acknowledgedRejects.name + ".tmp")
                temp.writeText(seen.sorted().joinToString("\n"))
                replaceFile(temp, acknowledgedRejects)
            }.isSuccess
        }

    /** The user who made an entry: ids are '<owner>-<millis>', exactly like the Flutter queue. */
    fun ownerOf(id: String): String = id.substringBeforeLast('-', id)

    /**
     * Put [temp] in [target]'s place, the same way on every phone this app supports.
     *
     * 18 Dec 2026, Lina's find: this used `java.nio.file.Files.move` with ATOMIC_MOVE, which is API 26+
     * while minSdk here is 24. On Android 7 and 8 that path threw NoClassDefFoundError on the first
     * write to the queue — the offline check-in path, of all things. So nothing under java.nio.file is
     * touched: rename(2) is what Files.move was doing anyway, and it replaces the target atomically
     * when both files are on the same filesystem, which they always are here (one directory).
     *
     * The order from 3.6 is kept: atomic rename first, then a plain delete-and-rename, and the caller
     * keeps its last-resort in-place write. Only the last resort can tear, and it says so.
     */
    private fun replaceFile(
        temp: File,
        target: File,
    ): Boolean {
        if (temp.renameTo(target)) return true
        // A File.renameTo refuses while the target exists on some filesystems; removing it first is
        // the plain replace step that used to be the second Files.move.
        if (target.exists() && target.delete() && temp.renameTo(target)) return true
        return runCatching {
            FileInputStream(temp).use { input ->
                FileOutputStream(target).use { output -> input.copyTo(output) }
            }
            temp.delete()
        }.isSuccess
    }

    private fun persist() {
        val root =
            buildJsonObject {
                put(
                    "items",
                    buildJsonArray {
                        for (entry in items) {
                            add(
                                buildJsonObject {
                                    put("id", JsonPrimitive(entry.id))
                                    put("kind", JsonPrimitive(entry.kind))
                                    put(
                                        "payload",
                                        buildJsonObject {
                                            for ((key, value) in entry.payload) put(key, JsonPrimitive(value))
                                        },
                                    )
                                    put("createdAt", JsonPrimitive(entry.createdAtMillis.toString()))
                                    put("attempts", JsonPrimitive(entry.attempts.toString()))
                                },
                            )
                        }
                    },
                )
            }
        // Write to a temporary file and move it into place: a crash mid-write must never leave a
        // half-written queue, because a lost check-in is a lost day of pay for a technician.
        //
        // 3.6: the old fallback wrote the real file in place when the rename failed, which is exactly
        // the torn write this comment promised to prevent. The move is now tried atomically first, then
        // as a plain replace. Only if both fail does it write in place — and then the temporary file is
        // deliberately kept beside the queue, so a crash during that last copy leaves the previous
        // queue recoverable instead of nothing at all.
        val temp = File(file.parentFile, file.name + ".tmp")
        temp.writeText(root.toString())
        if (!replaceFile(temp, file)) file.writeText(root.toString())
    }
}

/** One entry the server refused, kept for the record on the phone. */
data class RejectedEntry(
    val id: String,
    val kind: String,
    val createdAtMillis: Long,
    val reason: String,
    val rejectedAtMillis: Long,
    /**
     * The typed reason for a rejection written by this build, such as `RateLimited` or `NotAllowed`.
     * It sits beside the sentence; the sentence and every earlier field are untouched, and a row
     * written before this field existed reads back with it null.
     *
     * The value is the client enum name, and it is written as a plain string, so it survives an enum
     * refactor as data even when the constant is renamed. Nothing that is shown to a person reads
     * this field — the card shows [reason] — so a value this build does not recognise is stored and
     * carried, never interpreted, and can never break a row.
     */
    val reasonCode: String? = null,
)

/** Item 7: one entry that housekeeping removed from another account's queue. */
data class PrunedEntry(
    val owner: String,
    val kind: String,
    val capturedAtMillis: Long,
    val prunedAtMillis: Long,
)
