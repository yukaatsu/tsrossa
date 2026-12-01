package com.yuka.musicplayer.ui.app

import android.content.Context
import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import com.yuka.musicplayer.audio.AudioEngine
import com.yuka.musicplayer.audio.AudioPlayerManager
import com.yuka.musicplayer.audio.DacVolumeState
import com.yuka.musicplayer.player.PlaybackStateHolder
import com.yuka.musicplayer.ui.diagnostics.ConnectedDacIdentity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject

@Stable
class DacConnectionStateHolder(
    initialConnected: Boolean
) {
    var isDacConnected by mutableStateOf(initialConnected)
    var connectedDacIdentity by mutableStateOf(ConnectedDacIdentity())

    val connectedDacName: String
        get() = if (isDacConnected) connectedDacIdentity.productName.ifBlank { "USB DAC" } else ""
}

@Composable
fun rememberDacConnectionStateHolder(
    audioEngine: AudioEngine
): DacConnectionStateHolder {
    return remember {
        DacConnectionStateHolder(
            initialConnected = audioEngine.isDacConnected() || AudioPlayerManager.isDacConnected
        )
    }
}

@Composable
fun BindDacConnectionEffects(
    state: DacConnectionStateHolder,
    context: Context,
    audioEngine: AudioEngine,
    dacVolume: DacVolumeState,
    playbackState: PlaybackStateHolder,
    modalState: AppModalStateHolder
) {
    val coroutineScope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        val dacAttached = AudioPlayerManager.isDacConnected || audioEngine.isDacConnected()
        if (dacAttached) {
            state.isDacConnected = true
        } else {
            state.isDacConnected = false
            AudioPlayerManager.requestUsbScanAsync()
        }
    }

    val usbAudioController = AudioPlayerManager.usbAudioController
    DisposableEffect(usbAudioController) {
        AudioPlayerManager.onDacReady = { dacName ->
            coroutineScope.launch(Dispatchers.Main) {
                state.isDacConnected = true
                dacVolume.onDacReadyVolumeSync(dacName)
                Toast.makeText(context, "USB DAC Ready: $dacName", Toast.LENGTH_SHORT).show()
            }
        }
        AudioPlayerManager.onDacDetached = {
            coroutineScope.launch(Dispatchers.Main) {
                playbackState.isPlaying = false
                state.isDacConnected = false
                dacVolume.onDacDetachedVolumeReset()
                modalState.showWarmupHud = false
                modalState.isWarmingUpState = false
                Toast.makeText(context, "USB DAC disconnected. Playback paused.", Toast.LENGTH_SHORT).show()
            }
        }
        usbAudioController.onDeviceAttached = {
            coroutineScope.launch(Dispatchers.Main) {
                Toast.makeText(context, "USB DAC detected. Initializing...", Toast.LENGTH_SHORT).show()
            }
        }
        onDispose {
            AudioPlayerManager.onDacReady = null
            AudioPlayerManager.onDacDetached = null
            usbAudioController.onDeviceAttached = null
        }
    }

    LaunchedEffect(state.isDacConnected) {
        val identity = if (state.isDacConnected) {
            withContext(Dispatchers.IO) {
                try {
                    val info = JSONObject(audioEngine.getDacInfo())
                    ConnectedDacIdentity(
                        productName = info.optString("productName", ""),
                        manufacturerName = info.optString("manufacturerName", ""),
                        vid = info.optInt("vid", 0),
                        pid = info.optInt("pid", 0)
                    )
                } catch (_: Exception) {
                    ConnectedDacIdentity(productName = "USB DAC")
                }
            }
        } else {
            ConnectedDacIdentity()
        }
        state.connectedDacIdentity = identity
        AudioPlayerManager.activeDacIdentity = if (state.isDacConnected) identity else null
    }
}

internal fun triggerDacWarmupProcess(
    context: Context,
    audioEngine: AudioEngine,
    modalState: AppModalStateHolder,
    targetName: String
) {
    val isStreaming = audioEngine.isPlaying()
    val dacAttached = audioEngine.isDacConnected() || AudioPlayerManager.isDacConnected
    when {
        !dacAttached -> Toast.makeText(context, "USB DAC is not connected", Toast.LENGTH_SHORT).show()
        isStreaming -> Toast.makeText(context, "DAC is currently playing audio", Toast.LENGTH_SHORT).show()
        modalState.isWarmingUpState || audioEngine.isWarmingUp() -> {
            audioEngine.cancelWarmup()
            modalState.isWarmingUpState = false
            modalState.showWarmupHud = false
            Toast.makeText(context, "Warmup cancelled", Toast.LENGTH_SHORT).show()
        }
        else -> {
            modalState.warmupDacName = targetName
            modalState.showWarmupHud = true
            modalState.isWarmingUpState = true
            Thread({
                audioEngine.triggerWarmup(1600)
            }, "TsrossaWarmupBg").start()
        }
    }
}
