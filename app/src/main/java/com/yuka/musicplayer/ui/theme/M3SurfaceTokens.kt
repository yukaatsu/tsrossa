package com.yuka.musicplayer.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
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

/**
 * Contrast-aware foreground resolver for buttons/badges filled with [accent].
 * Ensures WCAG contrast on both dark curated seeds (#415F91) and pastel seeds (#AAC7FF).
 */
fun resolveOnAccentColor(accent: Color): Color =
    if (ColorContrastHelper.calculateLuminance(accent) > 0.42f) Color(0xFF0E0D13) else Color.White

fun computeRawM3SurfaceBase(accent: Color, isDark: Boolean): Color {
    val alpha = 0.65f
    return if (isDark) {
        resolveM3TonalSurface(Color(0xFF0A0A0C), accent, 0.09f, alpha)
    } else {
        resolveM3TonalSurface(M3LightSurface, accent, 0.08f, alpha)
    }
}

fun computeRawM3SurfaceContainerLow(accent: Color, isDark: Boolean): Color {
    val alpha = 0.68f
    return if (isDark) {
        resolveM3TonalSurface(Color(0xFF111114), accent, 0.12f, alpha)
    } else {
        resolveM3TonalSurface(M3LightSurfaceContainerLow, accent, 0.10f, alpha)
    }
}

fun computeRawM3SurfaceContainer(accent: Color, isDark: Boolean): Color {
    val alpha = 0.72f
    return if (isDark) {
        resolveM3TonalSurface(Color(0xFF16161A), accent, 0.15f, alpha)
    } else {
        resolveM3TonalSurface(M3LightSurfaceContainer, accent, 0.12f, alpha)
    }
}

fun computeRawM3SurfaceContainerHigh(accent: Color, isDark: Boolean): Color {
    val alpha = 0.76f
    return if (isDark) {
        resolveM3TonalSurface(Color(0xFF1C1C21), accent, 0.19f, alpha)
    } else {
        resolveM3TonalSurface(M3LightSurfaceContainerHigh, accent, 0.15f, alpha)
    }
}

@Composable
@ReadOnlyComposable
fun m3SecondaryAccent(): Color = LocalAccentPalette.current.secondary

@Composable
@ReadOnlyComposable
fun m3TertiaryAccent(): Color = LocalAccentPalette.current.tertiary

@Composable
@ReadOnlyComposable
fun m3SurfaceBase(): Color {
    LocalAnimatedM3Palette.current?.let { return it.surfaceBase }
    return computeRawM3SurfaceBase(LocalAccentColor.current, LocalIsDarkTheme.current)
}

@Composable
@ReadOnlyComposable
fun m3SurfaceContainerLow(): Color {
    LocalAnimatedM3Palette.current?.let { return it.surfaceContainerLow }
    return computeRawM3SurfaceContainerLow(LocalAccentColor.current, LocalIsDarkTheme.current)
}

@Composable
@ReadOnlyComposable
fun m3SurfaceContainer(): Color {
    LocalAnimatedM3Palette.current?.let { return it.surfaceContainer }
    return computeRawM3SurfaceContainer(LocalAccentColor.current, LocalIsDarkTheme.current)
}

@Composable
@ReadOnlyComposable
fun m3SurfaceContainerHigh(): Color {
    LocalAnimatedM3Palette.current?.let { return it.surfaceContainerHigh }
    return computeRawM3SurfaceContainerHigh(LocalAccentColor.current, LocalIsDarkTheme.current)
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
    val borderTint = LocalAccentPalette.current.tertiary
    return if (LocalIsDarkTheme.current) {
        borderTint.copy(alpha = 0.16f)
    } else {
        borderTint.copy(alpha = 0.20f)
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
