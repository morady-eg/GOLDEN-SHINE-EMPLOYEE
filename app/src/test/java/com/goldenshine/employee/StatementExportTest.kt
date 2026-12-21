package com.goldenshine.employee

import com.goldenshine.employee.data.AppState
import com.goldenshine.employee.data.StatementExport
import com.goldenshine.employee.domain.AttendanceRow
import com.goldenshine.employee.domain.Profile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The statement the download icon promises: built from what is already on the screen, offline. */
class StatementExportTest {
    private val me =
        Profile(
            id = "e1",
            name = "فني تجريبي",
            phone = "01000000001",
            role = com.goldenshine.employee.domain.GsRole.EMPLOYEE,
            city = "",
            active = true,
            siteId = "s1",
            jobTitle = "",
            shift = "",
            dayOff = 0,
            mustChangePassword = false,
        )

    private fun state() =
        AppState(
            profile = me,
            attendance =
                listOf(
                    AttendanceRow(
                        employeeId = "e1",
                        siteId = "s1",
                        day = "2026-12-15",
                        at = "2026-12-15T07:11:00Z",
                        viaGps = true,
                        accuracy = 8.0,
                        pointName = "موقع أ",
                    ),
                    AttendanceRow(
                        employeeId = "e1",
                        siteId = "s1",
                        day = "2026-12-14",
                        at = "2026-12-14T06:57:00Z",
                        viaGps = true,
                        accuracy = 8.0,
                        pointName = "",
                    ),
                ),
        )

    @Test
    fun `the file is named after the month in Arabic`() {
        assertEquals("كشف-ديسمبر-2026.csv", StatementExport.fileName("2026-12"))
    }

    @Test
    fun `every loaded day is one row, oldest first, with its time`() {
        val csv = StatementExport.csv(state(), "2026-12")
        assertTrue("the header is missing", csv.startsWith("\uFEFFالنوع,التاريخ,البيان,المبلغ"))
        assertTrue(csv.contains("حضور,2026-12-14,"))
        assertTrue(csv.contains("حضور,2026-12-15,"))
        assertTrue("the check-in time is missing", csv.contains("09:11") || csv.contains("9:11"))
        assertTrue("rows are not in date order", csv.indexOf("2026-12-14") < csv.indexOf("2026-12-15"))
        assertTrue("the person's name is missing", csv.contains("فني تجريبي"))
    }

    @Test
    fun `a value with a comma cannot break the table`() {
        val state =
            AppState(
                profile = me.copy(name = "شركة, جولدن"),
                attendance = emptyList(),
            )
        assertTrue(StatementExport.csv(state, "2026-12").contains("\"شركة, جولدن\""))
    }
}
