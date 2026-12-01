package com.yuka.musicplayer.ui.views.player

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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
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
import com.yuka.musicplayer.ui.theme.OtoMonoFont
import com.yuka.musicplayer.ui.theme.m3OnSurface
import com.yuka.musicplayer.ui.theme.m3OnSurfaceVariant
import com.yuka.musicplayer.ui.theme.m3SurfaceContainerHigh
import com.yuka.musicplayer.util.AudioFormatters
import kotlin.math.roundToInt

/**
 * Material 3 Precision Scrubber with isolated state reads & energy-efficient frame pacing via [rememberScrubberClockState].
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
    val haptic = LocalHapticFeedback.current

    val clockState = rememberScrubberClockState(
        playbackPosition = playbackPosition,
        durationSeconds = durationSeconds,
        isPlaying = isPlaying,
        trackKey = trackKey,
        positionProvider = positionProvider,
        isSurfaceActive = isSurfaceActive
    )

    val durSecInt = remember(durationSeconds) { durationSeconds.toInt() }
    val durStr = remember(durSecInt) {
        AudioFormatters.formatDurationPadded(durSecInt * 1000L, emptyPlaceholder = "00:00")
    }

    val animatedThumbRadius by animateFloatAsState(
        targetValue = if (clockState.isDragging) 7f else 5.5f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = 500f),
        label = "thumbRadius"
    )
    val railInactiveColor = dynamicColor.copy(alpha = 0.24f)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .systemGestureExclusion()
    ) {
        val density = LocalDensity.current
        val enterCancelPx = with(density) { 36.dp.toPx() }
        val exitCancelPx = with(density) { 24.dp.toPx() }

        Column(modifier = Modifier.fillMaxWidth()) {
            val sliderTrackBlock: @Composable (Modifier) -> Unit = { boxModifier ->
                BoxWithConstraints(modifier = boxModifier) {
                    val slotWidthPx = constraints.maxWidth.toFloat().coerceAtLeast(1f)
                    val slotTrackStart = with(density) { 6.dp.toPx() }
                    val slotTrackEnd = slotWidthPx - slotTrackStart
                    val slotTrackWidth = (slotTrackEnd - slotTrackStart).coerceAtLeast(1f)

                    if (clockState.isDragging && durationSeconds > 0.0) {
                        val pillWidthPx = with(density) { 64.dp.toPx() }
                        val thumbXPx = slotTrackStart + clockState.dragProgress * slotTrackWidth
                        val pillXPx = (thumbXPx - pillWidthPx / 2f)
                            .coerceIn(0f, (slotWidthPx - pillWidthPx).coerceAtLeast(0f))
                        val pillYPx = with(density) { (-28).dp.toPx() }
                        val previewSec = (clockState.dragProgress * durationSeconds).toInt()
                        val previewLabel = remember(previewSec, clockState.isInCancelZone) {
                            if (clockState.isInCancelZone) {
                                "Cancel"
                            } else {
                                AudioFormatters.formatDurationPadded(previewSec * 1000L, emptyPlaceholder = "00:00")
                            }
                        }

                        Box(
                            modifier = Modifier
                                .offset { IntOffset(pillXPx.roundToInt(), pillYPx.roundToInt()) }
                                .defaultMinSize(minWidth = 56.dp)
                                .clip(RoundedCornerShape(50))
                                .background(
                                    if (clockState.isInCancelZone) Color(0xFFB3261E) else m3SurfaceContainerHigh()
                                )
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = previewLabel,
                                color = if (clockState.isInCancelZone) Color.White else m3OnSurface(),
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
                                    val initialProgress = clockState.smoothProgress.value.coerceIn(0f, 1f)
                                    clockState.isInCancelZone = false
                                    clockState.isDragging = true
                                    clockState.dragProgress = ((down.position.x - slotTrackStart) / slotTrackWidth).coerceIn(0f, 1f)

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
                                            currentlyCancelling = clockState.isInCancelZone
                                        )
                                        if (nextCancel != clockState.isInCancelZone) {
                                            clockState.isInCancelZone = nextCancel
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        }
                                        if (!nextCancel) {
                                            clockState.dragProgress = ((change.position.x - slotTrackStart) / slotTrackWidth).coerceIn(0f, 1f)
                                        }
                                    }

                                    val wasCancelled = clockState.isInCancelZone
                                    clockState.isInCancelZone = false
                                    if (wasCancelled) {
                                        clockState.dragProgress = initialProgress
                                        clockState.isDragging = false
                                        return@awaitEachGesture
                                    }

                                    val dur = currentDurationSeconds
                                    if (dur <= 0.0) {
                                        clockState.isDragging = false
                                        return@awaitEachGesture
                                    }
                                    val rawSeekSec = clockState.dragProgress.toDouble() * dur
                                    val safeMaxSeekSec = if (dur > 0.5) (dur - 0.25) else dur
                                    val finalSeekSec = rawSeekSec.coerceIn(0.0, safeMaxSeekSec)
                                    clockState.commitSeek(finalSeekSec)
                                    currentOnSeekTo(finalSeekSec)
                                }
                            }
                    ) {
                        val cy = size.height / 2f
                        val baseStroke = trackStrokeDp.dp.toPx()
                        val trackStroke = if (clockState.isDragging) baseStroke + 1.dp.toPx() else baseStroke
                        val pendingTarget = clockState.pendingSeekTargetSec
                        val currentProgress = when {
                            clockState.isDragging -> clockState.dragProgress
                            pendingTarget != null && durationSeconds > 0.0 ->
                                (pendingTarget / durationSeconds).toFloat().coerceIn(0f, 1f)
                            else -> clockState.smoothProgress.value
                        }
                        val thumbXPx = slotTrackStart + currentProgress * slotTrackWidth
                        val thumbR = with(density) { animatedThumbRadius.dp.toPx() }
                        val activeColor = if (clockState.isDragging && clockState.isInCancelZone) Color(0xFFB3261E) else dynamicColor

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
                            val barH = if (clockState.isDragging) 18.dp.toPx() else 14.dp.toPx()
                            val barW = if (clockState.isDragging) 4.5.dp.toPx() else 3.5.dp.toPx()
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
                        clockState = clockState,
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

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp)
                        .padding(top = 3.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ScrubberCurrentTimeText(
                        clockState = clockState,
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

@Composable
private fun ScrubberCurrentTimeText(
    clockState: ScrubberClockState,
    durationSeconds: Double,
    dynamicColor: Color,
    modifier: Modifier = Modifier
) {
    val dragging = clockState.isDragging
    val pending = clockState.pendingSeekTargetSec
    val curSecInt = when {
        dragging -> (clockState.dragProgress * durationSeconds).toInt()
        pending != null -> pending.toInt()
        else -> clockState.displayPosSec
    }
    val posStr = remember(curSecInt) {
        AudioFormatters.formatDurationPadded(curSecInt * 1000L, emptyPlaceholder = "00:00")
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
