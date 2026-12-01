package com.yuka.musicplayer.util

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/**
 * Selects dominant chromatic focal color(s) from an album artwork's palette swatches.
 */
object ArtworkSwatchSelector {

    data class SwatchData(val rgb: Int, val population: Int)

    @Immutable
    data class SwatchTriad(
        val primary: Color,
        val secondary: Color = primary,
        val tertiary: Color = secondary,
        val distinctCount: Int = 1
    )

    private fun hueDistanceDeg(h1: Float, h2: Float): Float {
        val diff = abs(h1 - h2) % 360f
        return min(diff, 360f - diff)
    }

    /**
     * Hue-Family Chromatic Clustering & Accurate Dominant Swatch Selection (v4)
     * - Prevents dark shadows (e.g. #101028) and pale glare (#D0C8E0) from overriding true focal colors.
     * - True Monochrome detection: requires < 1.2% chromatic area and avgChroma < 0.065.
     * - 12-Bin Hue Family clustering (30 deg bins) to reward colors belonging to dominant color families.
     */
    fun selectDominantSwatchColor(swatches: List<SwatchData>): Color =
        selectAccentTriad(swatches).primary

    /**
     * Extracts up to 3 distinct chromatic focal colors (70:20:10 triad) from [swatches].
     * Naturally returns 1 or 2 distinct colors when the artwork has fewer chromatic families
     * instead of fabricating synthetic contrasting hues.
     */
    fun selectAccentTriad(swatches: List<SwatchData>): SwatchTriad {
        if (swatches.isEmpty()) return SwatchTriad(Color(0xFFD8DCE4))
        if (swatches.size == 1) return SwatchTriad(Color(swatches[0].rgb))

        val totalPop = swatches.sumOf { it.population.toLong() }.coerceAtLeast(1L)
        val hsv = FloatArray(3)

        class ProcessedSwatch(
            val rgb: Int,
            val population: Int,
            val h: Float,
            val s: Float,
            val v: Float,
            val chroma: Float
        )

        var weightedChromaSum = 0.0
        var chromaticPopulation = 0L
        val processed = ArrayList<ProcessedSwatch>(swatches.size)

        for (swatch in swatches) {
            val r = (swatch.rgb shr 16 and 0xFF) / 255f
            val g = (swatch.rgb shr 8 and 0xFF) / 255f
            val b = (swatch.rgb and 0xFF) / 255f
            val maxVal = max(r, max(g, b))
            val minVal = min(r, min(g, b))
            val chroma = maxVal - minVal

            ColorContrastHelper.rgbToHsv(r, g, b, hsv)
            val h = hsv[0]
            val s = hsv[1]
            val v = hsv[2]

            val isVisiblyChromatic = (chroma >= 0.14f && v >= 0.18f && s >= 0.18f)
            if (isVisiblyChromatic) {
                chromaticPopulation += swatch.population
            }
            weightedChromaSum += chroma.toDouble() * swatch.population
            processed.add(ProcessedSwatch(swatch.rgb, swatch.population, h, s, v, chroma))
        }

        val weightedAvgChroma = (weightedChromaSum / totalPop).toFloat()
        val chromaticRatio = chromaticPopulation.toDouble() / totalPop

        // True Monochrome Gate:
        // Only classify as monochrome if visibly chromatic pixels are under 1.2% AND weighted average chroma < 0.065
        if (chromaticRatio < 0.012 && weightedAvgChroma < 0.065f) {
            return SwatchTriad(Color(0xFFD8DCE4))
        }

        // Stage A: Filter out pitch-black shadows (v < 0.18f) and near-white glare (v > 0.94f && s < 0.18f)
        var candidates = processed.filter {
            it.chroma >= 0.14f && it.v >= 0.18f && it.s >= 0.18f && !(it.v > 0.94f && it.s < 0.18f)
        }
        val hasStrongChromaticPool = candidates.isNotEmpty()
        if (candidates.isEmpty()) {
            candidates = processed.filter { it.v in 0.18f..0.96f && it.s >= 0.08f }
        }
        if (candidates.isEmpty()) {
            candidates = processed
        }

        // Stage B: 12-Bin Hue Family Dominance (30 deg each)
        val binScores = DoubleArray(12)
        for (c in candidates) {
            val bin = ((c.h / 30f).toInt()) % 12
            binScores[bin] += c.population.toDouble() * c.chroma.toDouble().pow(1.2)
        }

        // Circular smoothing across adjacent bins (25% left, 50% center, 25% right)
        val smoothBinScores = DoubleArray(12)
        for (b in 0 until 12) {
            val left = binScores[(b + 11) % 12]
            val center = binScores[b]
            val right = binScores[(b + 1) % 12]
            smoothBinScores[b] = left * 0.25 + center * 0.50 + right * 0.25
        }
        val maxBinScore = smoothBinScores.maxOrNull()?.coerceAtLeast(1.0) ?: 1.0

        val maxCandidatePop = candidates.maxOf { it.population }.toDouble().coerceAtLeast(1.0)
        fun scoreCandidate(c: ProcessedSwatch): Double {
            val popRatio = c.population.toDouble() / maxCandidatePop
            val bin = ((c.h / 30f).toInt()) % 12
            val familyRatio = (smoothBinScores[bin] / maxBinScore).coerceIn(0.1, 1.0)
            val brightnessWeight = when {
                c.v < 0.25f -> (c.v / 0.25f).toDouble().pow(2.0)
                c.v in 0.35f..0.92f -> 1.0
                c.v > 0.92f -> (1.0 - (c.v - 0.92f) * 4.0).toDouble().coerceIn(0.2, 1.0)
                else -> 0.7 + ((c.v - 0.25f) / 0.10f) * 0.3
            }
            return popRatio.pow(0.30) *
                familyRatio.pow(0.45) *
                c.chroma.toDouble().pow(1.35) *
                brightnessWeight
        }

        var bestScore = -1.0
        var bestCandidate = candidates[0]
        for (c in candidates) {
            val score = scoreCandidate(c)
            if (score > bestScore) {
                bestScore = score
                bestCandidate = c
            }
        }
        val primaryColor = Color(bestCandidate.rgb)
        if (!hasStrongChromaticPool) {
            return SwatchTriad(primaryColor)
        }

        val minSecondaryPop = (maxCandidatePop * 0.05).coerceAtLeast(totalPop * 0.015)
        val secondaryCandidate = candidates
            .asSequence()
            .filter { c ->
                hueDistanceDeg(c.h, bestCandidate.h) >= 28f &&
                    c.population.toDouble() >= minSecondaryPop
            }
            .maxByOrNull { c ->
                val hueSepBonus = (hueDistanceDeg(c.h, bestCandidate.h) / 180f).coerceIn(0.4f, 1.0f)
                scoreCandidate(c) * hueSepBonus
            }

        if (secondaryCandidate == null) {
            return SwatchTriad(primary = primaryColor, secondary = primaryColor, tertiary = primaryColor, distinctCount = 1)
        }
        val secondaryColor = Color(secondaryCandidate.rgb)

        val minTertiaryPop = (maxCandidatePop * 0.04).coerceAtLeast(totalPop * 0.012)
        val tertiaryCandidate = candidates
            .asSequence()
            .filter { c ->
                hueDistanceDeg(c.h, bestCandidate.h) >= 28f &&
                    hueDistanceDeg(c.h, secondaryCandidate.h) >= 28f &&
                    c.population.toDouble() >= minTertiaryPop
            }
            .maxByOrNull { c ->
                val minSep = min(
                    hueDistanceDeg(c.h, bestCandidate.h),
                    hueDistanceDeg(c.h, secondaryCandidate.h)
                )
                val hueSepBonus = (minSep / 180f).coerceIn(0.4f, 1.0f)
                scoreCandidate(c) * hueSepBonus
            }

        return if (tertiaryCandidate == null) {
            SwatchTriad(
                primary = primaryColor,
                secondary = secondaryColor,
                tertiary = secondaryColor,
                distinctCount = 2
            )
        } else {
            SwatchTriad(
                primary = primaryColor,
                secondary = secondaryColor,
                tertiary = Color(tertiaryCandidate.rgb),
                distinctCount = 3
            )
        }
    }
}
