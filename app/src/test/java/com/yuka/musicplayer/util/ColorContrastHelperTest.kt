package com.yuka.musicplayer.util

import androidx.compose.ui.graphics.Color
import com.yuka.musicplayer.ui.theme.AccentThemeResolver
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ColorContrastHelperTest {

    @Test
    fun testDarkColorIsNormalizedForContrast() {
        val darkBrown = Color(0xFF2B1D0C) // Very dark brown
        val normalized = AccentThemeResolver.normalizeDynamicAccent(darkBrown)
        val luminance = ColorContrastHelper.calculateLuminance(normalized)
        assertTrue("Normalized color must have sufficient luminance for dark backgrounds, got $luminance", luminance >= 0.18f)
    }

    @Test
    fun testMonochromeColorIsInfusedWithTint() {
        val pureGrey = Color(0xFF404040)
        val normalized = AccentThemeResolver.normalizeDynamicAccent(pureGrey)
        assertTrue("Zero saturation colors should adjust from raw grey", normalized != pureGrey)
    }

    @Test
    fun testNullOrDefaultArtworkFallsBackToUserAccent() {
        val userAccent = Color(0xFFA259FF)
        val chosen = AccentThemeResolver.resolveAccent(
            accentMode = "DYNAMIC",
            trackDominantColor = null,
            userFixedColor = userAccent
        )
        assertEquals(userAccent, chosen)
    }

    @Test
    fun testWallpaperModeResolvesWallpaperColor() {
        val userAccent = Color(0xFF00FF00)
        val wallpaperAccent = Color(0xFF00E5FF)
        val chosen = AccentThemeResolver.resolveAccent(
            accentMode = "WALLPAPER",
            trackDominantColor = Color(0xFFFF0000),
            userFixedColor = userAccent,
            wallpaperColor = wallpaperAccent
        )
        assertEquals(wallpaperAccent, chosen)
    }

    @Test
    fun testMonochromeFallbackPreservesAchromaticSilver() {
        val grey = Color(0xFF505050)
        val normalized = AccentThemeResolver.normalizeDynamicAccent(grey)
        // Red, green, blue should remain identical (pure silver-white)
        assertEquals(normalized.red, normalized.green, 0.001f)
        assertEquals(normalized.green, normalized.blue, 0.001f)
        assertTrue("Monochrome accent should be luminous (> 0.8f)", normalized.red >= 0.85f)
    }

    @Test
    fun testSelectDominantSwatch_SparklerNightCoverSelectsOrangeNotNavyShadow() {
        // Night background: near-black navy #101028 with huge population
        val navyShadow = ArtworkSwatchSelector.SwatchData(0xFF101028.toInt(), 50000)
        // Glowing sparkler / orange hair: split across multiple swatches
        val orangeVivid = ArtworkSwatchSelector.SwatchData(0xFFFF7A1A.toInt(), 4500)
        val orangeMid = ArtworkSwatchSelector.SwatchData(0xFFE86010.toInt(), 3500)
        val amberGlow = ArtworkSwatchSelector.SwatchData(0xFFFFAC30.toInt(), 2800)

        val swatches = listOf(navyShadow, orangeVivid, orangeMid, amberGlow)
        val selected = ArtworkSwatchSelector.selectDominantSwatchColor(swatches)

        // Assert that the selected color is orange/amber (red > 0.7, blue < 0.4), NOT dark navy
        assertTrue("Selected color should be warm orange, not dark navy: R=${selected.red}, B=${selected.blue}",
            selected.red > 0.7f && selected.blue < 0.4f)
    }

    @Test
    fun testSelectDominantSwatch_KitsuneCoverSelectsCrimsonPinkNotMonochrome() {
        // Mostly dark background and white character robe
        val darkBg = ArtworkSwatchSelector.SwatchData(0xFF18181A.toInt(), 30000)
        val whiteRobe = ArtworkSwatchSelector.SwatchData(0xFFE2E4E8.toInt(), 25000)
        // Crimson-pink ear tips and rose petals split across swatches (~3.5% total)
        val crimson1 = ArtworkSwatchSelector.SwatchData(0xFFDC244E.toInt(), 800)
        val crimson2 = ArtworkSwatchSelector.SwatchData(0xFFC01840.toInt(), 700)
        val rosePink = ArtworkSwatchSelector.SwatchData(0xFFE8486A.toInt(), 600)

        val swatches = listOf(darkBg, whiteRobe, crimson1, crimson2, rosePink)
        val selected = ArtworkSwatchSelector.selectDominantSwatchColor(swatches)

        // Must not be fallback monochrome silver (#D8DCE4)
        assertTrue("Should not be monochrome silver", selected != Color(0xFFD8DCE4))
        // Must be crimson / rose (red > 0.65f, green < 0.4f)
        assertTrue("Selected color should be crimson/pink: R=${selected.red}, G=${selected.green}",
            selected.red > 0.65f && selected.green < 0.4f)
    }

    @Test
    fun testSelectDominantSwatch_FeastPeradabanSelectsGoldenYellow() {
        val darkFoliage1 = ArtworkSwatchSelector.SwatchData(0xFF142416.toInt(), 35000)
        val darkFoliage2 = ArtworkSwatchSelector.SwatchData(0xFF1A301E.toInt(), 20000)
        val goldenTitle = ArtworkSwatchSelector.SwatchData(0xFFECC230.toInt(), 2500)
        val goldenCloth = ArtworkSwatchSelector.SwatchData(0xFFD6A620.toInt(), 2000)

        val swatches = listOf(darkFoliage1, darkFoliage2, goldenTitle, goldenCloth)
        val selected = ArtworkSwatchSelector.selectDominantSwatchColor(swatches)

        // Golden yellow has high red and green, low blue
        assertTrue("Selected color should be golden yellow: R=${selected.red}, G=${selected.green}, B=${selected.blue}",
            selected.red > 0.75f && selected.green > 0.55f && selected.blue < 0.35f)
    }

    @Test
    fun testSelectDominantSwatch_TrueMonochromeReturnsSilver() {
        val black = ArtworkSwatchSelector.SwatchData(0xFF0F0F0F.toInt(), 40000)
        val midGrey = ArtworkSwatchSelector.SwatchData(0xFF505050.toInt(), 30000)
        val lightGrey = ArtworkSwatchSelector.SwatchData(0xFFB0B0B0.toInt(), 20000)
        val white = ArtworkSwatchSelector.SwatchData(0xFFF5F5F5.toInt(), 10000)

        val swatches = listOf(black, midGrey, lightGrey, white)
        val selected = ArtworkSwatchSelector.selectDominantSwatchColor(swatches)

        assertEquals("True monochrome must return platinum silver", Color(0xFFD8DCE4), selected)
    }

    @Test
    fun ensureThemeContrast_darkensBrightWhiteAndNeonInLightMode() {
        val whiteOnLight = AccentThemeResolver.ensureThemeContrast(Color.White, isDarkTheme = false)
        val greenOnLight = AccentThemeResolver.ensureThemeContrast(Color(0xFF00FF00), isDarkTheme = false)
        assertTrue(ColorContrastHelper.calculateLuminance(whiteOnLight) < 0.35f)
        assertTrue(ColorContrastHelper.calculateLuminance(greenOnLight) < 0.35f)
    }

    @Test
    fun getOnAccentColor_returnsDarkObsidianOnBrightAccentsAndWhiteOnDarkAccents() {
        val obsidian = Color(0xFF0E0D13)
        // Bright accents (White, Monochrome Silver, Terminal Green, Subtle Mint, Cyan, Amber) -> dark text/icons
        assertEquals(obsidian, ColorContrastHelper.getOnAccentColor(Color.White))
        assertEquals(obsidian, ColorContrastHelper.getOnAccentColor(Color(0xFFF0F0F0)))
        assertEquals(obsidian, ColorContrastHelper.getOnAccentColor(Color(0xFF00FF00)))
        assertEquals(obsidian, ColorContrastHelper.getOnAccentColor(Color(0xFF64FFDA)))
        assertEquals(obsidian, ColorContrastHelper.getOnAccentColor(Color(0xFF00E5FF)))
        assertEquals(obsidian, ColorContrastHelper.getOnAccentColor(Color(0xFFFFB300)))

        // Dark accents -> crisp white text/icons
        assertEquals(Color.White, ColorContrastHelper.getOnAccentColor(Color(0xFF008542)))
        assertEquals(Color.White, ColorContrastHelper.getOnAccentColor(Color(0xFF4A148C)))
        assertEquals(Color.White, ColorContrastHelper.getOnAccentColor(Color(0xFF1B5E20)))
    }

    @Test
    fun ensureThemeContrast_andNormalizeDynamicAccent_enforceWcagLuminanceFloorAndCeiling() {
        val trickyArtworkColors = listOf(
            Color(0xFF0A1880), // Deep Blue
            Color(0xFF1A0066), // Indigo
            Color(0xFF3B0066), // Deep Purple
            Color(0xFF660011), // Dark Crimson Red
            Color(0xFFFFFFFF), // Bright White
            Color(0xFFFFEE00)  // Bright Yellow
        )

        trickyArtworkColors.forEach { raw ->
            val normalized = AccentThemeResolver.normalizeDynamicAccent(raw)
            val normalizedLum = ColorContrastHelper.calculateLuminance(normalized)
            assertTrue(
                "normalizeDynamicAccent($raw) must have luminance >= 0.34f, got $normalizedLum",
                normalizedLum >= 0.34f
            )

            val darkAccent = AccentThemeResolver.ensureThemeContrast(raw, isDarkTheme = true)
            val darkLum = ColorContrastHelper.calculateLuminance(darkAccent)
            assertTrue(
                "ensureThemeContrast($raw, isDark=true) must have luminance >= 0.34f, got $darkLum",
                darkLum >= 0.34f
            )

            val lightAccent = AccentThemeResolver.ensureThemeContrast(raw, isDarkTheme = false)
            val lightLum = ColorContrastHelper.calculateLuminance(lightAccent)
            assertTrue(
                "ensureThemeContrast($raw, isDark=false) must have luminance <= 0.24f, got $lightLum",
                lightLum <= 0.24f
            )
        }
    }

    @Test
    fun selectAccentTriad_extractsUpToThreeDistinctColorsWithoutForcingMono() {
        val monoSwatches = listOf(
            ArtworkSwatchSelector.SwatchData(0xFF101010.toInt(), 50000),
            ArtworkSwatchSelector.SwatchData(0xFF909090.toInt(), 30000)
        )
        val monoTriad = ArtworkSwatchSelector.selectAccentTriad(monoSwatches)
        assertEquals(1, monoTriad.distinctCount)
        assertEquals(monoTriad.primary, monoTriad.secondary)
        assertEquals(monoTriad.primary, monoTriad.tertiary)

        val richSwatches = listOf(
            ArtworkSwatchSelector.SwatchData(0xFFE5534B.toInt(), 12000), // Coral Red
            ArtworkSwatchSelector.SwatchData(0xFF3E8EDE.toInt(), 8000),  // Sky Blue
            ArtworkSwatchSelector.SwatchData(0xFFE0B43C.toInt(), 4500)   // Soft Gold
        )
        val richTriad = ArtworkSwatchSelector.selectAccentTriad(richSwatches)
        assertEquals(3, richTriad.distinctCount)

        val resolved = AccentThemeResolver.resolveAccentTriad(
            accentMode = "DYNAMIC",
            trackPrimary = richTriad.primary,
            trackSecondary = richTriad.secondary,
            trackTertiary = richTriad.tertiary,
            trackDistinctCount = richTriad.distinctCount,
            userFixedColor = Color(0xFF00FF00),
            isDarkTheme = true
        )
        assertEquals(3, resolved.distinctCount)
        assertTrue(ColorContrastHelper.calculateLuminance(resolved.primary) >= 0.34f)
        assertTrue(ColorContrastHelper.calculateLuminance(resolved.secondary) >= 0.34f)
        assertTrue(ColorContrastHelper.calculateLuminance(resolved.tertiary) >= 0.34f)
    }
}
