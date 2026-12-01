package com.yuka.musicplayer.ui.components.nav

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchFocusGuardTest {

    @Test
    fun isTouchOutsideBounds_returnsFalseInsideOrOnEdgeAndTrueOutside() {
        assertFalse(isTouchOutsideBounds(50f, 30f, 10f, 10f, 100f, 60f))
        assertFalse(isTouchOutsideBounds(10f, 10f, 10f, 10f, 100f, 60f))
        assertFalse(isTouchOutsideBounds(100f, 60f, 10f, 10f, 100f, 60f))

        assertTrue(isTouchOutsideBounds(9.9f, 30f, 10f, 10f, 100f, 60f))
        assertTrue(isTouchOutsideBounds(100.1f, 30f, 10f, 10f, 100f, 60f))
        assertTrue(isTouchOutsideBounds(50f, 9.9f, 10f, 10f, 100f, 60f))
        assertTrue(isTouchOutsideBounds(50f, 60.1f, 10f, 10f, 100f, 60f))
    }

    @Test
    fun isTouchOutsideBounds_returnsFalseForUnmeasuredOrEmptyBounds() {
        assertFalse(isTouchOutsideBounds(50f, 50f, 0f, 0f, 0f, 0f))
        assertFalse(isTouchOutsideBounds(50f, 50f, 100f, 10f, 100f, 50f))
        assertFalse(isTouchOutsideBounds(50f, 50f, 10f, 50f, 100f, 50f))
    }

    @Test
    fun shouldClearFocusOnImeClose_triggersOnlyOnTrueToFalseTransition() {
        assertFalse(shouldClearFocusOnImeClose(wasImeVisible = false, isImeVisible = false))
        assertFalse(shouldClearFocusOnImeClose(wasImeVisible = false, isImeVisible = true))
        assertFalse(shouldClearFocusOnImeClose(wasImeVisible = true, isImeVisible = true))
        assertTrue(shouldClearFocusOnImeClose(wasImeVisible = true, isImeVisible = false))
    }
}
