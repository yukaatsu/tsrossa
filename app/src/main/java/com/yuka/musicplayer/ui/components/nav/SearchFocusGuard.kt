package com.yuka.musicplayer.ui.components.nav

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned

/**
 * Pure boundary test for outside-tap focus dismissal.
 * Returns false if [boundsRight <= boundsLeft] or [boundsBottom <= boundsTop] (unmeasured/empty rect).
 */
internal fun isTouchOutsideBounds(
    touchX: Float,
    touchY: Float,
    boundsLeft: Float,
    boundsTop: Float,
    boundsRight: Float,
    boundsBottom: Float
): Boolean {
    if (boundsRight <= boundsLeft || boundsBottom <= boundsTop) return false
    return touchX < boundsLeft || touchX > boundsRight || touchY < boundsTop || touchY > boundsBottom
}

/**
 * Clears input focus only on an active IME dismissal edge (open -> closed),
 * so programmatic focus requests are never cancelled while the keyboard is still opening.
 */
internal fun shouldClearFocusOnImeClose(wasImeVisible: Boolean, isImeVisible: Boolean): Boolean =
    wasImeVisible && !isImeVisible

/**
 * Tracks the composable's bounding box in root coordinates for [dismissFocusOnOutsideTap].
 */
fun Modifier.trackFocusBounds(onBoundsChanged: (Rect) -> Unit): Modifier =
    onGloballyPositioned { coords ->
        if (!coords.isAttached) return@onGloballyPositioned
        onBoundsChanged(coords.boundsInRoot())
    }

/**
 * Attaches an Initial-pass touch observer on the root container so any tap outside
 * the active input bounds clears focus immediately without consuming the tap event
 * (so buttons/cards still respond on the very first tap).
 */
@Composable
fun Modifier.dismissFocusOnOutsideTap(
    focusManager: FocusManager,
    activeInputBoundsProvider: () -> Rect?,
    onOutsideTap: () -> Unit = {}
): Modifier {
    val currentBoundsProvider by rememberUpdatedState(activeInputBoundsProvider)
    val currentOnOutsideTap by rememberUpdatedState(onOutsideTap)
    return pointerInput(focusManager) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            val bounds = currentBoundsProvider()
            if (bounds != null && isTouchOutsideBounds(
                    touchX = down.position.x,
                    touchY = down.position.y,
                    boundsLeft = bounds.left,
                    boundsTop = bounds.top,
                    boundsRight = bounds.right,
                    boundsBottom = bounds.bottom
                )
            ) {
                focusManager.clearFocus(force = true)
                currentOnOutsideTap()
            }
        }
    }
}

/**
 * Clears Compose focus when the soft keyboard closes (e.g. hardware Back or IME Done/dismiss).
 */
@Composable
fun ClearFocusWhenImeClosesEffect(
    isImeVisible: Boolean,
    focusManager: FocusManager,
    onImeClosed: () -> Unit = {}
) {
    val wasImeVisibleRef = remember { booleanArrayOf(false) }
    val currentOnImeClosed by rememberUpdatedState(onImeClosed)
    LaunchedEffect(isImeVisible) {
        if (shouldClearFocusOnImeClose(wasImeVisibleRef[0], isImeVisible)) {
            focusManager.clearFocus(force = true)
            currentOnImeClosed()
        }
        wasImeVisibleRef[0] = isImeVisible
    }
}
