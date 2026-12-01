package com.yuka.musicplayer.ui.components.nav

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DrawerSwipePhysicsTest {

    @Test
    fun shouldDismissDrawerOnRelease_dismissesPastThresholdOrFastLeftFling() {
        val width = 900f
        assertTrue(shouldDismissDrawerOnRelease(offsetX = -320f, velocityX = 0f, drawerWidthPx = width))
        assertTrue(shouldDismissDrawerOnRelease(offsetX = -50f, velocityX = -700f, drawerWidthPx = width))
        assertFalse(shouldDismissDrawerOnRelease(offsetX = -150f, velocityX = -100f, drawerWidthPx = width))
        assertFalse(shouldDismissDrawerOnRelease(offsetX = 0f, velocityX = 200f, drawerWidthPx = width))
    }
}
