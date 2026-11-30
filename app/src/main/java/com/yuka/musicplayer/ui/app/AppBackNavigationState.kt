package com.yuka.musicplayer.ui.app

import com.yuka.musicplayer.model.ViewState

/**
 * Pure-Kotlin top-level tab back stack for deterministic edge-back navigation:
 * - Tapping across tabs pushes previous destinations (up to [maxEntries]).
 * - Returning to [rootTab] clears intermediate history so back at root never loops unexpectedly.
 * - Pressing system back pops back through visited tabs and finally lands on [rootTab].
 */
internal class TabBackStack(
    val rootTab: ViewState = ViewState.HOME,
    private val maxEntries: Int = 8
) {
    private val history = ArrayDeque<ViewState>()

    fun pushTransition(fromTab: ViewState, toTab: ViewState) {
        if (fromTab == toTab) return
        if (toTab == rootTab) {
            history.clear()
            return
        }
        if (history.lastOrNull() != fromTab) {
            history.addLast(fromTab)
            while (history.size > maxEntries) {
                history.removeFirst()
            }
        }
    }

    fun canPop(currentTab: ViewState): Boolean =
        history.isNotEmpty() || currentTab != rootTab

    fun pop(currentTab: ViewState): ViewState? {
        while (history.isNotEmpty()) {
            val prev = history.removeLast()
            if (prev != currentTab) {
                if (prev == rootTab) {
                    history.clear()
                }
                return prev
            }
        }
        return if (currentTab != rootTab) rootTab else null
    }

    fun clear() {
        history.clear()
    }
}

internal enum class RootBackDecision {
    SHOW_EXIT_PROMPT,
    EXIT_TO_BACKGROUND,
    FINISH_ACTIVITY
}

/**
 * Double-back-to-exit guard preventing accidental left/right edge swipe gestures
 * on root screens from immediately closing the app.
 */
internal class RootBackExitGuard(
    private val windowMs: Long = 2000L
) {
    private var lastBackPressMs: Long = 0L

    fun onRootBackPressed(nowMs: Long, isAudioSessionActive: Boolean): RootBackDecision {
        val elapsed = nowMs - lastBackPressMs
        if (lastBackPressMs == 0L || elapsed > windowMs || elapsed < 0L) {
            lastBackPressMs = nowMs
            return RootBackDecision.SHOW_EXIT_PROMPT
        }
        lastBackPressMs = 0L
        return if (isAudioSessionActive) {
            RootBackDecision.EXIT_TO_BACKGROUND
        } else {
            RootBackDecision.FINISH_ACTIVITY
        }
    }

    fun reset() {
        lastBackPressMs = 0L
    }
}
