package com.goldenshine.employee

import com.goldenshine.employee.core.GsError
import com.goldenshine.employee.core.GsText
import com.goldenshine.employee.core.parseRows
import com.goldenshine.employee.data.Outbox
import com.goldenshine.employee.data.ReadCache
import com.goldenshine.employee.data.RejectedEntry
import com.goldenshine.employee.data.isStoredAttendanceDuplicate
import com.goldenshine.employee.data.offlineBoot
import com.goldenshine.employee.data.profileQuery
import com.goldenshine.employee.data.queuedAdvanceRows
import com.goldenshine.employee.domain.OutboxEntry
import com.goldenshine.employee.domain.advanceEditDeadline
import com.goldenshine.employee.ui.screens.groupRefusals
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

class ReviewFixesTest {
    @Test fun `bad success bodies are not empty data`() {
        assertTrue(parseRows("[]").isEmpty())
        for (raw in listOf("", "null", "[null]", "[{}, 2]", "{}", "not json")) {
            assertThrows(GsError::class.java) { parseRows(raw) }
        }
    }

    @Test fun `only stored attendance gets duplicate success`() {
        val e = GsError("test", status = 409, raw = "23505")
        assertTrue(isStoredAttendanceDuplicate(OutboxEntry("e-1", "attendance", emptyMap(), 0), e))
        assertFalse(isStoredAttendanceDuplicate(OutboxEntry("e-2", "chain_new", emptyMap(), 0), e))
    }

    @Test fun `queued advance reopens with its exact edit clock and owner`() {
        val dir = Files.createTempDirectory("advance-fixture").toFile()
        val file = File(dir, "queue")
        val instant = java.time.Instant.parse("2026-12-13T09:21:59Z")
        val e = OutboxEntry("fixture-10", "chain_new", mapOf("ref" to "demo", "amount" to "21"), instant.toEpochMilli())
        Outbox(file).add(e)
        val outbox = Outbox(file).also { it.load() }
        val row = queuedAdvanceRows(outbox, "fixture").single()
        assertEquals("demo", row.id)
        assertEquals(21.0, row.amount, 0.0)
        assertEquals("2026-12-13T11:24:59", advanceEditDeadline(row.createdAt).toString())
        assertTrue(queuedAdvanceRows(outbox, "other").isEmpty())
    }

    @Test fun `failed disk write does not leave a check in eligible to send`() {
        val dir = Files.createTempDirectory("check-in-fixture").toFile()
        File(dir, "queue.tmp").mkdir()
        val outbox = Outbox(File(dir, "queue"))
        assertThrows(java.io.IOException::class.java) { outbox.add(OutboxEntry("fixture-1", "attendance", emptyMap(), 1)) }
        assertTrue(outbox.all().isEmpty())
    }

    @Test fun `distinct typed reasons do not merge even with the same text`() {
        val first = RejectedEntry("fixture-1", "chain_new", 0, "bad reply", 5, "Conflict")
        val second = first.copy(id = "fixture-2", reasonCode = "NotAllowed", rejectedAtMillis = 9)
        assertEquals(2, groupRefusals(listOf(first, second)).size)
        assertEquals(setOf(first.id, second.id), groupRefusals(listOf(first, second.copy(reasonCode = first.reasonCode))).single().ids)
    }

    @Test fun `a timestamp uses Cairo time and day without shifting Cairo wall clocks`() {
        val day = java.time.LocalDate.parse("2026-12-13")
        assertEquals("اليوم 1:38 م", GsText.humanStamp("2026-12-13T11:38:00Z", day))
        assertEquals("اليوم 12:38 ص", GsText.humanStamp("2026-12-12 22:38:00+00", day))
        assertEquals("اليوم 1:38 م", GsText.humanStamp("2026-12-13 13:38", day))
        assertEquals("اليوم", GsText.humanStamp("2026-12-13", day))
    }

    @Test fun `truncated Egyptian phone is rejected before sign in`() {
        assertFalse(GsText.isCompleteMobile("1012345678"))
        assertFalse(GsText.isCompleteMobile(""))
        assertTrue(GsText.isCompleteMobile("01012345678"))
        assertTrue(GsText.isCompleteMobile("+20 1012345678"))
        assertTrue(GsText.isCompleteMobile("٠١٠١٢٣٤٥٦٧٨"))
    }

    @Test fun `a cache load resets the cached flag and only a fallback raises it`() {
        val dir = Files.createTempDirectory("read-cache-fixture").toFile()
        val row = buildJsonObject { put("id", "fixture-1") }
        // A saved answer for this account, the state any phone is in after one successful sync.
        val seeded = ReadCache(dir)
        seeded.load("fixture-emp")
        seeded.put("profiles?select=id", listOf(row))
        seeded.save()

        val cache = ReadCache(dir)
        cache.load("fixture-emp")

        // (a) a real fallback on this instance raises the flag.
        cache.markServedFromCache()
        assertTrue("a fallback must read as cached", cache.servedFromCache)

        // (b) the next load clears it before any read has happened.
        cache.load("fixture-emp")
        assertFalse("a load must clear the flag before any read", cache.servedFromCache)

        // (c) every read answering from the server leaves it false.
        cache.put("profiles?select=id", listOf(row))
        assertFalse("a successful live read must not read as cached", cache.servedFromCache)

        // (d) a fallback raises it again, and a later successful read does not erase it.
        cache.markServedFromCache()
        assertTrue("a fallback must read as cached", cache.servedFromCache)
        cache.put("profiles?select=id", listOf(row))
        assertTrue("a later success must not erase a fallback in the same load", cache.servedFromCache)
    }

    @Test fun `an offline start opens the saved screens with a cached profile and asks to sign in without one`() {
        val message = "لا يوجد اتصال بالإنترنت. حسابك محفوظ."
        val home = offlineBoot(hasCachedProfile = true, message = message)
        assertTrue(home.signedIn)
        assertNull(home.message)
        val signIn = offlineBoot(hasCachedProfile = false, message = message)
        assertFalse(signIn.signedIn)
        assertEquals(message, signIn.message)
    }

    @Test fun `the profile key the boot reads is the key the profile read writes`() {
        val dir = Files.createTempDirectory("profile-cache-fixture").toFile()
        val id = "fixture-emp"
        val row = buildJsonObject { put("id", id) }
        val first = ReadCache(dir)
        first.load(id)
        first.put(profileQuery(id), listOf(row))
        first.save()
        val second = ReadCache(dir)
        second.load(id)
        assertTrue(
            "the cached start must find the row the profile read wrote",
            second.get(profileQuery(id))?.isNotEmpty() == true,
        )
    }
}
