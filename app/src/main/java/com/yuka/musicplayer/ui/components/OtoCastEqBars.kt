package com.yuka.musicplayer.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlin.math.sin

private val EQ_BAR_PHASES = floatArrayOf(0.0f, 1.4f, 2.7f)
private val EQ_BAR_FREQS = floatArrayOf(1.0f, 1.35f, 0.85f)
private val EQ_BAR_IDLE_HEIGHTS = floatArrayOf(0.45f, 0.72f, 0.36f)

/**
 * Oto CastEqBarsView-inspired 3-bar equalizer visualizer for the active USB DAC hero card.
 * Automatically runs at 0 FPS / 0% CPU when paused or lifecycle is not RESUMED.
 */
@Composable
fun OtoCastEqBars(
    isPlaying: Boolean,
    color: Color,
    modifier: Modifier = Modifier.size(width = 22.dp, height = 18.dp)
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    var animTimeSec by remember { mutableLongStateOf(0L) }

    LaunchedEffect(isPlaying) {
        if (!isPlaying) return@LaunchedEffect
        val startNanos = System.nanoTime()
        var lastEmittedNanos = 0L
        while (isActive) {
            if (!lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                delay(250L)
                continue
            }
            withFrameNanos { now ->
                if (now - lastEmittedNanos >= 33_000_000L) {
                    animTimeSec = (now - startNanos) / 1_000_000L
                    lastEmittedNanos = now
                }
            }
        }
    }

    Canvas(modifier = modifier) {
        val barCount = 3
        val gap = size.width * 0.16f
        val barWidth = (size.width - gap * (barCount - 1)) / barCount
        val t = (animTimeSec / 1000f) * 5.2f

        for (i in 0 until barCount) {
            val frac = if (isPlaying) {
                val raw = 0.5f + 0.5f * sin((t * EQ_BAR_FREQS[i] + EQ_BAR_PHASES[i]).toDouble()).toFloat()
                0.26f + 0.74f * raw
            } else {
                EQ_BAR_IDLE_HEIGHTS[i]
            }
            val barH = size.height * frac
            val left = i * (barWidth + gap)
            drawRoundRect(
                color = color,
                topLeft = Offset(left, size.height - barH),
                size = Size(barWidth, barH),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
            )
        }
    }
}
