package com.yuka.musicplayer.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import com.yuka.musicplayer.ui.theme.GroupedCardPosition
import com.yuka.musicplayer.ui.theme.LocalAccentColor
import com.yuka.musicplayer.ui.theme.OtoBodyFont
import com.yuka.musicplayer.ui.theme.OtoDisplayFont
import com.yuka.musicplayer.ui.theme.OtoMotion
import com.yuka.musicplayer.ui.theme.m3OnSurface
import com.yuka.musicplayer.ui.theme.m3OnSurfaceVariant
import com.yuka.musicplayer.ui.theme.m3SubtleFill
import com.yuka.musicplayer.ui.theme.m3SurfaceContainerHigh
import com.yuka.musicplayer.ui.theme.m3SurfaceContainerLow
import com.yuka.musicplayer.ui.theme.otoGroupedCardShape
import com.yuka.musicplayer.ui.theme.resolveOnAccentColor
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlin.math.PI
import kotlin.math.sin

/**
 * Material 3 Expressive Sheet Chrome mirroring Oto Music res/layout/a3.xml:
 * - Uppercase accent eyebrow (11.sp)
 * - Bold display title (22.sp) + optional trailing widget (pill toggle, copy/share, badge)
 * - Optional supporting description
 */
@Composable
fun OtoM3ESheetChrome(
    eyebrow: String? = null,
    title: String,
    description: String? = null,
    trailing: (@Composable () -> Unit)? = null,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val accent = LocalAccentColor.current
    Column(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    if (!eyebrow.isNullOrBlank()) {
                        Text(
                            text = eyebrow.uppercase(),
                            color = accent,
                            fontFamily = OtoBodyFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            letterSpacing = 1.1.sp,
                            maxLines = 1
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                    }
                    Text(
                        text = title,
                        color = m3OnSurface(),
                        fontFamily = OtoDisplayFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 22.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (trailing != null) {
                    Spacer(modifier = Modifier.width(12.dp))
                    trailing()
                }
            }
            if (!description.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = description,
                    color = m3OnSurfaceVariant(),
                    fontFamily = OtoBodyFont,
                    fontSize = 13.sp,
                    lineHeight = 18.sp
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        content()
    }
}

/**
 * Material 3 Expressive Dialog Scaffold mirroring Oto Music DialogScaffold (res/layout/i7.xml + cn.xml):
 * - Header with optional contextual icon + bold title + description
 * - Hairline tonal dividers framing body content
 * - 48.dp pill negative/positive action buttons with WCAG AA contrast foreground
 */
@Composable
fun OtoDialogScaffold(
    title: String,
    description: String? = null,
    icon: (@Composable () -> Unit)? = null,
    negativeText: String? = null,
    onNegative: (() -> Unit)? = null,
    positiveText: String,
    onPositive: () -> Unit,
    positiveDestructive: Boolean = false,
    positiveEnabled: Boolean = true,
    modifier: Modifier = Modifier,
    content: (@Composable ColumnScope.() -> Unit)? = null
) {
    val accent = LocalAccentColor.current
    val dividerColor = m3OnSurface().copy(alpha = 0.08f)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (icon != null) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            if (positiveDestructive) Color(0xFFEF5350).copy(alpha = 0.14f)
                            else accent.copy(alpha = 0.14f)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    icon()
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    color = m3OnSurface(),
                    fontFamily = OtoDisplayFont,
                    fontWeight = FontWeight.Bold,
                    fontSize = 19.sp
                )
                if (!description.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = description,
                        color = m3OnSurfaceVariant(),
                        fontFamily = OtoBodyFont,
                        fontSize = 13.sp,
                        lineHeight = 18.sp
                    )
                }
            }
        }

        if (content != null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp)
                    .height(1.dp)
                    .background(dividerColor)
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 14.dp)
            ) {
                content()
            }
        } else {
            Spacer(modifier = Modifier.height(10.dp))
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(dividerColor)
        )

        Spacer(modifier = Modifier.height(14.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (!negativeText.isNullOrBlank() && onNegative != null) {
                OtoTonalButton(
                    text = negativeText,
                    onClick = onNegative,
                    filled = false,
                    modifier = Modifier.weight(1f)
                )
            }
            OtoTonalButton(
                text = positiveText,
                onClick = onPositive,
                filled = true,
                destructive = positiveDestructive,
                enabled = positiveEnabled,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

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
    val baseModifier = modifier
        .fillMaxWidth()
        .clip(shape)
        .background(containerColor)
        .then(
            if (onClick != null) {
                Modifier.clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onClick
                )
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

    TactileBox(
        onClick = { if (enabled) onClick() },
        pressedScale = if (enabled) 0.96f else 1f,
        modifier = modifier
            .height(height)
            .clip(RoundedCornerShape(cornerRadius))
            .background(bgColor)
            .padding(horizontal = 16.dp)
    ) {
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

@Composable
fun OtoSectionEyebrow(
    text: String,
    modifier: Modifier = Modifier
) {
    val accent = LocalAccentColor.current
    Text(
        text = text.uppercase(),
        color = accent,
        fontFamily = OtoBodyFont,
        fontWeight = FontWeight.Bold,
        fontSize = 11.sp,
        letterSpacing = 1.1.sp,
        maxLines = 1,
        modifier = modifier
    )
}

/**
 * Oto CastEqBarsView-inspired 3-bar equalizer visualizer for the active USB DAC hero card.
 * Automatically runs at 0 FPS / 0% CPU when paused or lifecycle is not RESUMED.
 */
@Composable
fun OtoCastEqBars(
    isPlaying: Boolean,
    color: Color,
    modifier: Modifier = Modifier.size(width = 22.dp, height = 18.dp)
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    var animTimeSec by remember { mutableLongStateOf(0L) }

    LaunchedEffect(isPlaying) {
        if (!isPlaying) return@LaunchedEffect
        val startNanos = System.nanoTime()
        var lastEmittedNanos = 0L
        while (isActive) {
            if (!lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                delay(250L)
                continue
            }
            withFrameNanos { now ->
                if (now - lastEmittedNanos >= 33_000_000L) {
                    animTimeSec = (now - startNanos) / 1_000_000L
                    lastEmittedNanos = now
                }
            }
        }
    }

    Canvas(modifier = modifier) {
        val barCount = 3
        val gap = size.width * 0.16f
        val barWidth = (size.width - gap * (barCount - 1)) / barCount
        val phases = floatArrayOf(0.0f, 1.4f, 2.7f)
        val freqs = floatArrayOf(1.0f, 1.35f, 0.85f)
        val idleHeights = floatArrayOf(0.45f, 0.72f, 0.36f)
        val t = (animTimeSec / 1000f) * 5.2f

        for (i in 0 until barCount) {
            val frac = if (isPlaying) {
                val raw = 0.5f + 0.5f * sin((t * freqs[i] + phases[i]).toDouble()).toFloat()
                0.26f + 0.74f * raw
            } else {
                idleHeights[i]
            }
            val barH = size.height * frac
            val left = i * (barWidth + gap)
            drawRoundRect(
                color = color,
                topLeft = Offset(left, size.height - barH),
                size = Size(barWidth, barH),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
            )
        }
    }
}
