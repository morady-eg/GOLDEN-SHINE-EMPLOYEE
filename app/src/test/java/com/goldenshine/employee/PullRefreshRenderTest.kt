package com.goldenshine.employee

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.android.ide.common.rendering.api.SessionParams
import com.goldenshine.employee.ui.components.GsPullIndicator
import com.goldenshine.employee.ui.design.D
import org.junit.Rule
import org.junit.Test

/**
 * Where the pull-to-refresh spinner lands.
 *
 * 16 Dec 2026, his request: a clear loading indicator. Every screen here draws its own 56dp bar at
 * the top, and the spinner must read as the content being pulled rather than sitting on the logo,
 * so this renders the spinner over a stand-in bar and is looked at, not just asserted.
 */
class PullRefreshRenderTest {
    @get:Rule
    val paparazzi =
        Paparazzi(
            deviceConfig = DeviceConfig.PIXEL_5.copy(softButtons = false),
            theme = "android:Theme.Material.Light.NoActionBar",
            renderingMode = SessionParams.RenderingMode.SHRINK,
        )

    @Composable
    private fun Harness() {
        Box(Modifier.fillMaxSize().background(D.page)) {
            Box(Modifier.fillMaxWidth().height(56.dp).background(D.card), contentAlignment = Alignment.Center) {
                Text(text = "شريط الشاشة", color = D.ink)
            }
            GsPullIndicator(
                state = rememberPullToRefreshState(),
                isRefreshing = true,
                modifier = Modifier.align(Alignment.TopCenter),
            )
        }
    }

    @Test
    fun spinnerSitsUnderTheBar() =
        paparazzi.snapshot(name = "pull-indicator") {
            com.goldenshine.employee.ui.theme
                .GsTheme(dark = false) { Harness() }
        }

    @Test
    fun spinnerSitsUnderTheBarDark() =
        paparazzi.snapshot(name = "pull-indicator-dark") {
            com.goldenshine.employee.ui.theme
                .GsTheme(dark = true) { Harness() }
        }
}
