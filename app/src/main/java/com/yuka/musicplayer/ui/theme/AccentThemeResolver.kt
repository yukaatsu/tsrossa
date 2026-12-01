package com.yuka.musicplayer.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import com.yuka.musicplayer.util.ColorContrastHelper
import kotlin.math.max
import kotlin.math.min

/**
 * Resolves and normalizes theme accent colors into balanced pastel Material 3 triads (70:20:10)
 * against Dark/Light surfaces using WCAG luminance rules.
 */
object AccentThemeResolver {

    @Immutable
    data class AccentTriad(
        val primary: Color,
        val secondary: Color = primary,
        val tertiary: Color = secondary,
        val distinctCount: Int = 1
    )

    private val SENTINEL_GREEN = Color(0xFF00FF00)

    /**
     * Normalizes an extracted album art color into a balanced Pastel Tonal M3 accent:
     * - Preserves exact Hue while softening saturation into a calm pastel band (neither neon nor washed out).
     * - Clamps minimum luminance (L >= 0.34f) so text and button borders stay crisp on dark surfaces.
     * - If saturation is near-zero (monochrome art), preserves silver-platinum tint.
     */
    fun normalizeDynamicAccent(color: Color): Color {
        val r = color.red
        val g = color.green
        val b = color.blue

        val maxVal = max(r, max(g, b))
        val minVal = min(r, min(g, b))
        val delta = maxVal - minVal

        // Case 1: Achromatic / Monochrome album art -> preserve silver platinum
        if (delta < 0.08f) {
            val silver = (0.86f + maxVal * 0.12f).coerceIn(0.86f, 0.98f)
            return Color(silver, silver, silver, 1.0f)
        }

        // Case 2: Chromatic album art -> preserve exact Hue in HSV space with pastel tonal balance
        val hsv = FloatArray(3)
        ColorContrastHelper.rgbToHsv(r, g, b, hsv)

        val origSat = hsv[1]
        hsv[1] = if (origSat >= 0.20f) {
            hsv[1].coerceIn(0.30f, 0.56f)
        } else {
            hsv[1].coerceIn(0.22f, 0.40f)
        }

        hsv[2] = hsv[2].coerceIn(0.80f, 0.94f)

        var candidate = ColorContrastHelper.hsvToColor(hsv[0], hsv[1], hsv[2])
        // Enforce WCAG relative luminance floor (L >= 0.34f) for dark themes
        var guard = 0
        while (ColorContrastHelper.calculateLuminance(candidate) < 0.34f && guard < 24) {
            if (hsv[2] < 0.98f) {
                hsv[2] = (hsv[2] + 0.04f).coerceAtMost(0.98f)
            } else if (hsv[1] > 0.20f) {
                hsv[1] = (hsv[1] - 0.04f).coerceAtLeast(0.20f)
            } else {
                break
            }
            candidate = ColorContrastHelper.hsvToColor(hsv[0], hsv[1], hsv[2])
            guard++
        }

        return candidate
    }

    /**
     * Resolves primary accent color considering user mode (WALLPAPER, DYNAMIC, FIXED),
     * missing art, wallpaper Material You color, and fallback palette.
     */
    fun resolveAccent(
        accentMode: String,
        trackDominantColor: Color?,
        userFixedColor: Color,
        wallpaperColor: Color? = null
    ): Color {
        return when (accentMode) {
            "WALLPAPER" -> wallpaperColor ?: userFixedColor
            "FIXED" -> userFixedColor
            "DYNAMIC" -> {
                if (trackDominantColor == null || trackDominantColor == SENTINEL_GREEN) {
                    wallpaperColor ?: userFixedColor
                } else {
                    normalizeDynamicAccent(trackDominantColor)
                }
            }
            else -> {
                if (trackDominantColor != null && trackDominantColor != SENTINEL_GREEN) {
                    normalizeDynamicAccent(trackDominantColor)
                } else {
                    wallpaperColor ?: userFixedColor
                }
            }
        }
    }

    /**
     * Resolves a full 70:20:10 pastel Material 3 accent triad.
     * Preserves natural 1-color or 2-color artwork palettes without forcing synthetic accents.
     */
    fun resolveAccentTriad(
        accentMode: String,
        trackPrimary: Color?,
        trackSecondary: Color?,
        trackTertiary: Color?,
        trackDistinctCount: Int,
        userFixedColor: Color,
        wallpaperPrimary: Color? = null,
        wallpaperSecondary: Color? = null,
        wallpaperTertiary: Color? = null,
        isDarkTheme: Boolean = true
    ): AccentTriad {
        return when (accentMode) {
            "WALLPAPER" -> {
                if (wallpaperPrimary == null) {
                    val p = ensureThemeContrast(userFixedColor, isDarkTheme)
                    AccentTriad(primary = p, secondary = p, tertiary = p, distinctCount = 1)
                } else {
                    val p = ensureThemeContrast(wallpaperPrimary, isDarkTheme)
                    val sRaw = wallpaperSecondary?.takeIf { it != wallpaperPrimary }
                    val tRaw = wallpaperTertiary?.takeIf { it != wallpaperPrimary && it != wallpaperSecondary }
                    val s = sRaw?.let { ensureThemeContrast(it, isDarkTheme) } ?: p
                    val t = tRaw?.let { ensureThemeContrast(it, isDarkTheme) } ?: s
                    val count = when {
                        tRaw != null && sRaw != null -> 3
                        sRaw != null -> 2
                        else -> 1
                    }
                    AccentTriad(primary = p, secondary = s, tertiary = t, distinctCount = count)
                }
            }
            "FIXED" -> {
                val p = ensureThemeContrast(userFixedColor, isDarkTheme)
                AccentTriad(primary = p, secondary = p, tertiary = p, distinctCount = 1)
            }
            else -> {
                if (trackPrimary == null || trackPrimary == SENTINEL_GREEN) {
                    val fallback = wallpaperPrimary ?: userFixedColor
                    val p = ensureThemeContrast(fallback, isDarkTheme)
                    AccentTriad(primary = p, secondary = p, tertiary = p, distinctCount = 1)
                } else {
                    val p = ensureThemeContrast(normalizeDynamicAccent(trackPrimary), isDarkTheme)
                    val validSecondary = trackDistinctCount >= 2 &&
                        trackSecondary != null &&
                        trackSecondary != SENTINEL_GREEN
                    val s = if (validSecondary) {
                        ensureThemeContrast(normalizeDynamicAccent(trackSecondary!!), isDarkTheme)
                    } else {
                        p
                    }
                    val validTertiary = validSecondary &&
                        trackDistinctCount >= 3 &&
                        trackTertiary != null &&
                        trackTertiary != SENTINEL_GREEN
                    val t = if (validTertiary) {
                        ensureThemeContrast(normalizeDynamicAccent(trackTertiary!!), isDarkTheme)
                    } else {
                        s
                    }
                    val effectiveCount = when {
                        validTertiary -> 3
                        validSecondary -> 2
                        else -> 1
                    }
                    AccentTriad(primary = p, secondary = s, tertiary = t, distinctCount = effectiveCount)
                }
            }
        }
    }

    /**
     * Ensures an accent color has appropriate contrast for the active theme (Dark vs Light).
     * In Light mode, hues are softened into pastel-tonal ink while staying legible (L <= 0.24f).
     */
    fun ensureThemeContrast(color: Color, isDarkTheme: Boolean): Color {
        if (isDarkTheme) {
            if (ColorContrastHelper.calculateLuminance(color) < 0.34f) {
                return normalizeDynamicAccent(color)
            }
            return color
        } else {
            val r = color.red
            val g = color.green
            val b = color.blue
            val maxVal = max(r, max(g, b))
            val minVal = min(r, min(g, b))
            val delta = maxVal - minVal

            if (delta < 0.08f) {
                val darkVal = (0.14f + (1f - maxVal) * 0.10f).coerceIn(0.12f, 0.26f)
                return Color(darkVal, darkVal, darkVal, 1.0f)
            }

            val hsv = FloatArray(3)
            ColorContrastHelper.rgbToHsv(r, g, b, hsv)
            hsv[1] = hsv[1].coerceIn(0.36f, 0.62f)
            hsv[2] = hsv[2].coerceIn(0.34f, 0.54f)

            var candidate = ColorContrastHelper.hsvToColor(hsv[0], hsv[1], hsv[2])
            while (ColorContrastHelper.calculateLuminance(candidate) > 0.24f && hsv[2] > 0.16f) {
                hsv[2] -= 0.04f
                candidate = ColorContrastHelper.hsvToColor(hsv[0], hsv[1], hsv[2])
            }
            return candidate
        }
    }
}
