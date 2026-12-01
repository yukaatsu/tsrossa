package com.yuka.musicplayer.ui.views.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class ContiguousSelectionShapeTest {

    @Test
    fun resolveContiguousSelectionRole_mapsSingleTopMiddleBottomAndUnselected() {
        assertEquals(
            ContiguousSelectionRole.UNSELECTED,
            resolveContiguousSelectionRole(isSelected = false, prevSelected = true, nextSelected = true)
        )
        assertEquals(
            ContiguousSelectionRole.SINGLE,
            resolveContiguousSelectionRole(isSelected = true, prevSelected = false, nextSelected = false)
        )
        assertEquals(
            ContiguousSelectionRole.TOP,
            resolveContiguousSelectionRole(isSelected = true, prevSelected = false, nextSelected = true)
        )
        assertEquals(
            ContiguousSelectionRole.MIDDLE,
            resolveContiguousSelectionRole(isSelected = true, prevSelected = true, nextSelected = true)
        )
        assertEquals(
            ContiguousSelectionRole.BOTTOM,
            resolveContiguousSelectionRole(isSelected = true, prevSelected = true, nextSelected = false)
        )
    }

    @Test
    fun shapesFor_returnsStableCachedShapesWithoutAllocation() {
        assertSame(ContiguousSelectionShapes.Top, ContiguousSelectionShapes.shapeFor(true, false, true))
        assertSame(ContiguousSelectionShapes.Middle, ContiguousSelectionShapes.shapeFor(true, true, true))
        assertSame(ContiguousSelectionShapes.Bottom, ContiguousSelectionShapes.shapeFor(true, true, false))
        assertSame(ContiguousSelectionShapes.Single, ContiguousSelectionShapes.shapeFor(true, false, false))
    }
}
