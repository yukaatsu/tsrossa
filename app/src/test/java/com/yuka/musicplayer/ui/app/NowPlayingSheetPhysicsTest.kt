package com.yuka.musicplayer.ui.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NowPlayingSheetPhysicsTest {

    @Test
    fun computeSheetProgressDelta_translatesUpwardDragToPositiveProgress() {
        assertEquals(0.25f, NowPlayingSheetPhysics.computeSheetProgressDelta(-500f, 2000f), 1e-4f)
        assertEquals(-0.25f, NowPlayingSheetPhysics.computeSheetProgressDelta(500f, 2000f), 1e-4f)
        assertEquals(0f, NowPlayingSheetPhysics.computeSheetProgressDelta(-100f, 0f), 1e-4f)
    }

    @Test
    fun shouldExpandOnRelease_respectsVelocityFlingAndQuarterThreshold() {
        assertTrue(NowPlayingSheetPhysics.shouldExpandOnRelease(0.08f, velocityY = -900f))
        assertTrue(NowPlayingSheetPhysics.shouldExpandOnRelease(0.08f, velocityY = -500f))
        assertFalse(NowPlayingSheetPhysics.shouldExpandOnRelease(0.60f, velocityY = 900f))
        assertTrue(NowPlayingSheetPhysics.shouldExpandOnRelease(0.26f, velocityY = 0f))
        assertFalse(NowPlayingSheetPhysics.shouldExpandOnRelease(0.18f, velocityY = 0f))
    }

    @Test
    fun shouldCollapseOnRelease_respectsVelocityFlingAndProgressThreshold() {
        assertTrue(NowPlayingSheetPhysics.shouldCollapseOnRelease(0.92f, velocityY = 900f))
        assertTrue(NowPlayingSheetPhysics.shouldCollapseOnRelease(0.92f, velocityY = 500f))
        assertFalse(NowPlayingSheetPhysics.shouldCollapseOnRelease(0.40f, velocityY = -900f))
        assertTrue(NowPlayingSheetPhysics.shouldCollapseOnRelease(0.75f, velocityY = 0f))
        assertFalse(NowPlayingSheetPhysics.shouldCollapseOnRelease(0.85f, velocityY = 0f))
    }

    @Test
    fun cornerRadiusAndBottomNavAlpha_interpolateSmoothly() {
        assertEquals(18f, NowPlayingSheetPhysics.computeSheetTopCornerDp(0f), 1e-4f)
        assertEquals(9f, NowPlayingSheetPhysics.computeSheetTopCornerDp(0.5f), 1e-4f)
        assertEquals(0f, NowPlayingSheetPhysics.computeSheetTopCornerDp(1.0f), 1e-4f)
        assertEquals(1f, NowPlayingSheetPhysics.computeBottomNavAlpha(0f), 1e-4f)
        assertEquals(0f, NowPlayingSheetPhysics.computeBottomNavAlpha(0.30f), 1e-4f)
    }
}
