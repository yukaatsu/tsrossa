package com.yuka.musicplayer.ui.dialogs.peq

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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yuka.musicplayer.audio.peq.PeqConfiguration
import com.yuka.musicplayer.ui.theme.ModernSansFont
import com.yuka.musicplayer.ui.theme.OtoMonoFont
import com.yuka.musicplayer.ui.theme.m3OnSurfaceVariant
import com.yuka.musicplayer.ui.theme.m3SurfaceContainerHigh
import com.yuka.musicplayer.ui.theme.m3SurfaceContainerLow
import java.util.Locale
import kotlin.math.round

@Composable
internal fun PeqGraphAndPreampCard(
    config: PeqConfiguration,
    isEqEnabled: Boolean,
    sectionAlpha: Float,
    accent: Color,
    effectiveAccent: Color,
    disabledGrey: Color,
    onSurfaceColor: Color,
    subtleBorder: Color,
    subtleDivider: Color,
    selectedBandIndex: Int,
    onSelectBand: (Int) -> Unit,
    onConfigChange: (PeqConfiguration) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(m3SurfaceContainerLow())
            .border(
                0.8.dp,
                if (isEqEnabled) accent.copy(alpha = 0.25f) else subtleBorder,
                RoundedCornerShape(20.dp)
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier
                    .height(136.dp)
                    .padding(start = 8.dp, end = 6.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.End
            ) {
                Text(
                    text = "+12",
                    color = m3OnSurfaceVariant().copy(alpha = 0.72f),
                    fontFamily = OtoMonoFont,
                    fontSize = 10.sp
                )
                Text(
                    text = "0",
                    color = m3OnSurfaceVariant().copy(alpha = 0.72f),
                    fontFamily = OtoMonoFont,
                    fontSize = 10.sp
                )
                Text(
                    text = "-12",
                    color = m3OnSurfaceVariant().copy(alpha = 0.72f),
                    fontFamily = OtoMonoFont,
                    fontSize = 10.sp
                )
            }

            PeqFrequencyResponseGraph(
                bands = config.bands,
                preampDb = config.effectivePreampDb,
                accentColor = accent,
                isEnabled = isEqEnabled,
                selectedBandIndex = selectedBandIndex,
                onSelectBand = onSelectBand,
                modifier = Modifier
                    .weight(1f)
                    .height(136.dp)
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 34.dp, end = 10.dp, top = 4.dp, bottom = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "20 Hz",
                color = m3OnSurfaceVariant().copy(alpha = 0.72f),
                fontFamily = OtoMonoFont,
                fontSize = 10.sp
            )
            Text(
                text = "1 kHz",
                color = m3OnSurfaceVariant().copy(alpha = 0.72f),
                fontFamily = OtoMonoFont,
                fontSize = 10.sp
            )
            Text(
                text = "20 kHz",
                color = m3OnSurfaceVariant().copy(alpha = 0.72f),
                fontFamily = OtoMonoFont,
                fontSize = 10.sp
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(0.8.dp)
                .background(subtleDivider)
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer { alpha = sectionAlpha }
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                val displayPreamp = config.effectivePreampDb
                val preampText = String.format(Locale.US, "Pre-Amp: %+.1f dB", displayPreamp)

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = preampText,
                        color = if (isEqEnabled) onSurfaceColor else disabledGrey,
                        fontSize = 12.5.sp,
                        fontFamily = OtoMonoFont,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (config.autoPreampEnabled && displayPreamp < -0.05f) {
                        Text(
                            text = "Anti-Clip",
                            color = effectiveAccent,
                            fontSize = 10.5.sp,
                            fontFamily = OtoMonoFont,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }

                if (!config.autoPreampEnabled) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Slider(
                        value = config.preampDb,
                        enabled = isEqEnabled,
                        onValueChange = { newPre ->
                            if (isEqEnabled) {
                                onConfigChange(
                                    config.copy(
                                        preampDb = (round(newPre * 10f) / 10f),
                                        selectedPresetId = "custom"
                                    )
                                )
                            }
                        },
                        valueRange = -12.0f..6.0f,
                        colors = SliderDefaults.colors(
                            thumbColor = effectiveAccent,
                            activeTrackColor = effectiveAccent,
                            inactiveTrackColor = m3SurfaceContainerHigh(),
                            disabledThumbColor = disabledGrey,
                            disabledActiveTrackColor = disabledGrey.copy(alpha = 0.6f),
                            disabledInactiveTrackColor = m3SurfaceContainerHigh().copy(alpha = 0.5f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(28.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.width(10.dp))

            Box(
                modifier = Modifier
                    .heightIn(min = 38.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(
                        if (config.autoPreampEnabled) effectiveAccent.copy(alpha = 0.18f)
                        else m3SurfaceContainerHigh()
                    )
                    .border(
                        width = 0.8.dp,
                        color = if (config.autoPreampEnabled) effectiveAccent.copy(alpha = 0.45f)
                        else subtleBorder,
                        shape = RoundedCornerShape(10.dp)
                    )
                    .clickable(enabled = isEqEnabled) {
                        onConfigChange(
                            config.copy(autoPreampEnabled = !config.autoPreampEnabled)
                        )
                    }
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (config.autoPreampEnabled) "Auto-Clip ON" else "Manual",
                    color = if (config.autoPreampEnabled) effectiveAccent
                    else if (isEqEnabled) m3OnSurfaceVariant()
                    else disabledGrey,
                    fontSize = 11.5.sp,
                    fontFamily = ModernSansFont,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}
