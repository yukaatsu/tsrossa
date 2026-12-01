package com.yuka.musicplayer.ui.views.home

import org.junit.Assert.assertTrue
import org.junit.Test

class HomeBentoMetricsTest {

    @Test
    fun computeHeroRowMetrics_leavesAdequateVerticalHeadroomAcrossFontScales() {
        listOf(1.0f, 1.15f, 1.30f).forEach { scale ->
            val metrics = HomeBentoMetrics.computeHeroRowMetrics(scale)
            assertTrue("Row height must be >= 176dp, was ${metrics.rowHeightDp}", metrics.rowHeightDp >= 176f)
            assertTrue(
                "Tile inner height (${metrics.tileInnerHeightDp}) must stay >= content (${metrics.requiredContentHeightDp}) + 7.9dp at fontScale=$scale",
                metrics.tileInnerHeightDp >= metrics.requiredContentHeightDp + 7.9f
            )
        }
    }

    @Test
    fun computeBentoDuoRowHeightDp_scalesSafelyAcrossFontScales() {
        val scales = listOf(1.0f, 1.15f, 1.30f, 1.50f)
        val heights = scales.map { HomeBentoMetrics.computeBentoDuoRowHeightDp(it) }
        assertTrue("1.0x height should be >= 128dp, was ${heights[0]}", heights[0] >= 128f)
        assertTrue("1.5x height should be ~158dp (>= 156dp), was ${heights[3]}", heights[3] >= 156f)
        for (i in 1 until heights.size) {
            assertTrue("Height must increase monotonically with fontScale", heights[i] > heights[i - 1])
        }
    }
}
