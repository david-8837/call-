package com.callboost.android.ui.theme

import android.content.Context
import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.launch

/**
 * Fluid physical motion tokens inspired by Apple's Designing Fluid Interfaces:
 * - Critically damped springs (dampingRatio = 1.0f) by default for zero-overshoot settle.
 * - Snappy press-down response (scale 0.97f on pointer down) for instant tactile feedback.
 * - Reduced-motion awareness via system ANIMATOR_DURATION_SCALE.
 */
object CallBoostMotion {

    fun <T> fluidSpring(): SpringSpec<T> = spring(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = Spring.StiffnessMediumLow
    )

    fun <T> snappySpring(): SpringSpec<T> = spring(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = Spring.StiffnessMedium
    )

    fun isReducedMotionEnabled(context: Context): Boolean {
        return try {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1.0f
            ) == 0f
        } catch (_: Exception) {
            false
        }
    }
}

@Composable
fun rememberReducedMotion(): Boolean {
    val context = LocalContext.current
    return remember(context) { CallBoostMotion.isReducedMotionEnabled(context) }
}

/**
 * Responds immediately on pointer-down (scale 0.97f) and springs back on release/cancel,
 * without blocking or consuming downstream click handlers.
 */
fun Modifier.fluidPressScale(
    pressedScale: Float = 0.97f
): Modifier = composed {
    val reducedMotion = rememberReducedMotion()
    if (reducedMotion) return@composed this

    val scale = remember { Animatable(1f) }
    val scope = rememberCoroutineScope()

    this
        .graphicsLayer {
            scaleX = scale.value
            scaleY = scale.value
        }
        .pointerInput(pressedScale) {
            awaitPointerEventScope {
                while (true) {
                    awaitFirstDown(requireUnconsumed = false)
                    scope.launch {
                        scale.animateTo(pressedScale, CallBoostMotion.snappySpring())
                    }
                    waitForUpOrCancellation()
                    scope.launch {
                        scale.animateTo(1f, CallBoostMotion.fluidSpring())
                    }
                }
            }
        }
}
