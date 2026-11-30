package com.yuka.musicplayer.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.yuka.musicplayer.ui.theme.GroupedCardPosition
import com.yuka.musicplayer.ui.theme.OtoRadii
import com.yuka.musicplayer.ui.theme.otoGroupedCardShape
import com.yuka.musicplayer.ui.theme.resolveGroupedPosition
import com.yuka.musicplayer.ui.theme.resolveOnAccentColor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OtoM3EGeometryTest {

    @Test
    fun resolveGroupedPosition_mapsSingleAndMultiItemStacksCorrectly() {
        assertEquals(GroupedCardPosition.SINGLE, resolveGroupedPosition(0, 1))
        assertEquals(GroupedCardPosition.TOP, resolveGroupedPosition(0, 3))
        assertEquals(GroupedCardPosition.MIDDLE, resolveGroupedPosition(1, 3))
        assertEquals(GroupedCardPosition.BOTTOM, resolveGroupedPosition(2, 3))
    }

    @Test
    fun otoGroupedCardShape_matches20dpOuterAnd8dpInnerSpec() {
        val topShape = otoGroupedCardShape(GroupedCardPosition.TOP)
        val midShape = otoGroupedCardShape(GroupedCardPosition.MIDDLE)
        val botShape = otoGroupedCardShape(GroupedCardPosition.BOTTOM)
        assertEquals(OtoRadii.GroupedOuter, 20.dp)
        assertEquals(OtoRadii.GroupedInner, 8.dp)
        assertTrue(topShape != midShape && midShape != botShape)
    }

    @Test
    fun resolveOnAccentColor_selectsAccessibleContrastForDarkAndLightSeeds() {
        val darkSeed = Color(0xFF415F91)
        val lightSeed = Color(0xFFAAC7FF)
        assertEquals(Color.White, resolveOnAccentColor(darkSeed))
        assertEquals(Color(0xFF0E0D13), resolveOnAccentColor(lightSeed))
    }
}
