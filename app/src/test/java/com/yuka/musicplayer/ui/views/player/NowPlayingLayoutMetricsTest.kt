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

    @Test
    fun computePortraitStageLayout_packsTitleAboveScrubberAndDistributesSpaceToControlsWhilePreservingLyrics() {
        val baseSectionSpacing = NowPlayingLayoutMetrics.controlMetrics().sectionSpacingDp
        val lowerBaseDp = 208f
        val compact = NowPlayingLayoutMetrics.computePortraitStageLayout(
            stageHeightDp = 505f,
            artSizeDp = 215f
        )
        assertTrue(compact.artToMetaGapDp in 12f..20f)
        assertTrue(compact.metaToControlsGapDp in 8f..12f)
        assertEquals(18f, compact.controlSectionSpacingDp, 0.01f)

        listOf(725f to 317f, 785f to 335f).forEach { (stageHeight, artSize) ->
            val spec = NowPlayingLayoutMetrics.computePortraitStageLayout(
                stageHeightDp = stageHeight,
                artSizeDp = artSize
            )
            assertTrue(
                "Title-to-scrubber gap on ${stageHeight}dp portrait (${spec.metaToControlsGapDp}dp) must stay compact <= 12dp",
                spec.metaToControlsGapDp <= 12f
            )
            assertTrue(
                "Art-to-title gap on ${stageHeight}dp portrait (${spec.artToMetaGapDp}dp) must stay tight <= 20dp",
                spec.artToMetaGapDp <= 20f
            )
            assertTrue(
                "Controls spacing on ${stageHeight}dp portrait (${spec.controlSectionSpacingDp}dp) should breathe > compact (${compact.controlSectionSpacingDp}dp)",
                spec.controlSectionSpacingDp > compact.controlSectionSpacingDp && spec.controlSectionSpacingDp <= 40f
            )
            val totalLowerControls = lowerBaseDp + (spec.controlSectionSpacingDp - baseSectionSpacing) * 2f
            val totalHeight = spec.artTopDp + artSize + spec.artToMetaGapDp + spec.metadataHeightDp +
                spec.metaToControlsGapDp + totalLowerControls + spec.bottomPaddingDp
            assertEquals("Total portrait stack must match stageHeight without leftover void", stageHeight, totalHeight, 0.01f)

            assertEquals(4f, spec.lyricsHeaderTopDp, 0.01f)
            val estimatedLyricsViewportDp = stageHeight - spec.lyricsHeaderTopDp - spec.metadataHeightDp -
                16f - totalLowerControls - spec.bottomPaddingDp
            assertTrue(
                "Lyrics viewport on ${stageHeight}dp portrait (${estimatedLyricsViewportDp}dp) must remain generous >= 340dp",
                estimatedLyricsViewportDp >= 340f
            )
        }
    }
}
