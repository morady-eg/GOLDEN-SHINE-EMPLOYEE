package com.goldenshine.admin

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.android.resources.Density
import org.junit.Rule
import org.junit.Test

/**
 * Renders الحضور from the build itself at 1080x2400 / 480 dpi (360x800 dp).
 *
 * The people are the real active technicians and storekeepers in the project with their real sites
 * and shifts; the check-in stamps are the real ones from 14 Dec 2026, the last day that had any,
 * because the day this was built (15 Dec) had no check-ins yet.
 */
class AdminAttendanceRenderTest {
    @get:Rule
    val paparazzi = Paparazzi(
        deviceConfig = DeviceConfig.PIXEL_6.copy(
            xdpi = 480,
            ydpi = 480,
            density = Density.XXHIGH,
            softButtons = false,
        ),
    )

    private val day = AttendanceToday(
        day = "2026-12-15",
        present = listOf(
            AttendancePerson("1", "إسلام شريف أبوسمره", "وردية 11 م", "المستشفى السعودي الالماني بالإسكندرية", "2026-12-15T06:50:49.492+00:00"),
            AttendancePerson("2", "إبراهيم عصام عشرى", "وردية 9 ص", "فندق مارسيليا بالمندرة (شارع الملك)", "2026-12-15T07:05:12.100+00:00"),
            AttendancePerson("3", "تامر جلال حسين السيد", "وردية 12 ص", "فندق صن رايز بالإسكندرية", "2026-12-15T08:12:03.000+00:00"),
        ),
        absent = listOf(
            AttendancePerson("4", "مصطفى صلاح مصطفى", "وردية 12 ص", "فندق ريدسون بلو الاسكندرية", ""),
            AttendancePerson("5", "أحمد أشرف أحمد", "وردية 1 ص", "مول ديزانيا", ""),
            AttendancePerson("6", "أحمد عبدالفتاح أحمد", "وردية 12 ص", "فندق الماسة العين السخنة", ""),
        ),
    )

    @Test
    fun attendanceToday() {
        paparazzi.snapshot {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                AdminTheme {
                    AdminAttendanceScreen(load = { day }, onBack = {}, unread = 3)
                }
            }
        }
    }
}
