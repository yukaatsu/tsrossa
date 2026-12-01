package com.yuka.musicplayer.ui.navigation

import com.yuka.musicplayer.model.ViewState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ModularNavDestinationsTest {

    @Test
    fun normalizeNavBarTabs_enforcesHomeMinimumTwoMaximumFourAndDeduplication() {
        val empty = normalizeNavBarTabs(emptyList())
        assertEquals(2, empty.size)
        assertTrue(ViewState.HOME in empty)

        val noHomeSingle = normalizeNavBarTabs(listOf(ViewState.STATISTICS))
        assertEquals(listOf(ViewState.HOME, ViewState.STATISTICS), noHomeSingle)

        val tooManyAndDuplicates = normalizeNavBarTabs(
            listOf(
                ViewState.LIBRARY,
                ViewState.LIBRARY,
                ViewState.STATISTICS,
                ViewState.ALBUMS,
                ViewState.ARTISTS,
                ViewState.FOLDERS
            )
        )
        assertEquals(4, tooManyAndDuplicates.size)
        assertEquals(ViewState.HOME, tooManyAndDuplicates.first())
        assertTrue(ViewState.STATISTICS in tooManyAndDuplicates)
    }

    @Test
    fun parseAndSerializeNavBarTabsCsv_ignoresNonModularOrInvalidStates() {
        val parsed = parseNavBarTabsCsv("HOME,STATISTICS,TRACK,SETTINGS,ARTISTS,INVALID")
        assertEquals(
            listOf(ViewState.HOME, ViewState.STATISTICS, ViewState.ARTISTS),
            parsed
        )
        assertEquals("HOME,STATISTICS,ARTISTS", serializeNavBarTabsCsv(parsed))
        assertEquals(DEFAULT_NAV_BAR_TABS, parseNavBarTabsCsv(null))
    }
}
