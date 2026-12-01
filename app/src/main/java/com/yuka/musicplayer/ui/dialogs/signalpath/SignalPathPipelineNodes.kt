package com.yuka.musicplayer.ui.dialogs.signalpath

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yuka.musicplayer.audio.AudioMathModels
import com.yuka.musicplayer.model.TrackInfo
import com.yuka.musicplayer.ui.components.glyphs.GlyphAudioFile
import com.yuka.musicplayer.ui.components.glyphs.GlyphDecoderCpu
import com.yuka.musicplayer.ui.components.glyphs.GlyphDirectUsbLink
import com.yuka.musicplayer.ui.components.glyphs.GlyphUsbDac
import com.yuka.musicplayer.ui.components.glyphs.GlyphVolume
import com.yuka.musicplayer.ui.components.glyphs.GlyphVolumeMute
import com.yuka.musicplayer.ui.components.glyphs.GlyphWarning
import com.yuka.musicplayer.ui.components.glyphs.TactileBox
import com.yuka.musicplayer.ui.components.resolveSignalPathAccentColor
import com.yuka.musicplayer.ui.diagnostics.ConnectedDacIdentity
import com.yuka.musicplayer.ui.diagnostics.DacTelemetryState
import com.yuka.musicplayer.ui.diagnostics.LiveSignalPathSnapshot
import com.yuka.musicplayer.ui.diagnostics.SampleRateTransmissionState
import com.yuka.musicplayer.ui.diagnostics.SignalPathStatus
import com.yuka.musicplayer.ui.diagnostics.evaluateSampleRateTransmission
import com.yuka.musicplayer.ui.diagnostics.formatDbReadout
import com.yuka.musicplayer.ui.diagnostics.formatSampleRateKhz
import com.yuka.musicplayer.ui.diagnostics.formatUsbBufferProfileLabel
import com.yuka.musicplayer.ui.theme.ModernSansFont
import com.yuka.musicplayer.ui.theme.OtoMonoFont
import com.yuka.musicplayer.ui.theme.m3OnSurface
import com.yuka.musicplayer.ui.theme.m3OnSurfaceVariant
import com.yuka.musicplayer.ui.theme.m3SurfaceContainerHigh
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SignalPathSourceNode(
    track: TrackInfo,
    telemetry: DacTelemetryState,
    isDacConnected: Boolean,
    snapshotProvider: () -> LiveSignalPathSnapshot
) {
    val snap = snapshotProvider()
    val channels = if (isDacConnected && snap.liveChannels > 0) snap.liveChannels else track.channels.coerceAtLeast(1)
    val srcSr = if (isDacConnected && telemetry.sourceSampleRate > 0) telemetry.sourceSampleRate else track.sampleRateHz
    val srcBits = if (isDacConnected && telemetry.sourceBitDepth > 0) telemetry.sourceBitDepth else track.bitDepth
    val isFloat = track.isFloatPcm || (isDacConnected && snap.sourceIsFloatPcm)
    val bitrateText = if (track.bitrateKbps > 0) "${track.bitrateKbps} kbps (avg)" else "Lossless PCM"
    val bitDepthLabel = when {
        srcBits > 0 && isFloat -> "${srcBits}-bit Float"
        srcBits > 0 -> "${srcBits}-bit"
        else -> "Standard PCM"
    }

    SignalPathNodeCard(
        title = "Source (Audio Info)",
        icon = { GlyphAudioFile(color = m3OnSurface(), modifier = Modifier.size(20.dp)) },
        connectorActive = true,
        connectorColor = m3OnSurfaceVariant().copy(alpha = 0.35f),
        isLast = false
    ) {
        Text(
            text = "${track.codec.uppercase()} • ${channels}ch • $bitrateText",
            color = m3OnSurface(),
            fontFamily = OtoMonoFont,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Medium
        )
        Text(
            text = "${formatSampleRateKhz(srcSr)} • $bitDepthLabel",
            color = m3OnSurfaceVariant(),
            fontFamily = OtoMonoFont,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Medium
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (isDacConnected) {
                val gaplessActive = snap.hasNextTrack
                val chipAccent = if (gaplessActive) {
                    resolveSignalPathAccentColor(SignalPathStatus.BIT_PERFECT)
                } else {
                    m3OnSurfaceVariant()
                }
                MicroStatusChip(
                    label = if (gaplessActive) "Gapless Ready" else "Gapless: Idle",
                    accentColor = chipAccent,
                    highlighted = gaplessActive
                )
            }
            if (track.isMqa) {
                MicroStatusChip(
                    label = "MQA Flagged (Passthrough)",
                    accentColor = m3OnSurfaceVariant(),
                    highlighted = false
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SignalPathDecoderNode(
    track: TrackInfo,
    telemetry: DacTelemetryState,
    usbBufferProfile: Int,
    isDacConnected: Boolean,
    isPlaying: Boolean,
    fallbackHwActive: Boolean,
    snapshotProvider: () -> LiveSignalPathSnapshot,
    hasLiveSnapshotProvider: () -> Boolean
) {
    val snap = snapshotProvider()
    val connectorColor = resolveSignalPathAccentColor(
        rememberPathStatus(
            track = track,
            telemetry = telemetry,
            isDacConnected = isDacConnected,
            isPlaying = isPlaying,
            fallbackHwActive = fallbackHwActive,
            snapshot = snap,
            hasLiveSnapshot = hasLiveSnapshotProvider()
        )
    )
    val decoderName = when (track.codec.uppercase()) {
        "FLAC" -> "dr_flac (Native C++17)"
        "WAV", "WAVE" -> "dr_wav (Native C++17)"
        else -> "${track.codec.uppercase()} (Native C++17)"
    }
    val bufferBaseLabel = formatUsbBufferProfileLabel(usbBufferProfile)
    val dmaDetail = if (isDacConnected && snap.activeIsoTransfers > 0 && snap.activeIsoPacketsPerTransfer > 0) {
        "$bufferBaseLabel (${snap.activeIsoTransfers}×${snap.activeIsoPacketsPerTransfer} URBs)"
    } else {
        bufferBaseLabel
    }

    SignalPathNodeCard(
        title = "Decoder & Buffer",
        icon = { GlyphDecoderCpu(color = m3OnSurface(), modifier = Modifier.size(20.dp)) },
        connectorActive = isDacConnected,
        connectorColor = connectorColor,
        isLast = false
    ) {
        Text(
            text = "Decoder: $decoderName",
            color = m3OnSurface(),
            fontFamily = OtoMonoFont,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Medium
        )
        Text(
            text = "64 MB Sliding PCM Ring Buffer • ISO DMA: $dmaDetail",
            color = m3OnSurfaceVariant(),
            fontFamily = OtoMonoFont,
            fontSize = 11.sp
        )
        if (isDacConnected) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val green = resolveSignalPathAccentColor(SignalPathStatus.BIT_PERFECT)
                val cyan = resolveSignalPathAccentColor(SignalPathStatus.UNIVERSAL_DSP)
                if (snap.isMlockActive) {
                    MicroStatusChip(label = "mlock() Pinned", accentColor = green, highlighted = true)
                }
                if (snap.isRtSchedFifoActive) {
                    MicroStatusChip(label = "SCHED_FIFO RT", accentColor = cyan, highlighted = true)
                }
                if (!snap.isMlockActive && !snap.isRtSchedFifoActive) {
                    MicroStatusChip(
                        label = "OS Threading (Nice -20 / Urgent Audio)",
                        accentColor = m3OnSurfaceVariant(),
                        highlighted = false
                    )
                }
            }
        }
    }
}

@Composable
internal fun SignalPathDisconnectedCard() {
    val warnColor = resolveSignalPathAccentColor(SignalPathStatus.WARNING)
    SignalPathNodeCard(
        title = "No USB DAC Connected",
        titleColor = warnColor,
        icon = { GlyphWarning(color = warnColor, modifier = Modifier.size(20.dp)) },
        connectorActive = false,
        connectorColor = warnColor,
        isLast = true
    ) {
        Text(
            text = "Plug in a USB DAC to start playback and inspect your audio signal path.",
            color = m3OnSurfaceVariant(),
            fontFamily = ModernSansFont,
            fontSize = 12.sp,
            lineHeight = 17.sp
        )
    }
}

@Composable
internal fun SignalPathVolumeNode(
    currentVolume: Float,
    telemetry: DacTelemetryState,
    fallbackHwActive: Boolean,
    onAdjustClick: () -> Unit,
    snapshotProvider: () -> LiveSignalPathSnapshot,
    hasLiveSnapshotProvider: () -> Boolean
) {
    val snap = snapshotProvider()
    val hwActive = if (hasLiveSnapshotProvider()) snap.hwVolumeActive else fallbackHwActive
    val pct = (currentVolume.coerceIn(0f, 1f) * 100f).roundToInt()
    val targetDb = AudioMathModels.sliderToPerceptualDb(currentVolume.coerceIn(0f, 1f))
    val targetDbStr = if (targetDb.isInfinite() || currentVolume <= 0f) "-∞ dB" else formatDbReadout(targetDb, showPositivePlus = false)

    val green = resolveSignalPathAccentColor(SignalPathStatus.BIT_PERFECT)
    val amber = resolveSignalPathAccentColor(SignalPathStatus.HYBRID_UAC_TRIM)
    val cyan = resolveSignalPathAccentColor(SignalPathStatus.UNIVERSAL_DSP)
    val warn = resolveSignalPathAccentColor(SignalPathStatus.WARNING)
    val nodeAccent = if (hwActive) amber else cyan

    SignalPathNodeCard(
        title = "Volume Control",
        icon = {
            if (currentVolume <= 0.001f) {
                GlyphVolumeMute(color = nodeAccent, modifier = Modifier.size(20.dp))
            } else {
                GlyphVolume(color = nodeAccent, modifier = Modifier.size(20.dp))
            }
        },
        connectorActive = true,
        connectorColor = nodeAccent,
        isLast = false,
        trailingAction = {
            TactileBox(
                onClick = onAdjustClick,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(nodeAccent.copy(alpha = 0.16f).compositeOver(m3SurfaceContainerHigh()))
                    .border(1.dp, nodeAccent.copy(alpha = 0.35f), RoundedCornerShape(50))
            ) {
                Text(
                    text = "Adjust",
                    color = nodeAccent,
                    fontFamily = ModernSansFont,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    ) {
        Text(
            text = if (hwActive) "Hardware UAC (FU_VOLUME_CONTROL)" else "64-Bit Studio-Taper DSP",
            color = m3OnSurface(),
            fontFamily = ModernSansFont,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.SemiBold
        )
        Text(
            text = "Master: $pct% ($targetDbStr)",
            color = m3OnSurface(),
            fontFamily = OtoMonoFont,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Medium
        )
        if (hwActive) {
            val stepText = String.format(Locale.US, "%.2f dB", abs(snap.resVolumeDb))
            val trimText = if (abs(snap.dspGainDb) < 0.05f) "0.0 dB Unity" else formatDbReadout(snap.dspGainDb)
            Text(
                text = "HW DAC: ${formatDbReadout(snap.appliedHwDb)} (Step $stepText) • DSP Trim: $trimText",
                color = amber,
                fontFamily = OtoMonoFont,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium
            )
        } else {
            val hwLockStr = "DAC HW: Locked Full-Scale (${formatDbReadout(snap.maxVolumeDb)})"
            val dspLine = if (abs(snap.dspGainDb) < 0.05f && currentVolume >= 0.999f) {
                "DSP Gain: 0.0 dBFS Unity Bypass"
            } else {
                "DSP Gain: ${formatDbReadout(snap.dspGainDb)}"
            }
            Text(
                text = "$hwLockStr • $dspLine",
                color = if (snap.bitPerfectDirectPass) green else cyan,
                fontFamily = OtoMonoFont,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium
            )
        }
        if (telemetry.isHardwareVolumeLockedBySystem) {
            Text(
                text = "Notice: Hardware AudioControl interface locked by Android OS — routed via 64-bit DSP.",
                color = warn,
                fontFamily = OtoMonoFont,
                fontSize = 10.5.sp
            )
        } else if (telemetry.isForceSoftwareVolume && !hwActive) {
            Text(
                text = "Notice: DAC lacks UAC Feature Unit — active via 64-bit Software DSP.",
                color = m3OnSurfaceVariant(),
                fontFamily = OtoMonoFont,
                fontSize = 10.5.sp
            )
        }
    }
}

@Composable
internal fun SignalPathTransportNode(
    track: TrackInfo,
    telemetry: DacTelemetryState,
    isPlaying: Boolean,
    fallbackHwActive: Boolean,
    snapshotProvider: () -> LiveSignalPathSnapshot,
    hasLiveSnapshotProvider: () -> Boolean
) {
    val snap = snapshotProvider()
    val srState = evaluateSampleRateTransmission(
        isPlaying = isPlaying,
        sourceSampleRate = track.sampleRateHz,
        outputSampleRate = telemetry.outputSampleRate,
        isSampleRateUnverified = telemetry.isSampleRateUnverified
    )
    val pathStatus = rememberPathStatus(
        track = track,
        telemetry = telemetry,
        isDacConnected = true,
        isPlaying = isPlaying,
        fallbackHwActive = fallbackHwActive,
        snapshot = snap,
        hasLiveSnapshot = hasLiveSnapshotProvider()
    )
    val accent = resolveSignalPathAccentColor(pathStatus)

    val srcText = when (srState) {
        SampleRateTransmissionState.BIT_PERFECT -> "No Resampling (Native Clock)"
        SampleRateTransmissionState.UNKNOWN_UNVERIFIED_CLOCK -> "Unverified Clock"
        SampleRateTransmissionState.RESAMPLED -> "Clock Mismatch"
        SampleRateTransmissionState.NO_STREAM -> "Standby (No Active Stream)"
        SampleRateTransmissionState.UNKNOWN_INSUFFICIENT_DATA -> "Clock Pending"
    }
    val transferMode = if (snap.isAsyncIso) "Async Isochronous" else "Adaptive/Sync Isochronous"
    val ifaceSuffix = if (telemetry.claimedInterfaces.isNotBlank()) " [IF: ${telemetry.claimedInterfaces}]" else ""
    val latencyText = if (snap.estimatedLatencyMs > 0f) {
        String.format(Locale.US, "~%.1f ms", snap.estimatedLatencyMs)
    } else {
        "Standby"
    }

    SignalPathNodeCard(
        title = "Output Transport",
        icon = { GlyphDirectUsbLink(color = accent, modifier = Modifier.size(20.dp)) },
        connectorActive = true,
        connectorColor = accent,
        isLast = false
    ) {
        Text(
            text = "Direct Kernel USB (usbfs / libusb) • Exclusive Mode$ifaceSuffix",
            color = m3OnSurface(),
            fontFamily = OtoMonoFont,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Medium
        )
        Text(
            text = "UAC v${telemetry.uacVersion.coerceAtLeast(1)} • $transferMode",
            color = m3OnSurfaceVariant(),
            fontFamily = OtoMonoFont,
            fontSize = 11.sp
        )
        Text(
            text = "SRC: $srcText • Latency: $latencyText",
            color = if (srState == SampleRateTransmissionState.RESAMPLED || srState == SampleRateTransmissionState.UNKNOWN_UNVERIFIED_CLOCK) {
                resolveSignalPathAccentColor(SignalPathStatus.WARNING)
            } else {
                m3OnSurfaceVariant()
            },
            fontFamily = OtoMonoFont,
            fontSize = 11.sp
        )
    }
}

@Composable
internal fun SignalPathOutputDeviceNode(
    dacIdentity: ConnectedDacIdentity,
    telemetry: DacTelemetryState,
    fallbackHwActive: Boolean,
    snapshotProvider: () -> LiveSignalPathSnapshot,
    hasLiveSnapshotProvider: () -> Boolean
) {
    val snap = snapshotProvider()
    val hasLive = hasLiveSnapshotProvider()
    val green = resolveSignalPathAccentColor(SignalPathStatus.BIT_PERFECT)
    val amber = resolveSignalPathAccentColor(SignalPathStatus.HYBRID_UAC_TRIM)
    val hwActive = if (hasLive) snap.hwVolumeActive else fallbackHwActive
    val bitPerfect = if (hasLive) snap.bitPerfectDirectPass else telemetry.isBitPerfectDirectPass
    val deviceTint = if (bitPerfect) green else if (hwActive) amber else m3OnSurface()

    val containerBits = telemetry.outputBitDepth
    val bitRes = snap.negotiatedBitResolution
    val bitText = when {
        containerBits > 0 && bitRes > 0 && bitRes != containerBits ->
            "${containerBits}-bit Container (${bitRes}-bit DAC Resolution)"
        containerBits > 0 ->
            "${containerBits}-bit Container"
        else -> "Negotiating"
    }

    SignalPathNodeCard(
        title = "Output Device (DAC)",
        icon = { GlyphUsbDac(color = deviceTint, modifier = Modifier.size(20.dp)) },
        connectorActive = false,
        connectorColor = deviceTint,
        isLast = true
    ) {
        Text(
            text = "${dacIdentity.displayName} (VID:PID ${dacIdentity.vidPidHex})",
            color = m3OnSurface(),
            fontFamily = ModernSansFont,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = "${formatSampleRateKhz(telemetry.outputSampleRate)} • $bitText",
            color = m3OnSurfaceVariant(),
            fontFamily = OtoMonoFont,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Medium
        )
    }
}
