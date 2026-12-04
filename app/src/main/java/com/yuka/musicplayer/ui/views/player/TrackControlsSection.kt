package com.yuka.musicplayer.ui.views.player

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import com.yuka.musicplayer.model.RepeatMode
import com.yuka.musicplayer.model.TrackInfo
import com.yuka.musicplayer.ui.components.AudioQualityBadge
import com.yuka.musicplayer.ui.components.glyphs.GlyphEqualizer
import com.yuka.musicplayer.ui.components.glyphs.GlyphInfo
import com.yuka.musicplayer.ui.components.glyphs.GlyphLyrics
import com.yuka.musicplayer.ui.components.glyphs.GlyphQueue
import com.yuka.musicplayer.ui.components.glyphs.TactileBox
import com.yuka.musicplayer.ui.dialogs.VolumeModalSheet
import com.yuka.musicplayer.ui.theme.OtoMonoFont
import com.yuka.musicplayer.ui.theme.m3OnSurfaceVariant
import com.yuka.musicplayer.ui.theme.m3SurfaceContainer
import com.yuka.musicplayer.ui.theme.resolveOnAccentColor
import kotlinx.coroutines.launch
import java.io.File

private val UtilityButtonShape = RoundedCornerShape(25.dp)

@Composable
internal fun NowPlayingMetadataHeaderRow(
    track: TrackInfo,
    metrics: NowPlayingControlMetrics,
    dynamicColor: Color,
    isSurfaceActive: Boolean,
    sheetProgressProvider: () -> Float,
    onHeroMetaCoordinatesChanged: ((LayoutCoordinates, Float, Float, Boolean) -> Unit)?,
    onOpenTrackDetails: ((File) -> Unit)?,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        NowPlayingMetadataBlock(
            track = track,
            centered = false,
            titleFontSize = metrics.titleFontSizeSp.sp,
            artistFontSize = metrics.artistFontSizeSp.sp,
            isSurfaceActive = isSurfaceActive,
            sheetProgressProvider = sheetProgressProvider,
            onHeroMetaCoordinatesChanged = onHeroMetaCoordinatesChanged,
            modifier = Modifier.weight(1f)
        )

        if (onOpenTrackDetails != null) {
            TactileBox(
                onClick = { onOpenTrackDetails(track.file) },
                pressedScale = 0.88f,
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(dynamicColor.copy(alpha = 0.16f))
            ) {
                GlyphInfo(
                    color = dynamicColor,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
internal fun TrackControlsSection(
    track: TrackInfo,
    playbackPosition: Double = 0.0,
    isPlaying: Boolean,
    currentVolume: Float,
    isShuffleEnabled: Boolean,
    repeatMode: RepeatMode,
    priorityQueueSize: Int,
    isHardwareVolumeActive: Boolean,
    isHardwareVolumeSupported: Boolean = false,
    isHardwareVolumeEnabled: Boolean = false,
    onToggleHardwareVolume: ((Boolean) -> Unit)? = null,
    dynamicColor: Color,
    showLyrics: Boolean = false,
    onToggleLyrics: () -> Unit = {},
    positionProvider: () -> Double = { playbackPosition },
    onTogglePlay: () -> Unit,
    onVolumeChange: (Float) -> Unit,
    onPlayNext: () -> Unit,
    onPlayPrev: () -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onOpenQueue: () -> Unit,
    onSeekTo: (Double) -> Unit,
    outputSampleRate: Int = 0,
    isDacConnected: Boolean = false,
    isPeqActive: Boolean = false,
    isCompressorActive: Boolean = false,
    isBitPerfectDirectPass: Boolean = false,
    isSampleRateUnverified: Boolean = false,
    isDeviceWedged: Boolean = false,
    isHardwareVolumeLockedBySystem: Boolean = false,
    precomputedBadgeState: TrackSignalBadgeState? = null,
    isSurfaceActive: Boolean = true,
    onOpenSignalPath: () -> Unit = {},
    onOpenVolumeModal: (() -> Unit)? = null,
    onOpenPeq: (() -> Unit)? = null,
    onOpenTrackDetails: ((File) -> Unit)? = null,
    sheetProgressProvider: () -> Float = { 1f },
    onHeroMetaCoordinatesChanged: ((LayoutCoordinates, Float, Float, Boolean) -> Unit)? = null,
    showMetadataRow: Boolean = true,
    sectionSpacingDpOverride: Float? = null,
    modifier: Modifier = Modifier
) {
    var showLocalVolumeModal by remember { mutableStateOf(false) }
    val openVolumeModal: () -> Unit = {
        if (onOpenVolumeModal != null) {
            onOpenVolumeModal()
        } else {
            showLocalVolumeModal = true
        }
    }
    val volumePulseAnim = remember { Animatable(0f) }
    val volumeScope = rememberCoroutineScope()
    val triggerVolumePulse: (Float) -> Unit = { direction ->
        volumeScope.launch {
            volumePulseAnim.snapTo(direction)
            volumePulseAnim.animateTo(
                targetValue = 0f,
                animationSpec = spring(dampingRatio = 0.45f, stiffness = 520f)
            )
        }
    }
    val animatedVolumeFill by animateFloatAsState(
        targetValue = currentVolume.coerceIn(0f, 1f),
        animationSpec = spring(dampingRatio = 0.80f, stiffness = 600f),
        label = "animatedVolumeFill"
    )

    val badgeState = precomputedBadgeState ?: rememberTrackSignalBadgeState(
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

    val metrics = remember { NowPlayingLayoutMetrics.controlMetrics() }
    val isAnyDspActive = isPeqActive || isCompressorActive
    val bottomButtonSize = metrics.bottomRowHeightDp.dp
    val bottomGlyphSize = metrics.utilityIconDp.dp
    val onAccent = resolveOnAccentColor(dynamicColor)

    val effectiveSectionSpacingDp = sectionSpacingDpOverride ?: metrics.sectionSpacingDp

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(effectiveSectionSpacingDp.dp)
    ) {
        if (showMetadataRow) {
            NowPlayingMetadataHeaderRow(
                track = track,
                metrics = metrics,
                dynamicColor = dynamicColor,
                isSurfaceActive = isSurfaceActive,
                sheetProgressProvider = sheetProgressProvider,
                onHeroMetaCoordinatesChanged = onHeroMetaCoordinatesChanged,
                onOpenTrackDetails = onOpenTrackDetails
            )
        }

        PrecisionScrubber(
            durationSeconds = track.durationSeconds,
            isPlaying = isPlaying,
            dynamicColor = dynamicColor,
            onSeekTo = onSeekTo,
            trackKey = track.file.absolutePath,
            positionProvider = positionProvider,
            isSurfaceActive = isSurfaceActive,
            inlineSideTimestamps = false,
            trackStrokeDp = 4f,
            useVerticalThumb = false,
            centerBadgeSlot = {
                AudioQualityBadge(
                    badgeModel = badgeState.qualityBadgeModel,
                    signalPathStatus = badgeState.signalPathStatus,
                    onClick = onOpenSignalPath
                )
            },
            modifier = Modifier.fillMaxWidth()
        )

        NowPlayingTransportRow(
            isPlaying = isPlaying,
            isShuffleEnabled = isShuffleEnabled,
            repeatMode = repeatMode,
            dynamicColor = dynamicColor,
            metrics = metrics,
            onToggleShuffle = onToggleShuffle,
            onPlayPrev = onPlayPrev,
            onTogglePlay = onTogglePlay,
            onPlayNext = onPlayNext,
            onCycleRepeat = onCycleRepeat
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            NowPlayingVolumeCapsule(
                currentVolume = currentVolume,
                dynamicColor = dynamicColor,
                animatedVolumeFill = animatedVolumeFill,
                volumePulseAnim = volumePulseAnim,
                metrics = metrics,
                onVolumeChange = onVolumeChange,
                triggerVolumePulse = triggerVolumePulse,
                onOpenVolumeModal = openVolumeModal,
                modifier = Modifier.weight(1f)
            )

            TactileBox(
                onClick = onToggleLyrics,
                pressedScale = 0.90f,
                modifier = Modifier
                    .size(bottomButtonSize)
                    .clip(UtilityButtonShape)
                    .background(if (showLyrics) dynamicColor.copy(alpha = 0.25f) else m3SurfaceContainer())
            ) {
                GlyphLyrics(
                    color = if (showLyrics) dynamicColor else m3OnSurfaceVariant(),
                    modifier = Modifier.size(bottomGlyphSize),
                    filled = showLyrics
                )
            }

            if (onOpenPeq != null) {
                TactileBox(
                    onClick = onOpenPeq,
                    pressedScale = 0.90f,
                    modifier = Modifier
                        .size(bottomButtonSize)
                        .clip(UtilityButtonShape)
                        .background(if (isAnyDspActive) dynamicColor.copy(alpha = 0.25f) else m3SurfaceContainer())
                ) {
                    GlyphEqualizer(
                        color = if (isAnyDspActive) dynamicColor else m3OnSurfaceVariant(),
                        modifier = Modifier.size(bottomGlyphSize)
                    )
                }
            }

            Box(modifier = Modifier.size(bottomButtonSize)) {
                TactileBox(
                    onClick = onOpenQueue,
                    pressedScale = 0.90f,
                    modifier = Modifier
                        .size(bottomButtonSize)
                        .clip(UtilityButtonShape)
                        .background(m3SurfaceContainer())
                ) {
                    GlyphQueue(
                        color = dynamicColor,
                        modifier = Modifier.size(bottomGlyphSize)
                    )
                }
                if (priorityQueueSize > 0) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(5.dp)
                            .size(15.dp)
                            .clip(CircleShape)
                            .background(dynamicColor),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = priorityQueueSize.coerceAtMost(99).toString(),
                            color = onAccent,
                            fontFamily = OtoMonoFont,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }

    if (onOpenVolumeModal == null) {
        VolumeModalSheet(
            visible = showLocalVolumeModal,
            currentVolume = currentVolume,
            isHardwareVolumeActive = isHardwareVolumeActive,
            isHardwareVolumeSupported = isHardwareVolumeSupported,
            isHardwareVolumeEnabled = isHardwareVolumeEnabled,
            onToggleHardwareVolume = onToggleHardwareVolume,
            onVolumeChange = onVolumeChange,
            onDismissRequest = { showLocalVolumeModal = false }
        )
    }
}
