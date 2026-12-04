package com.yuka.musicplayer.ui.views.player

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.yuka.musicplayer.model.ParsedLyrics
import com.yuka.musicplayer.model.RepeatMode
import com.yuka.musicplayer.model.TrackInfo
import com.yuka.musicplayer.ui.app.OtoSheetChoreography
import com.yuka.musicplayer.ui.theme.OtoMotion
import java.io.File
import kotlin.math.roundToInt

/**
 * Portrait Now Playing layout transitioning cleanly between Hero Artwork + Controls
 * and Fullscreen Lyrics, modeled after the unified clean tsrossa layout.
 */
@Composable
internal fun NowPlayingPortraitStage(
    track: TrackInfo,
    parsedLyrics: ParsedLyrics?,
    isLyricsLoading: Boolean,
    showLyrics: Boolean,
    onToggleLyrics: () -> Unit,
    heroArtSpec: HeroArtSpec,
    artCornerRadius: Dp,
    controlsHorizontalPad: Dp,
    positionProvider: () -> Double,
    isPlaying: Boolean,
    currentVolume: Float,
    isShuffleEnabled: Boolean,
    repeatMode: RepeatMode,
    priorityQueueSize: Int,
    outputSampleRate: Int,
    isDacConnected: Boolean,
    isPeqActive: Boolean,
    isCompressorActive: Boolean,
    isBitPerfectDirectPass: Boolean,
    isSampleRateUnverified: Boolean,
    isDeviceWedged: Boolean,
    isHardwareVolumeActive: Boolean,
    isHardwareVolumeSupported: Boolean,
    isHardwareVolumeEnabled: Boolean,
    isHardwareVolumeLockedBySystem: Boolean,
    isActiveSurface: Boolean,
    dynamicColor: Color,
    onToggleHardwareVolume: ((Boolean) -> Unit)?,
    onTogglePlay: () -> Unit,
    onVolumeChange: (Float) -> Unit,
    onPlayNext: () -> Unit,
    onPlayPrev: () -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onOpenQueue: () -> Unit,
    onSeekTo: (Double) -> Unit,
    onOpenSignalPath: () -> Unit,
    onOpenVolumeModal: (() -> Unit)?,
    onOpenPeq: (() -> Unit)?,
    onOpenTrackDetails: ((File) -> Unit)?,
    sheetProgressProvider: () -> Float,
    onSheetVerticalDragDelta: ((Float) -> Unit)? = null,
    onSheetVerticalDragEnd: ((Float) -> Unit)? = null,
    onHeroArtCoordinatesChanged: ((LayoutCoordinates, Float) -> Unit)?,
    onHeroMetaCoordinatesChanged: ((LayoutCoordinates, Float, Float, Boolean) -> Unit)?,
    modifier: Modifier = Modifier
) {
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

    val lyricsProgress = remember { Animatable(if (showLyrics) 1f else 0f) }
    var keepArtMounted by remember { mutableStateOf(!showLyrics) }
    var keepLyricsMounted by remember { mutableStateOf(showLyrics) }
    var isLyricsSettled by remember { mutableStateOf(showLyrics) }
    LaunchedEffect(showLyrics) {
        if (showLyrics) {
            keepArtMounted = true
            if (lyricsProgress.value >= 0.999f) {
                keepLyricsMounted = true
                keepArtMounted = false
                isLyricsSettled = true
            } else {
                isLyricsSettled = false
                val mountJob = launch {
                    delay(80L)
                    keepLyricsMounted = true
                }
                lyricsProgress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 320, easing = OtoMotion.StandardEmphasized)
                )
                mountJob.join()
                keepLyricsMounted = true
                keepArtMounted = false
                isLyricsSettled = true
            }
        } else {
            keepArtMounted = true
            isLyricsSettled = false
            if (lyricsProgress.value <= 0.001f) {
                keepLyricsMounted = false
            } else {
                lyricsProgress.animateTo(
                    targetValue = 0f,
                    animationSpec = tween(durationMillis = 300, easing = OtoMotion.StandardEmphasized)
                )
                keepLyricsMounted = false
            }
        }
    }
    val metrics = remember { NowPlayingLayoutMetrics.controlMetrics() }
    val density = LocalDensity.current
    var metaHeightPx by remember { mutableIntStateOf(0) }
    var lowerControlsHeightPx by remember { mutableIntStateOf(0) }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val stageHeightDp = maxHeight.value.coerceAtLeast(360f)
        val maxAvailWidthDp = (maxWidth - (heroArtSpec.horizontalPaddingDp * 2).dp).coerceAtLeast(120.dp)
        val maxBudgetArtDp = (stageHeightDp - 52f - 208f - 36f).coerceAtLeast(148f).dp
        val clampedArtDp = minOf(
            heroArtSpec.sizeDp.dp,
            maxAvailWidthDp,
            maxBudgetArtDp
        )
        val stageSpec = remember(stageHeightDp, clampedArtDp.value) {
            NowPlayingLayoutMetrics.computePortraitStageLayout(
                stageHeightDp = stageHeightDp,
                artSizeDp = clampedArtDp.value
            )
        }

        val stageHeightPx = with(density) { maxHeight.toPx().coerceAtLeast(1f) }
        val bottomPadPx = with(density) { stageSpec.bottomPaddingDp.dp.toPx() }
        val fallbackMetaPx = with(density) { stageSpec.metadataHeightDp.dp.toPx() }
        val effectiveMetaPx = if (metaHeightPx > 0) metaHeightPx.toFloat() else fallbackMetaPx
        val fallbackLowerPx = with(density) {
            (208f + (stageSpec.controlSectionSpacingDp - metrics.sectionSpacingDp) * 2f).dp.toPx()
        }
        val effectiveLowerPx = if (lowerControlsHeightPx > 0) lowerControlsHeightPx.toFloat() else fallbackLowerPx
        val lowerControlsTopPx = (stageHeightPx - bottomPadPx - effectiveLowerPx).coerceAtLeast(0f)

        val artSizePx = with(density) { clampedArtDp.toPx() }
        val artToMetaGapPx = with(density) { stageSpec.artToMetaGapDp.dp.toPx() }
        val metaToControlsGapPx = with(density) { stageSpec.metaToControlsGapDp.dp.toPx() }
        val artTopPx = (lowerControlsTopPx - metaToControlsGapPx - effectiveMetaPx - artToMetaGapPx - artSizePx)
            .coerceAtLeast(0f)

        val metaYArtworkPx = artTopPx + artSizePx + artToMetaGapPx
        val metaYLyricsPx = with(density) { stageSpec.lyricsHeaderTopDp.dp.toPx() }
        val settledMetaYPx = if (showLyrics) metaYLyricsPx else metaYArtworkPx

        val lyricsTopPx = metaYLyricsPx + effectiveMetaPx + with(density) { 8.dp.toPx() }
        val lyricsBottomPx = (lowerControlsTopPx - with(density) { 8.dp.toPx() })
            .coerceAtLeast(lyricsTopPx + with(density) { 120.dp.toPx() })
        val lyricsHeightDp = with(density) { (lyricsBottomPx - lyricsTopPx).coerceAtLeast(1f).toDp() }

        if (keepArtMounted) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .offset { IntOffset(0, artTopPx.roundToInt()) }
                    .size(clampedArtDp)
                    .graphicsLayer {
                        val p = lyricsProgress.value
                        alpha = (1f - p * 1.15f).coerceIn(0f, 1f)
                        val s = 1f - 0.06f * p
                        scaleX = s
                        scaleY = s
                        translationY = -14.dp.toPx() * p
                    },
                contentAlignment = Alignment.Center
            ) {
                AlbumArtHero(
                    track = track,
                    isPlaying = isPlaying,
                    dynamicColor = dynamicColor,
                    cornerRadius = artCornerRadius,
                    onSwipePrev = onPlayPrev,
                    onSwipeNext = onPlayNext,
                    sheetProgressProvider = sheetProgressProvider,
                    onArtCoordinatesChanged = onHeroArtCoordinatesChanged,
                    modifier = Modifier.size(clampedArtDp)
                )
            }
        }

        if (keepLyricsMounted) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .offset { IntOffset(0, lyricsTopPx.roundToInt()) }
                    .height(lyricsHeightDp)
                    .padding(horizontal = controlsHorizontalPad)
                    .graphicsLayer {
                        val p = lyricsProgress.value
                        alpha = OtoSheetChoreography.remapClamped(p, 0.25f, 1f, 0f, 1f)
                        val s = 0.96f + 0.04f * p
                        scaleX = s
                        scaleY = s
                        translationY = (1f - p) * 18.dp.toPx()
                    }
            ) {
                IsolatedNowPlayingLyrics(
                    lyrics = parsedLyrics,
                    isLoading = isLyricsLoading,
                    positionProvider = positionProvider,
                    isPlaying = isPlaying,
                    isSurfaceActive = isActiveSurface && showLyrics && isLyricsSettled,
                    dynamicColor = dynamicColor,
                    onSeekTo = onSeekTo,
                    onSheetVerticalDragDelta = onSheetVerticalDragDelta,
                    onSheetVerticalDragEnd = onSheetVerticalDragEnd,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        NowPlayingMetadataHeaderRow(
            track = track,
            metrics = metrics,
            dynamicColor = dynamicColor,
            isSurfaceActive = isActiveSurface,
            sheetProgressProvider = sheetProgressProvider,
            onHeroMetaCoordinatesChanged = onHeroMetaCoordinatesChanged,
            onOpenTrackDetails = onOpenTrackDetails,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .padding(horizontal = controlsHorizontalPad)
                .onSizeChanged { size ->
                    if (size.height > 0 && size.height != metaHeightPx) {
                        metaHeightPx = size.height
                    }
                }
                .offset { IntOffset(0, settledMetaYPx.roundToInt()) }
                .graphicsLayer {
                    val visualY = metaYArtworkPx + (metaYLyricsPx - metaYArtworkPx) * lyricsProgress.value
                    translationY = visualY - settledMetaYPx
                }
        )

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
            onToggleLyrics = onToggleLyrics,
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
            precomputedBadgeState = portraitBadgeState,
            isSurfaceActive = isActiveSurface,
            onOpenSignalPath = onOpenSignalPath,
            onOpenVolumeModal = onOpenVolumeModal,
            onOpenPeq = onOpenPeq,
            onOpenTrackDetails = onOpenTrackDetails,
            sheetProgressProvider = sheetProgressProvider,
            onHeroMetaCoordinatesChanged = onHeroMetaCoordinatesChanged,
            showMetadataRow = false,
            sectionSpacingDpOverride = stageSpec.controlSectionSpacingDp,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = controlsHorizontalPad)
                .padding(bottom = stageSpec.bottomPaddingDp.dp)
                .onSizeChanged { size ->
                    if (size.height > 0 && size.height != lowerControlsHeightPx) {
                        lowerControlsHeightPx = size.height
                    }
                }
        )
    }
}
