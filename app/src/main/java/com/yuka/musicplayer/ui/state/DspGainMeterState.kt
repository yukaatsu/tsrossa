package com.yuka.musicplayer.ui.state

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import com.yuka.musicplayer.audio.AudioEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import kotlin.math.round

/**
 * Observes live compressor gain reduction/boost (dB) from [AudioEngine] off the Main thread
 * strictly while the DSP modal is visible and compressor is enabled.
 */
@Composable
fun rememberCompressorGainDbFlow(
    audioEngine: AudioEngine?,
    visible: Boolean,
    isEnabled: Boolean
): StateFlow<Float> {
    val flow = remember { MutableStateFlow(0.0f) }

    LaunchedEffect(visible, isEnabled, audioEngine) {
        if (!visible || !isEnabled || audioEngine == null) {
            flow.value = 0.0f
            return@LaunchedEffect
        }
        while (isActive) {
            val quantized = withContext(Dispatchers.IO) {
                val raw = try {
                    audioEngine.getCompressorGainDb()
                } catch (_: UnsatisfiedLinkError) {
                    0.0f
                }
                round(raw * 10f) / 10f
            }
            if (flow.value != quantized) {
                flow.value = quantized
            }
            delay(100L)
        }
    }

    return flow.asStateFlow()
}
