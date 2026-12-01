package com.yuka.musicplayer.ui.views.settings

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yuka.musicplayer.ui.components.glyphs.GlyphAlbum
import com.yuka.musicplayer.ui.components.glyphs.GlyphChevronRight
import com.yuka.musicplayer.ui.components.glyphs.GlyphInfo
import com.yuka.musicplayer.ui.components.glyphs.GlyphLock
import com.yuka.musicplayer.ui.components.glyphs.GlyphMenu
import com.yuka.musicplayer.ui.components.glyphs.GlyphPlay
import com.yuka.musicplayer.ui.components.glyphs.GlyphRefresh
import com.yuka.musicplayer.ui.components.OtoGroupedCard
import com.yuka.musicplayer.ui.components.OtoSearchBarPill
import com.yuka.musicplayer.ui.components.OtoSectionEyebrow
import com.yuka.musicplayer.ui.theme.ModernSansFont
import com.yuka.musicplayer.ui.theme.OtoMotion
import com.yuka.musicplayer.ui.theme.OtoRadii
import com.yuka.musicplayer.ui.theme.m3OnSurface
import com.yuka.musicplayer.ui.theme.m3OnSurfaceVariant
import com.yuka.musicplayer.ui.theme.m3SubtleFill
import com.yuka.musicplayer.ui.theme.m3SurfaceContainerLow
import com.yuka.musicplayer.ui.theme.resolveGroupedPosition
import com.yuka.musicplayer.ui.views.settings.SettingsSubPage

private data class SettingsCategorySpec(
    val subPage: SettingsSubPage,
    val title: String,
    val subtitle: String,
    val icon: @Composable () -> Unit
)

@Composable
internal fun SettingsRootSection(
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    filteredSearchEntries: List<SettingsSearchEntry>,
    accent: Color,
    searchBarModifier: Modifier,
    onSelectSubPage: (SettingsSubPage) -> Unit
) {
    OtoSearchBarPill(
        query = searchQuery,
        onQueryChange = onSearchQueryChange,
        placeholder = "Search settings...",
        modifier = searchBarModifier,
        height = 52.dp,
        shape = RoundedCornerShape(26.dp),
        borderColor = m3SubtleFill(alpha = 0.14f),
        textSize = 14.5.sp,
        placeholderAlpha = 0.65f,
        accent = accent
    )

    AnimatedContent(
        targetState = searchQuery.isNotBlank(),
        transitionSpec = { OtoMotion.microFadeScaleTransition(0.98f) },
        label = "settingsSearchTransition"
    ) { isSearching ->
        if (isSearching) {
            SettingsSearchResultsBlock(
                entries = filteredSearchEntries,
                onNavigate = onSelectSubPage
            )
        } else {
            SettingsCategoriesBlock(
                accent = accent,
                onSelectCategory = onSelectSubPage
            )
        }
    }
}

@Composable
private fun SettingsSearchResultsBlock(
    entries: List<SettingsSearchEntry>,
    onNavigate: (SettingsSubPage) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        OtoSectionEyebrow(text = "SEARCH RESULTS (${entries.size})")
        if (entries.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 36.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "No matching settings found",
                    color = m3OnSurfaceVariant(),
                    fontSize = 14.sp,
                    fontFamily = ModernSansFont
                )
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(OtoRadii.GroupedGap)) {
                entries.forEachIndexed { index, entry ->
                    OtoGroupedCard(
                        position = resolveGroupedPosition(index, entries.size),
                        containerColor = m3SurfaceContainerLow(),
                        onClick = { onNavigate(entry.targetPage) }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = entry.title,
                                    color = m3OnSurface(),
                                    fontSize = 14.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    fontFamily = ModernSansFont
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "${entry.targetPage.title} • ${entry.subtitle}",
                                    color = m3OnSurfaceVariant(),
                                    fontSize = 12.sp,
                                    fontFamily = ModernSansFont
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            GlyphChevronRight(
                                color = m3OnSurfaceVariant(),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsCategoriesBlock(
    accent: Color,
    onSelectCategory: (SettingsSubPage) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        val categories = listOf(
            SettingsCategorySpec(
                subPage = SettingsSubPage.APPEARANCE,
                title = "Appearance",
                subtitle = "Dark/Light mode, Background canvas, Accent palette",
                icon = { GlyphAlbum(color = accent, modifier = Modifier.size(20.dp)) }
            ),
            SettingsCategorySpec(
                subPage = SettingsSubPage.NAVIGATION_BAR,
                title = "Navigation Bar",
                subtitle = "Customize 2–4 pinned tabs & tab order",
                icon = { GlyphMenu(color = accent, modifier = Modifier.size(20.dp)) }
            ),
            SettingsCategorySpec(
                subPage = SettingsSubPage.PLAYBACK_AUDIO,
                title = "Playback & Audio",
                subtitle = "Screen timeout, Default launch tab, USB buffer, PEQ",
                icon = { GlyphPlay(color = accent, modifier = Modifier.size(20.dp), filled = true) }
            ),
            SettingsCategorySpec(
                subPage = SettingsSubPage.SETUP,
                title = "Setup & Permissions",
                subtitle = "Notifications, Storage access, Battery optimization",
                icon = { GlyphLock(color = accent, modifier = Modifier.size(20.dp)) }
            ),
            SettingsCategorySpec(
                subPage = SettingsSubPage.UPDATES,
                title = "Updates",
                subtitle = "Application updates and changelog timeline",
                icon = { GlyphRefresh(color = accent, modifier = Modifier.size(20.dp)) }
            ),
            SettingsCategorySpec(
                subPage = SettingsSubPage.ABOUT,
                title = "About",
                subtitle = "Developer profile, System logs, Discord & donation",
                icon = { GlyphInfo(color = accent, modifier = Modifier.size(20.dp)) }
            )
        )

        OtoSectionEyebrow(text = "PREFERENCES")

        Column(verticalArrangement = Arrangement.spacedBy(OtoRadii.GroupedGap)) {
            categories.forEachIndexed { index, spec ->
                OtoGroupedCard(
                    position = resolveGroupedPosition(index, categories.size),
                    containerColor = m3SurfaceContainerLow(),
                    onClick = { onSelectCategory(spec.subPage) }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(accent.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            spec.icon()
                        }
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = spec.title,
                                color = m3OnSurface(),
                                fontSize = 15.5.sp,
                                fontFamily = ModernSansFont,
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = spec.subtitle,
                                color = m3OnSurfaceVariant(),
                                fontSize = 12.sp,
                                fontFamily = ModernSansFont,
                                lineHeight = 16.sp
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        GlyphChevronRight(
                            color = m3OnSurfaceVariant(),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}
