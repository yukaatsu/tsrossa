package com.yuka.musicplayer.ui.views.player

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.yuka.musicplayer.model.TrackInfo
import com.yuka.musicplayer.ui.components.glyphs.GlyphMusicNote
import com.yuka.musicplayer.ui.theme.OtoMotion
import com.yuka.musicplayer.ui.theme.m3SurfaceContainerLow
import com.yuka.musicplayer.util.AlbumArtThumbnailCache
import kotlinx.coroutines.launch
import kotlin.math.abs

@Composable
internal fun AlbumArtHero(
    track: TrackInfo,
    isPlaying: Boolean,
    dynamicColor: Color,
    cornerRadius: Dp = 24.dp,
    onSwipePrev: (() -> Unit)? = null,
    onSwipeNext: (() -> Unit)? = null,
    sheetProgressProvider: () -> Float = { 1f },
    onArtCoordinatesChanged: ((LayoutCoordinates, Float) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val playScaleAnim = remember { Animatable(if (isPlaying) 1f else 0.96f) }
    LaunchedEffect(isPlaying) {
        playScaleAnim.animateTo(
            targetValue = if (isPlaying) 1f else 0.96f,
            animationSpec = spring(dampingRatio = 0.82f, stiffness = 420f)
        )
    }
    val trackPath = track.file.absolutePath
    val sharpCoverBitmap = remember(trackPath, track.coverArt) {
        AlbumArtThumbnailCache.getHeroCoverImageBitmap(trackPath)
            ?: track.coverArt?.asImageBitmap()
            ?: AlbumArtThumbnailCache.getImageBitmap(trackPath)
    }
    var lastValidHeroBitmap by remember { mutableStateOf<ImageBitmap?>(sharpCoverBitmap) }
    val isInitialPlaceholder = track.artist == "Loading..." && sharpCoverBitmap == null

    LaunchedEffect(trackPath, sharpCoverBitmap, track.artist) {
        if (sharpCoverBitmap != null) {
            lastValidHeroBitmap = sharpCoverBitmap
        } else if (track.artist != "Loading...") {
            lastValidHeroBitmap = null
        }
    }

    val effectiveBitmap = sharpCoverBitmap ?: if (isInitialPlaceholder) lastValidHeroBitmap else null

    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val currentOnSwipePrev by rememberUpdatedState(onSwipePrev)
    val currentOnSwipeNext by rememberUpdatedState(onSwipeNext)
    val currentSheetProgressProvider by rememberUpdatedState(sheetProgressProvider)
    val currentOnArtCoordinatesChanged by rememberUpdatedState(onArtCoordinatesChanged)
    val swipeOffsetX = remember { Animatable(0f) }
    val swipeThresholdPx = with(density) { 64.dp.toPx() }
    val maxSwipePx = with(density) { 120.dp.toPx() }
    val cornerRadiusPx = with(density) { cornerRadius.toPx() }

    val gestureModifier = if (onSwipePrev != null || onSwipeNext != null) {
        Modifier.pointerInput(Unit) {
            val touchSlopPx = viewConfiguration.touchSlop.coerceAtLeast(8.dp.toPx())
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Main)
                val pointerId = down.id
                var lockedAxis = 0 // 0 = undecided, 1 = horizontal, -1 = vertical/yielded
                var totalDx = 0f
                var totalDy = 0f

                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Main)
                    val change = event.changes.firstOrNull { it.id == pointerId } ?: break
                    if (!change.pressed) break
                    if (change.isConsumed) {
                        lockedAxis = -1
                        break
                    }
                    val delta = change.positionChange()
                    totalDx += delta.x
                    totalDy += delta.y

                    if (lockedAxis == 0) {
                        if (abs(totalDx) > touchSlopPx && abs(totalDx) > abs(totalDy) * 1.15f) {
                            lockedAxis = 1
                            scope.launch { swipeOffsetX.stop() }
                        } else if (abs(totalDy) > touchSlopPx) {
                            // Yield cleanly so TrackView's swipe-down collapse owns vertical gestures
                            lockedAxis = -1
                            break
                        }
                    }

                    if (lockedAxis == 1) {
                        change.consume()
                        scope.launch {
                            val next = (totalDx * 0.78f).coerceIn(-maxSwipePx, maxSwipePx)
                            swipeOffsetX.snapTo(next)
                        }
                    }
                }

                if (lockedAxis == 1) {
                    val delta = swipeOffsetX.value
                    when {
                        delta <= -swipeThresholdPx && currentOnSwipeNext != null -> {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            currentOnSwipeNext?.invoke()
                        }
                        delta >= swipeThresholdPx && currentOnSwipePrev != null -> {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            currentOnSwipePrev?.invoke()
                        }
                    }
                    scope.launch {
                        swipeOffsetX.animateTo(
                            targetValue = 0f,
                            animationSpec = OtoMotion.TactileSpring
                        )
                    }
                }
            }
        }
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .aspectRatio(1f)
            .onGloballyPositioned { coords ->
                if (coords.isAttached) {
                    currentOnArtCoordinatesChanged?.invoke(coords, cornerRadiusPx)
                }
            }
            .then(gestureModifier)
            .graphicsLayer {
                val p = currentSheetProgressProvider().coerceIn(0f, 1f)
                val syncedAlbumScale = 1f + (playScaleAnim.value - 1f) * p
                val dragRatio = (abs(swipeOffsetX.value) / maxSwipePx.coerceAtLeast(1f)).coerceIn(0f, 1f)
                translationX = swipeOffsetX.value
                scaleX = syncedAlbumScale * (1f - dragRatio * 0.05f)
                scaleY = syncedAlbumScale * (1f - dragRatio * 0.05f)
                alpha = if (p < 0.9995f) 0f else 1f - (dragRatio * 0.18f)
            },
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(cornerRadius))
                .background(m3SurfaceContainerLow())
        ) {
            Crossfade(
                targetState = effectiveBitmap,
                animationSpec = tween(durationMillis = OtoMotion.MicroEnterMs, easing = OtoMotion.StandardEmphasized),
                label = "albumArtHeroCrossfade"
            ) { activeBitmap ->
                if (activeBitmap != null) {
                    Image(
                        bitmap = activeBitmap,
                        contentDescription = "Album Art",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        GlyphMusicNote(
                            color = dynamicColor.copy(alpha = 0.6f),
                            modifier = Modifier.size(64.dp)
                        )
                    }
                }
            }
        }
    }
}
