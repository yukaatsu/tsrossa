package com.yuka.musicplayer.ui.theme

import android.os.Build
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Tracks the number of open modals/sheets across the app.
 * When > 0 and LocalModalBlurEnabled is true, the main screen content automatically
 * applies a GPU-accelerated backdrop blur.
 */
val LocalModalBlurCount = compositionLocalOf<MutableIntState> { mutableIntStateOf(0) }

/**
 * Controls whether opening a modal bottom sheet or dialog blurs the underlying screen.
 * Toggled by the user in Settings -> Appearance -> Modal Backdrop Blur.
 */
val LocalModalBlurEnabled = compositionLocalOf { true }

/**
 * Automatically registers and unregisters a modal bottom sheet with the global backdrop blur counter.
 */
@Composable
fun RegisterModalBlur(visible: Boolean) {
    val modalBlurCount = LocalModalBlurCount.current
    DisposableEffect(visible) {
        if (visible) {
            modalBlurCount.intValue++
        }
        onDispose {
            if (visible && modalBlurCount.intValue > 0) {
                modalBlurCount.intValue--
            }
        }
    }
}

/**
 * Isolates modal backdrop blur state reads and animates GPU RenderEffect on the RenderThread
 * via graphicsLayer so the root composable tree never recomposes during blur transitions.
 */
@Composable
fun ModalBlurContainer(
    modifier: Modifier = Modifier,
    suppressBlur: Boolean = false,
    maxBlurRadius: Dp = 3.dp,
    content: @Composable BoxScope.() -> Unit
) {
    val modalBlurEnabled = LocalModalBlurEnabled.current
    val modalBlurCount = LocalModalBlurCount.current
    val maxBlurPx = with(LocalDensity.current) { maxBlurRadius.toPx() }
    val cachedBlurEffect = remember(maxBlurPx) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && maxBlurPx > 0.5f) {
            BlurEffect(
                radiusX = maxBlurPx,
                radiusY = maxBlurPx,
                edgeTreatment = TileMode.Clamp
            )
        } else {
            null
        }
    }

    Box(
        modifier = modifier.graphicsLayer {
            val isBlurred = !suppressBlur &&
                modalBlurEnabled &&
                modalBlurCount.intValue > 0 &&
                cachedBlurEffect != null
            renderEffect = if (isBlurred) cachedBlurEffect else null
        },
        content = content
    )
}
