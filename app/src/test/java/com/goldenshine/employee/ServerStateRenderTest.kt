package com.goldenshine.employee

import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.core.app.ActivityOptionsCompat
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.goldenshine.employee.core.GsClock
import com.goldenshine.employee.data.AppState
import com.goldenshine.employee.data.DemoData
import com.goldenshine.employee.domain.MonthCalc
import com.goldenshine.employee.domain.PayReads
import com.goldenshine.employee.domain.ReadKey
import com.goldenshine.employee.domain.ReadStatus
import com.goldenshine.employee.ui.design.DsExpensesListScreen
import com.goldenshine.employee.ui.design.DsLogScreen
import com.goldenshine.employee.ui.design.DsProfileScreen
import com.goldenshine.employee.ui.screens.PayslipScreen
import com.goldenshine.employee.ui.theme.GsTheme
import org.junit.Rule
import org.junit.Test

/**
 * 18 Dec 2026, the owner's proof: the same three screens with the server answering and with no answer
 * at all. With an answer every figure is the server's; with none it is «—» and one clear line, never a
 * number the phone worked out for itself.
 */
class ServerStateRenderTest {
    @get:Rule
    val paparazzi =
        Paparazzi(
            deviceConfig = DeviceConfig.PIXEL_6.copy(screenWidth = 1080, screenHeight = 2400, softButtons = false),
        )

    private val fakeRegistryOwner =
        object : ActivityResultRegistryOwner {
            override val activityResultRegistry =
                object : ActivityResultRegistry() {
                    override fun <I, O> onLaunch(
                        requestCode: Int,
                        contract: ActivityResultContract<I, O>,
                        input: I,
                        options: ActivityOptionsCompat?,
                    ) = Unit
                }
        }

    private fun shot(
        name: String,
        content: @Composable () -> Unit,
    ) {
        paparazzi.snapshot(name) {
            GsTheme(dark = false) {
                CompositionLocalProvider(
                    LocalLayoutDirection provides LayoutDirection.Rtl,
                    LocalActivityResultRegistryOwner provides fakeRegistryOwner,
                ) { content() }
            }
        }
    }

    /** What the server's own functions answered for the month: the money block and the day rows. */
    private fun answeredState(): AppState {
        val base = DemoData.signedIn()
        val month = GsClock.monthKey()
        val calc =
            MonthCalc(
                month = month,
                attendanceDays = 4,
                absences = listOf("$month-06"),
                restPaid = listOf("$month-05"),
                restPending = emptyList(),
                dailyWage = 200.0,
                late = emptyList(),
                lateTotal = 50.0,
                lastCountedDay = 17,
                money =
                    MonthCalc.MonthMoney(
                        paidDays = 5,
                        grossPay = 1000.0,
                        absentTotal = 0.0,
                        restPaidTotal = 200.0,
                        restPendingTotal = 0.0,
                        extrasCount = 1,
                        extrasTotal = 150.0,
                        bonusTotal = 200.0,
                        penaltiesTotal = 50.0,
                        expensesTotal = 1000.0,
                        deductionsTotal = 1000.0,
                        net = 300.0,
                        logAllTotal = 300.0,
                        logPresentTotal = 1000.0,
                        logExtraTotal = 150.0,
                        logBonusTotal = 200.0,
                        logPenaltyTotal = 50.0,
                        logExpenseTotal = 1000.0,
                        absentDays = 1,
                        exportPresentDays = 5,
                        exportAbsentDays = 1,
                        exportNet = 300.0,
                    ),
                days =
                    listOf(
                        MonthCalc.DayRow("$month-04", "present", "8:02 ص", "فرع سموحة", 200.0, 0, false, net = 200.0, notes = "في الموعد"),
                        MonthCalc.DayRow("$month-05", "rest_paid", null, null, 200.0, null, null, net = 200.0),
                        MonthCalc.DayRow("$month-06", "absent", null, null, null, null, null, net = null),
                    ),
                movements =
                    listOf(
                        MonthCalc.Movement("$month-09", "سلفة", null, null, 1000.0, "مصاريف أسبوعية", null, null),
                        MonthCalc.Movement("$month-11", "جزاء", null, null, 50.0, "تأخر بدون إذن", "مدير التشغيل", null),
                        MonthCalc.Movement("$month-12", "مكافأة", null, null, 200.0, "مكافأة أداء", null, null),
                    ),
            )
        val reads = PayReads(attendance = true, deductions = true, extras = true, penalties = true, pay = true)
        return base.copy(
            monthCalc = base.monthCalc + (month to calc),
            payReads = base.payReads + (month to reads),
            attendanceMonths = base.attendanceMonths + month,
            // 18 Dec 2026: the month read answered. Without this line the screens print «—» even when
            // the figures are here — that was the incident, and this is what pins it.
            reads = base.reads + (ReadKey.Month to ReadStatus.Ok),
        )
    }

    /** The server did not answer: no month block at all. */
    private fun silentState(): AppState =
        DemoData
            .signedIn()
            .copy(
                monthCalc = emptyMap(),
                payReads = emptyMap(),
                reads = DemoData.signedIn().reads + (ReadKey.Month to ReadStatus.Failed),
            )

    @Test
    fun payslipServerAnswered() =
        shot("proof-payslip-answered") {
            PayslipScreen(state = answeredState(), onLoadMonth = { null }, onBack = {})
        }

    @Test
    fun payslipServerSilent() =
        shot("proof-payslip-silent") {
            PayslipScreen(state = silentState(), onLoadMonth = { null }, onBack = {})
        }

    @Test
    fun logServerAnswered() =
        shot("proof-log-answered") {
            DsLogScreen(
                state = answeredState(),
                unread = 2,
                onBell = {},
                onMenu = {},
                onLoadMonth = {},
                onExport = { _, _ -> },
                initialTab = 0,
            )
        }

    @Test
    fun logServerSilent() =
        shot("proof-log-silent") {
            DsLogScreen(
                state = silentState(),
                unread = 2,
                onBell = {},
                onMenu = {},
                onLoadMonth = {},
                onExport = { _, _ -> },
                initialTab = 0,
            )
        }

    @Test
    fun profileServerAnswered() =
        shot("proof-profile-answered") {
            DsProfileScreen(state = answeredState(), unread = 2, onBell = {}, onMenu = {}, onOpenPayslip = {})
        }

    @Test
    fun profileServerSilent() =
        shot("proof-profile-silent") {
            DsProfileScreen(state = silentState(), unread = 2, onBell = {}, onMenu = {}, onOpenPayslip = {})
        }

    @Test
    fun expensesListServerAnswered() =
        shot("proof-expenses-answered") {
            DsExpensesListScreen(
                state = answeredState(),
                unread = 2,
                onBell = {},
                onMenu = {},
                onNewRequest = {},
            )
        }

    @Test
    fun expensesListServerSilent() =
        shot("proof-expenses-silent") {
            DsExpensesListScreen(
                state = silentState(),
                unread = 2,
                onBell = {},
                onMenu = {},
                onNewRequest = {},
            )
        }
}
