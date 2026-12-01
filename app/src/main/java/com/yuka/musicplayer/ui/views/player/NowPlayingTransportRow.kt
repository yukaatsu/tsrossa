package com.yuka.musicplayer.ui.views.player

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import com.yuka.musicplayer.model.RepeatMode
import com.yuka.musicplayer.ui.components.glyphs.GlyphNext
import com.yuka.musicplayer.ui.components.glyphs.GlyphPause
import com.yuka.musicplayer.ui.components.glyphs.GlyphPlay
import com.yuka.musicplayer.ui.components.glyphs.GlyphPrev
import com.yuka.musicplayer.ui.components.glyphs.GlyphRepeat
import com.yuka.musicplayer.ui.components.glyphs.GlyphRepeatOne
import com.yuka.musicplayer.ui.components.glyphs.GlyphShuffle
import com.yuka.musicplayer.ui.components.glyphs.TactileBox
import com.yuka.musicplayer.ui.theme.OtoMotion
import com.yuka.musicplayer.ui.theme.m3OnSurface
import com.yuka.musicplayer.ui.theme.m3OnSurfaceVariant
import com.yuka.musicplayer.ui.theme.m3SurfaceContainerHigh
import com.yuka.musicplayer.ui.theme.resolveOnAccentColor
import kotlinx.coroutines.launch

@Composable
internal fun NowPlayingTransportRow(
    isPlaying: Boolean,
    isShuffleEnabled: Boolean,
    repeatMode: RepeatMode,
    dynamicColor: Color,
    metrics: NowPlayingControlMetrics,
    onToggleShuffle: () -> Unit,
    onPlayPrev: () -> Unit,
    onTogglePlay: () -> Unit,
    onPlayNext: () -> Unit,
    onCycleRepeat: () -> Unit
) {
    val transportScope = rememberCoroutineScope()
    val prevNudge = remember { Animatable(0f) }
    val nextNudge = remember { Animatable(0f) }
    val onAccent = resolveOnAccentColor(dynamicColor)
    val skipBg = m3SurfaceContainerHigh()
    val skipGlyphSize = metrics.skipIconDp.dp
    val modeSize = metrics.modeButtonDp.dp
    val modeGlyphSize = metrics.modeIconDp.dp

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        TactileBox(
            onClick = onToggleShuffle,
            pressedScale = 0.88f,
            modifier = Modifier
                .size(modeSize)
                .clip(CircleShape)
                .background(if (isShuffleEnabled) dynamicColor.copy(alpha = 0.22f) else Color.Transparent)
        ) {
            GlyphShuffle(
                color = if (isShuffleEnabled) dynamicColor else m3OnSurfaceVariant().copy(alpha = 0.70f),
                modifier = Modifier.size(modeGlyphSize)
            )
        }

        TactileBox(
            onClick = {
                transportScope.launch {
                    prevNudge.animateTo(-5f, tween(durationMillis = 80))
                    prevNudge.animateTo(0f, spring(dampingRatio = 0.55f, stiffness = 520f))
                }
                onPlayPrev()
            },
            pressedScale = 0.88f,
            modifier = Modifier
                .size(metrics.skipSizeDp.dp)
                .clip(CircleShape)
                .background(skipBg)
        ) {
            GlyphPrev(
                color = m3OnSurface(),
                modifier = Modifier
                    .size(skipGlyphSize)
                    .graphicsLayer { translationX = prevNudge.value.dp.toPx() }
            )
        }

        val playPauseScale = remember { Animatable(1f) }
        val playShapeAnim = remember { Animatable(if (isPlaying) 1f else 0f) }
        LaunchedEffect(isPlaying) {
            playShapeAnim.animateTo(
                targetValue = if (isPlaying) 1f else 0f,
                animationSpec = OtoMotion.TactileSpring
            )
        }
        val maxRadiusDp = metrics.playSizeDp / 2f
        val minRadiusDp = 20f
        val cachedPlayShapes = remember(maxRadiusDp) {
            Array(11) { step ->
                val frac = step / 10f
                val rDp = maxRadiusDp + (minRadiusDp - maxRadiusDp) * frac
                RoundedCornerShape(rDp.dp)
            }
        }

        TactileBox(
            onClick = {
                transportScope.launch {
                    playPauseScale.animateTo(0.84f, tween(70))
                    playPauseScale.animateTo(1f, OtoMotion.TactileSpring)
                }
                onTogglePlay()
            },
            pressedScale = 0.90f,
            modifier = Modifier
                .size(metrics.playSizeDp.dp)
                .graphicsLayer {
                    scaleX = playPauseScale.value
                    scaleY = playPauseScale.value
                    val bucket = (playShapeAnim.value.coerceIn(0f, 1f) * 10f).roundToInt().coerceIn(0, 10)
                    shape = cachedPlayShapes[bucket]
                    clip = true
                }
                .background(dynamicColor)
        ) {
            AnimatedContent(
                targetState = isPlaying,
                transitionSpec = { OtoMotion.microFadeScaleTransition() },
                label = "nowPlayingPlayPauseIcon"
            ) { playing ->
                if (playing) {
                    GlyphPause(color = onAccent, modifier = Modifier.size(metrics.playIconDp.dp))
                } else {
                    Box(modifier = Modifier.padding(start = 3.dp)) {
                        GlyphPlay(color = onAccent, modifier = Modifier.size(metrics.playIconDp.dp))
                    }
                }
            }
        }

        TactileBox(
            onClick = {
                transportScope.launch {
                    nextNudge.animateTo(5f, tween(durationMillis = 80))
                    nextNudge.animateTo(0f, spring(dampingRatio = 0.55f, stiffness = 520f))
                }
                onPlayNext()
            },
            pressedScale = 0.88f,
            modifier = Modifier
                .size(metrics.skipSizeDp.dp)
                .clip(CircleShape)
                .background(skipBg)
        ) {
            GlyphNext(
                color = m3OnSurface(),
                modifier = Modifier
                    .size(skipGlyphSize)
                    .graphicsLayer { translationX = nextNudge.value.dp.toPx() }
            )
        }

        val isRepeatActive = repeatMode != RepeatMode.OFF
        TactileBox(
            onClick = onCycleRepeat,
            pressedScale = 0.88f,
            modifier = Modifier
                .size(modeSize)
                .clip(CircleShape)
                .background(if (isRepeatActive) dynamicColor.copy(alpha = 0.22f) else Color.Transparent)
        ) {
            Box(contentAlignment = Alignment.Center) {
                if (repeatMode == RepeatMode.ONE) {
                    GlyphRepeatOne(
                        color = dynamicColor,
                        modifier = Modifier.size(modeGlyphSize)
                    )
                } else {
                    GlyphRepeat(
                        color = if (isRepeatActive) dynamicColor else m3OnSurfaceVariant().copy(alpha = 0.70f),
                        modifier = Modifier.size(modeGlyphSize)
                    )
                }
            }
        }
    }
}
