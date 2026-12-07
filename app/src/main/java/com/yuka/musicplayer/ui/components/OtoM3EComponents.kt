package com.yuka.musicplayer.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yuka.musicplayer.ui.theme.GroupedCardPosition
import com.yuka.musicplayer.ui.theme.LocalAccentColor
import com.yuka.musicplayer.ui.theme.m3SecondaryAccent
import com.yuka.musicplayer.ui.theme.OtoBodyFont
import com.yuka.musicplayer.ui.theme.OtoMotion
import com.yuka.musicplayer.ui.theme.m3OnSurface
import com.yuka.musicplayer.ui.theme.m3OnSurfaceVariant
import com.yuka.musicplayer.ui.theme.m3SubtleFill
import com.yuka.musicplayer.ui.theme.m3SurfaceContainerHigh
import com.yuka.musicplayer.ui.theme.m3SurfaceContainerLow
import com.yuka.musicplayer.ui.theme.otoGroupedCardShape
import com.yuka.musicplayer.ui.theme.resolveOnAccentColor
import com.yuka.musicplayer.ui.components.glyphs.TactileBox

/**
 * Material 3 Expressive grouped card container using Oto's 20.dp outer / 8.dp inner radius system.
 */
@Composable
fun OtoGroupedCard(
    position: GroupedCardPosition = GroupedCardPosition.SINGLE,
    containerColor: Color = m3SurfaceContainerLow(),
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = otoGroupedCardShape(position)
    val currentOnClick by rememberUpdatedState(onClick)
    val baseModifier = modifier
        .fillMaxWidth()
        .clip(shape)
        .background(containerColor)
        .then(
            if (onClick != null) {
                Modifier.pointerInput(Unit) {
                    detectTapGestures(onTap = { currentOnClick?.invoke() })
                }
            } else {
                Modifier
            }
        )

    Column(modifier = baseModifier, content = content)
}

/**
 * Oto Music SegmentedPillRow (res/layout/dv.xml & ig.xml):
 * 40.dp pill strip with 3.dp inner padding and contrast-safe active pill.
 */
@Composable
fun OtoSegmentedPillRow(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = LocalAccentColor.current
    val onAccent = resolveOnAccentColor(accent)
    val defaultTextColor = m3OnSurfaceVariant()

    Row(
        modifier = modifier
            .height(40.dp)
            .clip(RoundedCornerShape(50))
            .background(m3SurfaceContainerHigh())
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        options.forEachIndexed { index, label ->
            val selected = index == selectedIndex
            val bg by animateColorAsState(
                targetValue = if (selected) accent else Color.Transparent,
                animationSpec = tween(durationMillis = 180, easing = OtoMotion.StandardEmphasized),
                label = "otoSegPillBg_$index"
            )
            val fg by animateColorAsState(
                targetValue = if (selected) onAccent else defaultTextColor,
                animationSpec = tween(durationMillis = 180, easing = OtoMotion.StandardEmphasized),
                label = "otoSegPillFg_$index"
            )

            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(34.dp)
                    .clip(RoundedCornerShape(50))
                    .background(bg)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { onSelect(index) }
                    .padding(horizontal = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    color = fg,
                    fontFamily = OtoBodyFont,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * Standard Material 3 Expressive button replacing all legacy RetroButton call sites.
 */
@Composable
fun OtoTonalButton(
    text: String,
    onClick: () -> Unit,
    filled: Boolean = false,
    destructive: Boolean = false,
    leadingIcon: (@Composable () -> Unit)? = null,
    height: Dp = 48.dp,
    cornerRadius: Dp = 24.dp,
    enabled: Boolean = true,
    contentDescription: String? = null,
    modifier: Modifier = Modifier
) {
    val accent = LocalAccentColor.current
    val bgColor = when {
        !enabled -> m3SubtleFill(0.10f)
        destructive && filled -> Color(0xFFDC3545)
        destructive -> Color(0xFFEF5350).copy(alpha = 0.14f)
        filled -> accent
        else -> m3SurfaceContainerHigh()
    }
    val fgColor = when {
        !enabled -> m3OnSurfaceVariant().copy(alpha = 0.50f)
        destructive && filled -> Color.White
        destructive -> Color(0xFFEF5350)
        filled -> resolveOnAccentColor(accent)
        else -> m3OnSurface()
    }
    val isIconOnly = text.isBlank() && leadingIcon != null
    val buttonModifier = if (contentDescription != null) {
        modifier.semantics { this.contentDescription = contentDescription }
    } else {
        modifier
    }

    TactileBox(
        onClick = { if (enabled) onClick() },
        pressedScale = if (enabled) 0.96f else 1f,
        contentPadding = PaddingValues(horizontal = if (isIconOnly) 0.dp else 16.dp),
        modifier = buttonModifier
            .height(height)
            .clip(RoundedCornerShape(cornerRadius))
            .background(bgColor)
    ) {
        if (isIconOnly) {
            leadingIcon?.invoke()
        } else {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (leadingIcon != null) {
                    leadingIcon()
                }
                Text(
                    text = text,
                    color = fgColor,
                    fontFamily = OtoBodyFont,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun OtoSectionEyebrow(
    text: String,
    modifier: Modifier = Modifier
) {
    val eyebrowAccent = m3SecondaryAccent()
    val upper = remember(text) { text.uppercase() }
    val eyebrowStyle = remember(eyebrowAccent) {
        TextStyle(
            color = eyebrowAccent,
            fontFamily = OtoBodyFont,
            fontWeight = FontWeight.Bold,
            fontSize = 11.sp,
            letterSpacing = 1.1.sp
        )
    }
    BasicText(
        text = upper,
        style = eyebrowStyle,
        maxLines = 1,
        softWrap = false,
        modifier = modifier
    )
}
