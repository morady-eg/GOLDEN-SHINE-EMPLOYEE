package com.goldenshine.employee

import com.goldenshine.employee.domain.ShiftCoverage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * 23 Dec 2026 — الوقت اللي التطبيق بيعرضه بقى ١٢ ساعة («7:58 ص»)، والدالة اللي بتقراه لازم تفهم
 * الشكل ده، وإلا الوردية الليلية بعد نص الليل تفتح الكارت تاني. والشكل القديم `HH:mm` بيفضل شغال.
 */
class ShiftCoverageTest {
    @Test
    fun `arabic twelve hour clock reads as minutes after midnight`() {
        assertEquals(478, ShiftCoverage.minutesOfDay("7:58 ص"))
        assertEquals(750, ShiftCoverage.minutesOfDay("12:30 م"))
        assertEquals(5, ShiftCoverage.minutesOfDay("12:05 ص"))
        assertEquals(720, ShiftCoverage.minutesOfDay("12:00 م"))
        assertEquals(0, ShiftCoverage.minutesOfDay("12:00 ص"))
        assertEquals(1439, ShiftCoverage.minutesOfDay("11:59 م"))
        // الساعة من غير دقايق (الدقيقة صفر بتتعرض ساعة بس).
        assertEquals(420, ShiftCoverage.minutesOfDay("7 ص"))
        // 23 Dec 2026 — منبه البصمة كان بيضرب 9:00 صباحًا بدل 9:30 مساءً.
        assertEquals(1290, ShiftCoverage.minutesOfDay("9:30 م"))
    }

    @Test
    fun `old twenty four hour shape still reads`() {
        assertEquals(0, ShiftCoverage.minutesOfDay("00:00"))
        assertEquals(1439, ShiftCoverage.minutesOfDay("23:59"))
        assertEquals(478, ShiftCoverage.minutesOfDay("07:58"))
        assertEquals(478, ShiftCoverage.minutesOfDay("07:58:00"))
    }

    @Test
    fun `not a time is null`() {
        assertNull(ShiftCoverage.minutesOfDay(null))
        assertNull(ShiftCoverage.minutesOfDay(""))
        assertNull(ShiftCoverage.minutesOfDay("—"))
        assertNull(ShiftCoverage.minutesOfDay("مفيش وردية"))
        assertNull(ShiftCoverage.minutesOfDay("25:00"))
        assertNull(ShiftCoverage.minutesOfDay("7:75"))
        assertNull(ShiftCoverage.minutesOfDay("13:00 م"))
    }
}
