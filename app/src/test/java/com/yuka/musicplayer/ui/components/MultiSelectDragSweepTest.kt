package com.yuka.musicplayer.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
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

    @Test
    fun resolveTrackIndexAtY_accountsForBeforeContentPaddingInsteadOfSelectingTwoRowsLower() {
        // Simulates ~140dp header padding (420px) and 210px tall track rows with 2dp (6px) spacing.
        val visibleTracks = listOf(
            VisibleTrackBounds(trackIndex = 0, offsetPx = 0, sizePx = 210),
            VisibleTrackBounds(trackIndex = 1, offsetPx = 216, sizePx = 210),
            VisibleTrackBounds(trackIndex = 2, offsetPx = 432, sizePx = 210),
            VisibleTrackBounds(trackIndex = 3, offsetPx = 648, sizePx = 210)
        )
        val beforePadding = 420

        // Center of Track 0 sits at viewport Y = 420 + 105 = 525px (previously matched Track 2!).
        assertEquals(
            0,
            resolveMultiSelectTrackIndexAtY(
                pointerY = 525f,
                beforeContentPaddingPx = beforePadding,
                visibleTracks = visibleTracks,
                allowClampToBounds = false,
                gapTolerancePx = 12f
            )
        )

        // Center of Track 2 sits at viewport Y = 420 + 432 + 105 = 957px.
        assertEquals(
            2,
            resolveMultiSelectTrackIndexAtY(
                pointerY = 957f,
                beforeContentPaddingPx = beforePadding,
                visibleTracks = visibleTracks,
                allowClampToBounds = false,
                gapTolerancePx = 12f
            )
        )
    }

    @Test
    fun resolveTrackIndexAtY_handlesPartiallyScrolledRowsAndInterstitialGapsWithoutJumpingToLast() {
        // Track 4 is scrolled partially behind top header padding (offsetPx = -80)
        val visibleTracks = listOf(
            VisibleTrackBounds(trackIndex = 4, offsetPx = -80, sizePx = 210),
            VisibleTrackBounds(trackIndex = 5, offsetPx = 136, sizePx = 210),
            // Group header of ~70px sits between track 5 (ends at 346) and track 6 (starts at 420)
            VisibleTrackBounds(trackIndex = 6, offsetPx = 420, sizePx = 210),
            VisibleTrackBounds(trackIndex = 7, offsetPx = 636, sizePx = 210)
        )
        val beforePadding = 420

        // Holding visible lower half of Track 4 at Y = 420 + 50 = 470px hits Track 4.
        assertEquals(
            4,
            resolveMultiSelectTrackIndexAtY(
                pointerY = 470f,
                beforeContentPaddingPx = beforePadding,
                visibleTracks = visibleTracks,
                allowClampToBounds = false,
                gapTolerancePx = 12f
            )
        )

        // Dragging over interstitial GroupHeader closer to Track 5 selects nearest (5), not last (7).
        assertEquals(
            5,
            resolveMultiSelectTrackIndexAtY(
                pointerY = 420f + 360f,
                beforeContentPaddingPx = beforePadding,
                visibleTracks = visibleTracks,
                allowClampToBounds = true
            )
        )

        // Dragging over interstitial GroupHeader closer to Track 6 selects nearest (6).
        assertEquals(
            6,
            resolveMultiSelectTrackIndexAtY(
                pointerY = 420f + 405f,
                beforeContentPaddingPx = beforePadding,
                visibleTracks = visibleTracks,
                allowClampToBounds = true
            )
        )

        // Long-pressing far above first track (e.g. hero header / folder row) does not start drag on Track 4.
        assertEquals(
            -1,
            resolveMultiSelectTrackIndexAtY(
                pointerY = 120f,
                beforeContentPaddingPx = beforePadding,
                visibleTracks = visibleTracks,
                allowClampToBounds = false,
                gapTolerancePx = 12f
            )
        )
    }

    @Test
    fun computeAutoScrollSpeed_respectsHeaderAndBottomContentPadding() {
        val viewportH = 2200f
        val beforePad = 420
        val afterPad = 240
        val edgeZone = 168f
        val maxSpeed = 54f

        // Comfortable middle of content area -> no auto-scroll
        assertEquals(
            0f,
            computeMultiSelectAutoScrollSpeedPx(
                pointerY = 1100f,
                viewportHeightPx = viewportH,
                beforeContentPaddingPx = beforePad,
                afterContentPaddingPx = afterPad,
                edgeZonePx = edgeZone,
                maxScrollPerFramePx = maxSpeed
            ),
            0.001f
        )

        // Pointer near top header edge scrolls upward (negative)
        val topSpeed = computeMultiSelectAutoScrollSpeedPx(
            pointerY = 450f,
            viewportHeightPx = viewportH,
            beforeContentPaddingPx = beforePad,
            afterContentPaddingPx = afterPad,
            edgeZonePx = edgeZone,
            maxScrollPerFramePx = maxSpeed
        )
        assertTrue(topSpeed < 0f)

        // Pointer near bottom nav/miniplayer padding scrolls downward (positive)
        val bottomSpeed = computeMultiSelectAutoScrollSpeedPx(
            pointerY = 1900f,
            viewportHeightPx = viewportH,
            beforeContentPaddingPx = beforePad,
            afterContentPaddingPx = afterPad,
            edgeZonePx = edgeZone,
            maxScrollPerFramePx = maxSpeed
        )
        assertTrue(bottomSpeed > 0f)
    }
}
