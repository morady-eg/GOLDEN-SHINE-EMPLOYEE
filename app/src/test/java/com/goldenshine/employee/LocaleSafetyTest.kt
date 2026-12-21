package com.goldenshine.employee

import com.goldenshine.employee.core.GsClock
import com.goldenshine.employee.core.GsText
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.LocalDate
import java.util.Locale

/**
 * The 22007 regression, on a phone whose language is Arabic.
 *
 * `"%04d-%02d".format(...)` and `DateTimeFormatter.ofPattern(...)` with no Locale follow the phone's
 * language, so on an Arabic phone they print Arabic-Indic digits: ٢٠٢٦-١٢-01. Postgres answers that
 * with `invalid input syntax for type date` (SQLSTATE 22007) and the sign-in read of attendance
 * fails. That is what happened on a real technician's phone; the log line carried exactly
 * ٢٠٢٦-١٢-01. Flutter never had it because it builds every date from `int.toString().padLeft(2, '0')`.
 *
 * These tests run with the phone set to Arabic. The month assertions are the load-bearing ones: they
 * fail on the old implementation and pass on the fixed one, whatever else has already touched GsClock.
 */
class LocaleSafetyTest {
    private val saved: Locale = Locale.getDefault()

    @Before
    fun phoneIsArabic() {
        Locale.setDefault(Locale("ar", "EG"))
    }

    @After
    fun restore() {
        Locale.setDefault(saved)
    }

    @Test
    fun `the month key stays ascii on an arabic phone`() {
        // The old line, kept here so the reason for this test survives the fix.
        val asThePhoneWouldPrintIt = "%04d-%02d".format(2026, 12)
        assertEquals("2026-12", GsClock.monthKey(LocalDate.of(2026, 12, 10)))
        assertTrue(
            "monthKey must not follow the phone language (the phone prints $asThePhoneWouldPrintIt)",
            GsClock.monthKey(LocalDate.of(2026, 12, 10)).all { it.code < 128 },
        )
    }

    @Test
    fun `the attendance day filter is a date postgres can parse`() {
        val month = GsClock.monthKey(LocalDate.of(2026, 12, 10))
        val start = GsClock.monthStart(month)
        assertEquals("2026-12-01", start)
        assertTrue(start.all { it.code < 128 })
        // The exact shape the query sends: day=gte.<start>
        assertTrue(Regex("^\\d{4}-\\d{2}-\\d{2}$").matches(start))
    }

    @Test
    fun `times the app builds are ascii`() {
        assertTrue(GsClock.nowTime().all { it.code < 128 })
        assertTrue(GsClock.nowStamp().all { it.code < 128 })
        assertTrue(Regex("^\\d{4}-\\d{2}-\\d{2} \\d{2}:\\d{2}$").matches(GsClock.nowStamp()))
    }

    @Test
    fun `a shift start still reads as a time on an arabic phone`() {
        assertEquals(545, GsClock.minutesOfDay("09:05"))
        assertEquals(545, GsClock.minutesOfDay("09:05:00"))
    }

    @Test
    fun `a month stored by an older build is repaired before it is used`() {
        // A value written by the build that had the bug must not break a read now.
        assertEquals("2026-12-01", GsClock.monthStart("٢٠٢٦-١٢"))
        assertEquals(31, GsClock.monthLastDay("٢٠٢٦-١٢"))
    }

    @Test
    fun `a typed amount with arabic digits is a number, not zero`() {
        // The expense screen used to parse the field with toDoubleOrNull and default to 0.0, so an
        // Arabic keyboard turned a 250-pound request into a request for nothing. Flutter refuses a
        // zero amount outright; this app now does the same instead of sending it.
        assertEquals(250.0, GsText.parseAmount("٢٥٠")!!, 0.001)
        assertEquals(250.5, GsText.parseAmount("٢٥٠٫٥")!!, 0.001)
        assertEquals(1500.0, GsText.parseAmount("1,500")!!, 0.001)
        assertEquals(75.0, GsText.parseAmount(" ٧٥ ")!!, 0.001)
        assertNull(GsText.parseAmount(""))
        assertNull(GsText.parseAmount("مبلغ"))
        assertNull(GsText.parseAmount(null))
    }
}
