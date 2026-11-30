package com.yuka.musicplayer.ui.theme

import androidx.compose.ui.graphics.Color
import com.yuka.musicplayer.util.ColorContrastHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class OtoDesignTokensTest {

    @Test
    fun nowPlayingStyle_fromKeyResolvesKnownAndFallsBackSafely() {
        assertEquals(NowPlayingStyle.EDITORIAL_BLUR, NowPlayingStyle.fromKey(null))
        assertEquals(NowPlayingStyle.EDITORIAL_BLUR, NowPlayingStyle.fromKey("UNKNOWN_STYLE"))
        assertEquals(NowPlayingStyle.EDITORIAL_BLUR, NowPlayingStyle.fromKey("EDITORIAL_BLUR"))
        assertEquals(NowPlayingStyle.MIST, NowPlayingStyle.fromKey("MIST"))
        assertEquals(NowPlayingStyle.MATERIAL_YOU, NowPlayingStyle.fromKey("MATERIAL_YOU"))
    }

    @Test
    fun otoCuratedPalettes_allSixHexCodesAreValidAndPassContrastAdjustment() {
        assertEquals(6, OtoCuratedPalettes.size)

        OtoCuratedPalettes.forEach { palette ->
            val lightColor = parseHexColor(palette.lightHex)
            val darkColor = parseHexColor(palette.darkHex)

            val safeLight = ColorContrastHelper.ensureThemeContrast(lightColor, isDarkTheme = false)
            val safeDark = ColorContrastHelper.ensureThemeContrast(darkColor, isDarkTheme = true)

            assertTrue("Light palette ${palette.name} should stay dark enough for light bg",
                ColorContrastHelper.calculateLuminance(safeLight) <= 0.25f)
            assertTrue("Dark palette ${palette.name} should stay bright enough for dark bg",
                ColorContrastHelper.calculateLuminance(safeDark) >= 0.34f)
        }
    }

    @Test
    fun otoTypographyTokens_bindPlusJakartaSansAndRobotoMonoDistinctlyFromTerminalFont() {
        assertSame(PlusJakartaSansFont, OtoDisplayFont)
        assertSame(PlusJakartaSansFont, OtoBodyFont)
        assertSame(PlusJakartaSansFont, ModernSansFont)
        assertSame(RobotoMonoFont, OtoMonoFont)
        assertNotSame(TerminalFont, OtoMonoFont)
        assertNotSame(TerminalFont, OtoDisplayFont)
        assertEquals(PlusJakartaSansFont, ModernTypography.titleLarge.fontFamily)
        assertEquals(PlusJakartaSansFont, ModernTypography.bodyLarge.fontFamily)
        assertEquals(RobotoMonoFont, ModernTypography.labelSmall.fontFamily)
        assertEquals("tnum", ModernTypography.labelSmall.fontFeatureSettings)
    }

    @Suppress("DEPRECATION")
    @Test
    fun otoTypographyTokens_disableFontPaddingAndCenterLineHeightOptically() {
        assertEquals(false, OtoDefaultTextStyle.platformStyle?.paragraphStyle?.includeFontPadding)
        assertEquals(androidx.compose.ui.unit.TextUnit.Unspecified, OtoDefaultTextStyle.lineHeight)
        assertEquals(false, ModernTypography.titleLarge.platformStyle?.paragraphStyle?.includeFontPadding)
        assertEquals(false, ModernTypography.bodyLarge.platformStyle?.paragraphStyle?.includeFontPadding)
        assertEquals(false, ModernTypography.labelSmall.platformStyle?.paragraphStyle?.includeFontPadding)
    }

    @Test
    fun otoMotionTokens_exposeConsistentFiveTierConstants() {
        assertEquals(160, OtoMotion.MicroEnterMs)
        assertEquals(120, OtoMotion.MicroExitMs)
        assertEquals(240, OtoMotion.TabSwitchMs)
        assertEquals(260, OtoMotion.DrilldownEnterMs)
        assertEquals(200, OtoMotion.DrilldownExitMs)
        assertEquals(250, OtoMotion.OverlayEnterMs)
        assertEquals(190, OtoMotion.OverlayExitMs)
        assertEquals(320, OtoMotion.PlayerSheetExpandMs)
        assertEquals(280, OtoMotion.PlayerSheetCollapseMs)
    }

    private fun parseHexColor(hex: String): Color {
        val clean = hex.removePrefix("#")
        assertEquals(6, clean.length)
        val argb = (0xFFL shl 24) or clean.toLong(16)
        return Color(argb.toInt())
    }
}
