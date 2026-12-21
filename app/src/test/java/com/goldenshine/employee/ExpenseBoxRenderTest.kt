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
import com.goldenshine.employee.domain.AdvanceSubmission
import com.goldenshine.employee.domain.MonthCalc
import com.goldenshine.employee.domain.Permissions
import com.goldenshine.employee.domain.ReadKey
import com.goldenshine.employee.domain.ReadStatus
import com.goldenshine.employee.ui.design.DsExpenseScreen
import com.goldenshine.employee.ui.theme.GsTheme
import org.junit.Rule
import org.junit.Test

/**
 * 19 Dec 2026, his note «Text box محتاج يصغر شنه»: the amount box on طلب مصاريف is one line tall
 * (58dp) instead of the 90dp it was. The green border, the corners, the type and the place of «EGP»
 * outside the box are untouched — this picture is the proof of that, with the screen in its normal
 * answered state: the approved total from the server, and the send button the server's permission
 * brings.
 */
class ExpenseBoxRenderTest {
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

    /** The screen as the server leaves it: its answer in hand, and the permission that draws the button. */
    private fun answered(): AppState {
        val base = DemoData.signedIn()
        val month = GsClock.monthKey()
        val calc =
            MonthCalc(
                month = month,
                attendanceDays = 4,
                absences = emptyList(),
                restPaid = emptyList(),
                restPending = emptyList(),
                dailyWage = 200.0,
                late = emptyList(),
                lateTotal = 0.0,
                lastCountedDay = 17,
                money =
                    MonthCalc.MonthMoney(
                        paidDays = 4,
                        grossPay = 800.0,
                        absentTotal = 0.0,
                        restPaidTotal = 0.0,
                        restPendingTotal = 0.0,
                        extrasCount = 0,
                        extrasTotal = 0.0,
                        bonusTotal = 0.0,
                        penaltiesTotal = 0.0,
                        expensesTotal = 430.0,
                        deductionsTotal = 430.0,
                        net = 370.0,
                        logAllTotal = 370.0,
                        logPresentTotal = 800.0,
                        logExtraTotal = 0.0,
                        logBonusTotal = 0.0,
                        logPenaltyTotal = 0.0,
                        logExpenseTotal = 430.0,
                        absentDays = 0,
                        exportPresentDays = 4,
                        exportAbsentDays = 0,
                        exportNet = 370.0,
                    ),
            )
        return base.copy(
            permissions =
                Permissions(
                    role = "technician",
                    roleLabel = "فني",
                    appAccess = true,
                    reason = null,
                    perms = mapOf(Permissions.MODULE_ACCOUNT to mapOf(Permissions.ACTION_CREATE to true)),
                ),
            monthCalc = base.monthCalc + (month to calc),
            reads = base.reads + (ReadKey.Month to ReadStatus.Ok),
        )
    }

    @Test
    fun expenseAmountBoxOneLineTall() =
        shot("proof-expense-box") {
            DsExpenseScreen(
                state = answered(),
                unread = 2,
                onBell = {},
                onMenu = {},
                onRequest = { AdvanceSubmission.Queued },
                onEdit = { _, _ -> null },
                onCancel = { null },
            )
        }
}
