package com.yuka.musicplayer.ui.views.player

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.verticalScroll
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
 * Landscape/tablet two-column Now Playing layout: hero art or synced lyrics on the left,
 * scrollable transport controls on the right.
 */
@Composable
internal fun NowPlayingLandscapeStage(
    track: TrackInfo,
    parsedLyrics: ParsedLyrics?,
    isLyricsLoading: Boolean,
    showLyrics: Boolean,
    onToggleLyrics: () -> Unit,
    positionProvider: () -> Double,
    isPlaying: Boolean,
    artCornerRadius: Dp,
    controlsHorizontalPad: Dp,
    scrollState: ScrollState,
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
    onHeroArtCoordinatesChanged: ((LayoutCoordinates, Float) -> Unit)?,
    onHeroMetaCoordinatesChanged: ((LayoutCoordinates, Float, Float, Boolean) -> Unit)?
) {
    Row(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = controlsHorizontalPad)
            .padding(top = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(20.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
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
                        isSurfaceActive = isActiveSurface,
                        dynamicColor = dynamicColor,
                        onSeekTo = onSeekTo,
                        modifier = Modifier
                            .fillMaxWidth()
                            .fillMaxHeight(0.85f)
                    )
                } else {
                    AlbumArtHero(
                        track = track,
                        isPlaying = isPlaying,
                        dynamicColor = dynamicColor,
                        cornerRadius = artCornerRadius,
                        onSwipePrev = onPlayPrev,
                        onSwipeNext = onPlayNext,
                        sheetProgressProvider = sheetProgressProvider,
                        onArtCoordinatesChanged = onHeroArtCoordinatesChanged,
                        modifier = Modifier.fillMaxHeight(0.85f)
                    )
                }
            }
        }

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
                isSurfaceActive = isActiveSurface,
                onOpenSignalPath = onOpenSignalPath,
                onOpenVolumeModal = onOpenVolumeModal,
                onOpenPeq = onOpenPeq,
                onOpenTrackDetails = onOpenTrackDetails,
                sheetProgressProvider = sheetProgressProvider,
                onHeroMetaCoordinatesChanged = onHeroMetaCoordinatesChanged
            )
        }
    }
}
