package com.yuka.musicplayer.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color

@Immutable
data class AccentPalette(
    val primary: Color = Color(0xFF00FF00),
    val secondary: Color = primary,
    val tertiary: Color = secondary,
    val distinctCount: Int = 1
)

val LocalAccentColor = compositionLocalOf { Color(0xFF00FF00) }
val LocalAccentPalette = compositionLocalOf { AccentPalette() }
val LocalBgMode = compositionLocalOf { "SIGNATURE" }
val LocalIsDarkTheme = compositionLocalOf { true }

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

val LocalAnimatedM3Palette = compositionLocalOf<AnimatedM3Palette?> { null }
