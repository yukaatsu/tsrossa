package com.yuka.musicplayer.ui.components.nav

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.yuka.musicplayer.ui.app.OtoSheetChoreography
import com.yuka.musicplayer.ui.theme.LocalAccentColor
import com.yuka.musicplayer.ui.theme.OtoMotion
import com.yuka.musicplayer.ui.theme.resolveOnAccentColor
import kotlinx.coroutines.launch
import com.yuka.musicplayer.ui.components.glyphs.GlyphPause
import com.yuka.musicplayer.ui.components.glyphs.GlyphPlay
import com.yuka.musicplayer.ui.components.glyphs.TactileBox

private const val MINI_PLAY_BUTTON_SIZE_DP = 38f
private const val MINI_PLAY_END_PADDING_DP = 14f
private const val MINI_PLAY_TOP_OFFSET_DP = 13f
private const val MINI_PLAY_SLIDE_DISTANCE_DP = MINI_PLAY_BUTTON_SIZE_DP + MINI_PLAY_END_PADDING_DP

@Composable
internal fun MiniPlayerTransportControls(
    isPlaying: Boolean,
    dynamicColor: Color,
    sheetProgressProvider: () -> Float,
    onTogglePlay: () -> Unit
) {
    val currentSheetProgressProvider by rememberUpdatedState(sheetProgressProvider)
    val playPauseScale = remember { Animatable(1f) }
    val playPauseCornerRadius by animateDpAsState(
        targetValue = if (isPlaying) 12.dp else 19.dp,
        animationSpec = spring(
            dampingRatio = OtoMotion.TactileSpring.dampingRatio,
            stiffness = OtoMotion.TactileSpring.stiffness
        ),
        label = "miniPlayerShape"
    )
    val miniPlayerScope = rememberCoroutineScope()

    Row(
        modifier = Modifier.graphicsLayer {
            alpha = if (currentSheetProgressProvider() > 0.0005f) 0f else 1f
        },
        verticalAlignment = Alignment.CenterVertically
    ) {
        TactileBox(
            onClick = {
                miniPlayerScope.launch {
                    playPauseScale.animateTo(0.78f, tween(75))
                    playPauseScale.animateTo(1f, OtoMotion.TactileSpring)
                }
                onTogglePlay()
            },
            pressedScale = 0.88f,
            modifier = Modifier
                .size(MINI_PLAY_BUTTON_SIZE_DP.dp)
                .graphicsLayer {
                    scaleX = playPauseScale.value
                    scaleY = playPauseScale.value
                }
                .clip(RoundedCornerShape(playPauseCornerRadius))
                .background(dynamicColor)
        ) {
            val iconColor = resolveOnAccentColor(dynamicColor)
            AnimatedContent(
                targetState = isPlaying,
                transitionSpec = { OtoMotion.microFadeScaleTransition() },
                label = "miniPlayerPlayPauseIcon"
            ) { playing ->
                if (playing) {
                    GlyphPause(color = iconColor, modifier = Modifier.size(16.dp))
                } else {
                    Box(modifier = Modifier.padding(start = 2.dp)) {
                        GlyphPlay(color = iconColor, modifier = Modifier.size(16.dp))
                    }
                }
            }
        }
    }
}

/**
 * Touch-passthrough horizontal Play/Pause transition overlay mounted at `zIndex(2f)` inside the sheet.
 * Cancels sheet vertical travel so Play/Pause slides purely right on swipe-up and left on swipe-down.
 */
@Composable
internal fun MiniPlayerPlaySlideOverlay(
    isPlaying: Boolean,
    sheetProgressProvider: () -> Float,
    travelHeightPx: Float,
    isColdStartExpand: Boolean,
    dockedChromeVisibilityProvider: () -> Float,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val currentSheetProgressProvider by rememberUpdatedState(sheetProgressProvider)
    val currentDockedChromeVisibilityProvider by rememberUpdatedState(dockedChromeVisibilityProvider)
    val dynamicColor by animateColorAsState(
        targetValue = LocalAccentColor.current,
        animationSpec = tween(durationMillis = OtoMotion.MicroEnterMs, easing = OtoMotion.StandardEmphasized),
        label = "miniPlayOverlayAccent"
    )
    val playPauseCornerRadius by animateDpAsState(
        targetValue = if (isPlaying) 12.dp else 19.dp,
        animationSpec = spring(
            dampingRatio = OtoMotion.TactileSpring.dampingRatio,
            stiffness = OtoMotion.TactileSpring.stiffness
        ),
        label = "miniPlayOverlayShape"
    )
    val maxSlideRightPx = with(density) { MINI_PLAY_SLIDE_DISTANCE_DP.dp.toPx() }
    val iconColor = resolveOnAccentColor(dynamicColor)

    Box(
        modifier = modifier
            .padding(top = MINI_PLAY_TOP_OFFSET_DP.dp, end = MINI_PLAY_END_PADDING_DP.dp)
            .size(MINI_PLAY_BUTTON_SIZE_DP.dp)
            .graphicsLayer {
                val frame = OtoSheetChoreography.computeMiniPlayExitFrame(
                    p = currentSheetProgressProvider(),
                    maxSlideRightPx = maxSlideRightPx,
                    travelHeightPx = travelHeightPx
                )
                val chromeVis = currentDockedChromeVisibilityProvider().coerceIn(0f, 1f)
                if (isColdStartExpand || !frame.visible || chromeVis <= 0.01f) {
                    alpha = 0f
                } else {
                    alpha = frame.alpha * chromeVis
                    translationX = frame.translationXPx
                    translationY = frame.counterTranslationYPx
                }
            }
            .clip(RoundedCornerShape(playPauseCornerRadius))
            .background(dynamicColor),
        contentAlignment = Alignment.Center
    ) {
        if (isPlaying) {
            GlyphPause(color = iconColor, modifier = Modifier.size(16.dp))
        } else {
            Box(modifier = Modifier.padding(start = 2.dp)) {
                GlyphPlay(color = iconColor, modifier = Modifier.size(16.dp))
            }
        }
    }
}

@Composable
internal fun OtoMiniPlayerBottomProgress(
    positionProvider: () -> Double,
    durationSeconds: Double,
    dynamicColor: Color,
    modifier: Modifier = Modifier
) {
    val currentPositionProvider by rememberUpdatedState(positionProvider)
    Canvas(modifier = modifier.graphicsLayer {}) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas
        val cy = h / 2f

        drawLine(
            color = dynamicColor.copy(alpha = 0.16f),
            start = Offset(0f, cy),
            end = Offset(w, cy),
            strokeWidth = h
        )

        val currentPos = currentPositionProvider()
        val progress = if (durationSeconds > 0.0) {
            (currentPos / durationSeconds).toFloat().coerceIn(0f, 1f)
        } else {
            0f
        }
        if (progress > 0f) {
            drawLine(
                color = dynamicColor,
                start = Offset(0f, cy),
                end = Offset(w * progress, cy),
                strokeWidth = h
            )
        }
    }
}
