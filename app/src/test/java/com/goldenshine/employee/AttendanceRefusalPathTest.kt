package com.goldenshine.employee

import com.goldenshine.employee.core.GsError
import com.goldenshine.employee.core.refusalReason
import com.goldenshine.employee.core.serverSentence
import com.goldenshine.employee.data.AppState
import com.goldenshine.employee.data.attendanceRefusalState
import com.goldenshine.employee.domain.AttendanceRow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * N3, the branch the repository actually runs when the server refuses a queued check-in.
 * The reason decides the sentence; a contradicting message must not.
 */
class AttendanceRefusalPathTest {
    private val me = "user-1"
    private val day = "2026-12-12"

    private fun stateWithWaitingRow() =
        AppState(
            attendance =
                listOf(
                    AttendanceRow(
                        employeeId = me,
                        siteId = "s1",
                        day = day,
                        at = day + "T07:05:00Z",
                        viaGps = true,
                        accuracy = 10.0,
                        pointName = "البوابة",
                        siteName = "سموحة",
                    ),
                    AttendanceRow(
                        employeeId = me,
                        siteId = "s1",
                        day = "2026-12-11",
                        at = "2026-12-11T07:05:00Z",
                        viaGps = true,
                        accuracy = 10.0,
                        pointName = "البوابة",
                        siteName = "سموحة",
                    ),
                ),
        )

    private fun error(
        body: String,
        status: Int = 400,
        message: String? = null,
    ) = GsError(
        message = message ?: serverSentence(status, body),
        permanent = true,
        status = status,
        raw = body,
        reason = refusalReason(status, body),
    )

    @Test
    fun `the reason decides the line and the waiting row is dropped`() {
        val after = attendanceRefusalState(stateWithWaitingRow(), error("""{"message":"gps accuracy too low"}"""), me, day)
        assertEquals("إشارة GPS ضعيفة", after.checkInRefusal)
        assertEquals(1, after.attendance.size)
        assertTrue(after.attendance.none { it.day == day })
    }

    @Test
    fun `a message that contradicts the reason does not decide anything`() {
        val after =
            attendanceRefusalState(
                stateWithWaitingRow(),
                error("""{"message":"something new"}""", status = 418, message = "accuracy radius not allowed"),
                me,
                day,
            )
        assertEquals("رفض السيرفر الطلب", after.checkInRefusal)
    }

    @Test
    fun `the server's own Arabic is shown as written`() {
        val after = attendanceRefusalState(stateWithWaitingRow(), error("""{"message":"مش وقت حضورك دلوقتي"}"""), me, day)
        assertEquals("مش وقت حضورك دلوقتي", after.checkInRefusal)
    }
}
