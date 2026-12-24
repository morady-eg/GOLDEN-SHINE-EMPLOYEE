package com.goldenshine.employee

import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityOptionsCompat
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.goldenshine.employee.core.GsClock
import com.goldenshine.employee.data.AppState
import com.goldenshine.employee.data.Phase
import com.goldenshine.employee.domain.AppUpdateRow
import com.goldenshine.employee.domain.DeviceRow
import com.goldenshine.employee.domain.GsRole
import com.goldenshine.employee.domain.PenaltyItem
import com.goldenshine.employee.domain.Profile
import com.goldenshine.employee.domain.ServerPay
import com.goldenshine.employee.ui.design.DsAwaitingScreen
import com.goldenshine.employee.ui.design.DsChangePasswordScreen
import com.goldenshine.employee.ui.design.DsDevicePendingScreen
import com.goldenshine.employee.ui.design.DsDevicesScreen
import com.goldenshine.employee.ui.design.DsDrawerBody
import com.goldenshine.employee.ui.design.DsForceUpdateScreen
import com.goldenshine.employee.ui.design.DsPenaltiesScreen
import com.goldenshine.employee.ui.design.DsShell
import com.goldenshine.employee.ui.design.DsTab
import com.goldenshine.employee.ui.design.DsUpdateScreen
import com.goldenshine.employee.ui.design.DsWeeklyLeaveScreen
import com.goldenshine.employee.ui.screens.PayslipScreen
import com.goldenshine.employee.ui.theme.GsTheme
import org.junit.Rule
import org.junit.Test

/** Batch three: drawer, payslip, leaves, penalties, devices, password, the gate screens and the updater. */
class ThirdBatchRenderTest {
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

    private val pay =
        ServerPay(
            month = GsClock.monthKey(),
            status = "open",
            // 23 Dec 2026 — أرقام مطابقة لحساب حقيقي على الإنتاج (حساب 7، شهر 12): أساس 9,000،
            // يومية 300، مدفوعة يومين (حضور 1 + إجازة 1)، راحة 0، غياب 21، جزاءات ومصاريف صفر،
            // صافي 600 = 2 × 300. الأرقام دي sample props للرندر، مش رد سيرفر.
            baseAmount = 9000.0,
            baseDays = 30,
            amountPresent = 300.0,
            paidAmountTotal = 600.0,
            salary = 9000.0,
            amountRest = 0.0,
            amountLeave = 300.0,
            baseSalaryAtMonthEnd = 9000.0,
            dailyRate = 300.0,
            daysPresent = 1,
            daysAbsent = 21,
            daysRest = 0,
            daysLeave = 1,
            absenceDeduction = 0.0,
            latenessDeduction = 0.0,
            penalties = 0.0,
            bonuses = 0.0,
            extras = 0.0,
            expenses = 0.0,
            settlementDays = 0,
            settlementAmount = 0.0,
            reviewHoldDays = 0,
            daysTotal = 2,
            reviewHoldAmount = 0.0,
            carryIn = 0.0,
            carryOut = 0.0,
            net = 600.0,
            monthNote = null,
            noSalary = false,
        )

    private val state =
        AppState(
            phase = Phase.SIGNED_IN,
            profile = me,
            attendanceMonths = setOf(GsClock.monthKey()),
            payBase = 6000.0,
            serverPay = mapOf(GsClock.monthKey() to pay),
        )

    private val update =
        AppUpdateRow(
            build = 199,
            version = "2.30.48",
            url = "https://example.com/goldenshine-2-30-48.apk",
            required = true,
            notes = "إصلاحات في البصمة والكشف",
        )

    private class NoLaunchRegistry : ActivityResultRegistry() {
        override fun <I, O> onLaunch(
            requestCode: Int,
            contract: ActivityResultContract<I, O>,
            input: I,
            options: ActivityOptionsCompat?,
        ) = Unit
    }

    private val fakeRegistryOwner =
        object : ActivityResultRegistryOwner {
            override val activityResultRegistry: ActivityResultRegistry = NoLaunchRegistry()
        }

    private fun shot(
        name: String,
        content: @Composable () -> Unit,
    ) {
        paparazzi.snapshot(name) {
            GsTheme {
                CompositionLocalProvider(
                    LocalLayoutDirection provides LayoutDirection.Rtl,
                    LocalActivityResultRegistryOwner provides fakeRegistryOwner,
                ) { content() }
            }
        }
    }

    @Test
    fun drawer() =
        shot("09-drawer") {
            Box(modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.45f))) {
                Box(
                    modifier = Modifier.align(Alignment.TopEnd).fillMaxHeight().width(320.dp),
                ) {
                    DsDrawerBody(
                        state = state,
                        dark = false,
                        onToggleDark = {},
                        onProfile = {},
                        onChangePassword = {},
                        onPenalties = {},
                        onLeaves = {},
                        onPayslip = {},
                        onSignOut = {},
                    )
                }
            }
        }

    @Test
    fun payslip() =
        shot("10-payslip") {
            DsShell(DsTab.FINGER, {}, { }) {
                PayslipScreen(state = state, onLoadMonth = { null })
            }
        }

    /** 23 Dec 2026 — نفس الكشف لما السيرفر يبعت أكتر من فترة أجر: سطر لكل فترة + الملاحظة تحته. */
    @Test
    fun payslipWithDayWagePeriods() =
        shot("10b-payslip-periods") {
            val mixed =
                pay.copy(
                    dayWagePeriods =
                        listOf(
                            com.goldenshine.employee.domain.DayWagePeriod("1 إلى 15", "300.00", 1),
                            com.goldenshine.employee.domain.DayWagePeriod("16 إلى 31", "320.00", 1),
                        ),
                    // 300 + 320 = 620، والأيام المدفوعة 2 — نفس حساب السيرفر.
                    net = 620.0,
                    daysTotal = 2,
                    basicUsedNote = "متوسط مرجح للأساس كل يوم مدفوع — يطلع أعلى من آخر أساس لما الأساس يزيد في نص الشهر",
                    daysRest = 0,
                )
            DsShell(DsTab.FINGER, {}, { }) {
                PayslipScreen(
                    state = AppState(phase = Phase.SIGNED_IN, profile = me, serverPay = mapOf(GsClock.monthKey() to mixed)),
                    onLoadMonth = { null },
                )
            }
        }

    @Test
    fun leaves() =
        shot("11-leaves") {
            DsShell(DsTab.LEAVES, {}, { }) { open ->
                DsWeeklyLeaveScreen(state = state, unread = 0, onBell = {}, onMenu = open, onConfirm = { null })
            }
        }

    @Test
    fun penalties() =
        shot("12-penalties") {
            DsShell(DsTab.FINGER, {}, { }) { open ->
                DsPenaltiesScreen(
                    unread = 0,
                    onBell = {},
                    onBack = {},
                    catalog =
                        listOf(
                            PenaltyItem(id = "p1", sort = 1, titleAr = "تأخير", valueDays = 0.5, fixedValue = true, active = true),
                            PenaltyItem(id = "p2", sort = 2, titleAr = "غياب بدون إذن", valueDays = 1.0, fixedValue = true, active = true),
                            PenaltyItem(id = "p3", sort = 3, titleAr = "مخالفة سلامة", valueDays = 0.0, fixedValue = false, active = true),
                        ),
                )
            }
        }

    @Test
    fun devices() =
        shot("13-devices") {
            DsShell(DsTab.FINGER, {}, { }) {
                DsDevicesScreen(
                    thisDeviceId = "dev-1",
                    onLoad = {
                        listOf(
                            DeviceRow(
                                deviceId = "dev-1",
                                label = "Samsung A52 — الجهاز ده",
                                status = "approved",
                                createdAt = "2026-12-01",
                                lastSeenAt = "2026-12-22",
                            ),
                            DeviceRow(
                                deviceId = "dev-2",
                                label = "Redmi Note 12",
                                status = "approved",
                                createdAt = "2026-11-14",
                                lastSeenAt = "2026-12-18",
                            ),
                        )
                    },
                    onRemove = { null },
                    onRemoveAll = { null },
                    onBack = {},
                )
            }
        }

    @Test
    fun changePassword() =
        shot("14-change-password") {
            DsShell(DsTab.FINGER, {}, { }) {
                DsChangePasswordScreen(onChange = { _, _ -> null }, onDone = {})
            }
        }

    @Test
    fun forceUpdate() =
        shot("15-gate-force-update") {
            DsForceUpdateScreen(update = update, installedBuild = 198, installedVersion = "2.30.47")
        }

    @Test
    fun devicePending() =
        shot("16-gate-device-pending") {
            DsDevicePendingScreen(
                deviceName = "Samsung A52",
                employeeNo = "1042",
                onRefresh = { null },
                onSignOut = {},
            )
        }

    @Test
    fun awaiting() =
        shot("17-gate-awaiting") {
            DsAwaitingScreen(rows = emptyList(), onRefresh = { null }, onCancel = { null }, onBack = {})
        }

    @Test
    fun updater() =
        shot("18-update-screen") {
            DsUpdateScreen(update = update, installedBuild = 198, onBack = {}, initialProgress = 0.42f)
        }
}
