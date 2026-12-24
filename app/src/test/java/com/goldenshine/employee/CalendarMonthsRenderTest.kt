package com.goldenshine.employee

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.unit.LayoutDirection
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.goldenshine.employee.ui.design.DsMonthCalendar
import com.goldenshine.employee.ui.theme.GsTheme
import org.junit.Rule
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

/** 23 Dec 2026 — التقويم على أكتر من شهر: الأسماء كاملة والأرقام تحت أيامها. */
class CalendarMonthsRenderTest {
    @get:Rule
    val paparazzi =
        Paparazzi(deviceConfig = DeviceConfig.PIXEL_6.copy(screenWidth = 1080, screenHeight = 1200, softButtons = false))

    private fun shot(name: String, content: @Composable () -> Unit) {
        paparazzi.snapshot(name) {
            GsTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) { content() }
            }
        }
    }

    @Test
    fun december2026() =
        shot("50-cal-dec-2026") {
            DsMonthCalendar(
                month = YearMonth.of(2026, 12),
                today = LocalDate.of(2026, 12, 23),
                presentDays = setOf(2, 3, 16, 17, 21, 22),
                absentDays = setOf(7, 8, 9),
                offDays = setOf(4, 11, 18, 25),
                reviewDays = setOf(14),
            )
        }

    @Test
    fun january2027() =
        shot("51-cal-jan-2027") {
            DsMonthCalendar(
                month = YearMonth.of(2027, 1),
                today = LocalDate.of(2026, 12, 23),
                presentDays = setOf(3, 4, 5),
                absentDays = setOf(10),
                offDays = setOf(1, 8, 15, 22, 29),
            )
        }

    @Test
    fun february2027() =
        shot("52-cal-feb-2027") {
            DsMonthCalendar(
                month = YearMonth.of(2027, 2),
                today = LocalDate.of(2026, 12, 23),
                presentDays = setOf(2, 9, 16, 23),
                absentDays = setOf(11),
                offDays = setOf(5, 12, 19, 26),
            )
        }
}
