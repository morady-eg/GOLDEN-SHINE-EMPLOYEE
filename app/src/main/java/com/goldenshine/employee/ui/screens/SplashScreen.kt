package com.goldenshine.employee.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.goldenshine.employee.BuildConfig
import com.goldenshine.employee.data.AppState
import com.goldenshine.employee.ui.components.AssetImage
import com.goldenshine.employee.ui.components.pressable
import com.goldenshine.employee.ui.theme.LocalGsDark

/** The spinner colour of the chosen splash: gold, as in the design he picked. */
private val GsSplashGold = Color(0xFFE8B84B)

/**
 * The first 1.8 seconds, to the sequence the owner approved on 16 December 2026: the wordmark grows
 * in, a green ring sweeps once around it, «بوابة الموظفين» rises underneath, and the app moves on.
 *
 * The animation is one-shot and never gates the boot: while it plays the app is already restoring the
 * session behind it, and a boot that finishes sooner simply cuts it short rather than making anyone
 * wait. A boot that fails shows its reason and a retry on the same screen.
 */
@Composable
fun SplashScreen(
    state: AppState,
    onRetry: () -> Unit,
) {
    val dark = LocalGsDark.current
    // 16 Dec 2026, the owner's chosen splash: the green the design sampled, top to bottom. The flat
    // colour is the same green for anything that cannot draw a gradient.
    val top = if (dark) Color(0xFF0B3A31) else Color(0xFF156759)
    val bottom = if (dark) Color(0xFF061C17) else Color(0xFF0C7451)

    // 0..1 over the whole 1.8s: the logo (0–0.55), the ring (0.2–0.9), the line of text (0.55–1).
    val logo = remember { Animatable(0f) }
    val ring = remember { Animatable(0f) }
    val line = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        logo.animateTo(1f, tween(700, easing = FastOutSlowInEasing))
    }
    LaunchedEffect(Unit) {
        ring.animateTo(1f, tween(900, delayMillis = 250, easing = FastOutSlowInEasing))
    }
    LaunchedEffect(Unit) {
        line.animateTo(1f, tween(650, delayMillis = 750, easing = FastOutSlowInEasing))
    }

    Box(
        modifier =
            Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(top, bottom))),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(contentAlignment = Alignment.Center) {
                // The arc: the owner's design sweeps a thin light arc over the wordmark and lets it
                // fade, so it is drawn as an open arc that fades out rather than a ring left behind.
                Canvas(modifier = Modifier.size(190.dp)) {
                    val t = ring.value
                    val alpha =
                        when {
                            t <= 0f -> 0f
                            t < 0.35f -> t / 0.35f
                            else -> 1f - (t - 0.35f) / 0.65f
                        }.coerceIn(0f, 1f)
                    if (alpha > 0f) {
                        val stroke = 2.5.dp.toPx()
                        val inset = stroke / 2
                        drawArc(
                            color = Color.White.copy(alpha = alpha * 0.9f),
                            startAngle = -160f + 45f * t,
                            sweepAngle = 130f,
                            useCenter = false,
                            topLeft = Offset(inset, inset),
                            size = Size(size.width - stroke, size.height - stroke),
                            style = Stroke(width = stroke, cap = StrokeCap.Round),
                        )
                    }
                }
                // 23 Dec 2026 — لا شعار ستارك على أي شاشة؛ الشاشة الافتتاحية بتحمل شعار الشركة،
                // على كارت أبيض عشان الأزرق يبان على التدرّج الأخضر الغامق.
                Box(
                    modifier =
                        Modifier
                            .clip(RoundedCornerShape(20.dp))
                            .background(Color.White)
                            .padding(horizontal = 18.dp, vertical = 14.dp)
                            .graphicsLayer {
                                alpha = logo.value.coerceIn(0f, 1f)
                                scaleX = 0.72f + 0.28f * logo.value
                                scaleY = 0.72f + 0.28f * logo.value
                            },
                ) {
                    AssetImage(
                        path = "images/logo_full_t.png",
                        modifier = Modifier.width(150.dp).height(118.dp),
                    )
                }
            }
            Spacer(Modifier.height(22.dp))
            Text(
                text = "بوابة الموظفين",
                color = Color.White.copy(alpha = line.value.coerceIn(0f, 1f)),
                fontSize = 15.sp,
                fontWeight = FontWeight.Normal,
                modifier = Modifier.graphicsLayer { translationY = (1f - line.value) * 26f },
            )
            Spacer(Modifier.height(26.dp))
            if (state.bootMessage == null) {
                CircularProgressIndicator(color = GsSplashGold, strokeWidth = 3.dp, modifier = Modifier.size(24.dp))
            } else {
                Text(
                    text = state.bootMessage,
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Normal,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 32.dp),
                )
                Spacer(Modifier.height(14.dp))
                Button(
                    modifier = Modifier.pressable(),
                    onClick = onRetry,
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2CB45A)),
                ) {
                    Text("حاول مرة أخرى", fontWeight = FontWeight.Normal, color = Color.White)
                }
            }
        }
        // The design keeps the build line at the foot of the splash, as it does on the login screen.
        Text(
            text = "الإصدار ${BuildConfig.VERSION_NAME}",
            color = Color.White.copy(alpha = 0.55f),
            fontSize = 11.sp,
            fontWeight = FontWeight.Normal,
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 26.dp),
        )
    }
}
