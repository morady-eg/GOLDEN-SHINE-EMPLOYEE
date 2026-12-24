package com.goldenshine.employee

import com.goldenshine.employee.core.GsClock
import com.goldenshine.employee.data.AppState
import com.goldenshine.employee.data.Phase
import com.goldenshine.employee.domain.AttendanceRow
import com.goldenshine.employee.domain.GsRole
import com.goldenshine.employee.domain.Profile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/**
 * 23 Dec 2026 — الموظف إسلام شريف: الزرار «مسجّل» والسيرفر مفيهوش بصمة، والناس مش عارفة تبصم.
 * السبب كان إن الكارت بياخد آخر صف حضور من أي يوم طالما الوردية شغالة.
 */
class CheckInCardStateTest {
    private val me =
        Profile(
            id = "emp-1",
            name = "موظف",
            phone = "01000000000",
            role = GsRole.EMPLOYEE,
            city = "الإسكندرية",
            active = true,
            siteId = null,
            jobTitle = "فني",
            shift = "",
            dayOff = 5,
            mustChangePassword = false,
        )

    private fun row(day: String) =
        AttendanceRow(
            employeeId = "emp-1",
            siteId = "site-1",
            day = day,
            at = day + "T09:12:00+02:00",
            viaGps = true,
            accuracy = 15.0,
            pointName = "",
            shiftId = "",
            needsReview = false,
            reviewReason = "",
        )

    private val today: String = GsClock.nowDate().toString()
    private val yesterday: String = LocalDate.parse(today).minusDays(1).toString()

    @Test
    fun aRowFromAnotherDayIsNotTodaysCard() {
        val state = AppState(phase = Phase.SIGNED_IN, profile = me, attendance = listOf(row(yesterday)))
        assertEquals(null, state.checkInRowForCard())
    }

    @Test
    fun theServerSayingNotCheckedInUnlocksTheButton() {
        val state =
            AppState(
                phase = Phase.SIGNED_IN,
                profile = me.copy(todayStatus = "not_checked_in"),
                attendance = listOf(row(yesterday)),
            )
        assertFalse(state.checkInDoneToday())
    }

    @Test
    fun aStaleLocalRowDoesNotBeatTheServer() {
        val state =
            AppState(
                phase = Phase.SIGNED_IN,
                profile = me.copy(todayStatus = "not_checked_in"),
                attendance = listOf(row(today)),
            )
        assertFalse("السيرفر قال مش متبصم — الحالة المحلية تتنضف", state.checkInDoneToday())
    }

    @Test
    fun theServerSayingPresentLocksIt() {
        val state = AppState(phase = Phase.SIGNED_IN, profile = me.copy(todayStatus = "present"))
        assertTrue(state.checkInDoneToday())
    }

    @Test
    fun todaysOwnRowIsDone() {
        val state = AppState(phase = Phase.SIGNED_IN, profile = me, attendance = listOf(row(today)))
        assertTrue(state.checkInDoneToday())
    }

    @Test
    fun thePreviewAnswerCountsWhileTheServerStatusIsUnknown() {
        val state = AppState(phase = Phase.SIGNED_IN, profile = me, attendance = listOf(row(yesterday)))
        assertTrue(state.checkInDoneToday(alreadyPunchedNow = true))
    }
}
