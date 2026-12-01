package com.yuka.musicplayer.ui.dialogs.signalpath

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yuka.musicplayer.model.TrackInfo
import com.yuka.musicplayer.ui.diagnostics.DacTelemetryState
import com.yuka.musicplayer.ui.diagnostics.LiveSignalPathSnapshot
import com.yuka.musicplayer.ui.diagnostics.SignalPathStatus
import com.yuka.musicplayer.ui.diagnostics.evaluateSampleRateTransmission
import com.yuka.musicplayer.ui.diagnostics.resolveSignalPathStatus
import com.yuka.musicplayer.ui.theme.LocalAccentColor
import com.yuka.musicplayer.ui.theme.ModernSansFont
import com.yuka.musicplayer.ui.theme.OtoMonoFont
import com.yuka.musicplayer.ui.theme.OtoRadii
import com.yuka.musicplayer.ui.theme.m3GlassBorder
import com.yuka.musicplayer.ui.theme.m3OnSurface
import com.yuka.musicplayer.ui.theme.m3OnSurfaceVariant
import com.yuka.musicplayer.ui.theme.m3SubtleFill
import com.yuka.musicplayer.ui.theme.m3SurfaceContainerHigh
import com.yuka.musicplayer.ui.theme.m3SurfaceContainerLow

@Composable
internal fun signalPathAccentCardColor(): Color =
    LocalAccentColor.current.copy(alpha = 0.08f).compositeOver(m3SurfaceContainerLow())

@Composable
internal fun rememberPathStatus(
    track: TrackInfo,
    telemetry: DacTelemetryState,
    isDacConnected: Boolean,
    isPlaying: Boolean,
    fallbackHwActive: Boolean,
    snapshot: LiveSignalPathSnapshot,
    hasLiveSnapshot: Boolean
): SignalPathStatus {
    val srState = evaluateSampleRateTransmission(
        isPlaying = isPlaying,
        sourceSampleRate = track.sampleRateHz,
        outputSampleRate = telemetry.outputSampleRate,
        isSampleRateUnverified = telemetry.isSampleRateUnverified
    )
    val effectiveBitPerfect = if (isDacConnected && isPlaying && hasLiveSnapshot) {
        snapshot.bitPerfectDirectPass
    } else {
        telemetry.isBitPerfectDirectPass
    }
    val effectiveHwActive = if (isDacConnected && isPlaying && hasLiveSnapshot) {
        snapshot.hwVolumeActive
    } else {
        fallbackHwActive
    }
    return resolveSignalPathStatus(
        isDacConnected = isDacConnected,
        isPlaying = isPlaying,
        isBitPerfectDirectPass = effectiveBitPerfect,
        isHardwareVolumeActive = effectiveHwActive,
        sampleRateState = srState,
        isDeviceWedged = telemetry.isDeviceWedged,
        isHardwareVolumeLockedBySystem = telemetry.isHardwareVolumeLockedBySystem
    )
}

@Composable
internal fun SignalPathNodeCard(
    title: String,
    icon: @Composable () -> Unit,
    connectorActive: Boolean,
    connectorColor: Color,
    isLast: Boolean,
    titleColor: Color = m3OnSurface(),
    accentTint: Color? = null,
    trailingAction: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val lineColor = if (connectorActive) {
        connectorColor.copy(alpha = 0.50f)
    } else {
        m3OnSurfaceVariant().copy(alpha = 0.25f)
    }
    @Suppress("UNUSED_VARIABLE")
    val ignoredTint = accentTint
    val cardBg = signalPathAccentCardColor()

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min),
        verticalAlignment = Alignment.Top
    ) {
        Column(
            modifier = Modifier
                .width(28.dp)
                .fillMaxHeight()
                .padding(top = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier.size(22.dp),
                contentAlignment = Alignment.Center
            ) {
                icon()
            }
            if (!isLast) {
                Canvas(
                    modifier = Modifier
                        .width(12.dp)
                        .weight(1f)
                        .padding(top = 6.dp)
                ) {
                    val cx = size.width / 2f
                    val topY = 0f
                    val botY = (size.height - 2.dp.toPx()).coerceAtLeast(8f)
                    val strokeW = 1.5.dp.toPx()
                    drawLine(
                        color = lineColor,
                        start = Offset(cx, topY),
                        end = Offset(cx, botY),
                        strokeWidth = strokeW,
                        cap = StrokeCap.Round
                    )
                    if (botY > 12f) {
                        val arrowW = 3.2.dp.toPx()
                        val arrowH = 4.5.dp.toPx()
                        val arrowPath = Path().apply {
                            moveTo(cx - arrowW, botY - arrowH)
                            lineTo(cx, botY)
                            lineTo(cx + arrowW, botY - arrowH)
                        }
                        drawPath(
                            path = arrowPath,
                            color = lineColor,
                            style = Stroke(width = strokeW, cap = StrokeCap.Round)
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.width(8.dp))

        Column(
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(OtoRadii.GroupedOuter))
                .background(cardBg)
                .border(1.dp, m3GlassBorder(), RoundedCornerShape(OtoRadii.GroupedOuter))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    color = titleColor,
                    fontFamily = ModernSansFont,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (trailingAction != null) {
                    Spacer(modifier = Modifier.width(8.dp))
                    trailingAction()
                }
            }
            content()
        }
    }
}

@Composable
internal fun MicroStatusChip(
    label: String,
    accentColor: Color,
    highlighted: Boolean
) {
    val bg = if (highlighted) {
        accentColor.copy(alpha = 0.14f).compositeOver(m3SurfaceContainerHigh())
    } else {
        m3SubtleFill(0.06f)
    }
    val borderColor = if (highlighted) accentColor.copy(alpha = 0.35f) else m3GlassBorder()

    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(bg)
            .border(1.dp, borderColor, RoundedCornerShape(50))
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        Text(
            text = label,
            color = if (highlighted) accentColor else m3OnSurfaceVariant(),
            fontFamily = OtoMonoFont,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Medium
        )
    }
}
