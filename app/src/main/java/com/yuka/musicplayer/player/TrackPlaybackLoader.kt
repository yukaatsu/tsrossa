package com.yuka.musicplayer.player

import android.content.Context
import android.os.Build
import android.os.SystemClock
import android.widget.Toast
import com.yuka.musicplayer.audio.AudioEngine
import com.yuka.musicplayer.audio.AudioPlayerManager
import com.yuka.musicplayer.audio.DacVolumeState
import com.yuka.musicplayer.audio.MediaNotificationHelper
import com.yuka.musicplayer.core.logging.AppLogger
import com.yuka.musicplayer.data.stats.PlaybackActivityRecorder
import com.yuka.musicplayer.metadata.extractMetadata
import com.yuka.musicplayer.model.TrackInfo
import com.yuka.musicplayer.util.checkStoragePermission
import com.yuka.musicplayer.util.isAllFilesAccessGranted
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

internal data class TrackLoadCallbacks(
    val onPlaybackStarted: (playRequestId: Long, hwActive: Boolean, hwSupported: Boolean) -> Unit,
    val onFormatRefused: (playRequestId: Long) -> Unit,
    val onPlaybackFailed: (playRequestId: Long) -> Unit,
    val onMetadataLoaded: (playRequestId: Long, metadata: TrackInfo, commitToUi: Boolean) -> Unit
)

/**
 * Pure retry policy deciding whether a native `-3` negotiation failure should trigger
 * automatic USB DAC FD reopen and playback retry.
 */
internal fun shouldRetryUsbNegotiationFailure(
    resultCode: Int,
    isCurrentRequest: Boolean,
    isDacConnected: Boolean
): Boolean = resultCode == -3 && isCurrentRequest && isDacConnected

/**
 * Pure error-message mapping helper for native `playAudio()` failure codes.
 */
internal fun resolvePlaybackErrorMessage(
    resultCode: Int,
    lastUsbDiag: String,
    isAndroid11Plus: Boolean,
    isAllFilesAccessMissing: Boolean,
    hasBasicStoragePermission: Boolean,
    isFileReadable: Boolean
): Pair<String, Boolean> {
    if (resultCode == -1) {
        val isPermissionIssue = lastUsbDiag.contains("Permission denied", ignoreCase = true) ||
            !hasBasicStoragePermission
        val msg = if (isAndroid11Plus && isAllFilesAccessMissing && (!isFileReadable || isPermissionIssue)) {
            "Cannot read file. Please grant 'All Files Access' in Android Settings to bypass Samsung .nomedia restriction."
        } else if (isPermissionIssue) {
            "Permission denied! Enable 'Music & Audio Access' for tsrossa in Android Settings."
        } else {
            "Failed to open audio file. Ensure it is a valid FLAC or WAV file."
        }
        return msg to true
    }
    val shortMsg = when (resultCode) {
        -3 -> "Couldn't connect to USB DAC. Please try reconnecting."
        -4 -> "USB DAC needs a quick reconnect. Unplug and plug it back in."
        else -> "Couldn't play this track (error $resultCode)"
    }
    return shortMsg to false
}

/**
 * Coordinates off-thread native `playAudio()` execution, `-3` USB stall recovery retry,
 * error resolution, and background [extractMetadata] + notification cover-art preparation.
 */
internal class TrackPlaybackLoader(
    private val context: Context,
    private val coroutineScope: CoroutineScope,
    private val audioEngine: AudioEngine,
    private val state: PlaybackStateHolder,
    private val dacVolumeState: DacVolumeState
) {
    private val playRequestId = AtomicLong(0L)
    private val activePlayInFlight = AtomicBoolean(false)
    private var playJob: Job? = null
    private var metadataJob: Job? = null

    fun hasActivePlayInFlight(): Boolean = activePlayInFlight.get()

    fun invalidateActivePlayRequest() {
        playRequestId.incrementAndGet()
        playJob?.cancel()
        activePlayInFlight.set(false)
    }

    fun cancelAll() {
        invalidateActivePlayRequest()
        metadataJob?.cancel()
    }

    fun startPlaybackAndMetadata(
        file: File,
        initialSeekSeconds: Double,
        isAutoAdvance: Boolean,
        slideUpBarrierUntilMs: Long,
        onPreparedNextSync: () -> Unit,
        onAutoAdvanceOnFormatError: () -> Unit
    ) {
        val currentPlayId = playRequestId.incrementAndGet()
        playJob?.cancel()
        activePlayInFlight.set(true)
        playJob = coroutineScope.launch(Dispatchers.IO) {
            try {
                var result = audioEngine.playAudio(file.absolutePath)
                if (shouldRetryUsbNegotiationFailure(
                        resultCode = result,
                        isCurrentRequest = currentPlayId == playRequestId.get(),
                        isDacConnected = AudioPlayerManager.isDacConnected
                    )
                ) {
                    AppLogger.w(
                        "USB",
                        "playAudio returned -3 (USB negotiation failed). Triggering self-healing DAC FD reopen..."
                    )
                    val reconnected = AudioPlayerManager.usbAudioController.forceReconnectActiveDevice()
                    if (reconnected && currentPlayId == playRequestId.get() && AudioPlayerManager.isDacConnected) {
                        delay(120L)
                        if (currentPlayId == playRequestId.get() && AudioPlayerManager.isDacConnected) {
                            result = audioEngine.playAudio(file.absolutePath)
                        }
                    }
                }

                when {
                    result == 0 -> {
                        if (currentPlayId != playRequestId.get()) return@launch
                        if (initialSeekSeconds > 0.0) {
                            audioEngine.seekTo(initialSeekSeconds)
                        }
                        AppLogger.i("AUDIO", "playAudio SUCCESS: ${file.name}")
                        val hwActive = audioEngine.isHardwareVolumeActive()
                        val hwSupported = audioEngine.isHardwareVolumeSupported()
                        val remPlay = slideUpBarrierUntilMs - SystemClock.uptimeMillis()
                        if (remPlay > 0L) delay(remPlay)

                        withContext(Dispatchers.Main) {
                            if (currentPlayId != playRequestId.get()) return@withContext
                            state.isPlaying = true
                            AudioPlayerManager.isPlaying = true
                            if (initialSeekSeconds > 0.0) {
                                state.playbackPositionHolder.forceSet(initialSeekSeconds)
                            }
                            state.formatIncompatibleError = null
                            dacVolumeState.isHardwareVolumeActive = hwActive
                            dacVolumeState.isHardwareVolumeSupported = hwSupported
                            val activeTrack = state.currentTrack
                            PlaybackActivityRecorder.onTrackPlaybackStarted(
                                filePath = file.absolutePath,
                                title = activeTrack?.title?.takeIf { it.isNotBlank() } ?: file.nameWithoutExtension,
                                artist = activeTrack?.artist.orEmpty(),
                                album = activeTrack?.album.orEmpty(),
                                albumArtist = activeTrack?.albumArtist.orEmpty(),
                                formatLabel = activeTrack?.codec?.takeIf { it.isNotBlank() } ?: file.extension.uppercase(),
                                sampleRateHz = activeTrack?.sampleRateHz ?: 0,
                                bitDepth = activeTrack?.bitDepth ?: 0,
                                durationMs = ((activeTrack?.durationSeconds ?: 0.0) * 1000.0).toLong().coerceAtLeast(0L),
                                dacIdentity = AudioPlayerManager.activeDacIdentity
                            )
                            PlaybackServiceBridge.syncForegroundServiceState(
                                context = context,
                                isPlaying = true,
                                hasActiveTrack = state.currentTrack != null
                            )
                            onPreparedNextSync()
                        }
                    }
                    result == -2 -> {
                        if (currentPlayId != playRequestId.get()) return@launch
                        AppLogger.w("AUDIO", "playAudio FORMAT REFUSED: ${file.name} (${state.formatIncompatibleError})")
                        withContext(Dispatchers.Main) {
                            if (currentPlayId != playRequestId.get()) return@withContext
                            if (!audioEngine.isPlaying()) {
                                state.isPlaying = false
                                AudioPlayerManager.isPlaying = false
                                PlaybackServiceBridge.syncForegroundServiceState(
                                    context = context,
                                    isPlaying = false,
                                    hasActiveTrack = state.currentTrack != null
                                )
                            }
                            Toast.makeText(
                                context,
                                state.formatIncompatibleError ?: "Format not supported by DAC",
                                Toast.LENGTH_SHORT
                            ).show()
                            if (isAutoAdvance) onAutoAdvanceOnFormatError()
                        }
                    }
                    else -> {
                        if (currentPlayId != playRequestId.get()) return@launch
                        val dacStillConnected = AudioPlayerManager.isDacConnected
                        AppLogger.e(
                            "AUDIO",
                            "playAudio FAILED code=$result (dacConnected=$dacStillConnected): ${file.name}"
                        )
                        val (msg, isLong) = resolvePlaybackErrorMessage(
                            resultCode = result,
                            lastUsbDiag = audioEngine.getLastUsbDiagnostic(),
                            isAndroid11Plus = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R,
                            isAllFilesAccessMissing = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && !isAllFilesAccessGranted(context),
                            hasBasicStoragePermission = checkStoragePermission(context),
                            isFileReadable = file.canRead()
                        )
                        withContext(Dispatchers.Main) {
                            if (currentPlayId != playRequestId.get()) return@withContext
                            if (!audioEngine.isPlaying()) {
                                state.isPlaying = false
                                AudioPlayerManager.isPlaying = false
                                PlaybackServiceBridge.syncForegroundServiceState(
                                    context = context,
                                    isPlaying = false,
                                    hasActiveTrack = state.currentTrack != null
                                )
                            }
                            if (dacStillConnected || result == -1) {
                                Toast.makeText(
                                    context,
                                    msg,
                                    if (isLong) Toast.LENGTH_LONG else Toast.LENGTH_SHORT
                                ).show()
                            }
                        }
                    }
                }
            } finally {
                if (currentPlayId == playRequestId.get()) {
                    activePlayInFlight.set(false)
                }
            }
        }

        launchMetadataLoad(
            file = file,
            expectedPlayId = currentPlayId,
            slideUpBarrierUntilMs = slideUpBarrierUntilMs,
            onCommitExtra = null
        )
    }

    fun refreshTransitionMetadata(
        file: File,
        onCommitted: () -> Unit
    ) {
        invalidateActivePlayRequest()
        val currentPlayId = playRequestId.get()
        launchMetadataLoad(
            file = file,
            expectedPlayId = currentPlayId,
            slideUpBarrierUntilMs = 0L,
            onCommitExtra = {
                state.playbackPositionHolder.forceSet(audioEngine.getPosition())
                onCommitted()
            }
        )
    }

    private fun launchMetadataLoad(
        file: File,
        expectedPlayId: Long,
        slideUpBarrierUntilMs: Long,
        onCommitExtra: (() -> Unit)?
    ) {
        metadataJob?.cancel()
        metadataJob = coroutineScope.launch(Dispatchers.IO) {
            val metadata = extractMetadata(file)
            AppLogger.i(
                "AUDIO",
                "Decoded ${file.extension.uppercase()} stream: ${file.name} (${metadata.sampleRateHz} Hz, ${metadata.bitDepth}-bit, ${metadata.bitrateKbps} kbps)"
            )
            // Pre-scale notification & MediaSession bitmaps off the Main thread before committing UI/notification update.
            MediaNotificationHelper.getSafeCoverArt(metadata.coverArt, file.absolutePath, maxDimension = 1024)
            MediaNotificationHelper.getSafeCoverArt(metadata.coverArt, file.absolutePath, maxDimension = 512)

            val remMeta = slideUpBarrierUntilMs - SystemClock.uptimeMillis()
            if (remMeta > 0L) delay(remMeta)

            withContext(Dispatchers.Main) {
                if (expectedPlayId != playRequestId.get()) return@withContext
                state.currentTrack = metadata
                AudioPlayerManager.currentTrack = metadata
                PlaybackActivityRecorder.onTrackMetadataEnriched(metadata)
                onCommitExtra?.invoke()
                AudioPlayerManager.notifyStateChanged()
            }
        }
    }
}
