package com.goldenshine.employee

import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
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
import com.goldenshine.employee.domain.AttendanceRow
import com.goldenshine.employee.domain.AttendanceRules
import com.goldenshine.employee.domain.DeductionRow
import com.goldenshine.employee.domain.GsRole
import com.goldenshine.employee.domain.InboxRow
import com.goldenshine.employee.domain.PayReads
import com.goldenshine.employee.domain.PenaltyRow
import com.goldenshine.employee.domain.Profile
import com.goldenshine.employee.domain.ShiftDef
import com.goldenshine.employee.domain.Site
import com.goldenshine.employee.notify.NotificationAskDialog
import com.goldenshine.employee.ui.components.BarItem
import com.goldenshine.employee.ui.components.GsBottomBar
import com.goldenshine.employee.ui.components.GsComingSoon
import com.goldenshine.employee.ui.components.GsDrawerBody
import com.goldenshine.employee.ui.screens.ForgotPasswordScreen
import com.goldenshine.employee.ui.screens.LoginScreen
import com.goldenshine.employee.ui.screens.PayslipScreen
import com.goldenshine.employee.ui.screens.SplashScreen
import com.goldenshine.employee.ui.theme.Gs
import com.goldenshine.employee.ui.theme.GsTheme
import org.junit.Rule
import org.junit.Test

/**
 * Renders the screens Mohammed judges the app by, at his own phone's size, so we can look at them
 * without a device. No server, no repository: a fake AppState with plain data.
 */
class ScreensRenderTest {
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
            siteId = "site-1",
            jobTitle = "فني",
            shift = "صباحي",
            dayOff = 5,
            mustChangePassword = false,
        )

    private val site =
        Site(
            id = "site-1",
            name = "موقع سموحة",
            city = "الإسكندرية",
            status = "نشط",
            lat = 31.2156,
            lon = 29.9553,
            radiusMeters = 150.0,
            p2Name = "",
            p2Lat = null,
            p2Lon = null,
            p2RadiusMeters = null,
        )
    private val rules =
        AttendanceRules(
            shifts = listOf(ShiftDef(name = "صباحي", start = "08:00", grace = 15)),
            startByShift = mapOf("صباحي" to "08:00"),
            versioned = true,
        )
    private val inbox =
        listOf(
            InboxRow(
                id = "n1",
                title = "تم اعتماد طلب السلفة",
                body = "طلبك بقيمة 500 ج.م اتعتمد",
                kind = "advance",
                ref = "MR-1",
                createdAt = GsClock.nowDate(),
                readAt = null,
            ),
            InboxRow(
                id = "n2",
                title = "تذكير تسجيل الحضور",
                body = "ما زال مسجل حضورك النهاردة",
                kind = "reminder",
                ref = "",
                createdAt = GsClock.nowDate(),
                readAt = null,
            ),
            InboxRow(
                id = "n3",
                title = "جزاء معتمد",
                body = "جزاء بقيمة 50 ج.م على شهر ديسمبر",
                kind = "penalty",
                ref = "PN-1",
                createdAt = GsClock.nowDate(),
                readAt = null,
            ),
        )

    private val paidState =
        AppState(
            phase = Phase.SIGNED_IN,
            attendanceMonths = setOf(GsClock.monthKey()),
            profile = me.copy(dayOff = 1),
            sites = listOf(site),
            rules = rules,
            monthRules = mapOf(GsClock.monthKey() to rules),
            inbox = inbox,
            payBase = 10000.0,
            payExtraFixed = 250.0,
            deductionsRead = true,
            penaltiesRead = true,
            deductions =
                listOf(
                    DeductionRow(employeeId = me.id, kind = "expense", amount = 500.0, day = GsClock.nowDate(), approvedBy = "ops-fixture"),
                ),
            penalties = listOf(PenaltyRow(employeeId = me.id, amount = 50.0, day = GsClock.nowDate())),
        )

    /**
     * Invented figures, so a render carries nobody's record: a round base of 8000, six attendance
     * days, one round expense of 400 and one small penalty of 25. No id, name or phone here resolves
     * to a real account, and no figure was copied from the database.
     */
    private val fixtureProfile =
        me.copy(
            id = "emp-fixture-2",
            name = "موظف تجريبي",
            phone = "01000000000",
            dayOff = 0,
        )

    private val fixtureDays =
        listOf("04", "05", "06", "07", "08", "09").map { d ->
            AttendanceRow(
                employeeId = fixtureProfile.id,
                siteId = site.id,
                day = GsClock.monthKey() + "-" + d,
                at = GsClock.monthKey() + "-" + d + "T05:05:00Z",
                viaGps = true,
                accuracy = 12.0,
                pointName = "البوابة",
                siteName = site.name,
            )
        }

    private val fixtureState =
        AppState(
            phase = Phase.SIGNED_IN,
            attendanceMonths = setOf(GsClock.monthKey()),
            profile = fixtureProfile,
            sites = listOf(site),
            rules = rules,
            monthRules = mapOf(GsClock.monthKey() to rules),
            attendance = fixtureDays,
            payBase = 8000.0,
            deductionsRead = true,
            penaltiesRead = true,
            extraShiftsRead = true,
            deductions =
                listOf(
                    DeductionRow(employeeId = fixtureProfile.id, kind = "expense", amount = 400.0, day = GsClock.monthKey() + "-11"),
                ),
            penalties = listOf(PenaltyRow(employeeId = fixtureProfile.id, amount = 25.0, day = GsClock.monthKey() + "-05")),
            payReads =
                mapOf(
                    GsClock.monthKey() to
                        PayReads(
                            attendance = true,
                            deductions = true,
                            extras = true,
                            penalties = true,
                            pay = true,
                        ),
                ),
        )

    /** Three approved penalties in the shape `records.data` really has: type, amount, day, by. */
    private val penaltyFixtures =
        listOf(
            com.goldenshine.employee.domain.PenaltyRow(
                employeeId = "emp-1",
                amount = 50.0,
                day = GsClock.nowDate(),
                type = "تأخير صباحي",
                by = "م. أحمد",
            ),
            com.goldenshine.employee.domain.PenaltyRow(
                employeeId = "emp-1",
                amount = 100.0,
                day = GsClock.nowDate(),
                type = "غياب بدون إذن",
                by = "م. أحمد",
            ),
            com.goldenshine.employee.domain.PenaltyRow(
                employeeId = "emp-1",
                amount = 25.0,
                day = GsClock.nowDate(),
                type = "عدم ارتداء الزي",
                by = "م. سارة",
            ),
        )

    private val signedIn =
        AppState(
            phase = Phase.SIGNED_IN,
            attendanceMonths = setOf(GsClock.monthKey()),
            profile = me.copy(dayOff = 1),
            sites = listOf(site),
            rules = rules,
            monthRules = mapOf(GsClock.monthKey() to rules),
            inbox = inbox,
        )

    /**
     * The check-in card asks for location permission through rememberLauncherForActivityResult,
     * which needs an ActivityResultRegistryOwner. On a phone the Activity provides one; here the
     * registry never launches anything, it only has to exist.
     */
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

    private fun shotDark(
        name: String,
        content: @Composable () -> Unit,
    ) {
        paparazzi.snapshot(name) {
            GsTheme(dark = true) {
                CompositionLocalProvider(
                    LocalLayoutDirection provides LayoutDirection.Rtl,
                    LocalActivityResultRegistryOwner provides fakeRegistryOwner,
                ) { content() }
            }
        }
    }

    @Test
    fun darkDrawer() =
        shotDark("dark-01-drawer") {
            Box(Modifier.fillMaxSize().background(Gs.Bg)) {
                Column(Modifier.width(300.dp).fillMaxSize().background(Gs.Bg)) {
                    GsDrawerBody(
                        state = fixtureState.copy(pendingSync = 2),
                        dark = true,
                        onToggleDark = {},
                        onSignOut = {},
                        onExtraShifts = {},
                    )
                }
            }
        }

    @Test
    fun drawerSocial() =
        shot("30b-drawer-social") {
            Box(Modifier.fillMaxSize().background(Color(0xFFE7E3DA))) {
                Column(Modifier.width(300.dp).fillMaxSize().background(Gs.Bg)) {
                    GsDrawerBody(
                        state = fixtureState.copy(pendingSync = 2),
                        dark = false,
                        onToggleDark = {},
                        onSignOut = {},
                        onExtraShifts = {},
                    )
                }
            }
        }

    /**
     * «جولد مش بيتحرك ليه» — the login mascot as an animated capture, so "it moves" is a thing you
     * can see rather than a claim: one full wave period, 2 s at 15 fps.
     */
    @Test
    fun loginWaveAnimation() =
        paparazzi.gif(
            name = "01b-login-wave",
            start = 0L,
            end = 2000L,
            fps = 15,
        ) {
            GsTheme {
                CompositionLocalProvider(
                    LocalLayoutDirection provides LayoutDirection.Rtl,
                    LocalActivityResultRegistryOwner provides fakeRegistryOwner,
                ) {
                    LoginScreen(
                        state = AppState(phase = Phase.SIGNED_OUT),
                        onSignIn = { _, _ -> null },
                        onChangeFirstPassword = { _, _ -> null },
                    )
                }
            }
        }

    @Test
    fun login() =
        shot("01-login") {
            LoginScreen(state = AppState(phase = Phase.SIGNED_OUT), onSignIn = { _, _ -> null }, onChangeFirstPassword = { _, _ -> null })
        }

    /** #20: the update card, shown only for a build above the one installed. */
    @Test
    fun bottomBar() =
        shot("06-bottom-bar") {
            Box(Modifier.fillMaxSize().background(Gs.Bg), contentAlignment = androidx.compose.ui.Alignment.BottomCenter) {
                Box(Modifier.fillMaxWidth()) {
                    GsBottomBar(
                        current = BarItem.HOME,
                        unread = 3,
                        onHome = {},
                        onAccount = {},
                        onNotifications = {},
                        onMore = {},
                    )
                }
            }
        }

    @Test
    fun splash() = shot("08-splash") { SplashScreen(state = AppState(phase = Phase.BOOTING), onRetry = {}) }

    @Test
    fun forgot() =
        shot("09-forgot") {
            ForgotPasswordScreen(initialPhone = "01000000000", onRequest = { _, _ -> com.goldenshine.employee.domain.ResetRequest.NeedNid }, onFinish = { _, _, _, _ -> null }, onBack = {})
        }

    @Test
    fun drawerOwnerBefore() = shot("drawer-owner-before") { ownerDrawerFrame(before = true) }

    @Test
    fun drawerOwnerAfter() = shot("drawer-owner-after") { ownerDrawerFrame(before = false) }

    @Composable
    private fun ownerDrawerFrame(before: Boolean) {
        // The delivered image is 720x1600, framed like this renderer's 1080x2400. Recover the
        // effective density from the drawer's measured width, then reserve a top safe area.
        androidx.compose.runtime.CompositionLocalProvider(
            androidx.compose.ui.platform.LocalDensity provides
                androidx.compose.ui.unit
                    .Density(2.625f),
        ) {
            val sample = fixtureState.copy(profile = me.copy(name = "فني تجريبي للموبايل"), pendingSync = 0)
            val drawerState = androidx.compose.material3.rememberDrawerState(androidx.compose.material3.DrawerValue.Open)
            androidx.compose.material3.ModalNavigationDrawer(drawerState = drawerState, drawerContent = {
                androidx.compose.material3.ModalDrawerSheet(drawerContainerColor = Gs.Bg) {
                    Spacer(Modifier.height(40.dp))
                    if (before) {
                        com.goldenshine.employee.ui.components
                            .ShippedDrawerBody(sample, false, {}, {}, {}, {})
                    } else {
                        GsDrawerBody(sample, false, {}, {}, {}, {})
                    }
                }
            }) {
                Column(Modifier.fillMaxSize().background(Gs.Bg)) {
                    Spacer(Modifier.weight(1f))
                    com.goldenshine.employee.ui.components.GsBottomBar(
                        current = com.goldenshine.employee.ui.components.BarItem.HOME,
                        unread = 0,
                        onHome = {},
                        onAccount = {},
                        onNotifications = {},
                        onMore = {},
                    )
                }
            }
        }
    }

    @Test
    fun payslip() =
        shot("15-payslip") {
            PayslipScreen(state = paidState, onLoadMonth = { null }, onBack = {})
        }

    /** The same screen with every read back and the invented fixture's figures in it. */
    @Test
    fun payslipFilled() =
        shot("15b-payslip-filled") {
            PayslipScreen(state = fixtureState, onLoadMonth = { null }, onBack = {})
        }

    @Test
    fun attVariantA() = shot("20-att-a") { AttendanceVariantA(state = fixtureState) }

    @Test
    fun attVariantB() = shot("21-att-b") { AttendanceVariantB(state = fixtureState) }

    @Test
    fun attVariantC() = shot("22-att-c") { AttendanceVariantC(state = fixtureState) }

    @Test
    fun payVariantA() = shot("23-pay-a") { PayslipVariantA(state = fixtureState) }

    @Test
    fun payVariantB() = shot("24-pay-b") { PayslipVariantB(state = fixtureState) }

    @Test
    fun payVariantC() = shot("25-pay-c") { PayslipVariantC(state = fixtureState) }

    // ---- the windows that live inside other composables -----------------------------------------

    @Test
    fun drawer() =
        shot("30-drawer") {
            Box(Modifier.fillMaxSize().background(Color(0xFFE7E3DA))) {
                Column(Modifier.width(300.dp).fillMaxSize().background(Color(0xFFF6F5F2))) {
                    GsDrawerBody(
                        state = fixtureState.copy(pendingSync = 2),
                        dark = false,
                        onToggleDark = {},
                        onSignOut = {},
                        onExtraShifts = {},
                    )
                }
            }
        }

    @Test
    fun goldDialog() =
        shot("31-gold") {
            Box(Modifier.fillMaxSize().background(Gs.Bg)) {
                GsComingSoon(
                    title = "جولد",
                    note = "جولد بيتكلم معاك في التحديث الجاي. لسه مش مبني في النسخة دي.",
                    onDismiss = {},
                )
            }
        }

    @Test
    fun conceptCheckIn() = shot("50-concept-checkin") { HomeConceptCheckIn(state = fixtureState) }

    @Test
    fun conceptTimeline() = shot("51-concept-timeline") { HomeConceptTimeline(state = fixtureState) }

    @Test
    fun conceptBoard() = shot("52-concept-board") { HomeConceptBoard(state = fixtureState) }

    @Test
    fun drawerSocialDark() =
        shotDark("dark-30b-drawer-social") {
            Box(Modifier.fillMaxSize().background(Color(0xFFE7E3DA))) {
                Column(Modifier.width(300.dp).fillMaxSize().background(Gs.Bg)) {
                    GsDrawerBody(
                        state = fixtureState.copy(pendingSync = 2),
                        dark = false,
                        onToggleDark = {},
                        onSignOut = {},
                        onExtraShifts = {},
                    )
                }
            }
        }

    @Test
    fun loginDark() =
        shotDark("dark-01-login") {
            LoginScreen(state = AppState(phase = Phase.SIGNED_OUT), onSignIn = { _, _ -> null }, onChangeFirstPassword = { _, _ -> null })
        }

    @Test
    fun bottomBarDark() =
        shotDark("dark-06-bottom-bar") {
            Box(Modifier.fillMaxSize().background(Gs.Bg), contentAlignment = androidx.compose.ui.Alignment.BottomCenter) {
                Box(Modifier.fillMaxWidth()) {
                    GsBottomBar(
                        current = BarItem.HOME,
                        unread = 3,
                        onHome = {},
                        onAccount = {},
                        onNotifications = {},
                        onMore = {},
                    )
                }
            }
        }

    @Test
    fun splashDark() = shotDark("dark-08-splash") { SplashScreen(state = AppState(phase = Phase.BOOTING), onRetry = {}) }

    @Test
    fun forgotDark() =
        shotDark("dark-09-forgot") {
            ForgotPasswordScreen(initialPhone = "01000000000", onRequest = { _, _ -> com.goldenshine.employee.domain.ResetRequest.NeedNid }, onFinish = { _, _, _, _ -> null }, onBack = {})
        }

    @Test
    fun notificationAsk() =
        shot("40-notification-ask") {
            NotificationAskDialog(onAllow = {}, onDismiss = {})
        }

    @Test
    fun notificationAskDark() =
        shotDark("dark-40-notification-ask") {
            NotificationAskDialog(onAllow = {}, onDismiss = {})
        }

    /** N1: the quiet line on الإشعارات when the phone will not show this app's notifications. */
    @Test
    fun currentPayslipEarned() =
        shot("earned-current-month") {
            val month = GsClock.monthKey()
            val days = (1..10).map { "$month-${it.toString().padStart(2, '0')}" }.toSet()
            PayslipScreen(
                state =
                    fixtureState.copy(
                        payBase = 6000.0,
                        attendance = emptyList(),
                        confirmedPayAttendance = mapOf(month to days),
                        deductions =
                            listOf(
                                DeductionRow(
                                    employeeId = fixtureProfile.id,
                                    kind = "expense",
                                    amount = 500.0,
                                    day = GsClock.nowDate(),
                                    approvedBy = "ops-fixture",
                                ),
                            ),
                        penalties = emptyList(),
                    ),
                onLoadMonth = { null },
                onBack = {},
            )
        }

    @Test
    fun currentPayslipLastUnconfirmedDay() =
        shot("earned-last-unconfirmed-day") {
            val today = java.time.LocalDate.of(2026, 12, 31)
            val month = "2026-12"
            val days = (1..30).map { today.withDayOfMonth(it).toString() }.toSet()
            val reads =
                PayReads(
                    attendance = true,
                    deductions = true,
                    extras = true,
                    penalties = true,
                    pay = true,
                )
            PayslipScreen(
                state =
                    fixtureState.copy(
                        payBase = 6000.0,
                        attendance = emptyList(),
                        confirmedPayAttendance = mapOf(month to days),
                        payReads = mapOf(month to reads),
                        monthRules = mapOf(month to rules),
                        deductions = emptyList(),
                        penalties = emptyList(),
                    ),
                today = today,
                onLoadMonth = { null },
                onBack = {},
            )
        }

    @Test
    fun currentPayslipFrozen() =
        shot("earned-frozen-month") {
            val month = GsClock.monthKey()
            val frozen =
                com.goldenshine.employee.domain.PayrollLockRow(
                    fixtureProfile.id,
                    month,
                    1500.0,
                    mapOf(
                        "base_salary" to 6000.0,
                        "advances" to 500.0,
                        "penalties" to 0.0,
                        "absent_days" to 20.0,
                        "payable_days" to 30.0,
                        "extra_count" to 0.0,
                        "extra_amount" to 0.0,
                    ),
                )
            PayslipScreen(
                state =
                    fixtureState.copy(
                        payBase = 8800.0,
                        payLocks = listOf(frozen),
                        lockConfirmed = setOf(month),
                    ),
                onLoadMonth = { null },
                onBack = {},
            )
        }

    @Test
    fun currentPayslipReadsMissing() =
        shot("earned-missing-reads") {
            PayslipScreen(
                state = fixtureState.copy(payReads = emptyMap()),
                onLoadMonth = { "تعذر تحديث بيانات الشهر" },
                onBack = {},
            )
        }

    @Test
    fun payslipDark() =
        shotDark("dark-15-payslip") {
            PayslipScreen(state = paidState, onLoadMonth = { null }, onBack = {})
        }

    @Test
    fun payslipFilledDark() =
        shotDark("dark-15b-payslip-filled") {
            PayslipScreen(state = fixtureState, onLoadMonth = { null }, onBack = {})
        }

    @Test
    fun attVariantADark() = shotDark("dark-20-att-a") { AttendanceVariantA(state = fixtureState) }

    @Test
    fun attVariantBDark() = shotDark("dark-21-att-b") { AttendanceVariantB(state = fixtureState) }

    @Test
    fun attVariantCDark() = shotDark("dark-22-att-c") { AttendanceVariantC(state = fixtureState) }

    @Test
    fun payVariantADark() = shotDark("dark-23-pay-a") { PayslipVariantA(state = fixtureState) }

    @Test
    fun payVariantBDark() = shotDark("dark-24-pay-b") { PayslipVariantB(state = fixtureState) }

    @Test
    fun payVariantCDark() = shotDark("dark-25-pay-c") { PayslipVariantC(state = fixtureState) }

    @Test
    fun drawerDark() =
        shotDark("dark-30-drawer") {
            Box(Modifier.fillMaxSize().background(Color(0xFFE7E3DA))) {
                Column(Modifier.width(300.dp).fillMaxSize().background(Color(0xFFF6F5F2))) {
                    GsDrawerBody(
                        state = fixtureState.copy(pendingSync = 2),
                        dark = false,
                        onToggleDark = {},
                        onSignOut = {},
                        onExtraShifts = {},
                    )
                }
            }
        }

    @Test
    fun goldDialogDark() =
        shotDark("dark-31-gold") {
            Box(Modifier.fillMaxSize().background(Gs.Bg)) {
                GsComingSoon(
                    title = "جولد",
                    note = "جولد بيتكلم معاك في التحديث الجاي. لسه مش مبني في النسخة دي.",
                    onDismiss = {},
                )
            }
        }

    @Test
    fun conceptCheckInDark() = shotDark("dark-50-concept-checkin") { HomeConceptCheckIn(state = fixtureState) }

    @Test
    fun conceptTimelineDark() = shotDark("dark-51-concept-timeline") { HomeConceptTimeline(state = fixtureState) }

    @Test
    fun conceptBoardDark() = shotDark("dark-52-concept-board") { HomeConceptBoard(state = fixtureState) }
}
