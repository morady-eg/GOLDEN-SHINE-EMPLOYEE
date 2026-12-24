package com.goldenshine.employee

import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.ActivityOptionsCompat
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.goldenshine.employee.core.GsClock
import com.goldenshine.employee.data.AppState
import com.goldenshine.employee.data.Phase
import com.goldenshine.employee.domain.GsRole
import com.goldenshine.employee.domain.Profile
import com.goldenshine.employee.ui.design.DsHomeScreen
import com.goldenshine.employee.ui.design.DsShell
import com.goldenshine.employee.ui.design.DsTab
import com.goldenshine.employee.ui.screens.LoginScreen
import com.goldenshine.employee.ui.screens.SplashScreen
import com.goldenshine.employee.ui.theme.GsTheme
import org.junit.Rule
import org.junit.Test

/** The first batch Mohammed asked to see: sign-in, splash, home — from the repo's own code. */
class FirstBatchRenderTest {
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

    /**
     * 23 Dec 2026 — تقويم الشهر زي ما `/attendance/my` بيبعته في `calendar`: كل أيام الشهر بحالتها
     * (`accepted` · `absent` · `rest` · `review` · `future`). ده بروب للرندر، مش بيانات سيرفر.
     */
    private val calendarRows: List<com.goldenshine.employee.domain.AttendanceRow> =
        run {
            val month = GsClock.monthKey()
            val today = GsClock.now().toLocalDate().dayOfMonth
            (1..28).map { d ->
                val date = month + "-" + String.format(java.util.Locale.ROOT, "%02d", d)
                val status =
                    when {
                        d > today -> "future"
                        d == 7 || d == 14 -> "rest"
                        d == 12 -> "absent"
                        d == today -> "review"
                        else -> "accepted"
                    }
                com.goldenshine.employee.domain.AttendanceRow(
                    employeeId = "emp-fixture-1",
                    siteId = "",
                    day = date,
                    at = "",
                    viaGps = true,
                    accuracy = null,
                    pointName = "",
                    statusCode = status,
                    statusAr = status,
                )
            }
        }

    /** الحالة اللي السيرفر بيبعتها في `/me`: اليوم لسه ماتبصمش، والبصم متاح. */
    private val meToday = me.copy(todayDate = GsClock.nowDate(), todayStatus = "not_checked_in", canCheckIn = true)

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
    fun login() =
        shot("01-login") {
            LoginScreen(
                state = AppState(phase = Phase.SIGNED_OUT),
                onSignIn = { _, _ -> null },
                onChangeFirstPassword = { _, _ -> null },
            )
        }

    @Test
    fun splash() =
        shot("02-splash") {
            SplashScreen(state = AppState(phase = Phase.BOOTING), onRetry = {})
        }

    @Test
    fun homeInShell() =
        shot("03-home") {
            DsShell(current = DsTab.FINGER, onSelect = {}, drawerContent = { }) { openDrawer ->
                DsHomeScreen(
                    state = AppState(phase = Phase.SIGNED_IN, profile = meToday, calendar = calendarRows),
                    unread = 0,
                    onBell = {},
                    onMenu = openDrawer,
                    onOpenLog = {},
                    onCheckIn = { _, _ -> null },
                    onCheckInPreflight = { null },
                    onSiteHere = { null },
                    onRetrySync = {},
                    onDismissError = {},
                )
            }
        }

    /** 23 Dec 2026 — كارت «فيه تحديث» الاختياري على الرئيسية، بالصف اللي السيرفر بيبعته. */
    @Test
    fun homeWithOptionalUpdate() =
        shot("03c-home-update") {
            DsHomeScreen(
                state = AppState(phase = Phase.SIGNED_IN, profile = me),
                unread = 0,
                onBell = {},
                onMenu = {},
                onOpenLog = {},
                onCheckIn = { _, _ -> null },
                onCheckInPreflight = { null },
                onSiteHere = { null },
                onRetrySync = {},
                onDismissError = {},
                update =
                    com.goldenshine.employee.domain.AppUpdateRow(
                        build = 202,
                        version = "2.31.1",
                        url = "https://example.invalid/gs.apk",
                        required = false,
                        notes = "تحسينات في كشف المرتب",
                    ),
            )
        }

    /** 23 Dec 2026 — مقارنة اتجاه عدّاد الأيام، ومعاها سطر التقويم كمرجع من الشاشة نفسها. */
    @Test
    fun dayCountDirection() =
        shot("00-day-direction") {
            androidx.compose.foundation.layout.Column(
                modifier = androidx.compose.ui.Modifier.padding(12.dp),
                verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(10.dp),
            ) {
                androidx.compose.material3.Text("REF  ديسمبر 2026", fontSize = 26.sp)
                androidx.compose.material3.Text("A  21 يوم", fontSize = 26.sp)
                androidx.compose.foundation.layout.Row {
                    androidx.compose.material3.Text("B  ", fontSize = 26.sp)
                    androidx.compose.material3.Text("21", fontSize = 26.sp)
                    androidx.compose.material3.Text(" يوم", fontSize = 26.sp)
                }
                androidx.compose.foundation.layout.Row {
                    androidx.compose.material3.Text("C  ", fontSize = 26.sp)
                    androidx.compose.material3.Text("يوم", fontSize = 26.sp)
                    androidx.compose.material3.Text(" 21", fontSize = 26.sp)
                }
            }
        }

    @Test
    fun homeBare() =
        shot("03b-home-bare") {
            DsHomeScreen(
                state = AppState(phase = Phase.SIGNED_IN, profile = me),
                unread = 0,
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
}
