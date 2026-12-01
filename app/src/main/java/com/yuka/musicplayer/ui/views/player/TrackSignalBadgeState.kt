package com.yuka.musicplayer.ui.views.player

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import com.yuka.musicplayer.model.TrackInfo
import com.yuka.musicplayer.ui.diagnostics.AudioQualityBadgeModel
import com.yuka.musicplayer.ui.diagnostics.SignalPathStatus
import com.yuka.musicplayer.ui.diagnostics.classifyAudioQualityBadge
import com.yuka.musicplayer.ui.diagnostics.evaluateSampleRateTransmission
import com.yuka.musicplayer.ui.diagnostics.resolveSignalPathStatus
import com.yuka.musicplayer.util.AudioFormatters
import java.util.Locale

@Immutable
internal data class TrackSignalBadgeState(
    val qualityBadgeModel: AudioQualityBadgeModel,
    val signalPathStatus: SignalPathStatus,
    val compactSpecLabel: String
)

@Composable
internal fun rememberTrackSignalBadgeState(
    track: TrackInfo,
    isPlaying: Boolean,
    outputSampleRate: Int,
    isDacConnected: Boolean,
    isHardwareVolumeActive: Boolean,
    isBitPerfectDirectPass: Boolean,
    isSampleRateUnverified: Boolean,
    isDeviceWedged: Boolean,
    isHardwareVolumeLockedBySystem: Boolean
): TrackSignalBadgeState {
    val qualityBadgeModel = remember(
        track.codec,
        track.bitDepth,
        track.sampleRateHz,
        track.isMqa,
        track.isFloatPcm
    ) {
        classifyAudioQualityBadge(
            codec = track.codec,
            bitDepth = track.bitDepth,
            sampleRateHz = track.sampleRateHz,
            isMqa = track.isMqa,
            isFloatPcm = track.isFloatPcm
        )
    }
    val sampleRateState = remember(isPlaying, track.sampleRateHz, outputSampleRate, isSampleRateUnverified) {
        evaluateSampleRateTransmission(
            isPlaying = isPlaying,
            sourceSampleRate = track.sampleRateHz,
            outputSampleRate = outputSampleRate,
            isSampleRateUnverified = isSampleRateUnverified
        )
    }
    val signalPathStatus = remember(
        isDacConnected,
        isPlaying,
        isBitPerfectDirectPass,
        isHardwareVolumeActive,
        sampleRateState,
        isDeviceWedged,
        isHardwareVolumeLockedBySystem
    ) {
        resolveSignalPathStatus(
            isDacConnected = isDacConnected,
            isPlaying = isPlaying,
            isBitPerfectDirectPass = isBitPerfectDirectPass,
            isHardwareVolumeActive = isHardwareVolumeActive,
            sampleRateState = sampleRateState,
            isDeviceWedged = isDeviceWedged,
            isHardwareVolumeLockedBySystem = isHardwareVolumeLockedBySystem
        )
    }
    val compactSpecLabel = remember(track.codec, track.bitDepth, track.sampleRateHz) {
        val codecName = track.codec.uppercase(Locale.US).ifBlank { "PCM" }
        val khzStr = if (track.sampleRateHz > 0) AudioFormatters.formatSampleRateKhz(track.sampleRateHz) else ""
        val bitStr = if (track.bitDepth > 0) "${track.bitDepth}-bit" else ""
        listOf(codecName, bitStr, khzStr).filter { it.isNotEmpty() }.joinToString(" • ")
    }
    return remember(qualityBadgeModel, signalPathStatus, compactSpecLabel) {
        TrackSignalBadgeState(
            qualityBadgeModel = qualityBadgeModel,
            signalPathStatus = signalPathStatus,
            compactSpecLabel = compactSpecLabel
        )
    }
}
