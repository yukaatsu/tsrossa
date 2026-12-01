package com.yuka.musicplayer.ui.views.settings

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yuka.musicplayer.ui.components.glyphs.GlyphBagiBagi
import com.yuka.musicplayer.ui.components.glyphs.GlyphChatTeardropText
import com.yuka.musicplayer.ui.components.glyphs.GlyphDiscord
import com.yuka.musicplayer.ui.components.glyphs.GlyphGitHub
import com.yuka.musicplayer.ui.components.glyphs.GlyphQuestion
import com.yuka.musicplayer.ui.components.glyphs.TactileBox
import com.yuka.musicplayer.ui.theme.LocalAccentColor
import com.yuka.musicplayer.ui.theme.ModernSansFont
import com.yuka.musicplayer.ui.theme.m3OnSurface
import com.yuka.musicplayer.ui.theme.m3OnSurfaceVariant
import com.yuka.musicplayer.ui.theme.m3SubtleFill
import com.yuka.musicplayer.ui.theme.m3SurfaceContainerHigh
import com.yuka.musicplayer.R

@Composable
fun DeveloperInfoSection(
    onOpenLogs: (() -> Unit)? = null,
    onOpenHelp: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val accent = LocalAccentColor.current

    SettingsCard(title = "Developer") {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(m3SubtleFill(alpha = 0.06f))
                .padding(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Image(
                    painter = painterResource(id = R.drawable.profile),
                    contentDescription = "Developer Profile Picture",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(46.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .border(1.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Developed by Yuka (@yukaatsu)",
                        color = m3OnSurface(),
                        fontFamily = ModernSansFont,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.5.sp
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "tsrossa • Bit-perfect USB Audio Engine",
                        color = m3OnSurfaceVariant(),
                        fontFamily = ModernSansFont,
                        fontSize = 11.5.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = "Crafted with Jetpack Compose & custom low-latency C++ / libusb kernel streaming engine for audiophile hardware DACs.",
                color = m3OnSurfaceVariant(),
                fontFamily = ModernSansFont,
                fontSize = 11.5.sp,
                lineHeight = 16.sp
            )

            Spacer(modifier = Modifier.height(14.dp))

            AboutActionButton(
                label = "GitHub Repository",
                accent = accent,
                onClick = {
                    openExternalUrl(context, "https://github.com/yukaatsu/tsrossa", "Could not open browser")
                },
                icon = { GlyphGitHub(color = accent, modifier = Modifier.size(18.dp)) }
            )

            Spacer(modifier = Modifier.height(8.dp))

            AboutActionButton(
                label = "Discord Server (Bug Reports & Community)",
                accent = accent,
                onClick = {
                    openExternalUrl(context, "https://discord.gg/VJZgdF6Fq8", "Could not open Discord link")
                },
                icon = { GlyphDiscord(color = accent, modifier = Modifier.size(18.dp)) }
            )

            if (onOpenLogs != null) {
                Spacer(modifier = Modifier.height(8.dp))
                AboutActionButton(
                    label = "System Logs & Diagnostics",
                    accent = accent,
                    onClick = onOpenLogs,
                    icon = { GlyphChatTeardropText(color = accent, modifier = Modifier.size(18.dp)) }
                )
            }

            if (onOpenHelp != null) {
                Spacer(modifier = Modifier.height(8.dp))
                AboutActionButton(
                    label = "Help & Documentation",
                    accent = accent,
                    onClick = onOpenHelp,
                    icon = { GlyphQuestion(color = accent, modifier = Modifier.size(18.dp)) }
                )
            }
        }
    }
}

@Composable
fun DonationSupportSection(
    onOpenDonationModal: () -> Unit = {}
) {
    val context = LocalContext.current
    val accent = LocalAccentColor.current

    SettingsCard(title = "Donation & Support") {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(m3SubtleFill(alpha = 0.06f))
                .padding(14.dp)
        ) {
            Text(
                text = "Support the ongoing development of tsrossa and its bit-perfect USB DAC audio engine. You can also submit priority feature requests with your donation message!",
                color = m3OnSurfaceVariant(),
                fontFamily = ModernSansFont,
                fontSize = 11.5.sp,
                lineHeight = 16.sp
            )

            Spacer(modifier = Modifier.height(12.dp))

            AboutActionButton(
                label = "View Supporter Wall & Feature Requests",
                accent = accent,
                onClick = onOpenDonationModal,
                icon = { GlyphChatTeardropText(color = accent, modifier = Modifier.size(17.dp)) }
            )

            Spacer(modifier = Modifier.height(8.dp))

            AboutActionButton(
                label = "Open Bagi-Bagi (bagibagi.co/Yukaatsu)",
                accent = accent,
                containerColor = m3SurfaceContainerHigh().copy(alpha = 0.5f),
                textColor = m3OnSurface(),
                fontWeight = FontWeight.SemiBold,
                onClick = {
                    openExternalUrl(context, "https://bagibagi.co/Yukaatsu", "Could not open browser")
                },
                icon = { GlyphBagiBagi(color = accent, modifier = Modifier.size(17.dp)) }
            )
        }
    }
}

@Composable
private fun AboutActionButton(
    label: String,
    accent: Color,
    onClick: () -> Unit,
    containerColor: Color = accent.copy(alpha = 0.16f),
    textColor: Color = accent,
    fontWeight: FontWeight = FontWeight.Bold,
    icon: @Composable () -> Unit
) {
    TactileBox(
        onClick = onClick,
        pressedScale = 0.94f,
        contentPadding = PaddingValues(vertical = 10.dp, horizontal = 14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(containerColor)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            icon()
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = label,
                color = textColor,
                fontFamily = ModernSansFont,
                fontWeight = fontWeight,
                fontSize = 12.sp
            )
        }
    }
}

private fun openExternalUrl(context: Context, url: String, errorToast: String) {
    try {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
            .apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
        context.startActivity(intent)
    } catch (_: Exception) {
        Toast.makeText(context, errorToast, Toast.LENGTH_SHORT).show()
    }
}
