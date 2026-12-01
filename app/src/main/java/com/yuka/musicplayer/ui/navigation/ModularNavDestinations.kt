package com.yuka.musicplayer.ui.navigation

import androidx.compose.runtime.Immutable
import com.yuka.musicplayer.model.ViewState

internal const val MIN_NAV_BAR_TABS = 2
internal const val MAX_NAV_BAR_TABS = 4

@Immutable
internal data class NavTabSpec(
    val viewState: ViewState,
    val label: String,
    val title: String,
    val subtitle: String,
    val isMandatory: Boolean = false
)

internal val ALL_MODULAR_NAV_SPECS: List<NavTabSpec> = listOf(
    NavTabSpec(
        viewState = ViewState.HOME,
        label = "Home",
        title = "Home",
        subtitle = "Dashboard, quick mix & featured bento overview",
        isMandatory = true
    ),
    NavTabSpec(
        viewState = ViewState.LIBRARY,
        label = "Songs",
        title = "Songs",
        subtitle = "All scanned library tracks & filters"
    ),
    NavTabSpec(
        viewState = ViewState.FOLDERS,
        label = "Folders",
        title = "Folders",
        subtitle = "Storage directory browser"
    ),
    NavTabSpec(
        viewState = ViewState.PLAYLIST,
        label = "Playlists",
        title = "Playlists",
        subtitle = "Curated playlists & collections"
    ),
    NavTabSpec(
        viewState = ViewState.STATISTICS,
        label = "Stats",
        title = "Statistics",
        subtitle = "Listening insights & USB DAC telemetry"
    ),
    NavTabSpec(
        viewState = ViewState.ARTISTS,
        label = "Artists",
        title = "Artists",
        subtitle = "Artist catalog & discography"
    ),
    NavTabSpec(
        viewState = ViewState.ALBUMS,
        label = "Albums",
        title = "Albums",
        subtitle = "Album artwork grid & tracklists"
    )
)

internal val MODULAR_PAGE_SET: Set<ViewState> = ALL_MODULAR_NAV_SPECS.map { it.viewState }.toSet()

internal val DEFAULT_NAV_BAR_TABS: List<ViewState> = listOf(
    ViewState.HOME,
    ViewState.LIBRARY,
    ViewState.FOLDERS,
    ViewState.PLAYLIST
)

internal fun resolveNavTabSpec(viewState: ViewState): NavTabSpec {
    return ALL_MODULAR_NAV_SPECS.firstOrNull { it.viewState == viewState }
        ?: ALL_MODULAR_NAV_SPECS.first()
}

/**
 * Enforces Modular Navigation Bar invariants:
 * - Only valid modular pages are kept, deduplicated in order.
 * - [ViewState.HOME] is always present.
 * - Between [MIN_NAV_BAR_TABS] (2) and [MAX_NAV_BAR_TABS] (4) tabs.
 */
internal fun normalizeNavBarTabs(raw: List<ViewState>): List<ViewState> {
    val result = mutableListOf<ViewState>()
    raw.forEach { state ->
        if (state in MODULAR_PAGE_SET && state !in result) {
            result += state
        }
    }
    if (ViewState.HOME !in result) {
        result.add(0, ViewState.HOME)
    }
    while (result.size > MAX_NAV_BAR_TABS) {
        val dropIndex = result.indexOfLast { it != ViewState.HOME }
        if (dropIndex >= 0) {
            result.removeAt(dropIndex)
        } else {
            break
        }
    }
    for (fallback in DEFAULT_NAV_BAR_TABS) {
        if (result.size >= MIN_NAV_BAR_TABS) break
        if (fallback !in result) {
            result += fallback
        }
    }
    return result.toList()
}

internal fun parseNavBarTabsCsv(csv: String?): List<ViewState> {
    if (csv.isNullOrBlank()) return DEFAULT_NAV_BAR_TABS
    val parsed = csv.split(",")
        .mapNotNull { token ->
            val clean = token.trim()
            if (clean.isEmpty()) null else runCatching { ViewState.valueOf(clean) }.getOrNull()
        }
    return normalizeNavBarTabs(parsed)
}

internal fun serializeNavBarTabsCsv(tabs: List<ViewState>): String {
    return normalizeNavBarTabs(tabs).joinToString(",") { it.name }
}
