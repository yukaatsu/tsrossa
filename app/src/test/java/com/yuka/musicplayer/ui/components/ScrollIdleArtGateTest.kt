package com.yuka.musicplayer.ui.components

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ScrollIdleArtGateTest {

    @Test
    fun shouldDeferArtworkLoad_defersWhileScrollingAndLoadsWhenIdle() {
        assertTrue(shouldDeferArtworkLoad(isListScrolling = true))
        assertFalse(shouldDeferArtworkLoad(isListScrolling = false))
    }
}
