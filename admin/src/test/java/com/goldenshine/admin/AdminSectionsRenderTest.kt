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
 * Renders the approved sections screen (قسم الموظفون, `section_employees_final`) from the build
 * itself, on the same canvas the design was measured on: 1080x2400 at 480 dpi = 360x800 dp.
 */
class AdminSectionsRenderTest {
    @get:Rule
    val paparazzi = Paparazzi(
        deviceConfig = DeviceConfig.PIXEL_6.copy(
            xdpi = 480,
            ydpi = 480,
            density = Density.XXHIGH,
            softButtons = false,
        ),
    )

    @Test
    fun employeesSections() {
        val groups = adminEmployeesGroups()
        paparazzi.snapshot {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                AdminTheme {
                    AdminSectionsScreen(
                        title = "الموظفون",
                        itemCount = groups.sumOf { it.rows.size },
                        groups = groups,
                        onBack = {},
                        onRow = {},
                        unread = 3,
                    )
                }
            }
        }
    }
}
