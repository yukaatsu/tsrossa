package com.yuka.musicplayer.ui.views

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MistColorMathTest {

    @Test
    fun deriveMistPalette4_alwaysReturnsFourValidOpaqueColors() {
        val seeds = listOf(
            Color(0xFF415F91),
            Color(0xFFE63946),
            Color(0xFF000000),
            Color(0xFFFFFFFF),
            Color(0xFF808080)
        )
        for (isDark in listOf(true, false)) {
            for (seed in seeds) {
                val palette = deriveMistPalette4(seed, isDark = isDark)
                assertEquals(4, palette.size)
                palette.forEach { c ->
                    assertEquals(1f, c.alpha, 1e-4f)
                    assertFalse(c.red.isNaN())
                    assertFalse(c.green.isNaN())
                    assertFalse(c.blue.isNaN())
                    assertTrue(c.red in 0f..1f && c.green in 0f..1f && c.blue in 0f..1f)
                }
            }
        }
    }

    @Test
    fun lerpLinearLight_handlesEndpointsAndPreservesMidtoneBrightness() {
        val red = Color(1f, 0f, 0f, 1f)
        val green = Color(0f, 1f, 0f, 1f)

        val atStart = lerpLinearLight(red, green, 0f)
        assertEquals(red.red, atStart.red, 1e-4f)
        assertEquals(red.green, atStart.green, 1e-4f)

        val atEnd = lerpLinearLight(red, green, 1f)
        assertEquals(green.red, atEnd.red, 1e-4f)
        assertEquals(green.green, atEnd.green, 1e-4f)

        val midpoint = lerpLinearLight(red, green, 0.5f)
        // Linear-light gamma blend yields ~0.73 vs naive sRGB 0.50 (prevents muddy gray midpoint)
        assertTrue("Red midpoint should be > 0.65 in linear-light blend, got ${midpoint.red}", midpoint.red > 0.65f)
        assertTrue("Green midpoint should be > 0.65 in linear-light blend, got ${midpoint.green}", midpoint.green > 0.65f)
    }
}
