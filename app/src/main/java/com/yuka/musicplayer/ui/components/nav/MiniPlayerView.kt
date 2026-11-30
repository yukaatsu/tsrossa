package com.yuka.musicplayer.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yuka.musicplayer.model.TrackInfo
import com.yuka.musicplayer.ui.app.LayoutCoordsRef
import com.yuka.musicplayer.ui.app.OtoSheetChoreography
import com.yuka.musicplayer.ui.app.RawWindowDragTracker
import com.yuka.musicplayer.ui.theme.LocalAccentColor
import com.yuka.musicplayer.ui.theme.OtoBodyFont
import com.yuka.musicplayer.ui.theme.OtoMotion
import com.yuka.musicplayer.ui.theme.OtoRadii
import com.yuka.musicplayer.ui.theme.m3OnSurface
import com.yuka.musicplayer.ui.theme.m3OnSurfaceVariant
import com.yuka.musicplayer.ui.theme.m3SubtleFill
import com.yuka.musicplayer.ui.theme.resolveOnAccentColor
import com.yuka.musicplayer.util.AlbumArtThumbnailCache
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
 * Oto Music-inspired 64dp Persistent Mini-Player:
 * - 1.5dp isolated top progress indicator.
 * - Single unified awaitEachGesture handler (zero clickable-vs-drag conflict):
 *   tap -> Expand Now Playing, horizontal swipe -> Skip Track (never opens Now Playing!),
 *   vertical swipe up -> 1:1 pull-up via NowPlayingSheetHost, vertical swipe down -> Stop & Dismiss.
 */
@Composable
fun MiniPlayerView(
    track: TrackInfo,
    isPlaying: Boolean,
    playbackPosition: Double = 0.0,
    durationSeconds: Double = 0.0,
    positionProvider: () -> Double = { playbackPosition },
    showSkipButtons: Boolean = true,
    sheetProgressProvider: () -> Float = { 0f },
    onMiniArtCoordinatesChanged: ((LayoutCoordinates, Float) -> Unit)? = null,
    onMiniMetaCoordinatesChanged: ((LayoutCoordinates) -> Unit)? = null,
    onTogglePlay: () -> Unit,
    onPlayNext: () -> Unit = {},
    onPlayPrev: () -> Unit = {},
    onNavigateToNowPlaying: () -> Unit,
    onStopAndDismiss: () -> Unit = {},
    onSheetPullUpDelta: ((Float) -> Unit)? = null,
    onSheetPullUpEnd: ((velocityY: Float) -> Unit)? = null,
    onSheetPullUpCancel: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val dynamicColor by animateColorAsState(
        targetValue = LocalAccentColor.current,
        animationSpec = tween(durationMillis = OtoMotion.MicroEnterMs, easing = OtoMotion.StandardEmphasized),
        label = "miniPlayerLocalAccent"
    )
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current

    val currentSheetProgressProvider by rememberUpdatedState(sheetProgressProvider)
    val currentOnMiniArtCoordinatesChanged by rememberUpdatedState(onMiniArtCoordinatesChanged)
    val currentOnMiniMetaCoordinatesChanged by rememberUpdatedState(onMiniMetaCoordinatesChanged)
    val currentOnPlayNext by rememberUpdatedState(onPlayNext)
    val currentOnPlayPrev by rememberUpdatedState(onPlayPrev)
    val currentOnExpand by rememberUpdatedState(onNavigateToNowPlaying)
    val currentOnDismiss by rememberUpdatedState(onStopAndDismiss)
    val currentOnPullUpDelta by rememberUpdatedState(onSheetPullUpDelta)
    val currentOnPullUpEnd by rememberUpdatedState(onSheetPullUpEnd)
    val currentOnPullUpCancel by rememberUpdatedState(onSheetPullUpCancel)

    val dismissThresholdPx = with(density) { 48.dp.toPx() }
    val miniArtCornerPx = with(density) { 10.dp.toPx() }

    val dragXAnim = remember { Animatable(0f) }
    val dragYAnim = remember { Animatable(0f) }
    val gestureScope = rememberCoroutineScope()
    val hostCoordsRef = remember { LayoutCoordsRef() }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(64.dp)
            .onGloballyPositioned { hostCoordsRef.value = it }
            .graphicsLayer {
                val curY = dragYAnim.value
                translationY = curY
                val dismissAlpha = if (curY > 0f) {
                    (1f - (curY / (dismissThresholdPx * 2.5f))).coerceIn(0f, 1f)
                } else {
                    1f
                }
                alpha = dismissAlpha
            }
            .pointerInput(Unit) {
                val slopPx = viewConfiguration.touchSlop
                val horizontalThresholdPx = 64.dp.toPx()
                val maxHorizontalDragPx = 72.dp.toPx()
                val expandThresholdPx = 32.dp.toPx()
                val localDismissThresholdPx = 48.dp.toPx()

                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Main)
                    val pointerId = down.id
                    var lockedAxis = 0 // 0 = tap/undecided, 1 = horizontal, 2 = vertical
                    var verticalSubMode = 0 // 0 = none, 1 = pull up sheet, -1 = pull down dismiss
                    var totalDx = 0f
                    var totalDy = 0f
                    val coordsAtDown = hostCoordsRef.value?.takeIf { it.isAttached }
                    val startWindowY = coordsAtDown?.localToWindow(down.position)?.y ?: down.position.y
                    val rawYTracker = RawWindowDragTracker().apply { start(startWindowY) }
                    val velocityTracker = VelocityTracker()
                    velocityTracker.addPosition(down.uptimeMillis, Offset.Zero)
                    var pointerUpCleanly = false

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
                            gestureScope.launch {
                                dragXAnim.snapTo(totalDx.coerceIn(-maxHorizontalDragPx, maxHorizontalDragPx))
                                dragYAnim.snapTo(0f)
                            }
                        } else if (lockedAxis == 2) {
                            change.consume()
                            val pullUpHandler = currentOnPullUpDelta
                            if (totalDy < 0f && pullUpHandler != null) {
                                if (verticalSubMode != 1) {
                                    verticalSubMode = 1
                                    gestureScope.launch { dragYAnim.snapTo(0f) }
                                    pullUpHandler(totalDy)
                                } else {
                                    pullUpHandler(rawDy)
                                }
                            } else {
                                if (verticalSubMode == 1) {
                                    verticalSubMode = -1
                                    currentOnPullUpCancel?.invoke()
                                } else {
                                    verticalSubMode = -1
                                }
                                gestureScope.launch {
                                    dragYAnim.snapTo(totalDy.coerceAtLeast(0f))
                                }
                            }
                        }
                    }

                    val velocity = velocityTracker.calculateVelocity()
                    when {
                        lockedAxis == 0 && pointerUpCleanly -> {
                            currentOnExpand()
                        }
                        verticalSubMode == 1 -> {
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
                                MiniPlayerGestureAction.DISMISS_STOP -> currentOnDismiss()
                                MiniPlayerGestureAction.NONE -> Unit
                            }
                        }
                        else -> {
                            if (verticalSubMode == 1) currentOnPullUpCancel?.invoke()
                        }
                    }

                    gestureScope.launch {
                        launch { dragXAnim.animateTo(0f, OtoMotion.TactileSpring) }
                        launch { dragYAnim.animateTo(0f, OtoMotion.SheetSettleSpring) }
                    }
                }
            }
    ) {
        OtoMiniPlayerTopProgress(
            positionProvider = positionProvider,
            durationSeconds = durationSeconds,
            dynamicColor = dynamicColor,
            modifier = Modifier
                .align(Alignment.TopStart)
                .fillMaxWidth()
                .height(1.5.dp)
                .graphicsLayer {
                    alpha = OtoSheetChoreography.computeMiniProgressAlpha(currentSheetProgressProvider())
                }
        )

        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = 10.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val imageMod = Modifier
                .size(42.5.dp)
                .onGloballyPositioned { coords ->
                    currentOnMiniArtCoordinatesChanged?.invoke(coords, miniArtCornerPx)
                }
                .graphicsLayer {
                    translationX = dragXAnim.value * 0.45f
                    alpha = if (currentSheetProgressProvider() > 0.0005f) 0f else 1f
                }
                .clip(RoundedCornerShape(10.dp))
                .background(m3SubtleFill(0.08f))

            val coverBitmap = remember(track.file.absolutePath, track.coverArt) {
                AlbumArtThumbnailCache.getImageBitmap(track.file.absolutePath)
                    ?: track.coverArt?.asImageBitmap()
            }
            if (coverBitmap != null) {
                Image(
                    bitmap = coverBitmap,
                    contentDescription = "Cover",
                    modifier = imageMod,
                    contentScale = ContentScale.Crop
                )
            } else {
                Box(
                    modifier = imageMod,
                    contentAlignment = Alignment.Center
                ) {
                    GlyphMusicNote(color = dynamicColor, modifier = Modifier.size(19.dp))
                }
            }

            Row(
                modifier = Modifier
                    .weight(1f)
                    .graphicsLayer {
                        translationX = dragXAnim.value * 0.45f
                    },
                verticalAlignment = Alignment.CenterVertically
            ) {
                Spacer(modifier = Modifier.width(10.dp))

                AnimatedContent(
                    targetState = track.file.absolutePath,
                    transitionSpec = {
                        fadeIn(animationSpec = tween(OtoMotion.TextCrossfadeMs))
                            .togetherWith(fadeOut(animationSpec = tween(OtoMotion.MicroExitMs)))
                            .using(null)
                    },
                    label = "miniPlayerTrackMetaCrossfade",
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 4.dp)
                        .onGloballyPositioned { coords ->
                            if (coords.isAttached) {
                                currentOnMiniMetaCoordinatesChanged?.invoke(coords)
                            }
                        }
                        .graphicsLayer {
                            alpha = if (currentSheetProgressProvider() > 0.0005f) 0f else 1f
                        }
                ) { _ ->
                    Column(verticalArrangement = Arrangement.Center) {
                        Text(
                            text = track.title,
                            color = m3OnSurface(),
                            fontSize = 14.5.sp,
                            fontFamily = OtoBodyFont,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(1.dp))
                        Text(
                            text = track.artist,
                            color = m3OnSurfaceVariant().copy(alpha = 0.78f),
                            fontSize = 12.sp,
                            fontFamily = OtoBodyFont,
                            fontWeight = FontWeight.Normal,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(modifier = Modifier.width(6.dp))

                Row(
                    modifier = Modifier.graphicsLayer {
                        alpha = OtoSheetChoreography.computeMiniControlsAlpha(currentSheetProgressProvider())
                    },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (showSkipButtons) {
                        TactileBox(
                            onClick = onPlayPrev,
                            pressedScale = 0.86f,
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                        ) {
                            GlyphPrev(color = m3OnSurface().copy(alpha = 0.85f), modifier = Modifier.size(16.dp))
                        }
                        Spacer(modifier = Modifier.width(2.dp))
                    }

                    val playPauseScale = remember { Animatable(1f) }
                    val playPauseCornerRadius by animateDpAsState(
                        targetValue = if (isPlaying) 12.dp else 19.dp,
                        animationSpec = spring(
                            dampingRatio = OtoMotion.TactileSpring.dampingRatio,
                            stiffness = OtoMotion.TactileSpring.stiffness
                        ),
                        label = "miniPlayerShape"
                    )
                    val miniPlayerScope = rememberCoroutineScope()

                    TactileBox(
                        onClick = {
                            miniPlayerScope.launch {
                                playPauseScale.animateTo(0.78f, tween(75))
                                playPauseScale.animateTo(1f, OtoMotion.TactileSpring)
                            }
                            onTogglePlay()
                        },
                        pressedScale = 0.88f,
                        modifier = Modifier
                            .size(38.dp)
                            .graphicsLayer {
                                scaleX = playPauseScale.value
                                scaleY = playPauseScale.value
                            }
                            .clip(RoundedCornerShape(playPauseCornerRadius))
                            .background(dynamicColor)
                    ) {
                        val iconColor = resolveOnAccentColor(dynamicColor)
                        AnimatedContent(
                            targetState = isPlaying,
                            transitionSpec = {
                                OtoMotion.microFadeScaleTransition()
                            },
                            label = "miniPlayerPlayPauseIcon"
                        ) { playing ->
                            if (playing) {
                                GlyphPause(color = iconColor, modifier = Modifier.size(16.dp))
                            } else {
                                Box(modifier = Modifier.padding(start = 2.dp)) {
                                    GlyphPlay(color = iconColor, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }

                    if (showSkipButtons) {
                        Spacer(modifier = Modifier.width(2.dp))
                        TactileBox(
                            onClick = onPlayNext,
                            pressedScale = 0.86f,
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                        ) {
                            GlyphNext(color = m3OnSurface().copy(alpha = 0.85f), modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OtoMiniPlayerTopProgress(
    positionProvider: () -> Double,
    durationSeconds: Double,
    dynamicColor: Color,
    modifier: Modifier = Modifier
) {
    val currentPositionProvider by rememberUpdatedState(positionProvider)
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas
        val cy = h / 2f

        drawLine(
            color = dynamicColor.copy(alpha = 0.16f),
            start = Offset(0f, cy),
            end = Offset(w, cy),
            strokeWidth = h
        )

        val currentPos = currentPositionProvider()
        val progress = if (durationSeconds > 0.0) {
            (currentPos / durationSeconds).toFloat().coerceIn(0f, 1f)
        } else {
            0f
        }
        if (progress > 0f) {
            drawLine(
                color = dynamicColor,
                start = Offset(0f, cy),
                end = Offset(w * progress, cy),
                strokeWidth = h
            )
        }
    }
}
