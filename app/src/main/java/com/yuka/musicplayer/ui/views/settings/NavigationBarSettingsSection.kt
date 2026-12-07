package com.yuka.musicplayer.ui.views.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yuka.musicplayer.model.ViewState
import com.yuka.musicplayer.ui.components.OtoGroupedCard
import com.yuka.musicplayer.ui.components.OtoSectionEyebrow
import com.yuka.musicplayer.ui.components.glyphs.GlyphChevronDown
import com.yuka.musicplayer.ui.components.glyphs.GlyphClose
import com.yuka.musicplayer.ui.components.glyphs.GlyphRefresh
import com.yuka.musicplayer.ui.components.glyphs.TactileBox
import com.yuka.musicplayer.ui.components.nav.ModularTabGlyph
import com.yuka.musicplayer.ui.navigation.ALL_MODULAR_NAV_SPECS
import com.yuka.musicplayer.ui.navigation.DEFAULT_NAV_BAR_TABS
import com.yuka.musicplayer.ui.navigation.MAX_NAV_BAR_TABS
import com.yuka.musicplayer.ui.navigation.MIN_NAV_BAR_TABS
import com.yuka.musicplayer.ui.navigation.normalizeNavBarTabs
import com.yuka.musicplayer.ui.navigation.resolveNavTabSpec
import com.yuka.musicplayer.ui.theme.LocalAccentColor
import com.yuka.musicplayer.ui.theme.ModernSansFont
import com.yuka.musicplayer.ui.theme.OtoBodyFont
import com.yuka.musicplayer.ui.theme.OtoRadii
import com.yuka.musicplayer.ui.theme.m3GlassBorder
import com.yuka.musicplayer.ui.theme.m3OnSurface
import com.yuka.musicplayer.ui.theme.m3OnSurfaceVariant
import com.yuka.musicplayer.ui.theme.m3SubtleFill
import com.yuka.musicplayer.ui.theme.m3SurfaceContainer
import com.yuka.musicplayer.ui.theme.m3SurfaceContainerHigh
import com.yuka.musicplayer.ui.theme.m3SurfaceContainerLow
import com.yuka.musicplayer.ui.theme.resolveGroupedPosition
import com.yuka.musicplayer.ui.theme.resolveOnAccentColor

@Composable
internal fun NavigationBarSettingsSection(
    navBarTabs: List<ViewState>,
    onNavBarTabsChange: (List<ViewState>) -> Unit
) {
    val accent = LocalAccentColor.current
    val onAccent = resolveOnAccentColor(accent)
    val attachedTabs = normalizeNavBarTabs(navBarTabs)
    val availableSpecs = ALL_MODULAR_NAV_SPECS.filter { it.viewState !in attachedTabs }
    val canRemoveMore = attachedTabs.size > MIN_NAV_BAR_TABS
    val canAddMore = attachedTabs.size < MAX_NAV_BAR_TABS

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Live visual preview of the bottom navigation bar
        SettingsCard(title = "Navigation Bar Preview") {
            Text(
                text = "Pin 2 to 4 pages on the bottom bar. Unpinned pages remain accessible from Home, Search, and the Drawer.",
                color = m3OnSurfaceVariant(),
                fontFamily = ModernSansFont,
                fontSize = 12.sp,
                lineHeight = 17.sp
            )
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(m3SurfaceContainer().copy(alpha = 1f))
                    .border(1.dp, m3GlassBorder(), RoundedCornerShape(20.dp))
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                attachedTabs.forEach { state ->
                    val spec = resolveNavTabSpec(state)
                    val isPreviewActive = state == ViewState.HOME
                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .width(48.dp)
                                .height(26.dp)
                                .clip(RoundedCornerShape(13.dp))
                                .background(
                                    if (isPreviewActive) accent.copy(alpha = 0.20f) else androidx.compose.ui.graphics.Color.Transparent
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            ModularTabGlyph(
                                viewState = state,
                                color = if (isPreviewActive) accent else m3OnSurfaceVariant(),
                                filled = isPreviewActive,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = spec.label,
                            color = if (isPreviewActive) accent else m3OnSurfaceVariant(),
                            fontSize = 11.sp,
                            fontFamily = OtoBodyFont,
                            fontWeight = if (isPreviewActive) FontWeight.SemiBold else FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }

        // Attached tabs (2..4 slots) with reorder & remove controls
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            OtoSectionEyebrow(text = "ATTACHED TABS (${attachedTabs.size}/$MAX_NAV_BAR_TABS)")
            TactileBox(
                onClick = { onNavBarTabsChange(DEFAULT_NAV_BAR_TABS) },
                pressedScale = 0.94f,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 5.dp),
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(m3SurfaceContainerHigh())
                    .border(1.dp, m3SubtleFill(0.14f), RoundedCornerShape(50))
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    GlyphRefresh(color = m3OnSurfaceVariant(), modifier = Modifier.size(12.dp))
                    Text(
                        text = "Reset",
                        color = m3OnSurface(),
                        fontFamily = ModernSansFont,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 11.5.sp
                    )
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(OtoRadii.GroupedGap)) {
            attachedTabs.forEachIndexed { index, state ->
                key(state) {
                    val spec = resolveNavTabSpec(state)
                    val canMoveUp = index > 0
                    val canMoveDown = index < attachedTabs.lastIndex
                    val removable = !spec.isMandatory && canRemoveMore

                    OtoGroupedCard(
                        position = resolveGroupedPosition(index, attachedTabs.size),
                        containerColor = m3SurfaceContainerLow()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(accent.copy(alpha = 0.14f)),
                                contentAlignment = Alignment.Center
                            ) {
                                ModularTabGlyph(
                                    viewState = state,
                                    color = accent,
                                    filled = true,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = spec.title,
                                        color = m3OnSurface(),
                                        fontFamily = ModernSansFont,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 14.5.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (spec.isMandatory) {
                                        Text(
                                            text = "REQUIRED",
                                            color = accent,
                                            fontFamily = ModernSansFont,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 9.5.sp,
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(accent.copy(alpha = 0.15f))
                                                .padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = spec.subtitle,
                                    color = m3OnSurfaceVariant(),
                                    fontFamily = ModernSansFont,
                                    fontSize = 11.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            NavTabCircleActionButton(
                                enabled = canMoveUp,
                                onClick = {
                                    val updated = attachedTabs.toMutableList()
                                    val temp = updated[index - 1]
                                    updated[index - 1] = updated[index]
                                    updated[index] = temp
                                    onNavBarTabsChange(updated)
                                }
                            ) { fgColor ->
                                GlyphChevronDown(
                                    color = fgColor,
                                    modifier = Modifier
                                        .size(16.dp)
                                        .rotate(180f)
                                )
                            }
                            Spacer(modifier = Modifier.width(4.dp))
                            NavTabCircleActionButton(
                                enabled = canMoveDown,
                                onClick = {
                                    val updated = attachedTabs.toMutableList()
                                    val temp = updated[index + 1]
                                    updated[index + 1] = updated[index]
                                    updated[index] = temp
                                    onNavBarTabsChange(updated)
                                }
                            ) { fgColor ->
                                GlyphChevronDown(
                                    color = fgColor,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(4.dp))
                            NavTabCircleActionButton(
                                enabled = removable,
                                disabledBgAlpha = 0.45f,
                                disabledFgAlpha = 0.40f,
                                onClick = {
                                    onNavBarTabsChange(attachedTabs.filterNot { it == state })
                                }
                            ) { fgColor ->
                                GlyphClose(
                                    color = fgColor,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        if (availableSpecs.isNotEmpty()) {
            OtoSectionEyebrow(
                text = if (canAddMore) "AVAILABLE PAGES" else "AVAILABLE PAGES (MAX $MAX_NAV_BAR_TABS REACHED)",
                modifier = Modifier.padding(horizontal = 4.dp)
            )

            val addPillShape = RoundedCornerShape(50)
            val addPillBg = if (canAddMore) accent else m3SurfaceContainerHigh().copy(alpha = 0.96f)
            val addPillBorder = if (canAddMore) Color.Transparent else m3SubtleFill(0.22f)
            val addPillFg = if (canAddMore) onAccent else m3OnSurfaceVariant().copy(alpha = 0.62f)

            Column(verticalArrangement = Arrangement.spacedBy(OtoRadii.GroupedGap)) {
                availableSpecs.forEachIndexed { index, spec ->
                    key(spec.viewState) {
                        OtoGroupedCard(
                            position = resolveGroupedPosition(index, availableSpecs.size),
                            containerColor = m3SurfaceContainerLow()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(m3SurfaceContainerHigh()),
                                    contentAlignment = Alignment.Center
                                ) {
                                    ModularTabGlyph(
                                        viewState = spec.viewState,
                                        color = m3OnSurfaceVariant(),
                                        filled = false,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = spec.title,
                                        color = m3OnSurface(),
                                        fontFamily = ModernSansFont,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 14.5.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = spec.subtitle,
                                        color = m3OnSurfaceVariant(),
                                        fontFamily = ModernSansFont,
                                        fontSize = 11.5.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                TactileBox(
                                    onClick = {
                                        if (canAddMore) {
                                            onNavBarTabsChange(attachedTabs + spec.viewState)
                                        }
                                    },
                                    enabled = canAddMore,
                                    pressedScale = 0.92f,
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 7.dp),
                                    modifier = Modifier
                                        .clip(addPillShape)
                                        .background(addPillBg, addPillShape)
                                        .border(1.dp, addPillBorder, addPillShape)
                                ) {
                                    Text(
                                        text = "Add",
                                        color = addPillFg,
                                        fontFamily = ModernSansFont,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 12.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NavTabCircleActionButton(
    enabled: Boolean,
    onClick: () -> Unit,
    disabledBgAlpha: Float = 0.50f,
    disabledFgAlpha: Float = 0.45f,
    icon: @Composable (Color) -> Unit
) {
    val bg = if (enabled) m3SurfaceContainerHigh() else m3SurfaceContainerHigh().copy(alpha = disabledBgAlpha)
    val border = if (enabled) Color.Transparent else m3SubtleFill(0.14f)
    val fg = if (enabled) m3OnSurface() else m3OnSurfaceVariant().copy(alpha = disabledFgAlpha)
    TactileBox(
        onClick = { if (enabled) onClick() },
        enabled = enabled,
        pressedScale = 0.88f,
        modifier = Modifier
            .size(32.dp)
            .clip(CircleShape)
            .background(bg, CircleShape)
            .border(1.dp, border, CircleShape)
    ) {
        icon(fg)
    }
}
