package com.yuka.musicplayer.ui.views.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yuka.musicplayer.data.stats.formatListeningDuration
import com.yuka.musicplayer.ui.components.glyphs.GlyphChevronRight
import com.yuka.musicplayer.ui.components.glyphs.GlyphEqualizer
import com.yuka.musicplayer.ui.components.glyphs.GlyphSignalPulse
import com.yuka.musicplayer.ui.components.glyphs.TactileBox
import com.yuka.musicplayer.ui.theme.LocalAccentPalette
import com.yuka.musicplayer.ui.theme.ModernSansFont
import com.yuka.musicplayer.ui.theme.OtoDisplayFont
import com.yuka.musicplayer.ui.theme.OtoMonoFont
import com.yuka.musicplayer.ui.theme.m3GlassBorder
import com.yuka.musicplayer.ui.theme.m3OnSurface
import com.yuka.musicplayer.ui.theme.m3OnSurfaceVariant
import com.yuka.musicplayer.ui.theme.m3SurfaceContainerHigh
import com.yuka.musicplayer.ui.theme.m3SurfaceContainerLow

@Composable
internal fun HomeBentoCollectionDuoRow(
    state: HomeBentoState,
    isPeqActive: Boolean,
    isCompressorActive: Boolean,
    onOpenStatistics: () -> Unit,
    onOpenPeq: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAccentPalette.current
    val accent = palette.primary
    val statsAccent = palette.secondary
    val fontScale = LocalDensity.current.fontScale
    val rowHeightDp = remember(fontScale) { HomeBentoMetrics.computeBentoDuoRowHeightDp(fontScale) }

    val dspStatus = when {
        isPeqActive && isCompressorActive -> "PEQ + Dynamics"
        isPeqActive -> "10-Band PEQ"
        isCompressorActive -> "Dynamics Active"
        else -> "Flat Response"
    }
    val dspActive = isPeqActive || isCompressorActive
    val innerPillShape = RoundedCornerShape(BentoGridTokens.INNER_PILL_RADIUS_DP.dp)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(rowHeightDp.dp)
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(BentoGridTokens.GUTTER_DP.dp)
    ) {
        // Left (1.25f): Live Listening Statistics Bento Tile (Secondary Accent Tone)
        TactileBox(
            onClick = onOpenStatistics,
            pressedScale = 0.96f,
            contentPadding = PaddingValues(14.dp),
            modifier = Modifier
                .weight(1.25f)
                .fillMaxHeight()
                .clip(BentoSubTileShape)
                .background(if (state.hasListeningStats) statsAccent.copy(alpha = 0.14f) else m3SurfaceContainerLow())
                .border(
                    width = 1.dp,
                    color = if (state.hasListeningStats) statsAccent.copy(alpha = 0.30f) else m3GlassBorder(),
                    shape = BentoSubTileShape
                )
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(innerPillShape)
                            .background(statsAccent.copy(alpha = 0.18f)),
                        contentAlignment = Alignment.Center
                    ) {
                        GlyphSignalPulse(color = statsAccent, modifier = Modifier.size(17.dp))
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = if (state.hasListeningStats) "${state.totalPlays} plays" else "Stats",
                            color = if (state.hasListeningStats) statsAccent else m3OnSurfaceVariant(),
                            fontFamily = OtoMonoFont,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 11.sp
                        )
                        GlyphChevronRight(
                            color = m3OnSurfaceVariant().copy(alpha = 0.6f),
                            modifier = Modifier.size(13.dp)
                        )
                    }
                }

                Column {
                    Text(
                        text = if (state.hasListeningStats) {
                            formatListeningDuration(state.totalListenMs)
                        } else {
                            "Listening Pulse"
                        },
                        color = m3OnSurface(),
                        fontFamily = OtoDisplayFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 17.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = if (state.hasListeningStats) {
                            state.topDacName.ifBlank { "All USB DACs" }
                        } else {
                            "Start listening to build stats"
                        },
                        color = m3OnSurfaceVariant(),
                        fontFamily = ModernSansFont,
                        fontSize = 11.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // Right (1f): Audio DSP Studio Quick Tile
        TactileBox(
            onClick = onOpenPeq,
            pressedScale = 0.96f,
            contentPadding = PaddingValues(14.dp),
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .clip(BentoSubTileShape)
                .background(if (dspActive) accent.copy(alpha = 0.14f) else m3SurfaceContainerLow())
                .border(
                    width = 1.dp,
                    color = if (dspActive) accent.copy(alpha = 0.30f) else m3GlassBorder(),
                    shape = BentoSubTileShape
                )
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(innerPillShape)
                            .background(m3SurfaceContainerHigh()),
                        contentAlignment = Alignment.Center
                    ) {
                        GlyphEqualizer(color = accent, modifier = Modifier.size(17.dp))
                    }
                    if (dspActive) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(accent)
                        )
                    }
                }

                Column {
                    Text(
                        text = "Audio DSP",
                        color = m3OnSurface(),
                        fontFamily = OtoDisplayFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = dspStatus,
                        color = if (dspActive) accent else m3OnSurfaceVariant(),
                        fontFamily = ModernSansFont,
                        fontSize = 11.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
