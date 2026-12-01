package com.yuka.musicplayer.ui.views.library

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp

internal enum class ContiguousSelectionRole {
    UNSELECTED,
    SINGLE,
    TOP,
    MIDDLE,
    BOTTOM
}

internal fun resolveContiguousSelectionRole(
    isSelected: Boolean,
    prevSelected: Boolean,
    nextSelected: Boolean
): ContiguousSelectionRole = when {
    !isSelected -> ContiguousSelectionRole.UNSELECTED
    !prevSelected && !nextSelected -> ContiguousSelectionRole.SINGLE
    !prevSelected && nextSelected -> ContiguousSelectionRole.TOP
    prevSelected && nextSelected -> ContiguousSelectionRole.MIDDLE
    else -> ContiguousSelectionRole.BOTTOM
}

internal object ContiguousSelectionShapes {
    val Unselected: Shape = RoundedCornerShape(16.dp)
    val Single: Shape = RoundedCornerShape(16.dp)
    val Top: Shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp, bottomStart = 4.dp, bottomEnd = 4.dp)
    val Middle: Shape = RoundedCornerShape(4.dp)
    val Bottom: Shape = RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp, bottomStart = 16.dp, bottomEnd = 16.dp)

    fun shapeFor(
        isSelected: Boolean,
        prevSelected: Boolean,
        nextSelected: Boolean
    ): Shape = when (resolveContiguousSelectionRole(isSelected, prevSelected, nextSelected)) {
        ContiguousSelectionRole.UNSELECTED -> Unselected
        ContiguousSelectionRole.SINGLE -> Single
        ContiguousSelectionRole.TOP -> Top
        ContiguousSelectionRole.MIDDLE -> Middle
        ContiguousSelectionRole.BOTTOM -> Bottom
    }
}
