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
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityOptionsCompat
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.goldenshine.employee.data.AppState
import com.goldenshine.employee.data.DemoData
import com.goldenshine.employee.data.Phase
import com.goldenshine.employee.domain.AttendanceRow
import com.goldenshine.employee.domain.BonusRow
import com.goldenshine.employee.ui.design.D
import com.goldenshine.employee.ui.design.DsDrawerBody
import com.goldenshine.employee.ui.design.DsExpenseScreen
import com.goldenshine.employee.ui.design.DsHomeScreen
import com.goldenshine.employee.ui.design.DsLogScreen
import com.goldenshine.employee.ui.design.DsNotificationsScreen
import com.goldenshine.employee.ui.design.DsPenaltiesScreen
import com.goldenshine.employee.ui.design.DsProfileScreen
import com.goldenshine.employee.ui.design.DsShell
import com.goldenshine.employee.ui.design.DsTab
import com.goldenshine.employee.ui.design.DsUpdateScreen
import com.goldenshine.employee.ui.design.DsWeeklyLeaveScreen
import com.goldenshine.employee.ui.screens.LoginScreen
import com.goldenshine.employee.ui.screens.PayslipScreen
import com.goldenshine.employee.ui.screens.SplashScreen
import com.goldenshine.employee.ui.theme.GsTheme
import org.junit.Rule
import org.junit.Test

/**
 * The three screens of the approved design (login, splash, change password) at Mohammed's phone
 * size, light and dark, so the design can be compared against what the app actually draws.
 */
class DemoPreviewRenderTest {
    @get:Rule
    val paparazzi =
        Paparazzi(
            deviceConfig = DeviceConfig.PIXEL_6.copy(screenWidth = 1080, screenHeight = 2400, softButtons = false),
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

    @Test
    fun loginLight() =
        shot("demo-01-login-light", dark = false) {
            LoginScreen(state = AppState(phase = Phase.SIGNED_OUT), onSignIn = { _, _ -> null }, onChangeFirstPassword = { _, _ -> null })
        }

    /** 18 Dec 2026: the first screen the app shows — login, with the session restoring behind it. */
    @Test
    fun loginBootingLight() =
        shot("demo-36-login-booting-light", dark = false) {
            LoginScreen(
                state = AppState(phase = Phase.BOOTING),
                booting = true,
                onSignIn = { _, _ -> null },
                onChangeFirstPassword = { _, _ -> null },
            )
        }

    @Test
    fun loginDark() =
        shot("demo-02-login-dark", dark = true) {
            LoginScreen(state = AppState(phase = Phase.SIGNED_OUT), onSignIn = { _, _ -> null }, onChangeFirstPassword = { _, _ -> null })
        }

    @Test
    fun splashLight() =
        shot("demo-03-splash-light", dark = false) {
            SplashScreen(state = AppState(phase = Phase.BOOTING), onRetry = {})
        }

    /** The splash as a capture: the 1.8s sequence, so the animation is a thing you can watch. */
    @Test
    fun splashLightAnimation() =
        paparazzi.gif(name = "demo-03b-splash-light-anim", start = 0L, end = 1800L, fps = 10) {
            GsTheme(dark = false) { SplashScreen(state = AppState(phase = Phase.BOOTING), onRetry = {}) }
        }

    @Test
    fun splashDarkAnimation() =
        paparazzi.gif(name = "demo-04b-splash-dark-anim", start = 0L, end = 1800L, fps = 10) {
            GsTheme(dark = true) { SplashScreen(state = AppState(phase = Phase.BOOTING), onRetry = {}) }
        }

    @Test
    fun splashDark() =
        shot("demo-04-splash-dark", dark = true) {
            SplashScreen(state = AppState(phase = Phase.BOOTING), onRetry = {})
        }

    @Test
    fun homeLight() = shot("demo-11-home-light", dark = false) { HomeShot(freshState()) }

    @Test
    fun homeDark() = shot("demo-12-home-dark", dark = true) { HomeShot(freshState()) }

    @Test
    fun homeCheckedInLight() = shot("demo-13-home-checked-light", dark = false) { HomeShot(demoState()) }

    @Test
    fun logLight() =
        shot("demo-14-log-light", dark = false) {
            DsLogScreen(state = demoState(), unread = 2, onBell = {}, onMenu = {}, onLoadMonth = {}, onExport = { _, _ -> })
        }

    /** The demo month with a bonus row and the full attendance list, for the log's renders. */
    private fun logState(): AppState {
        val base = demoState()
        val month =
            com.goldenshine.employee.core.GsClock
                .nowDate()
                .take(7)
        return base.copy(
            attendance = DemoData.attendance,
            bonuses =
                listOf(
                    BonusRow(
                        id = "demo-bonus-1",
                        employeeId = DemoData.EMPLOYEE_ID,
                        month = month,
                        amount = 200.0,
                        reason = "مكافأة أداء",
                        approvedAt = "$month-10T10:00:00+02:00",
                    ),
                ),
        )
    }

    /** The log's own feed, from the demo month: the الكل tab, exactly as the app draws it. */
    @Test
    fun logAll() =
        shot("demo-14-log-all", dark = false) {
            DsLogScreen(
                state = logState(),
                unread = 2,
                onBell = {},
                onMenu = {},
                onLoadMonth = {},
                onExport = { _, _ -> },
                initialTab = 0,
            )
        }

    /**
     * 17 Dec 2026, his shape: the log as a table filled from `gs_my_month_days` — التاريخ / الحركة /
     * الموقع / وقت / ملاحظات / القيمة. This state is exactly what the server returns for the demo
     * month, so the picture shows the real screen and not the old card list.
     */
    private fun serverLogState(): AppState {
        val base = logState()
        val month =
            com.goldenshine.employee.core.GsClock
                .nowDate()
                .take(7)
        val calc =
            com.goldenshine.employee.domain.MonthCalc(
                month = month,
                attendanceDays = 4,
                absences = listOf("$month-03", "$month-06"),
                restPaid = emptyList(),
                restPending = emptyList(),
                dailyWage = 200.0,
                late = emptyList(),
                lateTotal = 0.0,
                lastCountedDay = 15,
                days =
                    listOf(
                        com.goldenshine.employee.domain.MonthCalc.DayRow(
                            "$month-01",
                            "present",
                            "11:00 م",
                            "المستشفى السعودي الالماني بالإسكندرية",
                            200.0,
                            0,
                            false,
                        ),
                        com.goldenshine.employee.domain.MonthCalc
                            .DayRow("$month-02", "present", "09:55 ص", "موقع تجريبي", 200.0, 115, false),
                        com.goldenshine.employee.domain.MonthCalc
                            .DayRow("$month-03", "absent", null, null, null, null, null),
                        com.goldenshine.employee.domain.MonthCalc
                            .DayRow("$month-04", "present", "12:13 ص", "موقع تجريبي", 200.0, 211, false),
                        com.goldenshine.employee.domain.MonthCalc
                            .DayRow("$month-05", "rest_paid", null, null, 200.0, null, null),
                        com.goldenshine.employee.domain.MonthCalc
                            .DayRow("$month-06", "absent", null, null, null, null, null),
                    ),
                // The money block the green card prints: the server's own figures for the month.
                money =
                    com.goldenshine.employee.domain.MonthCalc.MonthMoney(
                        paidDays = 5,
                        grossPay = 1000.0,
                        absentTotal = 0.0,
                        restPaidTotal = 200.0,
                        restPendingTotal = 0.0,
                        extrasCount = 0,
                        extrasTotal = 0.0,
                        bonusTotal = 200.0,
                        penaltiesTotal = 50.0,
                        expensesTotal = 1000.0,
                        deductionsTotal = 1000.0,
                        net = 150.0,
                        logAllTotal = 150.0,
                        logPresentTotal = 1000.0,
                        logExtraTotal = 0.0,
                        logBonusTotal = 200.0,
                        logPenaltyTotal = 50.0,
                        logExpenseTotal = 1000.0,
                        absentDays = 2,
                        exportPresentDays = 4,
                        exportAbsentDays = 2,
                        exportNet = 150.0,
                    ),
                movements =
                    listOf(
                        // A late deduction the server already charged on its own day, with the punch it used.
                        com.goldenshine.employee.domain.MonthCalc.Movement(
                            "$month-02",
                            "خصم تأخير",
                            "موقع تجريبي",
                            "09:55 ص",
                            50.0,
                            "تأخير ١١٥ د",
                            null,
                            null,
                        ),
                        com.goldenshine.employee.domain.MonthCalc
                            .Movement("$month-09", "سلفة", null, null, 1000.0, "مصاريف أسبوعية", null, null),
                        com.goldenshine.employee.domain.MonthCalc.Movement(
                            "$month-11",
                            "جزاء",
                            null,
                            null,
                            50.0,
                            "التأخر عن العمل بدون إذن أكثر من ساعة",
                            "مدير التشغيل",
                            null,
                        ),
                        com.goldenshine.employee.domain.MonthCalc
                            .Movement("$month-12", "مكافأة", null, null, 200.0, "مكافأة أداء", null, null),
                    ),
            )
        return base.copy(monthCalc = base.monthCalc + (month to calc))
    }

    /** Two day cards only, so both late shapes fit in one picture: charged, and minutes without money. */
    @Test
    fun logDayCardsCompact() =
        shot("demo-18-log-day-cards", dark = false) {
            val base = serverLogState()
            val month =
                com.goldenshine.employee.core.GsClock
                    .nowDate()
                    .take(7)
            val key = base.monthCalc.keys.first()
            val calc =
                base.monthCalc.getValue(key).copy(
                    days =
                        listOf(
                            com.goldenshine.employee.domain.MonthCalc.DayRow(
                                "$month-02",
                                "present",
                                "09:55 ص",
                                "موقع تجريبي",
                                200.0,
                                115,
                                true,
                                net = 150.0,
                                notes = "تأخير ١١٥ دقيقة",
                            ),
                            com.goldenshine.employee.domain.MonthCalc.DayRow(
                                "$month-04",
                                "present",
                                "7:52 ص",
                                "موقع تجريبي",
                                200.0,
                                0,
                                false,
                                net = 200.0,
                                notes = "في الموعد",
                            ),
                        ),
                    movements =
                        listOf(
                            com.goldenshine.employee.domain.MonthCalc.Movement(
                                "$month-02",
                                "خصم تأخير",
                                "موقع تجريبي",
                                "09:55 ص",
                                50.0,
                                "تأخير ١١٥ د",
                                null,
                                null,
                            ),
                        ),
                )
            DsLogScreen(
                state = base.copy(monthCalc = base.monthCalc + (key to calc)),
                unread = 2,
                onBell = {},
                onMenu = {},
                onLoadMonth = {},
                onExport = { _, _ -> },
                initialTab = 1,
            )
        }

    // The day cards on their own tab: a day with a charged late deduction, and one with minutes only.

    /** 18 Dec 2026, his approved month sheet, rendered on its own so the grid can be checked. */
    @Test
    fun monthSheetLight() =
        shot("demo-26-month-sheet-light", dark = false) {
            androidx.compose.foundation.layout.Box(
                modifier =
                    androidx.compose.ui.Modifier
                        .fillMaxSize()
                        // the sheet's own surface, so the picture reads like the sheet that opens
                        .background(com.goldenshine.employee.ui.design.D.card),
                contentAlignment = androidx.compose.ui.Alignment.BottomCenter,
            ) {
                com.goldenshine.employee.ui.design.DsMonthSheet(
                    month = java.time.YearMonth.now(),
                    onPick = {},
                )
            }
        }

    @Test
    fun logDaysServer() =
        shot("demo-17-log-days", dark = false) {
            DsLogScreen(
                state = serverLogState(),
                unread = 2,
                onBell = {},
                onMenu = {},
                onLoadMonth = {},
                onExport = { _, _ -> },
                initialTab = 1,
            )
        }

    /**
     * 18 Dec 2026, his order: one picture per day type, each showing the whole card down to its bottom
     * edge, so the الصافي row is visible on a present-late day, a paid rest and an absence alike.
     */
    private fun singleDayShot(
        name: String,
        keepMovements: Boolean = false,
        rowFor: (String) -> com.goldenshine.employee.domain.MonthCalc.DayRow,
    ) = shot(name, dark = false) {
        val base = serverLogState()
        val key = base.monthCalc.keys.first()
        val calc =
            base.monthCalc.getValue(key).copy(
                days = listOf(rowFor(key)),
                movements = if (keepMovements) base.monthCalc.getValue(key).movements else emptyList(),
            )
        DsLogScreen(
            state = base.copy(monthCalc = base.monthCalc + (key to calc)),
            unread = 2,
            onBell = {},
            onMenu = {},
            onLoadMonth = {},
            onExport = { _, _ -> },
            initialTab = 1,
        )
    }

    @Test
    fun netRowPresentLate() =
        singleDayShot("demo-19-net-present-late", keepMovements = true) { m ->
            com.goldenshine.employee.domain.MonthCalc.DayRow(
                "$m-02",
                "present",
                "09:55 ص",
                "موقع تجريبي",
                200.0,
                115,
                true,
                net = 150.0,
                notes = "تأخير ١١٥ دقيقة",
            )
        }

    @Test
    fun netRowRestPaid() =
        singleDayShot("demo-20-net-rest-paid") { m ->
            com.goldenshine.employee.domain.MonthCalc.DayRow(
                "$m-05",
                "rest_paid",
                null,
                null,
                200.0,
                null,
                null,
                net = 200.0,
                notes = "راحة مدفوعة",
            )
        }

    @Test
    fun netRowAbsent() =
        singleDayShot("demo-21-net-absent") { m ->
            com.goldenshine.employee.domain.MonthCalc.DayRow(
                "$m-06",
                "absent",
                null,
                null,
                null,
                null,
                null,
            )
        }

    @Test
    fun logTableServer() =
        shot("demo-16-log-table", dark = false) {
            DsLogScreen(
                state = serverLogState(),
                unread = 2,
                onBell = {},
                onMenu = {},
                onLoadMonth = {},
                onExport = { _, _ -> },
                initialTab = 0,
            )
        }

    /** The same screen on المصاريف: the employee's own money requests and where each one stands. */
    @Test
    fun logExpense() =
        shot("demo-14-log-expense", dark = false) {
            DsLogScreen(
                state = logState(),
                unread = 2,
                onBell = {},
                onMenu = {},
                onLoadMonth = {},
                onExport = { _, _ -> },
                initialTab = 5,
            )
        }

    @Test
    fun logAllDark() =
        shot("demo-14-log-all-dark", dark = true) {
            DsLogScreen(
                state = logState(),
                unread = 2,
                onBell = {},
                onMenu = {},
                onLoadMonth = {},
                onExport = { _, _ -> },
                initialTab = 0,
            )
        }

    @Test
    fun logExpenseDark() =
        shot("demo-14-log-expense-dark", dark = true) {
            DsLogScreen(
                state = logState(),
                unread = 2,
                onBell = {},
                onMenu = {},
                onLoadMonth = {},
                onExport = { _, _ -> },
                initialTab = 5,
            )
        }

    @Test
    fun logDark() =
        shot("demo-15-log-dark", dark = true) {
            DsLogScreen(state = demoState(), unread = 2, onBell = {}, onMenu = {}, onLoadMonth = {}, onExport = { _, _ -> })
        }

    @Test
    fun leavesLight() =
        shot("demo-16-leaves-light", dark = false) {
            DsWeeklyLeaveScreen(state = demoState(), unread = 2, onBell = {}, onMenu = {}, onConfirm = { null })
        }

    @Test
    fun leavesDark() =
        shot("demo-17-leaves-dark", dark = true) {
            DsWeeklyLeaveScreen(state = demoState(), unread = 2, onBell = {}, onMenu = {}, onConfirm = { null })
        }

    /**
     * 17 Dec 2026: the screen printing the server's own figures — a fixed day is absent, this week's
     * pick is Thursday, and «٢ من ٤» is what `my_weekly_day_off()` returned, not a local count.
     */
    @Test
    fun leavesFromServer() =
        shot("leaves-from-server", dark = false) {
            DsWeeklyLeaveScreen(
                state =
                    demoState().let { base ->
                        base.copy(
                            // No fixed day in the file, so the week's own pick is what the screen shows.
                            profile = base.profile?.copy(dayOff = 0),
                            weeklyDayOff = 4,
                            weeklyDayOffFixed = 0,
                            weeklyDaysUsed = 2,
                            weeklyDaysLimit = 4,
                            weeklyDayOffRead = true,
                        )
                    },
                unread = 2,
                onBell = {},
                onMenu = {},
                onConfirm = { null },
            )
        }

    /**
     * 17 Dec 2026, his rule: the pick is a request until an admin decides, and the screen prints the
     * state the server holds plus every past pick with its date and state.
     */
    @Test
    fun leavesPendingFromServer() =
        shot("leaves-pending", dark = false) {
            DsWeeklyLeaveScreen(
                state =
                    demoState().let { base ->
                        base.copy(
                            profile = base.profile?.copy(dayOff = 0),
                            weeklyDayOff = 4,
                            weeklyDayOffFixed = 0,
                            weeklyDaysUsed = 1,
                            weeklyDaysLimit = 4,
                            weeklyDayOffRead = true,
                            weeklyStatus = "pending",
                            weeklyHistory =
                                listOf(
                                    com.goldenshine.employee.domain.WeeklyLeaveRow(
                                        weekStart = "2026-12-13",
                                        leaveDate = "2026-12-17",
                                        day = 4,
                                        status = "pending",
                                        decidedAt = null,
                                        note = null,
                                    ),
                                    com.goldenshine.employee.domain.WeeklyLeaveRow(
                                        weekStart = "2026-12-06",
                                        leaveDate = "2026-12-10",
                                        day = 4,
                                        status = "approved",
                                        decidedAt = "2026-12-06T10:12:00Z",
                                        note = null,
                                    ),
                                    com.goldenshine.employee.domain.WeeklyLeaveRow(
                                        weekStart = "2026-11-29",
                                        leaveDate = "2026-12-03",
                                        day = 4,
                                        status = "rejected",
                                        decidedAt = "2026-11-29T09:40:00Z",
                                        note = "اليوم مزدحم في الموقع",
                                    ),
                                ),
                        )
                    },
                unread = 2,
                onBell = {},
                onMenu = {},
                onConfirm = { null },
            )
        }

    @Test
    fun leavesApprovedFromServer() =
        shot("leaves-approved", dark = false) {
            DsWeeklyLeaveScreen(
                state =
                    demoState().let { base ->
                        base.copy(
                            profile = base.profile?.copy(dayOff = 0),
                            weeklyDayOff = 4,
                            weeklyDayOffFixed = 0,
                            weeklyDaysUsed = 2,
                            weeklyDaysLimit = 4,
                            weeklyDayOffRead = true,
                            weeklyStatus = "approved",
                            weeklyHistory =
                                listOf(
                                    com.goldenshine.employee.domain.WeeklyLeaveRow(
                                        weekStart = "2026-12-13",
                                        leaveDate = "2026-12-17",
                                        day = 4,
                                        status = "approved",
                                        decidedAt = "2026-12-13T08:20:00Z",
                                        note = null,
                                    ),
                                    com.goldenshine.employee.domain.WeeklyLeaveRow(
                                        weekStart = "2026-12-06",
                                        leaveDate = "2026-12-10",
                                        day = 4,
                                        status = "approved",
                                        decidedAt = "2026-12-06T10:12:00Z",
                                        note = null,
                                    ),
                                ),
                        )
                    },
                unread = 2,
                onBell = {},
                onMenu = {},
                onConfirm = { null },
            )
        }

    @Test
    fun penaltiesLight() =
        shot("demo-18-penalties-light", dark = false) {
            DsPenaltiesScreen(unread = 2, onBell = {}, onBack = {})
        }

    @Test
    fun penaltiesDark() =
        shot("demo-19-penalties-dark", dark = true) {
            DsPenaltiesScreen(unread = 2, onBell = {}, onBack = {})
        }

    @Test
    fun expenseLight() =
        shot("demo-20-expense-light", dark = false) {
            DsExpenseScreen(
                state = demoState(),
                unread = 2,
                onBell = {},
                onMenu = {},
                onRequest = { com.goldenshine.employee.domain.AdvanceSubmission.Queued },
                onEdit = { _, _ -> null },
                onCancel = { null },
            )
        }

    /** 18 Dec 2026, his order: the confirmation window over the expense screen it came from. */
    @Test
    fun expenseSentLight() =
        shot("demo-22-expense-sent-light", dark = false) {
            androidx.compose.foundation.layout.Box {
                DsExpenseScreen(
                    state = demoState(),
                    unread = 2,
                    onBell = {},
                    onMenu = {},
                    onRequest = { com.goldenshine.employee.domain.AdvanceSubmission.Sent },
                    onEdit = { _, _ -> null },
                    onCancel = { null },
                )
                com.goldenshine.employee.ui.design
                    .DsSentDialog(amount = 180.0, onDone = {})
            }
        }

    @Test
    fun expenseEditedLight() =
        shot("demo-23-expense-edited-light", dark = false) {
            androidx.compose.foundation.layout.Box {
                DsExpenseScreen(
                    state = demoState(),
                    unread = 2,
                    onBell = {},
                    onMenu = {},
                    onRequest = { com.goldenshine.employee.domain.AdvanceSubmission.Sent },
                    onEdit = { _, _ -> null },
                    onCancel = { null },
                )
                com.goldenshine.employee.ui.design.DsSentDialog(
                    amount = 180.0,
                    onDone = {},
                    title = "تم تعديل الطلب",
                )
            }
        }

    @Test
    fun expenseDeletedLight() =
        shot("demo-24-expense-deleted-light", dark = false) {
            androidx.compose.foundation.layout.Box {
                DsExpenseScreen(
                    state = demoState(),
                    unread = 2,
                    onBell = {},
                    onMenu = {},
                    onRequest = { com.goldenshine.employee.domain.AdvanceSubmission.Sent },
                    onEdit = { _, _ -> null },
                    onCancel = { null },
                )
                com.goldenshine.employee.ui.design.DsSentDialog(
                    amount = 180.0,
                    onDone = {},
                    title = "تم حذف الطلب",
                )
            }
        }

    @Test
    fun expenseDeleteConfirmLight() =
        shot("demo-25-expense-delete-confirm-light", dark = false) {
            androidx.compose.foundation.layout.Box {
                DsExpenseScreen(
                    state = demoState(),
                    unread = 2,
                    onBell = {},
                    onMenu = {},
                    onRequest = { com.goldenshine.employee.domain.AdvanceSubmission.Sent },
                    onEdit = { _, _ -> null },
                    onCancel = { null },
                )
                com.goldenshine.employee.ui.design.DsDeleteConfirmDialog(
                    amount = 180.0,
                    onConfirm = {},
                    onDismiss = {},
                )
            }
        }

    @Test
    fun expenseDark() =
        shot("demo-21-expense-dark", dark = true) {
            DsExpenseScreen(
                state = demoState(),
                unread = 2,
                onBell = {},
                onMenu = {},
                onRequest = { com.goldenshine.employee.domain.AdvanceSubmission.Queued },
                onEdit = { _, _ -> null },
                onCancel = { null },
            )
        }

    @Test
    fun profileLight() =
        shot("demo-22-profile-light", dark = false) {
            DsProfileScreen(state = demoState(), unread = 2, onBell = {}, onMenu = {}, onOpenPayslip = {})
        }

    @Test
    fun profileDark() =
        shot("demo-23-profile-dark", dark = true) {
            DsProfileScreen(state = demoState(), unread = 2, onBell = {}, onMenu = {}, onOpenPayslip = {})
        }

    @Test
    fun drawerLight() =
        shot("demo-24-drawer-light", dark = false) {
            Box(Modifier.fillMaxSize().background(D.page)) {
                Box(Modifier.width(300.dp).fillMaxHeight()) {
                    DsDrawerBody(
                        state = demoState(),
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
    fun drawerDark() =
        shot("demo-25-drawer-dark", dark = true) {
            Box(Modifier.fillMaxSize().background(D.page)) {
                Box(Modifier.width(300.dp).fillMaxHeight()) {
                    DsDrawerBody(
                        state = demoState(),
                        dark = true,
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
    fun notificationsLight() =
        shot("demo-26-notifications-light", dark = false) {
            DsNotificationsScreen(state = demoState(), unread = 2, onBell = {
            }, onMenu = {}, onBack = {}, onMarkRead = {}, onMarkAllRead = {}, onLoadLocalRejections = {})
        }

    @Test
    fun notificationsDark() =
        shot("demo-27-notifications-dark", dark = true) {
            DsNotificationsScreen(state = demoState(), unread = 2, onBell = {
            }, onMenu = {}, onBack = {}, onMarkRead = {}, onMarkAllRead = {}, onLoadLocalRejections = {})
        }

    @Composable
    private fun HomeShot(state: AppState) {
        DsHomeScreen(
            state = state,
            unread = 2,
            onBell = {},
            onMenu = {},
            onOpenLog = {},
            onCheckIn = { _, _ -> null },
            onCheckInPreflight = { null },
            onSiteHere = { null },
            onRetrySync = {},
            onDismissError = {},
        )
    }

    // ---- the real frame: the four-icon bar and the drawer, exactly as the app shows them ----

    @Test
    fun shellHomeLight() =
        shot("demo-30-shell-home-light", dark = false) {
            DsShell(current = DsTab.FINGER, onSelect = {}, drawerContent = { }) { HomeShot(freshState()) }
        }

    @Test
    fun shellHomeDark() =
        shot("demo-31-shell-home-dark", dark = true) {
            DsShell(current = DsTab.FINGER, onSelect = {}, drawerContent = { }) { HomeShot(freshState()) }
        }

    @Test
    fun shellLogLight() =
        shot("demo-32-shell-log-light", dark = false) {
            DsShell(current = DsTab.LOG, onSelect = {}, drawerContent = { }) {
                DsLogScreen(state = demoState(), unread = 2, onBell = {}, onMenu = {}, onLoadMonth = {}, onExport = { _, _ -> })
            }
        }

    @Test
    fun shellLeavesLight() =
        shot("demo-33-shell-leaves-light", dark = false) {
            DsShell(current = DsTab.LEAVES, onSelect = {}, drawerContent = { }) {
                DsWeeklyLeaveScreen(state = demoState(), unread = 2, onBell = {}, onMenu = {}, onConfirm = { null })
            }
        }

    /**
     * 18 Dec 2026: the screen for an employee whose file has no fixed day — he picks one of the seven
     * and confirms, with the week's request sitting under the button.
     */
    @Test
    fun shellLeavesPickLight() =
        shot("demo-27-shell-leaves-pick-light", dark = false) {
            val base = demoState()
            val pickState =
                base.copy(
                    profile = base.profile?.copy(dayOff = 0),
                    weeklyDayOffFixed = 0,
                    weeklyDayOff = 7,
                    weeklyDaysUsed = 1,
                    weeklyDaysLimit = 4,
                    weeklyHistory =
                        listOf(
                            com.goldenshine.employee.domain.WeeklyLeaveRow(
                                weekStart =
                                    java.time.LocalDate
                                        .now()
                                        .toString(),
                                leaveDate =
                                    java.time.LocalDate
                                        .now()
                                        .toString(),
                                day = 7,
                                status = "pending",
                                decidedAt = null,
                                note = null,
                            ),
                        ),
                )
            DsShell(current = DsTab.LEAVES, onSelect = {}, drawerContent = { }) {
                DsWeeklyLeaveScreen(state = pickState, unread = 2, onBell = {}, onMenu = {}, onConfirm = { null })
            }
        }

    @Test
    fun shellExpenseLight() =
        shot("demo-34-shell-expense-light", dark = false) {
            DsShell(current = DsTab.EXPENSE, onSelect = {}, drawerContent = { }) {
                DsExpenseScreen(
                    state = demoState(),
                    unread = 2,
                    onBell = {},
                    onMenu = {},
                    onRequest = { com.goldenshine.employee.domain.AdvanceSubmission.Queued },
                    onEdit = { _, _ -> null },
                    onCancel = { null },
                )
            }
        }

    @Test
    fun shellProfileLight() =
        shot("demo-35-shell-profile-light", dark = false) {
            DsShell(current = DsTab.FINGER, onSelect = {}, drawerContent = { }) {
                DsProfileScreen(state = demoState(), unread = 2, onBell = {}, onMenu = {}, onOpenPayslip = {})
            }
        }

    // ---- the green total card follows the open tab ----

    private fun logTab(
        name: String,
        index: Int,
        dark: Boolean = false,
    ) = shot(name, dark = dark) {
        DsLogScreen(
            state = demoState(),
            unread = 2,
            onBell = {},
            onMenu = {},
            onLoadMonth = {},
            onExport = { _, _ -> },
            initialTab = index,
        )
    }

    @Test
    fun logTabPresent() = logTab("demo-36-log-tab-present", 1)

    @Test
    fun logTabRequests() = logTab("demo-37-log-tab-requests", 2)

    @Test
    fun logTabPenalty() = logTab("demo-38-log-tab-penalty", 4)

    @Test
    fun logTabExpense() = logTab("demo-39-log-tab-expense", 5)

    @Test
    fun logTabBonus() = logTab("demo-40-log-tab-bonus", 3)

    // ---- the final review set: every screen, both themes, inside the real frame ----

    private fun shellShot(
        name: String,
        dark: Boolean,
        tab: DsTab,
        body: @Composable () -> Unit,
    ) = shot(name, dark = dark) {
        DsShell(current = tab, onSelect = {}, drawerContent = { }) { body() }
    }

    private fun logTabShot(
        name: String,
        dark: Boolean,
        index: Int,
    ) = shellShot(name, dark, DsTab.LOG) {
        DsLogScreen(
            state = demoState(),
            unread = 2,
            onBell = {},
            onMenu = {},
            onLoadMonth = {},
            onExport = { _, _ -> },
            initialTab = index,
        )
    }

    private val screens =
        listOf(
            Triple("home", DsTab.FINGER, 0),
            Triple("log-all", DsTab.LOG, 0),
            Triple("log-present", DsTab.LOG, 1),
            Triple("log-requests", DsTab.LOG, 2),
            Triple("log-bonus", DsTab.LOG, 3),
            Triple("log-penalty", DsTab.LOG, 4),
            Triple("log-expense", DsTab.LOG, 5),
            Triple("leaves", DsTab.LEAVES, -1),
            Triple("penalties", DsTab.FINGER, -2),
            Triple("expense", DsTab.EXPENSE, -1),
            Triple("profile", DsTab.FINGER, -3),
            Triple("notifications", DsTab.FINGER, -4),
        )

    @Test
    fun finalLight() {
        screens.forEach { (name, tab, index) ->
            shellShot("final-$name-light", false, tab) {
                when {
                    name == "home" -> HomeShot(demoState())
                    index >= 0 && tab == DsTab.LOG ->
                        DsLogScreen(
                            state = demoState(),
                            unread = 2,
                            onBell = {},
                            onMenu = {},
                            onLoadMonth = {},
                            onExport = { _, _ -> },
                            initialTab = index,
                        )
                    name == "leaves" -> DsWeeklyLeaveScreen(state = demoState(), unread = 2, onBell = {}, onMenu = {}, onConfirm = { null })
                    name == "penalties" -> DsPenaltiesScreen(unread = 2, onBell = {}, onBack = {})
                    name == "expense" ->
                        DsExpenseScreen(
                            state = demoState(),
                            unread = 2,
                            onBell = {},
                            onMenu = {},
                            onRequest = { com.goldenshine.employee.domain.AdvanceSubmission.Queued },
                            onEdit = { _, _ -> null },
                            onCancel = { null },
                        )
                    name == "profile" ->
                        DsProfileScreen(
                            state = demoState(),
                            unread = 2,
                            onBell = {},
                            onMenu = {},
                            onOpenPayslip = {},
                        )
                    else ->
                        DsNotificationsScreen(
                            state = demoState(),
                            unread = 2,
                            onBell = {},
                            onMenu = {},
                            onBack = {},
                            onMarkRead = {},
                            onMarkAllRead = {},
                            onLoadLocalRejections = {},
                        )
                }
            }
        }
    }

    @Test
    fun finalDark() {
        screens.forEach { (name, tab, index) ->
            shellShot("final-$name-dark", true, tab) {
                when {
                    name == "home" -> HomeShot(demoState())
                    index >= 0 && tab == DsTab.LOG ->
                        DsLogScreen(
                            state = demoState(),
                            unread = 2,
                            onBell = {},
                            onMenu = {},
                            onLoadMonth = {},
                            onExport = { _, _ -> },
                            initialTab = index,
                        )
                    name == "leaves" -> DsWeeklyLeaveScreen(state = demoState(), unread = 2, onBell = {}, onMenu = {}, onConfirm = { null })
                    name == "penalties" -> DsPenaltiesScreen(unread = 2, onBell = {}, onBack = {})
                    name == "expense" ->
                        DsExpenseScreen(
                            state = demoState(),
                            unread = 2,
                            onBell = {},
                            onMenu = {},
                            onRequest = { com.goldenshine.employee.domain.AdvanceSubmission.Queued },
                            onEdit = { _, _ -> null },
                            onCancel = { null },
                        )
                    name == "profile" ->
                        DsProfileScreen(
                            state = demoState(),
                            unread = 2,
                            onBell = {},
                            onMenu = {},
                            onOpenPayslip = {},
                        )
                    else ->
                        DsNotificationsScreen(
                            state = demoState(),
                            unread = 2,
                            onBell = {},
                            onMenu = {},
                            onBack = {},
                            onMarkRead = {},
                            onMarkAllRead = {},
                            onLoadLocalRejections = {},
                        )
                }
            }
        }
    }

    /**
     * The admin switches the late-deduction tiers off: the late minutes must still read on the card
     * and in the notes row, and only «خصم تأخير» and الصافي change.
     */
    @Test
    fun logNoLateDeductionLight() =
        shot("final-log-nolate-light", dark = false) {
            val off = demoState()
            DsLogScreen(
                state = off,
                unread = 2,
                onBell = {},
                onMenu = {},
                onLoadMonth = {},
                onExport = { _, _ -> },
                initialTab = 0,
            )
        }

    @Test
    fun logNoLateDeductionDark() =
        shot("final-log-nolate-dark", dark = true) {
            val off = demoState()
            DsLogScreen(
                state = off,
                unread = 2,
                onBell = {},
                onMenu = {},
                onLoadMonth = {},
                onExport = { _, _ -> },
                initialTab = 0,
            )
        }

    /** Tapping «رسالة من الإدارة» opens the message itself, since it has no screen of its own. */
    @Test
    fun notificationsMessageOpen() =
        shot("final-notifications-message-light", dark = false) {
            DsNotificationsScreen(
                state = demoState(),
                unread = 2,
                onBell = {},
                onMenu = {},
                onBack = {},
                onMarkRead = {},
                onMarkAllRead = {},
                onLoadLocalRejections = {},
                initialOpen = "demo-n-4",
            )
        }

    /** The update downloading inside the app: percentage, bar, and no external link anywhere. */
    @Test
    fun updateDownloading() =
        shot("final-update-downloading", dark = false) {
            DsUpdateScreen(
                update =
                    com.goldenshine.employee.domain.AppUpdateRow(
                        build = 22,
                        version = "2.28.8-demo",
                        url = "https://goldenshine-apk.pages.dev/goldenshine-demo-2-28-8-22.apk",
                        required = false,
                        notes = "تحسينات في السجل والإشعارات، وإصلاح أنيميشن تسجيل الحضور.",
                    ),
                installedBuild = 21,
                onBack = {},
                initialProgress = 0.42f,
            )
        }

    /**
     * راتبي in the demo build: the month must price from the demo state, not print «تعذر تحميل
     * بيانات الشهر». The state here is what the demo branch of loadPayroll leaves behind.
     */
    @Test
    fun payslipDemo() =
        shot("final-payslip-demo", dark = false) {
            val month =
                com.goldenshine.employee.core.GsClock
                    .monthKey()
            val base =
                com.goldenshine.employee.data.DemoData
                    .signedIn()
            val rules = base.monthRules[month] ?: base.rules
            val reads =
                com.goldenshine.employee.domain.PayReads(
                    attendance = true,
                    deductions = true,
                    extras = true,
                    penalties = true,
                    pay = true,
                )
            val days =
                base.attendance
                    .filter { it.employeeId == base.profile?.id && it.day.startsWith(month) }
                    .map { it.day }
                    .toSet()
            val st =
                base.copy(
                    monthRules = base.monthRules + (month to rules),
                    confirmedPayAttendance = base.confirmedPayAttendance + (month to days),
                    deductionsRead = true,
                    extraShiftsRead = true,
                    penaltiesRead = true,
                    payReads = base.payReads + (month to reads),
                )
            PayslipScreen(
                state = st,
                onLoadMonth = { m ->
                    if (st.attendanceMonths.contains(m)) null else "لا يوجد شهر $m"
                },
            )
        }

    // ---- the two demo fixtures every render above draws from ----
    // (restored 17 Dec 2026 after the dead-screen cleanup, from the construction the file used:
    //  DemoData.signedIn() for the signed-in person, plus today's own check-in for demoState.)

    private fun freshState(): AppState = DemoData.signedIn()

    private fun demoState(): AppState {
        val base = DemoData.signedIn()
        val today =
            com.goldenshine.employee.core.GsClock
                .nowDate()
        return base.copy(
            attendance =
                listOf(
                    AttendanceRow(
                        employeeId = DemoData.EMPLOYEE_ID,
                        siteId = "demo-site-1",
                        day = today,
                        at = "${today}T09:02:00+02:00",
                        viaGps = true,
                        accuracy = 8.0,
                        pointName = "فرع سموحة",
                    ),
                ),
            attendanceMonths = base.attendanceMonths + today.take(7),
        )
    }
}
