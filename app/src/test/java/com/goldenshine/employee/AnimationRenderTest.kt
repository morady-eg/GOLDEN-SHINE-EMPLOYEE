package com.goldenshine.employee

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.goldenshine.employee.ui.components.SuccessPulse
import com.goldenshine.employee.ui.theme.GsTheme
import kotlinx.coroutines.delay
import org.junit.Rule
import org.junit.Test

/**
 * The check-in motion as it actually runs, captured frame by frame: the confirmation that plays when
 * the server takes the check-in, and the button's answer to a finger on it. A still render cannot show
 * motion, so these are recorded as gifs by the same composable code the app uses.
 */
class AnimationRenderTest {
    @get:Rule
    val paparazzi =
        Paparazzi(
            deviceConfig = DeviceConfig.PIXEL_6.copy(screenWidth = 720, screenHeight = 360, softButtons = false),
        )

    @Test
    fun checkInSuccess() =
        paparazzi.gif("anim-checkin-success", 0L, 1_300L, 15) {
            GsTheme(dark = false) {
                Box(
                    Modifier.fillMaxWidth().height(360.dp).background(Color.White),
                    contentAlignment = Alignment.Center,
                ) {
                    SuccessPulse(active = true, color = Color(0xFF2E7D32))
                }
            }
        }

    /** The confirmation sampled at four moments of its run, from the same drawing code. */
    @Test
    fun checkInSuccessFrames() {
        listOf(0f, 0.3f, 0.6f, 1f).forEach { p ->
            val name = "anim-frame-" + (p * 100).toInt()
            paparazzi.snapshot(name) {
                GsTheme(dark = false) {
                    Box(
                        Modifier.fillMaxWidth().height(360.dp).background(Color.White),
                        contentAlignment = Alignment.Center,
                    ) {
                        SuccessPulse(active = true, color = Color(0xFF2E7D32), progressOverride = p)
                    }
                }
            }
        }
    }

    @Test
    fun checkInPress() =
        paparazzi.gif("anim-checkin-press", 0L, 1_100L, 15) {
            GsTheme(dark = false) {
                Box(
                    Modifier.fillMaxWidth().height(360.dp).background(Color.White),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        val source = remember { MutableInteractionSource() }
                        val pressed by source.collectIsPressedAsState()
                        val scale by animateFloatAsState(
                            targetValue = if (pressed) 0.97f else 1f,
                            animationSpec = spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMediumLow),
                            label = "press",
                        )
                        // A real press on the same interaction source the button uses: down at 150 ms,
                        // up at 650 ms, exactly what a finger does.
                        LaunchedEffect(source) {
                            delay(150)
                            source.emit(PressInteraction.Press(androidx.compose.ui.geometry.Offset.Zero))
                            delay(500)
                            source.emit(PressInteraction.Release(PressInteraction.Press(androidx.compose.ui.geometry.Offset.Zero)))
                        }
                        Button(
                            onClick = {},
                            interactionSource = source,
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .height(58.dp)
                                    .graphicsLayer {
                                        scaleX = scale
                                        scaleY = scale
                                    },
                            shape = RoundedCornerShape(18.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1E9E5A), contentColor = Color.White),
                        ) {
                            Text("سجل حضوري الآن", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Black)
                        }
                    }
                }
            }
        }
}
