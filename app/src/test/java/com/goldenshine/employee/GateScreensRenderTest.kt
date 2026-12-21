package com.goldenshine.employee

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.goldenshine.employee.domain.AppUpdateRow
import com.goldenshine.employee.ui.design.DsDevicePendingScreen
import com.goldenshine.employee.ui.design.DsForceUpdateScreen
import com.goldenshine.employee.ui.theme.GsTheme
import org.junit.Rule
import org.junit.Test

/** The two gates of the approved renders: 86 (تحديث مطلوب) and 85 (في انتظار اعتماد الجهاز). */
class GateScreensRenderTest {
    @get:Rule
    val paparazzi =
        Paparazzi(
            deviceConfig = DeviceConfig.PIXEL_6.copy(screenWidth = 1080, screenHeight = 2400, softButtons = false),
        )

    private fun shot(
        name: String,
        content: @Composable () -> Unit,
    ) {
        paparazzi.snapshot(name) {
            GsTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) { content() }
            }
        }
    }

    @Test
    fun forceUpdate() =
        shot("gate-86-force-update") {
            DsForceUpdateScreen(
                update =
                    AppUpdateRow(
                        build = 32,
                        version = "2.28.18",
                        url = "https://example.invalid/app.apk",
                        required = true,
                        notes = "",
                    ),
                installedBuild = 31,
                installedVersion = "2.28.17-demo",
            )
        }

    @Test
    fun devicePending() =
        shot("gate-85-device-pending") {
            DsDevicePendingScreen(
                deviceName = "Samsung SM-A546E",
                employeeNo = "1042",
                onRefresh = { null },
                onSignOut = {},
            )
        }
}
