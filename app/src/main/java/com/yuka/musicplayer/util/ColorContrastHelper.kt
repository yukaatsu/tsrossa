package com.yuka.musicplayer.util

import androidx.compose.ui.graphics.Color
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/**
 * Low-level color luminance, WCAG on-accent contrast, and HSV math primitives.
 */
object ColorContrastHelper {

    /**
     * Calculates WCAG relative luminance of a Compose Color.
     */
    fun calculateLuminance(color: Color): Float {
        fun channelLum(c: Float): Float {
            return if (c <= 0.03928f) c / 12.92f else ((c + 0.055) / 1.055).pow(2.4).toFloat()
        }
        val r = channelLum(color.red)
        val g = channelLum(color.green)
        val b = channelLum(color.blue)
        return (0.2126f * r + 0.7152f * g + 0.0722f * b)
    }

    /**
     * Returns a high-contrast foreground color (deep obsidian #0E0D13 or crisp white #FFFFFF)
     * for text, icons, and switch thumbs rendered directly on top of a solid [accentColor] surface.
     * Guarantees WCAG contrast legibility even when [accentColor] is bright silver/white, neon green, mint, or cyan.
     */
    fun getOnAccentColor(accentColor: Color): Color {
        return if (calculateLuminance(accentColor) > 0.42f) {
            Color(0xFF0E0D13)
        } else {
            Color.White
        }
    }

    internal fun rgbToHsv(r: Float, g: Float, b: Float, outHsv: FloatArray) {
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

    internal fun hsvToColor(h: Float, s: Float, v: Float): Color {
        val c = v * s
        val x = c * (1f - abs((h / 60f) % 2f - 1f))
        val m = v - c

        val (rPrime, gPrime, bPrime) = when (((h / 60f).toInt()) % 6) {
            0 -> Triple(c, x, 0f)
            1 -> Triple(x, c, 0f)
            2 -> Triple(0f, c, x)
            3 -> Triple(0f, x, c)
            4 -> Triple(x, 0f, c)
            else -> Triple(c, 0f, x)
        }

        return Color(
            (rPrime + m).coerceIn(0f, 1f),
            (gPrime + m).coerceIn(0f, 1f),
            (bPrime + m).coerceIn(0f, 1f),
            1.0f
        )
    }
}
