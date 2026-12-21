package com.goldenshine.employee.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlin.math.pow

/**
 * The confirmation that plays the moment a check-in is recorded: a green ring opens outward and
 * fades while the tick springs in. It runs once per successful check-in — `active` goes true for the
 * length of the animation and back to false — and draws nothing at all when it is not playing, so an
 * already-checked-in screen opened later shows the plain tick and no replay.
 */
@Composable
fun SuccessPulse(
    active: Boolean,
    color: Color,
    modifier: Modifier = Modifier,
    diameter: androidx.compose.ui.unit.Dp = 64.dp,
    // Render tests sample the same drawing at a chosen moment of the animation; the app never sets it.
    progressOverride: Float? = null,
) {
    val ring = remember { Animatable(0f) }
    val tick = remember { Animatable(0f) }
    LaunchedEffect(active) {
        if (!active) {
            ring.snapTo(0f)
            tick.snapTo(0f)
            return@LaunchedEffect
        }
        ring.snapTo(0f)
        tick.snapTo(0f)
        coroutineScope {
            launch { ring.animateTo(1f, tween(durationMillis = 700, easing = LinearOutSlowInEasing)) }
            launch { tick.animateTo(1f, spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessMedium)) }
        }
    }
    val ringValue = progressOverride ?: ring.value
    val tickValue = progressOverride?.let { easeOutBack(it) } ?: tick.value
    Box(modifier, contentAlignment = Alignment.Center) {
        if (active || progressOverride != null) {
            Box(
                Modifier
                    .size(diameter + (36 * ringValue).dp)
                    .alpha(1f - ringValue)
                    .border(width = 2.dp, color = color.copy(alpha = 0.55f), shape = CircleShape),
            )
            Icon(
                imageVector = Icons.Filled.Check,
                contentDescription = null,
                tint = color,
                modifier =
                    Modifier
                        .size(34.dp)
                        .graphicsLayer {
                            scaleX = tickValue
                            scaleY = tickValue
                            alpha = tickValue.coerceIn(0f, 1f)
                        },
            )
        }
    }
}

/** The spring's overshoot, as a curve, so a sampled frame matches what the running animation draws. */
private fun easeOutBack(t: Float): Float {
    val c = 1.7f
    val x = t - 1f
    return 1f + (c + 1f) * x.toDouble().pow(3).toFloat() + c * x.toDouble().pow(2).toFloat()
}
