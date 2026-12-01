package com.yuka.musicplayer.ui.components.nav

import org.junit.Assert.assertEquals
import org.junit.Test

class MiniPlayerGestureTest {

    @Test
    fun resolveMiniPlayerGesture_handlesHorizontalSkipAxisAndVelocityFling() {
        assertEquals(
            MiniPlayerGestureAction.SKIP_NEXT,
            resolveMiniPlayerGesture(
                lockedAxis = 1,
                totalDx = -120f,
                totalDy = 5f,
                horizontalThresholdPx = 100f,
                expandThresholdPx = 50f,
                dismissThresholdPx = 80f
            )
        )
        assertEquals(
            MiniPlayerGestureAction.SKIP_NEXT,
            resolveMiniPlayerGesture(
                lockedAxis = 1,
                totalDx = -40f,
                totalDy = 0f,
                horizontalThresholdPx = 100f,
                expandThresholdPx = 50f,
                dismissThresholdPx = 80f,
                velocityX = -850f
            )
        )
        assertEquals(
            MiniPlayerGestureAction.SKIP_PREV,
            resolveMiniPlayerGesture(
                lockedAxis = 1,
                totalDx = 110f,
                totalDy = -10f,
                horizontalThresholdPx = 100f,
                expandThresholdPx = 50f,
                dismissThresholdPx = 80f
            )
        )
        assertEquals(
            MiniPlayerGestureAction.NONE,
            resolveMiniPlayerGesture(
                lockedAxis = 1,
                totalDx = 40f,
                totalDy = -200f,
                horizontalThresholdPx = 100f,
                expandThresholdPx = 50f,
                dismissThresholdPx = 80f
            )
        )
    }

    @Test
    fun resolveMiniPlayerGesture_handlesVerticalExpandAndDismissAxis() {
        assertEquals(
            MiniPlayerGestureAction.EXPAND_NOW_PLAYING,
            resolveMiniPlayerGesture(
                lockedAxis = 2,
                totalDx = 150f,
                totalDy = -60f,
                horizontalThresholdPx = 100f,
                expandThresholdPx = 50f,
                dismissThresholdPx = 80f
            )
        )
        assertEquals(
            MiniPlayerGestureAction.DISMISS_STOP,
            resolveMiniPlayerGesture(
                lockedAxis = 2,
                totalDx = 0f,
                totalDy = 95f,
                horizontalThresholdPx = 100f,
                expandThresholdPx = 50f,
                dismissThresholdPx = 80f
            )
        )
        assertEquals(
            MiniPlayerGestureAction.NONE,
            resolveMiniPlayerGesture(
                lockedAxis = 0,
                totalDx = -200f,
                totalDy = -200f,
                horizontalThresholdPx = 100f,
                expandThresholdPx = 50f,
                dismissThresholdPx = 80f
            )
        )
    }

    @Test
    fun computeMiniPlayerExpandAlpha_fadesOutWithinFirstEightPercent() {
        assertEquals(1f, computeMiniPlayerExpandAlpha(0f), 1e-4f)
        assertEquals(0.5f, computeMiniPlayerExpandAlpha(0.04f), 1e-4f)
        assertEquals(0f, computeMiniPlayerExpandAlpha(0.08f), 1e-4f)
        assertEquals(0f, computeMiniPlayerExpandAlpha(0.5f), 1e-4f)
    }

    @Test
    fun lockMiniPlayerVerticalSubMode_locksDownwardSwipeEvenOnUpwardTremor() {
        assertEquals(1, lockMiniPlayerVerticalSubMode(currentSubMode = 0, totalDy = -25f))
        assertEquals(-1, lockMiniPlayerVerticalSubMode(currentSubMode = 0, totalDy = 25f))
        // Once locked downward (-1), a negative tremor must NEVER flip to pull-up (1)
        assertEquals(-1, lockMiniPlayerVerticalSubMode(currentSubMode = -1, totalDy = -12f))
        // Once locked upward (1), a positive reversal keeps pull-up (1)
        assertEquals(1, lockMiniPlayerVerticalSubMode(currentSubMode = 1, totalDy = 12f))
    }
}
