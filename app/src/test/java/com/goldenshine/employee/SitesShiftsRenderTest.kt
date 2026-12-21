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
import com.goldenshine.employee.data.AppState
import com.goldenshine.employee.data.Phase
import com.goldenshine.employee.domain.GsRole
import com.goldenshine.employee.domain.Profile
import com.goldenshine.employee.domain.SiteHere
import com.goldenshine.employee.domain.SiteHereSite
import com.goldenshine.employee.ui.design.DsHomeScreen
import com.goldenshine.employee.ui.design.DsProfileScreen
import com.goldenshine.employee.ui.theme.GsTheme
import org.junit.Rule
import org.junit.Test

/** 17 Dec 2026: the check-in card in its own states, and حسابي's site and shift rows. */
class SitesShiftsRenderTest {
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
            shift = "الوردية الصباحية",
            dayOff = 5,
            mustChangePassword = false,
        )

    private val twoSites =
        SiteHere(
            ok = true,
            reason = "",
            siteId = "site-1",
            siteName = "موقع سموحة",
            distanceM = 42.0,
            radiusM = 150.0,
            inRange = true,
            shiftId = "sh0900",
            shiftName = "الوردية الصباحية",
            shiftOpen = true,
            inRangeSites =
                listOf(
                    SiteHereSite("site-1", "موقع سموحة", 1, 42.0, 150.0, "sh0900", "الوردية الصباحية", "09:00", true),
                    SiteHereSite("site-2", "موقع سيدي جابر", 1, 88.0, 150.0, "sh0900", "الوردية الصباحية", "09:00", true),
                ),
            inRangeCount = 2,
        )

    private val outOfRange =
        SiteHere(
            ok = true,
            reason = "",
            siteId = "",
            siteName = "موقع سموحة",
            distanceM = 640.0,
            radiusM = 150.0,
            inRange = false,
            shiftId = null,
            shiftName = null,
            shiftOpen = false,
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
    fun cardNormal() =
        shot("sites-01-card-normal") {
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

    @Test
    fun cardTwoSites() =
        shot("sites-02-card-two-sites") {
            DsHomeScreen(
                state = AppState(phase = Phase.SIGNED_IN, profile = me),
                unread = 0,
                onBell = {},
                onMenu = {},
                onOpenLog = {},
                onCheckIn = { _, _ -> null },
                onCheckInPreflight = { null },
                onSiteHere = { twoSites },
                onRetrySync = {},
                onDismissError = {},
                initialHere = twoSites,
                initialChoices = twoSites.inRangeSites,
            )
        }

    @Test
    fun cardServerRefusal() =
        shot("sites-03-card-refusal") {
            DsHomeScreen(
                state =
                    AppState(
                        phase = Phase.SIGNED_IN,
                        profile = me,
                        checkInRefusal = "أنت مش جوه نطاق أي موقع من مواقع الشركة. البصم بيتقبل جوه نطاق موقع مسجل بس",
                    ),
                unread = 0,
                onBell = {},
                onMenu = {},
                onOpenLog = {},
                onCheckIn = { _, _ -> null },
                onCheckInPreflight = { null },
                onSiteHere = { outOfRange },
                onRetrySync = {},
                onDismissError = {},
                initialHere = outOfRange,
            )
        }

    @Test
    fun accountSiteAndShift() =
        shot("sites-04-account") {
            DsProfileScreen(
                state = AppState(phase = Phase.SIGNED_IN, profile = me),
                unread = 0,
                onBell = {},
                onMenu = {},
                onOpenPayslip = {},
            )
        }
}
