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
import com.goldenshine.employee.data.Phase
import com.goldenshine.employee.domain.GsRole
import com.goldenshine.employee.domain.Profile
import com.goldenshine.employee.ui.design.DsExpenseScreen
import com.goldenshine.employee.ui.design.DsExpensesListScreen
import com.goldenshine.employee.ui.design.DsLogScreen
import com.goldenshine.employee.ui.design.DsNotificationsScreen
import com.goldenshine.employee.ui.design.DsProfileScreen
import com.goldenshine.employee.ui.design.DsShell
import com.goldenshine.employee.ui.design.DsTab
import com.goldenshine.employee.ui.theme.GsTheme
import org.junit.Rule
import org.junit.Test

/** Batch two: the log, the expense request, the expense list, the inbox and the profile. */
class SecondBatchRenderTest {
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

    private val state = AppState(phase = Phase.SIGNED_IN, profile = me, attendanceMonths = setOf(GsClock.monthKey()))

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
    fun log() =
        shot("04-log") {
            DsShell(DsTab.LOG, {}, { }) { open ->
                DsLogScreen(state = state, unread = 0, onBell = {}, onMenu = open, onLoadMonth = {}, onExport = { _, _ -> })
            }
        }

    @Test
    fun expense() =
        shot("05-expense") {
            DsShell(DsTab.EXPENSE, {}, { }) { open ->
                DsExpenseScreen(
                    state = state,
                    unread = 0,
                    onBell = {},
                    onMenu = open,
                    onRequest = { com.goldenshine.employee.domain.AdvanceSubmission.Sent },
                    onEdit = { _, _ -> null },
                    onCancel = { null },
                )
            }
        }

    @Test
    fun expenseList() =
        shot("06-expense-list") {
            DsShell(DsTab.EXPENSE, {}, { }) { open ->
                DsExpensesListScreen(state = state, unread = 0, onBell = {}, onMenu = open, onNewRequest = {})
            }
        }

    @Test
    fun notifications() =
        shot("07-notifications") {
            DsShell(DsTab.FINGER, {}, { }) { open ->
                DsNotificationsScreen(
                    state = state,
                    unread = 0,
                    onBell = {},
                    onMenu = open,
                    onBack = {},
                    onMarkRead = {},
                    onMarkAllRead = {},
                    onLoadLocalRejections = {},
                )
            }
        }

    @Test
    fun profile() =
        shot("08-profile") {
            DsShell(DsTab.FINGER, {}, { }) { open ->
                DsProfileScreen(state = state, unread = 0, onBell = {}, onMenu = open, onOpenPayslip = {})
            }
        }
}
