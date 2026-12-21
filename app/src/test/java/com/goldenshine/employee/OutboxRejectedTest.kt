package com.goldenshine.employee

import com.goldenshine.employee.data.Outbox
import com.goldenshine.employee.domain.OutboxEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

/** N5: a refused write leaves a record on the phone, and the record stops at the newest 50. */
class OutboxRejectedTest {
    private fun entry(n: Int) =
        OutboxEntry(
            id = "emp-1$n",
            kind = "attendance",
            payload = mapOf("day" to "2026-12-10"),
            createdAtMillis = 1_000L + n,
        )

    @Test
    fun acknowledgingOneOwnersRefusalsSurvivesRestartWithoutChangingHistory() {
        val dir = Files.createTempDirectory("outbox-ack").toFile()
        val file = File(dir, "queue.json")
        val outbox = Outbox(file)
        val foreign = entry(5).copy(id = "other-15")
        (listOf(entry(1), entry(2), foreign)).forEach { outbox.reject(it, "refused") }
        val history = File(dir, "queue.json.rejected").readBytes()
        assertEquals(setOf(entry(1).id, entry(2).id), outbox.unreadRejections("emp").map { it.id }.toSet())
        assertTrue(outbox.acknowledgeRejections("emp", setOf(entry(1).id, entry(2).id, foreign.id)))
        val reopened = Outbox(file)
        assertTrue(reopened.unreadRejections("emp").isEmpty())
        assertEquals(listOf(foreign.id), reopened.unreadRejections("other").map { it.id })
        assertTrue(history.contentEquals(File(dir, "queue.json.rejected").readBytes()))
        reopened.reject(entry(3), "refused")
        assertEquals(listOf(entry(3).id), reopened.unreadRejections("emp").map { it.id })
    }

    @Test
    fun notPersistedDoesNotClearAnyNotice() {
        val dir = Files.createTempDirectory("outbox-ack-failed").toFile()
        val file = File(dir, "queue.json")
        val outbox = Outbox(file)
        outbox.reject(entry(1), "refused")
        File(dir, "queue.json.rejected-seen.tmp").mkdir()
        assertEquals(false, outbox.acknowledgeRejections("emp", setOf(entry(1).id)))
        assertEquals(listOf(entry(1).id), Outbox(file).unreadRejections("emp").map { it.id })
    }

    @Test
    fun aRefusedEntryLeavesTheQueueAndKeepsItsReason() {
        val dir = Files.createTempDirectory("outbox").toFile()
        val outbox = Outbox(File(dir, "queue.json"))
        outbox.add(entry(1))
        outbox.reject(entry(1), "مش موقع مجدول ليك النهارده")
        assertEquals(0, outbox.pendingFor("emp"))
        val kept = outbox.rejected()
        assertEquals(1, kept.size)
        assertTrue(kept.first().reason.contains("مش موقع"))
    }

    @Test
    fun theHistoryKeepsOnlyTheNewestFifty() {
        val dir = Files.createTempDirectory("outbox").toFile()
        val outbox = Outbox(File(dir, "queue.json"))
        for (n in 0 until 55) {
            outbox.add(entry(n))
            outbox.reject(entry(n), "refused")
        }
        val kept = outbox.rejected()
        assertEquals(50, kept.size)
        assertEquals("emp-154", kept.last().id)
    }

    @Test
    fun aNewRefusalKeepsTheTypedReasonBesideTheSentence() {
        val dir = Files.createTempDirectory("outbox").toFile()
        val outbox = Outbox(File(dir, "queue.json"))
        outbox.add(entry(2))
        outbox.reject(entry(2), "رسائل كثيرة، انتظر شوية", "RateLimited")
        val kept = outbox.rejected().single()
        assertEquals("رسائل كثيرة، انتظر شوية", kept.reason)
        assertEquals("RateLimited", kept.reasonCode)
        val raw = File(dir, "queue.json.rejected").readText()
        assertTrue(raw.contains("\"reasonCode\":\"RateLimited\""))
        assertTrue(raw.contains("\"reason\":\"رسائل كثيرة، انتظر شوية\""))
    }

    @Test
    fun aRowWrittenBeforeTheTypedReasonExistedStillReads() {
        val dir = Files.createTempDirectory("outbox").toFile()
        // Exactly the file build 92 left on a phone: no reasonCode key at all.
        File(dir, "queue.json.rejected").writeText(
            """{"items":[{"id":"emp-19","kind":"attendance","createdAt":"1009",""" +
                """"reason":"{\"code\":\"P0001\",\"message\":\"not allowed\"}","rejectedAt":"2009"}]}""",
        )
        val kept = Outbox(File(dir, "queue.json")).rejected().single()
        assertEquals("emp-19", kept.id)
        assertEquals("attendance", kept.kind)
        assertTrue(kept.reason.contains("P0001"))
        assertNull(kept.reasonCode)
    }

    @Test
    fun aTypedReasonThisBuildDoesNotKnowIsCarriedAndNeverInterpreted() {
        val dir = Files.createTempDirectory("outbox").toFile()
        File(dir, "queue.json.rejected").writeText(
            """{"items":[{"id":"emp-20","kind":"attendance","createdAt":"1010",""" +
                """"reason":"رسائل كثيرة، انتظر شوية","rejectedAt":"2010","reasonCode":"SomeFutureReason"}]}""",
        )
        val kept = Outbox(File(dir, "queue.json")).rejected().single()
        assertEquals("SomeFutureReason", kept.reasonCode)
        assertEquals("رسائل كثيرة، انتظر شوية", kept.reason)
    }
}
