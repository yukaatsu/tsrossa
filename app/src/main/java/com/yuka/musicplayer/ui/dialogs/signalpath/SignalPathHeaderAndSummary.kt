package com.yuka.musicplayer.ui.dialogs.signalpath

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yuka.musicplayer.model.TrackInfo
import com.yuka.musicplayer.ui.components.glyphs.GlyphDspStack
import com.yuka.musicplayer.ui.components.glyphs.GlyphSignalPulse
import com.yuka.musicplayer.ui.components.glyphs.GlyphUsbDac
import com.yuka.musicplayer.ui.components.OtoCastEqBars
import com.yuka.musicplayer.ui.components.OtoGroupedCard
import com.yuka.musicplayer.ui.components.glyphs.TactileBox
import com.yuka.musicplayer.ui.components.resolveSignalPathAccentColor
import com.yuka.musicplayer.ui.diagnostics.ConnectedDacIdentity
import com.yuka.musicplayer.ui.diagnostics.DacTelemetryState
import com.yuka.musicplayer.ui.diagnostics.LiveSignalPathSnapshot
import com.yuka.musicplayer.ui.diagnostics.SignalPathStatus
import com.yuka.musicplayer.ui.diagnostics.buildActiveDspSummaryTags
import com.yuka.musicplayer.ui.diagnostics.formatSampleRateKhz
import com.yuka.musicplayer.ui.theme.GroupedCardPosition
import com.yuka.musicplayer.ui.theme.ModernSansFont
import com.yuka.musicplayer.ui.theme.OtoMonoFont
import com.yuka.musicplayer.ui.theme.OtoRadii
import com.yuka.musicplayer.ui.theme.m3GlassBorder
import com.yuka.musicplayer.ui.theme.m3OnSurface
import com.yuka.musicplayer.ui.theme.m3OnSurfaceVariant
import com.yuka.musicplayer.ui.theme.m3SurfaceContainer
import com.yuka.musicplayer.ui.theme.m3SurfaceContainerHigh
import com.yuka.musicplayer.ui.theme.m3SurfaceContainerLow
import kotlin.math.abs

@Composable
internal fun SignalPathHeader(
    track: TrackInfo,
    telemetry: DacTelemetryState,
    isDacConnected: Boolean,
    isPlaying: Boolean,
    fallbackHwActive: Boolean,
    snapshotProvider: () -> LiveSignalPathSnapshot,
    hasLiveSnapshotProvider: () -> Boolean
) {
    val snap = snapshotProvider()
    val status = rememberPathStatus(
        track = track,
        telemetry = telemetry,
        isDacConnected = isDacConnected,
        isPlaying = isPlaying,
        fallbackHwActive = fallbackHwActive,
        snapshot = snap,
        hasLiveSnapshot = hasLiveSnapshotProvider()
    )
    val statusColor = resolveSignalPathAccentColor(status)
    val pillLabel = when (status) {
        SignalPathStatus.BIT_PERFECT -> "BIT-PERFECT"
        SignalPathStatus.HYBRID_UAC_TRIM -> "HYBRID HW UAC"
        SignalPathStatus.UNIVERSAL_DSP -> "64-BIT DSP"
        SignalPathStatus.WARNING -> "CLOCK WARNING"
        SignalPathStatus.NO_DAC -> "NO USB DAC"
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Audio Info",
                color = m3OnSurface(),
                fontFamily = ModernSansFont,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Signal Path & Engine Audit",
                color = m3OnSurfaceVariant(),
                fontFamily = ModernSansFont,
                fontSize = 12.sp
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(statusColor.copy(alpha = 0.16f).compositeOver(m3SurfaceContainer()))
                .border(1.dp, statusColor.copy(alpha = 0.35f), RoundedCornerShape(50))
                .padding(horizontal = 10.dp, vertical = 5.dp)
        ) {
            Text(
                text = pillLabel,
                color = statusColor,
                fontFamily = OtoMonoFont,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.4.sp
            )
        }
    }
}

@Composable
internal fun SignalPathCastHeroCard(
    track: TrackInfo,
    dacIdentity: ConnectedDacIdentity,
    telemetry: DacTelemetryState,
    isDacConnected: Boolean,
    isPlaying: Boolean,
    fallbackHwActive: Boolean,
    snapshotProvider: () -> LiveSignalPathSnapshot,
    hasLiveSnapshotProvider: () -> Boolean,
    onTriggerDacWarmup: () -> Unit = {}
) {
    val snap = snapshotProvider()
    val hasLive = hasLiveSnapshotProvider()
    val status = rememberPathStatus(
        track = track,
        telemetry = telemetry,
        isDacConnected = isDacConnected,
        isPlaying = isPlaying,
        fallbackHwActive = fallbackHwActive,
        snapshot = snap,
        hasLiveSnapshot = hasLive
    )
    val statusColor = resolveSignalPathAccentColor(status)
    val routeTitle = if (isDacConnected) dacIdentity.displayName.ifBlank { "External USB DAC" } else "Internal Audio Output"
    val srcSr = if (isDacConnected && telemetry.sourceSampleRate > 0) telemetry.sourceSampleRate else track.sampleRateHz
    val outSr = if (isDacConnected && telemetry.outputSampleRate > 0) telemetry.outputSampleRate else srcSr
    val routeSub = if (isDacConnected) {
        "${formatSampleRateKhz(srcSr)} -> ${formatSampleRateKhz(outSr)}"
    } else {
        "Connect a USB DAC for direct UAC2 output"
    }

    OtoGroupedCard(
        position = GroupedCardPosition.SINGLE,
        containerColor = signalPathAccentCardColor()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(statusColor.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                GlyphUsbDac(color = statusColor, modifier = Modifier.size(22.dp))
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = routeTitle,
                    color = m3OnSurface(),
                    fontFamily = ModernSansFont,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = routeSub,
                    color = if (isDacConnected) statusColor else m3OnSurfaceVariant(),
                    fontFamily = OtoMonoFont,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            OtoCastEqBars(
                isPlaying = isPlaying && isDacConnected,
                color = statusColor
            )
        }
        if (isDacConnected) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 14.dp, end = 14.dp, bottom = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Hardware Pre-Conditioning",
                    color = m3OnSurfaceVariant(),
                    fontFamily = OtoMonoFont,
                    fontSize = 10.5.sp
                )
                TactileBox(
                    onClick = onTriggerDacWarmup,
                    pressedScale = 0.94f,
                    contentPadding = PaddingValues(horizontal = 12.dp),
                    modifier = Modifier
                        .height(30.dp)
                        .clip(RoundedCornerShape(50))
                        .background(statusColor.copy(alpha = 0.18f))
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        GlyphSignalPulse(color = statusColor, modifier = Modifier.size(13.dp))
                        Text(
                            text = "Warm Up DAC",
                            color = statusColor,
                            fontFamily = ModernSansFont,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 11.sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun SignalPathBottomSummaryCards(
    track: TrackInfo,
    telemetry: DacTelemetryState,
    isDacConnected: Boolean,
    isPlaying: Boolean,
    currentVolume: Float,
    fallbackHwActive: Boolean,
    snapshotProvider: () -> LiveSignalPathSnapshot,
    hasLiveSnapshotProvider: () -> Boolean
) {
    val snap = snapshotProvider()
    val hasLive = hasLiveSnapshotProvider()
    val status = rememberPathStatus(
        track = track,
        telemetry = telemetry,
        isDacConnected = isDacConnected,
        isPlaying = isPlaying,
        fallbackHwActive = fallbackHwActive,
        snapshot = snap,
        hasLiveSnapshot = hasLive
    )
    val statusColor = resolveSignalPathAccentColor(status)
    val leftTitle = when (status) {
        SignalPathStatus.BIT_PERFECT -> "Bit-Perfect"
        SignalPathStatus.HYBRID_UAC_TRIM -> "Hybrid UAC"
        SignalPathStatus.UNIVERSAL_DSP -> "64-Bit DSP"
        SignalPathStatus.WARNING -> "Clock Warn"
        SignalPathStatus.NO_DAC -> "No DAC"
    }
    val leftSub = when (status) {
        SignalPathStatus.BIT_PERFECT -> "Integer Direct"
        SignalPathStatus.HYBRID_UAC_TRIM -> "HW + Fine-Trim"
        SignalPathStatus.UNIVERSAL_DSP -> "Float64 Pipeline"
        SignalPathStatus.WARNING -> "Check USB Clock"
        SignalPathStatus.NO_DAC -> "Standby"
    }

    val bitPerfectNow = if (hasLive) snap.bitPerfectDirectPass else telemetry.isBitPerfectDirectPass
    val hwActiveNow = if (hasLive) snap.hwVolumeActive else fallbackHwActive
    val volAttenuating = !hwActiveNow && (abs(snap.dspGainDb) >= 0.05f || currentVolume < 0.999f)
    val rightValue = buildActiveDspSummaryTags(
        isDacConnected = isDacConnected,
        isBitPerfectDirectPass = bitPerfectNow,
        isHardwareVolumeActive = hwActiveNow,
        isPeqEffective = snap.peqEffective,
        isCompEffective = snap.compEffective,
        isVolumeAttenuating = volAttenuating
    )
    val rightSub = when {
        !isDacConnected -> "Standby"
        bitPerfectNow -> "Direct Pass"
        else -> "64-Bit Float"
    }
    val rightIconTint = if (!isDacConnected || bitPerfectNow) {
        m3OnSurfaceVariant()
    } else {
        resolveSignalPathAccentColor(SignalPathStatus.UNIVERSAL_DSP)
    }

    val cardBg = signalPathAccentCardColor()
    val cardBorder = m3GlassBorder()

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(OtoRadii.GroupedOuter))
                .background(cardBg)
                .border(1.dp, cardBorder, RoundedCornerShape(OtoRadii.GroupedOuter))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                GlyphSignalPulse(color = statusColor, modifier = Modifier.size(16.dp))
                Text(
                    text = "SIGNAL PATH",
                    color = m3OnSurfaceVariant(),
                    fontFamily = OtoMonoFont,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            Text(
                text = leftTitle,
                color = if (status == SignalPathStatus.NO_DAC) m3OnSurfaceVariant() else statusColor,
                fontFamily = ModernSansFont,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = leftSub,
                color = m3OnSurfaceVariant(),
                fontFamily = OtoMonoFont,
                fontSize = 10.5.sp
            )
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(OtoRadii.GroupedOuter))
                .background(cardBg)
                .border(1.dp, cardBorder, RoundedCornerShape(OtoRadii.GroupedOuter))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                GlyphDspStack(color = rightIconTint, modifier = Modifier.size(16.dp))
                Text(
                    text = "ACTIVE DSP",
                    color = m3OnSurfaceVariant(),
                    fontFamily = OtoMonoFont,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            Text(
                text = rightValue,
                color = m3OnSurface(),
                fontFamily = ModernSansFont,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = rightSub,
                color = m3OnSurfaceVariant(),
                fontFamily = OtoMonoFont,
                fontSize = 10.5.sp
            )
        }
    }
}
