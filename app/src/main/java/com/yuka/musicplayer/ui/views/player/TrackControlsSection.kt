package com.yuka.musicplayer.ui.views

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yuka.musicplayer.audio.AudioEngine
import com.yuka.musicplayer.model.RepeatMode
import com.yuka.musicplayer.model.TrackInfo
import com.yuka.musicplayer.ui.components.*
import com.yuka.musicplayer.ui.diagnostics.AudioQualityBadgeModel
import com.yuka.musicplayer.ui.diagnostics.SignalPathStatus
import com.yuka.musicplayer.ui.diagnostics.classifyAudioQualityBadge
import com.yuka.musicplayer.ui.diagnostics.evaluateSampleRateTransmission
import com.yuka.musicplayer.ui.diagnostics.resolveSignalPathStatus
import com.yuka.musicplayer.ui.dialogs.VolumeModalSheet
import com.yuka.musicplayer.ui.theme.LocalIsDarkTheme
import com.yuka.musicplayer.ui.theme.LocalNowPlayingStyle
import com.yuka.musicplayer.ui.theme.NowPlayingStyle
import com.yuka.musicplayer.ui.theme.OtoBodyFont
import com.yuka.musicplayer.ui.theme.OtoMonoFont
import com.yuka.musicplayer.ui.theme.OtoMotion
import com.yuka.musicplayer.ui.theme.m3OnSurface
import com.yuka.musicplayer.ui.theme.m3OnSurfaceVariant
import com.yuka.musicplayer.ui.theme.m3SubtleFill
import com.yuka.musicplayer.ui.theme.m3SurfaceContainerHigh
import com.yuka.musicplayer.ui.theme.m3SurfaceContainerLow
import com.yuka.musicplayer.ui.theme.resolveOnAccentColor
import com.yuka.musicplayer.ui.views.player.NowPlayingControlMetrics
import com.yuka.musicplayer.ui.views.player.NowPlayingDockStyle
import com.yuka.musicplayer.ui.views.player.NowPlayingLayoutMetrics
import com.yuka.musicplayer.ui.views.player.NowPlayingTransportStyle
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale
import kotlin.math.roundToInt

@Immutable
internal data class TrackSignalBadgeState(
    val qualityBadgeModel: AudioQualityBadgeModel,
    val signalPathStatus: SignalPathStatus,
    val compactSpecLabel: String
)

@Composable
internal fun rememberTrackSignalBadgeState(
    track: TrackInfo,
    isPlaying: Boolean,
    outputSampleRate: Int,
    isDacConnected: Boolean,
    isHardwareVolumeActive: Boolean,
    isBitPerfectDirectPass: Boolean,
    isSampleRateUnverified: Boolean,
    isDeviceWedged: Boolean,
    isHardwareVolumeLockedBySystem: Boolean
): TrackSignalBadgeState {
    val qualityBadgeModel = remember(
        track.codec,
        track.bitDepth,
        track.sampleRateHz,
        track.isMqa,
        track.isFloatPcm
    ) {
        classifyAudioQualityBadge(
            codec = track.codec,
            bitDepth = track.bitDepth,
            sampleRateHz = track.sampleRateHz,
            isMqa = track.isMqa,
            isFloatPcm = track.isFloatPcm
        )
    }
    val sampleRateState = remember(isPlaying, track.sampleRateHz, outputSampleRate, isSampleRateUnverified) {
        evaluateSampleRateTransmission(
            isPlaying = isPlaying,
            sourceSampleRate = track.sampleRateHz,
            outputSampleRate = outputSampleRate,
            isSampleRateUnverified = isSampleRateUnverified
        )
    }
    val signalPathStatus = remember(
        isDacConnected,
        isPlaying,
        isBitPerfectDirectPass,
        isHardwareVolumeActive,
        sampleRateState,
        isDeviceWedged,
        isHardwareVolumeLockedBySystem
    ) {
        resolveSignalPathStatus(
            isDacConnected = isDacConnected,
            isPlaying = isPlaying,
            isBitPerfectDirectPass = isBitPerfectDirectPass,
            isHardwareVolumeActive = isHardwareVolumeActive,
            sampleRateState = sampleRateState,
            isDeviceWedged = isDeviceWedged,
            isHardwareVolumeLockedBySystem = isHardwareVolumeLockedBySystem
        )
    }
    val compactSpecLabel = remember(track.codec, track.bitDepth, track.sampleRateHz) {
        val codecName = track.codec.uppercase(Locale.US).ifBlank { "PCM" }
        val khzStr = if (track.sampleRateHz > 0) {
            val khz = track.sampleRateHz / 1000.0
            if (khz % 1.0 == 0.0) "${khz.toInt()} kHz" else String.format(Locale.US, "%.1f kHz", khz)
        } else {
            ""
        }
        val bitStr = if (track.bitDepth > 0) "${track.bitDepth}-bit" else ""
        listOf(codecName, bitStr, khzStr).filter { it.isNotEmpty() }.joinToString(" • ")
    }
    return remember(qualityBadgeModel, signalPathStatus, compactSpecLabel) {
        TrackSignalBadgeState(
            qualityBadgeModel = qualityBadgeModel,
            signalPathStatus = signalPathStatus,
            compactSpecLabel = compactSpecLabel
        )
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
    isSurfaceActive: Boolean = true,
    onOpenSignalPath: () -> Unit = {},
    onOpenVolumeModal: (() -> Unit)? = null,
    onOpenPeq: (() -> Unit)? = null,
    onOpenTrackDetails: ((File) -> Unit)? = null,
    sheetProgressProvider: () -> Float = { 1f },
    onHeroMetaCoordinatesChanged: ((LayoutCoordinates, Float, Float, Boolean) -> Unit)? = null,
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

    val badgeState = rememberTrackSignalBadgeState(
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

    val nowPlayingStyle = LocalNowPlayingStyle.current
    val isDarkTheme = LocalIsDarkTheme.current
    val isAnyDspActive = isPeqActive || isCompressorActive
    val openTrackDetailsAction: () -> Unit = { onOpenTrackDetails?.invoke(track.file) }

    AnimatedContent(
        targetState = nowPlayingStyle,
        transitionSpec = {
            (fadeIn(animationSpec = tween(durationMillis = 220, easing = OtoMotion.StandardEmphasized))
                .togetherWith(fadeOut(animationSpec = tween(durationMillis = 160))))
                .using(null)
        },
        label = "nowPlayingControlsThemeTransition",
        modifier = modifier.fillMaxWidth()
    ) { activeStyle ->
        val metrics = remember(activeStyle) {
            NowPlayingLayoutMetrics.controlMetricsFor(activeStyle)
        }
        val infoAction: (() -> Unit)? = if (onOpenTrackDetails != null) openTrackDetailsAction else null

        when (activeStyle) {
            NowPlayingStyle.EDITORIAL_BLUR -> {
                // Theme 1 — Oto Studio (Oto Music / Apple Music):
                // Side-by-side Metadata (Left) + Hi-Res Quality Pill (Right), Thick Studio Seekbar with inline spec,
                // Frameless Studio Transport (68dp Squircle FAB), Full-width Studio Volume, and 4 Labeled Footer Chips
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(metrics.sectionSpacingDp.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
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

                        AudioQualityBadge(
                            badgeModel = badgeState.qualityBadgeModel,
                            signalPathStatus = badgeState.signalPathStatus,
                            onClick = onOpenSignalPath
                        )
                    }

                    IsolatedPrecisionScrubber(
                        positionProvider = positionProvider,
                        durationSeconds = track.durationSeconds,
                        isPlaying = isPlaying,
                        dynamicColor = dynamicColor,
                        onSeekTo = onSeekTo,
                        trackKey = track.file.absolutePath,
                        isSurfaceActive = isSurfaceActive,
                        inlineSideTimestamps = false,
                        trackStrokeDp = 5.5f,
                        useVerticalThumb = false,
                        centerBadgeSlot = {
                            if (badgeState.compactSpecLabel.isNotEmpty()) {
                                Text(
                                    text = badgeState.compactSpecLabel,
                                    color = m3OnSurfaceVariant().copy(alpha = 0.72f),
                                    fontFamily = OtoMonoFont,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )

                    NowPlayingTransportRow(
                        isPlaying = isPlaying,
                        isShuffleEnabled = isShuffleEnabled,
                        repeatMode = repeatMode,
                        dynamicColor = dynamicColor,
                        isDarkTheme = isDarkTheme,
                        metrics = metrics,
                        onToggleShuffle = onToggleShuffle,
                        onPlayPrev = onPlayPrev,
                        onTogglePlay = onTogglePlay,
                        onPlayNext = onPlayNext,
                        onCycleRepeat = onCycleRepeat
                    )

                    NowPlayingVolumeCapsule(
                        currentVolume = currentVolume,
                        dynamicColor = dynamicColor,
                        animatedVolumeFill = animatedVolumeFill,
                        volumePulseAnim = volumePulseAnim,
                        metrics = metrics,
                        style = activeStyle,
                        embedded = false,
                        onVolumeChange = onVolumeChange,
                        triggerVolumePulse = triggerVolumePulse,
                        onOpenVolumeModal = openVolumeModal,
                        modifier = Modifier.fillMaxWidth()
                    )

                    NowPlayingActionDock(
                        metrics = metrics,
                        showLyrics = showLyrics,
                        isAnyDspActive = isAnyDspActive,
                        priorityQueueSize = priorityQueueSize,
                        dynamicColor = dynamicColor,
                        onToggleLyrics = onToggleLyrics,
                        onOpenPeq = onOpenPeq,
                        onOpenInfo = infoAction,
                        onOpenQueue = onOpenQueue
                    )
                }
            }

            NowPlayingStyle.MIST -> {
                // Theme 2 — Poweramp Pro (Poweramp v3 Audiophile Deck):
                // Clears overlapping bottom-center Hi-Res badge -> Centered Title + Spec -> Inline Poweramp Scrubber ->
                // Ring-Bordered 72dp Mega Circle Play + Wide Skip Capsules -> dBFS Rocker Bar -> 4 Glass Console Pads with LED dots
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(metrics.sectionSpacingDp.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Spacer(modifier = Modifier.height(6.dp))

                    NowPlayingMetadataBlock(
                        track = track,
                        centered = true,
                        titleFontSize = metrics.titleFontSizeSp.sp,
                        artistFontSize = metrics.artistFontSizeSp.sp,
                        specSuffix = badgeState.compactSpecLabel.takeIf { it.isNotEmpty() },
                        isSurfaceActive = isSurfaceActive,
                        sheetProgressProvider = sheetProgressProvider,
                        onHeroMetaCoordinatesChanged = onHeroMetaCoordinatesChanged,
                        modifier = Modifier.fillMaxWidth()
                    )

                    IsolatedPrecisionScrubber(
                        positionProvider = positionProvider,
                        durationSeconds = track.durationSeconds,
                        isPlaying = isPlaying,
                        dynamicColor = dynamicColor,
                        onSeekTo = onSeekTo,
                        trackKey = track.file.absolutePath,
                        isSurfaceActive = isSurfaceActive,
                        inlineSideTimestamps = true,
                        trackStrokeDp = 4.5f,
                        useVerticalThumb = false,
                        centerBadgeSlot = null,
                        modifier = Modifier.fillMaxWidth()
                    )

                    NowPlayingTransportRow(
                        isPlaying = isPlaying,
                        isShuffleEnabled = isShuffleEnabled,
                        repeatMode = repeatMode,
                        dynamicColor = dynamicColor,
                        isDarkTheme = isDarkTheme,
                        metrics = metrics,
                        onToggleShuffle = onToggleShuffle,
                        onPlayPrev = onPlayPrev,
                        onTogglePlay = onTogglePlay,
                        onPlayNext = onPlayNext,
                        onCycleRepeat = onCycleRepeat
                    )

                    NowPlayingVolumeCapsule(
                        currentVolume = currentVolume,
                        dynamicColor = dynamicColor,
                        animatedVolumeFill = animatedVolumeFill,
                        volumePulseAnim = volumePulseAnim,
                        metrics = metrics,
                        style = activeStyle,
                        embedded = false,
                        onVolumeChange = onVolumeChange,
                        triggerVolumePulse = triggerVolumePulse,
                        onOpenVolumeModal = openVolumeModal,
                        modifier = Modifier.fillMaxWidth()
                    )

                    NowPlayingActionDock(
                        metrics = metrics,
                        showLyrics = showLyrics,
                        isAnyDspActive = isAnyDspActive,
                        priorityQueueSize = priorityQueueSize,
                        dynamicColor = dynamicColor,
                        onToggleLyrics = onToggleLyrics,
                        onOpenPeq = onOpenPeq,
                        onOpenInfo = infoAction,
                        onOpenQueue = onOpenQueue
                    )
                }
            }

            NowPlayingStyle.MATERIAL_YOU -> {
                // Theme 3 — Lark M3E (Lark Audio + Material 3 Expressive):
                // Mid-screen Utility Ribbon sits directly under Artwork in TrackView.
                // Here lives the Single Elevated Bottom Expressive Control Deck Card uniting Metadata + Compact Spec +
                // Thick M3E Scrubber (vertical pill thumb) + Giant 114x56dp Stadium Play + Integrated Volume Bar.
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(28.dp))
                        .background(m3SurfaceContainerHigh())
                        .border(
                            width = 1.dp,
                            color = m3OnSurface().copy(alpha = if (isDarkTheme) 0.08f else 0.07f),
                            shape = RoundedCornerShape(28.dp)
                        )
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(metrics.sectionSpacingDp.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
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

                        if (badgeState.compactSpecLabel.isNotEmpty()) {
                            TactileBox(
                                onClick = onOpenSignalPath,
                                pressedScale = 0.94f,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(dynamicColor.copy(alpha = 0.14f))
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = if (track.sampleRateHz > 0) "${track.sampleRateHz / 1000}k" else track.codec.uppercase(Locale.US),
                                    color = dynamicColor,
                                    fontFamily = OtoMonoFont,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    IsolatedPrecisionScrubber(
                        positionProvider = positionProvider,
                        durationSeconds = track.durationSeconds,
                        isPlaying = isPlaying,
                        dynamicColor = dynamicColor,
                        onSeekTo = onSeekTo,
                        trackKey = track.file.absolutePath,
                        isSurfaceActive = isSurfaceActive,
                        inlineSideTimestamps = false,
                        trackStrokeDp = 6.5f,
                        useVerticalThumb = true,
                        centerBadgeSlot = null,
                        modifier = Modifier.fillMaxWidth()
                    )

                    NowPlayingTransportRow(
                        isPlaying = isPlaying,
                        isShuffleEnabled = isShuffleEnabled,
                        repeatMode = repeatMode,
                        dynamicColor = dynamicColor,
                        isDarkTheme = isDarkTheme,
                        metrics = metrics,
                        onToggleShuffle = onToggleShuffle,
                        onPlayPrev = onPlayPrev,
                        onTogglePlay = onTogglePlay,
                        onPlayNext = onPlayNext,
                        onCycleRepeat = onCycleRepeat
                    )

                    NowPlayingVolumeCapsule(
                        currentVolume = currentVolume,
                        dynamicColor = dynamicColor,
                        animatedVolumeFill = animatedVolumeFill,
                        volumePulseAnim = volumePulseAnim,
                        metrics = metrics,
                        style = activeStyle,
                        embedded = true,
                        onVolumeChange = onVolumeChange,
                        triggerVolumePulse = triggerVolumePulse,
                        onOpenVolumeModal = openVolumeModal,
                        modifier = Modifier.fillMaxWidth()
                    )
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

@Composable
private fun NowPlayingMetadataBlock(
    track: TrackInfo,
    centered: Boolean,
    titleFontSize: TextUnit,
    artistFontSize: TextUnit = 15.sp,
    specSuffix: String? = null,
    isSurfaceActive: Boolean = true,
    sheetProgressProvider: () -> Float = { 1f },
    onHeroMetaCoordinatesChanged: ((LayoutCoordinates, Float, Float, Boolean) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val alignment = if (centered) Alignment.CenterHorizontally else Alignment.Start
    val textAlign = if (centered) TextAlign.Center else TextAlign.Start

    Column(
        horizontalAlignment = alignment,
        modifier = modifier
            .padding(horizontal = 2.dp)
            .onGloballyPositioned { coords ->
                if (coords.isAttached) {
                    onHeroMetaCoordinatesChanged?.invoke(
                        coords,
                        titleFontSize.value,
                        artistFontSize.value,
                        centered
                    )
                }
            }
            .graphicsLayer {
                val p = sheetProgressProvider()
                alpha = if (p < 0.9995f) 0f else 1f
            }
    ) {
        OtoFallingLetterTitle(
            text = track.title,
            color = m3OnSurface(),
            fontSize = titleFontSize,
            textAlign = textAlign,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(3.dp))

        val baseArtist = if (track.album.isNotEmpty() && track.album != "Unknown Album") {
            "${track.artist}  •  ${track.album}"
        } else {
            track.artist
        }
        val artistText = if (!specSuffix.isNullOrBlank()) {
            "$baseArtist  •  $specSuffix"
        } else {
            baseArtist
        }

        AnimatedContent(
            targetState = artistText,
            transitionSpec = {
                (fadeIn(tween(OtoMotion.TextCrossfadeMs)) togetherWith fadeOut(tween(120))).using(null)
            },
            label = "trackArtistCrossfade"
        ) { animatedArtist ->
            @OptIn(ExperimentalFoundationApi::class)
            Text(
                text = animatedArtist,
                color = m3OnSurfaceVariant(),
                fontSize = artistFontSize,
                fontFamily = OtoBodyFont,
                fontWeight = FontWeight.Medium,
                textAlign = textAlign,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .fillMaxWidth()
                    .then(
                        if (isSurfaceActive) {
                            Modifier.basicMarquee(
                                iterations = Int.MAX_VALUE,
                                delayMillis = 1500,
                                velocity = 24.dp,
                                spacing = androidx.compose.foundation.MarqueeSpacing(36.dp)
                            )
                        } else {
                            Modifier
                        }
                    )
            )
        }
    }
}

@Composable
private fun NowPlayingTransportRow(
    isPlaying: Boolean,
    isShuffleEnabled: Boolean,
    repeatMode: RepeatMode,
    dynamicColor: Color,
    isDarkTheme: Boolean,
    metrics: NowPlayingControlMetrics,
    onToggleShuffle: () -> Unit,
    onPlayPrev: () -> Unit,
    onTogglePlay: () -> Unit,
    onPlayNext: () -> Unit,
    onCycleRepeat: () -> Unit
) {
    val transportScope = rememberCoroutineScope()
    val prevNudge = remember { Animatable(0f) }
    val nextNudge = remember { Animatable(0f) }
    val playHeroCorner by animateDpAsState(
        targetValue = if (isPlaying) metrics.playCornerPlayingDp.dp else metrics.playCornerPausedDp.dp,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 420f),
        label = "playHeroCornerMorph"
    )
    val onAccent = resolveOnAccentColor(dynamicColor)

    val modeShape = when (metrics.transportStyle) {
        NowPlayingTransportStyle.MATERIAL_EXPRESSIVE_TILES -> RoundedCornerShape(14.dp)
        else -> CircleShape
    }
    val modeIdleBg = when (metrics.transportStyle) {
        NowPlayingTransportStyle.MATERIAL_EXPRESSIVE_TILES -> m3SurfaceContainerLow()
        NowPlayingTransportStyle.MIST_POWERAMP_RING -> m3SubtleFill(0.10f)
        NowPlayingTransportStyle.EDITORIAL_FRAMELESS -> Color.Transparent
    }
    val skipModifierBase = when (metrics.transportStyle) {
        NowPlayingTransportStyle.EDITORIAL_FRAMELESS -> Modifier
            .size(width = metrics.skipWidthDp.dp, height = metrics.skipHeightDp.dp)
            .clip(CircleShape)
        NowPlayingTransportStyle.MIST_POWERAMP_RING -> Modifier
            .size(width = metrics.skipWidthDp.dp, height = metrics.skipHeightDp.dp)
            .clip(RoundedCornerShape(metrics.skipCornerDp.dp))
            .background(m3SubtleFill(0.16f))
            .border(0.75.dp, m3OnSurface().copy(alpha = 0.16f), RoundedCornerShape(metrics.skipCornerDp.dp))
        NowPlayingTransportStyle.MATERIAL_EXPRESSIVE_TILES -> Modifier
            .size(width = metrics.skipWidthDp.dp, height = metrics.skipHeightDp.dp)
            .clip(RoundedCornerShape(metrics.skipCornerDp.dp))
            .background(m3SurfaceContainerLow())
    }
    val playBgColor = when (metrics.transportStyle) {
        NowPlayingTransportStyle.EDITORIAL_FRAMELESS -> if (isDarkTheme) Color.White.copy(alpha = 0.95f) else Color(0xFF15161A)
        NowPlayingTransportStyle.MIST_POWERAMP_RING -> dynamicColor.copy(alpha = 0.92f)
        NowPlayingTransportStyle.MATERIAL_EXPRESSIVE_TILES -> dynamicColor
    }
    val playIconTint = when (metrics.transportStyle) {
        NowPlayingTransportStyle.EDITORIAL_FRAMELESS -> if (isDarkTheme) Color(0xFF111216) else Color.White
        else -> onAccent
    }
    val skipGlyphSize = metrics.skipIconDp.dp

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        TactileBox(
            onClick = onToggleShuffle,
            pressedScale = 0.88f,
            modifier = Modifier
                .size(metrics.modeButtonDp.dp)
                .clip(modeShape)
                .background(if (isShuffleEnabled) dynamicColor.copy(alpha = 0.22f) else modeIdleBg)
        ) {
            GlyphShuffle(
                color = if (isShuffleEnabled) dynamicColor else m3OnSurfaceVariant().copy(alpha = 0.74f),
                modifier = Modifier.size(metrics.modeIconDp.dp)
            )
        }

        TactileBox(
            onClick = {
                transportScope.launch {
                    prevNudge.animateTo(-5f, tween(durationMillis = 80))
                    prevNudge.animateTo(0f, spring(dampingRatio = 0.55f, stiffness = 520f))
                }
                onPlayPrev()
            },
            pressedScale = 0.88f,
            modifier = skipModifierBase
        ) {
            GlyphPrev(
                color = m3OnSurface(),
                modifier = Modifier
                    .size(skipGlyphSize)
                    .graphicsLayer { translationX = prevNudge.value.dp.toPx() }
            )
        }

        val playShape = RoundedCornerShape(playHeroCorner)
        TactileBox(
            onClick = onTogglePlay,
            pressedScale = 0.92f,
            modifier = Modifier
                .size(
                    width = metrics.playWidthDp.dp,
                    height = metrics.playHeightDp.dp
                )
                .then(
                    if (metrics.transportStyle == NowPlayingTransportStyle.MIST_POWERAMP_RING) {
                        Modifier
                            .border(2.dp, dynamicColor.copy(alpha = 0.45f), CircleShape)
                            .padding(4.dp)
                    } else {
                        Modifier
                    }
                )
                .clip(if (metrics.transportStyle == NowPlayingTransportStyle.MIST_POWERAMP_RING) CircleShape else playShape)
                .background(playBgColor)
        ) {
            AnimatedContent(
                targetState = isPlaying,
                transitionSpec = {
                    (fadeIn(animationSpec = tween(160)) + scaleIn(initialScale = 0.75f, animationSpec = tween(160)))
                        .togetherWith(fadeOut(animationSpec = tween(120)) + scaleOut(targetScale = 0.75f, animationSpec = tween(120)))
                        .using(null)
                },
                label = "nowPlayingPlayPauseIcon"
            ) { playing ->
                if (playing) {
                    GlyphPause(color = playIconTint, modifier = Modifier.size(metrics.playIconDp.dp))
                } else {
                    Box(modifier = Modifier.padding(start = 3.dp)) {
                        GlyphPlay(color = playIconTint, modifier = Modifier.size(metrics.playIconDp.dp))
                    }
                }
            }
        }

        TactileBox(
            onClick = {
                transportScope.launch {
                    nextNudge.animateTo(5f, tween(durationMillis = 80))
                    nextNudge.animateTo(0f, spring(dampingRatio = 0.55f, stiffness = 520f))
                }
                onPlayNext()
            },
            pressedScale = 0.88f,
            modifier = skipModifierBase
        ) {
            GlyphNext(
                color = m3OnSurface(),
                modifier = Modifier
                    .size(skipGlyphSize)
                    .graphicsLayer { translationX = nextNudge.value.dp.toPx() }
            )
        }

        val isRepeatActive = repeatMode != RepeatMode.OFF
        TactileBox(
            onClick = onCycleRepeat,
            pressedScale = 0.88f,
            modifier = Modifier
                .size(metrics.modeButtonDp.dp)
                .clip(modeShape)
                .background(if (isRepeatActive) dynamicColor.copy(alpha = 0.22f) else modeIdleBg)
        ) {
            Box(contentAlignment = Alignment.Center) {
                if (repeatMode == RepeatMode.ONE) {
                    GlyphRepeatOne(
                        color = dynamicColor,
                        modifier = Modifier.size(metrics.modeIconDp.dp)
                    )
                } else {
                    GlyphRepeat(
                        color = if (isRepeatActive) dynamicColor else m3OnSurfaceVariant().copy(alpha = 0.74f),
                        modifier = Modifier.size(metrics.modeIconDp.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun NowPlayingVolumeCapsule(
    currentVolume: Float,
    dynamicColor: Color,
    animatedVolumeFill: Float,
    volumePulseAnim: Animatable<Float, AnimationVector1D>,
    metrics: NowPlayingControlMetrics,
    style: NowPlayingStyle,
    embedded: Boolean,
    onVolumeChange: (Float) -> Unit,
    triggerVolumePulse: (Float) -> Unit,
    onOpenVolumeModal: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isBitPerfect = currentVolume >= 0.999f
    val volPercent = (currentVolume * 100).roundToInt()
    val pulseMag = kotlin.math.abs(volumePulseAnim.value)
    val capsuleCorner = when (style) {
        NowPlayingStyle.MATERIAL_YOU -> 16.dp
        else -> (metrics.volumeCapsuleHeightDp * 0.5f).dp
    }
    val capsuleShape = RoundedCornerShape(capsuleCorner)
    val outerBg = when {
        embedded -> m3SurfaceContainerLow()
        style == NowPlayingStyle.EDITORIAL_BLUR -> m3SubtleFill(0.11f)
        style == NowPlayingStyle.MIST -> m3SubtleFill(0.16f)
        else -> m3SurfaceContainerLow()
    }
    val borderMod = when {
        embedded -> Modifier
        style == NowPlayingStyle.EDITORIAL_BLUR || style == NowPlayingStyle.MIST ->
            Modifier.border(0.75.dp, m3OnSurface().copy(alpha = 0.14f), capsuleShape)
        else -> Modifier
    }
    val stepDelta = if (style == NowPlayingStyle.MIST) 3 else 2
    val volReadout = remember(volPercent, isBitPerfect, style, currentVolume) {
        if (style == NowPlayingStyle.MIST) {
            if (isBitPerfect) "0.0 dBFS" else String.format(Locale.US, "%.1f dB", AudioEngine.sliderToPerceptualDb(currentVolume))
        } else {
            if (isBitPerfect) "0 dBFS" else "$volPercent%"
        }
    }

    Box(
        modifier = modifier
            .height(metrics.volumeCapsuleHeightDp.dp)
            .graphicsLayer {
                scaleX = 1f + (0.025f * pulseMag)
                scaleY = 1f + (0.040f * pulseMag)
                translationX = volumePulseAnim.value * 4.dp.toPx()
            }
            .clip(capsuleShape)
            .background(outerBg)
            .then(borderMod)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(animatedVolumeFill)
                .fillMaxHeight()
                .background(dynamicColor.copy(alpha = 0.18f + 0.12f * pulseMag))
        )

        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            TactileBox(
                onClick = {
                    val newVol = ((volPercent - stepDelta).coerceIn(0, 100)) / 100f
                    onVolumeChange(newVol)
                    triggerVolumePulse(-1f)
                },
                pressedScale = 0.85f,
                modifier = Modifier
                    .size(metrics.volumeStepButtonDp.dp)
                    .clip(CircleShape)
                    .background(m3SubtleFill(0.10f))
            ) {
                GlyphMinus(color = m3OnSurface(), modifier = Modifier.size(metrics.volumeIconDp.dp))
            }

            TactileBox(
                onClick = onOpenVolumeModal,
                onLongClick = onOpenVolumeModal,
                pressedScale = 0.92f,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(50))
                    .padding(horizontal = 8.dp, vertical = 2.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (volPercent == 0 && !isBitPerfect) {
                        GlyphVolumeMute(color = m3OnSurface().copy(alpha = 0.5f), modifier = Modifier.size(metrics.volumeIconDp.dp))
                    } else {
                        GlyphVolume(color = if (isBitPerfect) dynamicColor else m3OnSurface(), modifier = Modifier.size(metrics.volumeIconDp.dp))
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = volReadout,
                        color = if (isBitPerfect) dynamicColor else m3OnSurface(),
                        fontFamily = OtoMonoFont,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            TactileBox(
                onClick = {
                    val newVol = ((volPercent + stepDelta).coerceIn(0, 100)) / 100f
                    onVolumeChange(newVol)
                    triggerVolumePulse(1f)
                },
                pressedScale = 0.85f,
                modifier = Modifier
                    .size(metrics.volumeStepButtonDp.dp)
                    .clip(CircleShape)
                    .background(m3SubtleFill(0.10f))
            ) {
                GlyphAdd(color = m3OnSurface(), modifier = Modifier.size(metrics.volumeIconDp.dp))
            }
        }
    }
}

@Composable
internal fun NowPlayingActionDock(
    metrics: NowPlayingControlMetrics,
    showLyrics: Boolean,
    isAnyDspActive: Boolean,
    priorityQueueSize: Int,
    dynamicColor: Color,
    onToggleLyrics: () -> Unit,
    onOpenPeq: (() -> Unit)?,
    onOpenInfo: (() -> Unit)?,
    onOpenQueue: () -> Unit,
    modifier: Modifier = Modifier
) {
    val onAccent = resolveOnAccentColor(dynamicColor)
    val dockStyle = metrics.dockStyle

    @Composable
    fun DockItem(
        active: Boolean,
        enabled: Boolean = true,
        label: String,
        badgeCount: Int = 0,
        itemMod: Modifier = Modifier,
        onClick: () -> Unit,
        icon: @Composable (Color) -> Unit
    ) {
        val tint = when {
            !enabled -> m3OnSurfaceVariant().copy(alpha = 0.35f)
            active -> dynamicColor
            else -> m3OnSurfaceVariant()
        }
        val itemShape = when (dockStyle) {
            NowPlayingDockStyle.EDITORIAL_GHOST_CHIPS -> CircleShape
            NowPlayingDockStyle.MIST_GLASS_CONSOLE_PADS -> RoundedCornerShape(14.dp)
            NowPlayingDockStyle.MATERIAL_MID_RIBBON -> RoundedCornerShape(18.dp)
        }
        val bgColor = when (dockStyle) {
            NowPlayingDockStyle.EDITORIAL_GHOST_CHIPS -> if (active) dynamicColor.copy(alpha = 0.16f) else Color.Transparent
            NowPlayingDockStyle.MIST_GLASS_CONSOLE_PADS -> if (active) dynamicColor.copy(alpha = 0.20f) else m3SubtleFill(0.12f)
            NowPlayingDockStyle.MATERIAL_MID_RIBBON -> if (active) dynamicColor.copy(alpha = 0.18f) else Color.Transparent
        }
        val borderModifier = when (dockStyle) {
            NowPlayingDockStyle.EDITORIAL_GHOST_CHIPS -> Modifier.border(
                0.75.dp,
                if (active) dynamicColor.copy(alpha = 0.48f) else m3OnSurface().copy(alpha = 0.15f),
                itemShape
            )
            NowPlayingDockStyle.MIST_GLASS_CONSOLE_PADS -> Modifier.border(
                0.75.dp,
                if (active) dynamicColor.copy(alpha = 0.50f) else m3OnSurface().copy(alpha = 0.14f),
                itemShape
            )
            NowPlayingDockStyle.MATERIAL_MID_RIBBON -> Modifier
        }

        TactileBox(
            onClick = { if (enabled) onClick() },
            pressedScale = if (enabled) 0.92f else 1f,
            modifier = itemMod
                .height(metrics.dockButtonHeightDp.dp)
                .clip(itemShape)
                .background(bgColor)
                .then(borderModifier)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 4.dp),
                contentAlignment = Alignment.Center
            ) {
                when (dockStyle) {
                    NowPlayingDockStyle.EDITORIAL_GHOST_CHIPS,
                    NowPlayingDockStyle.MATERIAL_MID_RIBBON -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            icon(tint)
                            Text(
                                text = label,
                                color = tint,
                                fontFamily = OtoBodyFont,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                fontSize = 10.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    NowPlayingDockStyle.MIST_GLASS_CONSOLE_PADS -> {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            icon(tint)
                            Spacer(modifier = Modifier.height(2.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(4.dp)
                                        .clip(CircleShape)
                                        .background(if (active) dynamicColor else Color.Transparent)
                                )
                                Text(
                                    text = label,
                                    color = tint,
                                    fontFamily = OtoMonoFont,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 9.sp,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
                if (badgeCount > 0) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(top = 2.dp, end = 3.dp)
                            .clip(CircleShape)
                            .background(dynamicColor)
                            .padding(horizontal = 3.5.dp, vertical = 0.5.dp)
                    ) {
                        Text(
                            text = "$badgeCount",
                            color = onAccent,
                            fontSize = 8.5.sp,
                            fontFamily = OtoMonoFont,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }

    val containerMod = if (dockStyle == NowPlayingDockStyle.MATERIAL_MID_RIBBON) {
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(m3SurfaceContainerHigh())
            .border(0.75.dp, m3OnSurface().copy(alpha = 0.08f), RoundedCornerShape(22.dp))
            .padding(horizontal = 6.dp, vertical = 3.dp)
    } else {
        modifier.fillMaxWidth()
    }

    Row(
        modifier = containerMod,
        horizontalArrangement = Arrangement.spacedBy(if (dockStyle == NowPlayingDockStyle.MATERIAL_MID_RIBBON) 4.dp else 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        DockItem(
            active = showLyrics,
            label = "Lyrics",
            itemMod = Modifier.weight(1f),
            onClick = onToggleLyrics
        ) { tint ->
            GlyphLyrics(color = tint, modifier = Modifier.size(metrics.dockIconDp.dp))
        }

        DockItem(
            active = isAnyDspActive,
            enabled = onOpenPeq != null,
            label = "DSP",
            itemMod = Modifier.weight(1f),
            onClick = { onOpenPeq?.invoke() }
        ) { tint ->
            GlyphEqualizer(color = tint, modifier = Modifier.size(metrics.dockIconDp.dp))
        }

        DockItem(
            active = false,
            enabled = onOpenInfo != null,
            label = "Info",
            itemMod = Modifier.weight(1f),
            onClick = { onOpenInfo?.invoke() }
        ) { tint ->
            GlyphInfo(color = tint, modifier = Modifier.size(metrics.dockIconDp.dp))
        }

        DockItem(
            active = priorityQueueSize > 0,
            label = "Queue",
            badgeCount = priorityQueueSize,
            itemMod = Modifier.weight(1f),
            onClick = onOpenQueue
        ) { tint ->
            GlyphQueue(
                color = if (priorityQueueSize > 0) dynamicColor else tint,
                modifier = Modifier.size(metrics.dockIconDp.dp)
            )
        }
    }
}

@Composable
private fun IsolatedPrecisionScrubber(
    positionProvider: () -> Double,
    durationSeconds: Double,
    isPlaying: Boolean,
    dynamicColor: Color,
    onSeekTo: (Double) -> Unit,
    trackKey: String,
    isSurfaceActive: Boolean = true,
    inlineSideTimestamps: Boolean = false,
    trackStrokeDp: Float = 3.5f,
    useVerticalThumb: Boolean = false,
    centerBadgeSlot: (@Composable () -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    PrecisionScrubber(
        durationSeconds = durationSeconds,
        isPlaying = isPlaying,
        dynamicColor = dynamicColor,
        onSeekTo = onSeekTo,
        trackKey = trackKey,
        centerBadgeSlot = centerBadgeSlot,
        positionProvider = positionProvider,
        isSurfaceActive = isSurfaceActive,
        inlineSideTimestamps = inlineSideTimestamps,
        trackStrokeDp = trackStrokeDp,
        useVerticalThumb = useVerticalThumb,
        modifier = modifier
    )
}
