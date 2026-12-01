package com.yuka.musicplayer.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import com.yuka.musicplayer.ui.theme.OtoMotion
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
internal fun rememberTrackRowPressDepthState(): Animatable<Float, AnimationVector1D> {
    return remember { Animatable(0f) }
}

internal suspend fun handleTrackRowPress(
    scope: CoroutineScope,
    depth: Animatable<Float, AnimationVector1D>,
    isEnabled: Boolean,
    tryAwaitRelease: suspend () -> Boolean
) {
    if (!isEnabled) return
    val pressJob = scope.launch {
        delay(20L)
        depth.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 110, easing = OtoMotion.EmphasizedDecelerate)
        )
    }
    try {
        tryAwaitRelease()
    } finally {
        pressJob.cancel()
        if (depth.value > 0.0001f) {
            depth.animateTo(
                targetValue = 0f,
                animationSpec = OtoMotion.TactileSpring
            )
        }
    }
}

internal fun Modifier.trackRowPressDepthLayer(
    depth: Animatable<Float, AnimationVector1D>,
    baseAlpha: Float = 1f
): Modifier = graphicsLayer {
    val p = depth.value.coerceIn(0f, 1f)
    val s = 1f - 0.016f * p
    scaleX = s
    scaleY = s
    alpha = baseAlpha
}
