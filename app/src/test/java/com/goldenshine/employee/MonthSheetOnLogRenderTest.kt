package com.goldenshine.employee

import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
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
import com.goldenshine.employee.ui.design.D
import com.goldenshine.employee.ui.design.DsLogScreen
import com.goldenshine.employee.ui.design.DsMonthSheet
import com.goldenshine.employee.ui.theme.GsTheme
import org.junit.Rule
import org.junit.Test
import java.time.YearMonth

/**
 * 19 Dec 2026, his question: how does he pick another month in السجل? This is the answer as a picture —
 * the log with «اختار الشهر» open over it: the year with its two arrows and the twelve months as a
 * grid. The sheet is the shipped one (DsMonthSheet), and the surface under it is the bottom sheet's
 * own: the same scrim, the same corners, the same drag handle. Nothing is redesigned for this shot.
 */
class MonthSheetOnLogRenderTest {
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

    private fun monthState(): AppState {
        val base = DemoData.signedIn()
        val month = GsClock.monthKey()
        val calc =
            MonthCalc(
                month = month,
                attendanceDays = 2,
                absences = listOf("$month-06"),
                restPaid = emptyList(),
                restPending = emptyList(),
                dailyWage = 200.0,
                late = emptyList(),
                lateTotal = 0.0,
                lastCountedDay = 17,
                money =
                    MonthCalc.MonthMoney(
                        paidDays = 2,
                        grossPay = 400.0,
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
                        logPresentTotal = 400.0,
                        logExtraTotal = 0.0,
                        logBonusTotal = 0.0,
                        logPenaltyTotal = 0.0,
                        logExpenseTotal = 0.0,
                        absentDays = 1,
                        exportPresentDays = 2,
                        exportAbsentDays = 1,
                        exportNet = 200.0,
                    ),
                days =
                    listOf(
                        MonthCalc.DayRow("$month-06", "absent", null, null, null, null, null, net = null),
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
    fun logWithMonthSheetOpen() =
        shot("proof-month-sheet") {
            Box(modifier = Modifier.fillMaxSize()) {
                DsLogScreen(
                    state = monthState(),
                    unread = 2,
                    onBell = {},
                    onMenu = {},
                    onLoadMonth = {},
                    onExport = { _, _ -> },
                    initialTab = 0,
                )
                // The modal's own scrim, then its surface: same corners, same drag handle as Material 3.
                Box(modifier = Modifier.fillMaxSize().background(Color(0x52000000)))
                Column(
                    modifier =
                        Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                            .background(D.card),
                ) {
                    Box(
                        modifier =
                            Modifier
                                .padding(top = 22.dp, bottom = 22.dp)
                                .width(32.dp)
                                .height(4.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(D.line)
                                .align(Alignment.CenterHorizontally),
                    )
                    DsMonthSheet(month = YearMonth.now(), onPick = {})
                }
            }
        }
}
