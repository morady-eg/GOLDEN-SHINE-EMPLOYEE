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
 * 19 Dec 2026, his order: every punch shows in السجل at once, today included, and the one that waits
 * for him carries a single mark — «محتاج مراجعة». Two states only: normal, and waiting for review.
 * This picture is the log as he will read it: today (19 December, 12:59 م, موقع تجريبي) and an earlier
 * day waiting for review.
 */
class LogReviewChipRenderTest {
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
        dark: Boolean,
        content: @Composable () -> Unit,
    ) {
        paparazzi.snapshot(name) {
            GsTheme(dark = dark) {
                CompositionLocalProvider(
                    LocalLayoutDirection provides LayoutDirection.Rtl,
                    LocalActivityResultRegistryOwner provides fakeRegistryOwner,
                ) { content() }
            }
        }
    }

    private fun monthState(): AppState {
        val base = DemoData.signedIn()
        val month = GsClock.monthKey()
        val calc =
            MonthCalc(
                month = month,
                attendanceDays = 3,
                absences = emptyList(),
                restPaid = emptyList(),
                restPending = emptyList(),
                dailyWage = 200.0,
                late = emptyList(),
                lateTotal = 0.0,
                lastCountedDay = 19,
                money =
                    MonthCalc.MonthMoney(
                        paidDays = 3,
                        grossPay = 600.0,
                        absentTotal = 0.0,
                        restPaidTotal = 0.0,
                        restPendingTotal = 0.0,
                        extrasCount = 0,
                        extrasTotal = 0.0,
                        bonusTotal = 0.0,
                        penaltiesTotal = 0.0,
                        expensesTotal = 0.0,
                        deductionsTotal = 0.0,
                        net = 600.0,
                        logAllTotal = 600.0,
                        logPresentTotal = 600.0,
                        logExtraTotal = 0.0,
                        logBonusTotal = 0.0,
                        logPenaltyTotal = 0.0,
                        logExpenseTotal = 0.0,
                        absentDays = 0,
                        exportPresentDays = 3,
                        exportAbsentDays = 0,
                        exportNet = 600.0,
                    ),
                days =
                    listOf(
                        // today, the punch he just made — normal, no mark
                        MonthCalc.DayRow(
                            "$month-19",
                            "present",
                            "12:59 م",
                            "موقع تجريبي",
                            200.0,
                            0,
                            false,
                            net = 200.0,
                            notes = "في الموعد",
                            review = false,
                        ),
                        // an earlier punch the server is still waiting on — the one mark
                        MonthCalc.DayRow(
                            "$month-17",
                            "present",
                            "10:20 ص",
                            "موقع تجريبي",
                            200.0,
                            80,
                            false,
                            net = 200.0,
                            notes = "تأخير ٨٠ دقيقة",
                            review = true,
                        ),
                        MonthCalc.DayRow(
                            "$month-16",
                            "present",
                            "8:02 ص",
                            "فرع سموحة",
                            200.0,
                            0,
                            false,
                            net = 200.0,
                            notes = "في الموعد",
                            review = false,
                        ),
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
    fun logLight() =
        shot("proof-log-review-light", dark = false) {
            DsLogScreen(
                state = monthState(),
                unread = 2,
                onBell = {},
                onMenu = {},
                onLoadMonth = {},
                onExport = { _, _ -> },
                initialTab = 0,
            )
        }

    @Test
    fun logDark() =
        shot("proof-log-review-dark", dark = true) {
            DsLogScreen(
                state = monthState(),
                unread = 2,
                onBell = {},
                onMenu = {},
                onLoadMonth = {},
                onExport = { _, _ -> },
                initialTab = 0,
            )
        }
}
