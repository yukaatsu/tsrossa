package com.yuka.musicplayer.ui.diagnostics

import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import com.yuka.musicplayer.audio.AudioEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext

/**
 * Collects batched 10 Hz JNI live signal path snapshots off the Main thread strictly while active.
 */
object SignalPathSnapshotCollector {

    fun observeLiveSnapshots(
        audioEngine: AudioEngine,
        isActiveCollection: Boolean
    ): Flow<LiveSignalPathSnapshot?> {
        if (!isActiveCollection) return flow { emit(null) }
        return flow {
            val fBuf = FloatArray(LiveSignalPathSnapshot.FLOAT_ARRAY_SIZE)
            val iBuf = IntArray(LiveSignalPathSnapshot.INT_ARRAY_SIZE)
            var lastEmitted: LiveSignalPathSnapshot? = null
            while (true) {
                val snap = if (audioEngine.readLiveSignalPathSnapshot(fBuf, iBuf)) {
                    LiveSignalPathSnapshot.fromRawArrays(fBuf, iBuf)
                } else {
                    null
                }
                if (snap != null && snap != lastEmitted) {
                    lastEmitted = snap
                    emit(snap)
                }
                delay(100L)
            }
        }.flowOn(Dispatchers.IO)
    }

    @Composable
    fun rememberLiveSnapshotState(
        audioEngine: AudioEngine,
        visible: Boolean,
        isDacConnected: Boolean,
        isPlaying: Boolean,
        trackKey: String?
    ): State<LiveSignalPathSnapshot?> {
        return produceState<LiveSignalPathSnapshot?>(
            initialValue = null,
            visible,
            isDacConnected,
            isPlaying,
            trackKey
        ) {
            if (!visible || !isDacConnected) {
                value = null
                return@produceState
            }
            val fBuf = FloatArray(LiveSignalPathSnapshot.FLOAT_ARRAY_SIZE)
            val iBuf = IntArray(LiveSignalPathSnapshot.INT_ARRAY_SIZE)
            while (isActive) {
                val snap = withContext(Dispatchers.IO) {
                    if (audioEngine.readLiveSignalPathSnapshot(fBuf, iBuf)) {
                        LiveSignalPathSnapshot.fromRawArrays(fBuf, iBuf)
                    } else {
                        null
                    }
                }
                if (snap != null && snap != value) {
                    value = snap
                }
                delay(100L)
            }
        }
    }
}
