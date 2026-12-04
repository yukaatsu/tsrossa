package com.yuka.musicplayer.ui.components.nav

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import com.yuka.musicplayer.ui.app.LayoutCoordsRef
import com.yuka.musicplayer.ui.app.OtoSheetChoreography
import com.yuka.musicplayer.ui.app.RawWindowDragTracker
import com.yuka.musicplayer.ui.theme.OtoMotion
import kotlinx.coroutines.launch
import kotlin.math.abs

internal enum class MiniPlayerGestureAction {
    NONE,
    EXPAND_NOW_PLAYING,
    DISMISS_STOP,
    SKIP_NEXT,
    SKIP_PREV
}

/**
 * Resolves axis-locked drag outcome for MiniPlayer:
 * - lockedAxis == 1 (horizontal): swipe left -> SKIP_NEXT, swipe right -> SKIP_PREV (distance OR fling velocity).
 * - lockedAxis == 2 (vertical): swipe up -> EXPAND_NOW_PLAYING, swipe down -> DISMISS_STOP.
 */
internal fun resolveMiniPlayerGesture(
    lockedAxis: Int,
    totalDx: Float,
    totalDy: Float,
    horizontalThresholdPx: Float,
    expandThresholdPx: Float,
    dismissThresholdPx: Float,
    velocityX: Float = 0f,
    horizontalFlingThresholdPxPerSec: Float = 650f
): MiniPlayerGestureAction {
    return when (lockedAxis) {
        1 -> when {
            totalDx <= -horizontalThresholdPx || (totalDx < -horizontalThresholdPx * 0.25f && velocityX <= -horizontalFlingThresholdPxPerSec) -> MiniPlayerGestureAction.SKIP_NEXT
            totalDx >= horizontalThresholdPx || (totalDx > horizontalThresholdPx * 0.25f && velocityX >= horizontalFlingThresholdPxPerSec) -> MiniPlayerGestureAction.SKIP_PREV
            else -> MiniPlayerGestureAction.NONE
        }
        2 -> when {
            totalDy <= -expandThresholdPx -> MiniPlayerGestureAction.EXPAND_NOW_PLAYING
            totalDy >= dismissThresholdPx -> MiniPlayerGestureAction.DISMISS_STOP
            else -> MiniPlayerGestureAction.NONE
        }
        else -> MiniPlayerGestureAction.NONE
    }
}

/**
 * Computes MiniPlayer opacity as unified sheet [sheetProgress] sweeps upward (Oto Music 0..8%).
 */
internal fun computeMiniPlayerExpandAlpha(sheetProgress: Float): Float {
    return OtoSheetChoreography.computeMiniContentAlpha(sheetProgress)
}

/**
 * Locks vertical sub-mode once first non-zero direction is chosen:
 * -1 = downward dismiss, 1 = upward Now Playing expand. Prevents upward finger tremor
 * from hijacking an active downward dismiss gesture.
 */
internal fun lockMiniPlayerVerticalSubMode(currentSubMode: Int, totalDy: Float): Int {
    if (currentSubMode != 0) return currentSubMode
    return if (totalDy < 0f) 1 else -1
}

@Stable
internal class MiniDismissDragState(
    val dragYAnim: Animatable<Float, AnimationVector1D> = Animatable(0f)
) {
    var isDraggingDown by mutableStateOf(false)
    var liveDragY by mutableFloatStateOf(0f)

    fun currentOffsetY(): Float = if (isDraggingDown) liveDragY else dragYAnim.value
}

/**
 * Unified axis-locked pointer modifier handling MiniPlayer tap-to-expand,
 * horizontal track skip, vertical sheet pull-up, and pull-down stop/dismiss.
 */
@Composable
internal fun rememberMiniPlayerGestureModifier(
    dragXAnim: Animatable<Float, AnimationVector1D>,
    dismissDragState: MiniDismissDragState,
    dismissThresholdPx: Float,
    applyDismissTransformLocally: Boolean = true,
    sheetProgressProvider: () -> Float,
    onPlayNext: () -> Unit,
    onPlayPrev: () -> Unit,
    onNavigateToNowPlaying: () -> Unit,
    onStopAndDismiss: () -> Unit,
    onSheetPullUpDelta: ((Float) -> Unit)?,
    onSheetPullUpEnd: ((Float) -> Unit)?,
    onSheetPullUpCancel: (() -> Unit)?
): Modifier {
    val haptic = LocalHapticFeedback.current
    val gestureScope = rememberCoroutineScope()
    val hostCoordsRef = remember { LayoutCoordsRef() }

    val currentSheetProgressProvider by rememberUpdatedState(sheetProgressProvider)
    val currentOnPlayNext by rememberUpdatedState(onPlayNext)
    val currentOnPlayPrev by rememberUpdatedState(onPlayPrev)
    val currentOnExpand by rememberUpdatedState(onNavigateToNowPlaying)
    val currentOnDismiss by rememberUpdatedState(onStopAndDismiss)
    val currentOnPullUpDelta by rememberUpdatedState(onSheetPullUpDelta)
    val currentOnPullUpEnd by rememberUpdatedState(onSheetPullUpEnd)
    val currentOnPullUpCancel by rememberUpdatedState(onSheetPullUpCancel)

    return Modifier
        .onGloballyPositioned { hostCoordsRef.value = it }
        .pointerInput(Unit) {
            val slopPx = viewConfiguration.touchSlop
            val horizontalThresholdPx = 64.dp.toPx()
            val maxHorizontalDragPx = 72.dp.toPx()
            val expandThresholdPx = 32.dp.toPx()
            val localDismissThresholdPx = 48.dp.toPx()

            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Main)
                if (currentSheetProgressProvider() > 0.25f) return@awaitEachGesture
                val pointerId = down.id
                var lockedAxis = 0
                var verticalSubMode = 0
                var totalDx = 0f
                var totalDy = 0f
                val coordsAtDown = hostCoordsRef.value?.takeIf { it.isAttached }
                val startWindowY = coordsAtDown?.localToWindow(down.position)?.y ?: down.position.y
                val rawYTracker = RawWindowDragTracker().apply { start(startWindowY) }
                val velocityTracker = VelocityTracker()
                velocityTracker.addPosition(down.uptimeMillis, Offset.Zero)
                var pointerUpCleanly = false
                var handledGestureEnd = false

                try {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Main)
                        val change = event.changes.firstOrNull { it.id == pointerId } ?: break
                        if (!change.pressed) {
                            pointerUpCleanly = !change.isConsumed
                            break
                        }
                        if (change.isConsumed) {
                            lockedAxis = -1
                            break
                        }
                        val localDelta = change.positionChange()
                        val coords = hostCoordsRef.value?.takeIf { it.isAttached }
                        val windowY = coords?.localToWindow(change.position)?.y
                        val rawDy = if (windowY != null) {
                            rawYTracker.update(windowY)
                        } else {
                            rawYTracker.update(startWindowY + rawYTracker.cumulativeDeltaY + localDelta.y)
                        }
                        totalDx += localDelta.x
                        totalDy = rawYTracker.cumulativeDeltaY
                        velocityTracker.addPosition(change.uptimeMillis, Offset(totalDx, totalDy))

                        if (lockedAxis == 0 && (abs(totalDx) > slopPx || abs(totalDy) > slopPx)) {
                            lockedAxis = if (abs(totalDx) > abs(totalDy)) 1 else 2
                        }

                        if (lockedAxis == 1) {
                            change.consume()
                            dismissDragState.isDraggingDown = false
                            dismissDragState.liveDragY = 0f
                            gestureScope.launch {
                                dragXAnim.snapTo(totalDx.coerceIn(-maxHorizontalDragPx, maxHorizontalDragPx))
                                dismissDragState.dragYAnim.snapTo(0f)
                            }
                        } else if (lockedAxis == 2) {
                            change.consume()
                            val pullUpHandler = currentOnPullUpDelta
                            verticalSubMode = lockMiniPlayerVerticalSubMode(verticalSubMode, totalDy)
                            if (verticalSubMode == 1 && pullUpHandler != null) {
                                if (dismissDragState.isDraggingDown || dismissDragState.liveDragY != 0f) {
                                    dismissDragState.isDraggingDown = false
                                    dismissDragState.liveDragY = 0f
                                }
                                pullUpHandler(rawDy)
                            } else {
                                dismissDragState.isDraggingDown = true
                                dismissDragState.liveDragY = totalDy.coerceAtLeast(0f)
                            }
                        }
                    }

                    val velocity = velocityTracker.calculateVelocity()
                    var dismissed = false
                    when {
                        lockedAxis == 0 && pointerUpCleanly -> currentOnExpand()
                        verticalSubMode == 1 -> {
                            handledGestureEnd = true
                            val endHandler = currentOnPullUpEnd
                            if (endHandler != null) {
                                endHandler(velocity.y)
                            } else if (totalDy <= -expandThresholdPx) {
                                currentOnExpand()
                            }
                        }
                        lockedAxis == 1 || lockedAxis == 2 -> {
                            val action = resolveMiniPlayerGesture(
                                lockedAxis = lockedAxis,
                                totalDx = totalDx,
                                totalDy = totalDy,
                                horizontalThresholdPx = horizontalThresholdPx,
                                expandThresholdPx = expandThresholdPx,
                                dismissThresholdPx = localDismissThresholdPx,
                                velocityX = velocity.x
                            )
                            when (action) {
                                MiniPlayerGestureAction.SKIP_NEXT -> {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    currentOnPlayNext()
                                }
                                MiniPlayerGestureAction.SKIP_PREV -> {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    currentOnPlayPrev()
                                }
                                MiniPlayerGestureAction.EXPAND_NOW_PLAYING -> currentOnExpand()
                                MiniPlayerGestureAction.DISMISS_STOP -> {
                                    dismissed = true
                                    currentOnDismiss()
                                }
                                MiniPlayerGestureAction.NONE -> Unit
                            }
                        }
                        else -> {
                            if (verticalSubMode == 1) {
                                handledGestureEnd = true
                                currentOnPullUpCancel?.invoke()
                            }
                        }
                    }

                    if (!dismissed) {
                        val settledDragY = dismissDragState.currentOffsetY()
                        dismissDragState.isDraggingDown = false
                        dismissDragState.liveDragY = 0f
                        gestureScope.launch {
                            launch { dragXAnim.animateTo(0f, OtoMotion.TactileSpring) }
                            launch {
                                if (settledDragY != dismissDragState.dragYAnim.value) {
                                    dismissDragState.dragYAnim.snapTo(settledDragY)
                                }
                                dismissDragState.dragYAnim.animateTo(0f, OtoMotion.SheetSettleSpring)
                            }
                        }
                    }
                } finally {
                    if (!handledGestureEnd && verticalSubMode == 1) {
                        currentOnPullUpCancel?.invoke()
                    }
                    if (dismissDragState.isDraggingDown) {
                        dismissDragState.isDraggingDown = false
                        dismissDragState.liveDragY = 0f
                    }
                }
            }
        }
        .then(
            if (applyDismissTransformLocally) {
                Modifier.graphicsLayer {
                    val curY = dismissDragState.currentOffsetY()
                    translationY = curY
                    alpha = if (curY > 0f) {
                        (1f - (curY / (dismissThresholdPx * 2.5f))).coerceIn(0f, 1f)
                    } else {
                        1f
                    }
                }
            } else {
                Modifier
            }
        )
}
