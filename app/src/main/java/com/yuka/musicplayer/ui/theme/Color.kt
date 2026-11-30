package com.yuka.musicplayer.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

val TrueBlack = Color(0xFF000000)
val TerminalGreen = Color(0xFF00FF00)
val TerminalWhite = Color(0xFFF5F5F5)
val TerminalGray = Color(0xFF8E8E93)

// Base M3 Dark Surface Scale
val M3Surface = Color(0xFF0E0D13)
val M3SurfaceContainerLowest = Color(0xFF09080C)
val M3SurfaceContainerHigh = Color(0xFF24212D)

// Base M3 Light Surface Scale
val M3LightSurface = Color(0xFFF8F8FC)
val M3LightSurfaceContainerLowest = Color(0xFFFFFFFF)
val M3LightSurfaceContainerLow = Color(0xFFF1F1F6)
val M3LightSurfaceContainer = Color(0xFFE9E9F0)
val M3LightSurfaceContainerHigh = Color(0xFFE1E1E9)

// Audiophile Signal Status Accents
val AudiophileAmber = Color(0xFFFFB300)
val AudiophileCyan = Color(0xFF00E5FF)

internal val DarkColorScheme = darkColorScheme(
    primary = TerminalGreen,
    secondary = TerminalWhite,
    tertiary = TerminalGray,
    background = TrueBlack,
    surface = M3Surface,
    surfaceVariant = M3SurfaceContainerHigh,
    onPrimary = TrueBlack,
    onSecondary = TrueBlack,
    onTertiary = TrueBlack,
    onBackground = TerminalWhite,
    onSurface = TerminalWhite,
    onSurfaceVariant = Color(0xFFD4CFE0)
)

internal val LightColorScheme = lightColorScheme(
    primary = Color(0xFF008542),
    secondary = Color(0xFF141419),
    tertiary = Color(0xFF464652),
    background = Color(0xFFF7F7FA),
    surface = Color(0xFFFFFFFF),
    surfaceVariant = Color(0xFFE8E8EE),
    onPrimary = Color.White,
    onSecondary = Color.White,
    onTertiary = Color.White,
    onBackground = Color(0xFF141419),
    onSurface = Color(0xFF141419),
    onSurfaceVariant = Color(0xFF464652)
)
