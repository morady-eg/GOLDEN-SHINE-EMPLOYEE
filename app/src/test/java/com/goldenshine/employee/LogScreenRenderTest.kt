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
 * 23 Dec 2026 — شاشة السجل زي ما محمد شافها: كارت ٢٣ ديسمبر فيه «محتاج مراجعة» من السيرفر،
 * وكارت ٢٥ ديسمبر راحة مدفوعة، وزرار التقويم العائم تحت. الرسم ده للمراجعة بالعين،
 * والبيانات بروب للرندر مش رد سيرفر.
 */
class LogScreenRenderTest {
    @get:Rule
    val paparazzi =
        Paparazzi(
            deviceConfig = DeviceConfig.PIXEL_6.copy(screenWidth = 1080, screenHeight = 2400, softButtons = false),
        )

    private val me =
        Profile(
            id = "emp-fixture-1",
            name = "موظف تجريبي",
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

    private fun day(
        d: Int,
        code: String,
        ar: String,
        at: String = "",
        value: Double? = null,
        net: Double? = null,
        late: Int? = null,
        shiftName: String = "",
        shiftStart: String = "",
        note: String = "",
    ): AttendanceRow =
        AttendanceRow(
            employeeId = "emp-fixture-1",
            siteId = "1",
            day = "2026-12-" + String.format(java.util.Locale.ROOT, "%02d", d),
            at = at,
            viaGps = true,
            accuracy = 8.0,
            pointName = "موقع العمل",
            siteName = if (at.isBlank()) "" else "موقع العمل",
            statusCode = code,
            statusAr = ar,
            dayValue = value,
            dayNet = net,
            lateMinutes = late,
            shiftName = shiftName,
            shiftStart = shiftStart,
            serverNote = note,
        )

    private val december: List<AttendanceRow> =
        listOf(
            day(21, "accepted", "حاضر", "2026-12-21T04:58:00Z", 300.0, 300.0, 0, "صباحي", "8:00 ص", "في الموعد"),
            day(22, "accepted", "حاضر", "2026-12-22T05:02:00Z", 300.0, 300.0, 0, "صباحي", "8:00 ص", "في الموعد"),
            day(23, "review", "محتاج مراجعة", "2026-12-23T09:30:00Z"),
            day(24, "rest_paid", "راحة"),
            day(25, "rest_paid", "راحة", net = 300.0),
        )

    /** كشف الشهر زي ما `/payroll/:month/me` بيرجعه: أجر اليوم ٣٠٠، وصافي الشهر. */
    private val pay =
        ServerPay(
            month = "2026-12",
            status = "open",
            baseAmount = 2400.0,
            baseDays = 8,
            amountPresent = 1200.0,
            salary = 1200.0,
            amountRest = null,
            amountLeave = null,
            baseSalaryAtMonthEnd = 2400.0,
            dailyRate = 300.0,
            daysPresent = 4,
            daysAbsent = 0,
            daysRest = 2,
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
            daysTotal = 6,
            reviewHoldAmount = null,
            carryIn = null,
            carryOut = null,
            net = 2400.0,
            monthNote = null,
            noSalary = false,
        )

    private val state =
        AppState(
            phase = Phase.SIGNED_IN,
            profile = me,
            attendance = december,
            attendanceMonths = setOf("2026-12"),
            serverPay = mapOf("2026-12" to pay),
            reads = mapOf(ReadKey.Month to ReadStatus.Ok, ReadKey.Attendance to ReadStatus.Ok),
        )

    private fun shot(
        name: String,
        content: @Composable () -> Unit,
    ) {
        paparazzi.snapshot(name) {
            GsTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) { content() }
            }
        }
    }

    @Test
    fun logAllTab() =
        shot("log-all") {
            DsShell(current = DsTab.LOG, onSelect = {}, drawerContent = { }) { openDrawer ->
                DsLogScreen(
                    state = state,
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

    /** 23 Dec 2026 — كارت يوم فيه وردية محسومة: الموقع + وقت الوردية بس (من غير اسمها). */
    @Test
    fun logShiftRow() =
        shot("log-shift") {
            DsShell(current = DsTab.LOG, onSelect = {}, drawerContent = { }) { openDrawer ->
                DsLogScreen(
                    state =
                        state.copy(
                            attendance =
                                listOf(
                                    day(22, "accepted", "حاضر", "2026-12-22T05:02:00Z", 300.0, 300.0, 0, "صباحي", "8:00 ص", "في الموعد"),
                                    day(21, "accepted", "حاضر", "2026-12-21T04:58:00Z", 300.0, 300.0, 0, "صباحي", "8:00 ص", "في الموعد"),
                                ),
                        ),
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
