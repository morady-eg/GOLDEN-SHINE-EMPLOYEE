package com.goldenshine.employee

import com.goldenshine.employee.core.UNREADABLE_REFUSAL
import com.goldenshine.employee.ui.screens.rejectedRowText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The refused-requests card builds every line through [rejectedRowText], and that function is the
 * only caller of the formatter. These are the lines the screen prints for a stored row, so a row
 * that carries a payload can never reach the person.
 */
class RejectedRowTextTest {
    private val sentence = "مش وقت حضورك دلوقتي. التسجيل بيفتح قبل ميعاد الوردة بـ 15 دقيقة ويقفل بعد نهايتها."

    @Test
    fun `a legacy stored envelope prints the sentence, not the payload`() {
        val raw = """{"code":"P0001","details":null,"hint":null,"message":"$sentence"}"""
        val line = rejectedRowText("attendance", raw)
        assertEquals("• تسجيل حضور — $sentence", line)
        assertFalse(line.contains("P0001"))
        assertFalse(line.contains("{"))
    }

    @Test
    fun `a row cut at 300 characters prints no payload and no field name`() {
        val raw = """{"code":"P0001","details":null,"hint":null,"message":"$sentence"}""".take(300)
        val line = rejectedRowText("chain_new", raw)
        // 16 Dec 2026: the label is «طلب مصاريف» — the word سلفة left the app on his order.
        assertTrue(line.startsWith("• طلب مصاريف — "))
        assertFalse(line.contains("P0001"))
        assertFalse(line.contains("message"))
        assertFalse(line.contains("{"))
    }

    @Test
    fun `a row stored in English prints the plain line`() {
        assertEquals("• تسجيل حضور — $UNREADABLE_REFUSAL", rejectedRowText("attendance", "not allowed"))
    }

    @Test
    fun `an unknown kind still prints a line a person can read`() {
        assertEquals("• طلب — $UNREADABLE_REFUSAL", rejectedRowText("something_new", """{"code":"P0001"}"""))
    }
}
