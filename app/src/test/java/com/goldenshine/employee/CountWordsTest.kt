package com.goldenshine.employee

import com.goldenshine.employee.domain.Formatters
import org.junit.Assert.assertEquals
import org.junit.Test

/** Pass 8: a count and its noun have to agree, in every place a number is shown. */
class CountWordsTest {
    @Test
    fun `days agree in the singular, the dual and the plural`() {
        assertEquals("يوم واحد", Formatters.days(1))
        assertEquals("يومين", Formatters.days(2))
        assertEquals("3 أيام", Formatters.days(3))
        assertEquals("10 أيام", Formatters.days(10))
        assertEquals("11 يوم", Formatters.days(11))
    }

    @Test
    fun `shifts agree the same way`() {
        assertEquals("وردية واحدة", Formatters.shifts(1))
        assertEquals("ورديتين", Formatters.shifts(2))
        assertEquals("5 ورديات", Formatters.shifts(5))
        assertEquals("12 وردية", Formatters.shifts(12))
    }

    @Test
    fun `a count with its noun reads correctly at every number`() {
        assertEquals("حضور يوم واحد", Formatters.countOf(1, "حضور"))
        assertEquals("حضور يومين", Formatters.countOf(2, "حضور"))
        assertEquals("4 أيام حضور", Formatters.countOf(4, "حضور"))
        assertEquals("20 يوم حضور", Formatters.countOf(20, "حضور"))
    }

    @Test
    fun `penalties and pending items agree too`() {
        assertEquals("جزاء واحد", Formatters.penalties(1))
        assertEquals("جزاءين", Formatters.penalties(2))
        assertEquals("4 جزاءات", Formatters.penalties(4))
        assertEquals("حاجة واحدة", Formatters.things(1))
        assertEquals("حاجتين", Formatters.things(2))
        assertEquals("7 حاجات", Formatters.things(7))
    }
}
