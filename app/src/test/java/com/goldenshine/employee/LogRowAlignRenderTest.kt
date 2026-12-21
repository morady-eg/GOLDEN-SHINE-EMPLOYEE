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
import com.goldenshine.employee.data.DemoData
import com.goldenshine.employee.ui.design.DsLogScreen
import com.goldenshine.employee.ui.theme.GsTheme
import org.junit.Rule
import org.junit.Test

/**
 * 21 Dec 2026, his order: in every card of السجل — every tab — the value of each row sits at the far
 * left of the card, all of them on one line of alignment.
 */
class LogRowAlignRenderTest {
    @get:Rule
    val paparazzi =
        Paparazzi(
            deviceConfig = DeviceConfig.PIXEL_6.copy(screenWidth = 1080, screenHeight = 3200, softButtons = false),
        )

    private val fakeRegistryOwner =
        object : ActivityResultRegistryOwner {
            override val activityResultRegistry =
                object : ActivityResultRegistry() {
                    override fun <I, O> onLaunch(
                        requestCode: Int,
                        contract: ActivityResultContract<I, O>,
                        input: I,
                        options: ActivityOptionsCompat?,
                    ) = Unit
                }
        }

    private fun shot(
        name: String,
        content: @Composable () -> Unit,
    ) {
        paparazzi.snapshot(name) {
            GsTheme(dark = false) {
                CompositionLocalProvider(
                    LocalLayoutDirection provides LayoutDirection.Rtl,
                    LocalActivityResultRegistryOwner provides fakeRegistryOwner,
                ) { content() }
            }
        }
    }

    @Test
    fun allTabs() {
        // نفس أرقام صورة محمد: أجر يوم 200 والصافي 200، عشان المقارنة تبقى على نفس الصفوف.
        val base = DemoData.signedIn()
        val state =
            base.copy(
                attendance = base.attendance.map { it.copy(dayValue = 200.0, dayNet = 200.0) },
            )
        for (tab in 0..5) {
            shot("log-align-tab-$tab") {
                DsLogScreen(
                    state = state,
                    unread = 2,
                    onBell = {},
                    onMenu = {},
                    onLoadMonth = {},
                    onExport = { _, _ -> },
                    initialTab = tab,
                )
            }
        }
    }
}
