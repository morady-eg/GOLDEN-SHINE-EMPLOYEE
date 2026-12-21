package com.goldenshine.employee

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.goldenshine.employee.data.AppState
import com.goldenshine.employee.data.Phase
import com.goldenshine.employee.domain.ChainRow
import com.goldenshine.employee.domain.GsRole
import com.goldenshine.employee.domain.Profile
import com.goldenshine.employee.ui.design.DsExpensesListScreen
import com.goldenshine.employee.ui.theme.GsTheme
import org.junit.Rule
import org.junit.Test

/** The two heaviest new screens, drawn once so a composition error cannot reach a phone unseen. */
class NewScreensRenderTest {
    @get:Rule
    val paparazzi =
        Paparazzi(
            deviceConfig = DeviceConfig.PIXEL_6.copy(screenWidth = 1080, screenHeight = 2400, softButtons = false),
        )

    private val me =
        Profile(
            id = "emp-fixture-1",
            name = "موظف تجريبي",
            phone = "01000000000",
            role = GsRole.EMPLOYEE,
            city = "الإسكندرية",
            active = true,
            siteId = null,
            jobTitle = "فني",
            shift = "",
            dayOff = 5,
            mustChangePassword = false,
        )

    private val state =
        AppState(
            phase = Phase.SIGNED_IN,
            profile = me,
            chain =
                listOf(
                    ChainRow(
                        id = "c1",
                        kind = "advance",
                        employeeId = me.id,
                        detail = "مصاريف أسبوعية",
                        amount = 200.0,
                        stage = 0,
                        date =
                            com.goldenshine.employee.core.GsClock
                                .monthKey() + "-16",
                        createdAt = null,
                        receivedAt = null,
                        ref = null,
                    ),
                    ChainRow(
                        id = "c2",
                        kind = "advance",
                        employeeId = me.id,
                        detail = "مصاريف أسبوعية",
                        amount = 75.0,
                        stage = 3,
                        date =
                            com.goldenshine.employee.core.GsClock
                                .monthKey() + "-14",
                        createdAt = null,
                        receivedAt = null,
                        ref = null,
                    ),
                ),
            chainRead = true,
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
    fun expensesList() =
        shot("new-75-expenses-list") {
            DsExpensesListScreen(
                state = state,
                unread = 0,
                onBell = {},
                onMenu = {},
                onNewRequest = {},
            )
        }
}
