package com.goldenshine.employee

import com.goldenshine.employee.data.Outbox
import com.goldenshine.employee.domain.OutboxEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

/**
 * 3.7: two writes in the same millisecond must not collide. Queue ids are `<owner>-<millis>` and
 * `add` ignores an id it already holds, so the second tap used to be dropped without a word.
 */
class OutboxStampTest {
    private fun outbox(): Outbox {
        val dir = Files.createTempDirectory("outbox-stamp").toFile()
        return Outbox(File(dir, "queue.json"))
    }

    @Test
    fun `two stamps taken back to back are never equal`() {
        val box = outbox()
        val stamps = (1..50).map { box.nextStamp() }
        assertEquals("stamps must be unique", stamps.size, stamps.toSet().size)
        assertTrue("stamps must move forward", stamps.zipWithNext().all { (a, b) -> b > a })
    }

    @Test
    fun `two writes in the same millisecond both survive the queue`() {
        val box = outbox()
        val first = box.nextStamp()
        val second = box.nextStamp()
        box.add(OutboxEntry("emp-$first", "attendance", mapOf("day" to "2026-12-10"), first))
        box.add(OutboxEntry("emp-$second", "attendance", mapOf("day" to "2026-12-10"), second))
        assertEquals("a second tap in the same millisecond must not be dropped", 2, box.all().size)
        assertEquals("emp", box.ownerOf("emp-$first"))
    }
}
