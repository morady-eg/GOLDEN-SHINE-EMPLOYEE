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
import com.goldenshine.employee.domain.AttendanceRow
import com.goldenshine.employee.domain.ChainRow
import com.goldenshine.employee.domain.GsRole
import com.goldenshine.employee.domain.Profile
import com.goldenshine.employee.domain.WeeklyLeaveRow
import com.goldenshine.employee.ui.design.DsExpensesListScreen
import com.goldenshine.employee.ui.design.DsLogScreen
import com.goldenshine.employee.ui.design.DsShell
import com.goldenshine.employee.ui.design.DsTab
import com.goldenshine.employee.ui.design.DsWeeklyLeaveScreen
import com.goldenshine.employee.ui.theme.GsTheme
import org.junit.Rule
import org.junit.Test

/**
 * 23 Dec 2026 — الشاشات التلاتة بمحتوى حقيقي مش فاضي: صفوف حضور بحالاتها، طلبات مصاريف
 * معلقة ومكتملة وملغية، وسجل إجازات فيه معلق ومعتمد. الصور دي هي اللي بتتحكم على الشيب.
 */
class RealDataRenderTest {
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

    private val month = GsClock.monthKey()

    private fun day(n: Int) = "$month-${n.toString().padStart(2, '0')}"

    private fun att(
        n: Int,
        at: String,
        code: String,
        ar: String,
        note: String = "",
        late: Int? = null,
        review: Boolean = false,
    ) = AttendanceRow(
        id = "att-$n",
        employeeId = me.id,
        siteId = "site-1",
        day = day(n),
        at = "${day(n)}T$at:00",
        viaGps = true,
        accuracy = 12.0,
        pointName = "الموقع الرئيسي",
        siteName = "الجولدن شاين - الإسكندرية",
        shiftStart = "09:30",
        shiftName = "صباحي",
        needsReview = review,
        statusAr = ar,
        statusCode = code,
        serverNote = note,
        lateMinutes = late,
        dayValue = 200.0,
    )

    private val attendance =
        listOf(
            att(21, "09:48", "accepted", "حاضر", note = "تأخير 18 د", late = 18),
            att(20, "09:31", "accepted", "حاضر"),
            att(19, "12:10", "review", "محتاج مراجعة", note = "بصمة برة الوردية", review = true),
            att(18, "00:00", "absent", "غياب"),
            att(17, "00:00", "rest_paid", "راحة"),
            att(16, "09:27", "accepted", "حاضر", note = "مكافأة 20"),
        )

    private val chain =
        listOf(
            ChainRow(
                id = "adv-1",
                kind = "advance",
                employeeId = me.id,
                detail = "مصاريف أسبوعية",
                amount = 500.0,
                stage = 1,
                date = day(21),
                createdAt = "${day(21)}T10:00:00",
                receivedAt = null,
                ref = "ADV-7712",
                statusLabel = "معلق",
            ),
            ChainRow(
                id = "adv-2",
                kind = "advance",
                employeeId = me.id,
                detail = "مصاريف أسبوعية",
                amount = 300.0,
                stage = 2,
                date = day(14),
                createdAt = "${day(14)}T09:12:00",
                receivedAt = "${day(14)}T13:40:00",
                ref = "ADV-7590",
                statusLabel = "معتمد",
            ),
            ChainRow(
                id = "adv-3",
                kind = "advance",
                employeeId = me.id,
                detail = "مصاريف أسبوعية",
                amount = 250.0,
                stage = 3,
                date = day(9),
                createdAt = "${day(9)}T08:30:00",
                receivedAt = null,
                ref = "CAN-4401",
                closedReason = "ألغاه صاحب الطلب",
                statusLabel = "ملغي من الموظف",
            ),
        )

    private val leaves =
        listOf(
            WeeklyLeaveRow(weekStart = day(14), leaveDate = day(18), day = 5, status = "approved", decidedAt = "${day(13)}T18:00:00", note = null, statusLabel = "معتمد"),
            WeeklyLeaveRow(weekStart = day(21), leaveDate = day(25), day = 5, status = "pending", decidedAt = null, note = null, statusLabel = "معلق"),
        )

    private val state =
        AppState(
            phase = Phase.SIGNED_IN,
            profile = me,
            attendance = attendance,
            attendanceMonths = setOf(month),
            chain = chain,
            weeklyDayOff = 5,
            weeklyDaysUsed = 1,
            weeklyDaysLimit = 4,
            weeklyHistory = leaves,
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
    fun logFull() =
        shot("40-log-full") {
            DsShell(DsTab.LOG, {}, { }) { open ->
                DsLogScreen(state = state, unread = 2, onBell = {}, onMenu = open, onLoadMonth = {}, onExport = { _, _ -> })
            }
        }

    @Test
    fun expensesFull() =
        shot("41-expenses-full") {
            DsShell(DsTab.EXPENSE, {}, { }) { open ->
                DsExpensesListScreen(state = state, unread = 2, onBell = {}, onMenu = open, onNewRequest = {})
            }
        }

    @Test
    fun leavesFull() =
        shot("42-leaves-full") {
            DsShell(DsTab.LEAVES, {}, { }) { open ->
                DsWeeklyLeaveScreen(state = state, unread = 2, onBell = {}, onMenu = open, onConfirm = { null })
            }
        }
}
