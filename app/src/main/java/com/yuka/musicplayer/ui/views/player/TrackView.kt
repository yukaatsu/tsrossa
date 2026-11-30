package com.yuka.musicplayer.ui.views

import android.content.res.Configuration
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp as lerpColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yuka.musicplayer.model.RepeatMode
import com.yuka.musicplayer.model.TrackInfo
import com.yuka.musicplayer.ui.app.LayoutCoordsRef
import com.yuka.musicplayer.ui.app.OtoSheetChoreography
import com.yuka.musicplayer.ui.app.RawWindowDragTracker
import com.yuka.musicplayer.ui.components.*
import com.yuka.musicplayer.ui.theme.LocalAccentColor
import com.yuka.musicplayer.ui.theme.LocalIsDarkTheme
import com.yuka.musicplayer.ui.theme.LocalNowPlayingStyle
import com.yuka.musicplayer.ui.theme.ModernSansFont
import com.yuka.musicplayer.ui.theme.NowPlayingStyle
import com.yuka.musicplayer.ui.theme.OtoBodyFont
import com.yuka.musicplayer.ui.theme.OtoMotion
import com.yuka.musicplayer.ui.theme.OtoRadii
import com.yuka.musicplayer.ui.views.player.NowPlayingLayoutMetrics
import com.yuka.musicplayer.ui.theme.m3OnSurface
import com.yuka.musicplayer.ui.theme.m3OnSurfaceVariant
import com.yuka.musicplayer.ui.theme.m3SubtleFill
import com.yuka.musicplayer.ui.theme.m3SurfaceBase
import com.yuka.musicplayer.ui.theme.m3SurfaceContainerHigh
import com.yuka.musicplayer.util.LyricsHelper
import com.yuka.musicplayer.util.ParsedLyrics
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs

/**
 * Radical Material 3 (Material You) Now Playing Screen.
 */
@Composable
fun TrackView(
    track: TrackInfo?,
    playbackPosition: Double = 0.0,
    positionProvider: () -> Double = { playbackPosition },
    isPlaying: Boolean,
    currentVolume: Float,
    isShuffleEnabled: Boolean,
    repeatMode: RepeatMode,
    priorityQueueSize: Int,
    onTogglePlay: () -> Unit,
    onVolumeChange: (Float) -> Unit,
    onPlayNext: () -> Unit,
    onPlayPrev: () -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onOpenQueue: () -> Unit,
    onQueueDragFractionChanged: (Float) -> Unit = {},
    onSheetVerticalDragDelta: ((Float) -> Unit)? = null,
    onSheetVerticalDragEnd: ((velocityY: Float) -> Unit)? = null,
    onSheetVerticalDragCancel: (() -> Unit)? = null,
    sheetProgressProvider: () -> Float = { 1f },
    onHeroArtCoordinatesChanged: ((LayoutCoordinates, Float) -> Unit)? = null,
    onHeroMetaCoordinatesChanged: ((LayoutCoordinates, Float, Float, Boolean) -> Unit)? = null,
    onSeekTo: (Double) -> Unit = {},
    isHardwareVolumeActive: Boolean = false,
    isHardwareVolumeSupported: Boolean = false,
    isHardwareVolumeEnabled: Boolean = false,
    onToggleHardwareVolume: ((Boolean) -> Unit)? = null,
    onCollapse: (() -> Unit)? = null,
    outputSampleRate: Int = 0,
    isDacConnected: Boolean = false,
    connectedDacName: String = "",
    isPeqActive: Boolean = false,
    isCompressorActive: Boolean = false,
    isBitPerfectDirectPass: Boolean = false,
    isSampleRateUnverified: Boolean = false,
    isDeviceWedged: Boolean = false,
    isHardwareVolumeLockedBySystem: Boolean = false,
    onOpenSignalPath: () -> Unit = {},
    onLongPressDacWarmup: () -> Unit = {},
    onOpenVolumeModal: (() -> Unit)? = null,
    onOpenPeq: (() -> Unit)? = null,
    onOpenTrackDetails: ((java.io.File) -> Unit)? = null,
    onOpenTrackOptions: ((java.io.File) -> Unit)? = null,
    isActiveSurface: Boolean = true,
    modifier: Modifier = Modifier
) {
    val dynamicColor by animateColorAsState(
        targetValue = LocalAccentColor.current,
        animationSpec = tween(durationMillis = OtoMotion.MicroEnterMs, easing = OtoMotion.StandardEmphasized),
        label = "trackViewLocalAccent"
    )
    val nowPlayingStyle = LocalNowPlayingStyle.current
    val isDarkTheme = LocalIsDarkTheme.current
    val scrollState = rememberScrollState()
    val configuration = LocalConfiguration.current
    val density = LocalDensity.current
    val screenHeightPx = with(density) { configuration.screenHeightDp.dp.toPx() }

    val currentOnCollapse by rememberUpdatedState(onCollapse)
    val currentOnOpenQueue by rememberUpdatedState(onOpenQueue)
    val currentOnQueueDragFractionChanged by rememberUpdatedState(onQueueDragFractionChanged)
    val currentOnSheetVerticalDragDelta by rememberUpdatedState(onSheetVerticalDragDelta)
    val currentOnSheetVerticalDragEnd by rememberUpdatedState(onSheetVerticalDragEnd)
    val currentOnSheetVerticalDragCancel by rememberUpdatedState(onSheetVerticalDragCancel)
    val currentSheetProgressProvider by rememberUpdatedState(sheetProgressProvider)
    val currentOnHeroArtCoordinatesChanged by rememberUpdatedState(onHeroArtCoordinatesChanged)
    val currentOnHeroMetaCoordinatesChanged by rememberUpdatedState(onHeroMetaCoordinatesChanged)
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

    val opaqueBackdropColor = m3SurfaceBase().copy(alpha = 1f)

    var lastValidCoverBitmap by remember { mutableStateOf<androidx.compose.ui.graphics.ImageBitmap?>(null) }
    val activeTrackPath = track?.file?.absolutePath ?: ""
    var asyncTrackBackdrop by remember(activeTrackPath) { mutableStateOf<androidx.compose.ui.graphics.ImageBitmap?>(null) }
    val trackCoverBitmap = remember(activeTrackPath, track?.blurredCoverArt, asyncTrackBackdrop) {
        com.yuka.musicplayer.util.AlbumArtThumbnailCache.getBlurredBackdropImageBitmap(activeTrackPath)
            ?: track?.blurredCoverArt?.asImageBitmap()
            ?: asyncTrackBackdrop
    }
    LaunchedEffect(activeTrackPath, trackCoverBitmap) {
        if (trackCoverBitmap != null) {
            lastValidCoverBitmap = trackCoverBitmap
        } else if (activeTrackPath.isNotEmpty()) {
            val prepared = com.yuka.musicplayer.util.AlbumArtThumbnailCache.prepareTrackVisuals(activeTrackPath)
            if (prepared != null) {
                asyncTrackBackdrop = prepared
                lastValidCoverBitmap = prepared
            } else if (com.yuka.musicplayer.util.AlbumArtThumbnailCache.isKnownMissingArt(activeTrackPath)) {
                lastValidCoverBitmap = null
            }
        }
    }
    val effectiveCoverBitmap = trackCoverBitmap ?: lastValidCoverBitmap

    val haptic = LocalHapticFeedback.current
    var showLyrics by remember { mutableStateOf(false) }
    var parsedLyrics by remember(track?.file?.absolutePath) { mutableStateOf<ParsedLyrics?>(null) }
    var isLyricsLoading by remember(track?.file?.absolutePath) { mutableStateOf(false) }

    LaunchedEffect(track?.file?.absolutePath) {
        val file = track?.file
        if (file != null && file.exists()) {
            if (!showLyrics) {
                // Defer disk lyrics parsing by 280ms so slide-up entrance animation completes without disk I/O interference
                delay(280L)
            }
            isLyricsLoading = true
            parsedLyrics = withContext(Dispatchers.IO) {
                LyricsHelper.findLyricsForTrack(file)
            }
            isLyricsLoading = false
        } else {
            parsedLyrics = null
            isLyricsLoading = false
        }
    }

    var totalVerticalDrag by remember { mutableFloatStateOf(0f) }
    var queueDragPx by remember { mutableFloatStateOf(0f) }
    var gestureDirection by remember { mutableIntStateOf(0) } // 0 = undecided, -1 = queue (up), +1 = collapse (down)
    var lastDragDelta by remember { mutableFloatStateOf(0f) }
    val gestureHostCoordsRef = remember { LayoutCoordsRef() }

    val useMistBackdrop = nowPlayingStyle == NowPlayingStyle.MIST ||
        (nowPlayingStyle == NowPlayingStyle.EDITORIAL_BLUR && showLyrics)

    val activeBackdropMode = when {
        useMistBackdrop -> NowPlayingStyle.MIST
        nowPlayingStyle == NowPlayingStyle.EDITORIAL_BLUR -> NowPlayingStyle.EDITORIAL_BLUR
        else -> NowPlayingStyle.MATERIAL_YOU
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(opaqueBackdropColor)
    ) {
        AnimatedContent(
            targetState = activeBackdropMode,
            transitionSpec = {
                fadeIn(animationSpec = tween(durationMillis = OtoMotion.OverlayEnterMs, easing = OtoMotion.EmphasizedDecelerate))
                    .togetherWith(fadeOut(animationSpec = tween(durationMillis = OtoMotion.OverlayExitMs, easing = OtoMotion.EmphasizedAccelerate)))
                    .using(null)
            },
            label = "nowPlayingBackdropTransition",
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    alpha = OtoSheetChoreography.remapClamped(currentSheetProgressProvider(), 0.12f, 0.65f, 0f, 1f)
                }
        ) { backdropStyle ->
            when (backdropStyle) {
                NowPlayingStyle.MIST -> {
                    MistBackdrop(
                        dominantColor = track?.dominantColor ?: dynamicColor,
                        isPlaying = isPlaying,
                        isDark = isDarkTheme,
                        isActiveSurface = isActiveSurface,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                NowPlayingStyle.EDITORIAL_BLUR -> {
                    Box(modifier = Modifier.fillMaxSize()) {
                        AppBackgroundContainer(
                            bgMode = "ARTWORK",
                            coverArtBitmap = effectiveCoverBitmap,
                            modifier = Modifier.fillMaxSize()
                        ) {}
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .drawBehind {
                                    val scrimBrush = if (isDarkTheme) {
                                        Brush.verticalGradient(
                                            0.0f to Color.Black.copy(alpha = 0.32f),
                                            0.48f to Color.Black.copy(alpha = 0.54f),
                                            1.0f to Color.Black.copy(alpha = 0.84f)
                                        )
                                    } else {
                                        Brush.verticalGradient(
                                            0.0f to Color.White.copy(alpha = 0.52f),
                                            0.48f to Color.White.copy(alpha = 0.66f),
                                            1.0f to Color.White.copy(alpha = 0.86f)
                                        )
                                    }
                                    drawRect(brush = scrimBrush)
                                }
                        )
                    }
                }
                NowPlayingStyle.MATERIAL_YOU -> {
                    val m3TonalSurface = lerpColor(
                        opaqueBackdropColor,
                        dynamicColor,
                        if (isDarkTheme) 0.055f else 0.075f
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(m3TonalSurface)
                    )
                }
            }
        }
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
                    if (currentSheetProgressProvider() < 0.35f) return@awaitEachGesture
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Main)
                    val pointerId = down.id
                    val coordsAtDown = gestureHostCoordsRef.value?.takeIf { it.isAttached }
                    val startWinY = coordsAtDown?.localToWindow(down.position)?.y ?: down.position.y
                    val rawYTracker = RawWindowDragTracker().apply { start(startWinY) }
                    val velocityTracker = VelocityTracker()
                    velocityTracker.addPosition(down.uptimeMillis, Offset.Zero)

                    totalVerticalDrag = 0f
                    queueDragPx = 0f
                    gestureDirection = 0
                    lastDragDelta = 0f

                    var totalDx = 0f
                    var axis = 0 // 0 = undecided, 1 = horizontal (yield to sliders), 2 = vertical (own)
                    var wasCancelled = false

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
                        totalVerticalDrag = totalDy
                        velocityTracker.addPosition(change.uptimeMillis, Offset(0f, totalDy))

                        if (abs(rawDy) > 0.5f) {
                            lastDragDelta = rawDy
                        }

                        if (axis == 0 && (abs(totalDx) > slopPx || abs(totalDy) > slopPx)) {
                            if (abs(totalDx) > abs(totalDy)) {
                                axis = 1
                                break
                            } else {
                                axis = 2
                            }
                        }

                        if (axis == 2) {
                            change.consume()
                            val prevDir = gestureDirection
                            if (gestureDirection == 0) {
                                gestureDirection = if (totalDy < 0f) -1 else 1
                            }
                            val deltaToApply = if (prevDir == 0) totalDy else rawDy
                            when (gestureDirection) {
                                1 -> {
                                    currentOnQueueDragFractionChanged(0f)
                                    queueDragPx = 0f
                                    currentOnSheetVerticalDragDelta?.invoke(deltaToApply)
                                }
                                -1 -> {
                                    val nextQueuePx = (queueDragPx - deltaToApply).coerceAtLeast(0f)
                                    queueDragPx = nextQueuePx
                                    val fraction = (nextQueuePx / (screenHeightPx * 0.42f)).coerceIn(0f, 1f)
                                    currentOnQueueDragFractionChanged(fraction)
                                }
                            }
                        }
                    }

                    val velocityY = velocityTracker.calculateVelocity().y
                    val cumulativeDragY = rawYTracker.cumulativeDeltaY
                    if (wasCancelled) {
                        val wasCollapse = gestureDirection == 1
                        currentOnQueueDragFractionChanged(0f)
                        if (wasCollapse) {
                            currentOnSheetVerticalDragCancel?.invoke()
                        }
                    } else {
                        when (gestureDirection) {
                            1 -> {
                                val dragEnd = currentOnSheetVerticalDragEnd
                                if (dragEnd != null) {
                                    currentOnQueueDragFractionChanged(0f)
                                    dragEnd(velocityY)
                                } else if (cumulativeDragY > 110f && lastDragDelta >= -1.5f) {
                                    currentOnQueueDragFractionChanged(0f)
                                    currentOnCollapse?.invoke()
                                }
                            }
                            -1 -> {
                                val queueFraction = (queueDragPx / (screenHeightPx * 0.42f)).coerceIn(0f, 1f)
                                if (queueFraction > 0.28f && lastDragDelta <= 1.5f) {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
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
                    totalVerticalDrag = 0f
                    queueDragPx = 0f
                    gestureDirection = 0
                    lastDragDelta = 0f
                }
            }
    ) {
        val controlsHorizontalPad = if (isLandscape) 16.dp else 24.dp
        Column(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    alpha = OtoSheetChoreography.computeNowPlayingChromeAlpha(currentSheetProgressProvider())
                }
                .padding(vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            val topMetrics = remember(nowPlayingStyle) {
                NowPlayingLayoutMetrics.controlMetricsFor(nowPlayingStyle)
            }
            val topButtonShape = when (nowPlayingStyle) {
                NowPlayingStyle.MATERIAL_YOU -> RoundedCornerShape(12.dp)
                else -> CircleShape
            }
            val topButtonModifier = when (nowPlayingStyle) {
                NowPlayingStyle.EDITORIAL_BLUR -> Modifier
                    .size(topMetrics.topBarButtonDp.dp)
                    .clip(topButtonShape)
                NowPlayingStyle.MIST -> Modifier
                    .size(topMetrics.topBarButtonDp.dp)
                    .clip(topButtonShape)
                    .background(m3SubtleFill(0.16f))
                    .border(0.75.dp, m3OnSurface().copy(alpha = 0.14f), topButtonShape)
                NowPlayingStyle.MATERIAL_YOU -> Modifier
                    .size(topMetrics.topBarButtonDp.dp)
                    .clip(topButtonShape)
                    .background(m3SurfaceContainerHigh())
            }
            // Theme-differentiated Top Bar: Collapse | Editorial USB DAC Header | Track Options
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = controlsHorizontalPad)
                    .height(44.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TactileBox(
                    onClick = { onCollapse?.invoke() },
                    pressedScale = 0.90f,
                    modifier = topButtonModifier
                ) {
                    GlyphChevronDown(
                        color = m3OnSurface(),
                        modifier = Modifier.size(topMetrics.topBarIconDp.dp)
                    )
                }

                NowPlayingDacHeaderTitle(
                    connectedDacName = connectedDacName,
                    isDacConnected = isDacConnected,
                    isBitPerfectDirectPass = isBitPerfectDirectPass,
                    isDeviceWedged = isDeviceWedged,
                    dynamicColor = dynamicColor,
                    style = nowPlayingStyle,
                    onClick = onOpenSignalPath,
                    onLongClick = onLongPressDacWarmup,
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .padding(horizontal = 8.dp)
                )

                TactileBox(
                    onClick = { track?.file?.let { (onOpenTrackOptions ?: onOpenTrackDetails)?.invoke(it) } },
                    pressedScale = 0.90f,
                    modifier = topButtonModifier
                ) {
                    GlyphMoreVert(
                        color = m3OnSurface(),
                        modifier = Modifier.size(topMetrics.topBarIconDp.dp)
                    )
                }
            }

        if (track == null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 80.dp)
                    .clip(RoundedCornerShape(28.dp))
                    .background(m3SubtleFill(0.08f))
                    .padding(40.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    GlyphMusicNote(color = dynamicColor.copy(alpha = 0.5f), modifier = Modifier.size(48.dp))
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "No track selected",
                        color = m3OnSurfaceVariant(),
                        fontFamily = ModernSansFont,
                        fontWeight = FontWeight.Medium,
                        fontSize = 16.sp
                    )
                }
            }
        } else {

        val albumScale by animateFloatAsState(
            targetValue = if (isPlaying) 1.0f else 0.95f,
            animationSpec = spring(dampingRatio = 0.80f, stiffness = 400f),
            label = "albumArtScale"
        )

        val heroArtSpec = remember(configuration.screenWidthDp, configuration.screenHeightDp, nowPlayingStyle) {
            NowPlayingLayoutMetrics.computeHeroArtSpec(
                screenWidthDp = configuration.screenWidthDp.toFloat(),
                screenHeightDp = configuration.screenHeightDp.toFloat(),
                style = nowPlayingStyle
            )
        }
        val artCornerRadius = heroArtSpec.cornerRadiusDp.dp

        val controlsHorizontalPad = when {
            isLandscape -> 16.dp
            nowPlayingStyle == NowPlayingStyle.MATERIAL_YOU -> 16.dp
            else -> heroArtSpec.horizontalPaddingDp.dp
        }
        val activePortraitMetrics = remember(nowPlayingStyle) {
            NowPlayingLayoutMetrics.controlMetricsFor(nowPlayingStyle)
        }
        val isAnyDspActive = isPeqActive || isCompressorActive
        val portraitBadgeState = rememberTrackSignalBadgeState(
            track = track,
            isPlaying = isPlaying,
            outputSampleRate = outputSampleRate,
            isDacConnected = isDacConnected,
            isHardwareVolumeActive = isHardwareVolumeActive,
            isBitPerfectDirectPass = isBitPerfectDirectPass,
            isSampleRateUnverified = isSampleRateUnverified,
            isDeviceWedged = isDeviceWedged,
            isHardwareVolumeLockedBySystem = isHardwareVolumeLockedBySystem
        )

        if (isLandscape) {
            // Tablet / Landscape Responsive 2-Column Split Layout
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = controlsHorizontalPad)
                    .padding(top = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(20.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Left Column: Album Art or Lyrics
                Box(
                    modifier = Modifier
                        .weight(0.42f)
                        .fillMaxHeight(),
                    contentAlignment = Alignment.Center
                ) {
                    AnimatedContent(
                        targetState = showLyrics,
                        transitionSpec = {
                            (fadeIn(tween(OtoMotion.OverlayEnterMs, easing = OtoMotion.EmphasizedDecelerate)) +
                                scaleIn(initialScale = 0.95f, animationSpec = tween(OtoMotion.OverlayEnterMs, easing = OtoMotion.EmphasizedDecelerate)))
                                .togetherWith(fadeOut(tween(OtoMotion.OverlayExitMs, easing = OtoMotion.EmphasizedAccelerate)))
                                .using(null)
                        },
                        label = "landscapeLyricsTransition"
                    ) { lyricsActive ->
                        if (lyricsActive) {
                            IsolatedNowPlayingLyrics(
                                lyrics = parsedLyrics,
                                isLoading = isLyricsLoading,
                                positionProvider = positionProvider,
                                isPlaying = isPlaying,
                                dynamicColor = dynamicColor,
                                onSeekTo = onSeekTo,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .fillMaxHeight(0.85f)
                            )
                        } else {
                            AlbumArtHero(
                                track = track,
                                albumScale = albumScale,
                                dynamicColor = dynamicColor,
                                cornerRadius = artCornerRadius,
                                onSwipePrev = onPlayPrev,
                                onSwipeNext = onPlayNext,
                                sheetProgressProvider = currentSheetProgressProvider,
                                onArtCoordinatesChanged = currentOnHeroArtCoordinatesChanged,
                                modifier = Modifier.fillMaxHeight(0.85f)
                            )
                        }
                    }
                }

                // Right Column: Controls & Metadata
                Column(
                    modifier = Modifier
                        .weight(0.58f)
                        .fillMaxHeight()
                        .verticalScroll(scrollState)
                        .padding(vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    TrackControlsSection(
                        track = track,
                        positionProvider = positionProvider,
                        isPlaying = isPlaying,
                        currentVolume = currentVolume,
                        isShuffleEnabled = isShuffleEnabled,
                        repeatMode = repeatMode,
                        priorityQueueSize = priorityQueueSize,
                        isHardwareVolumeActive = isHardwareVolumeActive,
                        isHardwareVolumeSupported = isHardwareVolumeSupported,
                        isHardwareVolumeEnabled = isHardwareVolumeEnabled,
                        onToggleHardwareVolume = onToggleHardwareVolume,
                        dynamicColor = dynamicColor,
                        showLyrics = showLyrics,
                        onToggleLyrics = { showLyrics = !showLyrics },
                        onTogglePlay = onTogglePlay,
                        onVolumeChange = onVolumeChange,
                        onPlayNext = onPlayNext,
                        onPlayPrev = onPlayPrev,
                        onToggleShuffle = onToggleShuffle,
                        onCycleRepeat = onCycleRepeat,
                        onOpenQueue = onOpenQueue,
                        onSeekTo = onSeekTo,
                        outputSampleRate = outputSampleRate,
                        isDacConnected = isDacConnected,
                        isPeqActive = isPeqActive,
                        isCompressorActive = isCompressorActive,
                        isBitPerfectDirectPass = isBitPerfectDirectPass,
                        isSampleRateUnverified = isSampleRateUnverified,
                        isDeviceWedged = isDeviceWedged,
                        isHardwareVolumeLockedBySystem = isHardwareVolumeLockedBySystem,
                        isSurfaceActive = isActiveSurface,
                        onOpenSignalPath = onOpenSignalPath,
                        onOpenVolumeModal = onOpenVolumeModal,
                        onOpenPeq = onOpenPeq,
                        onOpenTrackDetails = onOpenTrackDetails,
                        sheetProgressProvider = currentSheetProgressProvider,
                        onHeroMetaCoordinatesChanged = currentOnHeroMetaCoordinatesChanged
                    )
                }
            }
        } else {
            // Portrait Layout: Full-Canvas AnimatedContent between Artwork + Controls & Apple Music Lyrics Mode
            AnimatedContent(
                targetState = showLyrics,
                transitionSpec = {
                    (fadeIn(tween(OtoMotion.OverlayEnterMs, easing = OtoMotion.EmphasizedDecelerate)) +
                        scaleIn(initialScale = 0.97f, animationSpec = tween(OtoMotion.OverlayEnterMs, easing = OtoMotion.EmphasizedDecelerate)))
                        .togetherWith(fadeOut(tween(OtoMotion.OverlayExitMs, easing = OtoMotion.EmphasizedAccelerate)))
                        .using(null)
                },
                label = "portraitFullCanvasLyricsTransition",
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) { lyricsActive ->
                if (lyricsActive) {
                    NowPlayingLyricsScreen(
                        track = track,
                        lyrics = parsedLyrics,
                        isLoading = isLyricsLoading,
                        positionProvider = positionProvider,
                        isPlaying = isPlaying,
                        dynamicColor = dynamicColor,
                        onSeekTo = onSeekTo,
                        onTogglePlay = onTogglePlay,
                        onCloseLyrics = { showLyrics = false },
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        BoxWithConstraints(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .drawBehind {
                                    if (nowPlayingStyle == NowPlayingStyle.MIST) {
                                        val haloAlpha = if (isDarkTheme) 0.34f else 0.22f
                                        drawCircle(
                                            brush = Brush.radialGradient(
                                                colors = listOf(
                                                    dynamicColor.copy(alpha = haloAlpha),
                                                    dynamicColor.copy(alpha = haloAlpha * 0.25f),
                                                    Color.Transparent
                                                ),
                                                center = center,
                                                radius = size.minDimension * 0.58f
                                            ),
                                            radius = size.minDimension * 0.58f,
                                            center = center
                                        )
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            val maxAvailWidthDp = (maxWidth - (heroArtSpec.horizontalPaddingDp * 2).dp)
                                .coerceAtLeast(120.dp)
                            val maxAvailHeightDp = if (nowPlayingStyle == NowPlayingStyle.MIST) {
                                (maxHeight - 14.dp).coerceAtLeast(120.dp)
                            } else {
                                maxHeight.coerceAtLeast(120.dp)
                            }
                            val clampedArtDp = minOf(
                                heroArtSpec.sizeDp.dp,
                                maxAvailWidthDp,
                                maxAvailHeightDp
                            )
                            val artFrameModifier = when (nowPlayingStyle) {
                                NowPlayingStyle.EDITORIAL_BLUR -> Modifier
                                    .size(clampedArtDp)
                                    .border(
                                        1.dp,
                                        if (isDarkTheme) Color.White.copy(alpha = 0.20f) else Color.Black.copy(alpha = 0.12f),
                                        RoundedCornerShape(artCornerRadius)
                                    )
                                NowPlayingStyle.MATERIAL_YOU -> Modifier
                                    .size(clampedArtDp)
                                    .border(
                                        2.dp,
                                        dynamicColor.copy(alpha = 0.28f),
                                        RoundedCornerShape(artCornerRadius)
                                    )
                                NowPlayingStyle.MIST -> Modifier
                                    .size(clampedArtDp)
                                    .border(
                                        1.dp,
                                        dynamicColor.copy(alpha = 0.24f),
                                        RoundedCornerShape(artCornerRadius)
                                    )
                            }
                            Box(
                                modifier = Modifier.size(clampedArtDp),
                                contentAlignment = Alignment.Center
                            ) {
                                AlbumArtHero(
                                    track = track,
                                    albumScale = albumScale,
                                    dynamicColor = dynamicColor,
                                    cornerRadius = artCornerRadius,
                                    onSwipePrev = onPlayPrev,
                                    onSwipeNext = onPlayNext,
                                    sheetProgressProvider = currentSheetProgressProvider,
                                    onArtCoordinatesChanged = currentOnHeroArtCoordinatesChanged,
                                    modifier = artFrameModifier
                                )

                                // Theme 2 (Poweramp Pro): Iconic bottom-center overlapping Hi-Res / Lossless badge
                                if (nowPlayingStyle == NowPlayingStyle.MIST) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.BottomCenter)
                                            .offset(y = 14.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(m3SurfaceContainerHigh().copy(alpha = 0.94f))
                                    ) {
                                        AudioQualityBadge(
                                            badgeModel = portraitBadgeState.qualityBadgeModel,
                                            signalPathStatus = portraitBadgeState.signalPathStatus,
                                            onClick = onOpenSignalPath
                                        )
                                    }
                                }

                                // Theme 3 (Lark M3E): Clean top-right overlapping Hi-Res / Lossless pill on cover art
                                if (nowPlayingStyle == NowPlayingStyle.MATERIAL_YOU) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(10.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(m3SurfaceContainerHigh().copy(alpha = 0.94f))
                                    ) {
                                        AudioQualityBadge(
                                            badgeModel = portraitBadgeState.qualityBadgeModel,
                                            signalPathStatus = portraitBadgeState.signalPathStatus,
                                            onClick = onOpenSignalPath
                                        )
                                    }
                                }
                            }
                        }

                        // Theme 3 Signature (Lark Audio): Mid-screen floating 4-icon utility ribbon directly beneath cover art
                        if (nowPlayingStyle == NowPlayingStyle.MATERIAL_YOU) {
                            Spacer(modifier = Modifier.height(8.dp))
                            NowPlayingActionDock(
                                metrics = activePortraitMetrics,
                                showLyrics = showLyrics,
                                isAnyDspActive = isAnyDspActive,
                                priorityQueueSize = priorityQueueSize,
                                dynamicColor = dynamicColor,
                                onToggleLyrics = { showLyrics = !showLyrics },
                                onOpenPeq = onOpenPeq,
                                onOpenInfo = onOpenTrackDetails?.let { openInfo -> { openInfo(track.file) } },
                                onOpenQueue = onOpenQueue,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = controlsHorizontalPad)
                            )
                        }

                        Spacer(modifier = Modifier.height(if (nowPlayingStyle == NowPlayingStyle.MATERIAL_YOU) 8.dp else 10.dp))

                        TrackControlsSection(
                            track = track,
                            positionProvider = positionProvider,
                            isPlaying = isPlaying,
                            currentVolume = currentVolume,
                            isShuffleEnabled = isShuffleEnabled,
                            repeatMode = repeatMode,
                            priorityQueueSize = priorityQueueSize,
                            isHardwareVolumeActive = isHardwareVolumeActive,
                            isHardwareVolumeSupported = isHardwareVolumeSupported,
                            isHardwareVolumeEnabled = isHardwareVolumeEnabled,
                            onToggleHardwareVolume = onToggleHardwareVolume,
                            dynamicColor = dynamicColor,
                            showLyrics = showLyrics,
                            onToggleLyrics = { showLyrics = !showLyrics },
                            onTogglePlay = onTogglePlay,
                            onVolumeChange = onVolumeChange,
                            onPlayNext = onPlayNext,
                            onPlayPrev = onPlayPrev,
                            onToggleShuffle = onToggleShuffle,
                            onCycleRepeat = onCycleRepeat,
                            onOpenQueue = onOpenQueue,
                            onSeekTo = onSeekTo,
                            outputSampleRate = outputSampleRate,
                            isDacConnected = isDacConnected,
                            isPeqActive = isPeqActive,
                            isCompressorActive = isCompressorActive,
                            isBitPerfectDirectPass = isBitPerfectDirectPass,
                            isSampleRateUnverified = isSampleRateUnverified,
                            isDeviceWedged = isDeviceWedged,
                            isHardwareVolumeLockedBySystem = isHardwareVolumeLockedBySystem,
                            isSurfaceActive = isActiveSurface,
                            onOpenSignalPath = onOpenSignalPath,
                            onOpenVolumeModal = onOpenVolumeModal,
                            onOpenPeq = onOpenPeq,
                            onOpenTrackDetails = onOpenTrackDetails,
                            sheetProgressProvider = currentSheetProgressProvider,
                            onHeroMetaCoordinatesChanged = currentOnHeroMetaCoordinatesChanged,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = controlsHorizontalPad)
                        )

                        Spacer(modifier = Modifier.height(6.dp))
                    }
                }
            }
        }
        }
    }
}
}
}

@Composable
private fun IsolatedNowPlayingLyrics(
    lyrics: ParsedLyrics?,
    isLoading: Boolean,
    positionProvider: () -> Double,
    isPlaying: Boolean,
    dynamicColor: Color,
    onSeekTo: (Double) -> Unit,
    modifier: Modifier = Modifier
) {
    NowPlayingLyricsView(
        lyrics = lyrics,
        isLoading = isLoading,
        playbackPosition = positionProvider(),
        isPlaying = isPlaying,
        dynamicColor = dynamicColor,
        onSeekTo = onSeekTo,
        modifier = modifier
    )
}

@Composable
private fun NowPlayingDacHeaderTitle(
    connectedDacName: String,
    isDacConnected: Boolean,
    isBitPerfectDirectPass: Boolean,
    isDeviceWedged: Boolean,
    dynamicColor: Color,
    style: NowPlayingStyle,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val label = remember(connectedDacName, isDacConnected) {
        NowPlayingLayoutMetrics.sanitizeDacDisplayName(connectedDacName, isDacConnected)
    }
    val dacDotColor = when {
        isDeviceWedged -> Color(0xFFFF6B6B)
        isBitPerfectDirectPass -> Color(0xFF4ADE80)
        isDacConnected -> dynamicColor
        else -> m3OnSurfaceVariant().copy(alpha = 0.50f)
    }
    val iconColor = if (isDacConnected) dynamicColor else m3OnSurfaceVariant().copy(alpha = 0.72f)
    val textColor = if (isDacConnected) m3OnSurface() else m3OnSurfaceVariant().copy(alpha = 0.80f)
    val headerShape = when (style) {
        NowPlayingStyle.MATERIAL_YOU -> RoundedCornerShape(12.dp)
        else -> RoundedCornerShape(16.dp)
    }
    val headerDecoration = when (style) {
        NowPlayingStyle.EDITORIAL_BLUR -> Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
        NowPlayingStyle.MIST -> Modifier
            .background(m3SubtleFill(0.14f))
            .border(0.75.dp, m3OnSurface().copy(alpha = 0.14f), headerShape)
            .padding(horizontal = 12.dp, vertical = 5.dp)
        NowPlayingStyle.MATERIAL_YOU -> Modifier
            .background(m3SurfaceContainerHigh())
            .border(0.75.dp, dynamicColor.copy(alpha = 0.25f), headerShape)
            .padding(horizontal = 12.dp, vertical = 5.dp)
    }

    TactileBox(
        onClick = onClick,
        onLongClick = onLongClick,
        pressedScale = 0.94f,
        modifier = modifier
            .heightIn(min = 30.dp)
            .clip(headerShape)
            .then(headerDecoration)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            GlyphUsbDac(
                color = iconColor,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = label,
                color = textColor,
                fontFamily = OtoBodyFont,
                fontWeight = FontWeight.Medium,
                fontSize = if (style != NowPlayingStyle.MATERIAL_YOU) 12.5.sp else 12.sp,
                letterSpacing = 0.2.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(max = 180.dp)
            )
            Box(
                modifier = Modifier
                    .size(5.dp)
                    .clip(CircleShape)
                    .background(dacDotColor)
            )
        }
    }
}
