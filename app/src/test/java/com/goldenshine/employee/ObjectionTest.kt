package com.goldenshine.employee

import com.goldenshine.employee.domain.Objection
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 18 Dec 2026, his request: an objection on a day in السجل. These are the parts the phone decides —
 * an empty reason is never sent, and the server's silence on a repeat is read as the repeat refusal.
 */
class ObjectionTest {
    @Test
    fun `an empty reason is not sent`() {
        assertFalse(Objection.canSend(""))
        assertFalse(Objection.canSend("   "))
        assertFalse(Objection.canSend("\n\t "))
    }

    @Test
    fun `a written reason is sent`() {
        assertTrue(Objection.canSend("البصمة اتسجلت غلط"))
    }

    @Test
    fun `a reason longer than the sheet allows is not sent`() {
        assertFalse(Objection.canSend("ا".repeat(Objection.MAX_REASON + 1)))
        assertTrue(Objection.canSend("ا".repeat(Objection.MAX_REASON)))
    }

    @Test
    fun `a busy sheet does not send twice`() {
        assertFalse(Objection.canSend("سبب", busy = true))
    }

    @Test
    fun `the reason travels trimmed`() {
        assertEquals("سبب", Objection.reason("  سبب  "))
    }

    @Test
    fun `the ref names the employee and the day, so two employees on one day are two records`() {
        assertEquals("OB-f8e52ea7-2026-12-10", Objection.refFor("f8e52ea7-77b6-4959-ba00-ec4560023aa0", "2026-12-10"))
        assertEquals("OB-11111111-2026-12-10", Objection.refFor("11111111-2222-3333-4444-555555555555", "2026-12-10"))
    }

    @Test
    fun `the same employee on the same day is one ref, which is the repeat the server refuses`() {
        assertEquals(
            Objection.refFor("f8e52ea7-77b6-4959-ba00-ec4560023aa0", "2026-12-10"),
            Objection.refFor("f8e52ea7-77b6-4959-ba00-ec4560023aa0", "2026-12-10"),
        )
    }

    @Test
    fun `the day key keeps the old shape, letter then date`() {
        assertEquals("A|2026-12-10", Objection.dayRef('A', "2026-12-10"))
        assertEquals("H|2026-12-10", Objection.dayRef('H', "2026-12-10"))
    }

    @Test
    fun `the kind letter follows the day`() {
        assertEquals('H', Objection.letterFor("present"))
        assertEquals('R', Objection.letterFor("rest_paid"))
        assertEquals('R', Objection.letterFor("rest_pending"))
        assertEquals('A', Objection.letterFor("absent"))
    }

    @Test
    fun `the label is the kind in Arabic then its date`() {
        assertEquals("غياب 2026-12-10", Objection.label("غياب", "2026-12-10"))
    }

    @Test
    fun `an id back from the server means the objection was taken`() {
        assertNull(Objection.answerFor("3561baef-8aa2-4db4-9019-fafeaf0532bc"))
    }

    @Test
    fun `no row back from the server is the repeat refusal`() {
        assertEquals(Objection.DUPLICATE, Objection.answerFor(null))
    }

    @Test
    fun `the pending line is the label the app wrote, and a title when there is none`() {
        assertEquals("اعتراض على يوم ١٠ ديسمبر", Objection.pendingLine("اعتراض على يوم ١٠ ديسمبر", "OB|2026-12-10"))
        assertEquals("اعتراض على يوم OB|2026-12-10", Objection.pendingLine("", "OB|2026-12-10"))
    }

    @Test
    fun `the title is his wording`() {
        assertEquals("اعتراض على يوم ١٠ ديسمبر", Objection.title("١٠ ديسمبر"))
    }
}
