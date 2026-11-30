package com.yuka.musicplayer.ui.views.player

import com.yuka.musicplayer.ui.theme.NowPlayingStyle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NowPlayingLayoutMetricsTest {

    @Test
    fun computeHeroArtSpec_usesFullAvailableWidthWithoutClipOnStandardAndTallPhones() {
        val editorial = NowPlayingLayoutMetrics.computeHeroArtSpec(412f, 915f, NowPlayingStyle.EDITORIAL_BLUR)
        val mist = NowPlayingLayoutMetrics.computeHeroArtSpec(412f, 915f, NowPlayingStyle.MIST)
        val m3 = NowPlayingLayoutMetrics.computeHeroArtSpec(412f, 915f, NowPlayingStyle.MATERIAL_YOU)

        assertTrue("Editorial hero art on 412x915dp should fill >= 320dp, got ${editorial.sizeDp}", editorial.sizeDp >= 320f)
        assertTrue("Mist hero art on 412x915dp should fill >= 310dp, got ${mist.sizeDp}", mist.sizeDp >= 310f)
        assertTrue("M3E hero art on 412x915dp should fill >= 300dp, got ${m3.sizeDp}", m3.sizeDp >= 300f)

        assertEquals(18f, editorial.cornerRadiusDp, 0.01f)
        assertEquals(26f, mist.cornerRadiusDp, 0.01f)
        assertEquals(28f, m3.cornerRadiusDp, 0.01f)
    }

    @Test
    fun computeHeroArtSpec_scalesDownGracefullyOnCompactScreens() {
        NowPlayingStyle.values().forEach { style ->
            val compact = NowPlayingLayoutMetrics.computeHeroArtSpec(360f, 640f, style)
            val controlsHeight = NowPlayingLayoutMetrics.estimateControlsBlockHeightDp(style)
            val midRibbonDp = if (style == NowPlayingStyle.MATERIAL_YOU) 52f else 0f
            val topBarAndGaps = if (style == NowPlayingStyle.MATERIAL_YOU) 66f else 70f
            val totalPortraitHeight = compact.sizeDp + controlsHeight + midRibbonDp + topBarAndGaps
            assertTrue(
                "Compact 360x640 total height ($totalPortraitHeight) must stay <= 576dp for $style",
                totalPortraitHeight <= 576.5f
            )
            assertTrue(compact.sizeDp >= 156f)
        }
    }

    @Test
    fun controlMetricsFor_radicallyDifferentiatesAllThreeThemesAcrossEveryStructuralAxis() {
        val allMetrics = NowPlayingStyle.values().map { style ->
            style to NowPlayingLayoutMetrics.controlMetricsFor(style)
        }
        assertEquals(3, allMetrics.map { it.second.transportStyle }.toSet().size)
        assertEquals(3, allMetrics.map { it.second.dockStyle }.toSet().size)
        assertEquals(3, allMetrics.map { it.second.badgePlacement }.toSet().size)
        assertEquals(3, allMetrics.map { it.second.utilityPlacement }.toSet().size)
        assertEquals(3, allMetrics.map { it.second.surfaceArchitecture }.toSet().size)

        allMetrics.forEach { (style, m) ->
            assertTrue("Volume capsule height $style in 36..42dp", m.volumeCapsuleHeightDp in 36f..42f)
            assertEquals(22f, m.topBarIconDp, 0.01f)
            assertTrue(m.playHeightDp >= m.skipHeightDp)
            assertTrue(m.playIconDp > m.skipIconDp)
            assertTrue(m.skipIconDp > m.modeIconDp)

            val estimatedHeight = NowPlayingLayoutMetrics.estimateControlsBlockHeightDp(style)
            assertTrue(
                "Controls stack for $style ($estimatedHeight dp) must fit portrait canvas <= 330dp",
                estimatedHeight <= 330f
            )
        }
    }

    @Test
    fun round08_galaxyS8Portrait_hasHighDensityZeroDeadVoidAcrossAllThreeThemes() {
        // Galaxy S8+ effective portrait height = 740dp - ~64dp insets = 676dp usable
        val s8WidthDp = 360f
        val s8UsableHeightDp = 676f

        NowPlayingStyle.values().forEach { style ->
            val artSpec = NowPlayingLayoutMetrics.computeHeroArtSpec(s8WidthDp, 740f, style)
            val controlsDp = NowPlayingLayoutMetrics.estimateControlsBlockHeightDp(style)
            val remainingMidRibbonDp = if (style == NowPlayingStyle.MATERIAL_YOU) 52f else 0f
            val topChromeAndChromeGapsDp = if (style == NowPlayingStyle.MATERIAL_YOU) 66f else 70f
            val deadVoidDp = s8UsableHeightDp - topChromeAndChromeGapsDp - controlsDp - remainingMidRibbonDp - artSpec.sizeDp

            assertTrue(
                "Hero art for $style on 360x740dp must be high-presence >= 268dp (was ${artSpec.sizeDp}dp)",
                artSpec.sizeDp >= 268f
            )
            assertTrue(
                "Dead empty void for $style on 360x740dp must be <= 32dp (was ${deadVoidDp}dp)",
                deadVoidDp <= 32f
            )
        }
    }

    @Test
    fun sanitizeDacDisplayName_stripsHardwareNoiseAndHandlesDisconnectedState() {
        assertEquals("No USB DAC", NowPlayingLayoutMetrics.sanitizeDacDisplayName("", isDacConnected = false))
        assertEquals("USB DAC", NowPlayingLayoutMetrics.sanitizeDacDisplayName("   ", isDacConnected = true))
        assertEquals("FiiO KA13", NowPlayingLayoutMetrics.sanitizeDacDisplayName("FiiO KA13 USB Audio", isDacConnected = true))
        assertEquals("CX31993", NowPlayingLayoutMetrics.sanitizeDacDisplayName("CX31993 384Khz HIFI AUDIO", isDacConnected = true))
        assertEquals("Apple USB-C", NowPlayingLayoutMetrics.sanitizeDacDisplayName("Apple USB-C to 3.5mm Headphone Jack Adapter", isDacConnected = true).take(11))
    }
}
