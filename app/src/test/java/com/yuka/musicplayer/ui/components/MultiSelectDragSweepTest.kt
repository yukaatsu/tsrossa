package com.yuka.musicplayer.ui.components

import org.junit.Assert.assertEquals
import org.junit.Test

class MultiSelectDragSweepTest {

    private val paths = listOf("/a.flac", "/b.flac", "/c.flac", "/d.flac", "/e.flac")

    @Test
    fun forwardAndUpwardSweepsSelectContiguousRanges() {
        val initial = setOf("/a.flac")

        // Anchor at 1 (/b), drag downward to 3 (/d)
        val forward = applyMultiSelectSweepRange(initial, paths, anchorIndex = 1, currentIndex = 3, targetSelect = true)
        assertEquals(setOf("/a.flac", "/b.flac", "/c.flac", "/d.flac"), forward)

        // Anchor at 3 (/d), drag upward to 1 (/b)
        val upward = applyMultiSelectSweepRange(initial, paths, anchorIndex = 3, currentIndex = 1, targetSelect = true)
        assertEquals(setOf("/a.flac", "/b.flac", "/c.flac", "/d.flac"), upward)
    }

    @Test
    fun reversibleSweepRestoresPriorSelectionWhenBacktracking() {
        val initial = setOf("/a.flac")

        // First swept 1..4 -> backtracking to 2 restores initial selection outside 1..2
        val backtracked = applyMultiSelectSweepRange(initial, paths, anchorIndex = 1, currentIndex = 2, targetSelect = true)
        assertEquals(setOf("/a.flac", "/b.flac", "/c.flac"), backtracked)

        val collapsedToAnchor = applyMultiSelectSweepRange(initial, paths, anchorIndex = 1, currentIndex = 1, targetSelect = true)
        assertEquals(setOf("/a.flac", "/b.flac"), collapsedToAnchor)
    }

    @Test
    fun deselectSweepAndOutOfBoundsIndicesClampSafely() {
        val initial = setOf("/a.flac", "/b.flac", "/c.flac", "/d.flac")

        val deselected = applyMultiSelectSweepRange(initial, paths, anchorIndex = 1, currentIndex = 2, targetSelect = false)
        assertEquals(setOf("/a.flac", "/d.flac"), deselected)

        val clamped = applyMultiSelectSweepRange(emptySet(), paths, anchorIndex = -3, currentIndex = 99, targetSelect = true)
        assertEquals(paths.toSet(), clamped)
    }
}
