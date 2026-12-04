package com.yuka.musicplayer.ui.app

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp as lerpColor
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.yuka.musicplayer.audio.DacVolumeState
import com.yuka.musicplayer.audio.peq.PeqConfiguration
import com.yuka.musicplayer.audio.compressor.CompressorConfig
import com.yuka.musicplayer.model.TrackInfo
import com.yuka.musicplayer.player.PlaybackStateHolder
import com.yuka.musicplayer.ui.components.nav.MiniDismissDragState
import com.yuka.musicplayer.ui.components.nav.MiniPlayerPlaySlideOverlay
import com.yuka.musicplayer.ui.components.nav.MiniPlayerView
import com.yuka.musicplayer.ui.diagnostics.DacTelemetryState
import com.yuka.musicplayer.ui.theme.OtoMotion
import com.yuka.musicplayer.ui.views.player.TrackView
import java.io.File
import kotlin.math.roundToInt

/**
 * Anchored PlayerSheet container hosting warm-mounted TrackView, docked MiniPlayerView,
 * and OtoMorphingSharedElementsLayer.
 */
@Composable
internal fun AnchoredPlayerSheetLayer(
    visible: Boolean,
    activeSheetTrack: TrackInfo?,
    playbackState: PlaybackStateHolder,
    dacVolume: DacVolumeState,
    telemetry: DacTelemetryState,
    peqConfig: PeqConfiguration,
    compressorConfig: CompressorConfig,
    isDacConnected: Boolean,
    connectedDacName: String,
    isActivelyDragging: Boolean,
    isColdStartExpand: Boolean = false,
    isTrackSurfaceActive: Boolean,
    shouldMountMiniPlayer: Boolean,
    fallbackBackdropBitmap: androidx.compose.ui.graphics.ImageBitmap? = null,
    showLyrics: Boolean? = null,
    onShowLyricsChange: ((Boolean) -> Unit)? = null,
    sheetProgressProvider: () -> Float,
    dockedChromeVisibility: Animatable<Float, AnimationVector1D>,
    boundsHolder: MorphBoundsHolder,
    miniSurfaceColor: Color,
    expandedSurfaceColor: Color,
    fullWidthPx: Float,
    fullHeightPx: Float,
    statusBarTopPx: Float,
    miniBarHeightPx: Float,
    bottomAreaPx: Float,
    navBarInsetBottomPx: Float = 0f,
    travelHeightPx: Float,
    onStopAndDismiss: () -> Unit,
    onSeekTo: (Double) -> Unit,
    onOpenSignalPath: () -> Unit,
    onLongPressDacWarmup: () -> Unit,
    onOpenVolumeModal: () -> Unit,
    onOpenPeq: () -> Unit,
    onOpenTrackDetails: (File) -> Unit,
    onOpenTrackOptions: (File) -> Unit,
    onOpenQueue: () -> Unit,
    onQueueDragFractionChanged: (Float) -> Unit,
    onQueueDragEnd: ((Float, Float, Boolean) -> Unit)? = null,
    onSheetDragDelta: (Float, Boolean) -> Unit,
    onSheetDragEnd: (Float, Boolean) -> Unit,
    onSheetDragCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    // Pre-allocated rounded shapes (2dp coarse buckets) eliminate offscreen stencil thrash & clip toggles during drag
    val cachedSheetShapes = remember {
        Array(10) { bucket ->
            val radius = (bucket * 2).dp
            RoundedCornerShape(topStart = radius, topEnd = radius)
        }
    }
    val currentSheetProgressProvider by rememberUpdatedState(sheetProgressProvider)
    val isSheetInExpandedTouchZone by remember(playbackState.isNowPlayingVisible, isActivelyDragging) {
        derivedStateOf {
            playbackState.isNowPlayingVisible || (!isActivelyDragging && currentSheetProgressProvider() > 0.5f)
        }
    }
    val isLyricsActive = showLyrics == true

    val density = LocalDensity.current
    val miniDismissFadeSpanPx = with(density) { (48.dp * 2.5f).toPx() }
    val miniDismissDragState = remember { MiniDismissDragState() }
    LaunchedEffect(activeSheetTrack?.file?.absolutePath) {
        miniDismissDragState.isDraggingDown = false
        miniDismissDragState.liveDragY = 0f
        miniDismissDragState.dragYAnim.snapTo(0f)
    }

    AnimatedVisibility(
        visible = visible,
        enter = if (playbackState.isNowPlayingVisible) {
            EnterTransition.None
        } else {
            slideInVertically(
                initialOffsetY = { it },
                animationSpec = tween(durationMillis = OtoMotion.OverlayEnterMs, easing = OtoMotion.EmphasizedDecelerate)
            ) + fadeIn(animationSpec = tween(durationMillis = OtoMotion.MicroEnterMs))
        },
        exit = slideOutVertically(
            targetOffsetY = { it },
            animationSpec = tween(durationMillis = OtoMotion.OverlayExitMs, easing = OtoMotion.EmphasizedAccelerate)
        ) + fadeOut(animationSpec = tween(durationMillis = OtoMotion.MicroExitMs)),
        modifier = modifier
            .fillMaxSize()
            .zIndex(1f)
    ) {
        if (activeSheetTrack != null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val p = currentSheetProgressProvider().coerceIn(0f, 1f)
                        val vis = dockedChromeVisibility.value
                        val hideFraction = if (!isActivelyDragging && p < 0.05f && !playbackState.isNowPlayingVisible && !isColdStartExpand) {
                            (1f - vis) * (1f - OtoSheetChoreography.remapClamped(p, 0f, 0.05f, 0f, 1f))
                        } else 0f
                        val dismissY = if (p < 0.001f) miniDismissDragState.currentOffsetY().coerceAtLeast(0f) else 0f
                        val effectiveTravel = if (isColdStartExpand) fullHeightPx else travelHeightPx
                        translationY = (1f - p) * effectiveTravel + hideFraction * (miniBarHeightPx + bottomAreaPx) + dismissY
                        if (p < 0.001f && !isColdStartExpand) {
                            val visAlpha = if (vis < 0.99f) vis.coerceIn(0f, 1f) else 1f
                            val dismissAlpha = if (dismissY > 0f) {
                                (1f - (dismissY / miniDismissFadeSpanPx)).coerceIn(0f, 1f)
                            } else 1f
                            alpha = visAlpha * dismissAlpha
                        }
                        val topDp = OtoSheetChoreography.computeSheetTopCornerDp(p)
                        val bucket = (topDp / 2f).roundToInt().coerceIn(0, 9)
                        shape = cachedSheetShapes[bucket]
                        clip = true
                    }
                    .onGloballyPositioned { coords ->
                        boundsHolder.updateSheetCoords(coords)
                    }
                    .drawBehind {
                        val p = currentSheetProgressProvider().coerceIn(0f, 1f)
                        val dismissY = miniDismissDragState.currentOffsetY()
                        val blend = OtoSheetChoreography.computeSheetSurfaceBlend(p)
                        val sheetColor = lerpColor(miniSurfaceColor, expandedSurfaceColor, blend)
                        if (p < 0.001f && dismissY > 0.5f) {
                            val crPx = OtoSheetChoreography.COLLAPSED_SHEET_CORNER_DP.dp.toPx()
                            drawRoundRect(
                                color = sheetColor,
                                size = Size(size.width, miniBarHeightPx + navBarInsetBottomPx),
                                cornerRadius = CornerRadius(crPx, crPx)
                            )
                        } else {
                            drawRect(color = sheetColor)
                        }
                    }
            ) {
                TrackView(
                    track = activeSheetTrack,
                    positionProvider = { playbackState.playbackPositionHolder.positionSeconds },
                    isPlaying = playbackState.isPlaying,
                    currentVolume = dacVolume.currentVolume,
                    isShuffleEnabled = playbackState.isShuffleEnabled,
                    repeatMode = playbackState.repeatMode,
                    priorityQueueSize = playbackState.priorityQueue.size,
                    outputSampleRate = telemetry.outputSampleRate,
                    isDacConnected = isDacConnected,
                    connectedDacName = connectedDacName,
                    isPeqActive = peqConfig.enabled,
                    isCompressorActive = compressorConfig.enabled,
                    isBitPerfectDirectPass = telemetry.isBitPerfectDirectPass,
                    isSampleRateUnverified = telemetry.isSampleRateUnverified,
                    isDeviceWedged = telemetry.isDeviceWedged,
                    isHardwareVolumeLockedBySystem = telemetry.isHardwareVolumeLockedBySystem,
                    onOpenSignalPath = onOpenSignalPath,
                    onLongPressDacWarmup = onLongPressDacWarmup,
                    onOpenVolumeModal = onOpenVolumeModal,
                    onOpenPeq = onOpenPeq,
                    onOpenTrackDetails = onOpenTrackDetails,
                    onOpenTrackOptions = onOpenTrackOptions,
                    onTogglePlay = playbackState.sharedOnTogglePlay,
                    onVolumeChange = dacVolume.onVolumeChange,
                    onPlayNext = { playbackState.playNext(false) },
                    onPlayPrev = playbackState.playPrev,
                    onToggleShuffle = playbackState.toggleShuffle,
                    onCycleRepeat = playbackState.cycleRepeat,
                    onOpenQueue = onOpenQueue,
                    onQueueDragFractionChanged = onQueueDragFractionChanged,
                    onQueueDragEnd = onQueueDragEnd,
                    onSheetVerticalDragDelta = { deltaY -> onSheetDragDelta(deltaY, false) },
                    onSheetVerticalDragEnd = { velocityY -> onSheetDragEnd(velocityY, false) },
                    onSheetVerticalDragCancel = onSheetDragCancel,
                    sheetProgressProvider = currentSheetProgressProvider,
                    onHeroArtCoordinatesChanged = { artCoords, cornerPx ->
                        boundsHolder.updateHeroArt(artCoords, cornerPx)
                    },
                    onHeroMetaCoordinatesChanged = { metaCoords, titleSp, artistSp, centered ->
                        boundsHolder.updateHeroMeta(metaCoords, titleSp, artistSp, centered)
                    },
                    onSeekTo = onSeekTo,
                    isHardwareVolumeActive = dacVolume.isHardwareVolumeActive,
                    isHardwareVolumeSupported = dacVolume.isHardwareVolumeSupported,
                    isHardwareVolumeEnabled = dacVolume.isHardwareVolumeEnabled,
                    onToggleHardwareVolume = dacVolume.onToggleHardwareVolume,
                    onCollapse = { playbackState.isNowPlayingExpanded = false },
                    isActiveSurface = isTrackSurfaceActive,
                    isColdStartExpand = isColdStartExpand,
                    fallbackBackdropBitmap = fallbackBackdropBitmap,
                    showLyrics = showLyrics,
                    onShowLyricsChange = onShowLyricsChange,
                    modifier = Modifier
                        .fillMaxSize()
                        .zIndex(if (isSheetInExpandedTouchZone) 1.5f else 0.5f)
                        .graphicsLayer {
                            val p = currentSheetProgressProvider().coerceIn(0f, 1f)
                            alpha = if (isColdStartExpand || p > 0.001f) 1f else 0f
                        }
                )

                if (shouldMountMiniPlayer) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .fillMaxWidth()
                            .zIndex(if (isSheetInExpandedTouchZone || currentSheetProgressProvider() > 0.08f) 0f else 1.5f)
                            .graphicsLayer {
                                val p = currentSheetProgressProvider().coerceIn(0f, 1f)
                                alpha = if (isColdStartExpand || p >= 0.08f) {
                                    0f
                                } else {
                                    OtoSheetChoreography.computeMiniContentAlpha(p)
                                }
                            }
                    ) {
                        MiniPlayerView(
                            track = activeSheetTrack,
                            isPlaying = playbackState.isPlaying,
                            positionProvider = { playbackState.playbackPositionHolder.positionSeconds },
                            durationSeconds = activeSheetTrack.durationSeconds,
                            sheetProgressProvider = currentSheetProgressProvider,
                            isLyricsActive = isLyricsActive,
                            dismissDragState = miniDismissDragState,
                            onMiniArtCoordinatesChanged = { miniCoords, cornerPx ->
                                boundsHolder.updateMiniArt(miniCoords, cornerPx)
                            },
                            onMiniMetaCoordinatesChanged = { metaCoords ->
                                boundsHolder.updateMiniMeta(metaCoords)
                            },
                            onTogglePlay = playbackState.sharedOnTogglePlay,
                            onPlayNext = { playbackState.playNext(false) },
                            onPlayPrev = playbackState.playPrev,
                            onNavigateToNowPlaying = { playbackState.isNowPlayingExpanded = true },
                            onStopAndDismiss = onStopAndDismiss,
                            onSheetPullUpDelta = { deltaY -> onSheetDragDelta(deltaY, true) },
                            onSheetPullUpEnd = { velocityY -> onSheetDragEnd(velocityY, true) },
                            onSheetPullUpCancel = onSheetDragCancel
                        )
                    }
                }

                OtoMorphingSharedElementsLayer(
                    track = activeSheetTrack,
                    progressProvider = currentSheetProgressProvider,
                    boundsHolder = boundsHolder,
                    sheetWidthPx = fullWidthPx,
                    sheetHeightPx = fullHeightPx,
                    statusBarTopPx = statusBarTopPx,
                    isLyricsVisible = isLyricsActive,
                    modifier = Modifier
                        .zIndex(2f)
                        .graphicsLayer {
                            alpha = if (isColdStartExpand) 0f else 1f
                        }
                )

                MiniPlayerPlaySlideOverlay(
                    isPlaying = playbackState.isPlaying,
                    sheetProgressProvider = currentSheetProgressProvider,
                    travelHeightPx = travelHeightPx,
                    isColdStartExpand = isColdStartExpand,
                    dockedChromeVisibilityProvider = { dockedChromeVisibility.value },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .zIndex(2f)
                )
            }
        }
    }
}
