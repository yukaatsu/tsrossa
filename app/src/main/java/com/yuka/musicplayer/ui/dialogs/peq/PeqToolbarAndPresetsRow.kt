package com.yuka.musicplayer.ui.dialogs.peq

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yuka.musicplayer.audio.peq.PeqConfiguration
import com.yuka.musicplayer.audio.peq.UserPeqPreset
import com.yuka.musicplayer.ui.components.glyphs.GlyphBookmark
import com.yuka.musicplayer.ui.components.glyphs.GlyphClose
import com.yuka.musicplayer.ui.components.glyphs.GlyphFloppyDisk
import com.yuka.musicplayer.ui.components.glyphs.GlyphQuestion
import com.yuka.musicplayer.ui.components.glyphs.GlyphRefresh
import com.yuka.musicplayer.ui.components.glyphs.GlyphShareNetwork
import com.yuka.musicplayer.ui.theme.ModernSansFont
import com.yuka.musicplayer.ui.theme.m3SurfaceContainerLow

internal enum class PeqActiveCard {
    NONE,
    SAVE_PRESET,
    EXPORT_IMPORT,
    GUIDE
}

@Composable
internal fun PeqToolbarAndPresetsRow(
    config: PeqConfiguration,
    userPresets: List<UserPeqPreset>,
    isEqEnabled: Boolean,
    sectionAlpha: Float,
    accent: Color,
    effectiveAccent: Color,
    disabledGrey: Color,
    onSurfaceColor: Color,
    subtleBorder: Color,
    activeCard: PeqActiveCard,
    onToggleCard: (PeqActiveCard) -> Unit,
    onResetFlat: () -> Unit,
    onSelectUserPreset: (UserPeqPreset) -> Unit
) {
    val showSavePresetCard = activeCard == PeqActiveCard.SAVE_PRESET
    val showExportImportCard = activeCard == PeqActiveCard.EXPORT_IMPORT
    val showGuideCard = activeCard == PeqActiveCard.GUIDE

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer { alpha = sectionAlpha }
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        PeqToolbarActionChip(
            label = if (showSavePresetCard) "Close" else "Save",
            isActive = showSavePresetCard,
            enabled = isEqEnabled,
            accentColor = effectiveAccent,
            onClick = { onToggleCard(PeqActiveCard.SAVE_PRESET) }
        ) { tint ->
            if (showSavePresetCard) {
                GlyphClose(color = tint, modifier = Modifier.size(15.dp))
            } else {
                GlyphFloppyDisk(color = tint, modifier = Modifier.size(16.dp))
            }
        }

        PeqToolbarActionChip(
            label = if (showExportImportCard) "Close" else "Export / Import",
            isActive = showExportImportCard,
            enabled = isEqEnabled,
            accentColor = effectiveAccent,
            onClick = { onToggleCard(PeqActiveCard.EXPORT_IMPORT) }
        ) { tint ->
            if (showExportImportCard) {
                GlyphClose(color = tint, modifier = Modifier.size(15.dp))
            } else {
                GlyphShareNetwork(color = tint, modifier = Modifier.size(16.dp))
            }
        }

        PeqToolbarActionChip(
            label = "Reset Flat",
            isActive = false,
            enabled = isEqEnabled,
            accentColor = effectiveAccent,
            subtle = true,
            onClick = onResetFlat
        ) { tint ->
            GlyphRefresh(color = tint, modifier = Modifier.size(15.dp))
        }

        PeqToolbarActionChip(
            label = if (showGuideCard) "Close" else "Guide",
            isActive = showGuideCard,
            enabled = isEqEnabled,
            accentColor = effectiveAccent,
            subtle = !showGuideCard,
            onClick = { onToggleCard(PeqActiveCard.GUIDE) }
        ) { tint ->
            if (showGuideCard) {
                GlyphClose(color = tint, modifier = Modifier.size(15.dp))
            } else {
                GlyphQuestion(color = tint, modifier = Modifier.size(16.dp))
            }
        }
    }

    if (userPresets.isNotEmpty()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer { alpha = sectionAlpha }
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            userPresets.forEach { userPreset ->
                val isSelected = config.selectedPresetId == userPreset.id
                val contentTint = when {
                    isSelected -> effectiveAccent
                    isEqEnabled -> onSurfaceColor
                    else -> disabledGrey
                }
                Row(
                    modifier = Modifier
                        .heightIn(min = 40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            if (isSelected) {
                                if (isEqEnabled) accent.copy(alpha = 0.20f)
                                else disabledGrey.copy(alpha = 0.14f)
                            } else {
                                m3SurfaceContainerLow()
                            }
                        )
                        .border(
                            width = 1.dp,
                            color = if (isSelected) effectiveAccent else subtleBorder,
                            shape = RoundedCornerShape(12.dp)
                        )
                        .clickable(enabled = isEqEnabled) {
                            onSelectUserPreset(userPreset)
                        }
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    GlyphBookmark(
                        color = contentTint,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = userPreset.name,
                        color = contentTint,
                        fontSize = 12.5.sp,
                        fontFamily = ModernSansFont,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
