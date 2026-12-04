package com.yuka.musicplayer.ui.app

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.statusBars
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.yuka.musicplayer.audio.DacVolumeState
import com.yuka.musicplayer.audio.peq.PeqConfiguration
import com.yuka.musicplayer.audio.compressor.CompressorConfig
import com.yuka.musicplayer.model.ScannedMusicItem
import com.yuka.musicplayer.model.ViewState
import com.yuka.musicplayer.player.PlaybackStateHolder
import com.yuka.musicplayer.ui.components.nav.BottomNavigationBar
import com.yuka.musicplayer.ui.diagnostics.DacTelemetryState
import com.yuka.musicplayer.ui.dialogs.AppModalActionHandler
import com.yuka.musicplayer.ui.navigation.DEFAULT_NAV_BAR_TABS
import com.yuka.musicplayer.ui.theme.OtoMotion
import com.yuka.musicplayer.ui.theme.m3SurfaceBase
import com.yuka.musicplayer.ui.theme.m3SurfaceContainerHigh
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.io.File

private enum class SheetDragOrigin {
    NONE,
    FROM_MINI,
    FROM_TRACK
}

/**
 * Single unified 4-layer Oto Music 5.1.8 sheet host controlling:
 * 1. Backdrop Dim Scrim
 * 2. Anchored PlayerSheet (TrackView + MiniPlayerView + OtoMorphingSharedElementsLayer)
 * 3. BottomNavigationBar
 * 4. Queue Pull-Up Live Curtain
 */
@Composable
internal fun NowPlayingSheetHost(
    playbackState: PlaybackStateHolder,
    dacVolume: DacVolumeState,
    telemetry: DacTelemetryState,
    peqConfig: PeqConfiguration,
    compressorConfig: CompressorConfig,
    isDacConnected: Boolean,
    connectedDacName: String,
    showQueuePanel: Boolean,
    upcomingTracks: List<File>,
    modalActionHandler: AppModalActionHandler,
    scannedItemsMap: Map<String, ScannedMusicItem>,
    activeTab: ViewState,
    activeNavTabs: List<ViewState> = DEFAULT_NAV_BAR_TABS,
    hideDockedBar: Boolean = false,
    hideBottomNav: Boolean = hideDockedBar,
    hideMiniPlayer: Boolean = hideDockedBar,
    fallbackBackdropBitmap: androidx.compose.ui.graphics.ImageBitmap? = null,
    showLyrics: Boolean? = null,
    onShowLyricsChange: ((Boolean) -> Unit)? = null,
    progressBridge: NowPlayingProgressBridge? = null,
    onQueueDragFractionChanged: (Float) -> Unit = {},
    onQueueDragEnd: ((Float, Float, Boolean) -> Unit)? = null,
    onNavClick: (ViewState) -> Unit,
    onStopAndDismiss: () -> Unit,
    onSeekTo: (Double) -> Unit,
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
    val currentHideBottomNav by rememberUpdatedState(hideBottomNav)
    val currentIsKeyboardOpen by rememberUpdatedState(isKeyboardOpen)
    val shouldShowMiniChrome = !hideMiniPlayer && !isKeyboardOpen
    val shouldShowBottomNav = !hideBottomNav && !isKeyboardOpen
    val dockedChromeVisibility = remember { Animatable(if (shouldShowMiniChrome) 1f else 0f) }
    val bottomNavVisibility = remember { Animatable(if (shouldShowBottomNav) 1f else 0f) }
    LaunchedEffect(shouldShowMiniChrome) {
        if (shouldShowMiniChrome) {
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
    LaunchedEffect(shouldShowBottomNav) {
        if (shouldShowBottomNav) {
            bottomNavVisibility.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = OtoMotion.NavBarEnterMs,
                    easing = OtoMotion.EmphasizedDecelerate
                )
            )
        } else {
            bottomNavVisibility.animateTo(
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
    var prevTrackPresent by remember { mutableStateOf(currentTrack != null) }
    var isColdStartExpand by remember { mutableStateOf(false) }
    if (currentTrack == null) {
        prevTrackPresent = false
        isColdStartExpand = false
    } else if (!prevTrackPresent) {
        prevTrackPresent = true
        if (playbackState.isNowPlayingVisible) {
            isColdStartExpand = true
        }
    }

    val sheetProgressAnim = remember {
        Animatable(if (playbackState.isNowPlayingVisible) 1f else 0f)
    }
    var activeDragOrigin by remember { mutableStateOf(SheetDragOrigin.NONE) }
    val isActivelyDragging = activeDragOrigin != SheetDragOrigin.NONE
    val liveDragProgress = remember { mutableFloatStateOf(if (playbackState.isNowPlayingVisible) 1f else 0f) }
    val effectiveSheetProgressProvider: () -> Float = remember {
        { if (activeDragOrigin != SheetDragOrigin.NONE) liveDragProgress.floatValue else sheetProgressAnim.value }
    }
    LaunchedEffect(progressBridge, effectiveSheetProgressProvider) {
        progressBridge?.progressProvider = effectiveSheetProgressProvider
    }
    LaunchedEffect(currentTrack == null) {
        if (currentTrack == null) {
            activeDragOrigin = SheetDragOrigin.NONE
        }
    }
    var activeSettleJob by remember { mutableStateOf<Job?>(null) }
    var settleGeneration by remember { mutableIntStateOf(0) }
    val lastHandledVisibleRef = remember { object { var value = playbackState.isNowPlayingVisible } }
    val dragProgressTracker = remember { object { var latest = 0f } }
    val miniSurfaceColor = m3SurfaceContainerHigh().copy(alpha = 1f)
    val expandedSurfaceColor = m3SurfaceBase().copy(alpha = 1f)

    BackHandler(enabled = playbackState.isNowPlayingVisible && !showQueuePanel) {
        playbackState.isNowPlayingExpanded = false
    }

    val shouldMountScrim by remember { derivedStateOf { effectiveSheetProgressProvider() > 0.001f } }
    val shouldMountMiniPlayer by remember {
        derivedStateOf {
            (dockedChromeVisibility.value > 0.01f || activeDragOrigin == SheetDragOrigin.FROM_MINI) &&
                (effectiveSheetProgressProvider() < 0.18f || activeDragOrigin == SheetDragOrigin.FROM_MINI)
        }
    }
    val shouldMountBottomNav by remember {
        derivedStateOf {
            (effectiveSheetProgressProvider() < 0.30f || isActivelyDragging) &&
                bottomNavVisibility.value > 0.01f
        }
    }
    val isTrackSurfaceActive by remember(showQueuePanel, playbackState.isNowPlayingVisible, isActivelyDragging) {
        derivedStateOf {
            !showQueuePanel && (playbackState.isNowPlayingVisible || (!isActivelyDragging && sheetProgressAnim.value > 0.5f))
        }
    }

    val navBarInsetBottomPx = WindowInsets.navigationBars.getBottom(density).toFloat()
    val statusBarTopPx = WindowInsets.statusBars.getTop(density).toFloat()

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val fullWidthPx = with(density) { maxWidth.toPx().coerceAtLeast(1f) }
        val fullHeightPx = with(density) { maxHeight.toPx().coerceAtLeast(1f) }
        val navBarHeightPx = with(density) { 74.dp.toPx() }
        val miniBarHeightPx = with(density) { 64.dp.toPx() }
        val bottomAreaPx = navBarInsetBottomPx + (navBarHeightPx * bottomNavVisibility.value)
        val navChromeHeightPx = navBarInsetBottomPx + navBarHeightPx
        val collapsedSheetTopPx = (fullHeightPx - bottomAreaPx - miniBarHeightPx).coerceAtLeast(1f)
        val travelHeightPx = collapsedSheetTopPx

        fun settleSheetTo(
            target: Float,
            velocityY: Float,
            syncExpandedFlag: Boolean,
            startProgress: Float? = null
        ) {
            if (startProgress != null) {
                liveDragProgress.floatValue = startProgress
            }
            if (target < 0.5f) {
                isColdStartExpand = false
            }
            if (syncExpandedFlag) {
                val expanded = target >= 0.5f && playbackState.currentTrack != null
                lastHandledVisibleRef.value = expanded
                playbackState.isNowPlayingExpanded = expanded
            }
            val settleToken = ++settleGeneration
            activeSettleJob?.cancel()
            activeSettleJob = coroutineScope.launch(start = CoroutineStart.UNDISPATCHED) {
                try {
                    val current = startProgress ?: sheetProgressAnim.value
                    if (startProgress != null && startProgress != sheetProgressAnim.value) {
                        sheetProgressAnim.snapTo(startProgress)
                    }
                    activeDragOrigin = SheetDragOrigin.NONE
                    val motionSpec = OtoSheetChoreography.selectSettleMotionSpec(
                        currentProgress = current,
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
                            OtoSheetChoreography.TapSheetEasing
                        }
                        sheetProgressAnim.animateTo(
                            targetValue = target,
                            animationSpec = tween(durationMillis = motionSpec.durationMs, easing = easing)
                        )
                    }
                    isColdStartExpand = false
                } finally {
                    if (settleGeneration == settleToken && activeDragOrigin == SheetDragOrigin.NONE) {
                        isColdStartExpand = false
                    }
                }
            }
        }

        LaunchedEffect(playbackState.isNowPlayingVisible) {
            val visible = playbackState.isNowPlayingVisible
            if (visible != lastHandledVisibleRef.value && !isActivelyDragging) {
                lastHandledVisibleRef.value = visible
                settleSheetTo(
                    target = if (visible) 1f else 0f,
                    velocityY = 0f,
                    syncExpandedFlag = false,
                    startProgress = effectiveSheetProgressProvider()
                )
            }
        }

        val boundsHolder = remember { MorphBoundsHolder() }

        // 1. Backdrop Dim Scrim
        if (currentTrack != null && shouldMountScrim) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .zIndex(0f)
                    .drawBehind {
                        val a = OtoSheetChoreography.computeBackdropScrimAlpha(effectiveSheetProgressProvider())
                        if (a > 0.001f) {
                            drawRect(color = Color.Black, alpha = a)
                        }
                    }
                    .pointerInput(Unit) {
                        detectTapGestures {
                            if (effectiveSheetProgressProvider() > 0.05f && !isActivelyDragging) {
                                playbackState.isNowPlayingExpanded = false
                            }
                        }
                    }
            )
        }

        // 2. Anchored PlayerSheet
        AnchoredPlayerSheetLayer(
            visible = currentTrack != null,
            activeSheetTrack = currentTrack ?: retainedTrack,
            playbackState = playbackState,
            dacVolume = dacVolume,
            telemetry = telemetry,
            peqConfig = peqConfig,
            compressorConfig = compressorConfig,
            isDacConnected = isDacConnected,
            connectedDacName = connectedDacName,
            isActivelyDragging = isActivelyDragging,
            isColdStartExpand = isColdStartExpand,
            isTrackSurfaceActive = isTrackSurfaceActive,
            shouldMountMiniPlayer = shouldMountMiniPlayer,
            fallbackBackdropBitmap = fallbackBackdropBitmap,
            showLyrics = showLyrics,
            onShowLyricsChange = onShowLyricsChange,
            sheetProgressProvider = effectiveSheetProgressProvider,
            dockedChromeVisibility = dockedChromeVisibility,
            boundsHolder = boundsHolder,
            miniSurfaceColor = miniSurfaceColor,
            expandedSurfaceColor = expandedSurfaceColor,
            fullWidthPx = fullWidthPx,
            fullHeightPx = fullHeightPx,
            statusBarTopPx = statusBarTopPx,
            miniBarHeightPx = miniBarHeightPx,
            bottomAreaPx = bottomAreaPx,
            navBarInsetBottomPx = navBarInsetBottomPx,
            travelHeightPx = travelHeightPx,
            onStopAndDismiss = onStopAndDismiss,
            onSeekTo = onSeekTo,
            onOpenSignalPath = onOpenSignalPath,
            onLongPressDacWarmup = onLongPressDacWarmup,
            onOpenVolumeModal = onOpenVolumeModal,
            onOpenPeq = onOpenPeq,
            onOpenTrackDetails = onOpenTrackDetails,
            onOpenTrackOptions = onOpenTrackOptions,
            onOpenQueue = onOpenQueue,
            onQueueDragFractionChanged = onQueueDragFractionChanged,
            onQueueDragEnd = onQueueDragEnd,
            onSheetDragDelta = { deltaY, fromMini ->
                isColdStartExpand = false
                if (!isActivelyDragging) {
                    activeSettleJob?.cancel()
                    activeSettleJob = null
                    val current = sheetProgressAnim.value
                    dragProgressTracker.latest = current
                    liveDragProgress.floatValue = current
                    activeDragOrigin = if (fromMini) SheetDragOrigin.FROM_MINI else SheetDragOrigin.FROM_TRACK
                }
                val next = (dragProgressTracker.latest + NowPlayingSheetPhysics.computeSheetProgressDelta(deltaY, travelHeightPx))
                    .coerceIn(0f, 1f)
                dragProgressTracker.latest = next
                liveDragProgress.floatValue = next
            },
            onSheetDragEnd = { velocityY, expandingFromMini ->
                val finalProgress = if (isActivelyDragging) dragProgressTracker.latest else sheetProgressAnim.value
                val target = if (expandingFromMini) {
                    val expand = NowPlayingSheetPhysics.shouldExpandOnRelease(finalProgress, velocityY)
                    if (expand && playbackState.currentTrack != null) 1f else 0f
                } else {
                    val collapse = NowPlayingSheetPhysics.shouldCollapseOnRelease(finalProgress, velocityY)
                    if (collapse) 0f else 1f
                }
                settleSheetTo(
                    target = target,
                    velocityY = velocityY,
                    syncExpandedFlag = true,
                    startProgress = finalProgress
                )
            },
            onSheetDragCancel = {
                val visible = playbackState.isNowPlayingVisible
                lastHandledVisibleRef.value = visible
                val finalProgress = if (isActivelyDragging) dragProgressTracker.latest else sheetProgressAnim.value
                val target = if (visible) 1f else 0f
                settleSheetTo(
                    target = target,
                    velocityY = 0f,
                    syncExpandedFlag = false,
                    startProgress = finalProgress
                )
            }
        )

        // 3. BottomNavigationBar
        if (shouldMountBottomNav) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .zIndex(2f)
                    .graphicsLayer {
                        val vis = bottomNavVisibility.value
                        val p = if (currentTrack != null) effectiveSheetProgressProvider() else 0f
                        translationY = OtoSheetChoreography.computeDockedChromeOffsetY(
                            sheetProgress = p,
                            dockedVisibility = vis,
                            navBarHeightPx = navChromeHeightPx
                        )
                        val sheetFade = 1f - OtoSheetChoreography.remapClamped(p, 0.12f, 0.30f, 0f, 1f)
                        alpha = (vis * sheetFade).coerceIn(0f, 1f)
                    }
            ) {
                BottomNavigationBar(
                    currentView = activeTab,
                    activeTabs = activeNavTabs,
                    onNavClick = { view ->
                        if (shouldShowBottomNav && !currentHideBottomNav && !currentIsKeyboardOpen) {
                            onNavClick(view)
                        }
                    }
                )
            }
        }
    }
}
