package com.yuka.musicplayer.ui.views.player

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.yuka.musicplayer.model.ParsedLyrics
import com.yuka.musicplayer.model.RepeatMode
import com.yuka.musicplayer.model.TrackInfo
import com.yuka.musicplayer.ui.theme.OtoMotion
import java.io.File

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

    Column(
        modifier = modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            val maxAvailWidthDp = (maxWidth - (heroArtSpec.horizontalPaddingDp * 2).dp)
                .coerceAtLeast(120.dp)
            val maxAvailHeightDp = maxHeight.coerceAtLeast(120.dp)
            val clampedArtDp = minOf(
                heroArtSpec.sizeDp.dp,
                maxAvailWidthDp,
                maxAvailHeightDp
            )

            AnimatedContent(
                targetState = showLyrics,
                transitionSpec = {
                    (fadeIn(tween(240, easing = OtoMotion.EmphasizedDecelerate)) +
                        scaleIn(
                            initialScale = 0.96f,
                            animationSpec = tween(240, easing = OtoMotion.EmphasizedDecelerate)
                        ))
                        .togetherWith(
                            fadeOut(tween(180, easing = OtoMotion.EmphasizedAccelerate)) +
                                scaleOut(
                                    targetScale = 0.96f,
                                    animationSpec = tween(180, easing = OtoMotion.EmphasizedAccelerate)
                                )
                        )
                        .using(null)
                },
                label = "portraitArtLyricsSwap",
                modifier = Modifier.fillMaxSize()
            ) { lyricsActive ->
                if (lyricsActive) {
                    IsolatedNowPlayingLyrics(
                        lyrics = parsedLyrics,
                        isLoading = isLyricsLoading,
                        positionProvider = positionProvider,
                        isPlaying = isPlaying,
                        isSurfaceActive = isActiveSurface,
                        dynamicColor = dynamicColor,
                        onSeekTo = onSeekTo,
                        onSheetVerticalDragDelta = onSheetVerticalDragDelta,
                        onSheetVerticalDragEnd = onSheetVerticalDragEnd,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = controlsHorizontalPad)
                    )
                } else {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier.size(clampedArtDp),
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
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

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
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = controlsHorizontalPad)
        )

        Spacer(modifier = Modifier.height(10.dp))
    }
}
