package com.goldenshine.admin

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.android.resources.Density
import org.junit.Rule
import org.junit.Test

/** Renders طلبات الخامات and إبلاغ عن ماكينة معطلة from the build at 1080x2400 / 480 dpi. */
class AdminRequestsRenderTest {
    @get:Rule
    val paparazzi = Paparazzi(
        deviceConfig = DeviceConfig.PIXEL_6.copy(
            xdpi = 480,
            ydpi = 480,
            density = Density.XXHIGH,
            softButtons = false,
        ),
    )

    private val materials = listOf(
        RequestRow(
            id = "m1",
            kind = "material_request",
            employeeName = "إسلام شريف أبوسمره",
            siteName = "المستشفى السعودي الالماني بالإسكندرية",
            detail = "جوان · كابل 3 متر · لمبة ليد",
            quantity = "3 أصناف",
            photoPath = "",
            status = "pending",
            createdAt = "2026-12-05T10:12:00.000+00:00",
        ),
        RequestRow(
            id = "m2",
            kind = "material_request",
            employeeName = "إبراهيم عصام عشرى",
            siteName = "فندق مارسيليا بالمندرة (شارع الملك)",
            detail = "شريط لحام",
            quantity = "1 صنف",
            photoPath = "",
            status = "approved",
            createdAt = "2026-12-01T08:40:00.000+00:00",
        ),
    )

    private val machines = listOf(
        RequestRow(
            id = "x1",
            kind = "machine_replace",
            employeeName = "تامر جلال حسين السيد",
            siteName = "فندق صن رايز بالإسكندرية",
            detail = "ماكينة تلميع · الأزر بتعلق ومش بتلف",
            quantity = "",
            photoPath = "photo.jpg",
            status = "pending",
            createdAt = "2026-12-14T09:05:00.000+00:00",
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
    fun materialsList() {
        snapshot {
            AdminRequestsScreen(
                title = "طلبات الخامات",
                isMaterials = true,
                load = { materials },
                decide = { _, _, _ -> },
                onBack = {},
                unread = 3,
            )
        }
    }

    @Test
    fun machineReportsList() {
        snapshot {
            AdminRequestsScreen(
                title = "إبلاغ عن ماكينة معطلة",
                isMaterials = false,
                load = { machines },
                decide = { _, _, _ -> },
                onBack = {},
                unread = 3,
            )
        }
    }
}
