package com.goldenshine.admin

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.android.resources.Density
import org.junit.Rule
import org.junit.Test

/** Renders الإشعارات, حسابي and المزيد from the build at 1080x2400 / 480 dpi (360x800 dp). */
class AdminInboxAccountRenderTest {
    @get:Rule
    val paparazzi = Paparazzi(
        deviceConfig = DeviceConfig.PIXEL_6.copy(
            xdpi = 480,
            ydpi = 480,
            density = Density.XXHIGH,
            softButtons = false,
        ),
    )

    private val profile = AdminProfile("ops", "أحمد شعبان", "01234567892", AdminRole.OPS_MANAGER)

    private val inbox = listOf(
        InboxRow("1", "طلب مصاريف جديد", "إسلام شريف أبوسمره • 1000 ج.م • بانتظار قرارك", "2026-12-15T09:41:18.000+00:00", true),
        InboxRow("2", "أكد استلام المصاريف", "مصطفى صلاح مصطفى أكد استلام 500 ج.م", "2026-12-14T19:20:10.000+00:00", true),
        InboxRow("3", "تم اعتماد طلب الخامات", "خامات موقع المستشفى السعودي — 3 أصناف", "2026-12-14T11:05:00.000+00:00", false),
    )

    private fun snapshot(content: @androidx.compose.runtime.Composable () -> Unit) {
        paparazzi.snapshot {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                AdminTheme { content() }
            }
        }
    }

    @Test
    fun inbox() {
        snapshot {
            AdminInboxScreen(load = { inbox }, markRead = {}, onBack = {}, unread = 2)
        }
    }

    @Test
    fun account() {
        snapshot {
            AdminAccountScreen(profile = profile, version = "2.0.0 (31)", onSignOut = {}, onBack = {}, unread = 2)
        }
    }

    @Test
    fun more() {
        snapshot {
            AdminMoreScreen(profile = profile, onOpen = {}, onBack = {}, unread = 2)
        }
    }
}
