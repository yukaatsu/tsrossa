package com.yuka.musicplayer.ui.views

import com.yuka.musicplayer.model.ViewState
import com.yuka.musicplayer.ui.views.settings.SettingsSubPage
import com.yuka.musicplayer.ui.views.settings.normalizeDefaultLaunchScreen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import com.yuka.musicplayer.ui.views.settings.SETTINGS_SEARCH_ENTRIES
import com.yuka.musicplayer.ui.views.settings.filterSettingsEntries

class SettingsSearchIndexTest {

    @Test
    fun `filterSettingsEntries returns all entries when query is blank`() {
        assertEquals(SETTINGS_SEARCH_ENTRIES, filterSettingsEntries(""))
        assertEquals(SETTINGS_SEARCH_ENTRIES, filterSettingsEntries("   "))
    }

    @Test
    fun `filterSettingsEntries matches multi-token queries across title subtitle category and keywords`() {
        val darkResults = filterSettingsEntries("dark mode")
        assertTrue(darkResults.any { it.targetPage == SettingsSubPage.APPEARANCE })

        val peqResults = filterSettingsEntries("peq")
        assertTrue(peqResults.any { it.targetPage == SettingsSubPage.PLAYBACK_AUDIO })

        val dolbyResults = filterSettingsEntries("dolby")
        assertTrue(dolbyResults.any { it.targetPage == SettingsSubPage.PLAYBACK_AUDIO })

        val discordResults = filterSettingsEntries("discord")
        assertTrue(discordResults.any { it.targetPage == SettingsSubPage.ABOUT })

        val donationResults = filterSettingsEntries("donate")
        assertTrue(donationResults.any { it.targetPage == SettingsSubPage.ABOUT })

        val lyricsWakeResults = filterSettingsEntries("lyrics")
        assertTrue(lyricsWakeResults.any { it.targetPage == SettingsSubPage.PLAYBACK_AUDIO })

        val navBarResults = filterSettingsEntries("navigation bar")
        assertTrue(navBarResults.any { it.targetPage == SettingsSubPage.NAVIGATION_BAR })
    }

    @Test
    fun `filterSettingsEntries returns empty list when tokens match nothing`() {
        assertTrue(filterSettingsEntries("xyznonexistentsettingtoken").isEmpty())
        assertTrue(filterSettingsEntries("now playing theme").isEmpty())
        assertTrue(filterSettingsEntries("editorial").isEmpty())
        assertTrue(filterSettingsEntries("mist").isEmpty())
    }

    @Test
    fun `normalizeDefaultLaunchScreen keeps supported primary tabs and falls back to HOME`() {
        assertEquals("HOME", normalizeDefaultLaunchScreen("HOME"))
        assertEquals("LIBRARY", normalizeDefaultLaunchScreen("LIBRARY"))
        assertEquals("FOLDERS", normalizeDefaultLaunchScreen("FOLDERS"))
        assertEquals("PLAYLIST", normalizeDefaultLaunchScreen("PLAYLIST"))
        assertEquals("STATISTICS", normalizeDefaultLaunchScreen("STATISTICS"))
        assertEquals("ARTISTS", normalizeDefaultLaunchScreen("ARTISTS"))
        assertEquals("ALBUMS", normalizeDefaultLaunchScreen("ALBUMS"))
        assertEquals(
            "HOME",
            normalizeDefaultLaunchScreen("STATISTICS", setOf(ViewState.HOME, ViewState.LIBRARY))
        )
        assertEquals("HOME", normalizeDefaultLaunchScreen("TRACK"))
        assertEquals("HOME", normalizeDefaultLaunchScreen("SETTINGS"))
        assertEquals("HOME", normalizeDefaultLaunchScreen(""))
    }
}
