package com.yuka.musicplayer.ui.navigation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class KeepAliveTabTransitionTest {

    @Test
    fun computeTabTransitionLayerState_hasZeroFlashEndpointsAndNoBrightnessDip() {
        val enterShift = 54f
        val exitShift = 30f

        val start = computeTabTransitionLayerState(
            progress = 0f,
            direction = 1f,
            enterShiftPx = enterShift,
            exitShiftPx = exitShift
        )
        assertEquals(1f, start.outgoingAlpha, 1e-5f)
        assertEquals(0f, start.outgoingTranslationX, 1e-5f)
        assertEquals(0f, start.incomingAlpha, 1e-5f)
        assertEquals(enterShift, start.incomingTranslationX, 1e-5f)

        val mid = computeTabTransitionLayerState(
            progress = 0.30f,
            direction = 1f,
            enterShiftPx = enterShift,
            exitShiftPx = exitShift
        )
        assertTrue(
            "Combined alpha at p=0.30 must prevent any dark brightness dip (was ${mid.outgoingAlpha + mid.incomingAlpha})",
            mid.outgoingAlpha + mid.incomingAlpha >= 0.90f
        )

        val end = computeTabTransitionLayerState(
            progress = 1f,
            direction = 1f,
            enterShiftPx = enterShift,
            exitShiftPx = exitShift
        )
        assertEquals(0f, end.outgoingAlpha, 1e-5f)
        assertEquals(-exitShift, end.outgoingTranslationX, 1e-5f)
        assertEquals(1f, end.incomingAlpha, 1e-5f)
        assertEquals(0f, end.incomingTranslationX, 1e-5f)
    }

    @Test
    fun computeTabTransitionLayerState_isSymmetricAcrossDirections() {
        val right = computeTabTransitionLayerState(progress = 0.25f, direction = 1f, enterShiftPx = 54f, exitShiftPx = 30f)
        val left = computeTabTransitionLayerState(progress = 0.25f, direction = -1f, enterShiftPx = 54f, exitShiftPx = 30f)

        assertEquals(right.outgoingAlpha, left.outgoingAlpha, 1e-5f)
        assertEquals(right.incomingAlpha, left.incomingAlpha, 1e-5f)
        assertEquals(-right.outgoingTranslationX, left.outgoingTranslationX, 1e-5f)
        assertEquals(-right.incomingTranslationX, left.incomingTranslationX, 1e-5f)
    }

    @Test
    fun computeTabTransitionLayerState_homeToPlaylistsMovesLeftAndReverseMovesRight() {
        val enterShift = 72f
        val exitShift = 60f

        val homeToPlaylistsStart = computeTabTransitionLayerState(0.0f, direction = 1f, enterShift, exitShift)
        val homeToPlaylistsMid = computeTabTransitionLayerState(0.5f, direction = 1f, enterShift, exitShift)
        val homeToPlaylistsEnd = computeTabTransitionLayerState(1.0f, direction = 1f, enterShift, exitShift)

        assertTrue(homeToPlaylistsStart.incomingTranslationX > 0f)
        assertTrue(homeToPlaylistsMid.incomingTranslationX > 0f && homeToPlaylistsMid.incomingTranslationX < homeToPlaylistsStart.incomingTranslationX)
        assertEquals(0f, homeToPlaylistsEnd.incomingTranslationX, 1e-5f)
        assertEquals(0f, homeToPlaylistsStart.outgoingTranslationX, 1e-5f)
        assertTrue(homeToPlaylistsMid.outgoingTranslationX < 0f)
        assertEquals(-exitShift, homeToPlaylistsEnd.outgoingTranslationX, 1e-5f)

        val playlistsToHomeStart = computeTabTransitionLayerState(0.0f, direction = -1f, enterShift, exitShift)
        val playlistsToHomeMid = computeTabTransitionLayerState(0.5f, direction = -1f, enterShift, exitShift)
        val playlistsToHomeEnd = computeTabTransitionLayerState(1.0f, direction = -1f, enterShift, exitShift)

        assertTrue(playlistsToHomeStart.incomingTranslationX < 0f)
        assertTrue(playlistsToHomeMid.incomingTranslationX < 0f && playlistsToHomeMid.incomingTranslationX > playlistsToHomeStart.incomingTranslationX)
        assertEquals(0f, playlistsToHomeEnd.incomingTranslationX, 1e-5f)
        assertTrue(playlistsToHomeMid.outgoingTranslationX > 0f)
        assertEquals(exitShift, playlistsToHomeEnd.outgoingTranslationX, 1e-5f)
    }
}
