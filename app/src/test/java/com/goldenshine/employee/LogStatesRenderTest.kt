package com.goldenshine.employee

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.goldenshine.employee.data.AppState
import com.goldenshine.employee.data.Phase
import com.goldenshine.employee.domain.AttendanceRow
import com.goldenshine.employee.domain.GsRole
import com.goldenshine.employee.domain.Profile
import com.goldenshine.employee.domain.ReadKey
import com.goldenshine.employee.domain.ReadStatus
import com.goldenshine.employee.domain.ServerPay
import com.goldenshine.employee.ui.design.DsLogScreen
import com.goldenshine.employee.ui.design.DsShell
import com.goldenshine.employee.ui.design.DsTab
import com.goldenshine.employee.ui.theme.GsTheme
import org.junit.Rule
import org.junit.Test

/**
 * 23 Dec 2026 — محمد: «سجل ايام بجميع حالات الكروت و الشيبات».
 *
 * كل كارت هنا حالة يدعمها الكود فعلًا، وكل شيب زي ما بيتعرض. البيانات بروب للرندر
 * (مش رد سيرفر) ومكتوبة بالحقول اللي السيرفر بيبعتها: الحالة، وقت البصمة، الوردية، التأخير.
 */
class LogStatesRenderTest {
    @get:Rule
    val paparazzi =
        Paparazzi(
            deviceConfig = DeviceConfig.PIXEL_6,
        )

    private val me =
        Profile(
            id = "emp-1",
            name = "موظف",
            phone = "01000000000",
            role = GsRole.EMPLOYEE,
            city = "الإسكندرية",
            active = true,
            siteId = null,
            jobTitle = "موظف",
            shift = "",
            dayOff = 5,
            mustChangePassword = false,
        )

    private fun day(
        d: Int,
        code: String,
        ar: String,
        at: String = "",
        value: Double? = null,
        net: Double? = null,
        late: Int? = null,
        lateAmount: Double? = null,
        site: String = "",
        shiftName: String = "",
        shiftStart: String = "",
        note: String = "",
        siteMismatch: Boolean = false,
    ): AttendanceRow =
        AttendanceRow(
            employeeId = "emp-1",
            siteId = "1",
            day = "2026-12-" + String.format(java.util.Locale.ROOT, "%02d", d),
            at = at,
            viaGps = true,
            accuracy = 9.0,
            pointName = site,
            siteName = site,
            shiftName = shiftName,
            shiftStart = shiftStart,
            statusCode = code,
            statusAr = ar,
            dayValue = value,
            dayNet = net,
            lateMinutes = late,
            lateAmount = lateAmount,
            serverNote = note,
            siteMismatch = siteMismatch,
        )

    private val pay =
        ServerPay(
            month = "2026-12",
            status = "open",
            baseAmount = 7200.0,
            baseDays = 24,
            amountPresent = 6000.0,
            salary = 6000.0,
            amountRest = null,
            amountLeave = null,
            baseSalaryAtMonthEnd = 7200.0,
            dailyRate = 300.0,
            daysPresent = 20,
            daysAbsent = 1,
            daysRest = 4,
            daysLeave = 0,
            absenceDeduction = null,
            latenessDeduction = null,
            penalties = null,
            bonuses = null,
            extras = null,
            expenses = null,
            settlementDays = null,
            settlementAmount = null,
            reviewHoldDays = 1,
            daysTotal = 24,
            reviewHoldAmount = null,
            carryIn = null,
            carryOut = null,
            net = 7200.0,
            monthNote = null,
            noSalary = false,
        )

    private fun stateWith(rows: List<AttendanceRow>) =
        AppState(
            phase = Phase.SIGNED_IN,
            profile = me,
            attendance = rows,
            attendanceMonths = setOf("2026-12"),
            serverPay = mapOf("2026-12" to pay),
            reads = mapOf(ReadKey.Month to ReadStatus.Ok, ReadKey.Attendance to ReadStatus.Ok),
        )

    private fun shot(
        name: String,
        rows: List<AttendanceRow>,
    ) = paparazzi.snapshot(name) {
        GsTheme {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                DsShell(current = DsTab.LOG, onSelect = {}, drawerContent = { }) { openDrawer ->
                    DsLogScreen(
                        state = stateWith(rows),
                        unread = 0,
                        onBell = {},
                        onMenu = openDrawer,
                        onLoadMonth = {},
                        onExport = { _, _ -> },
                        onRefresh = {},
                        onObjection = { null },
                    )
                }
            }
        }
    }

    @Test
    fun statesOne() =
        shot(
            "states-1",
            listOf(
                day(23, "accepted", "حاضر", "2026-12-23T05:58:00Z", 300.0, 300.0, 0, site = "موقع العمل", shiftName = "صباحي", shiftStart = "8:00 ص", note = "في الموعد"),
                day(22, "accepted", "حاضر", "2026-12-22T06:18:00Z", 300.0, 282.0, 18, 18.0, "موقع العمل", "صباحي", "8:00 ص", "تأخير 18 د"),
            ),
        )

    @Test
    fun statesTwo() =
        shot(
            "states-2",
            listOf(
                day(21, "accepted", "حاضر", "2026-12-21T06:12:00Z", 300.0, 300.0, 12, null, "موقع العمل", "صباحي", "8:00 ص", "تأخير 12 د"),
                day(20, "review", "محتاج مراجعة", "2026-12-20T09:30:00Z", site = "موقع تاني", siteMismatch = true),
            ),
        )

    @Test
    fun statesThree() =
        shot(
            "states-3",
            listOf(
                day(19, "accepted", "حاضر", "2026-12-19T05:55:00Z", 300.0, 300.0, 0, site = "موقع العمل", note = "في الموعد"),
                day(18, "accepted", "حاضر", "2026-12-18T05:58:00Z", 300.0, 300.0, 0, site = "موقع العمل", shiftName = "صباحي", shiftStart = "8:00 ص", note = "في الموعد"),
            ),
        )

    @Test
    fun statesFour() =
        shot(
            "states-4",
            listOf(
                day(17, "rest_paid", "راحة", net = 300.0),
                day(16, "leave_paid", "إجازة"),
            ),
        )

    @Test
    fun statesFive() =
        shot(
            "states-5",
            listOf(
                day(15, "absent", "غياب"),
            ),
        )
}
