package com.goldenshine.admin

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Gold, drawn exactly as spec_v2 §4 describes: three layers stacked in one image box (body, head,
 * arm), clipped to a circle, waving on a 2000 ms cycle.
 *
 *   t = elapsed / cycle,  w = sin(2*pi*t)
 *   head offset y = -|w| * size * 0.004
 *   arm angle     = sin(2*pi*t*3) * 0.26 - 0.04   (radians)
 *   arm pivot     = (0.20, 0.755) of the image box
 *
 * The drawing sits 1.5dp above the circle on the login screen, so the helmet is not clipped by the
 * circle's top edge; the caller passes that through [lift].
 */
@Composable
fun GoldAvatar(
    modifier: Modifier = Modifier,
    cycleMillis: Int = 2000,
    lift: Float = 1.5f,
) {
    val base = ImageBitmap.imageResource(R.drawable.gold_base)
    val head = ImageBitmap.imageResource(R.drawable.gold_head)
    val arm = ImageBitmap.imageResource(R.drawable.gold_arm)

    val transition = rememberInfiniteTransition(label = "gold-wave")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = cycleMillis, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "gold-phase",
    )

    Canvas(modifier) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas
        val dst = IntSize(w.roundToInt(), h.roundToInt())
        val wave = sin(2.0 * PI * phase).toFloat()
        val headDy = -abs(wave) * h * 0.004f
        val armRad = sin(2.0 * PI * phase * 3.0) * 0.26 - 0.04
        val armDeg = (armRad * 180.0 / PI).toFloat()
        val pivot = Offset(w * 0.20f, h * 0.755f)
        val liftPx = lift.dp.toPx()

        clipPath(Path().apply { addOval(Rect(0f, 0f, w, h)) }) {
            translate(top = -liftPx) {
                drawImage(base, dstSize = dst)
                translate(top = headDy) {
                    drawImage(head, dstSize = dst)
                }
                rotate(degrees = armDeg, pivot = pivot) {
                    drawImage(arm, dstSize = dst)
                }
            }
        }
    }
}

/** Loads the three layers without drawing; used by previews/tests that need the bitmaps ready. */
@Composable
internal fun rememberGoldLayers(): List<ImageBitmap> = listOf(
    ImageBitmap.imageResource(R.drawable.gold_base),
    ImageBitmap.imageResource(R.drawable.gold_head),
    ImageBitmap.imageResource(R.drawable.gold_arm),
)
