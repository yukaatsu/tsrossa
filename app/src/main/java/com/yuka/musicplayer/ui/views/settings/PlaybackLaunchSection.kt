package com.yuka.musicplayer.ui.views.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yuka.musicplayer.model.ViewState
import com.yuka.musicplayer.ui.components.glyphs.GlyphBolt
import com.yuka.musicplayer.ui.components.glyphs.GlyphEqualizer
import com.yuka.musicplayer.ui.components.glyphs.GlyphWarning
import com.yuka.musicplayer.ui.components.glyphs.TactileBox
import com.yuka.musicplayer.ui.navigation.DEFAULT_NAV_BAR_TABS
import com.yuka.musicplayer.ui.navigation.MODULAR_PAGE_SET
import com.yuka.musicplayer.ui.navigation.normalizeNavBarTabs
import com.yuka.musicplayer.ui.navigation.resolveNavTabSpec
import com.yuka.musicplayer.ui.theme.ModernSansFont
import com.yuka.musicplayer.util.SamsungAudioEffectHelper

internal fun normalizeDefaultLaunchScreen(
    rawScreen: String,
    attachedTabs: Set<ViewState> = MODULAR_PAGE_SET
): String {
    val parsed = runCatching { ViewState.valueOf(rawScreen) }.getOrNull()
    return if (parsed != null && parsed in MODULAR_PAGE_SET && parsed in attachedTabs) {
        parsed.name
    } else {
        ViewState.HOME.name
    }
}

@Composable
fun PlaybackLaunchSection(
    keepAwake: Boolean,
    onKeepAwakeChange: (Boolean) -> Unit,
    keepAwakeOnLyrics: Boolean = true,
    onKeepAwakeOnLyricsChange: (Boolean) -> Unit = {},
    defaultScreen: String,
    onDefaultScreenChange: (String) -> Unit,
    navBarTabs: List<ViewState> = DEFAULT_NAV_BAR_TABS,
    usbBufferProfile: Int = 1,
    onUsbBufferProfileChange: (Int) -> Unit = {},
    isPeqActive: Boolean = false,
    isCompressorActive: Boolean = false,
    onOpenPeq: () -> Unit = {}
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val isSamsung = remember { SamsungAudioEffectHelper.isSamsungDevice() }

    SettingsCard(title = "Playback & Audio Tuning") {
        SettingsToggleRow(
            title = "Keep screen awake",
            subtitle = "Prevent display timeout when audio is actively playing",
            isChecked = keepAwake,
            onCheckedChange = onKeepAwakeChange
        )

        Spacer(modifier = Modifier.height(10.dp))

        SettingsToggleRow(
            title = "Keep screen awake on lyrics",
            subtitle = "Prevent display timeout whenever lyrics are visible on screen",
            isChecked = keepAwakeOnLyrics,
            onCheckedChange = onKeepAwakeOnLyricsChange
        )

        Spacer(modifier = Modifier.height(14.dp))
        Text(
            text = "Default screen on launch",
            color = com.yuka.musicplayer.ui.theme.m3OnSurfaceVariant(),
            fontFamily = ModernSansFont,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(modifier = Modifier.height(8.dp))

        val resolvedTabs = normalizeNavBarTabs(navBarTabs)
        val screens = resolvedTabs.map { state ->
            state.name to resolveNavTabSpec(state).label
        }
        val currentScreen = normalizeDefaultLaunchScreen(defaultScreen, resolvedTabs.toSet())
        SettingsSegmentedControl(
            items = screens,
            selectedItem = currentScreen,
            onItemSelected = onDefaultScreenChange
        )

        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = "USB BUFFER DEPTH (JITTER PROFILE)",
            color = com.yuka.musicplayer.ui.theme.m3OnSurfaceVariant(),
            fontFamily = ModernSansFont,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(modifier = Modifier.height(8.dp))

        val bufferProfiles = listOf(
            0 to "64ms Ultra",
            1 to "192ms Jitter",
            2 to "500ms Stable"
        )
        SettingsSegmentedControl(
            items = bufferProfiles,
            selectedItem = usbBufferProfile,
            onItemSelected = onUsbBufferProfileChange
        )

        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = "HARDWARE PARAMETRIC EQUALIZER",
            color = com.yuka.musicplayer.ui.theme.m3OnSurfaceVariant(),
            fontFamily = ModernSansFont,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(com.yuka.musicplayer.ui.theme.m3SubtleFill(alpha = 0.08f))
                .padding(14.dp),
            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
        ) {
            val isAnyDspActive = isPeqActive || isCompressorActive
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    GlyphEqualizer(
                        color = if (isAnyDspActive) Color(0xFF00E676) else com.yuka.musicplayer.ui.theme.m3OnSurface(),
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(7.dp))
                    Text(
                        text = "Audio DSP Studio (PEQ & Dynamics)",
                        color = com.yuka.musicplayer.ui.theme.m3OnSurface(),
                        fontFamily = ModernSansFont,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = when {
                        isPeqActive && isCompressorActive -> "Active (64-Bit PEQ + Dynamics)"
                        isPeqActive -> "Active (TDF-II 64-Bit 10-Band PEQ)"
                        isCompressorActive -> "Active (64-Bit Dynamics Compressor)"
                        else -> "Bypass (100% Bit-Perfect Audio)"
                    },
                    color = if (isAnyDspActive) Color(0xFF00E676) else com.yuka.musicplayer.ui.theme.m3OnSurfaceVariant(),
                    fontFamily = ModernSansFont,
                    fontSize = 11.sp
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            TactileBox(
                onClick = onOpenPeq,
                pressedScale = 0.92f,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 7.dp),
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(com.yuka.musicplayer.ui.theme.LocalAccentColor.current.copy(alpha = 0.15f))
            ) {
                Text(
                    text = "OPEN EQ",
                    color = com.yuka.musicplayer.ui.theme.LocalAccentColor.current,
                    fontFamily = ModernSansFont,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp
                )
            }
        }

        if (isSamsung) {
            Spacer(modifier = Modifier.height(14.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xFFFFB300).copy(alpha = 0.12f))
                    .padding(12.dp),
                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                        GlyphWarning(color = Color(0xFFFFB300), modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Samsung Dolby Atmos Bypass",
                            color = Color(0xFFFFB300),
                            fontFamily = ModernSansFont,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Samsung One UI forces Dolby Atmos DSP on USB. For pure bit-perfect imaging & wide soundstage, turn Dolby Atmos and Equalizer OFF.",
                        color = com.yuka.musicplayer.ui.theme.m3OnSurfaceVariant(),
                        fontFamily = ModernSansFont,
                        fontSize = 11.sp,
                        lineHeight = 15.sp
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                TactileBox(
                    onClick = { SamsungAudioEffectHelper.openSoundQualitySettings(context) },
                    pressedScale = 0.90f,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(Color(0xFFFFB300).copy(alpha = 0.25f))
                ) {
                    Text(
                        text = "SETUP",
                        color = Color(0xFFFFB300),
                        fontFamily = ModernSansFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(com.yuka.musicplayer.ui.theme.m3SubtleFill(alpha = 0.06f))
                .padding(12.dp)
        ) {
            Column {
                Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    GlyphBolt(color = Color(0xFFFF9100), modifier = Modifier.size(13.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "USB OTG Power Advisory",
                        color = Color(0xFFFF9100),
                        fontFamily = ModernSansFont,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Phone USB-C ports deliver max ~500mA. Planar or high-impedance headphones can cause dynamic compression on intense bass transients. For best authority, consider a power injection OTG cable.",
                    color = com.yuka.musicplayer.ui.theme.m3OnSurfaceVariant(),
                    fontFamily = ModernSansFont,
                    fontSize = 11.sp,
                    lineHeight = 15.sp
                )
            }
        }
    }
}
