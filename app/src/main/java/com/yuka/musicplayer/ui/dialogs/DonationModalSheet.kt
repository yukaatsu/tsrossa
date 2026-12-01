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
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yuka.musicplayer.ui.components.*
import com.yuka.musicplayer.ui.components.glyphs.*
import com.yuka.musicplayer.ui.theme.*
import com.yuka.musicplayer.util.DonationSupporter
import com.yuka.musicplayer.util.SupporterRepository

@Composable
fun DonationModalPanel(
    context: Context,
    onClose: () -> Unit
) {
    val accent = LocalAccentColor.current
    val onAccent = resolveOnAccentColor(accent)
    var supporters by remember { mutableStateOf(SupporterRepository.DEFAULT_SUPPORTERS) }

    LaunchedEffect(Unit) {
        supporters = SupporterRepository.getSupporters()
    }

    val openDonationUrl = {
        try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(SupporterRepository.DONATION_URL))
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        } catch (_: Exception) {
            // Intent fallback
        }
    }

    OtoM3ESheetChrome(
        eyebrow = "SUPPORT PROJECT",
        title = "Support tsrossa",
        description = "Independent Bit-Perfect Audio Engine",
        trailing = {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                GlyphBagiBagi(color = accent, modifier = Modifier.size(20.dp))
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
                            text = "Developer Appreciation",
                            fontFamily = ModernSansFont,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp,
                            color = accent
                        )
                    }
                    Text(
                        text = SupporterRepository.DEVELOPER_THANK_YOU_MESSAGE,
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
                            text = "Priority Feature Request via Donation",
                            fontFamily = ModernSansFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = accent
                        )
                    }
                    Text(
                        text = SupporterRepository.PRIORITY_FEATURE_REQUEST_NOTE,
                        fontFamily = ModernSansFont,
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                        color = m3OnSurface()
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(OtoRadii.GroupedGap)) {
                Row(
                    modifier = Modifier.padding(top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    GlyphChatTeardropText(color = accent, modifier = Modifier.size(16.dp))
                    Text(
                        text = "Supporter Messages & Wall",
                        fontFamily = ModernSansFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = m3OnSurface()
                    )
                }

                supporters.forEachIndexed { index, supporter ->
                    OtoGroupedCard(
                        position = resolveGroupedPosition(index, supporters.size),
                        containerColor = m3SurfaceContainerLow()
                    ) {
                        DonationSupporterCardContent(supporter = supporter, accentColor = accent)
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
                text = "Donate & Request Feature (Bagi-Bagi)",
                onClick = openDonationUrl,
                filled = true,
                leadingIcon = { GlyphBagiBagi(color = onAccent, modifier = Modifier.size(18.dp)) },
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

@Composable
private fun DonationSupporterCardContent(
    supporter: DonationSupporter,
    accentColor: androidx.compose.ui.graphics.Color
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(
                            if (supporter.isFeatureRequest) accentColor.copy(alpha = 0.2f)
                            else m3SubtleFill(alpha = 0.14f)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = supporter.name.firstOrNull()?.uppercase() ?: "S",
                        fontFamily = ModernSansFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        color = if (supporter.isFeatureRequest) accentColor else m3OnSurface()
                    )
                }

                Text(
                    text = supporter.name,
                    fontFamily = ModernSansFont,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.5.sp,
                    color = m3OnSurface()
                )
            }

            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(
                        if (supporter.isFeatureRequest) accentColor.copy(alpha = 0.18f)
                        else m3SubtleFill(alpha = 0.10f)
                    )
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            ) {
                Text(
                    text = supporter.badge,
                    fontFamily = ModernSansFont,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 10.sp,
                    color = if (supporter.isFeatureRequest) accentColor else m3OnSurfaceVariant()
                )
            }
        }

        if (supporter.message.isNotBlank()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(m3SurfaceContainerHigh())
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Text(
                    text = "\"${supporter.message}\"",
                    fontFamily = ModernSansFont,
                    fontSize = 12.sp,
                    lineHeight = 16.5.sp,
                    color = m3OnSurface()
                )
            }
        }
    }
}
