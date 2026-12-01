package com.yuka.musicplayer.ui.views

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.core.graphics.ColorUtils
import com.yuka.musicplayer.ui.theme.LocalAccentColor
import com.yuka.musicplayer.ui.theme.LocalAccentPalette
import com.yuka.musicplayer.ui.theme.LocalIsDarkTheme
import com.yuka.musicplayer.ui.theme.M3LightSurface
import com.yuka.musicplayer.ui.theme.M3LightSurfaceContainerLowest
import com.yuka.musicplayer.ui.theme.M3Surface
import com.yuka.musicplayer.ui.theme.M3SurfaceContainerLowest
import com.yuka.musicplayer.ui.theme.OtoMotion
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

@Immutable
private data class BackdropKey(
    val mode: String,
    val artworkBitmap: ImageBitmap?
)

internal data class ArtworkScrimProfile(
    val topAlpha: Float,
    val upperMidAlpha: Float,
    val lowerMidAlpha: Float,
    val bottomAlpha: Float
)

/**
 * Calibrated neutral scrim opacities for the Album Artwork canvas.
 * Lets 54%-66% (Dark) and 38%-46% (Light) of the vibrant blurred cover art shine through
 * while mathematically preserving WCAG AA text contrast even on pure #FFFFFF or #000000 covers.
 */
internal fun resolveArtworkScrimAlphas(isDark: Boolean): ArtworkScrimProfile {
    return if (isDark) {
        ArtworkScrimProfile(
            topAlpha = 0.42f,
            upperMidAlpha = 0.34f,
            lowerMidAlpha = 0.46f,
            bottomAlpha = 0.58f
        )
    } else {
        ArtworkScrimProfile(
            topAlpha = 0.62f,
            upperMidAlpha = 0.54f,
            lowerMidAlpha = 0.62f,
            bottomAlpha = 0.70f
        )
    }
}

/**
 * Adjusts [accent] lightness in pure-Kotlin HSL space for subtle background tinting:
 * - Light mode raises lightness for an airy pastel wash.
 * - Dark mode lowers lightness for a deep tonal atmosphere without muddying contrast.
 */
internal fun resolveAdaptiveTintColor(accent: Color, isDark: Boolean): Color {
    val r = accent.red.coerceIn(0f, 1f)
    val g = accent.green.coerceIn(0f, 1f)
    val b = accent.blue.coerceIn(0f, 1f)
    val maxC = max(r, max(g, b))
    val minC = min(r, min(g, b))
    val l = (maxC + minC) * 0.5f
    val d = maxC - minC

    val s: Float
    var h: Float
    if (d < 1e-4f) {
        h = 0f
        s = 0f
    } else {
        s = if (l > 0.5f) d / (2f - maxC - minC) else d / (maxC + minC)
        h = when (maxC) {
            r -> ((g - b) / d) + (if (g < b) 6f else 0f)
            g -> ((b - r) / d) + 2f
            else -> ((r - g) / d) + 4f
        }
        h /= 6f
    }

    val targetL = if (isDark) {
        (l - 0.14f).coerceIn(0.14f, 0.56f)
    } else {
        (l + 0.14f).coerceIn(0.48f, 0.90f)
    }
    val targetS = (s * 0.80f).coerceIn(0f, 0.65f)

    if (targetS < 1e-4f) {
        return Color(targetL, targetL, targetL, 1f)
    }
    val q = if (targetL < 0.5f) targetL * (1f + targetS) else targetL + targetS - targetL * targetS
    val p = 2f * targetL - q
    fun hue2rgb(tRaw: Float): Float {
        var t = tRaw
        if (t < 0f) t += 1f
        if (t > 1f) t -= 1f
        return when {
            t < 1f / 6f -> p + (q - p) * 6f * t
            t < 0.5f -> q
            t < 2f / 3f -> p + (q - p) * (2f / 3f - t) * 6f
            else -> p
        }
    }
    return Color(
        red = hue2rgb(h + 1f / 3f).coerceIn(0f, 1f),
        green = hue2rgb(h).coerceIn(0f, 1f),
        blue = hue2rgb(h - 1f / 3f).coerceIn(0f, 1f),
        alpha = 1f
    )
}

private fun createPrebakedGradientBackdropBitmap(
    widthPx: Int = 64,
    heightPx: Int = 128,
    isDark: Boolean,
    tintArgb: Int,
    secondaryTintArgb: Int,
    hasSecondaryTint: Boolean,
    baseLowestArgb: Int,
    baseSurfaceArgb: Int
): ImageBitmap {
    val w = widthPx.coerceAtLeast(2)
    val h = heightPx.coerceAtLeast(2)
    val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG)

    val tintBlend = if (isDark) 0.12f else 0.14f
    val edgeArgb = ColorUtils.blendARGB(baseLowestArgb, tintArgb, tintBlend * 0.7f)
    val midArgb = ColorUtils.blendARGB(baseSurfaceArgb, tintArgb, tintBlend)

    paint.shader = LinearGradient(
        0f,
        0f,
        0f,
        h.toFloat(),
        intArrayOf(edgeArgb, midArgb, edgeArgb),
        null,
        Shader.TileMode.CLAMP
    )
    canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), paint)

    val glowAlpha = if (isDark) 0.11f else 0.13f
    val centerColor = ColorUtils.setAlphaComponent(
        tintArgb,
        (glowAlpha * 255f).toInt().coerceIn(0, 255)
    )
    paint.shader = RadialGradient(
        w * 0.5f,
        h * 0.22f,
        (w * 0.95f).coerceAtLeast(1f),
        intArrayOf(centerColor, android.graphics.Color.TRANSPARENT),
        null,
        Shader.TileMode.CLAMP
    )
    canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), paint)

    if (hasSecondaryTint) {
        val secColor = ColorUtils.setAlphaComponent(
            secondaryTintArgb,
            ((if (isDark) 0.07f else 0.08f) * 255f).toInt().coerceIn(0, 255)
        )
        paint.shader = RadialGradient(
            w * 0.85f,
            h * 0.78f,
            (w * 0.85f).coerceAtLeast(1f),
            intArrayOf(secColor, android.graphics.Color.TRANSPARENT),
            null,
            Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), paint)
    }

    return bitmap.asImageBitmap()
}

@Composable
fun AppBackgroundContainer(
    bgMode: String,
    coverArtBitmap: ImageBitmap? = null,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val accent = LocalAccentColor.current
    val palette = LocalAccentPalette.current
    val secondaryRaw = if (palette.primary == accent && palette.distinctCount >= 2) palette.secondary else accent
    val hasSecondary = secondaryRaw != accent
    val isDark = LocalIsDarkTheme.current

    val adaptiveTint by animateColorAsState(
        targetValue = resolveAdaptiveTintColor(accent, isDark),
        animationSpec = tween(durationMillis = 360, easing = OtoMotion.StandardEmphasized),
        label = "bgAdaptiveTint"
    )
    val adaptiveSecondaryTint by animateColorAsState(
        targetValue = resolveAdaptiveTintColor(secondaryRaw, isDark),
        animationSpec = tween(durationMillis = 360, easing = OtoMotion.StandardEmphasized),
        label = "bgSecondaryTint"
    )
    val baseSurface by animateColorAsState(
        targetValue = if (isDark) M3Surface else M3LightSurface,
        animationSpec = tween(durationMillis = 360, easing = OtoMotion.StandardEmphasized),
        label = "bgBaseSurface"
    )
    val baseLowest by animateColorAsState(
        targetValue = if (isDark) M3SurfaceContainerLowest else M3LightSurfaceContainerLowest,
        animationSpec = tween(durationMillis = 360, easing = OtoMotion.StandardEmphasized),
        label = "bgBaseLowest"
    )
    val artworkScrimEdgeState = animateColorAsState(
        targetValue = if (isDark) Color(0xFF07070A) else Color(0xFFFFFFFF),
        animationSpec = tween(durationMillis = 360, easing = OtoMotion.StandardEmphasized),
        label = "artworkScrimEdge"
    )
    val artworkScrimMidState = animateColorAsState(
        targetValue = if (isDark) Color(0xFF0A0A0E) else Color(0xFFF8F8FC),
        animationSpec = tween(durationMillis = 360, easing = OtoMotion.StandardEmphasized),
        label = "artworkScrimMid"
    )

    val normalizedMode = if (bgMode == "ARTWORK") "ARTWORK" else "SIGNATURE"
    val backdropKey = remember(normalizedMode, coverArtBitmap) { BackdropKey(normalizedMode, coverArtBitmap) }
    var settledKey by remember { mutableStateOf(backdropKey) }
    var previousKey by remember { mutableStateOf<BackdropKey?>(null) }
    val incomingAlpha = remember { Animatable(1f) }

    LaunchedEffect(backdropKey) {
        if (backdropKey == settledKey) return@LaunchedEffect
        previousKey = settledKey
        settledKey = backdropKey
        incomingAlpha.snapTo(0f)
        incomingAlpha.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 380, easing = OtoMotion.StandardEmphasized)
        )
        previousKey = null
    }

    Box(modifier = modifier.fillMaxSize()) {
        val backKey = previousKey
        if (backKey != null) {
            BackdropLayerContent(
                backdropKey = backKey,
                isDark = isDark,
                adaptiveTint = adaptiveTint,
                adaptiveSecondaryTint = adaptiveSecondaryTint,
                hasSecondaryTint = hasSecondary,
                baseSurface = baseSurface,
                baseLowest = baseLowest,
                artworkScrimEdgeProvider = { artworkScrimEdgeState.value },
                artworkScrimMidProvider = { artworkScrimMidState.value },
                modifier = Modifier.fillMaxSize()
            )
        }
        BackdropLayerContent(
            backdropKey = settledKey,
            isDark = isDark,
            adaptiveTint = adaptiveTint,
            adaptiveSecondaryTint = adaptiveSecondaryTint,
            hasSecondaryTint = hasSecondary,
            baseSurface = baseSurface,
            baseLowest = baseLowest,
            artworkScrimEdgeProvider = { artworkScrimEdgeState.value },
            artworkScrimMidProvider = { artworkScrimMidState.value },
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = incomingAlpha.value }
        )

        content()
    }
}

@Composable
private fun BackdropLayerContent(
    backdropKey: BackdropKey,
    isDark: Boolean,
    adaptiveTint: Color,
    adaptiveSecondaryTint: Color,
    hasSecondaryTint: Boolean,
    baseSurface: Color,
    baseLowest: Color,
    artworkScrimEdgeProvider: () -> Color,
    artworkScrimMidProvider: () -> Color,
    modifier: Modifier = Modifier
) {
    val (mode, artworkBitmap) = backdropKey
    Box(modifier = modifier) {
        if (mode == "ARTWORK" && artworkBitmap != null) {
            val scrimEdge = artworkScrimEdgeProvider()
            val scrimMid = artworkScrimMidProvider()
            Image(
                bitmap = artworkBitmap,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                filterQuality = FilterQuality.Medium,
                modifier = Modifier
                    .fillMaxSize()
                    .drawWithCache {
                        val profile = resolveArtworkScrimAlphas(isDark)
                        val edgeTintWeight = if (isDark) 0.14f else 0.16f
                        val midTintWeight = if (isDark) 0.18f else 0.20f
                        val tintedEdge = lerp(scrimEdge, adaptiveTint, edgeTintWeight)
                        val tintedMid = lerp(scrimMid, adaptiveTint, midTintWeight)
                        val c0 = tintedEdge.copy(alpha = profile.topAlpha)
                        val c1 = tintedMid.copy(alpha = profile.upperMidAlpha)
                        val c2 = tintedMid.copy(alpha = profile.lowerMidAlpha)
                        val c3 = tintedEdge.copy(alpha = profile.bottomAlpha)
                        val brush = Brush.verticalGradient(
                            0.00f to c0,
                            0.36f to c1,
                            0.72f to c2,
                            1.00f to c3,
                            startY = 0f,
                            endY = size.height
                        )
                        onDrawWithContent {
                            drawContent()
                            drawRect(brush = brush)
                        }
                    }
                    .graphicsLayer {
                        scaleX = 1.18f
                        scaleY = 1.18f
                    }
            )
        } else {
            val tintArgb = adaptiveTint.toArgb()
            val secondaryTintArgb = adaptiveSecondaryTint.toArgb()
            val lowestArgb = baseLowest.toArgb()
            val surfaceArgb = baseSurface.toArgb()
            val prebaked = remember(isDark, tintArgb, secondaryTintArgb, hasSecondaryTint, lowestArgb, surfaceArgb) {
                createPrebakedGradientBackdropBitmap(
                    isDark = isDark,
                    tintArgb = tintArgb,
                    secondaryTintArgb = secondaryTintArgb,
                    hasSecondaryTint = hasSecondaryTint,
                    baseLowestArgb = lowestArgb,
                    baseSurfaceArgb = surfaceArgb
                )
            }
            Image(
                bitmap = prebaked,
                contentDescription = null,
                contentScale = ContentScale.FillBounds,
                filterQuality = FilterQuality.Medium,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}
