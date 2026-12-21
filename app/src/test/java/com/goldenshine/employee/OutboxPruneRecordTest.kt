package com.goldenshine.employee

import com.goldenshine.employee.data.Outbox
import com.goldenshine.employee.domain.OutboxEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** Item 7: pruning another owner's queue entries leaves an owner-scoped record, attendance included. */
class OutboxPruneRecordTest {
    @get:Rule
    val tmp = TemporaryFolder()

    private val now = 1_800_000_000_000L
    private val old = now - 10L * 24 * 60 * 60 * 1000

    private fun entry(
        owner: String,
        kind: String,
        at: Long,
    ) = OutboxEntry(
        id = "$owner-e1",
        kind = kind,
        payload = mapOf("day" to "2026-12-01"),
        createdAtMillis = at,
        attempts = 1,
    )

    @Test
    fun `a pruned attendance entry leaves a record for its own owner`() {
        val box = Outbox(tmp.newFile("queue.json"))
        box.add(entry("user-a", "attendance", old))
        box.add(entry("user-b", "chain_new", old))

        box.pruneOtherOwners(keepOwner = "user-a", olderThanDays = 3, nowMillis = now)

        val record = box.pruned()
        assertEquals(1, record.size)
        assertEquals("user-b", record[0].owner)
        assertEquals("chain_new", record[0].kind)
        assertEquals(old, record[0].capturedAtMillis)
        assertEquals(now, record[0].prunedAtMillis)
        assertTrue("the kept owner's queue is untouched", box.all().any { it.id == "user-a-e1" })
    }

    @Test
    fun `nothing removed leaves no record`() {
        val box = Outbox(tmp.newFile("queue.json"))
        box.add(entry("user-a", "attendance", old))
        box.pruneOtherOwners(keepOwner = "user-a", olderThanDays = 3, nowMillis = now)
        assertEquals(0, box.pruned().size)
    }
}
