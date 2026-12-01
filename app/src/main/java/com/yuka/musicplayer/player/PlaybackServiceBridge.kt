package com.yuka.musicplayer.player

import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import com.yuka.musicplayer.audio.AudioEngine
import com.yuka.musicplayer.audio.AudioForegroundService
import com.yuka.musicplayer.audio.AudioPlayerManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Bridges [AudioPlayerManager] + [AudioEngine] reverse callbacks with [PlaybackController]
 * and manages [AudioForegroundService] start/pause intent delivery.
 */
internal object PlaybackServiceBridge {

    fun syncForegroundServiceState(context: Context, isPlaying: Boolean, hasActiveTrack: Boolean = true) {
        AudioPlayerManager.notifyStateChanged()
        if (!isPlaying && !hasActiveTrack) {
            runCatching { context.stopService(Intent(context, AudioForegroundService::class.java)) }
            return
        }
        val intent = Intent(context, AudioForegroundService::class.java).apply {
            action = if (isPlaying) AudioForegroundService.ACTION_PLAY else AudioForegroundService.ACTION_PAUSE
        }
        try {
            if (isPlaying && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        } catch (e: Exception) {
            Log.w("PlaybackStateHolder", "Service intent error: ${e.message}")
        }
    }

    fun bindCallbacks(
        coroutineScope: CoroutineScope,
        audioEngine: AudioEngine,
        state: PlaybackStateHolder,
        controller: PlaybackController,
        onAutoAdvanceNext: () -> Unit
    ) {
        AudioPlayerManager.onPlayNext = {
            coroutineScope.launch(Dispatchers.Main) { controller.playNext(isAutoAdvance = false) }
        }
        AudioPlayerManager.onPlayPrev = {
            coroutineScope.launch(Dispatchers.Main) { controller.playPrev() }
        }
        AudioPlayerManager.onSeekTo = { targetSec ->
            coroutineScope.launch(Dispatchers.Main) {
                audioEngine.seekTo(targetSec)
                state.playbackPositionHolder.forceSet(targetSec)
            }
        }
        AudioPlayerManager.onTogglePlay = {
            coroutineScope.launch(Dispatchers.Main) { controller.sharedOnTogglePlay() }
        }
        audioEngine.onTrackFinishedCallback = {
            Log.i("PlaybackStateHolder", "audioEngine.onTrackFinishedCallback received -> playNext(true)")
            coroutineScope.launch(Dispatchers.Main) { onAutoAdvanceNext() }
        }
        audioEngine.onTrackTransitionCallback = { path ->
            coroutineScope.launch(Dispatchers.Main) { controller.handleTrackTransition(path, onAutoAdvanceNext) }
        }
        audioEngine.onUsbStallFaultCallback = {
            controller.handleUsbStallFault()
        }
        audioEngine.onDeviceForceDisconnectedCallback = {
            AudioPlayerManager.handleDacDetached()
        }
        audioEngine.onFormatIncompatibleCallback = { filename, _, _, reason ->
            coroutineScope.launch(Dispatchers.Main) {
                state.formatIncompatibleError = "$filename: $reason"
            }
        }
    }

    fun unbindIfIdle(audioEngine: AudioEngine) {
        if (!AudioPlayerManager.isPlaying) {
            AudioPlayerManager.onPlayNext = null
            AudioPlayerManager.onPlayPrev = null
            AudioPlayerManager.onSeekTo = null
            AudioPlayerManager.onTogglePlay = null
            audioEngine.onTrackFinishedCallback = null
            audioEngine.onTrackTransitionCallback = null
            audioEngine.onUsbStallFaultCallback = null
            audioEngine.onDeviceForceDisconnectedCallback = null
            audioEngine.onFormatIncompatibleCallback = null
        }
    }
}
