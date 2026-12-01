package com.yuka.musicplayer.ui.views.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NowPlayingLayoutMetricsTest {

    @Test
    fun computeHeroArtSpec_usesFullAvailableWidthWithoutClipOnStandardAndTallPhones() {
        val standard = NowPlayingLayoutMetrics.computeHeroArtSpec(412f, 915f)
        assertTrue("Unified hero art on 412x915dp should fill >= 320dp, got ${standard.sizeDp}", standard.sizeDp >= 320f)
        assertEquals(24f, standard.cornerRadiusDp, 0.01f)
        assertEquals(24f, standard.horizontalPaddingDp, 0.01f)
    }

    @Test
    fun computeHeroArtSpec_scalesDownGracefullyOnCompactScreens() {
        val compact = NowPlayingLayoutMetrics.computeHeroArtSpec(360f, 640f)
        val controlsHeight = NowPlayingLayoutMetrics.estimateControlsBlockHeightDp()
        val topBarAndGaps = 76f
        val totalPortraitHeight = compact.sizeDp + controlsHeight + topBarAndGaps
        assertTrue(
            "Compact 360x640 total height ($totalPortraitHeight) must stay <= 576.5dp",
            totalPortraitHeight <= 576.5f
        )
        assertTrue(compact.sizeDp >= 156f)
    }

    @Test
    fun controlMetrics_exposesUnifiedUjicobaStyleHierarchyAndProportions() {
        val m = NowPlayingLayoutMetrics.controlMetrics()
        assertEquals(24f, NowPlayingLayoutMetrics.computeHeroArtSpec(412f, 915f).cornerRadiusDp, 0.01f)
        assertEquals(68f, m.playSizeDp, 0.01f)
        assertEquals(48f, m.skipSizeDp, 0.01f)
        assertEquals(40f, m.modeButtonDp, 0.01f)
        assertEquals(50f, m.bottomRowHeightDp, 0.01f)
        assertEquals(22f, m.titleFontSizeSp, 0.01f)
        assertEquals(15f, m.artistFontSizeSp, 0.01f)
        assertFalse(m.centeredMetadata)
        assertTrue(m.playSizeDp > m.skipSizeDp)
        assertTrue(m.playIconDp > m.skipIconDp)
        assertTrue(m.skipIconDp > m.modeIconDp)

        val estimatedHeight = NowPlayingLayoutMetrics.estimateControlsBlockHeightDp()
        assertTrue("Unified controls stack ($estimatedHeight dp) must fit <= 300dp", estimatedHeight <= 300f)
    }

    @Test
    fun galaxyS8Portrait_hasHighPresenceAndZeroClipping() {
        // Galaxy S8+ effective portrait height = 740dp - ~64dp insets = 676dp usable
        val s8WidthDp = 360f
        val s8UsableHeightDp = 676f
        val artSpec = NowPlayingLayoutMetrics.computeHeroArtSpec(s8WidthDp, 740f)
        val controlsDp = NowPlayingLayoutMetrics.estimateControlsBlockHeightDp()
        val topAndGapsDp = 76f
        val deadVoidDp = s8UsableHeightDp - topAndGapsDp - controlsDp - artSpec.sizeDp

        assertTrue("Hero art on 360x740dp must be high-presence >= 268dp (was ${artSpec.sizeDp}dp)", artSpec.sizeDp >= 268f)
        assertTrue("Remaining space on 360x740dp must stay balanced >= 0dp (was ${deadVoidDp}dp)", deadVoidDp >= 0f)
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
