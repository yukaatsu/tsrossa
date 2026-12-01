package com.yuka.musicplayer.ui.views.player

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PrecisionScrubberCancelTest {

    @Test
    fun `drag within scrubber height stays active`() {
        assertFalse(
            evaluateSeekCancelZone(
                dragOffsetYFromCenterPx = -10f,
                enterThresholdPx = 108f,
                exitThresholdPx = 72f,
                currentlyCancelling = false
            )
        )
    }

    @Test
    fun `drag past enter threshold enters cancel zone`() {
        assertTrue(
            evaluateSeekCancelZone(
                dragOffsetYFromCenterPx = -120f,
                enterThresholdPx = 108f,
                exitThresholdPx = 72f,
                currentlyCancelling = false
            )
        )
    }

    @Test
    fun `hysteresis keeps cancel zone active between enter and exit thresholds`() {
        assertTrue(
            evaluateSeekCancelZone(
                dragOffsetYFromCenterPx = -90f,
                enterThresholdPx = 108f,
                exitThresholdPx = 72f,
                currentlyCancelling = true
            )
        )
    }

    @Test
    fun `drag back below exit threshold exits cancel zone`() {
        assertFalse(
            evaluateSeekCancelZone(
                dragOffsetYFromCenterPx = -40f,
                enterThresholdPx = 108f,
                exitThresholdPx = 72f,
                currentlyCancelling = true
            )
        )
    }
}
