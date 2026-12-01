package com.yuka.musicplayer.ui.dialogs.compressor

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import com.yuka.musicplayer.audio.compressor.CompressorConfig
import com.yuka.musicplayer.audio.compressor.CompressorPreset
import com.yuka.musicplayer.audio.compressor.CompressorPresets
import com.yuka.musicplayer.audio.compressor.SavedCustomCompressorProfile
import com.yuka.musicplayer.ui.components.glyphs.GlyphBookmark
import com.yuka.musicplayer.ui.theme.ModernSansFont
import com.yuka.musicplayer.ui.theme.OtoMonoFont
import com.yuka.musicplayer.ui.theme.m3SurfaceContainerLow
import kotlinx.coroutines.flow.StateFlow

@Composable
internal fun CompressorPresetGridSection(
    config: CompressorConfig,
    isEnabled: Boolean,
    sectionAlpha: Float,
    accent: Color,
    effectiveAccent: Color,
    disabledGrey: Color,
    onSurfaceColor: Color,
    onSurfaceVar: Color,
    subtleBorder: Color,
    savedCustomProfile: SavedCustomCompressorProfile?,
    isCustomSelected: Boolean,
    hasSavedCustom: Boolean,
    isCustomDirty: Boolean,
    gainDbFlow: StateFlow<Float>,
    onConfigChange: (CompressorConfig) -> Unit,
    onShowSaveCustomCard: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer { alpha = sectionAlpha },
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "DYNAMICS PRESETS",
                color = onSurfaceVar,
                fontSize = 10.5.sp,
                fontFamily = OtoMonoFont,
                fontWeight = FontWeight.Bold
            )

            CompressorLiveGainBadge(
                isEnabled = isEnabled,
                gainDbFlow = gainDbFlow,
                accent = accent,
                disabledGrey = disabledGrey
            )
        }

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CompressorPresetGridCard(
                    preset = CompressorPresets.NIGHT_MODE,
                    isSelected = config.selectedPresetId == CompressorPresets.NIGHT_MODE.id,
                    effectiveAccent = effectiveAccent,
                    onSurfaceColor = onSurfaceColor,
                    onSurfaceVar = onSurfaceVar,
                    subtleBorder = subtleBorder,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        onConfigChange(CompressorPresets.NIGHT_MODE.config.copy(enabled = true))
                    }
                )
                CompressorPresetGridCard(
                    preset = CompressorPresets.LOW_VOLUME_DETAIL,
                    isSelected = config.selectedPresetId == CompressorPresets.LOW_VOLUME_DETAIL.id,
                    effectiveAccent = effectiveAccent,
                    onSurfaceColor = onSurfaceColor,
                    onSurfaceVar = onSurfaceVar,
                    subtleBorder = subtleBorder,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        onConfigChange(CompressorPresets.LOW_VOLUME_DETAIL.config.copy(enabled = true))
                    }
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CompressorPresetGridCard(
                    preset = CompressorPresets.BALANCED_DYNAMICS,
                    isSelected = config.selectedPresetId == CompressorPresets.BALANCED_DYNAMICS.id,
                    effectiveAccent = effectiveAccent,
                    onSurfaceColor = onSurfaceColor,
                    onSurfaceVar = onSurfaceVar,
                    subtleBorder = subtleBorder,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        onConfigChange(CompressorPresets.BALANCED_DYNAMICS.config.copy(enabled = true))
                    }
                )

                val (badgeText, badgeColor) = when {
                    isCustomDirty -> "MODIFIED" to Color(0xFFFFB74D)
                    hasSavedCustom -> "SAVED" to Color(0xFF00E676)
                    else -> "PERSONAL" to onSurfaceVar
                }
                val customSubtitle = when {
                    isCustomDirty -> "Tap Save Custom to keep changes"
                    hasSavedCustom -> "Saved personal tuning"
                    else -> "Customize sliders & save privately"
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 68.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            if (isCustomSelected) effectiveAccent.copy(alpha = 0.16f)
                            else m3SurfaceContainerLow()
                        )
                        .border(
                            width = if (isCustomSelected) 1.5.dp else 1.dp,
                            color = if (isCustomSelected) effectiveAccent else subtleBorder,
                            shape = RoundedCornerShape(12.dp)
                        )
                        .clickable {
                            if (savedCustomProfile != null) {
                                onConfigChange(
                                    savedCustomProfile.config.copy(
                                        enabled = true,
                                        selectedPresetId = CompressorPresets.CUSTOM_ID
                                    )
                                )
                            } else {
                                onConfigChange(
                                    config.copy(
                                        enabled = true,
                                        selectedPresetId = CompressorPresets.CUSTOM_ID
                                    )
                                )
                                onShowSaveCustomCard()
                            }
                        }
                        .padding(horizontal = 10.dp, vertical = 9.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        GlyphBookmark(
                            color = if (isCustomSelected) effectiveAccent else onSurfaceVar,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = savedCustomProfile?.name ?: "Custom",
                            color = if (isCustomSelected) effectiveAccent else onSurfaceColor,
                            fontSize = 12.sp,
                            fontFamily = ModernSansFont,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = badgeText,
                            color = badgeColor,
                            fontSize = 8.5.sp,
                            fontFamily = OtoMonoFont,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = customSubtitle,
                        color = onSurfaceVar,
                        fontSize = 10.sp,
                        fontFamily = ModernSansFont,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun CompressorPresetGridCard(
    preset: CompressorPreset,
    isSelected: Boolean,
    effectiveAccent: Color,
    onSurfaceColor: Color,
    onSurfaceVar: Color,
    subtleBorder: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Column(
        modifier = modifier
            .heightIn(min = 68.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(
                if (isSelected) effectiveAccent.copy(alpha = 0.16f)
                else m3SurfaceContainerLow()
            )
            .border(
                width = if (isSelected) 1.5.dp else 1.dp,
                color = if (isSelected) effectiveAccent else subtleBorder,
                shape = RoundedCornerShape(12.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 9.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = preset.name,
            color = if (isSelected) effectiveAccent else onSurfaceColor,
            fontSize = 12.sp,
            fontFamily = ModernSansFont,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = preset.subtitle,
            color = onSurfaceVar,
            fontSize = 10.sp,
            fontFamily = ModernSansFont,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}
