package com.yuka.musicplayer.ui.views.player

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalHapticFeedback
import com.yuka.musicplayer.ui.app.LayoutCoordsRef
import com.yuka.musicplayer.ui.app.RawWindowDragTracker
import kotlin.math.abs

/**
 * Coordinates vertical drag-to-collapse (down) and drag-to-open-queue (up) gestures
 * across the Now Playing container without interfering with horizontal scrubbers/sliders.
 */
@Composable
internal fun NowPlayingGestureOverlay(
    screenHeightPx: Float,
    sheetProgressProvider: () -> Float,
    onQueueDragFractionChanged: (Float) -> Unit,
    onQueueDragEnd: ((fraction: Float, velocityY: Float, shouldOpen: Boolean) -> Unit)? = null,
    onSheetVerticalDragDelta: ((Float) -> Unit)?,
    onSheetVerticalDragEnd: ((velocityY: Float) -> Unit)?,
    onSheetVerticalDragCancel: (() -> Unit)?,
    onCollapse: (() -> Unit)?,
    onOpenQueue: () -> Unit,
    content: @Composable BoxScope.() -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val currentOnCollapse by rememberUpdatedState(onCollapse)
    val currentOnOpenQueue by rememberUpdatedState(onOpenQueue)
    val currentOnQueueDragFractionChanged by rememberUpdatedState(onQueueDragFractionChanged)
    val currentOnQueueDragEnd by rememberUpdatedState(onQueueDragEnd)
    val currentOnSheetVerticalDragDelta by rememberUpdatedState(onSheetVerticalDragDelta)
    val currentOnSheetVerticalDragEnd by rememberUpdatedState(onSheetVerticalDragEnd)
    val currentOnSheetVerticalDragCancel by rememberUpdatedState(onSheetVerticalDragCancel)
    val currentSheetProgressProvider by rememberUpdatedState(sheetProgressProvider)

    val gestureHostCoordsRef = remember { LayoutCoordsRef() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .onGloballyPositioned { gestureHostCoordsRef.value = it }
            .statusBarsPadding()
            .navigationBarsPadding()
            .pointerInput(Unit) {
                // Consume all taps on empty space so they do not click-through to background views
                detectTapGestures(onTap = { /* consume tap */ })
            }
            .pointerInput(Unit) {
                val slopPx = viewConfiguration.touchSlop
                awaitEachGesture {
                    // Wait for pointer down FIRST so return@awaitEachGesture when collapsed never busy-loops Main Thread.
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Main)
                    if (currentSheetProgressProvider() < 0.08f) return@awaitEachGesture

                    val pointerId = down.id
                    val coordsAtDown = gestureHostCoordsRef.value?.takeIf { it.isAttached }
                    val startWinY = coordsAtDown?.localToWindow(down.position)?.y ?: down.position.y
                    val rawYTracker = RawWindowDragTracker().apply { start(startWinY) }
                    val velocityTracker = VelocityTracker()
                    velocityTracker.addPosition(down.uptimeMillis, Offset.Zero)

                    var queueDragPx = 0f
                    var gestureDirection = 0 // 0 = undecided, -1 = queue (up), +1 = collapse (down)
                    var lastDragDelta = 0f

                    var totalDx = 0f
                    var axis = 0 // 0 = undecided, 2 = vertical (own)
                    var wasCancelled = false
                    var handledGestureEnd = false

                    try {
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Main)
                            val change = event.changes.firstOrNull { it.id == pointerId } ?: break
                            if (!change.pressed) {
                                break
                            }
                            if (change.isConsumed) {
                                wasCancelled = true
                                break
                            }

                            val localDelta = change.positionChange()
                            val coords = gestureHostCoordsRef.value?.takeIf { it.isAttached }
                            val winY = coords?.localToWindow(change.position)?.y
                            val rawDy = if (winY != null) {
                                rawYTracker.update(winY)
                            } else {
                                rawYTracker.update(startWinY + rawYTracker.cumulativeDeltaY + localDelta.y)
                            }

                            totalDx += localDelta.x
                            val totalDy = rawYTracker.cumulativeDeltaY
                            velocityTracker.addPosition(change.uptimeMillis, Offset(0f, totalDy))

                            if (abs(rawDy) > 0.5f) {
                                lastDragDelta = rawDy
                            }

                            if (axis == 0 && (abs(totalDx) > slopPx || abs(totalDy) > slopPx)) {
                                if (abs(totalDx) > abs(totalDy)) {
                                    // Yield horizontal gestures to scrubbers and volume sliders.
                                    break
                                } else {
                                    axis = 2
                                }
                            }

                            if (axis == 2) {
                                change.consume()
                                if (gestureDirection == 0) {
                                    gestureDirection = if (totalDy < 0f) -1 else 1
                                }
                                val deltaToApply = rawDy
                                when (gestureDirection) {
                                    1 -> {
                                        currentOnQueueDragFractionChanged(0f)
                                        queueDragPx = 0f
                                        currentOnSheetVerticalDragDelta?.invoke(deltaToApply)
                                    }
                                    -1 -> {
                                        val nextQueuePx = (queueDragPx - deltaToApply).coerceAtLeast(0f)
                                        queueDragPx = nextQueuePx
                                        val safeQueueTravelPx = (screenHeightPx * 0.42f).coerceAtLeast(1f)
                                        val fraction = (nextQueuePx / safeQueueTravelPx).coerceIn(0f, 1f)
                                        currentOnQueueDragFractionChanged(fraction)
                                    }
                                }
                            }
                        }

                        val rawVelocityY = velocityTracker.calculateVelocity().y
                        val safeVelocityY = if (rawVelocityY.isFinite()) rawVelocityY else 0f
                        val cumulativeDragY = rawYTracker.cumulativeDeltaY
                        if (wasCancelled) {
                            handledGestureEnd = true
                            val wasCollapse = gestureDirection == 1
                            val wasQueueDrag = gestureDirection == -1
                            if (wasQueueDrag) {
                                val dragEndCb = currentOnQueueDragEnd
                                if (dragEndCb != null) {
                                    dragEndCb(0f, 0f, false)
                                } else {
                                    currentOnQueueDragFractionChanged(0f)
                                }
                            } else {
                                currentOnQueueDragFractionChanged(0f)
                            }
                            if (wasCollapse) {
                                currentOnSheetVerticalDragCancel?.invoke()
                            }
                        } else {
                            when (gestureDirection) {
                                1 -> {
                                    handledGestureEnd = true
                                    val dragEnd = currentOnSheetVerticalDragEnd
                                    if (dragEnd != null) {
                                        currentOnQueueDragFractionChanged(0f)
                                        dragEnd(safeVelocityY)
                                    } else if (cumulativeDragY > 110f && lastDragDelta >= -1.5f) {
                                        currentOnQueueDragFractionChanged(0f)
                                        currentOnCollapse?.invoke()
                                    }
                                }
                                -1 -> {
                                    handledGestureEnd = true
                                    val safeQueueTravelPx = (screenHeightPx * 0.42f).coerceAtLeast(1f)
                                    val queueFraction = (queueDragPx / safeQueueTravelPx).coerceIn(0f, 1f)
                                    val shouldOpen = queueFraction > 0.22f || safeVelocityY < -650f
                                    if (shouldOpen) {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    }
                                    val dragEndCb = currentOnQueueDragEnd
                                    if (dragEndCb != null) {
                                        dragEndCb(queueFraction, safeVelocityY, shouldOpen)
                                    } else if (shouldOpen) {
                                        currentOnQueueDragFractionChanged(0f)
                                        currentOnOpenQueue()
                                    } else {
                                        currentOnQueueDragFractionChanged(0f)
                                    }
                                }
                                else -> {
                                    currentOnQueueDragFractionChanged(0f)
                                }
                            }
                        }
                    } finally {
                        if (!handledGestureEnd) {
                            when (gestureDirection) {
                                1 -> currentOnSheetVerticalDragCancel?.invoke()
                                -1 -> currentOnQueueDragFractionChanged(0f)
                            }
                        }
                    }
                }
            },
        content = content
    )
}
