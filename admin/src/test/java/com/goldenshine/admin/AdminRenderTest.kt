package com.goldenshine.admin

import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import com.goldenshine.employee.core.AuthApi
import com.goldenshine.employee.core.GsHttp
import com.goldenshine.employee.core.Postgrest
import org.junit.Rule
import org.junit.Test

/**
 * Renders the slice-1 screens to PNG without a device, so the look can be reviewed as an image before
 * anything is built. Same mechanism the technician app uses for its own review renders.
 */
class AdminRenderTest {
    @get:Rule
    val paparazzi = Paparazzi(deviceConfig = DeviceConfig.PIXEL_6.copy(softButtons = false))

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

    @Test
    fun homeFrame() {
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
                        modules = adminModules(profile, pendingApprovals = 4, attendanceGaps = 2),
                        onOpen = {},
                        onSignOut = {},
                    )
                }
            }
        }
    }

    @Test
    fun approvalsList() {
        val rows = listOf(
            ApprovalRow("req-1", "أحمد شعبان", "advance", 500.0, "سلفة", 0, "2026-12-13T09:10:00Z"),
            ApprovalRow("req-2", "محمود عبد الله", "material_request", null, "خامات: 3 كرات", 1, "2026-12-13T08:02:00Z"),
        )
        paparazzi.snapshot {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                AdminTheme {
                    AdminApprovalsScreen(
                        load = { rows },
                        decide = { _, _ -> DecisionOutcome.APPLIED },
                        onBack = {},
                    )
                }
            }
        }
    }
}
