package com.yuka.musicplayer.ui.diagnostics

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import com.yuka.musicplayer.audio.AudioEngine
import com.yuka.musicplayer.model.RefusedTrackEntry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.json.JSONArray

/**
 * Encapsulates live USB DAC hardware telemetry state & continuous polling loop.
 */
@Immutable
data class DacTelemetryState(
    val uacVersion: Int,
    val claimedInterfaces: String,
    val negotiatedSampleRate: Int,
    val negotiatedBitDepth: Int,
    val sourceSampleRate: Int,
    val sourceBitDepth: Int,
    val outputBitDepth: Int,
    val outputSampleRate: Int,
    val recentErrorCount: Int,
    val isSampleRateUnverified: Boolean,
    val isDeviceWedged: Boolean,
    val isHardwareVolumeLockedBySystem: Boolean,
    val isForceSoftwareVolume: Boolean,
    val supportedBitDepths: String,
    val supportedSampleRates: String,
    val refusedTrackHistory: List<RefusedTrackEntry>,
    val rawNegotiatedBitDepth: Int = 0,
    val isBitPerfectDirectPass: Boolean = false,
    val isGaplessReady: Boolean = false
)

@Composable
fun rememberDacTelemetry(
    audioEngine: AudioEngine,
    isDacConnected: Boolean,
    isDiagnosticsOpen: Boolean = false,
    currentTrack: com.yuka.musicplayer.model.TrackInfo? = null,
    isPlaying: Boolean = false,
    isHardwareVolumeEnabled: Boolean = false,
    isHardwareVolumeActive: Boolean = false,
    isPeqEnabled: Boolean = false,
    isCompressorEnabled: Boolean = false
): DacTelemetryState {
    var uacVersion by remember { mutableIntStateOf(0) }
    var claimedInterfaces by remember { mutableStateOf("") }
    var negotiatedSampleRate by remember { mutableIntStateOf(0) }
    var negotiatedBitDepth by remember { mutableIntStateOf(0) }
    var sourceSampleRate by remember { mutableIntStateOf(0) }
    var sourceBitDepth by remember { mutableIntStateOf(0) }
    var recentErrorCount by remember { mutableIntStateOf(0) }
    var outputBitDepth by remember { mutableIntStateOf(0) }
    var outputSampleRate by remember { mutableIntStateOf(0) }
    var isHardwareVolumeLockedBySystem by remember { mutableStateOf(false) }
    var isForceSoftwareVolume by remember { mutableStateOf(false) }
    var isDeviceWedged by remember { mutableStateOf(false) }
    var isSampleRateUnverified by remember { mutableStateOf(false) }
    var supportedBitDepths by remember { mutableStateOf("") }
    var supportedSampleRates by remember { mutableStateOf("") }
    var refusedTrackHistory by remember { mutableStateOf<List<RefusedTrackEntry>>(emptyList()) }
    var rawNegotiatedBitDepth by remember { mutableIntStateOf(0) }
    var isBitPerfectDirectPass by remember { mutableStateOf(false) }
    var isGaplessReady by remember { mutableStateOf(false) }

    LaunchedEffect(isDacConnected) {
        if (isDacConnected) {
            val initData = withContext(Dispatchers.IO) {
                val uacVer = audioEngine.getUacVersion()
                val claimed = audioEngine.getClaimedInterfaces()
                val hwLocked = audioEngine.isHardwareVolumeLockedBySystem()
                val forceSw = audioEngine.isForceSoftwareVolume()
                val supBits = audioEngine.getSupportedBitDepths()
                val supRates = audioEngine.getSupportedSampleRates()
                val rawNegBit = audioEngine.getNegotiatedBitDepth()
                val rawRate = audioEngine.getSampleRate()
                val rawSrcBit = audioEngine.getSourceBitDepth().takeIf { it > 0 } ?: (currentTrack?.bitDepth ?: 0)
                val nativeBitPerfect = audioEngine.isBitPerfectIntegerPassActive()
                val effOutBit = resolveEffectiveOutputBitDepth(
                    sourceBitDepth = rawSrcBit,
                    rawNegotiatedBitDepth = rawNegBit,
                    supportedBitDepths = supBits,
                    isHardwareVolumeActive = isHardwareVolumeActive,
                    isPeqEnabled = isPeqEnabled,
                    isCompressorEnabled = isCompressorEnabled,
                    isPlaying = isPlaying
                )
                val effRate = rawRate.takeIf { it > 0 } ?: (currentTrack?.sampleRateHz ?: 0)
                listOf(
                    uacVer, claimed, hwLocked, forceSw, supBits, supRates,
                    rawSrcBit, effRate, rawNegBit, effOutBit, nativeBitPerfect
                )
            }
            Snapshot.withMutableSnapshot {
                uacVersion = initData[0] as Int
                claimedInterfaces = initData[1] as String
                isHardwareVolumeLockedBySystem = initData[2] as Boolean
                isForceSoftwareVolume = initData[3] as Boolean
                supportedBitDepths = initData[4] as String
                supportedSampleRates = initData[5] as String
                sourceBitDepth = initData[6] as Int
                val effRate = initData[7] as Int
                sourceSampleRate = effRate
                rawNegotiatedBitDepth = initData[8] as Int
                val effOutBit = initData[9] as Int
                negotiatedBitDepth = effOutBit
                negotiatedSampleRate = effRate
                outputBitDepth = effOutBit
                outputSampleRate = effRate
                isBitPerfectDirectPass = initData[10] as Boolean
            }
        } else {
            Snapshot.withMutableSnapshot {
                uacVersion = 0
                claimedInterfaces = ""
                negotiatedSampleRate = 0
                negotiatedBitDepth = 0
                sourceSampleRate = 0
                sourceBitDepth = 0
                outputBitDepth = 0
                outputSampleRate = 0
                rawNegotiatedBitDepth = 0
                isBitPerfectDirectPass = false
                isGaplessReady = false
                supportedBitDepths = ""
                supportedSampleRates = ""
                refusedTrackHistory = emptyList()
                recentErrorCount = 0
            }
        }
    }

    // Immediate reactive telemetry sync whenever track, playback, volume mode, or PEQ changes
    // (works even when System Logs & Diagnostics modal is closed!)
    LaunchedEffect(
        isDacConnected,
        currentTrack?.file?.absolutePath,
        currentTrack?.bitDepth,
        currentTrack?.sampleRateHz,
        isPlaying,
        isHardwareVolumeEnabled,
        isHardwareVolumeActive,
        isPeqEnabled,
        isCompressorEnabled,
        supportedBitDepths
    ) {
        if (isDacConnected) {
            val syncData = withContext(Dispatchers.IO) {
                val rawRate = audioEngine.getSampleRate()
                val rawNegBit = audioEngine.getNegotiatedBitDepth()
                val rawSrcBit = audioEngine.getSourceBitDepth()
                val nativeBitPerfect = audioEngine.isBitPerfectIntegerPassActive()
                val effectiveSrcBit = if (rawSrcBit > 0) rawSrcBit else (currentTrack?.bitDepth ?: 0)
                val effectiveRate = if (rawRate > 0) rawRate else (currentTrack?.sampleRateHz ?: 0)
                val effectiveOutBit = resolveEffectiveOutputBitDepth(
                    sourceBitDepth = effectiveSrcBit,
                    rawNegotiatedBitDepth = rawNegBit,
                    supportedBitDepths = supportedBitDepths,
                    isHardwareVolumeActive = isHardwareVolumeActive,
                    isPeqEnabled = isPeqEnabled,
                    isCompressorEnabled = isCompressorEnabled,
                    isPlaying = isPlaying
                )
                val hwLocked = audioEngine.isHardwareVolumeLockedBySystem()
                val forceSw = audioEngine.isForceSoftwareVolume()
                listOf(
                    effectiveSrcBit, effectiveRate, rawNegBit, effectiveOutBit,
                    nativeBitPerfect, hwLocked, forceSw
                )
            }
            Snapshot.withMutableSnapshot {
                val effectiveRate = syncData[1] as Int
                val effectiveOutBit = syncData[3] as Int
                sourceBitDepth = syncData[0] as Int
                sourceSampleRate = effectiveRate
                rawNegotiatedBitDepth = syncData[2] as Int
                negotiatedBitDepth = effectiveOutBit
                negotiatedSampleRate = effectiveRate
                outputBitDepth = effectiveOutBit
                outputSampleRate = effectiveRate
                isBitPerfectDirectPass = syncData[4] as Boolean
                isHardwareVolumeLockedBySystem = syncData[5] as Boolean
                isForceSoftwareVolume = syncData[6] as Boolean
            }
        }
    }

    LaunchedEffect(isDacConnected, isDiagnosticsOpen, isHardwareVolumeActive, isPeqEnabled, isCompressorEnabled, isPlaying) {
        if (isDacConnected && isDiagnosticsOpen) {
            // Defer telemetry loop by 220ms so CyberBottomSheet entrance spring animation completes smoothly at 60/120 FPS
            delay(220L)
            val snapFloats = FloatArray(LiveSignalPathSnapshot.FLOAT_ARRAY_SIZE)
            val snapInts = IntArray(LiveSignalPathSnapshot.INT_ARRAY_SIZE)
            while (isDacConnected && isDiagnosticsOpen) {
                val pollData = withContext(Dispatchers.IO) {
                    val nSampleRate = audioEngine.getSampleRate().takeIf { it > 0 } ?: (currentTrack?.sampleRateHz ?: 0)
                    val nBitDepth = audioEngine.getNegotiatedBitDepth()
                    val sBitDepth = audioEngine.getSourceBitDepth().takeIf { it > 0 } ?: (currentTrack?.bitDepth ?: 0)
                    val nativeBitPerfect = audioEngine.isBitPerfectIntegerPassActive()
                    val gaplessReady = if (audioEngine.readLiveSignalPathSnapshot(snapFloats, snapInts)) {
                        (snapInts[0] and LiveSignalPathSnapshot.FLAG_HAS_NEXT_TRACK) != 0
                    } else {
                        false
                    }
                    val effOutBit = resolveEffectiveOutputBitDepth(
                        sourceBitDepth = sBitDepth,
                        rawNegotiatedBitDepth = nBitDepth,
                        supportedBitDepths = supportedBitDepths,
                        isHardwareVolumeActive = isHardwareVolumeActive,
                        isPeqEnabled = isPeqEnabled,
                        isCompressorEnabled = isCompressorEnabled,
                        isPlaying = isPlaying
                    )
                    val errCount = audioEngine.getRecentErrorCount()
                    val unverified = audioEngine.isSampleRateUnverified()
                    val wedged = audioEngine.isDeviceWedged()
                    val historyList = try {
                        val historyStr = audioEngine.getRefusedTrackHistory()
                        if (historyStr.isNotEmpty() && historyStr != "[]") {
                            val array = JSONArray(historyStr)
                            val list = mutableListOf<RefusedTrackEntry>()
                            for (i in 0 until array.length()) {
                                val obj = array.getJSONObject(i)
                                list.add(
                                    RefusedTrackEntry(
                                        obj.getString("file"),
                                        obj.getInt("bits"),
                                        obj.getInt("rate"),
                                        obj.getString("reason")
                                    )
                                )
                            }
                            list
                        } else {
                            emptyList()
                        }
                    } catch (_: Exception) {
                        emptyList<RefusedTrackEntry>()
                    }
                    listOf(
                        nBitDepth, nSampleRate, effOutBit, sBitDepth,
                        nativeBitPerfect, gaplessReady, errCount, unverified, wedged, historyList
                    )
                }
                @Suppress("UNCHECKED_CAST")
                Snapshot.withMutableSnapshot {
                    val nSampleRate = pollData[1] as Int
                    val effOutBit = pollData[2] as Int
                    rawNegotiatedBitDepth = pollData[0] as Int
                    negotiatedSampleRate = nSampleRate
                    negotiatedBitDepth = effOutBit
                    sourceSampleRate = nSampleRate
                    sourceBitDepth = pollData[3] as Int
                    outputBitDepth = effOutBit
                    outputSampleRate = nSampleRate
                    isBitPerfectDirectPass = pollData[4] as Boolean
                    isGaplessReady = pollData[5] as Boolean
                    recentErrorCount = pollData[6] as Int
                    isSampleRateUnverified = pollData[7] as Boolean
                    isDeviceWedged = pollData[8] as Boolean
                    refusedTrackHistory = pollData[9] as List<RefusedTrackEntry>
                }
                delay(1000L)
            }
        }
    }

    return remember(
        uacVersion,
        claimedInterfaces,
        negotiatedSampleRate,
        negotiatedBitDepth,
        sourceSampleRate,
        sourceBitDepth,
        outputBitDepth,
        outputSampleRate,
        recentErrorCount,
        isSampleRateUnverified,
        isDeviceWedged,
        isHardwareVolumeLockedBySystem,
        isForceSoftwareVolume,
        supportedBitDepths,
        supportedSampleRates,
        refusedTrackHistory,
        rawNegotiatedBitDepth,
        isBitPerfectDirectPass,
        isGaplessReady
    ) {
        DacTelemetryState(
            uacVersion = uacVersion,
            claimedInterfaces = claimedInterfaces,
            negotiatedSampleRate = negotiatedSampleRate,
            negotiatedBitDepth = negotiatedBitDepth,
            sourceSampleRate = sourceSampleRate,
            sourceBitDepth = sourceBitDepth,
            outputBitDepth = outputBitDepth,
            outputSampleRate = outputSampleRate,
            recentErrorCount = recentErrorCount,
            isSampleRateUnverified = isSampleRateUnverified,
            isDeviceWedged = isDeviceWedged,
            isHardwareVolumeLockedBySystem = isHardwareVolumeLockedBySystem,
            isForceSoftwareVolume = isForceSoftwareVolume,
            supportedBitDepths = supportedBitDepths,
            supportedSampleRates = supportedSampleRates,
            refusedTrackHistory = refusedTrackHistory,
            rawNegotiatedBitDepth = rawNegotiatedBitDepth,
            isBitPerfectDirectPass = isBitPerfectDirectPass,
            isGaplessReady = isGaplessReady
        )
    }
}
