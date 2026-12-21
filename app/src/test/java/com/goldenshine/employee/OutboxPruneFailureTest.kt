package com.goldenshine.employee

import com.goldenshine.employee.data.Outbox
import com.goldenshine.employee.domain.OutboxEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/** Item N5: a failed prune record must be visible, and the pruning age comes from one place. */
class OutboxPruneFailureTest {
    @get:Rule
    val tmp = TemporaryFolder()

    private val now = 1_800_000_000_000L
    private val old = now - 10L * 24 * 60 * 60 * 1000

    private fun entry(owner: String) =
        OutboxEntry(
            id = "$owner-e1",
            kind = "attendance",
            payload = mapOf("day" to "2026-12-01"),
            createdAtMillis = old,
            attempts = 1,
        )

    @Test
    fun `the pruning age is one value, and the screen reads it from here`() {
        val box = Outbox(tmp.newFile("queue.json"))
        assertEquals(Outbox.DEFAULT_PRUNE_DAYS, box.pruneAfterDays)
    }

    @Test
    fun `a write that fails is reported, not swallowed`() {
        // A directory where the history file should be: writing to it must fail.
        val queue = tmp.newFile("queue.json")
        val blocker = File(queue.parentFile, queue.name + ".pruned")
        assertTrue(blocker.mkdirs())
        val box = Outbox(queue)
        box.add(entry("user-b"))
        box.pruneOtherOwners(keepOwner = "user-a", olderThanDays = 3, nowMillis = now)
        assertTrue("a failed write must be visible", box.pruneWriteFailed)
    }

    @Test
    fun `a write that succeeds is not reported as a failure`() {
        val box = Outbox(tmp.newFile("queue.json"))
        box.add(entry("user-b"))
        box.pruneOtherOwners(keepOwner = "user-a", olderThanDays = 3, nowMillis = now)
        assertEquals(false, box.pruneWriteFailed)
        assertEquals(1, box.pruned().size)
    }
}
