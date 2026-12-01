package com.yuka.musicplayer.ui.components

import androidx.compose.ui.graphics.vector.PathParser
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import com.yuka.musicplayer.ui.components.glyphs.getCachedVectorPath
import com.yuka.musicplayer.ui.components.glyphs.tsrossaIcon1024Layers

class MaterialGlyphEngineTest {

    @Test
    fun getCachedVectorPath_returnsSameImmutableInstanceAcrossRepeatedCalls() {
        val homeFilled = "M4 19v-9q0-.475.213-.9t.587-.7l6-4.5q.525-.4 1.2-.4t1.2.4l6 4.5q.375.275.588.7T20 10v9q0 .825-.588 1.413T18 21h-3q-.425 0-.712-.288T14 20v-5q0-.425-.288-.712T13 14h-2q-.425 0-.712.288T10 15v5q0 .425-.288.713T9 21H6q-.825 0-1.412-.587T4 19"
        val nodes = PathParser().parsePathString(homeFilled).toNodes()
        assertTrue("Expected parsed SVG nodes for Material Symbol path", nodes.isNotEmpty())

        val first = getCachedVectorPath(homeFilled)
        val second = getCachedVectorPath(homeFilled)
        assertSame(first, second)
    }

    @Test
    fun getCachedVectorPath_separatesNonZeroAndEvenOddCacheEntries() {
        val sample = "M3,9 H9 C12,9 12,15 15,15 H21"
        val nodes = PathParser().parsePathString(sample).toNodes()
        assertTrue("Expected parsed SVG nodes for curve path", nodes.size >= 3)

        val nonZero = getCachedVectorPath(sample, evenOdd = false)
        val evenOdd = getCachedVectorPath(sample, evenOdd = true)
        assertNotSame(nonZero, evenOdd)
        assertSame(evenOdd, getCachedVectorPath(sample, evenOdd = true))
    }

    @Test
    fun tsrossaLogoLayers_allTenPathsParseWithoutError() {
        assertTrue(tsrossaIcon1024Layers.size == 10)
        tsrossaIcon1024Layers.forEach { layer ->
            val nodes = PathParser().parsePathString(layer.pathData).toNodes()
            assertTrue("Expected non-empty parsed nodes for logo layer", nodes.isNotEmpty())
            getCachedVectorPath(layer.pathData, evenOdd = layer.isEvenOdd)
        }
    }
}
