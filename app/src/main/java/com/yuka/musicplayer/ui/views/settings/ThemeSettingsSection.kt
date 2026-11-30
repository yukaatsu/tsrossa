package com.yuka.musicplayer.ui.views.settings

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yuka.musicplayer.ui.components.TactileBox
import com.yuka.musicplayer.ui.theme.ModernSansFont
import com.yuka.musicplayer.ui.theme.NowPlayingStyle
import com.yuka.musicplayer.ui.theme.OtoCuratedPalettes
import com.yuka.musicplayer.ui.theme.OtoMotion
import com.yuka.musicplayer.ui.theme.m3OnSurface
import com.yuka.musicplayer.ui.theme.m3SubtleFill

@Composable
fun ThemeSettingsSection(
    bgMode: String,
    onBgModeChange: (String) -> Unit,
    accentMode: String,
    onAccentModeChange: (String) -> Unit,
    accentFixedColorStr: String,
    onAccentFixedColorChange: (String) -> Unit,
    themeMode: String = "DARK",
    onThemeModeChange: (String) -> Unit = {},
    modalBlurEnabled: Boolean = true,
    onModalBlurEnabledChange: (Boolean) -> Unit = {},
    nowPlayingStyle: String = NowPlayingStyle.EDITORIAL_BLUR.key,
    onNowPlayingStyleChange: (String) -> Unit = {},
    miniPlayerSkipButtons: Boolean = true,
    onMiniPlayerSkipButtonsChange: (Boolean) -> Unit = {}
) {
    SettingsCard(title = "Theme & Display") {
        Text(
            text = "Theme mode",
            color = m3OnSurface().copy(alpha = 0.70f),
            fontFamily = ModernSansFont,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(modifier = Modifier.height(8.dp))

        val themeModes = listOf(
            "DARK" to "Dark Mode",
            "LIGHT" to "Light Mode"
        )
        SettingsSegmentedControl(
            items = themeModes,
            selectedItem = themeMode,
            onItemSelected = onThemeModeChange
        )

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = "Background canvas",
            color = m3OnSurface().copy(alpha = 0.70f),
            fontFamily = ModernSansFont,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(modifier = Modifier.height(8.dp))

        val bgModes = listOf(
            "BLACK" to "OLED",
            "SIGNATURE" to "Tonal M3",
            "ARTWORK" to "Album Artwork"
        )
        val currentBgKey = if (bgMode == "BLUR" || bgMode == "ARTWORK") "ARTWORK" else bgMode
        SettingsSegmentedControl(
            items = bgModes,
            selectedItem = currentBgKey,
            onItemSelected = onBgModeChange
        )

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = "Now Playing theme",
            color = m3OnSurface().copy(alpha = 0.70f),
            fontFamily = ModernSansFont,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(modifier = Modifier.height(8.dp))

        val nowPlayingThemes = listOf(
            NowPlayingStyle.EDITORIAL_BLUR.key to "Oto Studio",
            NowPlayingStyle.MIST.key to "Poweramp Pro",
            NowPlayingStyle.MATERIAL_YOU.key to "Lark M3E"
        )
        SettingsSegmentedControl(
            items = nowPlayingThemes,
            selectedItem = NowPlayingStyle.fromKey(nowPlayingStyle).key,
            onItemSelected = onNowPlayingStyleChange
        )
        Spacer(modifier = Modifier.height(6.dp))
        val themeHint = when (NowPlayingStyle.fromKey(nowPlayingStyle)) {
            NowPlayingStyle.EDITORIAL_BLUR -> "Full-bleed blurred artwork, side-by-side Hi-Res badge & frameless studio deck."
            NowPlayingStyle.MIST -> "Aurora mist, cover-edge Hi-Res badge, Poweramp ring Play & dBFS console."
            NowPlayingStyle.MATERIAL_YOU -> "Solid M3 tonal canvas, mid-screen utility ribbon & elevated expressive split-deck."
        }
        AnimatedContent(
            targetState = themeHint,
            transitionSpec = {
                fadeIn(tween(OtoMotion.TextCrossfadeMs, easing = OtoMotion.StandardEmphasized))
                    .togetherWith(fadeOut(tween(110)))
                    .using(null)
            },
            label = "themeHintCrossfade"
        ) { hint ->
            Text(
                text = hint,
                color = m3OnSurface().copy(alpha = 0.60f),
                fontFamily = ModernSansFont,
                fontSize = 11.5.sp,
                lineHeight = 16.sp
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = "Accent color mode",
            color = m3OnSurface().copy(alpha = 0.70f),
            fontFamily = ModernSansFont,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(modifier = Modifier.height(8.dp))

        val accentModes = listOf(
            "WALLPAPER" to "Wallpaper",
            "DYNAMIC" to "Album Art",
            "FIXED" to "Fixed"
        )
        SettingsSegmentedControl(
            items = accentModes,
            selectedItem = accentMode,
            onItemSelected = onAccentModeChange
        )

        AnimatedVisibility(
            visible = accentMode == "FIXED",
            enter = fadeIn(tween(OtoMotion.OverlayEnterMs, easing = OtoMotion.EmphasizedDecelerate)),
            exit = fadeOut(tween(OtoMotion.OverlayExitMs, easing = OtoMotion.EmphasizedAccelerate))
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                val isDarkMode = themeMode != "LIGHT"
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = "MATERIAL YOU CURATED",
                    color = m3OnSurface().copy(alpha = 0.70f),
                    fontFamily = ModernSansFont,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(8.dp))

                val curatedSwatches = OtoCuratedPalettes.map { seed ->
                    (if (isDarkMode) seed.darkHex else seed.lightHex) to seed.name
                }
                SwatchRow(
                    swatches = curatedSwatches,
                    selectedHex = accentFixedColorStr,
                    onSelectHex = onAccentFixedColorChange
                )

                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "CLASSIC AUDIOPHILE",
                    color = m3OnSurface().copy(alpha = 0.70f),
                    fontFamily = ModernSansFont,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(8.dp))

                val classicColors = listOf(
                    "#FFFFFF" to "White",
                    "#00FF00" to "Green",
                    "#00E5FF" to "Cyan",
                    "#FFD700" to "Amber",
                    "#FF4081" to "Pink",
                    "#B388FF" to "Purple"
                )
                SwatchRow(
                    swatches = classicColors,
                    selectedHex = accentFixedColorStr,
                    onSelectHex = onAccentFixedColorChange
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        SettingsToggleRow(
            title = "Mini Player Skip Buttons",
            subtitle = "Show previous and next controls on the mini player",
            isChecked = miniPlayerSkipButtons,
            onCheckedChange = onMiniPlayerSkipButtonsChange
        )

        Spacer(modifier = Modifier.height(10.dp))

        SettingsToggleRow(
            title = "Modal Backdrop Blur",
            subtitle = "Blur background screen when opening modals and bottom sheets",
            isChecked = modalBlurEnabled,
            onCheckedChange = onModalBlurEnabledChange
        )
    }
}

@Composable
private fun SwatchRow(
    swatches: List<Pair<String, String>>,
    selectedHex: String,
    onSelectHex: (String) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        swatches.forEach { (hex, _) ->
            val color = Color(android.graphics.Color.parseColor(hex))
            val isSelected = selectedHex.equals(hex, ignoreCase = true)
            val tileBg by animateColorAsState(
                targetValue = if (isSelected) color.copy(alpha = 0.35f) else m3SubtleFill(alpha = 0.08f),
                animationSpec = tween(durationMillis = OtoMotion.MicroEnterMs, easing = OtoMotion.StandardEmphasized),
                label = "swatchTileBg"
            )
            val dotSize by animateDpAsState(
                targetValue = if (isSelected) 18.dp else 14.dp,
                animationSpec = tween(durationMillis = OtoMotion.MicroEnterMs, easing = OtoMotion.StandardEmphasized),
                label = "swatchDotSize"
            )
            TactileBox(
                onClick = { onSelectHex(hex) },
                pressedScale = 0.88f,
                modifier = Modifier
                    .weight(1f)
                    .height(38.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(tileBg)
            ) {
                Box(
                    modifier = Modifier
                        .size(dotSize)
                        .clip(CircleShape)
                        .background(color)
                )
            }
        }
    }
}
