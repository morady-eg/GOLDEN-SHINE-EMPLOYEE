package com.goldenshine.admin

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.FactCheck
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.android.resources.Density
import org.junit.Rule
import org.junit.Test

/**
 * Renders the approved home screen (option ج, `home_final_C`) from the build itself, on the same
 * canvas the design was measured on: 1080x2400 at 480 dpi, which is 360x800 dp.
 *
 * The fixture repeats the approved render's numbers on purpose — zeros in the counters, 1 approval
 * and 10 workers in the sections, 3 unread notifications, and 18:00 so the greeting is «مساء الورد».
 */
class AdminHomeRenderTest {
    @get:Rule
    val paparazzi = Paparazzi(
        deviceConfig = DeviceConfig.PIXEL_6.copy(
            xdpi = 480,
            ydpi = 480,
            density = Density.XXHIGH,
            softButtons = false,
        ),
    )

    private val sections = listOf(
        AdminSection(
            "الموافقات",
            Icons.Filled.FactCheck,
            GsAdmin.TintBlue,
            1,
            AdminSectionChild("إدارة الشركة", Icons.Filled.Business),
        ),
        AdminSection("الموظفون", Icons.Filled.Groups, GsAdmin.TintTeal, 10),
        AdminSection("الحضور والمواقع", Icons.Filled.CalendarMonth, GsAdmin.TintBlue, 7),
        AdminSection("الخامات والمعرض", Icons.Filled.Inventory2, GsAdmin.TintTeal),
    )

    @Test
    fun homeScreen() {
        val profile = AdminProfile(
            id = "fixture-ops",
            name = "محمد راضي",
            phone = "01000000000",
            role = AdminRole.OPS_MANAGER,
        )
        paparazzi.snapshot {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                AdminTheme {
                    AdminHomeScreen(
                        profile = profile,
                        modules = adminModules(profile, pendingApprovals = 0, attendanceGaps = 0),
                        onOpen = {},
                        onSignOut = {},
                        counters = AdminHomeCounters(
                            waiting = 0,
                            requests = 0,
                            workers = 0,
                            attendance = 0,
                            notifications = 3,
                        ),
                        sections = sections,
                        hourOfDay = 18,
                    )
                }
            }
        }
    }
}
