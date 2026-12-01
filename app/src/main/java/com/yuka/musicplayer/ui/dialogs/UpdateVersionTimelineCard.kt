package com.yuka.musicplayer.ui.dialogs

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yuka.musicplayer.ui.components.glyphs.GlyphSparkle
import com.yuka.musicplayer.ui.components.OtoGroupedCard
import com.yuka.musicplayer.ui.theme.GroupedCardPosition
import com.yuka.musicplayer.ui.theme.ModernSansFont
import com.yuka.musicplayer.ui.theme.m3OnSurface
import com.yuka.musicplayer.ui.theme.m3OnSurfaceVariant
import com.yuka.musicplayer.ui.theme.m3SurfaceContainerLow
import com.yuka.musicplayer.update.UpdateCheckState
import com.yuka.musicplayer.util.AudioFormatters

/**
 * Oto i2/i4.xml-inspired timeline card comparing installed app build vs remote GitHub release state.
 */
@Composable
internal fun UpdateVersionTimelineCard(
    currentVersion: String,
    updateCheckState: UpdateCheckState,
    accent: Color,
    readyGreen: Color,
    amberWarn: Color
) {
    OtoGroupedCard(
        position = GroupedCardPosition.SINGLE,
        containerColor = m3SurfaceContainerLow()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(accent)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "Installed Version",
                    color = m3OnSurfaceVariant(),
                    fontFamily = ModernSansFont,
                    fontSize = 13.sp,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "v$currentVersion",
                    color = m3OnSurface(),
                    fontFamily = ModernSansFont,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            Box(
                modifier = Modifier
                    .padding(start = 4.dp)
                    .width(2.dp)
                    .height(14.dp)
                    .background(m3OnSurfaceVariant().copy(alpha = 0.25f))
            )

            when (updateCheckState) {
                is UpdateCheckState.Checking -> {
                    TimelineStatusRow(
                        dotColor = amberWarn,
                        text = "Checking GitHub releases...",
                        textColor = amberWarn,
                        bold = true
                    )
                }
                is UpdateCheckState.UpToDate -> {
                    TimelineStatusRow(
                        dotColor = readyGreen,
                        text = "Up to date (${updateCheckState.latestTag})",
                        textColor = readyGreen,
                        bold = true
                    )
                }
                is UpdateCheckState.UpdateAvailable -> {
                    val rel = updateCheckState.release
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(readyGreen)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            GlyphSparkle(color = readyGreen, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "UPDATE AVAILABLE: ${rel.tagName}",
                                color = readyGreen,
                                fontFamily = ModernSansFont,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 20.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Target Version", color = m3OnSurfaceVariant(), fontFamily = ModernSansFont, fontSize = 12.sp)
                            Text("v$currentVersion -> ${rel.tagName}", color = readyGreen, fontFamily = ModernSansFont, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 20.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Package Size", color = m3OnSurfaceVariant(), fontFamily = ModernSansFont, fontSize = 12.sp)
                            Text(
                                text = AudioFormatters.formatFileSizeMb(rel.apkSize, decimals = 1),
                                color = m3OnSurface(),
                                fontFamily = ModernSansFont,
                                fontSize = 12.sp
                            )
                        }
                    }
                }
                is UpdateCheckState.Error -> {
                    Column {
                        Text("Status: Error", color = Color(0xFFFF5252), fontFamily = ModernSansFont, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(updateCheckState.message, color = m3OnSurfaceVariant(), fontFamily = ModernSansFont, fontSize = 12.sp)
                    }
                }
                is UpdateCheckState.Idle -> {
                    TimelineStatusRow(
                        dotColor = m3OnSurfaceVariant().copy(alpha = 0.45f),
                        text = "Ready to check GitHub releases",
                        textColor = m3OnSurfaceVariant(),
                        bold = false
                    )
                }
            }
        }
    }
}

@Composable
private fun TimelineStatusRow(
    dotColor: Color,
    text: String,
    textColor: Color,
    bold: Boolean
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(dotColor)
        )
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = text,
            color = textColor,
            fontFamily = ModernSansFont,
            fontSize = 13.sp,
            fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Normal
        )
    }
}
