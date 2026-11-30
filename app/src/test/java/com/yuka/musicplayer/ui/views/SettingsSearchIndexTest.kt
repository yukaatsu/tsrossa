package com.yuka.musicplayer.ui.views

import com.yuka.musicplayer.ui.views.settings.SettingsSubPage
import com.yuka.musicplayer.ui.views.settings.normalizeDefaultLaunchScreen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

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
    }

    @Test
    fun `filterSettingsEntries returns empty list when tokens match nothing`() {
        assertTrue(filterSettingsEntries("xyznonexistentsettingtoken").isEmpty())
    }

    @Test
    fun `normalizeDefaultLaunchScreen keeps supported primary tabs and falls back to HOME`() {
        assertEquals("HOME", normalizeDefaultLaunchScreen("HOME"))
        assertEquals("LIBRARY", normalizeDefaultLaunchScreen("LIBRARY"))
        assertEquals("FOLDERS", normalizeDefaultLaunchScreen("FOLDERS"))
        assertEquals("PLAYLIST", normalizeDefaultLaunchScreen("PLAYLIST"))
        assertEquals("HOME", normalizeDefaultLaunchScreen("TRACK"))
        assertEquals("HOME", normalizeDefaultLaunchScreen("SETTINGS"))
        assertEquals("HOME", normalizeDefaultLaunchScreen(""))
    }
}
