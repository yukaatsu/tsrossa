package com.yuka.musicplayer.ui.dialogs.peq

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yuka.musicplayer.audio.peq.PeqConfiguration
import com.yuka.musicplayer.audio.peq.UserPeqPreset
import com.yuka.musicplayer.audio.compressor.CompressorConfig
import com.yuka.musicplayer.audio.compressor.SavedCustomCompressorProfile
import com.yuka.musicplayer.ui.components.CyberBottomSheet
import com.yuka.musicplayer.ui.components.glyphs.GlyphEqualizer
import com.yuka.musicplayer.ui.components.OtoSegmentedPillRow
import com.yuka.musicplayer.ui.dialogs.compressor.DynamicsCompressorTabContent
import com.yuka.musicplayer.ui.theme.LocalAccentColor
import com.yuka.musicplayer.ui.theme.ModernSansFont
import com.yuka.musicplayer.ui.theme.OtoMonoFont
import com.yuka.musicplayer.ui.theme.OtoMotion
import com.yuka.musicplayer.ui.theme.m3OnSurface
import com.yuka.musicplayer.ui.theme.m3OnSurfaceVariant
import com.yuka.musicplayer.ui.theme.m3SurfaceContainerHigh
import com.yuka.musicplayer.ui.theme.resolveOnAccentColor
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

@Composable
fun ParametricEqModalSheet(
    visible: Boolean,
    config: PeqConfiguration,
    userPresets: List<UserPeqPreset> = emptyList(),
    compressorConfig: CompressorConfig = CompressorConfig(),
    savedCustomCompressorProfile: SavedCustomCompressorProfile? = null,
    compressorGainDbFlow: StateFlow<Float> = remember { MutableStateFlow(0.0f) },
    onConfigChange: (PeqConfiguration) -> Unit,
    onCompressorConfigChange: (CompressorConfig) -> Unit = {},
    onSaveCustomCompressorProfile: (String) -> Unit = {},
    onDeleteCustomCompressorProfile: () -> Unit = {},
    onSaveUserPreset: (name: String, overwriteId: String?) -> Unit = { _, _ -> },
    onDeleteUserPreset: (presetId: String) -> Unit = {},
    onImportPresetsText: (rawText: String) -> Int = { 0 },
    onExportJsonFileRequest: (jsonContent: String, suggestedFileName: String) -> Unit = { _, _ -> },
    onImportJsonFileRequest: () -> Unit = {},
    onDismissRequest: () -> Unit
) {
    CyberBottomSheet(
        visible = visible,
        onDismissRequest = onDismissRequest,
        maxHeightFraction = 0.90f
    ) {
        val accent = LocalAccentColor.current
        val onAccent = resolveOnAccentColor(accent)
        val isDark = com.yuka.musicplayer.ui.theme.LocalIsDarkTheme.current
        val onSurfaceColor = m3OnSurface()
        val isEqEnabled = config.enabled
        val isAnyDspActive = config.enabled || compressorConfig.enabled
        val disabledGrey = m3OnSurfaceVariant().copy(alpha = 0.42f)
        val effectiveAccent = if (isEqEnabled) accent else disabledGrey
        val sectionAlpha = if (isEqEnabled) 1.0f else 0.50f
        val subtleBorder = onSurfaceColor.copy(alpha = if (isDark) 0.08f else 0.14f)
        val subtleDivider = onSurfaceColor.copy(alpha = if (isDark) 0.08f else 0.12f)

        var selectedStudioTab by remember { mutableIntStateOf(0) }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 6.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        GlyphEqualizer(
                            color = if (isAnyDspActive) accent else disabledGrey,
                            modifier = Modifier.size(22.dp)
                        )
                        Text(
                            text = "Audio DSP Studio",
                            color = onSurfaceColor,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = ModernSansFont
                        )
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = when {
                            config.enabled && compressorConfig.enabled -> "ACTIVE • PEQ + DYNAMICS • 64-BIT DSP"
                            config.enabled -> "ACTIVE • 64-BIT PEQ • ZERO OS RESAMPLING"
                            compressorConfig.enabled -> "ACTIVE • 64-BIT DYNAMICS • ZERO-CLIP"
                            else -> "BYPASSED • 100% BIT-PERFECT DIRECT USB"
                        },
                        color = if (isAnyDspActive) accent else disabledGrey,
                        fontSize = 10.5.sp,
                        fontFamily = OtoMonoFont,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                if (selectedStudioTab == 0) {
                    Switch(
                        checked = config.enabled,
                        onCheckedChange = { isEnabled -> onConfigChange(config.copy(enabled = isEnabled)) },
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
            }

            OtoSegmentedPillRow(
                options = listOf(
                    if (config.enabled) "Parametric EQ • ON" else "Parametric EQ",
                    if (compressorConfig.enabled) "Dynamics • ON" else "Dynamics"
                ),
                selectedIndex = selectedStudioTab,
                onSelect = { selectedStudioTab = it }
            )

            AnimatedContent(
                targetState = selectedStudioTab,
                transitionSpec = {
                    OtoMotion.drilldownTransition(forward = targetState > initialState)
                },
                label = "audioDspStudioTabTransition"
            ) { activeStudioTab ->
                if (activeStudioTab == 1) {
                    DynamicsCompressorTabContent(
                        config = compressorConfig,
                        gainDbFlow = compressorGainDbFlow,
                        savedCustomProfile = savedCustomCompressorProfile,
                        onConfigChange = onCompressorConfigChange,
                        onSaveCustomProfile = onSaveCustomCompressorProfile,
                        onDeleteCustomProfile = onDeleteCustomCompressorProfile
                    )
                } else {
                    ParametricEqTabContent(
                        config = config,
                        userPresets = userPresets,
                        isEqEnabled = isEqEnabled,
                        sectionAlpha = sectionAlpha,
                        accent = accent,
                        effectiveAccent = effectiveAccent,
                        disabledGrey = disabledGrey,
                        onSurfaceColor = onSurfaceColor,
                        subtleBorder = subtleBorder,
                        subtleDivider = subtleDivider,
                        onConfigChange = onConfigChange,
                        onSaveUserPreset = onSaveUserPreset,
                        onDeleteUserPreset = onDeleteUserPreset,
                        onImportPresetsText = onImportPresetsText,
                        onExportJsonFileRequest = onExportJsonFileRequest,
                        onImportJsonFileRequest = onImportJsonFileRequest
                    )
                }
            }
        }
    }
}
