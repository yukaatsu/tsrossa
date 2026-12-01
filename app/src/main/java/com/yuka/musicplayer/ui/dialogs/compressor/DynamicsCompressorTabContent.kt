package com.yuka.musicplayer.ui.dialogs.compressor

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yuka.musicplayer.audio.compressor.CompressorConfig
import com.yuka.musicplayer.audio.compressor.CompressorEvaluator
import com.yuka.musicplayer.audio.compressor.CompressorPresets
import com.yuka.musicplayer.audio.compressor.CompressorUiHelper
import com.yuka.musicplayer.audio.compressor.SavedCustomCompressorProfile
import com.yuka.musicplayer.ui.components.glyphs.GlyphFloppyDisk
import com.yuka.musicplayer.ui.components.glyphs.GlyphRefresh
import com.yuka.musicplayer.ui.theme.LocalAccentColor
import com.yuka.musicplayer.ui.theme.LocalIsDarkTheme
import com.yuka.musicplayer.ui.theme.ModernSansFont
import com.yuka.musicplayer.ui.theme.OtoMonoFont
import com.yuka.musicplayer.ui.theme.OtoRadii
import com.yuka.musicplayer.ui.theme.m3OnSurface
import com.yuka.musicplayer.ui.theme.m3OnSurfaceVariant
import com.yuka.musicplayer.ui.theme.m3SurfaceContainerHigh
import com.yuka.musicplayer.ui.theme.m3SurfaceContainerLow
import com.yuka.musicplayer.ui.theme.resolveOnAccentColor
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.util.Locale

@Composable
fun DynamicsCompressorTabContent(
    config: CompressorConfig,
    gainDbFlow: StateFlow<Float> = remember { MutableStateFlow(0.0f) },
    savedCustomProfile: SavedCustomCompressorProfile? = null,
    onConfigChange: (CompressorConfig) -> Unit,
    onSaveCustomProfile: (name: String) -> Unit = {},
    onDeleteCustomProfile: () -> Unit = {}
) {
    val accent = LocalAccentColor.current
    val onAccent = resolveOnAccentColor(accent)
    val isDark = LocalIsDarkTheme.current
    val onSurfaceColor = m3OnSurface()
    val onSurfaceVar = m3OnSurfaceVariant()
    val isEnabled = config.enabled
    val disabledGrey = onSurfaceVar.copy(alpha = 0.42f)
    val effectiveAccent = if (isEnabled) accent else disabledGrey
    val sectionAlpha = if (isEnabled) 1.0f else 0.50f
    val subtleBorder = onSurfaceColor.copy(alpha = if (isDark) 0.08f else 0.14f)

    var showAdvanced by remember { mutableStateOf(false) }
    var showSaveCustomCard by remember { mutableStateOf(false) }
    var customNameInput by remember(savedCustomProfile?.name) {
        mutableStateOf(savedCustomProfile?.name ?: "Custom")
    }
    var lastActiveHpfHz by remember {
        mutableFloatStateOf(CompressorUiHelper.resolveRestoredHpfHz(config.sidechainHpfHz))
    }

    LaunchedEffect(config.sidechainHpfHz) {
        if (CompressorUiHelper.isSidechainHpfEnabled(config.sidechainHpfHz)) {
            lastActiveHpfHz = CompressorUiHelper.resolveRestoredHpfHz(config.sidechainHpfHz)
        }
    }

    LaunchedEffect(isEnabled) {
        if (!isEnabled) {
            showSaveCustomCard = false
        }
    }

    val isCustomSelected = config.selectedPresetId == CompressorPresets.CUSTOM_ID
    val hasSavedCustom = savedCustomProfile != null
    val isCustomDirty = isCustomSelected && (
        savedCustomProfile == null || !config.matchesAcoustics(savedCustomProfile.config)
    )

    val curvePoints = remember(
        config.downThresholdDb,
        config.downRatio,
        config.upThresholdDb,
        config.upRatio,
        config.maxUpwardBoostDb,
        config.floorThresholdDb,
        config.kneeDb,
        config.makeupGainDb
    ) {
        CompressorEvaluator.evaluateTransferCurve(config)
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(OtoRadii.GroupedOuter))
                .background(m3SurfaceContainerLow())
                .border(1.dp, subtleBorder, RoundedCornerShape(OtoRadii.GroupedOuter))
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (isEnabled) "DUAL-SLOPE DYNAMICS ON" else "DYNAMICS BYPASSED",
                    color = if (isEnabled) accent else onSurfaceColor,
                    fontSize = 11.5.sp,
                    fontFamily = OtoMonoFont,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Stereo-Linked • Downward + Floor-Gated Upward",
                    color = onSurfaceVar,
                    fontSize = 11.sp,
                    fontFamily = ModernSansFont,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Switch(
                checked = isEnabled,
                onCheckedChange = { checked -> onConfigChange(config.copy(enabled = checked)) },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = onAccent,
                    checkedTrackColor = accent,
                    checkedBorderColor = accent,
                    uncheckedThumbColor = onSurfaceColor.copy(alpha = 0.85f),
                    uncheckedTrackColor = m3SurfaceContainerHigh(),
                    uncheckedBorderColor = onSurfaceColor.copy(alpha = 0.28f)
                )
            )
        }

        CompressorPresetGridSection(
            config = config,
            isEnabled = isEnabled,
            sectionAlpha = sectionAlpha,
            accent = accent,
            effectiveAccent = effectiveAccent,
            disabledGrey = disabledGrey,
            onSurfaceColor = onSurfaceColor,
            onSurfaceVar = onSurfaceVar,
            subtleBorder = subtleBorder,
            savedCustomProfile = savedCustomProfile,
            isCustomSelected = isCustomSelected,
            hasSavedCustom = hasSavedCustom,
            isCustomDirty = isCustomDirty,
            gainDbFlow = gainDbFlow,
            onConfigChange = onConfigChange,
            onShowSaveCustomCard = { showSaveCustomCard = true }
        )

        CompressorTransferCurveCard(
            curvePoints = curvePoints,
            floorThresholdDb = config.floorThresholdDb,
            downThresholdDb = config.downThresholdDb,
            upThresholdDb = config.upThresholdDb,
            sectionAlpha = sectionAlpha,
            subtleBorder = subtleBorder,
            effectiveAccent = effectiveAccent,
            onSurfaceColor = onSurfaceColor,
            onSurfaceVar = onSurfaceVar
        )

        val effectiveUpMax = CompressorUiHelper.effectiveUpThresholdMax(config.downThresholdDb)
        val effectiveFloorMax = CompressorUiHelper.effectiveFloorThresholdMax(config.upThresholdDb)

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer { alpha = sectionAlpha }
                .clip(RoundedCornerShape(14.dp))
                .background(m3SurfaceContainerLow())
                .border(1.dp, subtleBorder, RoundedCornerShape(14.dp))
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            CompressorParamSlider(
                label = "Peak Control Threshold",
                valueText = String.format(Locale.US, "%.1f dBFS (%.1f:1)", config.downThresholdDb, config.downRatio),
                value = config.downThresholdDb,
                valueRange = CompressorUiHelper.MIN_DOWN_THRESHOLD_DB..CompressorUiHelper.MAX_DOWN_THRESHOLD_DB,
                helperText = if (config.downThresholdDb <= config.upThresholdDb + 0.5f) {
                    "Pulling lower also lowers Upward & Gate to keep threshold order"
                } else null,
                enabled = isEnabled,
                accent = effectiveAccent,
                onValueChange = { newVal ->
                    onConfigChange(config.copy(downThresholdDb = newVal, selectedPresetId = CompressorPresets.CUSTOM_ID).clamped())
                }
            )
            CompressorParamSlider(
                label = "Upward Detail Max Boost",
                valueText = String.format(Locale.US, "+%.1f dB", config.maxUpwardBoostDb),
                value = config.maxUpwardBoostDb,
                valueRange = 0f..12f,
                enabled = isEnabled,
                accent = effectiveAccent,
                onValueChange = { newVal ->
                    onConfigChange(config.copy(maxUpwardBoostDb = newVal, selectedPresetId = CompressorPresets.CUSTOM_ID).clamped())
                }
            )
            CompressorParamSlider(
                label = "Output Makeup Gain",
                valueText = String.format(Locale.US, "%+.1f dB", config.makeupGainDb),
                value = config.makeupGainDb,
                valueRange = -6f..12f,
                enabled = isEnabled,
                accent = effectiveAccent,
                onValueChange = { newVal ->
                    onConfigChange(config.copy(makeupGainDb = newVal, selectedPresetId = CompressorPresets.CUSTOM_ID).clamped())
                }
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer { alpha = sectionAlpha },
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val saveChipActive = showSaveCustomCard || isCustomDirty
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(
                        if (saveChipActive && isEnabled) effectiveAccent.copy(alpha = 0.16f)
                        else m3SurfaceContainerLow()
                    )
                    .border(
                        width = if (saveChipActive && isEnabled) 1.3.dp else 1.dp,
                        color = if (saveChipActive && isEnabled) effectiveAccent else subtleBorder,
                        shape = RoundedCornerShape(10.dp)
                    )
                    .clickable(enabled = isEnabled) { showSaveCustomCard = !showSaveCustomCard }
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                GlyphFloppyDisk(
                    color = if (saveChipActive && isEnabled) effectiveAccent else onSurfaceColor,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = if (showSaveCustomCard) "Close Save" else "Save Custom",
                    color = if (saveChipActive && isEnabled) effectiveAccent else onSurfaceColor,
                    fontSize = 11.5.sp,
                    fontFamily = ModernSansFont,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(m3SurfaceContainerLow())
                    .border(1.dp, subtleBorder, RoundedCornerShape(10.dp))
                    .clickable(enabled = isEnabled) {
                        onConfigChange(CompressorPresets.BALANCED_DYNAMICS.config.copy(enabled = config.enabled))
                    }
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                GlyphRefresh(color = effectiveAccent, modifier = Modifier.size(14.dp))
                Text(
                    text = "Reset Balanced",
                    color = onSurfaceColor,
                    fontSize = 11.5.sp,
                    fontFamily = ModernSansFont,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        AnimatedVisibility(
            visible = showSaveCustomCard && isEnabled,
            enter = fadeIn(tween(150)),
            exit = fadeOut(tween(110))
        ) {
            CompressorCustomSaveCard(
                accentColor = effectiveAccent,
                onAccentColor = onAccent,
                customName = customNameInput,
                hasSavedCustom = hasSavedCustom,
                isCustomDirty = isCustomDirty,
                onNameChange = { customNameInput = it },
                onSave = {
                    val targetName = customNameInput.trim().ifBlank { "Custom" }
                    onSaveCustomProfile(targetName)
                    showSaveCustomCard = false
                },
                onRevertSaved = {
                    if (savedCustomProfile != null) {
                        onConfigChange(
                            savedCustomProfile.config.copy(
                                enabled = config.enabled,
                                selectedPresetId = CompressorPresets.CUSTOM_ID
                            )
                        )
                        customNameInput = savedCustomProfile.name
                        showSaveCustomCard = false
                    }
                },
                onClearSaved = {
                    onDeleteCustomProfile()
                    customNameInput = "Custom"
                    showSaveCustomCard = false
                },
                onClose = { showSaveCustomCard = false }
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer { alpha = sectionAlpha }
                .clip(RoundedCornerShape(10.dp))
                .background(m3SurfaceContainerLow())
                .border(1.dp, subtleBorder, RoundedCornerShape(10.dp))
                .clickable(enabled = isEnabled) { showAdvanced = !showAdvanced }
                .padding(horizontal = 12.dp, vertical = 9.dp)
        ) {
            Text(
                text = if (showAdvanced) "Hide Advanced Parameters" else "Advanced Timing & Sidechain",
                color = onSurfaceColor,
                fontSize = 11.5.sp,
                fontFamily = ModernSansFont,
                fontWeight = FontWeight.SemiBold
            )
        }

        AnimatedVisibility(
            visible = showAdvanced && isEnabled,
            enter = fadeIn(tween(150)),
            exit = fadeOut(tween(110))
        ) {
            CompressorAdvancedControlsPanel(
                config = config,
                isEnabled = isEnabled,
                effectiveAccent = effectiveAccent,
                onAccent = onAccent,
                onSurfaceColor = onSurfaceColor,
                onSurfaceVar = onSurfaceVar,
                subtleBorder = subtleBorder,
                effectiveUpMax = effectiveUpMax,
                effectiveFloorMax = effectiveFloorMax,
                lastActiveHpfHz = lastActiveHpfHz,
                onLastActiveHpfHzChange = { lastActiveHpfHz = it },
                onConfigChange = onConfigChange
            )
        }

        Spacer(modifier = Modifier.height(12.dp))
    }
}
