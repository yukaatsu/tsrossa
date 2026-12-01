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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yuka.musicplayer.audio.compressor.CompressorConfig
import com.yuka.musicplayer.audio.compressor.CompressorPresets
import com.yuka.musicplayer.audio.compressor.CompressorUiHelper
import com.yuka.musicplayer.ui.theme.ModernSansFont
import com.yuka.musicplayer.ui.theme.OtoMonoFont
import com.yuka.musicplayer.ui.theme.m3OnSurface
import com.yuka.musicplayer.ui.theme.m3OnSurfaceVariant
import com.yuka.musicplayer.ui.theme.m3SurfaceContainerHigh
import com.yuka.musicplayer.ui.theme.m3SurfaceContainerLow
import java.util.Locale

@Composable
internal fun CompressorAdvancedControlsPanel(
    config: CompressorConfig,
    isEnabled: Boolean,
    effectiveAccent: Color,
    onAccent: Color,
    onSurfaceColor: Color,
    onSurfaceVar: Color,
    subtleBorder: Color,
    effectiveUpMax: Float,
    effectiveFloorMax: Float,
    lastActiveHpfHz: Float,
    onLastActiveHpfHzChange: (Float) -> Unit,
    onConfigChange: (CompressorConfig) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(m3SurfaceContainerLow())
            .border(1.dp, subtleBorder, RoundedCornerShape(14.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        CompressorParamSlider(
            label = "Downward Ratio",
            valueText = String.format(Locale.US, "%.1f : 1", config.downRatio),
            value = config.downRatio,
            valueRange = 1f..20f,
            enabled = isEnabled,
            accent = effectiveAccent,
            onValueChange = { onConfigChange(config.copy(downRatio = it, selectedPresetId = CompressorPresets.CUSTOM_ID).clamped()) }
        )
        CompressorParamSlider(
            label = "Upward Threshold",
            valueText = String.format(Locale.US, "%.1f dBFS (%.1f:1)", config.upThresholdDb, config.upRatio),
            value = config.upThresholdDb,
            valueRange = CompressorUiHelper.MIN_UP_THRESHOLD_DB..effectiveUpMax,
            helperText = String.format(Locale.US, "Effective range: -54 .. %.1f dBFS (≤ Peak Threshold)", effectiveUpMax),
            enabled = isEnabled,
            accent = effectiveAccent,
            onValueChange = { onConfigChange(config.copy(upThresholdDb = it, selectedPresetId = CompressorPresets.CUSTOM_ID).clamped()) }
        )
        CompressorParamSlider(
            label = "Upward Ratio",
            valueText = String.format(Locale.US, "%.1f : 1", config.upRatio),
            value = config.upRatio,
            valueRange = 1f..10f,
            enabled = isEnabled,
            accent = effectiveAccent,
            onValueChange = { onConfigChange(config.copy(upRatio = it, selectedPresetId = CompressorPresets.CUSTOM_ID).clamped()) }
        )
        CompressorParamSlider(
            label = "Noise-Floor Gate",
            valueText = String.format(Locale.US, "%.0f dBFS", config.floorThresholdDb),
            value = config.floorThresholdDb,
            valueRange = CompressorUiHelper.MIN_FLOOR_THRESHOLD_DB..effectiveFloorMax,
            helperText = String.format(Locale.US, "Effective range: -80 .. %.0f dBFS (≤ Upward − 6 dB)", effectiveFloorMax),
            enabled = isEnabled,
            accent = effectiveAccent,
            onValueChange = { onConfigChange(config.copy(floorThresholdDb = it, selectedPresetId = CompressorPresets.CUSTOM_ID).clamped()) }
        )
        CompressorParamSlider(
            label = "Soft Knee",
            valueText = String.format(Locale.US, "%.1f dB", config.kneeDb),
            value = config.kneeDb,
            valueRange = 0f..12f,
            enabled = isEnabled,
            accent = effectiveAccent,
            onValueChange = { onConfigChange(config.copy(kneeDb = it, selectedPresetId = CompressorPresets.CUSTOM_ID).clamped()) }
        )
        CompressorParamSlider(
            label = "Attack",
            valueText = String.format(Locale.US, "%.1f ms", config.attackMs),
            value = config.attackMs,
            valueRange = 0.5f..100f,
            enabled = isEnabled,
            accent = effectiveAccent,
            onValueChange = { onConfigChange(config.copy(attackMs = it, selectedPresetId = CompressorPresets.CUSTOM_ID).clamped()) }
        )
        CompressorParamSlider(
            label = "Release",
            valueText = String.format(Locale.US, "%.0f ms", config.releaseMs),
            value = config.releaseMs,
            valueRange = 20f..1000f,
            enabled = isEnabled,
            accent = effectiveAccent,
            onValueChange = { onConfigChange(config.copy(releaseMs = it, selectedPresetId = CompressorPresets.CUSTOM_ID).clamped()) }
        )

        val isHpfOn = CompressorUiHelper.isSidechainHpfEnabled(config.sidechainHpfHz)
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Sidechain HPF (Bass Shield)",
                        color = m3OnSurface(),
                        fontSize = 11.5.sp,
                        fontFamily = ModernSansFont,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = if (isHpfOn) {
                            "Shields deep sub-bass (${config.sidechainHpfHz.toInt()} Hz, 20–250 Hz)"
                        } else {
                            "Disabled (full-band detector)"
                        },
                        color = m3OnSurfaceVariant(),
                        fontSize = 9.5.sp,
                        fontFamily = ModernSansFont
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = if (isHpfOn) String.format(Locale.US, "%.0f Hz", config.sidechainHpfHz) else "OFF",
                        color = if (isHpfOn) effectiveAccent else onSurfaceVar,
                        fontSize = 11.sp,
                        fontFamily = OtoMonoFont,
                        fontWeight = FontWeight.Bold
                    )
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (isHpfOn) effectiveAccent else m3SurfaceContainerHigh())
                            .clickable(enabled = isEnabled) {
                                onConfigChange(
                                    CompressorUiHelper.toggleSidechainHpf(
                                        config = config,
                                        enable = !isHpfOn,
                                        lastActiveHpfHz = lastActiveHpfHz
                                    )
                                )
                            }
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = if (isHpfOn) "ON" else "OFF",
                            color = if (isHpfOn) onAccent else onSurfaceColor,
                            fontSize = 10.5.sp,
                            fontFamily = OtoMonoFont,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            AnimatedVisibility(
                visible = isHpfOn && isEnabled,
                enter = fadeIn(tween(150)),
                exit = fadeOut(tween(110))
            ) {
                Slider(
                    value = config.sidechainHpfHz.coerceIn(
                        CompressorUiHelper.MIN_SIDECHAIN_HPF_HZ,
                        CompressorUiHelper.MAX_SIDECHAIN_HPF_HZ
                    ),
                    onValueChange = { newHz ->
                        onLastActiveHpfHzChange(newHz)
                        onConfigChange(
                            config.copy(
                                sidechainHpfHz = newHz,
                                selectedPresetId = CompressorPresets.CUSTOM_ID
                            ).clamped()
                        )
                    },
                    valueRange = CompressorUiHelper.MIN_SIDECHAIN_HPF_HZ..CompressorUiHelper.MAX_SIDECHAIN_HPF_HZ,
                    enabled = isEnabled,
                    colors = SliderDefaults.colors(
                        thumbColor = effectiveAccent,
                        activeTrackColor = effectiveAccent,
                        inactiveTrackColor = m3SurfaceContainerHigh()
                    )
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Detector Mode",
                color = onSurfaceColor,
                fontSize = 11.5.sp,
                fontFamily = ModernSansFont,
                fontWeight = FontWeight.Medium
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(true to "RMS (Warm)", false to "Peak (Fast)").forEach { (isRms, label) ->
                    val selected = config.useRmsDetector == isRms
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (selected) effectiveAccent else m3SurfaceContainerHigh())
                            .clickable(enabled = isEnabled) {
                                onConfigChange(config.copy(useRmsDetector = isRms, selectedPresetId = CompressorPresets.CUSTOM_ID).clamped())
                            }
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = label,
                            color = if (selected) onAccent else onSurfaceColor,
                            fontSize = 10.5.sp,
                            fontFamily = OtoMonoFont,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun CompressorParamSlider(
    label: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    helperText: String? = null,
    enabled: Boolean,
    accent: Color,
    onValueChange: (Float) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                color = m3OnSurface(),
                fontSize = 11.5.sp,
                fontFamily = ModernSansFont,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = valueText,
                color = accent,
                fontSize = 11.sp,
                fontFamily = OtoMonoFont,
                fontWeight = FontWeight.Bold
            )
        }
        if (helperText != null) {
            Text(
                text = helperText,
                color = m3OnSurfaceVariant(),
                fontSize = 9.5.sp,
                fontFamily = ModernSansFont
            )
        }
        Slider(
            value = value.coerceIn(valueRange.start, valueRange.endInclusive),
            onValueChange = onValueChange,
            valueRange = valueRange,
            enabled = enabled,
            colors = SliderDefaults.colors(
                thumbColor = accent,
                activeTrackColor = accent,
                inactiveTrackColor = m3SurfaceContainerHigh()
            )
        )
    }
}
