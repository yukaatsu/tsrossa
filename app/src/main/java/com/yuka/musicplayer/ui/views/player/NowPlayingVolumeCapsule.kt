package com.yuka.musicplayer.ui.views.player

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yuka.musicplayer.ui.components.glyphs.GlyphAdd
import com.yuka.musicplayer.ui.components.glyphs.GlyphMinus
import com.yuka.musicplayer.ui.components.glyphs.GlyphVolume
import com.yuka.musicplayer.ui.components.glyphs.GlyphVolumeMute
import com.yuka.musicplayer.ui.components.glyphs.TactileBox
import com.yuka.musicplayer.ui.theme.OtoMonoFont
import com.yuka.musicplayer.ui.theme.m3OnSurface
import com.yuka.musicplayer.ui.theme.m3SubtleFill
import com.yuka.musicplayer.ui.theme.m3SurfaceContainer
import kotlin.math.abs
import kotlin.math.roundToInt

private val VolumeCapsuleShape = RoundedCornerShape(25.dp)

@Composable
internal fun NowPlayingVolumeCapsule(
    currentVolume: Float,
    dynamicColor: Color,
    animatedVolumeFill: Float,
    volumePulseAnim: Animatable<Float, AnimationVector1D>,
    metrics: NowPlayingControlMetrics,
    onVolumeChange: (Float) -> Unit,
    triggerVolumePulse: (Float) -> Unit,
    onOpenVolumeModal: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isBitPerfect = currentVolume >= 0.999f
    val volPercent = (currentVolume * 100).roundToInt()
    val pulseMag = abs(volumePulseAnim.value)
    val stepDelta = 1
    val volReadout = remember(volPercent, isBitPerfect) {
        if (isBitPerfect) "0 dBFS" else "$volPercent%"
    }

    Box(
        modifier = modifier
            .height(metrics.bottomRowHeightDp.dp)
            .graphicsLayer {
                scaleX = 1f + (0.025f * pulseMag)
                scaleY = 1f + (0.040f * pulseMag)
                translationX = volumePulseAnim.value * 4.dp.toPx()
            }
            .clip(VolumeCapsuleShape)
            .background(m3SurfaceContainer())
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(animatedVolumeFill)
                .fillMaxHeight()
                .background(dynamicColor.copy(alpha = 0.16f + 0.12f * pulseMag))
        )

        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            TactileBox(
                onClick = {
                    val newVol = ((volPercent - stepDelta).coerceIn(0, 100)) / 100f
                    onVolumeChange(newVol)
                    triggerVolumePulse(-1f)
                },
                pressedScale = 0.85f,
                modifier = Modifier
                    .size(metrics.volumeStepButtonDp.dp)
                    .clip(CircleShape)
                    .background(m3SubtleFill(0.08f))
            ) {
                GlyphMinus(color = m3OnSurface(), modifier = Modifier.size(metrics.volumeIconDp.dp))
            }

            TactileBox(
                onClick = onOpenVolumeModal,
                onLongClick = onOpenVolumeModal,
                pressedScale = 0.92f,
                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(50))
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (volPercent == 0 && !isBitPerfect) {
                        GlyphVolumeMute(
                            color = m3OnSurface().copy(alpha = 0.5f),
                            modifier = Modifier.size(metrics.volumeIconDp.dp)
                        )
                    } else {
                        GlyphVolume(
                            color = if (isBitPerfect) dynamicColor else m3OnSurface(),
                            modifier = Modifier.size(metrics.volumeIconDp.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = volReadout,
                        color = if (isBitPerfect) dynamicColor else m3OnSurface(),
                        fontFamily = OtoMonoFont,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                }
            }

            TactileBox(
                onClick = {
                    val newVol = ((volPercent + stepDelta).coerceIn(0, 100)) / 100f
                    onVolumeChange(newVol)
                    triggerVolumePulse(1f)
                },
                pressedScale = 0.85f,
                modifier = Modifier
                    .size(metrics.volumeStepButtonDp.dp)
                    .clip(CircleShape)
                    .background(m3SubtleFill(0.08f))
            ) {
                GlyphAdd(color = m3OnSurface(), modifier = Modifier.size(metrics.volumeIconDp.dp))
            }
        }
    }
}
