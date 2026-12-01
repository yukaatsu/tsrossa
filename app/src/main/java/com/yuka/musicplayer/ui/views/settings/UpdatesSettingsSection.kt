package com.yuka.musicplayer.ui.views.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yuka.musicplayer.ui.components.OtoMarkdownText
import com.yuka.musicplayer.ui.components.glyphs.TactileBox
import com.yuka.musicplayer.ui.theme.LocalAccentColor
import com.yuka.musicplayer.ui.theme.ModernSansFont
import com.yuka.musicplayer.update.UpdateCheckState
import com.yuka.musicplayer.BuildConfig

@Composable
fun ApplicationUpdatesSection(
    updateCheckState: UpdateCheckState,
    onOpenUpdateDialog: () -> Unit
) {
    val accent = LocalAccentColor.current

    SettingsCard(title = "Application Updates") {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(com.yuka.musicplayer.ui.theme.m3SubtleFill(alpha = 0.06f))
                .clickable { onOpenUpdateDialog() }
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                Text(
                    text = "Release v${BuildConfig.VERSION_NAME}",
                    color = com.yuka.musicplayer.ui.theme.m3OnSurface(),
                    fontFamily = ModernSansFont,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(2.dp))
                val statusDesc = when (updateCheckState) {
                    is UpdateCheckState.Checking -> "Checking GitHub releases..."
                    is UpdateCheckState.UpToDate -> "Application is up to date"
                    is UpdateCheckState.UpdateAvailable -> "New version ${updateCheckState.release.tagName} available!"
                    is UpdateCheckState.Error -> "Check failed: ${updateCheckState.message}"
                    is UpdateCheckState.Idle -> "Tap to scan for updates"
                }
                Text(
                    text = statusDesc,
                    color = when (updateCheckState) {
                        is UpdateCheckState.UpdateAvailable -> Color(0xFF00E676)
                        is UpdateCheckState.Checking -> Color(0xFFFFD700)
                        is UpdateCheckState.Error -> Color.Red
                        else -> com.yuka.musicplayer.ui.theme.m3OnSurfaceVariant()
                    },
                    fontFamily = ModernSansFont,
                    fontSize = 11.5.sp
                )
            }

            TactileBox(
                onClick = onOpenUpdateDialog,
                pressedScale = 0.90f,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(
                        if (updateCheckState is UpdateCheckState.UpdateAvailable) Color(0xFF00E676).copy(alpha = 0.20f)
                        else accent.copy(alpha = 0.16f)
                    )
            ) {
                Text(
                    text = if (updateCheckState is UpdateCheckState.UpdateAvailable) "VIEW" else "CHECK",
                    color = if (updateCheckState is UpdateCheckState.UpdateAvailable) Color(0xFF00E676) else accent,
                    fontFamily = ModernSansFont,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = "CHANGELOG & RELEASE NOTES",
            color = accent,
            fontSize = 11.sp,
            fontFamily = ModernSansFont,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.8.sp
        )
        Spacer(modifier = Modifier.height(8.dp))
        val changelogRelease = when (updateCheckState) {
            is UpdateCheckState.UpdateAvailable -> updateCheckState.release
            is UpdateCheckState.UpToDate -> updateCheckState.release
            else -> null
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(com.yuka.musicplayer.ui.theme.m3SurfaceContainerHigh())
                .padding(14.dp)
        ) {
            Text(
                text = changelogRelease?.tagName?.let { "Release $it" } ?: "v${BuildConfig.VERSION_NAME} (Installed)",
                color = com.yuka.musicplayer.ui.theme.m3OnSurface(),
                fontFamily = ModernSansFont,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(6.dp))
            OtoMarkdownText(
                markdown = changelogRelease?.changelog?.takeIf { it.isNotBlank() }
                    ?: "### Highlights\n" +
                    "- **Bit-Perfect Audio Engine** with 64-bit DSP & 32-bit USB DAC direct pass\n" +
                    "- **Per-DAC Smart Volume Memory** with safe headroom defaults\n" +
                    "- **Modular Navigation** for Artists, Albums, Playlists, Folders & Statistics\n" +
                    "- **Liquid Glass Chrome** paired with adaptive Material 3 theming"
            )
        }
    }
}
