package com.yuka.musicplayer.ui.views.settings

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yuka.musicplayer.ui.components.glyphs.TactileBox
import com.yuka.musicplayer.ui.theme.LocalAccentColor
import com.yuka.musicplayer.ui.theme.ModernSansFont
import com.yuka.musicplayer.ui.theme.OtoMotion
import com.yuka.musicplayer.ui.theme.OtoRadii
import com.yuka.musicplayer.ui.theme.resolveOnAccentColor

/**
 * Material 3 Segmented Pill Selector:
 * Container filled with tonal surface, active segment highlighted with LocalAccentColor pill.
 */
@Composable
fun <T> SettingsSegmentedControl(
    items: List<Pair<T, String>>,
    selectedItem: T,
    onItemSelected: (T) -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = LocalAccentColor.current
    val activePillColor = com.yuka.musicplayer.ui.theme.m3ActivePillContainer()
    val inactiveTextColor = com.yuka.musicplayer.ui.theme.m3OnSurfaceVariant()
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(50))
            .background(com.yuka.musicplayer.ui.theme.m3SurfaceContainerHigh())
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        items.forEach { (item, label) ->
            val isSelected = item == selectedItem
            val pillBg by animateColorAsState(
                targetValue = if (isSelected) activePillColor else Color.Transparent,
                animationSpec = tween(durationMillis = OtoMotion.MicroEnterMs, easing = OtoMotion.StandardEmphasized),
                label = "segmentedPillBg"
            )
            val labelColor by animateColorAsState(
                targetValue = if (isSelected) accent else inactiveTextColor,
                animationSpec = tween(durationMillis = OtoMotion.MicroEnterMs, easing = OtoMotion.StandardEmphasized),
                label = "segmentedLabelColor"
            )
            TactileBox(
                onClick = { onItemSelected(item) },
                contentPadding = PaddingValues(vertical = 8.dp, horizontal = 4.dp),
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(50))
                    .background(pillBg)
            ) {
                Text(
                    text = label,
                    color = labelColor,
                    fontFamily = ModernSansFont,
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                    fontSize = 11.5.sp,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

/**
 * Material 3 Grouped Settings Card:
 * Borderless dynamic tonal container (RoundedCornerShape(24.dp)) with generous internal padding.
 */
@Composable
fun SettingsCard(
    title: String,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val accent = LocalAccentColor.current
    val containerBg = com.yuka.musicplayer.ui.theme.m3SurfaceContainerLow()

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(OtoRadii.GroupedOuter))
            .background(containerBg)
            .padding(18.dp)
    ) {
        Text(
            text = title,
            color = accent,
            fontFamily = ModernSansFont,
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp,
            letterSpacing = 0.1.sp,
            modifier = Modifier.padding(bottom = 12.dp)
        )
        content()
    }
}

/**
 * Material 3 Toggle Row with custom spring-animated switch.
 */
@Composable
fun SettingsToggleRow(
    title: String,
    subtitle: String,
    isChecked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val accent = LocalAccentColor.current
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current

    val thumbProgress by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (isChecked) 1f else 0f,
        animationSpec = androidx.compose.animation.core.spring(
            dampingRatio = 0.68f,
            stiffness = 460f
        ),
        label = "toggleThumbSpring"
    )

    val trackColor by androidx.compose.animation.animateColorAsState(
        targetValue = if (isChecked) accent else com.yuka.musicplayer.ui.theme.m3SubtleFill(alpha = 0.16f),
        animationSpec = androidx.compose.animation.core.tween(durationMillis = 200),
        label = "toggleTrackColor"
    )

    val checkedThumbColor = resolveOnAccentColor(accent)
    val thumbColor by androidx.compose.animation.animateColorAsState(
        targetValue = if (isChecked) checkedThumbColor else com.yuka.musicplayer.ui.theme.m3OnSurfaceVariant(),
        animationSpec = androidx.compose.animation.core.tween(durationMillis = 200),
        label = "toggleThumbColor"
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(com.yuka.musicplayer.ui.theme.m3SubtleFill(alpha = 0.06f))
            .clickable {
                haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                onCheckedChange(!isChecked)
            }
            .padding(horizontal = 14.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = title,
                color = com.yuka.musicplayer.ui.theme.m3OnSurface(),
                fontFamily = ModernSansFont,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Medium
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                color = com.yuka.musicplayer.ui.theme.m3OnSurfaceVariant(),
                fontFamily = ModernSansFont,
                fontSize = 11.5.sp
            )
        }

        // Custom Spring-Animated M3 Toggle Switch (52dp x 30dp)
        val density = androidx.compose.ui.platform.LocalDensity.current
        val maxTravelPx = with(density) { 22.dp.toPx() }
        val thumbSizeDp = 18.dp + (4.dp * thumbProgress.coerceIn(0f, 1f))

        Box(
            modifier = Modifier
                .size(width = 52.dp, height = 30.dp)
                .clip(RoundedCornerShape(50))
                .background(trackColor)
                .padding(horizontal = 4.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            Box(
                modifier = Modifier
                    .graphicsLayer {
                        translationX = thumbProgress * maxTravelPx
                    }
                    .size(thumbSizeDp)
                    .clip(CircleShape)
                    .background(thumbColor)
            )
        }
    }
}

enum class SettingsSubPage(val title: String) {
    ROOT("Settings"),
    APPEARANCE("Appearance"),
    NAVIGATION_BAR("Navigation Bar"),
    PLAYBACK_AUDIO("Playback & Audio"),
    SETUP("Setup & Permissions"),
    UPDATES("Updates"),
    ABOUT("About")
}

