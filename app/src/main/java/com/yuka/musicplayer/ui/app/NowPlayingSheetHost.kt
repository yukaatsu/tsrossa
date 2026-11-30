package com.yuka.musicplayer.ui.app

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp as lerpColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.yuka.musicplayer.audio.AudioEngine
import com.yuka.musicplayer.audio.DacVolumeState
import com.yuka.musicplayer.audio.PeqConfiguration
import com.yuka.musicplayer.audio.compressor.CompressorConfig
import com.yuka.musicplayer.model.ScannedMusicItem
import com.yuka.musicplayer.model.TrackInfo
import com.yuka.musicplayer.model.ViewState
import com.yuka.musicplayer.player.PlaybackStateHolder
import com.yuka.musicplayer.player.queue.QueueHelper
import com.yuka.musicplayer.ui.components.BottomNavigationBar
import com.yuka.musicplayer.ui.components.GlyphMusicNote
import com.yuka.musicplayer.ui.components.MiniPlayerView
import com.yuka.musicplayer.ui.diagnostics.DacTelemetryState
import com.yuka.musicplayer.ui.dialogs.AppModalActionHandler
import com.yuka.musicplayer.ui.dialogs.QueuePanel
import com.yuka.musicplayer.ui.theme.LocalAccentColor
import com.yuka.musicplayer.ui.theme.LocalNowPlayingStyle
import com.yuka.musicplayer.ui.theme.OtoBodyFont
import com.yuka.musicplayer.ui.theme.OtoDisplayFont
import com.yuka.musicplayer.ui.theme.OtoMotion
import com.yuka.musicplayer.ui.theme.OtoRadii
import com.yuka.musicplayer.ui.theme.m3OnSurface
import com.yuka.musicplayer.ui.theme.m3OnSurfaceVariant
import com.yuka.musicplayer.ui.theme.m3SurfaceBase
import com.yuka.musicplayer.ui.theme.m3SurfaceContainerHigh
import com.yuka.musicplayer.ui.theme.m3SurfaceContainerLow
import com.yuka.musicplayer.ui.views.TrackView
import com.yuka.musicplayer.ui.views.player.NowPlayingLayoutMetrics
import com.yuka.musicplayer.util.AlbumArtThumbnailCache
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.io.File
import kotlin.math.roundToInt

@Composable
fun rememberIsKeyboardOpen(): Boolean {
    val density = LocalDensity.current
    val imeBottom = WindowInsets.ime.getBottom(density)
    return imeBottom > 0
}

/**
 * Pure physics & Oto Music 5.1.8 curve delegates for the unified MiniPlayer <-> Now Playing sheet host.
 */
internal object NowPlayingSheetPhysics {
    fun computeSheetProgressDelta(dragDeltaY: Float, travelHeightPx: Float): Float {
        if (travelHeightPx <= 0f) return 0f
        return -dragDeltaY / travelHeightPx
    }

    fun shouldExpandOnRelease(
        currentProgress: Float,
        velocityY: Float,
        flingVelocityThresholdPxPerSec: Float = 480f
    ): Boolean {
        if (velocityY <= -flingVelocityThresholdPxPerSec) return true
        if (velocityY >= flingVelocityThresholdPxPerSec) return false
        return currentProgress >= 0.25f
    }

    fun shouldCollapseOnRelease(
        currentProgress: Float,
        velocityY: Float,
        flingVelocityThresholdPxPerSec: Float = 480f
    ): Boolean {
        if (velocityY >= flingVelocityThresholdPxPerSec) return true
        if (velocityY <= -flingVelocityThresholdPxPerSec) return false
        return currentProgress <= 0.78f
    }

    fun computeSheetTopCornerDp(sheetProgress: Float): Float =
        OtoSheetChoreography.computeSheetTopCornerDp(sheetProgress)

    fun computeBottomNavAlpha(sheetProgress: Float): Float =
        (1f - OtoSheetChoreography.computeBottomNavSlideFraction(sheetProgress)).coerceIn(0f, 1f)
}

private class MorphBoundsHolder {
    var sheetCoords: LayoutCoordinates? = null
    var miniRect: MorphRect? = null
    var heroRect: MorphRect? = null
    var miniMetaRect: MorphMetaRect? = null
    var heroMetaRect: MorphMetaRect? = null
}

/**
 * Single unified 4-layer Oto Music 5.1.8 sheet host controlling:
 * 1. Backdrop Dim Scrim (`cܻ`): fades 0..0.55 across p in 0..0.50
 * 2. Anchored PlayerSheet (`aۡ` / `cܼ`): translates 1:1 with finger, morphs 18dp -> 0dp top corners,
 *    crossfades MiniPlayer -> Now Playing controls, and flies shared-element album art (`OtoMorphingArtworkLayer`)
 * 3. BottomNavigationBar (`cަ`): translates smoothly downward across p in 0..0.30
 * 4. Queue Pull-Up Live Curtain
 */
@Composable
internal fun NowPlayingSheetHost(
    audioEngine: AudioEngine,
    playbackState: PlaybackStateHolder,
    dacVolume: DacVolumeState,
    telemetry: DacTelemetryState,
    peqConfig: PeqConfiguration,
    compressorConfig: CompressorConfig,
    isDacConnected: Boolean,
    connectedDacName: String,
    showQueuePanel: Boolean,
    modalActionHandler: AppModalActionHandler,
    scannedItemsMap: Map<String, ScannedMusicItem>,
    activeTab: ViewState,
    showSkipButtons: Boolean,
    hideDockedBar: Boolean = false,
    onNavClick: (ViewState) -> Unit,
    onStopAndDismiss: () -> Unit,
    onOpenSignalPath: () -> Unit,
    onLongPressDacWarmup: () -> Unit,
    onOpenVolumeModal: () -> Unit,
    onOpenPeq: () -> Unit,
    onOpenTrackDetails: (File) -> Unit,
    onOpenTrackOptions: (File) -> Unit = onOpenTrackDetails,
    onOpenQueue: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isKeyboardOpen = rememberIsKeyboardOpen()
    val currentHideDockedBar by rememberUpdatedState(hideDockedBar)
    val currentIsKeyboardOpen by rememberUpdatedState(isKeyboardOpen)
    val shouldShowDockedChrome = !hideDockedBar && !isKeyboardOpen
    val dockedChromeVisibility = remember { Animatable(if (shouldShowDockedChrome) 1f else 0f) }
    LaunchedEffect(shouldShowDockedChrome) {
        if (shouldShowDockedChrome) {
            dockedChromeVisibility.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = OtoMotion.NavBarEnterMs,
                    easing = OtoMotion.EmphasizedDecelerate
                )
            )
        } else {
            dockedChromeVisibility.animateTo(
                targetValue = 0f,
                animationSpec = tween(
                    durationMillis = OtoMotion.NavBarExitMs,
                    easing = OtoMotion.EmphasizedAccelerate
                )
            )
        }
    }
    val density = LocalDensity.current
    val coroutineScope = rememberCoroutineScope()

    val currentTrack = playbackState.currentTrack
    var retainedTrack by remember { mutableStateOf(currentTrack) }
    if (currentTrack != null) {
        retainedTrack = currentTrack
    }

    val sheetProgressAnim = remember {
        Animatable(if (playbackState.isNowPlayingVisible) 1f else 0f)
    }
    var isActivelyDragging by remember { mutableStateOf(false) }
    var queueRevealFraction by remember { mutableFloatStateOf(0f) }
    var activeSettleJob by remember { mutableStateOf<Job?>(null) }
    var lastHandledVisibleState by remember { mutableStateOf(playbackState.isNowPlayingVisible) }
    val nowPlayingStyle = LocalNowPlayingStyle.current
    val miniSurfaceColor = m3SurfaceContainerHigh().copy(alpha = 1f)
    val expandedSurfaceColor = m3SurfaceBase().copy(alpha = 1f)

    BackHandler(enabled = playbackState.isNowPlayingVisible && !showQueuePanel) {
        playbackState.isNowPlayingExpanded = false
    }

    // Pre-allocated rounded shapes eliminate per-frame RoundedCornerShape allocation
    val cachedSheetShapes = remember {
        Array(37) { bucket ->
            val radius = (bucket * 0.5f).dp
            if (bucket == 0) RectangleShape
            else RoundedCornerShape(topStart = radius, topEnd = radius)
        }
    }

    val shouldMountScrim by remember {
        derivedStateOf { sheetProgressAnim.value > 0.001f }
    }
    val shouldMountMiniPlayer by remember {
        derivedStateOf {
            (isActivelyDragging || sheetProgressAnim.value < 0.999f) &&
                (dockedChromeVisibility.value > 0.01f || isActivelyDragging || sheetProgressAnim.value > 0.001f)
        }
    }
    val shouldMountBottomNav by remember {
        derivedStateOf {
            (sheetProgressAnim.value < 0.30f || isActivelyDragging) &&
                dockedChromeVisibility.value > 0.01f
        }
    }
    val shouldMountQueueCurtain by remember {
        derivedStateOf { queueRevealFraction > 0.01f }
    }
    val isTrackSurfaceActive by remember(showQueuePanel) {
        derivedStateOf { sheetProgressAnim.value > 0.02f && !showQueuePanel }
    }

    val navBarInsetBottomPx = WindowInsets.navigationBars.getBottom(density).toFloat()
    val statusBarTopPx = WindowInsets.statusBars.getTop(density).toFloat()

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val fullWidthPx = with(density) { maxWidth.toPx().coerceAtLeast(1f) }
        val fullHeightPx = with(density) { maxHeight.toPx().coerceAtLeast(1f) }
        val navBarHeightPx = with(density) { 74.dp.toPx() }
        val miniBarHeightPx = with(density) { 64.dp.toPx() }
        val bottomAreaPx = navBarHeightPx + navBarInsetBottomPx
        val collapsedSheetTopPx = (fullHeightPx - bottomAreaPx - miniBarHeightPx).coerceAtLeast(1f)
        val travelHeightPx = collapsedSheetTopPx

        fun settleSheetTo(
            target: Float,
            velocityY: Float,
            syncExpandedFlag: Boolean
        ) {
            isActivelyDragging = false
            if (syncExpandedFlag) {
                val expanded = target >= 0.5f && playbackState.currentTrack != null
                lastHandledVisibleState = expanded
                playbackState.isNowPlayingExpanded = expanded
            }
            activeSettleJob?.cancel()
            activeSettleJob = coroutineScope.launch {
                val motionSpec = OtoSheetChoreography.selectSettleMotionSpec(
                    currentProgress = sheetProgressAnim.value,
                    targetProgress = target,
                    velocityYPxPerSec = velocityY,
                    travelHeightPx = travelHeightPx
                )
                if (motionSpec.durationMs <= 0) {
                    sheetProgressAnim.snapTo(target)
                } else {
                    val easing = if (motionSpec.useQuinticFlingCurve) {
                        OtoSheetChoreography.OtoQuinticOutEasing
                    } else {
                        OtoMotion.EmphasizedDecelerate
                    }
                    sheetProgressAnim.animateTo(
                        targetValue = target,
                        animationSpec = tween(
                            durationMillis = motionSpec.durationMs,
                            easing = easing
                        )
                    )
                }
            }
        }

        LaunchedEffect(playbackState.isNowPlayingVisible) {
            val visible = playbackState.isNowPlayingVisible
            if (visible != lastHandledVisibleState && !isActivelyDragging) {
                lastHandledVisibleState = visible
                val target = if (visible) 1f else 0f
                settleSheetTo(
                    target = target,
                    velocityY = 0f,
                    syncExpandedFlag = false
                )
            }
        }

        val boundsHolder = remember { MorphBoundsHolder() }
        LaunchedEffect(nowPlayingStyle) {
            boundsHolder.heroRect = null
            boundsHolder.heroMetaRect = null
        }

        // 1. Backdrop Dim Scrim (Oto cܻ: alpha 0..0.55 over p in 0..0.50)
        if (currentTrack != null && shouldMountScrim) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .zIndex(0f)
                    .drawBehind {
                        val a = OtoSheetChoreography.computeBackdropScrimAlpha(sheetProgressAnim.value)
                        if (a > 0.001f) {
                            drawRect(color = Color.Black, alpha = a)
                        }
                    }
                    .pointerInput(Unit) {
                        detectTapGestures {
                            if (sheetProgressAnim.value > 0.05f && !isActivelyDragging) {
                                playbackState.isNowPlayingExpanded = false
                            }
                        }
                    }
            )
        }

        // 2. Single Anchored PlayerSheet (Warm-Mounted TrackView + docked MiniPlayerView + OtoMorphingSharedElementsLayer)
        val activeSheetTrack = currentTrack ?: retainedTrack
        AnimatedVisibility(
            visible = currentTrack != null,
            enter = if (playbackState.isNowPlayingVisible) {
                fadeIn(animationSpec = tween(durationMillis = 80))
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
            modifier = Modifier
                .fillMaxSize()
                .zIndex(1f)
        ) {
            if (activeSheetTrack != null) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .onGloballyPositioned { coords ->
                            boundsHolder.sheetCoords = coords
                        }
                        .graphicsLayer {
                            val p = sheetProgressAnim.value.coerceIn(0f, 1f)
                            val vis = dockedChromeVisibility.value
                            val hideFraction = if (!isActivelyDragging && p < 0.05f) {
                                (1f - vis) * (1f - OtoSheetChoreography.remapClamped(p, 0f, 0.05f, 0f, 1f))
                            } else 0f
                            translationY = (1f - p) * travelHeightPx + hideFraction * (miniBarHeightPx + bottomAreaPx)
                            if (p < 0.001f && vis < 0.99f) {
                                alpha = vis.coerceIn(0f, 1f)
                            }
                            val topDp = OtoSheetChoreography.computeSheetTopCornerDp(p)
                            val bucket = (topDp * 2f).roundToInt().coerceIn(0, 36)
                            shape = cachedSheetShapes[bucket]
                            clip = bucket > 0
                        }
                        .drawBehind {
                            val p = sheetProgressAnim.value.coerceIn(0f, 1f)
                            val blend = OtoSheetChoreography.computeSheetSurfaceBlend(p)
                            val sheetColor = lerpColor(miniSurfaceColor, expandedSurfaceColor, blend)
                            if (p < 0.001f) {
                                drawRect(
                                    color = sheetColor,
                                    size = androidx.compose.ui.geometry.Size(size.width, miniBarHeightPx)
                                )
                            } else {
                                drawRect(color = sheetColor)
                            }
                        }
                ) {
                    // Oto Music 5.1.8 Warm Sheet: keep TrackView pre-measured whenever a track is active
                    // so heroRect / heroMetaRect are valid at Frame 0 with zero cold-mount stall.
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
                        onQueueDragFractionChanged = { frac -> queueRevealFraction = frac },
                        onSheetVerticalDragDelta = { deltaY ->
                            isActivelyDragging = true
                            val next = (sheetProgressAnim.value + NowPlayingSheetPhysics.computeSheetProgressDelta(deltaY, travelHeightPx))
                                .coerceIn(0f, 1f)
                            coroutineScope.launch { sheetProgressAnim.snapTo(next) }
                        },
                        onSheetVerticalDragEnd = { velocityY ->
                            val collapse = NowPlayingSheetPhysics.shouldCollapseOnRelease(
                                currentProgress = sheetProgressAnim.value,
                                velocityY = velocityY
                            )
                            val target = if (collapse) 0f else 1f
                            settleSheetTo(target = target, velocityY = velocityY, syncExpandedFlag = true)
                        },
                        onSheetVerticalDragCancel = {
                            val target = if (playbackState.isNowPlayingVisible) 1f else 0f
                            settleSheetTo(target = target, velocityY = 0f, syncExpandedFlag = false)
                        },
                        sheetProgressProvider = { sheetProgressAnim.value },
                        onHeroArtCoordinatesChanged = { artCoords, cornerPx ->
                            val sheet = boundsHolder.sheetCoords
                            if (sheet != null && sheet.isAttached && artCoords.isAttached) {
                                val rect = sheet.localBoundingBoxOf(artCoords, clipBounds = false)
                                if (rect.width > 1f && rect.height > 1f) {
                                    boundsHolder.heroRect = MorphRect(
                                        left = rect.left,
                                        top = rect.top,
                                        size = rect.width,
                                        cornerRadiusPx = cornerPx
                                    )
                                }
                            }
                        },
                        onHeroMetaCoordinatesChanged = { metaCoords, titleSp, artistSp, centered ->
                            val sheet = boundsHolder.sheetCoords
                            if (sheet != null && sheet.isAttached && metaCoords.isAttached) {
                                val rect = sheet.localBoundingBoxOf(metaCoords, clipBounds = false)
                                if (rect.width > 1f && rect.height > 1f) {
                                    boundsHolder.heroMetaRect = MorphMetaRect(
                                        left = rect.left,
                                        top = rect.top,
                                        width = rect.width,
                                        height = rect.height,
                                        titleFontSizeSp = titleSp,
                                        artistFontSizeSp = artistSp,
                                        centered = centered
                                    )
                                }
                            }
                        },
                        onSeekTo = { targetSec ->
                            audioEngine.seekTo(targetSec)
                            playbackState.playbackPositionHolder.forceSet(targetSec)
                        },
                        isHardwareVolumeActive = dacVolume.isHardwareVolumeActive,
                        isHardwareVolumeSupported = dacVolume.isHardwareVolumeSupported,
                        isHardwareVolumeEnabled = dacVolume.isHardwareVolumeEnabled,
                        onToggleHardwareVolume = dacVolume.onToggleHardwareVolume,
                        onCollapse = { playbackState.isNowPlayingExpanded = false },
                        isActiveSurface = isTrackSurfaceActive,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                val p = sheetProgressAnim.value.coerceIn(0f, 1f)
                                alpha = OtoSheetChoreography.computeNowPlayingChromeAlpha(p)
                            }
                    )

                    if (shouldMountMiniPlayer) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .fillMaxWidth()
                                .zIndex(1f)
                        ) {
                            MiniPlayerView(
                                track = activeSheetTrack,
                                isPlaying = playbackState.isPlaying,
                                positionProvider = { playbackState.playbackPositionHolder.positionSeconds },
                                durationSeconds = activeSheetTrack.durationSeconds,
                                showSkipButtons = showSkipButtons,
                                sheetProgressProvider = { sheetProgressAnim.value },
                                onMiniArtCoordinatesChanged = { miniCoords, cornerPx ->
                                    val sheet = boundsHolder.sheetCoords
                                    if (sheet != null && sheet.isAttached && miniCoords.isAttached) {
                                        val rect = sheet.localBoundingBoxOf(miniCoords, clipBounds = false)
                                        if (rect.width > 1f && rect.height > 1f) {
                                            boundsHolder.miniRect = MorphRect(
                                                left = rect.left,
                                                top = rect.top,
                                                size = rect.width,
                                                cornerRadiusPx = cornerPx
                                            )
                                        }
                                    }
                                },
                                onMiniMetaCoordinatesChanged = { metaCoords ->
                                    val sheet = boundsHolder.sheetCoords
                                    if (sheet != null && sheet.isAttached && metaCoords.isAttached) {
                                        val rect = sheet.localBoundingBoxOf(metaCoords, clipBounds = false)
                                        if (rect.width > 1f && rect.height > 1f) {
                                            boundsHolder.miniMetaRect = MorphMetaRect(
                                                left = rect.left,
                                                top = rect.top,
                                                width = rect.width,
                                                height = rect.height,
                                                titleFontSizeSp = 14.5f,
                                                artistFontSizeSp = 12f,
                                                centered = false
                                            )
                                        }
                                    }
                                },
                                onTogglePlay = playbackState.sharedOnTogglePlay,
                                onPlayNext = { playbackState.playNext(false) },
                                onPlayPrev = playbackState.playPrev,
                                onNavigateToNowPlaying = { playbackState.isNowPlayingExpanded = true },
                                onStopAndDismiss = onStopAndDismiss,
                                onSheetPullUpDelta = { deltaY ->
                                    isActivelyDragging = true
                                    val next = (sheetProgressAnim.value + NowPlayingSheetPhysics.computeSheetProgressDelta(deltaY, travelHeightPx))
                                        .coerceIn(0f, 1f)
                                    coroutineScope.launch { sheetProgressAnim.snapTo(next) }
                                },
                                onSheetPullUpEnd = { velocityY ->
                                    val expand = NowPlayingSheetPhysics.shouldExpandOnRelease(
                                        currentProgress = sheetProgressAnim.value,
                                        velocityY = velocityY
                                    )
                                    val target = if (expand && playbackState.currentTrack != null) 1f else 0f
                                    settleSheetTo(target = target, velocityY = velocityY, syncExpandedFlag = true)
                                },
                                onSheetPullUpCancel = {
                                    val target = if (playbackState.isNowPlayingVisible) 1f else 0f
                                    settleSheetTo(target = target, velocityY = 0f, syncExpandedFlag = false)
                                }
                            )
                        }
                    }

                    // Warm-mounted shared-element flight layer (draw-phase visibility only -> zero-gap handoff at Frame 0!)
                    OtoMorphingSharedElementsLayer(
                        track = activeSheetTrack,
                        progressProvider = { sheetProgressAnim.value },
                        boundsHolder = boundsHolder,
                        sheetWidthPx = fullWidthPx,
                        sheetHeightPx = fullHeightPx,
                        statusBarTopPx = statusBarTopPx,
                        modifier = Modifier.zIndex(2f)
                    )
                }
            }
        }

        // 3. BottomNavigationBar (hides cleanly on sheet expand AND when Settings/Search is open)
        if (shouldMountBottomNav) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .zIndex(2f)
                    .graphicsLayer {
                        val vis = dockedChromeVisibility.value
                        val p = if (currentTrack != null) sheetProgressAnim.value else 0f
                        translationY = OtoSheetChoreography.computeDockedChromeOffsetY(
                            sheetProgress = p,
                            dockedVisibility = vis,
                            navBarHeightPx = bottomAreaPx
                        )
                        val sheetFade = 1f - OtoSheetChoreography.remapClamped(p, 0.12f, 0.30f, 0f, 1f)
                        alpha = (vis * sheetFade).coerceIn(0f, 1f)
                    }
            ) {
                BottomNavigationBar(
                    currentView = activeTab,
                    onNavClick = { view ->
                        if (shouldShowDockedChrome && !currentHideDockedBar && !currentIsKeyboardOpen) {
                            onNavClick(view)
                        }
                    }
                )
            }
        }

        // 4. Queue Pull-Up Live Curtain (read queueRevealFraction only in draw/layer phases)
        if (shouldMountQueueCurtain && !showQueuePanel) {
            val dragUpcomingTracks = remember(
                playbackState.priorityQueue,
                playbackState.currentTrack,
                playbackState.sequenceAnchorTrackFile,
                playbackState.isShuffleEnabled,
                playbackState.shuffledList,
                playbackState.currentShuffleIndex,
                playbackState.repeatMode
            ) {
                val activeList = playbackState.getActiveTrackList(playbackState.currentPlaybackSource)
                QueueHelper.calculateUpcomingTracks(
                    currentTrack = playbackState.currentTrack,
                    activeList = activeList,
                    isShuffleEnabled = playbackState.isShuffleEnabled,
                    shuffledList = playbackState.shuffledList,
                    currentShuffleIndex = playbackState.currentShuffleIndex,
                    repeatMode = playbackState.repeatMode,
                    sequenceAnchorFile = playbackState.sequenceAnchorTrackFile
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .zIndex(3f)
                    .drawBehind {
                        drawRect(
                            color = Color.Black,
                            alpha = (0.55f * queueRevealFraction).coerceIn(0f, 0.55f)
                        )
                    }
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .fillMaxHeight(0.84f)
                        .statusBarsPadding()
                        .graphicsLayer {
                            translationY = (1f - queueRevealFraction) * size.height
                            alpha = queueRevealFraction.coerceIn(0f, 1f)
                        }
                        .clip(RoundedCornerShape(topStart = OtoRadii.QueueSheetTop, topEnd = OtoRadii.QueueSheetTop))
                        .background(m3SurfaceBase().copy(alpha = 1f))
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                ) {
                    QueuePanel(
                        currentTrack = playbackState.currentTrack,
                        priorityQueue = playbackState.priorityQueue,
                        upcomingTracks = dragUpcomingTracks,
                        onRemoveFromQueue = modalActionHandler::onRemoveFromQueue,
                        onClearQueue = modalActionHandler::onClearQueue,
                        onSelectTrack = modalActionHandler::onSelectQueueTrack,
                        scannedItemsMap = scannedItemsMap
                    )
                }
            }
        }
    }
}

@Composable
private fun OtoMorphingSharedElementsLayer(
    track: TrackInfo,
    progressProvider: () -> Float,
    boundsHolder: MorphBoundsHolder,
    sheetWidthPx: Float,
    sheetHeightPx: Float,
    statusBarTopPx: Float,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val accent = LocalAccentColor.current
    val nowPlayingStyle = LocalNowPlayingStyle.current
    val controlMetrics = remember(nowPlayingStyle) {
        NowPlayingLayoutMetrics.controlMetricsFor(nowPlayingStyle)
    }

    val fallbackMiniSizePx = with(density) { 42.5.dp.toPx() }
    val fallbackMiniLeftPx = with(density) { 10.dp.toPx() }
    val fallbackMiniTopPx = with(density) { 10.75.dp.toPx() }
    val fallbackMiniCornerPx = with(density) { 10.dp.toPx() }

    val cachedCornerShapes = remember {
        Array(49) { bucket ->
            if (bucket == 0) RectangleShape else RoundedCornerShape((bucket * 2).dp)
        }
    }

    val trackPath = track.file.absolutePath
    val morphBitmap = remember(trackPath, track.coverArt) {
        AlbumArtThumbnailCache.getHeroCoverImageBitmap(trackPath)
            ?: AlbumArtThumbnailCache.getImageBitmap(trackPath)
            ?: track.coverArt?.asImageBitmap()
    }

    val defaultMini = remember(fallbackMiniLeftPx, fallbackMiniTopPx, fallbackMiniSizePx, fallbackMiniCornerPx) {
        MorphRect(fallbackMiniLeftPx, fallbackMiniTopPx, fallbackMiniSizePx, fallbackMiniCornerPx)
    }
    val defaultHero = remember(sheetWidthPx, sheetHeightPx, statusBarTopPx, density.density, nowPlayingStyle) {
        OtoSheetChoreography.estimateHeroBoundsForStyle(
            sheetWidthPx = sheetWidthPx,
            sheetHeightPx = sheetHeightPx,
            statusBarTopPx = statusBarTopPx,
            density = density.density,
            style = nowPlayingStyle
        )
    }

    val defaultMiniMeta = remember(sheetWidthPx, fallbackMiniLeftPx, fallbackMiniSizePx, density.density) {
        val left = fallbackMiniLeftPx + fallbackMiniSizePx + with(density) { 10.dp.toPx() }
        val rightReserved = with(density) { 130.dp.toPx() }
        MorphMetaRect(
            left = left,
            top = with(density) { 13.dp.toPx() },
            width = (sheetWidthPx - left - rightReserved).coerceAtLeast(120f),
            height = with(density) { 38.dp.toPx() },
            titleFontSizeSp = 14.5f,
            artistFontSizeSp = 12f,
            centered = false
        )
    }

    val defaultHeroMeta = remember(sheetWidthPx, sheetHeightPx, defaultHero, controlMetrics, density.density) {
        val padPx = with(density) { 28.dp.toPx() }
        val widthPx = (sheetWidthPx - padPx * 2f).coerceAtLeast(160f)
        val estimatedTop = (defaultHero.top + defaultHero.size + with(density) { 16.dp.toPx() })
            .coerceAtMost(sheetHeightPx * 0.58f)
        MorphMetaRect(
            left = padPx,
            top = estimatedTop,
            width = widthPx,
            height = with(density) { 48.dp.toPx() },
            titleFontSizeSp = controlMetrics.titleFontSizeSp,
            artistFontSizeSp = controlMetrics.artistFontSizeSp,
            centered = controlMetrics.centeredMetadata
        )
    }

    val heroTitleSp = controlMetrics.titleFontSizeSp.coerceAtLeast(14.5f)
    val heroArtistSp = controlMetrics.artistFontSizeSp.coerceAtLeast(12f)
    val artistDisplay = remember(track.artist, track.album) {
        if (track.album.isNotEmpty() && track.album != "Unknown Album") {
            "${track.artist}  •  ${track.album}"
        } else {
            track.artist
        }
    }

    val baseHeroPx = defaultHero.size.roundToInt().coerceAtLeast(1)
    val titleColor = m3OnSurface()
    val artistColor = m3OnSurfaceVariant()

    Layout(
        modifier = modifier.fillMaxSize(),
        content = {
            Box(modifier = Modifier.layoutId("morphArt")) {
                if (morphBitmap != null) {
                    Image(
                        bitmap = morphBitmap,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(m3SurfaceContainerLow()),
                        contentAlignment = Alignment.Center
                    ) {
                        GlyphMusicNote(color = accent.copy(alpha = 0.7f), modifier = Modifier.fillMaxSize(0.36f))
                    }
                }
            }

            Text(
                text = track.title,
                color = titleColor,
                fontSize = heroTitleSp.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = OtoDisplayFont,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.layoutId("morphTitle")
            )

            Text(
                text = artistDisplay,
                color = artistColor,
                fontSize = heroArtistSp.sp,
                fontWeight = FontWeight.Medium,
                fontFamily = OtoBodyFont,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.layoutId("morphArtist")
            )
        }
    ) { measurables, constraints ->
        val effectiveHeroMeta = boundsHolder.heroMetaRect ?: defaultHeroMeta

        val safeArtPx = baseHeroPx.coerceIn(1, constraints.maxWidth.coerceAtLeast(1))
        val artPlaceable = measurables.firstOrNull { it.layoutId == "morphArt" }
            ?.measure(Constraints.fixed(width = safeArtPx, height = safeArtPx))

        val maxMetaW = effectiveHeroMeta.width.roundToInt().coerceIn(1, constraints.maxWidth.coerceAtLeast(1))
        val titlePlaceable = measurables.firstOrNull { it.layoutId == "morphTitle" }
            ?.measure(Constraints(maxWidth = maxMetaW))
        val artistPlaceable = measurables.firstOrNull { it.layoutId == "morphArtist" }
            ?.measure(Constraints(maxWidth = maxMetaW))

        layout(constraints.maxWidth, constraints.maxHeight) {
            artPlaceable?.placeWithLayer(0, 0) {
                val p = progressProvider().coerceIn(0f, 1f)
                val mini = boundsHolder.miniRect ?: defaultMini
                val hero = boundsHolder.heroRect ?: defaultHero
                val frame = OtoSheetChoreography.computeMorphArtworkFrame(p = p, mini = mini, hero = hero)
                if (!frame.visible) {
                    alpha = 0f
                } else {
                    val currentVisualSizePx = (hero.size * frame.scale).coerceAtLeast(1f)
                    val layerScale = (currentVisualSizePx / safeArtPx.toFloat()).coerceIn(0.05f, 3f)
                    alpha = 1f
                    translationX = frame.centerX - safeArtPx * 0.5f
                    translationY = frame.centerY - safeArtPx * 0.5f
                    scaleX = layerScale
                    scaleY = layerScale
                    val targetVisualCornerPx = mini.cornerRadiusPx + (hero.cornerRadiusPx - mini.cornerRadiusPx) * p
                    val cornerDp = (targetVisualCornerPx / layerScale) / density.density
                    val bucket = (cornerDp / 2f).roundToInt().coerceIn(0, 48)
                    shape = cachedCornerShapes[bucket]
                    clip = bucket > 0
                }
            }

            titlePlaceable?.placeWithLayer(0, 0) {
                val p = progressProvider().coerceIn(0f, 1f)
                val miniMeta = boundsHolder.miniMetaRect ?: defaultMiniMeta
                val heroMeta = boundsHolder.heroMetaRect ?: defaultHeroMeta
                val metaFrame = OtoSheetChoreography.computeMorphMetaFrame(p = p, mini = miniMeta, hero = heroMeta)
                if (!metaFrame.visible) {
                    alpha = 0f
                } else {
                    val titleScale = (metaFrame.titleFontSizeSp / heroTitleSp).coerceIn(0.35f, 1.5f)
                    val startX = miniMeta.left
                    val endX = if (heroMeta.centered) {
                        heroMeta.left + ((heroMeta.width - titlePlaceable.width) * 0.5f).coerceAtLeast(0f)
                    } else {
                        heroMeta.left
                    }
                    alpha = 1f
                    transformOrigin = TransformOrigin(0f, 0f)
                    scaleX = titleScale
                    scaleY = titleScale
                    translationX = startX + (endX - startX) * p
                    translationY = metaFrame.top
                }
            }

            artistPlaceable?.placeWithLayer(0, 0) {
                val p = progressProvider().coerceIn(0f, 1f)
                val miniMeta = boundsHolder.miniMetaRect ?: defaultMiniMeta
                val heroMeta = boundsHolder.heroMetaRect ?: defaultHeroMeta
                val metaFrame = OtoSheetChoreography.computeMorphMetaFrame(p = p, mini = miniMeta, hero = heroMeta)
                if (!metaFrame.visible) {
                    alpha = 0f
                } else {
                    val titleScale = (metaFrame.titleFontSizeSp / heroTitleSp).coerceIn(0.35f, 1.5f)
                    val artistScale = (metaFrame.artistFontSizeSp / heroArtistSp).coerceIn(0.35f, 1.5f)
                    val titleVisualH = (titlePlaceable?.height ?: 0) * titleScale
                    val startX = miniMeta.left
                    val endX = if (heroMeta.centered) {
                        heroMeta.left + ((heroMeta.width - artistPlaceable.width) * 0.5f).coerceAtLeast(0f)
                    } else {
                        heroMeta.left
                    }
                    alpha = 0.85f + 0.15f * p
                    transformOrigin = TransformOrigin(0f, 0f)
                    scaleX = artistScale
                    scaleY = artistScale
                    translationX = startX + (endX - startX) * p
                    translationY = metaFrame.top + titleVisualH + (1f + 2f * p) * density.density
                }
            }
        }
    }
}
