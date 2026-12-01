package com.yuka.musicplayer.ui.theme

import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color

@Composable
fun TsrossaTheme(
    isDarkTheme: Boolean = LocalIsDarkTheme.current,
    content: @Composable () -> Unit
) {
    val rawPalette = LocalAccentPalette.current
    val localPrimary = LocalAccentColor.current
    val accentPalette = if (rawPalette.primary != localPrimary) {
        AccentPalette(primary = localPrimary, secondary = localPrimary, tertiary = localPrimary, distinctCount = 1)
    } else {
        rawPalette
    }
    val accent = accentPalette.primary
    val secondaryAccent = accentPalette.secondary
    val tertiaryAccent = accentPalette.tertiary

    val animatedPalette = remember(accent, isDarkTheme) {
        AnimatedM3Palette(
            surfaceBase = computeRawM3SurfaceBase(accent, isDarkTheme),
            surfaceContainerLow = computeRawM3SurfaceContainerLow(accent, isDarkTheme),
            surfaceContainer = computeRawM3SurfaceContainer(accent, isDarkTheme),
            surfaceContainerHigh = computeRawM3SurfaceContainerHigh(accent, isDarkTheme),
            onSurface = if (isDarkTheme) Color(0xFFF5F5F5) else Color(0xFF141419),
            onSurfaceVariant = if (isDarkTheme) Color(0xFFD4CFE0) else Color(0xFF464652),
            subtleFillBase = if (isDarkTheme) Color.White else Color(0xFF14141F)
        )
    }

    val dynamicScheme = remember(isDarkTheme, accentPalette, animatedPalette) {
        val onAccent = resolveOnAccentColor(accent)
        val onSecondary = resolveOnAccentColor(secondaryAccent)
        val onTertiary = resolveOnAccentColor(tertiaryAccent)
        if (isDarkTheme) {
            DarkColorScheme.copy(
                primary = accent,
                onPrimary = onAccent,
                primaryContainer = accent.copy(alpha = 0.22f),
                onPrimaryContainer = animatedPalette.onSurface,
                secondary = secondaryAccent,
                onSecondary = onSecondary,
                secondaryContainer = secondaryAccent.copy(alpha = 0.20f),
                onSecondaryContainer = animatedPalette.onSurface,
                tertiary = tertiaryAccent,
                onTertiary = onTertiary,
                tertiaryContainer = tertiaryAccent.copy(alpha = 0.18f),
                onTertiaryContainer = animatedPalette.onSurface,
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
                secondary = secondaryAccent,
                onSecondary = onSecondary,
                secondaryContainer = secondaryAccent.copy(alpha = 0.16f),
                onSecondaryContainer = animatedPalette.onSurface,
                tertiary = tertiaryAccent,
                onTertiary = onTertiary,
                tertiaryContainer = tertiaryAccent.copy(alpha = 0.14f),
                onTertiaryContainer = animatedPalette.onSurface,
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
