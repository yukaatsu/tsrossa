package com.yuka.musicplayer.player

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.setValue
import kotlin.reflect.KProperty

@Stable
class PlaybackPositionHolder(initialSeconds: Double = 0.0) {
    var positionSeconds by mutableDoubleStateOf(initialSeconds)
        private set

    fun updateFromPolling(seconds: Double) {
        if (seconds == 0.0 || kotlin.math.abs(seconds - positionSeconds) >= 0.05) {
            positionSeconds = seconds
        }
    }

    fun forceSet(seconds: Double) {
        positionSeconds = seconds
    }

    operator fun getValue(thisRef: Any?, property: KProperty<*>): Double {
        return positionSeconds
    }

    operator fun setValue(thisRef: Any?, property: KProperty<*>, value: Double) {
        forceSet(value)
    }
}
