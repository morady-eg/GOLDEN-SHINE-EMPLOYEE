package com.goldenshine.admin

import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.android.resources.Density
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import com.goldenshine.employee.core.AuthApi
import com.goldenshine.employee.core.GsHttp
import com.goldenshine.employee.core.Postgrest
import org.junit.Rule
import org.junit.Test

/**
 * Renders the approved sign-in screen from the build itself (no device, no design file) so it can be
 * compared with the render Mohammed approved on 14 Dec 2026.
 */
class AdminLoginRenderTest {
    /**
     * Mohammed's own phone: 1080x2400 at 480 dpi, which is exactly 360x800 dp - the canvas every
     * number in spec_v2 was measured on, so the render can be laid over the approved one.
     */
    @get:Rule
    val paparazzi = Paparazzi(
        deviceConfig = DeviceConfig.PIXEL_6.copy(
            xdpi = 480,
            ydpi = 480,
            density = Density.XXHIGH,
            softButtons = false,
        ),
    )

    private fun repository(): AdminRepository {
        val http = GsHttp("https://example.invalid", "test-key")
        return AdminRepository(http, AuthApi(http), Postgrest(http))
    }

    @Test
    fun loginScreen() {
        paparazzi.snapshot {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                AdminTheme { AdminLoginScreen(repository()) {} }
            }
        }
    }
}
