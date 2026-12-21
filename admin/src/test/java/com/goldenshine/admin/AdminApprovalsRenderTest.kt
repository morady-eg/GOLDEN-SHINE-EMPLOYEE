package com.goldenshine.admin

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.android.resources.Density
import org.junit.Rule
import org.junit.Test

/**
 * Renders the approvals screen from the build itself, on the canvas the design was measured on
 * (1080x2400 at 480 dpi = 360x800 dp).
 *
 * The rows are the real requests in `chain_requests` on 15 Dec 2026 (names, sites, shifts, amounts,
 * references and timestamps read from the project). They are drawn as pending so the card layout can
 * be seen; the project had no pending row at that moment, which is why the empty state is rendered
 * too: that is what the screen shows today.
 */
class AdminApprovalsRenderTest {
    @get:Rule
    val paparazzi = Paparazzi(
        deviceConfig = DeviceConfig.PIXEL_6.copy(
            xdpi = 480,
            ydpi = 480,
            density = Density.XXHIGH,
            softButtons = false,
        ),
    )

    private val realRows = listOf(
        ApprovalRow(
            id = "a1",
            employeeName = "إسلام شريف أبوسمره",
            kind = "advance",
            amount = 1000.0,
            detail = "مصاريف أسبوعية",
            stage = 1,
            createdAt = "2026-12-09T21:41:18.518424+00:00",
            siteName = "المستشفى السعودي الالماني بالإسكندرية",
            shift = "وردية 11 م",
            ref = "EXP-261209-00045",
            gsByName = "أحمد شعبان",
        ),
        ApprovalRow(
            id = "a2",
            employeeName = "مصطفى صلاح مصطفى",
            kind = "advance",
            amount = 500.0,
            detail = "سلفة",
            stage = 0,
            createdAt = "2026-12-02T15:20:29.126638+00:00",
            siteName = "فندق ريدسون بلو الاسكندرية",
            shift = "وردية 12 ص",
            ref = "OLD-261202-df7882",
            gsByName = "",
        ),
        ApprovalRow(
            id = "a3",
            employeeName = "إبراهيم عصام عشرى",
            kind = "advance",
            amount = 6700.0,
            detail = "القبض",
            stage = 1,
            createdAt = "2026-12-02T23:27:58.791656+00:00",
            siteName = "فندق مارسيليا بالمندرة (شارع الملك)",
            shift = "وردية 9 ص",
            ref = "OLD-261203-ad3122",
            gsByName = "أحمد شعبان",
        ),
    )

    private fun snapshot(content: @androidx.compose.runtime.Composable () -> Unit) {
        paparazzi.snapshot {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                AdminTheme { content() }
            }
        }
    }

    @Test
    fun approvalsListWithRealRequests() {
        snapshot {
            AdminApprovalsScreen(load = { realRows }, decide = { _, _ -> DecisionOutcome.APPLIED }, onBack = {}, unread = 3)
        }
    }

    @Test
    fun approvalsEmptyState() {
        snapshot {
            AdminApprovalsScreen(load = { emptyList() }, decide = { _, _ -> DecisionOutcome.APPLIED }, onBack = {}, unread = 3)
        }
    }

    @Test
    fun approvalsRequestScreen() {
        snapshot {
            Column(modifier = Modifier.fillMaxSize().background(GsAdmin.Warm)) {
                Box(modifier = Modifier.weight(1f)) {
                    ApprovalDetail(
                        row = realRows[0],
                        outcome = null,
                        busy = false,
                        onBack = {},
                        onApprove = {},
                        onReject = {},
                    )
                }
                AdminBottomBar(unread = 3, onAccount = {}, onGold = {}, onInbox = {}, onMore = {})
            }
        }
    }

    @Test
    fun approvalsConfirmSheet() {
        snapshot {
            Box(modifier = Modifier.fillMaxSize().background(GsAdmin.Warm)) {
                ConfirmSheet(row = realRows[0], onDismiss = {}, onConfirm = {})
            }
        }
    }
}
