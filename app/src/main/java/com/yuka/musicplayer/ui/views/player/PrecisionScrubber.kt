package com.yuka.musicplayer.ui.views

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yuka.musicplayer.ui.theme.LocalModalBlurCount
import com.yuka.musicplayer.ui.theme.OtoMonoFont
import com.yuka.musicplayer.ui.theme.m3OnSurface
import com.yuka.musicplayer.ui.theme.m3OnSurfaceVariant
import com.yuka.musicplayer.ui.theme.m3SurfaceContainerHigh
import kotlinx.coroutines.isActive
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Material 3 Precision Scrubber with isolated state reads & energy-efficient frame pacing:
 * - Zero recomposition of container or [centerBadgeSlot] during playback (only the 1Hz elapsed label updates).
 * - Stops completely (0 FPS, 0% CPU) when paused.
 * - Pauses frame polling when obscured by a modal bottom sheet so animations get 100% CPU/RenderThread.
 */
@Composable
fun PrecisionScrubber(
    playbackPosition: Double = 0.0,
    durationSeconds: Double,
    isPlaying: Boolean,
    dynamicColor: Color,
    onSeekTo: (Double) -> Unit,
    trackKey: Any? = null,
    centerBadgeSlot: (@Composable () -> Unit)? = null,
    positionProvider: (() -> Double)? = null,
    isSurfaceActive: Boolean = true,
    inlineSideTimestamps: Boolean = false,
    trackStrokeDp: Float = 3.5f,
    useVerticalThumb: Boolean = false,
    modifier: Modifier = Modifier
) {
    val currentOnSeekTo by rememberUpdatedState(onSeekTo)
    val currentDurationSeconds by rememberUpdatedState(durationSeconds)
    val currentPositionProvider by rememberUpdatedState(positionProvider)
    val currentPlaybackPosition by rememberUpdatedState(playbackPosition)

    var isDragging by remember { mutableStateOf(false) }
    var dragProgress by remember { mutableFloatStateOf(0f) }
    var isInCancelZone by remember { mutableStateOf(false) }
    val haptic = LocalHapticFeedback.current

    // Guard against snap-back: holds user's target seek position until JNI confirms playback arrived near it
    var pendingSeekTargetSec by remember { mutableStateOf<Double?>(null) }
    var pendingSeekTimeoutNanos by remember { mutableLongStateOf(0L) }

    val initialPositionSnapshot = remember(trackKey) {
        Snapshot.withoutReadObservation {
            currentPositionProvider?.invoke() ?: currentPlaybackPosition
        }
    }

    // Real-time anchor tracking from hardware / JNI updates
    var anchorPosSec by remember { mutableDoubleStateOf(initialPositionSnapshot) }
    var anchorNanos by remember { mutableLongStateOf(System.nanoTime()) }

    val smoothProgress = remember {
        Animatable(
            if (durationSeconds > 0.0) {
                (initialPositionSnapshot / durationSeconds).toFloat().coerceIn(0f, 1f)
            } else {
                0f
            }
        )
    }
    var displayPosSec by remember { mutableIntStateOf(initialPositionSnapshot.toInt()) }
    val durSecInt = remember(durationSeconds) { durationSeconds.toInt() }

    // Reset scrubber anchor and timer when switching tracks (Next / Prev / Track select)
    LaunchedEffect(trackKey) {
        isDragging = false
        isInCancelZone = false
        pendingSeekTargetSec = null
        val pos = Snapshot.withoutReadObservation {
            currentPositionProvider?.invoke() ?: currentPlaybackPosition
        }
        anchorPosSec = pos
        anchorNanos = System.nanoTime()
        displayPosSec = pos.toInt()
        val dur = currentDurationSeconds
        smoothProgress.snapTo(if (dur > 0.0) (pos / dur).toFloat().coerceIn(0f, 1f) else 0f)
    }

    // Re-anchor on play/pause state transitions so pausing freezes at the exact playback position
    LaunchedEffect(isPlaying) {
        val now = System.nanoTime()
        val pos = Snapshot.withoutReadObservation {
            currentPositionProvider?.invoke() ?: currentPlaybackPosition
        }
        if (!isDragging && pendingSeekTargetSec == null) {
            anchorPosSec = pos
            anchorNanos = now
            displayPosSec = pos.toInt()
        }
    }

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

    // Observe positionProvider inside LaunchedEffect via snapshotFlow (0 composition invalidation!)
    LaunchedEffect(trackKey, positionProvider != null) {
        if (currentPositionProvider != null) {
            snapshotFlow { currentPositionProvider?.invoke() ?: 0.0 }
                .collect { pos ->
                    applyPolledPosition(pos)
                }
        }
    }

    // Backwards-compatible sync for callers passing raw playbackPosition directly
    if (positionProvider == null) {
        LaunchedEffect(playbackPosition) {
            applyPolledPosition(playbackPosition)
        }
    }

    // Energy-efficient glide loop: 0% CPU when paused, pauses behind modals, ~30fps capped with movement threshold
    val lifecycleOwner = androidx.compose.ui.platform.LocalLifecycleOwner.current
    val modalBlurCount = LocalModalBlurCount.current
    LaunchedEffect(isPlaying, durationSeconds, trackKey, isSurfaceActive) {
        if (durationSeconds <= 0.0) {
            displayPosSec = 0
            smoothProgress.snapTo(0f)
            return@LaunchedEffect
        }

        if (!isSurfaceActive) {
            val pos = (pendingSeekTargetSec ?: anchorPosSec).coerceIn(0.0, durationSeconds)
            displayPosSec = pos.toInt()
            smoothProgress.snapTo((pos / durationSeconds).toFloat().coerceIn(0f, 1f))
            return@LaunchedEffect
        }

        if (!isPlaying) {
            if (!isDragging) {
                val pos = (pendingSeekTargetSec ?: anchorPosSec).coerceIn(0.0, durationSeconds)
                displayPosSec = pos.toInt()
                smoothProgress.snapTo((pos / durationSeconds).toFloat().coerceIn(0f, 1f))
            }
            return@LaunchedEffect
        }

        var lastSnapNanos = 0L
        while (isActive) {
            if (!lifecycleOwner.lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED) ||
                modalBlurCount.intValue > 0
            ) {
                kotlinx.coroutines.delay(250L)
                continue
            }

            var targetFrac = -1f
            withFrameNanos { frameNanos ->
                if (!isDragging) {
                    val guardTarget = pendingSeekTargetSec
                    val currentPosSec = if (guardTarget != null) {
                        guardTarget
                    } else {
                        val elapsedSec = (((frameNanos - anchorNanos).coerceAtLeast(0L)) / 1_000_000_000.0)
                            .coerceIn(0.0, 0.5)
                        (anchorPosSec + elapsedSec).coerceIn(0.0, durationSeconds)
                    }

                    val secInt = currentPosSec.toInt()
                    if (secInt != displayPosSec) {
                        displayPosSec = secInt
                    }

                    val nextFrac = (currentPosSec / durationSeconds).toFloat().coerceIn(0f, 1f)
                    val elapsedSinceSnap = frameNanos - lastSnapNanos
                    if (elapsedSinceSnap >= 33_000_000L && abs(nextFrac - smoothProgress.value) >= 0.0008f) {
                        lastSnapNanos = frameNanos
                        targetFrac = nextFrac
                    }
                }
            }
            if (!isDragging && targetFrac >= 0f) {
                smoothProgress.snapTo(targetFrac)
            }
        }
    }

    val durStr = remember(durSecInt) {
        val dMin = durSecInt / 60
        val dSec = durSecInt % 60
        String.format(Locale.US, "%02d:%02d", dMin, dSec)
    }

    val animatedThumbRadius by animateFloatAsState(
        targetValue = if (isDragging) 7f else 5.5f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = 500f),
        label = "thumbRadius"
    )

    val railInactiveColor = dynamicColor.copy(alpha = 0.24f)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .systemGestureExclusion()
    ) {
        val totalWidthPx = constraints.maxWidth.toFloat()
        val density = LocalDensity.current
        val trackStart = with(density) { 6.dp.toPx() }
        val trackEnd = totalWidthPx - trackStart
        val trackWidth = (trackEnd - trackStart).coerceAtLeast(1f)
        val enterCancelPx = with(density) { 36.dp.toPx() }
        val exitCancelPx = with(density) { 24.dp.toPx() }

        Column(modifier = Modifier.fillMaxWidth()) {
            val sliderTrackBlock: @Composable (Modifier) -> Unit = { boxModifier ->
                BoxWithConstraints(modifier = boxModifier) {
                    val slotWidthPx = constraints.maxWidth.toFloat().coerceAtLeast(1f)
                    val slotTrackStart = with(density) { 6.dp.toPx() }
                    val slotTrackEnd = slotWidthPx - slotTrackStart
                    val slotTrackWidth = (slotTrackEnd - slotTrackStart).coerceAtLeast(1f)

                    if (isDragging && durationSeconds > 0.0) {
                        val pillWidthPx = with(density) { 64.dp.toPx() }
                        val thumbXPx = slotTrackStart + dragProgress * slotTrackWidth
                        val pillXPx = (thumbXPx - pillWidthPx / 2f)
                            .coerceIn(0f, (slotWidthPx - pillWidthPx).coerceAtLeast(0f))
                        val pillYPx = with(density) { (-28).dp.toPx() }
                        val previewSec = (dragProgress * durationSeconds).toInt()
                        val previewLabel = remember(previewSec, isInCancelZone) {
                            if (isInCancelZone) {
                                "Cancel"
                            } else {
                                String.format(Locale.US, "%02d:%02d", previewSec / 60, previewSec % 60)
                            }
                        }

                        Box(
                            modifier = Modifier
                                .offset { IntOffset(pillXPx.roundToInt(), pillYPx.roundToInt()) }
                                .defaultMinSize(minWidth = 56.dp)
                                .clip(RoundedCornerShape(50))
                                .background(
                                    if (isInCancelZone) Color(0xFFB3261E) else m3SurfaceContainerHigh()
                                )
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = previewLabel,
                                color = if (isInCancelZone) Color.White else m3OnSurface(),
                                fontFamily = OtoMonoFont,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 11.sp,
                                maxLines = 1
                            )
                        }
                    }

                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(28.dp)
                            .pointerInput(slotTrackStart, slotTrackWidth, enterCancelPx, exitCancelPx) {
                                val centerY = size.height / 2f
                                awaitEachGesture {
                                    val down = awaitFirstDown(requireUnconsumed = false)
                                    if (currentDurationSeconds <= 0.0) return@awaitEachGesture
                                    down.consume()
                                    val initialProgress = smoothProgress.value.coerceIn(0f, 1f)
                                    isInCancelZone = false
                                    isDragging = true
                                    dragProgress = ((down.position.x - slotTrackStart) / slotTrackWidth).coerceIn(0f, 1f)

                                    while (true) {
                                        val event = awaitPointerEvent()
                                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                        if (!change.pressed) {
                                            change.consume()
                                            break
                                        }
                                        change.consume()
                                        val nextCancel = evaluateSeekCancelZone(
                                            dragOffsetYFromCenterPx = change.position.y - centerY,
                                            enterThresholdPx = enterCancelPx,
                                            exitThresholdPx = exitCancelPx,
                                            currentlyCancelling = isInCancelZone
                                        )
                                        if (nextCancel != isInCancelZone) {
                                            isInCancelZone = nextCancel
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        }
                                        if (!nextCancel) {
                                            dragProgress = ((change.position.x - slotTrackStart) / slotTrackWidth).coerceIn(0f, 1f)
                                        }
                                    }

                                    val wasCancelled = isInCancelZone
                                    isInCancelZone = false
                                    if (wasCancelled) {
                                        dragProgress = initialProgress
                                        isDragging = false
                                        return@awaitEachGesture
                                    }

                                    val dur = currentDurationSeconds
                                    if (dur <= 0.0) {
                                        isDragging = false
                                        return@awaitEachGesture
                                    }
                                    val rawSeekSec = dragProgress.toDouble() * dur
                                    val safeMaxSeekSec = if (dur > 0.5) (dur - 0.25) else dur
                                    val finalSeekSec = rawSeekSec.coerceIn(0.0, safeMaxSeekSec)
                                    pendingSeekTargetSec = finalSeekSec
                                    pendingSeekTimeoutNanos = System.nanoTime() + 800_000_000L
                                    anchorPosSec = finalSeekSec
                                    anchorNanos = System.nanoTime()
                                    displayPosSec = finalSeekSec.toInt()
                                    isDragging = false
                                    currentOnSeekTo(finalSeekSec)
                                }
                            }
                    ) {
                        val cy = size.height / 2f
                        val baseStroke = trackStrokeDp.dp.toPx()
                        val trackStroke = if (isDragging) baseStroke + 1.dp.toPx() else baseStroke
                        val currentProgress = if (isDragging) {
                            dragProgress
                        } else if (pendingSeekTargetSec != null && durationSeconds > 0.0) {
                            (pendingSeekTargetSec!! / durationSeconds).toFloat().coerceIn(0f, 1f)
                        } else {
                            smoothProgress.value
                        }
                        val thumbXPx = slotTrackStart + currentProgress * slotTrackWidth
                        val thumbR = with(density) { animatedThumbRadius.dp.toPx() }
                        val activeColor = if (isDragging && isInCancelZone) Color(0xFFB3261E) else dynamicColor

                        drawLine(
                            color = railInactiveColor,
                            start = Offset(slotTrackStart, cy),
                            end = Offset(slotTrackEnd, cy),
                            strokeWidth = trackStroke,
                            cap = StrokeCap.Round
                        )

                        if (currentProgress > 0f) {
                            drawLine(
                                color = activeColor,
                                start = Offset(slotTrackStart, cy),
                                end = Offset(thumbXPx, cy),
                                strokeWidth = trackStroke,
                                cap = StrokeCap.Round
                            )
                        }

                        if (useVerticalThumb) {
                            val barH = if (isDragging) 18.dp.toPx() else 14.dp.toPx()
                            val barW = if (isDragging) 4.5.dp.toPx() else 3.5.dp.toPx()
                            drawLine(
                                color = activeColor,
                                start = Offset(thumbXPx, cy - barH * 0.5f),
                                end = Offset(thumbXPx, cy + barH * 0.5f),
                                strokeWidth = barW,
                                cap = StrokeCap.Round
                            )
                        } else {
                            drawCircle(
                                color = activeColor,
                                radius = thumbR,
                                center = Offset(thumbXPx, cy)
                            )
                        }
                    }
                }
            }

            if (inlineSideTimestamps) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ScrubberCurrentTimeText(
                        isDraggingProvider = { isDragging },
                        dragProgressProvider = { dragProgress },
                        pendingSeekProvider = { pendingSeekTargetSec },
                        displayPosProvider = { displayPosSec },
                        durationSeconds = durationSeconds,
                        dynamicColor = dynamicColor,
                        modifier = Modifier.defaultMinSize(minWidth = 38.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    sliderTrackBlock(Modifier.weight(1f))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = durStr,
                        color = m3OnSurfaceVariant(),
                        fontFamily = OtoMonoFont,
                        fontSize = 11.sp,
                        textAlign = TextAlign.End,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.defaultMinSize(minWidth = 38.dp)
                    )
                }
            } else {
                sliderTrackBlock(Modifier.fillMaxWidth())

                // Timestamps & Centered Audio Quality / Codec Slot Row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp)
                        .padding(top = 3.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ScrubberCurrentTimeText(
                        isDraggingProvider = { isDragging },
                        dragProgressProvider = { dragProgress },
                        pendingSeekProvider = { pendingSeekTargetSec },
                        displayPosProvider = { displayPosSec },
                        durationSeconds = durationSeconds,
                        dynamicColor = dynamicColor,
                        modifier = Modifier.defaultMinSize(minWidth = 42.dp)
                    )

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        centerBadgeSlot?.invoke()
                    }

                    Text(
                        text = durStr,
                        color = m3OnSurfaceVariant(),
                        fontFamily = OtoMonoFont,
                        fontSize = 11.5.sp,
                        textAlign = TextAlign.End,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.defaultMinSize(minWidth = 42.dp)
                    )
                }
            }
        }
    }
}

/**
 * Isolated 1Hz text leaf so ticking timestamps never recompose the scrubber container or [centerBadgeSlot].
 */
@Composable
private fun ScrubberCurrentTimeText(
    isDraggingProvider: () -> Boolean,
    dragProgressProvider: () -> Float,
    pendingSeekProvider: () -> Double?,
    displayPosProvider: () -> Int,
    durationSeconds: Double,
    dynamicColor: Color,
    modifier: Modifier = Modifier
) {
    val dragging = isDraggingProvider()
    val pending = pendingSeekProvider()
    val curSecInt = if (dragging) {
        (dragProgressProvider() * durationSeconds).toInt()
    } else if (pending != null) {
        pending.toInt()
    } else {
        displayPosProvider()
    }
    val posStr = remember(curSecInt) {
        val curMin = curSecInt / 60
        val curSec = curSecInt % 60
        String.format(Locale.US, "%02d:%02d", curMin, curSec)
    }

    Text(
        text = posStr,
        color = if (dragging) dynamicColor else m3OnSurfaceVariant(),
        fontFamily = OtoMonoFont,
        fontWeight = FontWeight.Medium,
        fontSize = 11.5.sp,
        textAlign = TextAlign.Start,
        maxLines = 1,
        softWrap = false,
        modifier = modifier
    )
}

/**
 * Hysteresis check for Oto-style drag-away seek cancellation:
 * enters cancel zone when dragged past -enterThresholdPx above scrubber center,
 * and stays cancelled until dragged back below -exitThresholdPx.
 */
internal fun evaluateSeekCancelZone(
    dragOffsetYFromCenterPx: Float,
    enterThresholdPx: Float,
    exitThresholdPx: Float,
    currentlyCancelling: Boolean
): Boolean {
    return if (!currentlyCancelling) {
        dragOffsetYFromCenterPx <= -enterThresholdPx
    } else {
        dragOffsetYFromCenterPx <= -exitThresholdPx
    }
}
