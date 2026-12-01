package com.yuka.musicplayer.ui.dialogs.peq

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yuka.musicplayer.audio.peq.PeqConfiguration
import com.yuka.musicplayer.audio.peq.UserPeqPreset
import com.yuka.musicplayer.ui.theme.ModernSansFont
import com.yuka.musicplayer.ui.theme.m3OnSurfaceVariant
import com.yuka.musicplayer.ui.theme.m3SurfaceContainerLow

@Composable
internal fun ParametricEqTabContent(
    config: PeqConfiguration,
    userPresets: List<UserPeqPreset>,
    isEqEnabled: Boolean,
    sectionAlpha: Float,
    accent: Color,
    effectiveAccent: Color,
    disabledGrey: Color,
    onSurfaceColor: Color,
    subtleBorder: Color,
    subtleDivider: Color,
    onConfigChange: (PeqConfiguration) -> Unit,
    onSaveUserPreset: (name: String, overwriteId: String?) -> Unit,
    onDeleteUserPreset: (presetId: String) -> Unit,
    onImportPresetsText: (rawText: String) -> Int,
    onExportJsonFileRequest: (jsonContent: String, suggestedFileName: String) -> Unit,
    onImportJsonFileRequest: () -> Unit
) {
    var selectedBandIndex by remember { mutableIntStateOf(5) }
    var activeCard by remember { mutableStateOf(PeqActiveCard.NONE) }
    var presetNameInput by remember { mutableStateOf("") }

    LaunchedEffect(isEqEnabled) {
        if (!isEqEnabled) {
            activeCard = PeqActiveCard.NONE
        }
    }

    val activeUserPreset = remember(userPresets, config.selectedPresetId) {
        userPresets.find { it.id == config.selectedPresetId }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        PeqToolbarAndPresetsRow(
            config = config,
            userPresets = userPresets,
            isEqEnabled = isEqEnabled,
            sectionAlpha = sectionAlpha,
            accent = accent,
            effectiveAccent = effectiveAccent,
            disabledGrey = disabledGrey,
            onSurfaceColor = onSurfaceColor,
            subtleBorder = subtleBorder,
            activeCard = activeCard,
            onToggleCard = { target ->
                activeCard = if (activeCard == target) PeqActiveCard.NONE else target
                if (activeCard == PeqActiveCard.SAVE_PRESET && activeUserPreset != null) {
                    presetNameInput = activeUserPreset.name
                }
            },
            onResetFlat = {
                onConfigChange(
                    config.copy(
                        selectedPresetId = "flat",
                        preampDb = 0.0f,
                        bands = PeqConfiguration.createDefaultBands()
                    )
                )
            },
            onSelectUserPreset = { userPreset ->
                onConfigChange(
                    config.copy(
                        selectedPresetId = userPreset.id,
                        preampDb = userPreset.preampDb,
                        autoPreampEnabled = userPreset.autoPreampEnabled,
                        bands = userPreset.bands
                    )
                )
            }
        )

        AnimatedVisibility(
            visible = activeCard == PeqActiveCard.SAVE_PRESET && isEqEnabled,
            enter = fadeIn(tween(150)),
            exit = fadeOut(tween(110))
        ) {
            PeqSavePresetCard(
                accentColor = effectiveAccent,
                presetName = presetNameInput,
                activeUserPreset = activeUserPreset,
                onNameChange = { presetNameInput = it },
                onSaveNew = {
                    if (presetNameInput.isNotBlank()) {
                        onSaveUserPreset(presetNameInput.trim(), null)
                        presetNameInput = ""
                        activeCard = PeqActiveCard.NONE
                    }
                },
                onUpdateExisting = {
                    if (activeUserPreset != null) {
                        val targetName = if (presetNameInput.isNotBlank()) presetNameInput.trim() else activeUserPreset.name
                        onSaveUserPreset(targetName, activeUserPreset.id)
                        activeCard = PeqActiveCard.NONE
                    }
                },
                onDeleteExisting = {
                    if (activeUserPreset != null) {
                        onDeleteUserPreset(activeUserPreset.id)
                        presetNameInput = ""
                        activeCard = PeqActiveCard.NONE
                    }
                },
                onClose = { activeCard = PeqActiveCard.NONE }
            )
        }

        AnimatedVisibility(
            visible = activeCard == PeqActiveCard.EXPORT_IMPORT && isEqEnabled,
            enter = fadeIn(tween(150)),
            exit = fadeOut(tween(110))
        ) {
            PeqExportImportCard(
                accentColor = effectiveAccent,
                config = config,
                activeUserPreset = activeUserPreset,
                allUserPresets = userPresets,
                onImportText = { text ->
                    if (onImportPresetsText(text) > 0) {
                        activeCard = PeqActiveCard.NONE
                    }
                },
                onExportJsonFile = onExportJsonFileRequest,
                onImportJsonFile = {
                    onImportJsonFileRequest()
                    activeCard = PeqActiveCard.NONE
                },
                onClose = { activeCard = PeqActiveCard.NONE }
            )
        }

        AnimatedVisibility(
            visible = activeCard == PeqActiveCard.GUIDE && isEqEnabled,
            enter = fadeIn(tween(150)),
            exit = fadeOut(tween(110))
        ) {
            PeqTutorialGuideCard(
                accentColor = effectiveAccent,
                onClose = { activeCard = PeqActiveCard.NONE }
            )
        }

        PeqGraphAndPreampCard(
            config = config,
            isEqEnabled = isEqEnabled,
            sectionAlpha = sectionAlpha,
            accent = accent,
            effectiveAccent = effectiveAccent,
            disabledGrey = disabledGrey,
            onSurfaceColor = onSurfaceColor,
            subtleBorder = subtleBorder,
            subtleDivider = subtleDivider,
            selectedBandIndex = selectedBandIndex,
            onSelectBand = { selectedBandIndex = it },
            onConfigChange = onConfigChange
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer { alpha = sectionAlpha }
                .padding(horizontal = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "10-Band Faders",
                color = if (isEqEnabled) onSurfaceColor else disabledGrey,
                fontSize = 12.5.sp,
                fontFamily = ModernSansFont,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = "Double-tap fader to reset 0 dB",
                color = if (isEqEnabled) m3OnSurfaceVariant() else disabledGrey,
                fontSize = 10.5.sp,
                fontFamily = ModernSansFont
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer { alpha = sectionAlpha }
                .clip(RoundedCornerShape(16.dp))
                .background(m3SurfaceContainerLow())
                .border(0.8.dp, subtleBorder, RoundedCornerShape(16.dp))
                .padding(vertical = 12.dp, horizontal = 8.dp)
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            config.bands.forEachIndexed { idx, band ->
                PeqVerticalBandSlider(
                    band = band,
                    accentColor = accent,
                    isEnabled = isEqEnabled,
                    isSelected = selectedBandIndex == idx,
                    onSelect = { selectedBandIndex = idx },
                    onGainChange = { newGain ->
                        selectedBandIndex = idx
                        val updatedBands = config.bands.toMutableList()
                        updatedBands[idx] = band.copy(gainDb = newGain)
                        onConfigChange(
                            config.copy(
                                bands = updatedBands,
                                selectedPresetId = "custom"
                            )
                        )
                    }
                )
            }
        }

        val currentBand = config.bands.getOrNull(selectedBandIndex)
        if (currentBand != null) {
            PeqBandFineTuneInspector(
                band = currentBand,
                accentColor = accent,
                isEnabled = isEqEnabled,
                onBandChange = { updatedBand ->
                    val updatedBands = config.bands.toMutableList()
                    updatedBands[selectedBandIndex] = updatedBand
                    onConfigChange(
                        config.copy(
                            bands = updatedBands,
                            selectedPresetId = "custom"
                        )
                    )
                }
            )
        }

        Spacer(modifier = Modifier.height(16.dp))
    }
}
