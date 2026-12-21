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
import com.goldenshine.employee.ui.design.DsLogScreen
import com.goldenshine.employee.ui.theme.GsTheme
import org.junit.Rule
import org.junit.Test

/**
 * 19 Dec 2026, his decision and his second condition: an absence costs the day's wage, so the card
 * prints «-200 EGP» in red from the wage the server sent — never a zero — and the card carries one
 * divider, not two. The present day beside it is unchanged.
 *
 * The day rows here are the server's own reply: an absence comes with no punch, no wage and no net,
 * and the month's `daily_wage` is what prices it. Nothing is added to the fixture to help the screen.
 */
class AbsentDayNetRenderTest {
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

    /** The month as the server answers it: one absence, one present day, and the month's own figures. */
    private fun twoDays(dailyWage: Double? = 200.0): AppState {
        val base = DemoData.signedIn()
        val month = GsClock.monthKey()
        val calc =
            MonthCalc(
                month = month,
                attendanceDays = 1,
                absences = listOf("$month-06"),
                restPaid = emptyList(),
                restPending = emptyList(),
                dailyWage = dailyWage,
                late = emptyList(),
                lateTotal = 0.0,
                lastCountedDay = 17,
                money =
                    MonthCalc.MonthMoney(
                        paidDays = 1,
                        grossPay = 200.0,
                        absentTotal = 0.0,
                        restPaidTotal = 0.0,
                        restPendingTotal = 0.0,
                        extrasCount = 0,
                        extrasTotal = 0.0,
                        bonusTotal = 0.0,
                        penaltiesTotal = 0.0,
                        expensesTotal = 0.0,
                        deductionsTotal = 0.0,
                        net = 200.0,
                        logAllTotal = 200.0,
                        logPresentTotal = 200.0,
                        logExtraTotal = 0.0,
                        logBonusTotal = 0.0,
                        logPenaltyTotal = 0.0,
                        logExpenseTotal = 0.0,
                        absentDays = 1,
                        exportPresentDays = 1,
                        exportAbsentDays = 1,
                        exportNet = 200.0,
                    ),
                days =
                    listOf(
                        // The server's own absent row: no punch, no wage, no net.
                        MonthCalc.DayRow("$month-06", "absent", null, null, null, null, null, net = null),
                        // The present day beside it, unchanged: its wage and its net as the server sent them.
                        MonthCalc.DayRow("$month-04", "present", "8:02 ص", "فرع سموحة", 200.0, 0, false, net = 200.0, notes = "في الموعد"),
                    ),
                movements = emptyList(),
            )
        val reads = PayReads(attendance = true, deductions = true, extras = true, penalties = true, pay = true)
        return base.copy(
            monthCalc = base.monthCalc + (month to calc),
            payReads = base.payReads + (month to reads),
            attendanceMonths = base.attendanceMonths + month,
            reads = base.reads + (ReadKey.Month to ReadStatus.Ok),
        )
    }

    @Test
    fun absentDayCostsTheWageAndCarriesOneDivider() =
        shot("proof-day-net") {
            DsLogScreen(
                state = twoDays(),
                unread = 2,
                onBell = {},
                onMenu = {},
                onLoadMonth = {},
                onExport = { _, _ -> },
                initialTab = 0,
            )
        }

    /** The server hid the salary: the absence has no figure to print, so the line is «—», never 0. */
    @Test
    fun absentDayWithNoWagePrintsNoNumber() =
        shot("proof-day-net-no-wage") {
            DsLogScreen(
                state = twoDays(dailyWage = null),
                unread = 2,
                onBell = {},
                onMenu = {},
                onLoadMonth = {},
                onExport = { _, _ -> },
                initialTab = 0,
            )
        }
}
