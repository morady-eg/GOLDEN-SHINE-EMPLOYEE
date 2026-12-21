package com.goldenshine.employee

import com.goldenshine.employee.domain.Formatters
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The two counts Jo flagged as hardcoded: the extra-shift count on the attendance card and the
 * minutes left on the expense edit window. Arabic agreement is not decoration — «3 وردية» reads as
 * broken to the man reading it.
 */
class CountAgreementTest {
    @Test
    fun `extra shifts agree`() {
        assertEquals("تطبيق واحدة", Formatters.extraShifts(1))
        assertEquals("تطبيقين", Formatters.extraShifts(2))
        assertEquals("3 تطبيقات", Formatters.extraShifts(3))
        assertEquals("10 تطبيقات", Formatters.extraShifts(10))
        assertEquals("11 تطبيق", Formatters.extraShifts(11))
    }

    @Test
    fun `minutes agree`() {
        assertEquals("دقيقة واحدة", Formatters.minutes(1))
        assertEquals("دقيقتين", Formatters.minutes(2))
        assertEquals("3 دقايق", Formatters.minutes(3))
        assertEquals("10 دقايق", Formatters.minutes(10))
        assertEquals("11 دقيقة", Formatters.minutes(11))
    }
}
