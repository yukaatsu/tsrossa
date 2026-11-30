package com.yuka.musicplayer.ui.theme

import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color

val LocalAccentColor = compositionLocalOf { Color(0xFF00FF00) }
val LocalBgMode = compositionLocalOf { "SIGNATURE" }
val LocalIsDarkTheme = compositionLocalOf { true }

@Composable
fun KewMobileTheme(
    isDarkTheme: Boolean = LocalIsDarkTheme.current,
    content: @Composable () -> Unit
) {
    val bgMode = LocalBgMode.current
    val accent = LocalAccentColor.current

    val animatedPalette = remember(bgMode, accent, isDarkTheme) {
        AnimatedM3Palette(
            surfaceBase = computeRawM3SurfaceBase(bgMode, accent, isDarkTheme),
            surfaceContainerLow = computeRawM3SurfaceContainerLow(bgMode, accent, isDarkTheme),
            surfaceContainer = computeRawM3SurfaceContainer(bgMode, accent, isDarkTheme),
            surfaceContainerHigh = computeRawM3SurfaceContainerHigh(bgMode, accent, isDarkTheme),
            onSurface = if (isDarkTheme) Color(0xFFF5F5F5) else Color(0xFF141419),
            onSurfaceVariant = if (isDarkTheme) Color(0xFFD4CFE0) else Color(0xFF464652),
            subtleFillBase = if (isDarkTheme) Color.White else Color(0xFF14141F)
        )
    }

    val dynamicScheme = remember(isDarkTheme, accent, animatedPalette) {
        val onAccent = resolveOnAccentColor(accent)
        if (isDarkTheme) {
            DarkColorScheme.copy(
                primary = accent,
                onPrimary = onAccent,
                primaryContainer = accent.copy(alpha = 0.22f),
                onPrimaryContainer = animatedPalette.onSurface,
                secondary = animatedPalette.onSurfaceVariant,
                background = animatedPalette.surfaceBase.copy(alpha = 1f),
                surface = animatedPalette.surfaceBase.copy(alpha = 1f),
                surfaceVariant = animatedPalette.surfaceContainerHigh.copy(alpha = 1f),
                onBackground = animatedPalette.onSurface,
                onSurface = animatedPalette.onSurface,
                onSurfaceVariant = animatedPalette.onSurfaceVariant
            )
        } else {
            LightColorScheme.copy(
                primary = accent,
                onPrimary = onAccent,
                primaryContainer = accent.copy(alpha = 0.16f),
                onPrimaryContainer = animatedPalette.onSurface,
                secondary = animatedPalette.onSurfaceVariant,
                background = animatedPalette.surfaceBase.copy(alpha = 1f),
                surface = animatedPalette.surfaceBase.copy(alpha = 1f),
                surfaceVariant = animatedPalette.surfaceContainerHigh.copy(alpha = 1f),
                onBackground = animatedPalette.onSurface,
                onSurface = animatedPalette.onSurface,
                onSurfaceVariant = animatedPalette.onSurfaceVariant
            )
        }
    }

    CompositionLocalProvider(
        LocalAnimatedM3Palette provides animatedPalette
    ) {
        MaterialTheme(
            colorScheme = dynamicScheme,
            shapes = OtoShapes,
            typography = ModernTypography
        ) {
            CompositionLocalProvider(LocalTextStyle provides OtoDefaultTextStyle) {
                content()
            }
        }
    }
}
