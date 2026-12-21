package com.goldenshine.employee

import com.goldenshine.employee.core.GsClock
import com.goldenshine.employee.data.AppState
import com.goldenshine.employee.domain.AttendanceRow
import com.goldenshine.employee.domain.Profile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * The check-in card's "am I checked in now" question, on the case that broke on a real phone at
 * 2:43 AM on 14 December 2026: the check-in was accepted, the card said «تم الحفظ», and a minute
 * later it offered the button again.
 *
 * The cause was two different day rules. The row written at the tap is dated the phone's calendar
 * day; the server dates a post-midnight check-in to the day the shift started. When the server's row
 * replaced the local one, "is there a row for today" became false while the shift was still covered.
 */
class CheckInCardRowTest {
    private val me =
        Profile(
            id = "emp-1",
            name = "مصطفى",
            phone = "01286067375",
            role = null,
            city = "الإسكندرية",
            active = true,
            siteId = "site-1",
            jobTitle = "فني",
            shift = "وردية 9 ص",
            dayOff = 5,
            mustChangePassword = false,
        )

    private fun row(
        day: String,
        at: String,
    ) = AttendanceRow(
        employeeId = me.id,
        siteId = "site-1",
        day = day,
        at = at,
        viaGps = true,
        accuracy = 12.0,
        pointName = "البوابة",
        siteName = "سموحة",
    )

    @Test
    fun `today's row is the card row`() {
        val today = GsClock.nowDate()
        val state = AppState(profile = me, attendance = listOf(row(today, "${today}T09:05:00+02:00")))
        assertEquals(today, state.checkInRowForCard()?.day)
    }

    @Test
    fun `no row and no covered shift means no card row`() {
        val state = AppState(profile = me, attendance = emptyList())
        assertNull(state.checkInRowForCard())
    }

    @Test
    fun `a row dated yesterday does not claim today`() {
        // Yesterday's row, and the shift it belongs to is long over: the card must offer the button.
        val state =
            AppState(
                profile = me.copy(shift = "وردية 9 ص"),
                attendance = listOf(row("2026-12-01", "2026-12-01T09:05:00+02:00")),
            )
        assertNull(state.checkInRowForCard())
    }

    @Test
    fun `an empty day never matches`() {
        val state = AppState(profile = me, attendance = listOf(row("", "")))
        assertNull(state.checkInRowForCard())
    }
}
