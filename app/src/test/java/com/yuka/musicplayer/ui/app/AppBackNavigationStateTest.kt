package com.yuka.musicplayer.ui.app

import com.yuka.musicplayer.model.ViewState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppBackNavigationStateTest {

    @Test
    fun tabBackStack_popsVisitedTabsInLifoOrderAndLandsAtRoot() {
        val stack = TabBackStack(rootTab = ViewState.HOME)
        assertFalse(stack.canPop(ViewState.HOME))
        assertNull(stack.pop(ViewState.HOME))

        stack.pushTransition(ViewState.HOME, ViewState.LIBRARY)
        stack.pushTransition(ViewState.LIBRARY, ViewState.FOLDERS)
        stack.pushTransition(ViewState.FOLDERS, ViewState.PLAYLIST)

        assertTrue(stack.canPop(ViewState.PLAYLIST))
        assertEquals(ViewState.FOLDERS, stack.pop(ViewState.PLAYLIST))
        assertEquals(ViewState.LIBRARY, stack.pop(ViewState.FOLDERS))
        assertEquals(ViewState.HOME, stack.pop(ViewState.LIBRARY))
        assertFalse(stack.canPop(ViewState.HOME))
        assertNull(stack.pop(ViewState.HOME))
    }

    @Test
    fun tabBackStack_clearsIntermediateHistoryWhenUserNavigatesToRoot() {
        val stack = TabBackStack(rootTab = ViewState.HOME)
        stack.pushTransition(ViewState.HOME, ViewState.LIBRARY)
        stack.pushTransition(ViewState.LIBRARY, ViewState.FOLDERS)
        stack.pushTransition(ViewState.FOLDERS, ViewState.HOME)

        assertFalse(stack.canPop(ViewState.HOME))
        assertNull(stack.pop(ViewState.HOME))
    }

    @Test
    fun tabBackStack_returnsToRootEvenWhenInitialTabWasNotHomeAndHistoryEmpty() {
        val stack = TabBackStack(rootTab = ViewState.HOME)
        assertTrue(stack.canPop(ViewState.LIBRARY))
        assertEquals(ViewState.HOME, stack.pop(ViewState.LIBRARY))
    }

    @Test
    fun rootBackExitGuard_promptsFirstThenExitsToBackgroundOrFinishesWithinWindow() {
        val guard = RootBackExitGuard(windowMs = 2000L)

        // First swipe back always prompts
        assertEquals(
            RootBackDecision.SHOW_EXIT_PROMPT,
            guard.onRootBackPressed(nowMs = 10_000L, isAudioSessionActive = true)
        )
        // Second swipe within 2s while audio active moves task to background
        assertEquals(
            RootBackDecision.EXIT_TO_BACKGROUND,
            guard.onRootBackPressed(nowMs = 11_500L, isAudioSessionActive = true)
        )

        // After reset from exit, next press prompts again
        assertEquals(
            RootBackDecision.SHOW_EXIT_PROMPT,
            guard.onRootBackPressed(nowMs = 15_000L, isAudioSessionActive = false)
        )
        // Expired window (> 2s) prompts again instead of exiting
        assertEquals(
            RootBackDecision.SHOW_EXIT_PROMPT,
            guard.onRootBackPressed(nowMs = 17_500L, isAudioSessionActive = false)
        )
        // Second swipe within window when idle finishes Activity
        assertEquals(
            RootBackDecision.FINISH_ACTIVITY,
            guard.onRootBackPressed(nowMs = 18_800L, isAudioSessionActive = false)
        )
    }
}
