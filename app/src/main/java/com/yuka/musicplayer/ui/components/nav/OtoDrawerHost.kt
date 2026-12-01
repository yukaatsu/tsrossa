package com.yuka.musicplayer.ui.components.nav

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.yuka.musicplayer.ui.theme.OtoMotion
import com.yuka.musicplayer.ui.theme.RegisterModalBlur
import com.yuka.musicplayer.ui.theme.m3SurfaceBase
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

internal fun shouldDismissDrawerOnRelease(
    offsetX: Float,
    velocityX: Float,
    drawerWidthPx: Float
): Boolean {
    if (drawerWidthPx <= 0f) return false
    return offsetX <= -drawerWidthPx * 0.35f || velocityX < -600f
}

/**
 * Animatable host container managing navigation drawer swipe-left dismiss physics,
 * scrim alpha, and back-button handling.
 */
@Composable
internal fun OtoDrawerHost(
    visible: Boolean,
    onDismiss: () -> Unit,
    drawerContent: @Composable ColumnScope.() -> Unit
) {
    val density = LocalDensity.current
    val drawerWidthDp = 312.dp
    val drawerWidthPx = with(density) { drawerWidthDp.toPx() }
    val offsetXAnim = remember { Animatable(-drawerWidthPx) }
    var isComposed by remember { mutableStateOf(visible) }
    var isDismissing by remember { mutableStateOf(false) }
    val coroutineScope = rememberCoroutineScope()
    val currentOnDismiss by rememberUpdatedState(onDismiss)

    LaunchedEffect(visible, drawerWidthPx) {
        if (visible) {
            isDismissing = false
            val wasClosed = !isComposed || offsetXAnim.value <= -drawerWidthPx + 1f
            isComposed = true
            if (wasClosed) {
                offsetXAnim.snapTo(-drawerWidthPx)
            }
            offsetXAnim.animateTo(
                targetValue = 0f,
                animationSpec = tween(OtoMotion.DrawerEnterMs, easing = OtoMotion.EmphasizedDecelerate)
            )
        } else if (isComposed) {
            isDismissing = true
            offsetXAnim.animateTo(
                targetValue = -drawerWidthPx,
                animationSpec = tween(OtoMotion.DrawerExitMs, easing = OtoMotion.EmphasizedAccelerate)
            )
            isComposed = false
            isDismissing = false
        }
    }

    if (!isComposed && !visible) return

    RegisterModalBlur(visible = visible && !isDismissing)

    BackHandler(enabled = visible) {
        isDismissing = true
        currentOnDismiss()
    }

    val drawerSwipeModifier = Modifier.pointerInput(drawerWidthPx) {
        val velocityTracker = VelocityTracker()
        detectHorizontalDragGestures(
            onDragStart = { velocityTracker.resetTracking() },
            onHorizontalDrag = { change, dragAmount ->
                change.consume()
                velocityTracker.addPosition(change.uptimeMillis, change.position)
                coroutineScope.launch {
                    val next = (offsetXAnim.value + dragAmount).coerceIn(-drawerWidthPx, 0f)
                    offsetXAnim.snapTo(next)
                }
            },
            onDragEnd = {
                val velocityX = velocityTracker.calculateVelocity().x
                coroutineScope.launch {
                    if (shouldDismissDrawerOnRelease(offsetXAnim.value, velocityX, drawerWidthPx)) {
                        isDismissing = true
                        offsetXAnim.animateTo(
                            targetValue = -drawerWidthPx,
                            animationSpec = tween(OtoMotion.DrawerExitMs, easing = OtoMotion.EmphasizedAccelerate)
                        )
                        isComposed = false
                        isDismissing = false
                        currentOnDismiss()
                    } else {
                        offsetXAnim.animateTo(
                            targetValue = 0f,
                            animationSpec = OtoMotion.SheetSettleSpring
                        )
                    }
                }
            },
            onDragCancel = {
                coroutineScope.launch {
                    offsetXAnim.animateTo(0f, animationSpec = OtoMotion.SheetSettleSpring)
                }
            }
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .then(drawerSwipeModifier)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawBehind {
                    val openFraction = (1f + (offsetXAnim.value / drawerWidthPx)).coerceIn(0f, 1f)
                    if (openFraction > 0.001f) {
                        drawRect(Color.Black.copy(alpha = 0.48f * openFraction))
                    }
                }
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {
                        isDismissing = true
                        currentOnDismiss()
                    }
                )
        )

        Column(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .width(drawerWidthDp)
                .fillMaxHeight()
                .graphicsLayer {
                    translationX = offsetXAnim.value.roundToInt().toFloat()
                }
                .clip(RoundedCornerShape(topEnd = 28.dp, bottomEnd = 28.dp))
                .background(m3SurfaceBase().copy(alpha = 1f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) {}
                .navigationBarsPadding(),
            content = drawerContent
        )
    }
}
