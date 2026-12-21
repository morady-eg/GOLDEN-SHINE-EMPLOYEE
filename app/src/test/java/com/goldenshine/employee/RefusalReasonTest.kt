package com.goldenshine.employee

import com.goldenshine.employee.core.RefusalReason
import com.goldenshine.employee.core.refusalReason
import com.goldenshine.employee.core.serverSentence
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * N3: one reason per refusal, resolved from the server's own answer, with the sentence derived from
 * the reason. A screen branches on the reason and never reads the words.
 */
class RefusalReasonTest {
    private fun body(message: String) = """{"code":"P0001","message":"$message"}"""

    @Test
    fun `only the expense trigger and index are translated into the same-day expense refusal`() {
        val trigger = """{"code":"23505","message":"advance_twice_today"}"""
        val index = """{"code":"23505","message":"duplicate key value violates unique constraint \"chain_requests_one_advance_per_day\""}"""
        val message = "عندك طلب مصاريف قيد المراجعة أو معتمد النهارده."
        for (response in listOf(trigger, index)) {
            assertEquals(RefusalReason.AdvanceAlreadyToday, refusalReason(409, response))
            assertEquals(message, serverSentence(409, response))
        }
        assertEquals(
            RefusalReason.AlreadyPending,
            refusalReason(409, index.replace("chain_requests_one_advance_per_day", "attendance_unique")),
        )
        assertEquals(RefusalReason.Conflict, refusalReason(409, trigger.replace("23505", "P0001")))
    }

    @Test
    fun `machine codes map to their own reason`() {
        assertEquals(RefusalReason.NotAllowed, refusalReason(400, body("not allowed")))
        assertEquals(RefusalReason.AlreadyDecided, refusalReason(400, body("already decided")))
        assertEquals(RefusalReason.WindowClosed, refusalReason(400, body("window closed")))
        assertEquals(RefusalReason.Accuracy, refusalReason(400, body("gps accuracy too low")))
        assertEquals(RefusalReason.OutsideRadius, refusalReason(400, body("outside site radius")))
        assertEquals(RefusalReason.NoSite, refusalReason(400, body("no site")))
        assertEquals(RefusalReason.NotYourTeam, refusalReason(400, body("not your team")))
        assertEquals(RefusalReason.SiteNotInScope, refusalReason(400, body("site not in your scope")))
        assertEquals(RefusalReason.BadDay, refusalReason(400, body("bad day")))
        assertEquals(RefusalReason.BadEmployee, refusalReason(400, body("bad employee")))
        assertEquals(RefusalReason.AlreadyPending, refusalReason(400, body("duplicate")))
        assertEquals(RefusalReason.RateLimited, refusalReason(429, body("rate limit")))
        assertEquals(RefusalReason.Muted, refusalReason(400, body("muted")))
        assertEquals(RefusalReason.Session, refusalReason(401, ""))
        assertEquals(RefusalReason.Permission, refusalReason(403, ""))
        assertEquals(RefusalReason.Invalid, refusalReason(422, body("invalid input")))
        assertEquals(RefusalReason.NotFound, refusalReason(404, ""))
        assertEquals(RefusalReason.Conflict, refusalReason(409, ""))
        assertEquals(RefusalReason.Unknown, refusalReason(418, body("something new")))
    }

    @Test
    fun `an Arabic refusal is kept as the server wrote it`() {
        val arabic = "مش وقت حضورك دلوقتي"
        assertEquals(RefusalReason.ServerArabic, refusalReason(400, body(arabic)))
        assertEquals(arabic, serverSentence(400, body(arabic)))
    }

    @Test
    fun `a decided request and a closed window no longer read as 'already sent'`() {
        assertEquals("الطلب اتقرر خلاص، مش هينفع يتعدل.", serverSentence(400, body("already decided")))
        assertEquals("الوقت المسموح للتعديل خلص.", serverSentence(400, body("window closed")))
    }

    @Test
    fun `an unknown code still gets one plain sentence, never the body`() {
        val said = serverSentence(418, body("something new"))
        assertEquals("الطلب ماوصلش. جرّب تاني، ولو فضل كده كلّم مدير النظام.", said)
    }
}
