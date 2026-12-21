package com.goldenshine.employee.ui.components

import android.provider.Settings
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext

/**
 * The one press behaviour of the app: whatever is tappable dips slightly under the finger and comes
 * back on lift, in about a tenth of a second, next to the ripple it already has.
 *
 * It never stands between the finger and the action. The pointer handler only watches — it consumes
 * nothing — so the click underneath fires on the same frame it always did and the dip runs alongside
 * it. When the phone asks for animations to be off (`Settings.Global.ANIMATOR_DURATION_SCALE` = 0, the
 * accessibility and battery-saver setting), the dip is skipped and only the action happens.
 */
fun Modifier.pressable(
    enabled: Boolean = true,
    pressedScale: Float = 0.97f,
): Modifier =
    composed {
        val context = LocalContext.current
        val animationsOn =
            remember(context) {
                runCatching {
                    Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) > 0f
                }.getOrDefault(true)
            }
        var pressed by remember { mutableStateOf(false) }
        val scale by animateFloatAsState(
            targetValue = if (pressed && enabled && animationsOn) pressedScale else 1f,
            // Short and settled: long enough to be seen, short enough that a fast double tap is not
            // still coming back from the first one.
            animationSpec = spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMedium),
            label = "pressableScale",
        )
        this
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }.pointerInput(enabled, animationsOn) {
                if (!enabled || !animationsOn) return@pointerInput
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    pressed = true
                    waitForUpOrCancellation()
                    pressed = false
                }
            }
    }

/** A press that is already known from a component's own interaction source (Material buttons). */
@Composable
fun Modifier.pressableFrom(
    pressed: Boolean,
    enabled: Boolean = true,
    pressedScale: Float = 0.97f,
): Modifier {
    val context = LocalContext.current
    val animationsOn =
        remember(context) {
            runCatching {
                Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) > 0f
            }.getOrDefault(true)
        }
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled && animationsOn) pressedScale else 1f,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMedium),
        label = "pressableScale",
    )
    return this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}
