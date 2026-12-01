package com.yuka.musicplayer.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import com.yuka.musicplayer.ui.theme.OtoMotion
import com.yuka.musicplayer.ui.theme.OtoRadii
import com.yuka.musicplayer.ui.theme.RegisterModalBlur
import com.yuka.musicplayer.ui.theme.glassMorphic
import com.yuka.musicplayer.ui.theme.m3OnSurface
import com.yuka.musicplayer.ui.theme.m3SurfaceBase
import kotlinx.coroutines.launch
import java.util.UUID

/**
 * Pure sizing helper guaranteeing every modal respects [maxHeightFraction] in both
 * compact wrapHeight mode and fixed tall-sheet mode without ever exploding to 90% screen.
 */
internal fun computeCappedSheetMaxHeight(
    availableHeight: Dp,
    maxHeightFraction: Float
): Dp = availableHeight * maxHeightFraction.coerceIn(0.35f, 0.92f)

/**
 * Zero-blink in-window Material 3 Modal Bottom Sheet Container:
 * - Mounted inside the activity root via [ModalOverlayPortal] (no OS WindowManager Popup / EGL alloc).
 * - Uniform 28.dp top corners, maxWidth = 480.dp, and pure RenderThread translationY + scrim drawBehind.
 * - Smooth 1:1 drag-down dismiss physics via Animatable + NestedScrollConnection.
 */
@Composable
fun CyberBottomSheet(
    visible: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    maxHeightFraction: Float = 0.85f,
    maxWidth: Dp = 480.dp,
    wrapHeight: Boolean = false,
    cornerRadius: Dp = OtoRadii.SheetTop,
    externalRevealProgressProvider: (() -> Float)? = null,
    isExternallyDragging: Boolean = false,
    content: @Composable ColumnScope.() -> Unit
) {
    val sheetId = remember { "sheet_${UUID.randomUUID()}" }
    var isMounted by remember { mutableStateOf(visible) }
    var isDismissing by remember { mutableStateOf(false) }
    val progress = remember { Animatable(0f) }
    val dragOffsetAnim = remember { Animatable(0f) }
    val coroutineScope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    val currentOnDismiss by rememberUpdatedState(onDismissRequest)
    val currentExternalProvider by rememberUpdatedState(externalRevealProgressProvider)
    val currentIsExternallyDragging by rememberUpdatedState(isExternallyDragging)
    var lastExternalFraction by remember { mutableFloatStateOf(0f) }
    var handingOffExternal by remember { mutableStateOf(false) }

    if (isExternallyDragging) {
        handingOffExternal = true
        lastExternalFraction = (currentExternalProvider?.invoke() ?: lastExternalFraction).coerceIn(0f, 1f)
    }

    LaunchedEffect(visible, isExternallyDragging) {
        if (isExternallyDragging) {
            isDismissing = false
            isMounted = true
            handingOffExternal = true
            dragOffsetAnim.snapTo(0f)
        } else if (visible) {
            isDismissing = false
            isMounted = true
            dragOffsetAnim.snapTo(0f)
            if (handingOffExternal) {
                val startP = (currentExternalProvider?.invoke() ?: lastExternalFraction).coerceIn(0f, 1f)
                if (startP > 0.001f) {
                    progress.snapTo(startP)
                }
                handingOffExternal = false
                lastExternalFraction = 0f
            } else if (progress.value < 0.01f) {
                progress.snapTo(0f)
            }
            progress.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = OtoMotion.SheetEnterMs,
                    easing = OtoMotion.EmphasizedDecelerate
                )
            )
        } else {
            isDismissing = true
            if (handingOffExternal) {
                val startP = (currentExternalProvider?.invoke() ?: lastExternalFraction).coerceIn(0f, 1f)
                if (startP > 0.001f) {
                    progress.snapTo(startP)
                }
                handingOffExternal = false
                lastExternalFraction = 0f
            }
            if (progress.value > 0.01f) {
                progress.animateTo(
                    targetValue = 0f,
                    animationSpec = tween(
                        durationMillis = OtoMotion.SheetExitMs,
                        easing = OtoMotion.EmphasizedAccelerate
                    )
                )
            }
            isMounted = false
            isDismissing = false
            dragOffsetAnim.snapTo(0f)
        }
    }

    val isPortalActive = visible || isMounted || isExternallyDragging || handingOffExternal
    RegisterModalBlur(visible = visible && !isDismissing)

    val triggerDismiss: () -> Unit = {
        if (!isDismissing) {
            isDismissing = true
            focusManager.clearFocus(force = true)
            coroutineScope.launch {
                progress.animateTo(
                    0f,
                    tween(durationMillis = OtoMotion.SheetExitMs, easing = OtoMotion.EmphasizedAccelerate)
                )
                currentOnDismiss()
            }
        }
    }

    BackHandler(enabled = visible && !isDismissing) {
        triggerDismiss()
    }

    ModalOverlayPortal(
        id = sheetId,
        active = isPortalActive,
        zIndex = 80f
    ) {
        val sheetSurface = m3SurfaceBase().copy(alpha = 1f)
        val density = LocalDensity.current
        val minDismissDragPx = with(density) { 120.dp.toPx() }
        val minFlingDismissDragPx = with(density) { 80.dp.toPx() }
        var contentScrolledInCurrentGesture by remember { mutableStateOf(false) }
        var lastContentScrollTimeMs by remember { mutableLongStateOf(0L) }

        val nestedScrollConnection = remember(minDismissDragPx, minFlingDismissDragPx) {
            object : NestedScrollConnection {
                override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                    val curDrag = dragOffsetAnim.value
                    if (source == NestedScrollSource.Drag && curDrag > 0f && available.y < 0f) {
                        val delta = available.y.coerceAtLeast(-curDrag)
                        coroutineScope.launch { dragOffsetAnim.snapTo((curDrag + delta).coerceAtLeast(0f)) }
                        return Offset(0f, delta)
                    }
                    return Offset.Zero
                }

                override fun onPostScroll(
                    consumed: Offset,
                    available: Offset,
                    source: NestedScrollSource
                ): Offset {
                    val now = android.os.SystemClock.uptimeMillis()
                    if (kotlin.math.abs(consumed.y) > 0.5f) {
                        contentScrolledInCurrentGesture = true
                        lastContentScrollTimeMs = now
                    }
                    if (source == NestedScrollSource.Drag && available.y > 0f) {
                        val cooledDownSinceTopHit = (now - lastContentScrollTimeMs) > 220L
                        if (!contentScrolledInCurrentGesture && cooledDownSinceTopHit) {
                            coroutineScope.launch {
                                dragOffsetAnim.snapTo((dragOffsetAnim.value + available.y * 0.65f).coerceAtLeast(0f))
                            }
                            return Offset(0f, available.y)
                        } else {
                            coroutineScope.launch { dragOffsetAnim.snapTo(0f) }
                            return Offset(0f, available.y)
                        }
                    }
                    return Offset.Zero
                }

                override suspend fun onPreFling(available: Velocity): Velocity {
                    val now = android.os.SystemClock.uptimeMillis()
                    val cooledDownSinceTopHit = (now - lastContentScrollTimeMs) > 220L
                    val curDrag = dragOffsetAnim.value
                    if (!contentScrolledInCurrentGesture && cooledDownSinceTopHit &&
                        (curDrag > minDismissDragPx || (curDrag > minFlingDismissDragPx && available.y > 2200f))
                    ) {
                        triggerDismiss()
                        return available
                    } else if (curDrag > 0f) {
                        coroutineScope.launch {
                            dragOffsetAnim.animateTo(0f, OtoMotion.SheetSettleSpring)
                        }
                        return available
                    }
                    return Velocity.Zero
                }

                override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                    if (kotlin.math.abs(consumed.y) > 1f) {
                        lastContentScrollTimeMs = android.os.SystemClock.uptimeMillis()
                    }
                    contentScrolledInCurrentGesture = false
                    return Velocity.Zero
                }
            }
        }

        val resolveProgress: () -> Float = {
            if (currentIsExternallyDragging) {
                val ext = (currentExternalProvider?.invoke() ?: 0f).coerceIn(0f, 1f)
                lastExternalFraction = ext
                ext
            } else if (handingOffExternal) {
                (currentExternalProvider?.invoke() ?: lastExternalFraction).coerceIn(0f, 1f)
            } else {
                progress.value.coerceIn(0f, 1f)
            }
        }

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .imePadding()
                .drawBehind {
                    val scrimAlpha = 0.56f * resolveProgress()
                    if (scrimAlpha > 0.001f) {
                        drawRect(Color.Black.copy(alpha = scrimAlpha))
                    }
                }
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) { triggerDismiss() },
            contentAlignment = Alignment.BottomCenter
        ) {
            val cappedMaxHeight = computeCappedSheetMaxHeight(maxHeight, maxHeightFraction)
            val heightMod = if (wrapHeight) {
                Modifier
                    .heightIn(max = cappedMaxHeight)
                    .wrapContentHeight(Alignment.Bottom)
            } else {
                Modifier.height(cappedMaxHeight)
            }

            val boxMod = Modifier
                .fillMaxWidth()
                .then(if (maxWidth != Dp.Unspecified) Modifier.widthIn(max = maxWidth) else Modifier)
                .statusBarsPadding()
                .then(heightMod)
                .graphicsLayer {
                    val p = resolveProgress()
                    val sheetHeightPx = size.height.takeIf { it > 0f } ?: 1200f
                    val slideOffset = (1f - p) * sheetHeightPx
                    translationY = (slideOffset + dragOffsetAnim.value).coerceAtLeast(0f)
                }
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) {}
                .glassMorphic(
                    backgroundColor = sheetSurface,
                    borderColor = Color.Unspecified,
                    shape = RoundedCornerShape(topStart = cornerRadius, topEnd = cornerRadius),
                    borderWidth = 0.dp
                )
                .nestedScroll(nestedScrollConnection)

            Box(modifier = boxMod) {
                Column(
                    modifier = modifier
                        .fillMaxWidth()
                        .then(if (wrapHeight) Modifier.wrapContentHeight() else Modifier.fillMaxHeight())
                        .windowInsetsPadding(WindowInsets.navigationBars.exclude(WindowInsets.ime))
                        .padding(horizontal = 20.dp, vertical = 6.dp)
                ) {
                    // Drag Handle Pill: strictly drag-down to dismiss
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterHorizontally)
                            .fillMaxWidth()
                            .height(28.dp)
                            .pointerInput(minDismissDragPx) {
                                detectVerticalDragGestures(
                                    onDragStart = { },
                                    onDragEnd = {
                                        if (dragOffsetAnim.value > minDismissDragPx * 0.75f) {
                                            triggerDismiss()
                                        } else {
                                            coroutineScope.launch {
                                                dragOffsetAnim.animateTo(0f, OtoMotion.SheetSettleSpring)
                                            }
                                        }
                                    },
                                    onDragCancel = {
                                        coroutineScope.launch {
                                            dragOffsetAnim.animateTo(0f, OtoMotion.SheetSettleSpring)
                                        }
                                    },
                                    onVerticalDrag = { change, dragAmount ->
                                        change.consume()
                                        coroutineScope.launch {
                                            dragOffsetAnim.snapTo((dragOffsetAnim.value + dragAmount).coerceAtLeast(0f))
                                        }
                                    }
                                )
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(width = OtoRadii.DragHandleWidth, height = OtoRadii.DragHandleHeight)
                                .background(m3OnSurface().copy(alpha = 0.24f), RoundedCornerShape(50))
                        )
                    }

                    content()
                }
            }
        }
    }
}
