package com.goldenshine.employee

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.goldenshine.employee.ui.design.D
import com.goldenshine.employee.ui.design.DsMonthCalendar
import com.goldenshine.employee.ui.theme.GsTheme
import org.junit.Rule
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

/** 17 Dec 2026: the calendar card fills the height it is given, so no dead gap sits under the key. */
class CalendarFillRenderTest {
    @get:Rule
    val paparazzi =
        Paparazzi(
            deviceConfig = DeviceConfig.PIXEL_6.copy(screenWidth = 1080, screenHeight = 2400, softButtons = false),
        )

    @Test
    fun calendarFillsHeight() {
        paparazzi.snapshot("home-calendar-fill") {
            GsTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    Column(Modifier.fillMaxSize().background(D.page).padding(12.dp)) {
                        DsMonthCalendar(
                            month = YearMonth.of(2026, 12),
                            today = LocalDate.of(2026, 12, 17),
                            presentDays = setOf(1, 2, 3, 6, 7, 8, 9, 10, 13, 14, 15, 16, 17),
                            absentDays = setOf(4, 11),
                            offDays = setOf(5, 12),
                            canGoForward = false,
                            modifier = Modifier.fillMaxWidth().weight(1f),
                            fillHeight = true,
                        )
                    }
                }
            }
        }
    }
}
