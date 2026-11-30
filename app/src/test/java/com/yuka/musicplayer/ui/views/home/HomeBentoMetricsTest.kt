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
}
