package com.yuka.musicplayer.ui.app

import com.yuka.musicplayer.ui.views.player.NowPlayingLayoutMetrics
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OtoSheetChoreographyTest {

    @Test
    fun sheetCornerRadius_interpolatesLinearlyFrom18DpToZero() {
        assertEquals(18f, OtoSheetChoreography.computeSheetTopCornerDp(0f), 1e-4f)
        assertEquals(9f, OtoSheetChoreography.computeSheetTopCornerDp(0.5f), 1e-4f)
        assertEquals(0f, OtoSheetChoreography.computeSheetTopCornerDp(1f), 1e-4f)
    }

    @Test
    fun backdropScrimAndBottomNavSlide_followExactOtoBreakpoints() {
        assertEquals(0f, OtoSheetChoreography.computeBackdropScrimAlpha(0f), 1e-4f)
        assertEquals(0.275f, OtoSheetChoreography.computeBackdropScrimAlpha(0.25f), 1e-4f)
        assertEquals(0.55f, OtoSheetChoreography.computeBackdropScrimAlpha(0.50f), 1e-4f)
        assertEquals(0.55f, OtoSheetChoreography.computeBackdropScrimAlpha(1.0f), 1e-4f)

        assertEquals(0f, OtoSheetChoreography.computeBottomNavSlideFraction(0f), 1e-4f)
        assertEquals(0.5f, OtoSheetChoreography.computeBottomNavSlideFraction(0.15f), 1e-4f)
        assertEquals(1f, OtoSheetChoreography.computeBottomNavSlideFraction(0.30f), 1e-4f)
        assertEquals(1f, OtoSheetChoreography.computeBottomNavSlideFraction(1.0f), 1e-4f)
    }

    @Test
    fun miniPlayerAndNowPlayingChromeFades_matchOtoTimeline() {
        // Mini top progress fades out in 0..1%
        assertEquals(1f, OtoSheetChoreography.computeMiniProgressAlpha(0f), 1e-4f)
        assertEquals(0.5f, OtoSheetChoreography.computeMiniProgressAlpha(0.005f), 1e-4f)
        assertEquals(0f, OtoSheetChoreography.computeMiniProgressAlpha(0.01f), 1e-4f)

        // Mini content fades out in 0..8%
        assertEquals(1f, OtoSheetChoreography.computeMiniContentAlpha(0f), 1e-4f)
        assertEquals(0.5f, OtoSheetChoreography.computeMiniContentAlpha(0.04f), 1e-4f)
        assertEquals(0f, OtoSheetChoreography.computeMiniContentAlpha(0.08f), 1e-4f)

        // Now Playing chrome fades in with AccelDecel across 30..90%
        assertEquals(0f, OtoSheetChoreography.computeNowPlayingChromeAlpha(0f), 1e-4f)
        assertEquals(0f, OtoSheetChoreography.computeNowPlayingChromeAlpha(0.30f), 1e-4f)
        assertEquals(0.5f, OtoSheetChoreography.computeNowPlayingChromeAlpha(0.60f), 1e-3f)
        assertEquals(1f, OtoSheetChoreography.computeNowPlayingChromeAlpha(0.90f), 1e-4f)
        assertEquals(1f, OtoSheetChoreography.computeNowPlayingChromeAlpha(1.0f), 1e-4f)
    }

    @Test
    fun computeMorphArtworkFrame_transitionsSmoothlyBetweenMiniAndHeroBounds() {
        val mini = MorphRect(left = 30f, top = 30f, size = 120f, cornerRadiusPx = 30f)
        val hero = MorphRect(left = 100f, top = 300f, size = 800f, cornerRadiusPx = 48f)

        val atStart = OtoSheetChoreography.computeMorphArtworkFrame(0f, mini, hero)
        assertFalse(atStart.visible)
        assertEquals(90f, atStart.centerX, 1e-3f)
        assertEquals(90f, atStart.centerY, 1e-3f)
        assertEquals(120f / 800f, atStart.scale, 1e-4f)

        val atMid = OtoSheetChoreography.computeMorphArtworkFrame(0.5f, mini, hero)
        assertTrue(atMid.visible)
        assertTrue(atMid.centerX > 90f && atMid.centerX < 500f)
        assertTrue(atMid.centerY > 90f && atMid.centerY < 700f)
        assertTrue(atMid.scale > (120f / 800f) && atMid.scale < 1f)

        val atEnd = OtoSheetChoreography.computeMorphArtworkFrame(1f, mini, hero)
        assertFalse(atEnd.visible)
        assertEquals(500f, atEnd.centerX, 1e-3f)
        assertEquals(700f, atEnd.centerY, 1e-3f)
        assertEquals(1f, atEnd.scale, 1e-4f)
        assertEquals(48f, atEnd.cornerRadiusPx, 1e-3f)
    }

    @Test
    fun quinticOut_matchesExactOtoOverScrollerCurve() {
        assertEquals(0f, OtoSheetChoreography.quinticOut(0f), 1e-5f)
        assertEquals(0.96875f, OtoSheetChoreography.quinticOut(0.5f), 1e-5f)
        assertEquals(1f, OtoSheetChoreography.quinticOut(1f), 1e-5f)
        assertEquals(0.96875f, OtoSheetChoreography.OtoQuinticOutEasing.transform(0.5f), 1e-5f)
    }

    @Test
    fun computeSettleDurationMs_scalesWithVelocityAndClampsCleanly() {
        val fastFlingMs = OtoSheetChoreography.computeSettleDurationMs(
            currentProgress = 0.2f,
            targetProgress = 1f,
            velocityYPxPerSec = -2400f,
            travelHeightPx = 2000f,
            screenWidthPx = 1080f
        )
        assertTrue("Fast fling should settle in 160..249ms, was $fastFlingMs", fastFlingMs in 160..249)

        val tapMs = OtoSheetChoreography.computeSettleDurationMs(
            currentProgress = 0f,
            targetProgress = 1f,
            velocityYPxPerSec = 0f,
            travelHeightPx = 2000f,
            screenWidthPx = 1080f
        )
        assertTrue("Tap expand should settle in 280..420ms, was $tapMs", tapMs in 280..420)

        assertEquals(
            0,
            OtoSheetChoreography.computeSettleDurationMs(
                currentProgress = 1f,
                targetProgress = 1f,
                velocityYPxPerSec = 0f,
                travelHeightPx = 2000f,
                screenWidthPx = 1080f
            )
        )
    }

    @Test
    fun computeSheetSurfaceBlend_andEstimateHeroBounds_stayAligned() {
        assertEquals(0f, OtoSheetChoreography.computeSheetSurfaceBlend(0f), 1e-4f)
        assertEquals(0.5f, OtoSheetChoreography.computeSheetSurfaceBlend(0.125f), 1e-4f)
        assertEquals(1f, OtoSheetChoreography.computeSheetSurfaceBlend(0.25f), 1e-4f)
        assertEquals(1f, OtoSheetChoreography.computeSheetSurfaceBlend(1f), 1e-4f)

        val density = 3f
        val sheetWidthDp = 412f
        val sheetHeightDp = 915f
        val expectedSpec = NowPlayingLayoutMetrics.computeHeroArtSpec(sheetWidthDp, sheetHeightDp)
        val bounds = OtoSheetChoreography.estimateHeroBounds(
            sheetWidthPx = sheetWidthDp * density,
            sheetHeightPx = sheetHeightDp * density,
            statusBarTopPx = 36f * density,
            density = density
        )
        assertEquals(expectedSpec.sizeDp * density, bounds.size, 0.5f)
        assertEquals(expectedSpec.cornerRadiusDp * density, bounds.cornerRadiusPx, 0.5f)
    }

    @Test
    fun rawWindowDragTracker_tracksTrueScreenDeltasIndependentOfParentTranslation() {
        val tracker = RawWindowDragTracker()
        tracker.start(800f)
        assertEquals(-20f, tracker.update(780f), 1e-4f)
        assertEquals(-20f, tracker.update(760f), 1e-4f)
        assertEquals(-20f, tracker.update(740f), 1e-4f)
        assertEquals(-60f, tracker.cumulativeDeltaY, 1e-4f)
    }

    @Test
    fun computeMorphMetaFrame_interpolatesPositionAndTypographyMonotonically() {
        val mini = MorphMetaRect(
            left = 200f,
            top = 2100f,
            width = 520f,
            height = 110f,
            titleFontSizeSp = 14.5f,
            artistFontSizeSp = 12f,
            centered = false
        )
        val hero = MorphMetaRect(
            left = 84f,
            top = 1300f,
            width = 912f,
            height = 160f,
            titleFontSizeSp = 21.5f,
            artistFontSizeSp = 13.5f,
            centered = true
        )

        val atZero = OtoSheetChoreography.computeMorphMetaFrame(0f, mini, hero)
        assertFalse(atZero.visible)

        val atStart = OtoSheetChoreography.computeMorphMetaFrame(0.01f, mini, hero)
        val atMid = OtoSheetChoreography.computeMorphMetaFrame(0.5f, mini, hero)
        val atAlmostEnd = OtoSheetChoreography.computeMorphMetaFrame(0.99f, mini, hero)
        assertTrue(atStart.visible)
        assertTrue(atMid.visible)
        assertTrue(atAlmostEnd.visible)

        assertTrue(atStart.left > atMid.left && atMid.left > atAlmostEnd.left)
        assertTrue(atStart.top > atMid.top && atMid.top > atAlmostEnd.top)
        assertTrue(atStart.titleFontSizeSp < atMid.titleFontSizeSp && atMid.titleFontSizeSp < atAlmostEnd.titleFontSizeSp)
        assertTrue(atStart.artistFontSizeSp < atMid.artistFontSizeSp && atMid.artistFontSizeSp < atAlmostEnd.artistFontSizeSp)
        assertTrue(atMid.textAlignFraction in 0f..1f)
        assertEquals(1f, atAlmostEnd.textAlignFraction, 1e-4f)

        val atEnd = OtoSheetChoreography.computeMorphMetaFrame(1f, mini, hero)
        assertFalse(atEnd.visible)
        assertEquals(21.5f, atEnd.titleFontSizeSp, 1e-3f)
    }

    @Test
    fun selectSettleMotionSpec_usesEmphasizedDecelerateForTapAndQuinticForFling() {
        val tapExpand = OtoSheetChoreography.selectSettleMotionSpec(
            currentProgress = 0f,
            targetProgress = 1f,
            velocityYPxPerSec = 0f,
            travelHeightPx = 2000f
        )
        assertFalse(tapExpand.useQuinticFlingCurve)
        assertEquals(380, tapExpand.durationMs)

        val tapCollapse = OtoSheetChoreography.selectSettleMotionSpec(
            currentProgress = 1f,
            targetProgress = 0f,
            velocityYPxPerSec = 0f,
            travelHeightPx = 2000f
        )
        assertFalse(tapCollapse.useQuinticFlingCurve)
        assertEquals(320, tapCollapse.durationMs)

        val fastFling = OtoSheetChoreography.selectSettleMotionSpec(
            currentProgress = 0.2f,
            targetProgress = 1f,
            velocityYPxPerSec = -2400f,
            travelHeightPx = 2000f
        )
        assertTrue(fastFling.useQuinticFlingCurve)
        assertTrue(fastFling.durationMs in 160..320)
    }

    @Test
    fun computeDockedChromeOffsetY_hidesNavbarWhenSettingsActiveEvenIfSheetCollapsed() {
        assertEquals(0f, OtoSheetChoreography.computeDockedChromeOffsetY(0f, 1f, 192f), 1e-4f)
        assertEquals(192f, OtoSheetChoreography.computeDockedChromeOffsetY(0f, 0f, 192f), 1e-4f)
        assertEquals(96f, OtoSheetChoreography.computeDockedChromeOffsetY(0f, 0.5f, 192f), 1e-4f)
        assertEquals(192f, OtoSheetChoreography.computeDockedChromeOffsetY(0.30f, 1f, 192f), 1e-4f)
        assertEquals(1f, OtoSheetChoreography.computeMiniControlsAlpha(0f), 1e-4f)
        assertEquals(0f, OtoSheetChoreography.computeMiniControlsAlpha(0.14f), 1e-4f)
    }

    @Test
    fun round08_morphArtworkAndMeta_moveStrictlyMonotonicallyUpwardInScreenSpace() {
        val travelHeightPx = 1800f
        val miniArt = MorphRect(left = 48f, top = 21f, size = 128f, cornerRadiusPx = 24f)
        val heroArt = MorphRect(left = 66f, top = 260f, size = 948f, cornerRadiusPx = 54f)

        val miniMeta = MorphMetaRect(
            left = 204f,
            top = 36f,
            width = 500f,
            height = 100f,
            titleFontSizeSp = 13.5f,
            artistFontSizeSp = 11.5f,
            centered = false
        )
        val heroMeta = MorphMetaRect(
            left = 66f,
            top = 1260f,
            width = 948f,
            height = 150f,
            titleFontSizeSp = 22f,
            artistFontSizeSp = 14f,
            centered = true
        )

        var prevArtScreenY = Float.POSITIVE_INFINITY
        var prevMetaScreenY = Float.POSITIVE_INFINITY
        for (step in 0..100) {
            val p = step / 100f
            val sheetTopScreenY = (1f - p) * travelHeightPx
            val artFrame = OtoSheetChoreography.computeMorphArtworkFrame(p, miniArt, heroArt)
            val metaFrame = OtoSheetChoreography.computeMorphMetaFrame(p, miniMeta, heroMeta)

            val artScreenY = sheetTopScreenY + artFrame.centerY
            val metaScreenY = sheetTopScreenY + metaFrame.top

            assertTrue(
                "Artwork moved DOWNWARD (backward) at p=$p: prev=$prevArtScreenY -> cur=$artScreenY",
                artScreenY <= prevArtScreenY + 0.01f
            )
            assertTrue(
                "Title/Artist moved DOWNWARD (backward) at p=$p: prev=$prevMetaScreenY -> cur=$metaScreenY",
                metaScreenY <= prevMetaScreenY + 0.01f
            )
            prevArtScreenY = artScreenY
            prevMetaScreenY = metaScreenY
        }

        // Exact linear midpoint checks (no decelerate1 distortion inside linearly translating sheet)
        val midArt = OtoSheetChoreography.computeMorphArtworkFrame(0.5f, miniArt, heroArt)
        val expectedMidArtCy = ((21f + 64f) + (260f + 474f)) * 0.5f
        assertEquals(expectedMidArtCy, midArt.centerY, 0.5f)

        val midMeta = OtoSheetChoreography.computeMorphMetaFrame(0.5f, miniMeta, heroMeta)
        assertEquals((36f + 1260f) * 0.5f, midMeta.top, 0.5f)
    }

    @Test
    fun computeCollisionSafeMorphMetaTop_avoidsArtOverlapAndMatchesEndpoints() {
        val density = 3f
        val miniArt = MorphRect(left = 10f * density, top = 10.75f * density, size = 42.5f * density, cornerRadiusPx = 10f * density)
        val heroArt = MorphRect(left = 38.5f * density, top = 153f * density, size = 335f * density, cornerRadiusPx = 24f * density)
        val miniMeta = MorphMetaRect(left = 62.5f * density, top = 13f * density, width = 169f * density, height = 38f * density, 14.5f, 12f, false)
        val heroMeta = MorphMetaRect(left = 28f * density, top = 530f * density, width = 310f * density, height = 48f * density, 21.5f, 13.5f, false)
        val clearancePx = 12f * density

        val startTop = OtoSheetChoreography.computeCollisionSafeMorphMetaTop(
            p = 0f,
            miniMeta = miniMeta,
            heroMeta = heroMeta,
            artFrame = OtoSheetChoreography.computeMorphArtworkFrame(0f, miniArt, heroArt),
            heroArtSizePx = heroArt.size,
            clearancePx = clearancePx
        )
        assertEquals(miniMeta.top, startTop, 1e-3f)

        val endTop = OtoSheetChoreography.computeCollisionSafeMorphMetaTop(
            p = 1f,
            miniMeta = miniMeta,
            heroMeta = heroMeta,
            artFrame = OtoSheetChoreography.computeMorphArtworkFrame(1f, miniArt, heroArt),
            heroArtSizePx = heroArt.size,
            clearancePx = clearancePx
        )
        assertEquals(heroMeta.top, endTop, 1e-3f)

        listOf(0.10f, 0.20f, 0.30f, 0.45f).forEach { p ->
            val artFrame = OtoSheetChoreography.computeMorphArtworkFrame(p, miniArt, heroArt)
            val artBottom = artFrame.centerY + (heroArt.size * artFrame.scale * 0.5f)
            val safeTop = OtoSheetChoreography.computeCollisionSafeMorphMetaTop(
                p = p,
                miniMeta = miniMeta,
                heroMeta = heroMeta,
                artFrame = artFrame,
                heroArtSizePx = heroArt.size,
                clearancePx = clearancePx
            )
            assertTrue(
                "Metadata crossed into artwork at p=$p: safeTop=$safeTop < artBottom=$artBottom",
                safeTop >= artBottom - 0.5f
            )
        }
    }

    @Test
    fun tapSheetEasing_isMonotonicAndNotOverlyFrontLoaded() {
        val easing = OtoSheetChoreography.TapSheetEasing
        assertEquals(0f, easing.transform(0f), 1e-4f)
        assertEquals(1f, easing.transform(1f), 1e-4f)
        assertTrue(
            "TapSheetEasing jumped too far early at t=0.15: ${easing.transform(0.15f)}",
            easing.transform(0.15f) < 0.60f &&
                easing.transform(0.15f) < com.yuka.musicplayer.ui.theme.OtoMotion.EmphasizedDecelerate.transform(0.15f)
        )

        var prev = 0f
        for (i in 1..20) {
            val t = i / 20f
            val cur = easing.transform(t)
            assertTrue("TapSheetEasing decreased at t=$t: prev=$prev -> cur=$cur", cur >= prev - 1e-4f)
            prev = cur
        }
    }

    @Test
    fun computeMiniPlayExitFrame_slidesPurelyHorizontallyAndReversesSymmetrically() {
        val maxSlide = 156f
        val travelHeightPx = 2100f

        val atZero = OtoSheetChoreography.computeMiniPlayExitFrame(0f, maxSlide, travelHeightPx)
        val atEnd = OtoSheetChoreography.computeMiniPlayExitFrame(0.25f, maxSlide, travelHeightPx)
        assertFalse(atZero.visible)
        assertFalse(atEnd.visible)
        assertEquals(1f, atZero.alpha, 1e-4f)
        assertEquals(0f, atZero.translationXPx, 1e-4f)
        assertEquals(0f, atEnd.alpha, 1e-4f)
        assertEquals(maxSlide, atEnd.translationXPx, 1e-3f)

        val mid = OtoSheetChoreography.computeMiniPlayExitFrame(0.125f, maxSlide, travelHeightPx)
        assertTrue(mid.visible)
        assertEquals(0.5f, mid.alpha, 1e-3f)
        assertEquals(maxSlide * 0.5f, mid.translationXPx, 1e-3f)

        // Screen Y stays locked (0px vertical drift) while sheet slides up or down
        var prevX = atZero.translationXPx
        var prevAlpha = atZero.alpha
        for (p in listOf(0.01f, 0.08f, 0.125f, 0.20f, 0.24f)) {
            val frame = OtoSheetChoreography.computeMiniPlayExitFrame(p, maxSlide, travelHeightPx)
            assertTrue(frame.visible)
            assertTrue(frame.translationXPx > prevX)
            assertTrue(frame.alpha < prevAlpha)
            val screenOffsetFromTop = ((1f - p) * travelHeightPx) + frame.counterTranslationYPx
            assertEquals("Vertical screen offset must stay constant at p=$p", travelHeightPx, screenOffsetFromTop, 1e-3f)
            prevX = frame.translationXPx
            prevAlpha = frame.alpha
        }
    }

    @Test
    fun computeMorphMetaFrame_interpolatesLinearlyAcrossLyricsTopAnchor() {
        val density = 3f
        val miniMeta = MorphMetaRect(
            left = 62.5f * density,
            top = 13f * density,
            width = 169f * density,
            height = 38f * density,
            titleFontSizeSp = 14.5f,
            artistFontSizeSp = 12f,
            centered = false
        )
        val lyricsTopHeroMeta = MorphMetaRect(
            left = 28f * density,
            top = 92f * density,
            width = 310f * density,
            height = 48f * density,
            titleFontSizeSp = 22f,
            artistFontSizeSp = 15f,
            centered = false
        )

        val mid = OtoSheetChoreography.computeMorphMetaFrame(0.5f, miniMeta, lyricsTopHeroMeta)
        assertTrue(mid.visible)
        assertEquals((miniMeta.top + lyricsTopHeroMeta.top) * 0.5f, mid.top, 0.5f)
        assertEquals((miniMeta.left + lyricsTopHeroMeta.left) * 0.5f, mid.left, 0.5f)
    }
}
