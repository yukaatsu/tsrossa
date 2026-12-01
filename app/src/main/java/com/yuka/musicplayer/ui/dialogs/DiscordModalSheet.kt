package com.yuka.musicplayer.ui.dialogs

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yuka.musicplayer.ui.components.*
import com.yuka.musicplayer.ui.components.glyphs.*
import com.yuka.musicplayer.ui.theme.*

const val DISCORD_INVITE_URL = "https://discord.gg/VJZgdF6Fq8"

@Composable
fun DiscordModalPanel(
    context: Context,
    onClose: () -> Unit
) {
    val accent = LocalAccentColor.current
    val onAccent = resolveOnAccentColor(accent)

    val openDiscordUrl = {
        try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(DISCORD_INVITE_URL)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (_: Exception) {
            // Intent fallback
        }
    }

    OtoM3ESheetChrome(
        eyebrow = "COMMUNITY & BETA",
        title = "tsrossa Community",
        description = "Discord Server & Bug Reports",
        trailing = {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                GlyphDiscord(color = accent, modifier = Modifier.size(20.dp))
            }
        },
        modifier = Modifier.fillMaxWidth()
    ) {
        val scrollState = rememberScrollState()
        Column(
            modifier = Modifier
                .weight(1f, fill = false)
                .verticalScroll(scrollState),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OtoGroupedCard(
                position = GroupedCardPosition.SINGLE,
                containerColor = m3SurfaceContainerLow()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        GlyphSparkle(color = accent, modifier = Modifier.size(15.dp))
                        Text(
                            text = "Bug Reports & USB DAC Troubleshooting",
                            fontFamily = ModernSansFont,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp,
                            color = accent
                        )
                    }
                    Text(
                        text = "Encountered a bug, audio glitch, lag, USB DAC detection issue, or incompatible audio format? Report it directly on the tsrossa Discord server. You can attach System Logs so the developer can analyze and fix it quickly.",
                        fontFamily = ModernSansFont,
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                        color = m3OnSurface()
                    )
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(OtoRadii.GroupedOuter))
                    .background(accent.copy(alpha = 0.12f))
                    .border(1.dp, accent.copy(alpha = 0.40f), RoundedCornerShape(OtoRadii.GroupedOuter))
                    .padding(14.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(accent)
                        )
                        Text(
                            text = "PEQ Preset Sharing & Audiophile Community",
                            fontFamily = ModernSansFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = accent
                        )
                    }
                    Text(
                        text = "Connect with fellow bit-perfect audio enthusiasts! Share your favorite 10-Band Parametric EQ presets, discuss IEM / headphone / DAC pairings, request new features, and get early release announcements.",
                        fontFamily = ModernSansFont,
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                        color = m3OnSurface()
                    )
                }
            }

            OtoGroupedCard(
                position = GroupedCardPosition.SINGLE,
                containerColor = m3SurfaceContainerLow()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        GlyphSparkle(color = accent, modifier = Modifier.size(15.dp))
                        Text(
                            text = "Looking for Beta Testers!",
                            fontFamily = ModernSansFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = accent
                        )
                    }
                    Text(
                        text = "We are actively recruiting Beta Testers to try experimental features, test compatibility across various USB DACs (UAC1/UAC2/PEQ), and verify audio engine stability. Want to contribute and try new updates before public release? Apply now on our Discord server!",
                        fontFamily = ModernSansFont,
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                        color = m3OnSurface()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(accent.copy(alpha = 0.08f))
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = "How to apply: Join the Discord server -> Open #apply-beta -> Share your phone model & USB DAC.",
                            fontFamily = ModernSansFont,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            color = accent
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 12.dp, bottom = 4.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OtoTonalButton(
                text = "Join Discord Server",
                onClick = openDiscordUrl,
                filled = true,
                leadingIcon = { GlyphDiscord(color = onAccent, modifier = Modifier.size(18.dp)) },
                modifier = Modifier.fillMaxWidth()
            )

            OtoTonalButton(
                text = "Continue to App",
                onClick = onClose,
                height = 42.dp,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
