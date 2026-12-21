package com.goldenshine.employee

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.goldenshine.employee.domain.ChainRow
import com.goldenshine.employee.ui.design.DsAckDialog
import org.junit.Rule
import org.junit.Test

/** 17 Dec 2026: «تأكيد استلام المصاريف» — one green button, no cancel, the amount in the middle. */
class AckDialogRenderTest {
    @get:Rule
    val paparazzi = Paparazzi(deviceConfig = DeviceConfig.PIXEL_6)

    private fun row() =
        ChainRow(
            id = "c1",
            kind = "advance",
            employeeId = "e1",
            detail = "مصاريف أسبوعية",
            amount = 500.0,
            stage = 2,
            date = "2026-12-17",
            createdAt = "2026-12-17T10:00:00Z",
            receivedAt = null,
            ref = "EXP-261217-00068",
        )

    @Test
    fun ackDialog() {
        // Drawn over a screen so the scrim reads as a dimmed app, not a black canvas — that is how it
        // sits in the app: on top of whatever screen is open.
        paparazzi.snapshot {
            androidx.compose.foundation.layout.Box(
                modifier =
                    androidx.compose.ui.Modifier
                        .fillMaxSize()
                        .background(
                            androidx.compose.ui.graphics
                                .Color(0xFFFAF6EC),
                        ),
            ) {
                androidx.compose.foundation.layout.Column(
                    modifier =
                        androidx.compose.ui.Modifier
                            .fillMaxSize()
                            .padding(16.dp),
                ) {
                    androidx.compose.foundation.layout.Box(
                        modifier =
                            androidx.compose.ui.Modifier
                                .fillMaxWidth()
                                .height(110.dp)
                                .clip(
                                    androidx.compose.foundation.shape
                                        .RoundedCornerShape(20.dp),
                                ).background(
                                    androidx.compose.ui.graphics
                                        .Color(0xFF0C6B47),
                                ),
                    )
                    androidx.compose.foundation.layout
                        .Spacer(
                            androidx.compose.ui.Modifier
                                .height(14.dp),
                        )
                    androidx.compose.foundation.layout.Box(
                        modifier =
                            androidx.compose.ui.Modifier
                                .fillMaxWidth()
                                .height(90.dp)
                                .clip(
                                    androidx.compose.foundation.shape
                                        .RoundedCornerShape(20.dp),
                                ).background(
                                    androidx.compose.ui.graphics
                                        .Color(0xFFEFEADF),
                                ),
                    )
                }
                DsAckDialog(row = row(), index = 1, total = 2, busy = false, error = null, onConfirm = {})
            }
        }
    }
}
