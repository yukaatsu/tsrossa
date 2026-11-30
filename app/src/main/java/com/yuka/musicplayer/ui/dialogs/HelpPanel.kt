package com.yuka.musicplayer.ui.dialogs

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yuka.musicplayer.ui.components.OtoGroupedCard
import com.yuka.musicplayer.ui.components.OtoM3ESheetChrome
import com.yuka.musicplayer.ui.components.OtoSectionEyebrow
import com.yuka.musicplayer.ui.theme.GroupedCardPosition
import com.yuka.musicplayer.ui.theme.ModernSansFont
import com.yuka.musicplayer.ui.theme.m3OnSurface
import com.yuka.musicplayer.ui.theme.m3OnSurfaceVariant
import com.yuka.musicplayer.ui.theme.m3SurfaceContainerLow

@Composable
fun HelpSectionHeader(title: String) {
    OtoSectionEyebrow(
        text = title,
        modifier = Modifier.padding(top = 14.dp, bottom = 8.dp)
    )
}

@Composable
fun HelpItem(title: String, desc: String) {
    OtoGroupedCard(
        position = GroupedCardPosition.SINGLE,
        containerColor = m3SurfaceContainerLow()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Text(
                text = title,
                color = m3OnSurface(),
                fontFamily = ModernSansFont,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = desc,
                color = m3OnSurfaceVariant(),
                fontFamily = ModernSansFont,
                fontSize = 12.sp,
                lineHeight = 17.sp
            )
        }
    }
    Spacer(modifier = Modifier.height(8.dp))
}

@Composable
fun HelpPanel() {
    OtoM3ESheetChrome(
        eyebrow = "DOCUMENTATION",
        title = "User Guide & Manual",
        description = "Bit-perfect UAC2 playback and control tips",
        modifier = Modifier.fillMaxSize()
    ) {
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            item {
                HelpSectionHeader("01. USB DAC & BIT-PERFECT AUDIO")
                HelpItem("Bit-Perfect UAC2 Streaming", "Audio streams directly to your external USB DAC via exclusive asynchronous libusb isochronous transfers, bypassing the Android mixer and resampler for 100% bit-perfect purity.")
                HelpItem("Signal Path & Volume Mode Badges", "Tap the live USB DAC chip in the top bar or Now Playing quality pill to inspect all 6 pipeline nodes. Amber status shows Hybrid Hardware UAC trim active; Cyan status shows 64-bit Universal DSP (PEQ/Dynamics).")
                HelpItem("System Audio Speaker Redirection", "Automatically routes Android notifications and ringtones to the phone speaker while dedicating the USB DAC exclusively to music playback.")
            }

            item {
                HelpSectionHeader("02. TRANSPORT & PRECISION VOLUME")
                HelpItem("Swipeable Cover Art & Morphing Transport", "Swipe album cover left or right to skip tracks. Swipe down to collapse Now Playing, or swipe up to pull the Up Next queue.")
                HelpItem("Precision Volume Capsule & Gain Sheet", "Tap [-] and [+] on the volume capsule for exact 1% fine-tuning, or tap the center readout to open the free-swipe gain sheet and HW UAC / 64-Bit DSP mode switcher.")
                HelpItem("Gapless Playback Engine", "Preloads upcoming frames into memory before the active track ends for seamless transitions.")
            }

            item {
                HelpSectionHeader("03. SHUFFLE, REPEAT & QUEUE")
                HelpItem("Shuffle & Repeat Modes", "Shuffle reorders queue non-destructively. Tap Repeat to cycle Off, Repeat All, and Repeat One.")
                HelpItem("Priority Playback Queue", "Songs added via 'Play Next' or 'Add to Queue' play ahead of the main album or folder list.")
            }

            item {
                HelpSectionHeader("04. NAVIGATION, SEARCH & SETTINGS")
                HelpItem("Unified Top Bar & Navigation Drawer", "Tap the menu icon to open the Audiophile Toolbox drawer (Signal Path, DSP Studio, Volume, System Logs, Settings, Updates), or tap the DAC badge (long-press for DAC Warm-up).")
                HelpItem("Searchable Settings", "Open Settings and type in the search bar to jump straight to Appearance themes, USB Buffer profiles, Permissions, or About.")
                Spacer(modifier = Modifier.height(20.dp))
            }
        }
    }
}
