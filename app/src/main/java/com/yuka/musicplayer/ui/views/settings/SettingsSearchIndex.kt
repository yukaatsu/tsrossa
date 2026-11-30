package com.yuka.musicplayer.ui.views

import com.yuka.musicplayer.ui.views.settings.SettingsSubPage

internal data class SettingsSearchEntry(
    val title: String,
    val subtitle: String,
    val targetPage: SettingsSubPage,
    val keywords: List<String>
)

internal val SETTINGS_SEARCH_ENTRIES: List<SettingsSearchEntry> = listOf(
    SettingsSearchEntry(
        title = "Theme Mode (Dark / Light)",
        subtitle = "Switch between AMOLED dark and high-contrast light themes",
        targetPage = SettingsSubPage.APPEARANCE,
        keywords = listOf("dark mode", "light mode", "theme", "appearance", "oled", "canvas")
    ),
    SettingsSearchEntry(
        title = "Now Playing Theme",
        subtitle = "Editorial Blur, Living Mist, or Material You layout",
        targetPage = SettingsSubPage.APPEARANCE,
        keywords = listOf("now playing", "editorial", "mist", "material you", "blur")
    ),
    SettingsSearchEntry(
        title = "Accent Color & Curated Palettes",
        subtitle = "Wallpaper, album art extraction, or fixed audiophile hex colors",
        targetPage = SettingsSubPage.APPEARANCE,
        keywords = listOf("accent", "color", "palette", "material you", "wallpaper", "fixed")
    ),
    SettingsSearchEntry(
        title = "Mini Player & Modal Blur",
        subtitle = "Skip buttons on mini player and backdrop blur toggle",
        targetPage = SettingsSubPage.APPEARANCE,
        keywords = listOf("mini player", "skip", "backdrop", "blur", "font scale", "haptic")
    ),
    SettingsSearchEntry(
        title = "Keep Screen Awake & Default Launch",
        subtitle = "Startup tab (Home, Songs, Folders, Playlists) & wake lock",
        targetPage = SettingsSubPage.PLAYBACK_AUDIO,
        keywords = listOf("keep awake", "screen", "default", "launch", "home", "songs", "folders", "playlists")
    ),
    SettingsSearchEntry(
        title = "USB Buffer Depth & Audio DSP Studio",
        subtitle = "64ms / 192ms / 500ms jitter profile, 10-band PEQ, Dynamics, Dolby bypass",
        targetPage = SettingsSubPage.PLAYBACK_AUDIO,
        keywords = listOf("usb", "buffer", "jitter", "eq", "peq", "equalizer", "dynamics", "dsp", "dolby", "samsung", "otg")
    ),
    SettingsSearchEntry(
        title = "Permissions & Background Power",
        subtitle = "Notifications, All Audio Files access, OEM battery exemption",
        targetPage = SettingsSubPage.SETUP,
        keywords = listOf("permission", "notification", "storage", "all files", "battery", "nomedia")
    ),
    SettingsSearchEntry(
        title = "Software Updates & Changelog",
        subtitle = "GitHub release check and release notes timeline",
        targetPage = SettingsSubPage.UPDATES,
        keywords = listOf("update", "version", "changelog", "release", "github")
    ),
    SettingsSearchEntry(
        title = "About, Diagnostics, Discord & Donation",
        subtitle = "Developer info, System Logs, User Guide, and Supporter Wall",
        targetPage = SettingsSubPage.ABOUT,
        keywords = listOf("about", "developer", "github", "discord", "bug", "logs", "guide", "help", "donate", "supporter")
    )
)

internal fun filterSettingsEntries(query: String): List<SettingsSearchEntry> {
    val trimmed = query.trim().lowercase()
    if (trimmed.isEmpty()) return SETTINGS_SEARCH_ENTRIES
    val tokens = trimmed.split(Regex("\\s+")).filter { it.isNotEmpty() }
    return SETTINGS_SEARCH_ENTRIES.filter { entry ->
        val searchable = "${entry.title} ${entry.subtitle} ${entry.targetPage.title} ${entry.keywords.joinToString(" ")}".lowercase()
        tokens.all { token -> searchable.contains(token) }
    }
}
