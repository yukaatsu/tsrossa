package com.yuka.musicplayer.ui.views.player

import android.content.res.Configuration
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yuka.musicplayer.model.RepeatMode
import com.yuka.musicplayer.model.TrackInfo
import com.yuka.musicplayer.ui.app.OtoSheetChoreography
import com.yuka.musicplayer.ui.components.glyphs.GlyphMusicNote
import com.yuka.musicplayer.ui.state.rememberTrackLyricsState
import com.yuka.musicplayer.ui.theme.LocalAccentColor
import com.yuka.musicplayer.ui.theme.ModernSansFont
import com.yuka.musicplayer.ui.theme.OtoMotion
import com.yuka.musicplayer.ui.theme.m3OnSurfaceVariant
import com.yuka.musicplayer.ui.theme.m3SubtleFill
import com.yuka.musicplayer.ui.views.player.NowPlayingLayoutMetrics
import java.io.File

/**
 * Unified tsrossa Now Playing screen combining the clean fixed layout with DAC telemetry header and fullscreen lyrics.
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
    onQueueDragEnd: ((fraction: Float, velocityY: Float, shouldOpen: Boolean) -> Unit)? = null,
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
    onOpenTrackDetails: ((File) -> Unit)? = null,
    onOpenTrackOptions: ((File) -> Unit)? = null,
    isActiveSurface: Boolean = true,
    isColdStartExpand: Boolean = false,
    fallbackBackdropBitmap: androidx.compose.ui.graphics.ImageBitmap? = null,
    showLyrics: Boolean? = null,
    onShowLyricsChange: ((Boolean) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val dynamicColor by animateColorAsState(
        targetValue = LocalAccentColor.current,
        animationSpec = tween(durationMillis = OtoMotion.MicroEnterMs, easing = OtoMotion.StandardEmphasized),
        label = "trackViewLocalAccent"
    )
    val scrollState = rememberScrollState()
    val configuration = LocalConfiguration.current
    val density = LocalDensity.current
    val screenHeightPx = with(density) { configuration.screenHeightDp.dp.toPx() }
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

    val currentSheetProgressProvider by rememberUpdatedState(sheetProgressProvider)
    val effectiveChildProgressProvider: () -> Float = remember(isColdStartExpand) {
        if (isColdStartExpand) ({ 1f }) else ({ currentSheetProgressProvider() })
    }
    val currentOnHeroArtCoordinatesChanged by rememberUpdatedState(onHeroArtCoordinatesChanged)
    val currentOnHeroMetaCoordinatesChanged by rememberUpdatedState(onHeroMetaCoordinatesChanged)

    var internalShowLyrics by remember { mutableStateOf(false) }
    val activeShowLyrics = showLyrics ?: internalShowLyrics
    val setShowLyrics: (Boolean) -> Unit = { next ->
        internalShowLyrics = next
        onShowLyricsChange?.invoke(next)
    }
    val lyricsState = rememberTrackLyricsState(
        trackFile = track?.file,
        showLyrics = activeShowLyrics
    )

    Box(
        modifier = modifier.fillMaxSize()
    ) {
        NowPlayingBackdrop(
            track = track,
            sheetProgressProvider = effectiveChildProgressProvider,
            fallbackBackdropBitmap = fallbackBackdropBitmap
        )

        NowPlayingGestureOverlay(
            screenHeightPx = screenHeightPx,
            sheetProgressProvider = currentSheetProgressProvider,
            onQueueDragFractionChanged = onQueueDragFractionChanged,
            onQueueDragEnd = onQueueDragEnd,
            onSheetVerticalDragDelta = onSheetVerticalDragDelta,
            onSheetVerticalDragEnd = onSheetVerticalDragEnd,
            onSheetVerticalDragCancel = onSheetVerticalDragCancel,
            onCollapse = onCollapse,
            onOpenQueue = onOpenQueue
        ) {
            val topBarHorizontalPad = if (isLandscape) 16.dp else 24.dp
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        alpha = if (isColdStartExpand) 1f else OtoSheetChoreography.computeNowPlayingChromeAlpha(currentSheetProgressProvider())
                    }
                    .padding(vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                NowPlayingTopBar(
                    controlsHorizontalPad = topBarHorizontalPad,
                    connectedDacName = connectedDacName,
                    isDacConnected = isDacConnected,
                    isBitPerfectDirectPass = isBitPerfectDirectPass,
                    isDeviceWedged = isDeviceWedged,
                    dynamicColor = dynamicColor,
                    hasTrack = track != null,
                    onCollapse = onCollapse,
                    onOpenSignalPath = onOpenSignalPath,
                    onLongPressDacWarmup = onLongPressDacWarmup,
                    onOpenMenu = {
                        track?.file?.let { (onOpenTrackOptions ?: onOpenTrackDetails)?.invoke(it) }
                    }
                )

                if (track == null) {
                    EmptyTrackPlaceholder(dynamicColor = dynamicColor)
                } else {
                    val heroArtSpec = remember(configuration.screenWidthDp, configuration.screenHeightDp) {
                        NowPlayingLayoutMetrics.computeHeroArtSpec(
                            screenWidthDp = configuration.screenWidthDp.toFloat(),
                            screenHeightDp = configuration.screenHeightDp.toFloat()
                        )
                    }
                    val artCornerRadius = heroArtSpec.cornerRadiusDp.dp
                    val stageHorizontalPad = if (isLandscape) 16.dp else heroArtSpec.horizontalPaddingDp.dp

                    if (isLandscape) {
                        NowPlayingLandscapeStage(
                            track = track,
                            parsedLyrics = lyricsState.parsedLyrics,
                            isLyricsLoading = lyricsState.isLoading,
                            showLyrics = activeShowLyrics,
                            onToggleLyrics = { setShowLyrics(!activeShowLyrics) },
                            positionProvider = positionProvider,
                            isPlaying = isPlaying,
                            artCornerRadius = artCornerRadius,
                            controlsHorizontalPad = stageHorizontalPad,
                            scrollState = scrollState,
                            currentVolume = currentVolume,
                            isShuffleEnabled = isShuffleEnabled,
                            repeatMode = repeatMode,
                            priorityQueueSize = priorityQueueSize,
                            outputSampleRate = outputSampleRate,
                            isDacConnected = isDacConnected,
                            isPeqActive = isPeqActive,
                            isCompressorActive = isCompressorActive,
                            isBitPerfectDirectPass = isBitPerfectDirectPass,
                            isSampleRateUnverified = isSampleRateUnverified,
                            isDeviceWedged = isDeviceWedged,
                            isHardwareVolumeActive = isHardwareVolumeActive,
                            isHardwareVolumeSupported = isHardwareVolumeSupported,
                            isHardwareVolumeEnabled = isHardwareVolumeEnabled,
                            isHardwareVolumeLockedBySystem = isHardwareVolumeLockedBySystem,
                            isActiveSurface = isActiveSurface,
                            dynamicColor = dynamicColor,
                            onToggleHardwareVolume = onToggleHardwareVolume,
                            onTogglePlay = onTogglePlay,
                            onVolumeChange = onVolumeChange,
                            onPlayNext = onPlayNext,
                            onPlayPrev = onPlayPrev,
                            onToggleShuffle = onToggleShuffle,
                            onCycleRepeat = onCycleRepeat,
                            onOpenQueue = onOpenQueue,
                            onSeekTo = onSeekTo,
                            onOpenSignalPath = onOpenSignalPath,
                            onOpenVolumeModal = onOpenVolumeModal,
                            onOpenPeq = onOpenPeq,
                            onOpenTrackDetails = onOpenTrackDetails,
                            sheetProgressProvider = effectiveChildProgressProvider,
                            onHeroArtCoordinatesChanged = currentOnHeroArtCoordinatesChanged,
                            onHeroMetaCoordinatesChanged = currentOnHeroMetaCoordinatesChanged
                        )
                    } else {
                        NowPlayingPortraitStage(
                            track = track,
                            parsedLyrics = lyricsState.parsedLyrics,
                            isLyricsLoading = lyricsState.isLoading,
                            showLyrics = activeShowLyrics,
                            onToggleLyrics = { setShowLyrics(!activeShowLyrics) },
                            heroArtSpec = heroArtSpec,
                            artCornerRadius = artCornerRadius,
                            controlsHorizontalPad = stageHorizontalPad,
                            positionProvider = positionProvider,
                            isPlaying = isPlaying,
                            currentVolume = currentVolume,
                            isShuffleEnabled = isShuffleEnabled,
                            repeatMode = repeatMode,
                            priorityQueueSize = priorityQueueSize,
                            outputSampleRate = outputSampleRate,
                            isDacConnected = isDacConnected,
                            isPeqActive = isPeqActive,
                            isCompressorActive = isCompressorActive,
                            isBitPerfectDirectPass = isBitPerfectDirectPass,
                            isSampleRateUnverified = isSampleRateUnverified,
                            isDeviceWedged = isDeviceWedged,
                            isHardwareVolumeActive = isHardwareVolumeActive,
                            isHardwareVolumeSupported = isHardwareVolumeSupported,
                            isHardwareVolumeEnabled = isHardwareVolumeEnabled,
                            isHardwareVolumeLockedBySystem = isHardwareVolumeLockedBySystem,
                            isActiveSurface = isActiveSurface,
                            dynamicColor = dynamicColor,
                            onToggleHardwareVolume = onToggleHardwareVolume,
                            onTogglePlay = onTogglePlay,
                            onVolumeChange = onVolumeChange,
                            onPlayNext = onPlayNext,
                            onPlayPrev = onPlayPrev,
                            onToggleShuffle = onToggleShuffle,
                            onCycleRepeat = onCycleRepeat,
                            onOpenQueue = onOpenQueue,
                            onSeekTo = onSeekTo,
                            onOpenSignalPath = onOpenSignalPath,
                            onOpenVolumeModal = onOpenVolumeModal,
                            onOpenPeq = onOpenPeq,
                            onOpenTrackDetails = onOpenTrackDetails,
                            sheetProgressProvider = effectiveChildProgressProvider,
                            onSheetVerticalDragDelta = onSheetVerticalDragDelta,
                            onSheetVerticalDragEnd = onSheetVerticalDragEnd,
                            onHeroArtCoordinatesChanged = currentOnHeroArtCoordinatesChanged,
                            onHeroMetaCoordinatesChanged = currentOnHeroMetaCoordinatesChanged,
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyTrackPlaceholder(dynamicColor: androidx.compose.ui.graphics.Color) {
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
}
