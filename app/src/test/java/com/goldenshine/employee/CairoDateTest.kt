package com.goldenshine.employee

import com.goldenshine.employee.core.GsClock
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

/**
 * The business date is the Cairo calendar date, because that is what the server writes:
 * `attendance.day` is a `date` defaulting to `(now() at time zone 'Africa/Cairo')::date`.
 *
 * These cases are the ones that bite: a phone in another zone, or a handset whose zone is wrong,
 * must still file the day the server will store. In December Egypt is on UTC+2.
 */
class CairoDateTest {
    @Test
    fun `an evening instant in UTC is already the next day in Cairo`() {
        assertEquals(LocalDate.of(2026, 12, 12), GsClock.dateIn(Instant.parse("2026-12-11T22:30:00Z")))
        assertEquals(LocalDate.of(2026, 12, 11), GsClock.dateIn(Instant.parse("2026-12-11T21:30:00Z")))
    }

    @Test
    fun `the month key rolls over at Cairo midnight, not UTC midnight`() {
        val lastMomentOfNovemberUtc = Instant.parse("2026-11-30T22:30:00Z") // 00:30 on 1 December in Cairo
        assertEquals("2026-12", GsClock.monthKey(GsClock.dateIn(lastMomentOfNovemberUtc)))
        assertEquals("2026-11", GsClock.monthKey(GsClock.dateIn(Instant.parse("2026-11-30T21:30:00Z"))))
    }

    @Test
    fun `a midday instant is the same date in both`() {
        assertEquals(LocalDate.of(2026, 12, 11), GsClock.dateIn(Instant.parse("2026-12-11T10:00:00Z")))
    }
}
