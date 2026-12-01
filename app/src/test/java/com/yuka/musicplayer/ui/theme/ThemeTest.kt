package com.yuka.musicplayer.ui.theme

import androidx.compose.ui.graphics.Color
import com.yuka.musicplayer.ui.app.normalizeBgMode
import com.yuka.musicplayer.ui.views.resolveAdaptiveTintColor
import com.yuka.musicplayer.util.ColorContrastHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeTest {

    @Test
    fun testResolveM3TonalSurfaceHasGlassmorphicAlphaByDefault() {
        val base = Color(0xFF101014)
        val accent = Color(0xFF00FF00)
        val resolved = resolveM3TonalSurface(base, accent)

        assertEquals("Surface alpha should be 0.85f by default for glassmorphism", 0.85f, resolved.alpha, 0.01f)
        assertTrue("Surface red should blend between base and accent", resolved.red > 0f || resolved.green > 0f)
    }

    @Test
    fun testUnifiedTonalM3SurfacesRetainExpectedAlphasAcrossLightAndDark() {
        val accent = Color(0xFF8FB8E8)

        val darkBase = computeRawM3SurfaceBase(accent, isDark = true)
        val darkLow = computeRawM3SurfaceContainerLow(accent, isDark = true)
        val darkMid = computeRawM3SurfaceContainer(accent, isDark = true)
        val darkHigh = computeRawM3SurfaceContainerHigh(accent, isDark = true)

        assertEquals(0.65f, darkBase.alpha, 0.01f)
        assertEquals(0.68f, darkLow.alpha, 0.01f)
        assertEquals(0.72f, darkMid.alpha, 0.01f)
        assertEquals(0.76f, darkHigh.alpha, 0.01f)

        val lightBase = computeRawM3SurfaceBase(accent, isDark = false)
        assertEquals(0.65f, lightBase.alpha, 0.01f)
        assertTrue("Light base should remain much brighter than dark base", lightBase.red > darkBase.red)
    }

    @Test
    fun normalizeBgMode_migratesLegacyOledAndBlurCleanly() {
        assertEquals("SIGNATURE", normalizeBgMode("BLACK"))
        assertEquals("SIGNATURE", normalizeBgMode("SIGNATURE"))
        assertEquals("SIGNATURE", normalizeBgMode(null))
        assertEquals("ARTWORK", normalizeBgMode("BLUR"))
        assertEquals("ARTWORK", normalizeBgMode("ARTWORK"))
    }

    @Test
    fun resolveAdaptiveTintColor_increasesLightnessInLightModeAndDecreasesInDarkMode() {
        val seed = Color(0xFF7B9FE0)
        val lightTint = resolveAdaptiveTintColor(seed, isDark = false)
        val darkTint = resolveAdaptiveTintColor(seed, isDark = true)

        assertTrue(
            "Light mode tint should be brighter than dark mode tint",
            ColorContrastHelper.calculateLuminance(lightTint) > ColorContrastHelper.calculateLuminance(darkTint)
        )
    }
}
