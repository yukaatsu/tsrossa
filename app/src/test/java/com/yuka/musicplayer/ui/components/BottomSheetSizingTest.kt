package com.yuka.musicplayer.ui.components

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Test

class BottomSheetSizingTest {

    @Test
    fun computeCappedSheetMaxHeight_honorsCallerFractionAndClampsSafeRange() {
        val screenHeight = 800.dp

        assertEquals(400.dp, computeCappedSheetMaxHeight(screenHeight, 0.50f))
        assertEquals(576.dp, computeCappedSheetMaxHeight(screenHeight, 0.72f))
        assertEquals(672.dp, computeCappedSheetMaxHeight(screenHeight, 0.84f))

        // Clamped below 0.35f and above 0.92f
        assertEquals(280.dp, computeCappedSheetMaxHeight(screenHeight, 0.10f))
        assertEquals(736.dp, computeCappedSheetMaxHeight(screenHeight, 1.0f))
    }
}
