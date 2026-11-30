package com.yuka.musicplayer.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.yuka.musicplayer.util.ColorContrastHelper

/**
 * Tonal container color resolver:
 * Calculates Material 3 tonal elevation by blending [LocalAccentColor]
 * into the active base surface at a specified tone ratio.
 */
fun resolveM3TonalSurface(
    baseSurface: Color,
    accent: Color,
    tintRatio: Float = 0.10f,
    alpha: Float = 0.85f
): Color {
    return Color(
        red = (baseSurface.red * (1f - tintRatio) + accent.red * tintRatio).coerceIn(0f, 1f),
        green = (baseSurface.green * (1f - tintRatio) + accent.green * tintRatio).coerceIn(0f, 1f),
        blue = (baseSurface.blue * (1f - tintRatio) + accent.blue * tintRatio).coerceIn(0f, 1f),
        alpha = alpha
    )
}

@Immutable
data class AnimatedM3Palette(
    val surfaceBase: Color,
    val surfaceContainerLow: Color,
    val surfaceContainer: Color,
    val surfaceContainerHigh: Color,
    val onSurface: Color,
    val onSurfaceVariant: Color,
    val subtleFillBase: Color = Color.White
)

/**
 * Contrast-aware foreground resolver for buttons/badges filled with [accent].
 * Ensures WCAG contrast on both dark curated seeds (#415F91) and pastel seeds (#AAC7FF).
 */
fun resolveOnAccentColor(accent: Color): Color =
    if (ColorContrastHelper.calculateLuminance(accent) > 0.42f) Color(0xFF0E0D13) else Color.White

val LocalAnimatedM3Palette = compositionLocalOf<AnimatedM3Palette?> { null }

fun computeRawM3SurfaceBase(bgMode: String, accent: Color, isDark: Boolean): Color {
    val isArtwork = bgMode == "ARTWORK" || bgMode == "BLUR"
    val alpha = 0.65f
    return if (isDark) {
        if (bgMode == "BLACK") {
            resolveM3TonalSurface(Color(0xFF070709), accent, 0.05f, alpha)
        } else {
            resolveM3TonalSurface(Color(0xFF0A0A0C), accent, if (isArtwork) 0.10f else 0.07f, alpha)
        }
    } else {
        resolveM3TonalSurface(M3LightSurface, accent, if (isArtwork) 0.09f else 0.06f, alpha)
    }
}

fun computeRawM3SurfaceContainerLow(bgMode: String, accent: Color, isDark: Boolean): Color {
    val isArtwork = bgMode == "ARTWORK" || bgMode == "BLUR"
    val alpha = 0.68f
    return if (isDark) {
        if (bgMode == "BLACK") {
            resolveM3TonalSurface(Color(0xFF08080A), accent, 0.06f, alpha)
        } else {
            resolveM3TonalSurface(Color(0xFF111114), accent, if (isArtwork) 0.13f else 0.10f, alpha)
        }
    } else {
        resolveM3TonalSurface(M3LightSurfaceContainerLow, accent, if (isArtwork) 0.11f else 0.08f, alpha)
    }
}

fun computeRawM3SurfaceContainer(bgMode: String, accent: Color, isDark: Boolean): Color {
    val isArtwork = bgMode == "ARTWORK" || bgMode == "BLUR"
    val alpha = 0.72f
    return if (isDark) {
        if (bgMode == "BLACK") {
            resolveM3TonalSurface(Color(0xFF0E0E11), accent, 0.09f, alpha)
        } else {
            resolveM3TonalSurface(Color(0xFF16161A), accent, if (isArtwork) 0.16f else 0.14f, alpha)
        }
    } else {
        resolveM3TonalSurface(M3LightSurfaceContainer, accent, if (isArtwork) 0.13f else 0.11f, alpha)
    }
}

fun computeRawM3SurfaceContainerHigh(bgMode: String, accent: Color, isDark: Boolean): Color {
    val isArtwork = bgMode == "ARTWORK" || bgMode == "BLUR"
    val alpha = 0.76f
    return if (isDark) {
        if (bgMode == "BLACK") {
            resolveM3TonalSurface(Color(0xFF141418), accent, 0.13f, alpha)
        } else {
            resolveM3TonalSurface(Color(0xFF1C1C21), accent, if (isArtwork) 0.20f else 0.18f, alpha)
        }
    } else {
        resolveM3TonalSurface(M3LightSurfaceContainerHigh, accent, if (isArtwork) 0.16f else 0.14f, alpha)
    }
}

@Composable
@ReadOnlyComposable
fun m3SurfaceBase(): Color {
    LocalAnimatedM3Palette.current?.let { return it.surfaceBase }
    return computeRawM3SurfaceBase(LocalBgMode.current, LocalAccentColor.current, LocalIsDarkTheme.current)
}

@Composable
@ReadOnlyComposable
fun m3SurfaceContainerLow(): Color {
    LocalAnimatedM3Palette.current?.let { return it.surfaceContainerLow }
    return computeRawM3SurfaceContainerLow(LocalBgMode.current, LocalAccentColor.current, LocalIsDarkTheme.current)
}

@Composable
@ReadOnlyComposable
fun m3SurfaceContainer(): Color {
    LocalAnimatedM3Palette.current?.let { return it.surfaceContainer }
    return computeRawM3SurfaceContainer(LocalBgMode.current, LocalAccentColor.current, LocalIsDarkTheme.current)
}

@Composable
@ReadOnlyComposable
fun m3SurfaceContainerHigh(): Color {
    LocalAnimatedM3Palette.current?.let { return it.surfaceContainerHigh }
    return computeRawM3SurfaceContainerHigh(LocalBgMode.current, LocalAccentColor.current, LocalIsDarkTheme.current)
}

@Composable
@ReadOnlyComposable
fun m3OnSurface(): Color {
    LocalAnimatedM3Palette.current?.let { return it.onSurface }
    return if (LocalIsDarkTheme.current) Color(0xFFF5F5F5) else Color(0xFF141419)
}

@Composable
@ReadOnlyComposable
fun m3OnSurfaceVariant(): Color {
    LocalAnimatedM3Palette.current?.let { return it.onSurfaceVariant }
    return if (LocalIsDarkTheme.current) Color(0xFFD4CFE0) else Color(0xFF464652)
}

@Composable
@ReadOnlyComposable
fun m3SubtleFill(alpha: Float = 0.08f): Color {
    val palette = LocalAnimatedM3Palette.current
    if (palette != null) {
        return palette.subtleFillBase.copy(alpha = alpha.coerceIn(0.03f, 0.35f))
    }
    return if (LocalIsDarkTheme.current) {
        Color.White.copy(alpha = alpha)
    } else {
        Color(0xFF14141F).copy(alpha = (alpha * 0.9f).coerceIn(0.04f, 0.25f))
    }
}

@Composable
@ReadOnlyComposable
fun m3GlassBorder(): Color {
    val accent = LocalAccentColor.current
    return if (LocalIsDarkTheme.current) {
        accent.copy(alpha = 0.15f)
    } else {
        accent.copy(alpha = 0.20f)
    }
}

@Composable
@ReadOnlyComposable
fun m3ActivePillContainer(): Color {
    val accent = LocalAccentColor.current
    return accent.copy(alpha = 0.28f)
}

fun Modifier.glassMorphic(
    backgroundColor: Color,
    borderColor: Color = Color.Unspecified,
    shape: Shape = RoundedCornerShape(16.dp),
    borderWidth: Dp = 0.dp
): Modifier = this
    .clip(shape)
    .background(backgroundColor, shape)
    .then(
        if (borderColor != Color.Unspecified && borderWidth > 0.dp) {
            Modifier.border(borderWidth, borderColor, shape)
        } else {
            Modifier
        }
    )
