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
import com.goldenshine.employee.domain.GsRole
import com.goldenshine.employee.domain.Profile
import com.goldenshine.employee.ui.design.CheckInResult
import com.goldenshine.employee.ui.design.DsCheckInResultBody
import com.goldenshine.employee.ui.design.DsHomeScreen
import com.goldenshine.employee.ui.theme.GsTheme
import org.junit.Rule
import org.junit.Test

/** 17 Dec 2026: the check-in card as it stands — no explanation line under the punch button. */
class CheckInCardRenderTest {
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
    fun homeCard() =
        shot("home-checkin-card") {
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

    /** 17 Dec 2026: the photo on today's card is the profile photo, with the camera badge. */
    @Test
    fun homeCardWithPhoto() {
        val photo = android.graphics.Bitmap.createBitmap(160, 160, android.graphics.Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(photo)
        canvas.drawColor(android.graphics.Color.rgb(196, 162, 106))
        canvas.drawCircle(80f, 62f, 30f, android.graphics.Paint().apply { color = android.graphics.Color.rgb(250, 245, 236) })
        canvas.drawRect(38f, 104f, 122f, 160f, android.graphics.Paint().apply { color = android.graphics.Color.rgb(250, 245, 236) })
        shot("home-checkin-card-photo") {
            DsHomeScreen(
                state = AppState(phase = Phase.SIGNED_IN, profile = me),
                unread = 0,
                photo = photo,
                onTapPhoto = {},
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

    /** 17 Dec 2026: a punch the server flagged — the card reads «محتاج مراجعة», no lateness figure. */
    @Test
    fun homeCardNeedsReview() {
        val day = GsClock.nowDate().toString()
        val row =
            AttendanceRow(
                employeeId = "emp-fixture-1",
                siteId = "site-1",
                day = day,
                at = day + "T09:12:00+02:00",
                viaGps = true,
                accuracy = 18.0,
                pointName = "",
                shiftId = "",
                needsReview = true,
                reviewReason = "بصم في موقع غير موقعه",
            )
        shot("home-checkin-card-review") {
            DsHomeScreen(
                state =
                    AppState(
                        phase = Phase.SIGNED_IN,
                        profile = me,
                        attendance = listOf(row),
                        checkInReview = "بصم في موقع غير موقعه",
                    ),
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

    /** 17 Dec 2026: the result sheet, all three outcomes, rendered from the same composable the app draws. */
    @Test
    fun resultSheetDone() =
        shot("checkin-sheet-done") {
            DsCheckInResultBody(
                result = CheckInResult.Done(time = "9:12 ص", shift = "وردية صباحية", review = null),
                onDismiss = {},
                onRetry = {},
            )
        }

    @Test
    fun resultSheetReview() =
        shot("checkin-sheet-review") {
            DsCheckInResultBody(
                result = CheckInResult.Done(time = "9:12 ص", shift = "", review = "بصم في موقع غير موقعه"),
                onDismiss = {},
                onRetry = {},
            )
        }

    @Test
    fun resultSheetRefused() =
        shot("checkin-sheet-refused") {
            DsCheckInResultBody(
                result = CheckInResult.Refused("أنت مش جوه نطاق أي موقع من مواقع الشركة. البصم بيتقبل جوه نطاق موقع مسجل بس"),
                onDismiss = {},
                onRetry = {},
            )
        }

    @Test
    fun resultSheetNoFix() =
        shot("checkin-sheet-nofix") {
            DsCheckInResultBody(
                result =
                    CheckInResult.NoFix(
                        "مفيش قراءة للموقع في الوقت المسموح. اتأكد إن GPS مفتوح، وإن وضع توفير الطاقة مقفول، وجرّب في مكان مفتوح",
                    ),
                onDismiss = {},
                onRetry = {},
            )
        }

    /** 23 Dec 2026 — صفّ أمس مايقفلش زرار النهاردة: الزرار شغال والسيرفر بيقول مش متبصم. */
    @Test
    fun homeCardWithYesterdaysRowOnly() {
        val today = GsClock.nowDate()
        val yesterday = java.time.LocalDate.parse(today).minusDays(1).toString()
        val row =
            AttendanceRow(
                employeeId = "emp-fixture-1",
                siteId = "site-1",
                day = yesterday,
                at = yesterday + "T09:12:00+02:00",
                viaGps = true,
                accuracy = 15.0,
                pointName = "",
                shiftId = "",
                needsReview = false,
                reviewReason = "",
            )
        shot("home-checkin-card-yesterday-row") {
            DsHomeScreen(
                state =
                    AppState(
                        phase = Phase.SIGNED_IN,
                        profile = me.copy(todayStatus = "not_checked_in"),
                        attendance = listOf(row),
                    ),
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

    /** 23 Dec 2026 — النهاردة متبصم: الزرار «مسجّل». */
    @Test
    fun homeCardPunchedToday() {
        val today = GsClock.nowDate().toString()
        val row =
            AttendanceRow(
                employeeId = "emp-fixture-1",
                siteId = "site-1",
                day = today,
                at = today + "T09:12:00+02:00",
                viaGps = true,
                accuracy = 15.0,
                pointName = "",
                shiftId = "",
                needsReview = false,
                reviewReason = "",
            )
        shot("home-checkin-card-today-row") {
            DsHomeScreen(
                state =
                    AppState(
                        phase = Phase.SIGNED_IN,
                        profile = me.copy(todayStatus = "present"),
                        attendance = listOf(row),
                    ),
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

    /** 23 Dec 2026 — الموقع مرفوض: سطر بسيط وزرار كبير «فعّل الموقع» بدل ما الموظف يظبط إعدادات. */
    @Test
    fun homeCardLocationDenied() {
        shot("home-checkin-location-denied") {
            DsHomeScreen(
                state = AppState(phase = Phase.SIGNED_IN, profile = me.copy(todayStatus = "not_checked_in")),
                unread = 0,
                onBell = {},
                onMenu = {},
                onOpenLog = {},
                onCheckIn = { _, _ -> null },
                onCheckInPreflight = { null },
                onSiteHere = { null },
                onRetrySync = {},
                onDismissError = {},
                renderLocationDenied = true,
            )
        }
    }
}
