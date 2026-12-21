package com.goldenshine.employee

import com.goldenshine.employee.core.GsError
import com.goldenshine.employee.core.RefusalReason
import com.goldenshine.employee.core.refusalReason
import com.goldenshine.employee.core.serverSentence
import com.goldenshine.employee.data.refusalTextFor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

/**
 * N3 on the real path: the sentence a refused attendance shows comes from the reason, not from
 * reading the display text. This is the function `GsRepository` calls at the refusal site.
 */
class RefusalTextTest {
    private fun err(
        status: Int,
        body: String,
    ) = GsError(
        message = serverSentence(status, body),
        permanent = true,
        status = status,
        raw = body,
        reason = refusalReason(status, body),
    )

    private fun body(m: String) = """{"code":"P0001","message":"$m"}"""

    @Test
    fun `each reason gets its own line without reading the sentence`() {
        assertEquals("إشارة GPS ضعيفة", refusalTextFor(err(400, body("gps accuracy too low"))))
        assertEquals("أنت خارج نطاق الموقع", refusalTextFor(err(400, body("outside site radius"))))
        assertEquals("لا يوجد موقع معيّن لك", refusalTextFor(err(400, body("no site"))))
        assertEquals("غير مسموح لهذا الحساب", refusalTextFor(err(400, body("not allowed"))))
        assertEquals("الحضور مسجل بالفعل لهذا اليوم", refusalTextFor(err(400, body("duplicate"))))
    }

    @Test
    fun `a reason with no specific line falls back to one plain sentence`() {
        assertEquals("رفض السيرفر الطلب", refusalTextFor(err(418, body("something new"))))
    }

    @Test
    fun `the server's own Arabic is shown as written`() {
        val arabic = "مش وقت حضورك دلوقتي"
        assertEquals(arabic, refusalTextFor(err(400, body(arabic))))
    }

    @Test
    fun `no line is produced by matching words in the message`() {
        // The same words, but the reason says otherwise: the reason wins, which is the whole point.
        val misleading =
            GsError(
                message = "accuracy radius no site",
                permanent = true,
                status = 400,
                raw = body("something new"),
                reason = RefusalReason.Unknown,
            )
        assertEquals("رفض السيرفر الطلب", refusalTextFor(misleading))
        assertFalse(refusalTextFor(misleading).contains("GPS"))
    }
}
