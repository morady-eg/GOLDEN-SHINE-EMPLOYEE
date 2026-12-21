package com.goldenshine.employee

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccessTime
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.RemoveCircleOutline
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.goldenshine.employee.ui.design.DsObjectionSheet
import com.goldenshine.employee.ui.design.ObjectionLine
import org.junit.Rule
import org.junit.Test

/** 18 Dec 2026, his approved render (نسخة أ): the objection sheet as it opens over السجل. */
class ObjectionSheetRenderTest {
    @get:Rule
    val paparazzi = Paparazzi(deviceConfig = DeviceConfig.PIXEL_6)

    private val amber = Color(0xFFA97A00)
    private val red = Color(0xFFD93A31)
    private val ink = Color(0xFF1C1C1E)

    private fun lines() =
        listOf(
            ObjectionLine(Icons.Outlined.AccessTime, "البصمة", "9:55 ص", amber),
            ObjectionLine(Icons.Outlined.Info, "متأخر", "115 د", amber),
            ObjectionLine(Icons.Outlined.Payments, "أجر اليوم", "200 EGP", ink),
            ObjectionLine(Icons.Outlined.RemoveCircleOutline, "خصم التأخير", "-50 EGP", red),
            ObjectionLine(Icons.Outlined.RemoveCircleOutline, "الصافي", "150 EGP", red),
        )

    @Test
    fun objectionSheet() {
        paparazzi.snapshot {
            Box(modifier = Modifier.fillMaxSize().background(Color(0xFFFAF6EC))) {
                Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
                    Box(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .height(90.dp)
                                .clip(RoundedCornerShape(20.dp))
                                .background(Color(0xFFEFEADF)),
                    )
                }
                Box(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(top = 120.dp)
                            .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
                            .background(Color.White)
                            .padding(top = 14.dp),
                ) {
                    DsObjectionSheet(
                        title = "اعتراض على يوم ١٠ ديسمبر",
                        lines = lines(),
                        note = "",
                        onNote = {},
                        busy = false,
                        error = null,
                        onSubmit = {},
                        onCancel = {},
                    )
                }
            }
        }
    }

    @Test
    fun objectionSheetWithRefusal() {
        paparazzi.snapshot {
            Box(modifier = Modifier.fillMaxSize().background(Color(0xFFFAF6EC))) {
                Box(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(top = 60.dp)
                            .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
                            .background(Color.White)
                            .padding(top = 14.dp),
                ) {
                    DsObjectionSheet(
                        title = "اعتراض على يوم ١٠ ديسمبر",
                        lines = lines(),
                        note = "البصمة اتسجلت 9:55 وأنا كنت في الموقع 9:20",
                        onNote = {},
                        busy = false,
                        error = "السيرفر رفض: عندك اعتراض مسجل على اليوم ده بالفعل",
                        onSubmit = {},
                        onCancel = {},
                    )
                }
            }
        }
    }
}
