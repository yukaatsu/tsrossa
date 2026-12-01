package com.yuka.musicplayer.ui.views.player

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import com.yuka.musicplayer.ui.theme.LocalModalBlurCount
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlin.math.abs

@Stable
internal class ScrubberClockState(
    initialPosSec: Double,
    durationSeconds: Double
) {
    var isDragging by mutableStateOf(false)
    var dragProgress by mutableFloatStateOf(0f)
    var isInCancelZone by mutableStateOf(false)

    var pendingSeekTargetSec by mutableStateOf<Double?>(null)
    var pendingSeekTimeoutNanos by mutableLongStateOf(0L)

    var anchorPosSec by mutableDoubleStateOf(initialPosSec)
    var anchorNanos by mutableLongStateOf(System.nanoTime())

    val smoothProgress: Animatable<Float, AnimationVector1D> = Animatable(
        if (durationSeconds > 0.0) (initialPosSec / durationSeconds).toFloat().coerceIn(0f, 1f) else 0f
    )
    var displayPosSec by mutableIntStateOf(initialPosSec.toInt())

    fun applyPolledPosition(polledPos: Double) {
        val now = System.nanoTime()
        val target = pendingSeekTargetSec
        if (target != null) {
            val diff = abs(polledPos - target)
            val timedOut = now > pendingSeekTimeoutNanos
            if (diff < 1.5 || timedOut) {
                pendingSeekTargetSec = null
                anchorPosSec = polledPos
                anchorNanos = now
            }
        } else if (!isDragging) {
            anchorPosSec = polledPos
            anchorNanos = now
        }
    }

    fun commitSeek(finalSeekSec: Double) {
        pendingSeekTargetSec = finalSeekSec
        pendingSeekTimeoutNanos = System.nanoTime() + 800_000_000L
        anchorPosSec = finalSeekSec
        anchorNanos = System.nanoTime()
        displayPosSec = finalSeekSec.toInt()
        isDragging = false
    }
}

/**
 * Coordinates 30 FPS [withFrameNanos] scrubber glide + [pendingSeekTargetSec] snap-back guard.
 * Stops completely when paused, inactive, backgrounded, or behind a blurred modal sheet.
 */
@Composable
internal fun rememberScrubberClockState(
    playbackPosition: Double,
    durationSeconds: Double,
    isPlaying: Boolean,
    trackKey: Any?,
    positionProvider: (() -> Double)?,
    isSurfaceActive: Boolean
): ScrubberClockState {
    val currentDurationSeconds by rememberUpdatedState(durationSeconds)
    val currentPositionProvider by rememberUpdatedState(positionProvider)
    val currentPlaybackPosition by rememberUpdatedState(playbackPosition)

    val initialSnapshot = remember(trackKey) {
        Snapshot.withoutReadObservation {
            currentPositionProvider?.invoke() ?: currentPlaybackPosition
        }
    }

    val state = remember {
        ScrubberClockState(
            initialPosSec = initialSnapshot,
            durationSeconds = durationSeconds
        )
    }

    LaunchedEffect(trackKey) {
        state.isDragging = false
        state.isInCancelZone = false
        state.pendingSeekTargetSec = null
        val pos = Snapshot.withoutReadObservation {
            currentPositionProvider?.invoke() ?: currentPlaybackPosition
        }
        state.anchorPosSec = pos
        state.anchorNanos = System.nanoTime()
        state.displayPosSec = pos.toInt()
        val dur = currentDurationSeconds
        state.smoothProgress.snapTo(if (dur > 0.0) (pos / dur).toFloat().coerceIn(0f, 1f) else 0f)
    }

    LaunchedEffect(isPlaying) {
        val now = System.nanoTime()
        val pos = Snapshot.withoutReadObservation {
            currentPositionProvider?.invoke() ?: currentPlaybackPosition
        }
        if (!state.isDragging && state.pendingSeekTargetSec == null) {
            state.anchorPosSec = pos
            state.anchorNanos = now
            state.displayPosSec = pos.toInt()
        }
    }

    LaunchedEffect(trackKey, positionProvider != null, isSurfaceActive) {
        if (!isSurfaceActive) return@LaunchedEffect
        if (currentPositionProvider != null) {
            snapshotFlow { currentPositionProvider?.invoke() ?: 0.0 }
                .collect { pos -> state.applyPolledPosition(pos) }
        }
    }

    if (positionProvider == null) {
        LaunchedEffect(playbackPosition, isSurfaceActive) {
            if (isSurfaceActive) {
                state.applyPolledPosition(playbackPosition)
            }
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    val modalBlurCount = LocalModalBlurCount.current
    LaunchedEffect(isPlaying, durationSeconds, trackKey, isSurfaceActive) {
        if (durationSeconds <= 0.0) {
            state.displayPosSec = 0
            state.smoothProgress.snapTo(0f)
            return@LaunchedEffect
        }

        if (!isSurfaceActive || !isPlaying) {
            if (!state.isDragging) {
                val pos = (state.pendingSeekTargetSec ?: state.anchorPosSec).coerceIn(0.0, durationSeconds)
                state.displayPosSec = pos.toInt()
                state.smoothProgress.snapTo((pos / durationSeconds).toFloat().coerceIn(0f, 1f))
            }
            return@LaunchedEffect
        }

        var lastSnapNanos = 0L
        while (isActive) {
            if (!lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED) ||
                modalBlurCount.intValue > 0
            ) {
                delay(250L)
                continue
            }

            var targetFrac = -1f
            withFrameNanos { frameNanos ->
                if (!state.isDragging) {
                    val guardTarget = state.pendingSeekTargetSec
                    val currentPosSec = if (guardTarget != null) {
                        guardTarget
                    } else {
                        val elapsedSec = (((frameNanos - state.anchorNanos).coerceAtLeast(0L)) / 1_000_000_000.0)
                            .coerceIn(0.0, 0.5)
                        (state.anchorPosSec + elapsedSec).coerceIn(0.0, durationSeconds)
                    }

                    val secInt = currentPosSec.toInt()
                    if (secInt != state.displayPosSec) {
                        state.displayPosSec = secInt
                    }

                    val nextFrac = (currentPosSec / durationSeconds).toFloat().coerceIn(0f, 1f)
                    val elapsedSinceSnap = frameNanos - lastSnapNanos
                    if (elapsedSinceSnap >= 33_000_000L && abs(nextFrac - state.smoothProgress.value) >= 0.0008f) {
                        lastSnapNanos = frameNanos
                        targetFrac = nextFrac
                    }
                }
            }
            if (!state.isDragging && targetFrac >= 0f) {
                state.smoothProgress.snapTo(targetFrac)
            }
        }
    }

    return state
}
