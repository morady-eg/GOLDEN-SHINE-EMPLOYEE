package com.goldenshine.employee

import com.goldenshine.employee.data.Outbox
import com.goldenshine.employee.domain.OutboxEntry
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File
import java.nio.file.Files

/**
 * 3.5: another account's queue must never be sent for the current one, and must not live in the
 * shared file forever either. The current account's entries are never touched, whatever their age.
 */
class OutboxRetentionTest {
    private val day = 24L * 60L * 60L * 1000L

    private fun box(): Outbox {
        val dir = Files.createTempDirectory("outbox-retain").toFile()
        return Outbox(File(dir, "queue.json"))
    }

    private fun entry(
        owner: String,
        ageDays: Long,
        now: Long,
    ) = OutboxEntry(
        id = "$owner-${now - ageDays * day}",
        kind = "attendance",
        payload = mapOf("day" to "2026-12-10"),
        createdAtMillis = now - ageDays * day,
    )

    @Test
    fun `another account's old entries are pruned and the current account's are kept`() {
        val now = 1_800_000_000_000L
        val outbox = box()
        outbox.add(entry("old-account", ageDays = 10, now = now))
        outbox.add(entry("old-account", ageDays = 1, now = now))
        outbox.add(entry("me", ageDays = 30, now = now))
        outbox.pruneOtherOwners(keepOwner = "me", olderThanDays = 3, nowMillis = now)
        val left = outbox.all().map { it.id }
        assertEquals(2, left.size)
        assertEquals("the current account keeps its old entry", true, left.any { it.startsWith("me-") })
        assertEquals("a recent foreign entry stays", true, left.any { it.startsWith("old-account-") && it.endsWith("${now - day}") })
    }

    @Test
    fun `nothing is pruned while every entry belongs to the current account`() {
        val now = 1_800_000_000_000L
        val outbox = box()
        outbox.add(entry("me", ageDays = 90, now = now))
        outbox.pruneOtherOwners(keepOwner = "me", olderThanDays = 3, nowMillis = now)
        assertEquals(1, outbox.all().size)
    }
}
