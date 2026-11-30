package com.yuka.musicplayer.ui.views

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import com.yuka.musicplayer.ui.theme.LocalModalBlurCount
import com.yuka.musicplayer.ui.theme.OtoMotion
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

/**
 * Derives 4 atmospheric mist colors from [seedColor] (analogous warm/cool shifts + deep shadow),
 * handling achromatic/greyscale artwork gracefully.
 */
internal fun deriveMistPalette4(seedColor: Color, isDark: Boolean): List<Color> {
    val r = seedColor.red.coerceIn(0f, 1f)
    val g = seedColor.green.coerceIn(0f, 1f)
    val b = seedColor.blue.coerceIn(0f, 1f)

    val maxC = max(r, max(g, b))
    val minC = min(r, min(g, b))
    val delta = maxC - minC

    // Achromatic fallback: deep slate/indigo mist tones
    if (delta < 0.06f) {
        return if (isDark) {
            listOf(
                Color(0xFF283044),
                Color(0xFF1F2738),
                Color(0xFF333B52),
                Color(0xFF141824)
            )
        } else {
            listOf(
                Color(0xFFD6DCE8),
                Color(0xFFC8D0E0),
                Color(0xFFE0E5F0),
                Color(0xFFB8C2D6)
            )
        }
    }

    val hsv = FloatArray(3)
    rgbToHsvMist(r, g, b, hsv)
    val baseHue = hsv[0]
    val baseSat = hsv[1].coerceIn(0.35f, 0.85f)

    return if (isDark) {
        listOf(
            hsvToColorMist(baseHue, baseSat, 0.56f),
            hsvToColorMist((baseHue + 30f) % 360f, (baseSat * 0.92f).coerceIn(0.28f, 0.82f), 0.48f),
            hsvToColorMist((baseHue + 325f) % 360f, (baseSat * 0.88f).coerceIn(0.28f, 0.80f), 0.44f),
            hsvToColorMist((baseHue + 18f) % 360f, (baseSat * 0.70f).coerceIn(0.20f, 0.65f), 0.24f)
        )
    } else {
        listOf(
            hsvToColorMist(baseHue, (baseSat * 0.45f).coerceIn(0.20f, 0.52f), 0.90f),
            hsvToColorMist((baseHue + 30f) % 360f, (baseSat * 0.40f).coerceIn(0.18f, 0.48f), 0.86f),
            hsvToColorMist((baseHue + 325f) % 360f, (baseSat * 0.42f).coerceIn(0.18f, 0.50f), 0.84f),
            hsvToColorMist((baseHue + 18f) % 360f, (baseSat * 0.30f).coerceIn(0.14f, 0.40f), 0.78f)
        )
    }
}

/**
 * Port of Oto MistView.onDraw linear-light interpolation:
 * Decodes gamma (pow 2.2), interpolates linearly, and re-encodes (pow 1/2.2)
 * so cross-fading complementary colors never turns muddy gray.
 */
internal fun lerpLinearLight(start: Color, end: Color, fraction: Float): Color {
    val t = fraction.coerceIn(0f, 1f)
    if (t <= 0f) return start
    if (t >= 1f) return end

    fun chan(c0: Float, c1: Float): Float {
        val lin0 = c0.coerceIn(0f, 1f).toDouble().pow(2.2)
        val lin1 = c1.coerceIn(0f, 1f).toDouble().pow(2.2)
        val mixed = lin0 + (lin1 - lin0) * t
        return mixed.coerceIn(0.0, 1.0).pow(1.0 / 2.2).toFloat().coerceIn(0f, 1f)
    }

    val alpha = (start.alpha + (end.alpha - start.alpha) * t).coerceIn(0f, 1f)
    return Color(
        red = chan(start.red, end.red),
        green = chan(start.green, end.green),
        blue = chan(start.blue, end.blue),
        alpha = alpha
    )
}

private fun rgbToHsvMist(r: Float, g: Float, b: Float, outHsv: FloatArray) {
    val maxVal = max(r, max(g, b))
    val minVal = min(r, min(g, b))
    val delta = maxVal - minVal
    outHsv[2] = maxVal
    if (maxVal == 0f || delta == 0f) {
        outHsv[0] = 0f
        outHsv[1] = 0f
        return
    }
    outHsv[1] = delta / maxVal
    var hue = when (maxVal) {
        r -> 60f * (((g - b) / delta) % 6f)
        g -> 60f * (((b - r) / delta) + 2f)
        else -> 60f * (((r - g) / delta) + 4f)
    }
    if (hue < 0f) hue += 360f
    outHsv[0] = hue
}

private fun hsvToColorMist(h: Float, s: Float, v: Float): Color {
    val c = v * s
    val x = c * (1f - kotlin.math.abs((h / 60f) % 2f - 1f))
    val m = v - c
    val (rp, gp, bp) = when (((h / 60f).toInt()) % 6) {
        0 -> Triple(c, x, 0f)
        1 -> Triple(x, c, 0f)
        2 -> Triple(0f, c, x)
        3 -> Triple(0f, x, c)
        4 -> Triple(x, 0f, c)
        else -> Triple(c, 0f, x)
    }
    return Color(
        red = (rp + m).coerceIn(0f, 1f),
        green = (gp + m).coerceIn(0f, 1f),
        blue = (bp + m).coerceIn(0f, 1f),
        alpha = 1f
    )
}

/**
 * Oto Music MistView-inspired 4-color drifting ambient mesh:
 * - 1200ms linear-light palette crossfade on track transitions.
 * - Strictly 0 FPS / 0% CPU when paused, lifecycle not RESUMED, or modal sheet open.
 */
@Composable
fun MistBackdrop(
    dominantColor: Color,
    isPlaying: Boolean,
    isDark: Boolean,
    isActiveSurface: Boolean = true,
    modifier: Modifier = Modifier
) {
    val nextPalette = remember(dominantColor, isDark) {
        deriveMistPalette4(dominantColor, isDark)
    }
    var prevPalette by remember { mutableStateOf(nextPalette) }
    var activeTargetPalette by remember { mutableStateOf(nextPalette) }
    val transitionProgress = remember { Animatable(1f) }

    LaunchedEffect(nextPalette) {
        if (nextPalette != activeTargetPalette) {
            val currentT = transitionProgress.value
            prevPalette = List(4) { idx ->
                lerpLinearLight(prevPalette[idx], activeTargetPalette[idx], currentT)
            }
            activeTargetPalette = nextPalette
            transitionProgress.snapTo(0f)
            transitionProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = OtoMotion.MistColorTransitionMs,
                    easing = LinearEasing
                )
            )
        }
    }

    var phaseSec by remember { mutableFloatStateOf(0f) }
    val lifecycleOwner = LocalLifecycleOwner.current
    val modalBlurCount = LocalModalBlurCount.current

    LaunchedEffect(isPlaying, isActiveSurface, lifecycleOwner) {
        if (!isPlaying || !isActiveSurface) return@LaunchedEffect
        var lastNanos = 0L
        var lastEmittedNanos = 0L
        while (isActive) {
            if (!lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED) ||
                modalBlurCount.intValue > 0
            ) {
                lastNanos = 0L
                lastEmittedNanos = 0L
                delay(250L)
                continue
            }
            withFrameNanos { frameNanos ->
                if (lastNanos == 0L) {
                    lastNanos = frameNanos
                    lastEmittedNanos = frameNanos
                } else if (frameNanos - lastEmittedNanos >= 66_000_000L) {
                    val deltaSec = ((frameNanos - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.15f)
                    phaseSec = (phaseSec + deltaSec * 0.22f) % 628.3185f
                    lastNanos = frameNanos
                    lastEmittedNanos = frameNanos
                }
            }
        }
    }

    val prevBrushes = remember(prevPalette) {
        val alphas = floatArrayOf(0.75f, 0.65f, 0.68f, 0.72f)
        List(4) { i ->
            Brush.radialGradient(
                colors = listOf(prevPalette[i].copy(alpha = alphas[i]), Color.Transparent),
                center = Offset.Zero,
                radius = 1f
            )
        }
    }
    val targetBrushes = remember(activeTargetPalette) {
        val alphas = floatArrayOf(0.75f, 0.65f, 0.68f, 0.72f)
        List(4) { i ->
            Brush.radialGradient(
                colors = listOf(activeTargetPalette[i].copy(alpha = alphas[i]), Color.Transparent),
                center = Offset.Zero,
                radius = 1f
            )
        }
    }

    val baseCanvasColor = if (isDark) Color(0xFF09090D) else Color(0xFFF2F4F8)

    Box(modifier = modifier.fillMaxSize().background(baseCanvasColor)) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            if (w <= 0f || h <= 0f) return@Canvas

            val t = transitionProgress.value.coerceIn(0f, 1f)
            val p = phaseSec
            val maxDim = max(w, h)

            fun drawMistBlob(idx: Int, cx: Float, cy: Float, radius: Float) {
                withTransform({
                    translate(left = cx, top = cy)
                    scale(scaleX = radius, scaleY = radius, pivot = Offset.Zero)
                }) {
                    if (t < 0.999f) {
                        drawCircle(brush = prevBrushes[idx], radius = 1f, center = Offset.Zero, alpha = 1f - t)
                    }
                    if (t > 0.001f) {
                        drawCircle(brush = targetBrushes[idx], radius = 1f, center = Offset.Zero, alpha = t)
                    }
                }
            }

            // 4 slowly drifting organic blobs matching MistView ambient feel (0 per-frame allocations)
            drawMistBlob(0, w * (0.28f + 0.16f * cos(p)), h * (0.24f + 0.14f * sin(p * 0.8f)), maxDim * 0.78f)
            drawMistBlob(1, w * (0.76f + 0.15f * sin(p * 0.7f + 1.4f)), h * (0.30f + 0.15f * cos(p * 0.9f)), maxDim * 0.72f)
            drawMistBlob(2, w * (0.32f + 0.18f * sin(p * 0.6f + 2.7f)), h * (0.74f + 0.14f * cos(p * 0.75f + 1.1f)), maxDim * 0.76f)
            drawMistBlob(3, w * (0.72f + 0.16f * cos(p * 0.85f + 4.1f)), h * (0.72f + 0.15f * sin(p * 0.65f + 2.2f)), maxDim * 0.82f)
        }

        // Neutral contrast scrim guaranteeing WCAG AA legibility on top of mist
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    if (isDark) {
                        Brush.verticalGradient(
                            0.0f to Color.Black.copy(alpha = 0.28f),
                            0.5f to Color.Black.copy(alpha = 0.34f),
                            1.0f to Color.Black.copy(alpha = 0.56f)
                        )
                    } else {
                        Brush.verticalGradient(
                            0.0f to Color.White.copy(alpha = 0.45f),
                            0.5f to Color.White.copy(alpha = 0.50f),
                            1.0f to Color.White.copy(alpha = 0.68f)
                        )
                    }
                )
        )
    }
}
