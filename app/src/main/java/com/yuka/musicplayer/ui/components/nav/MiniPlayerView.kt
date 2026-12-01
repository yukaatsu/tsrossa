package com.yuka.musicplayer.ui.components.nav

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yuka.musicplayer.model.TrackInfo
import com.yuka.musicplayer.ui.app.OtoSheetChoreography
import com.yuka.musicplayer.ui.theme.LocalAccentColor
import com.yuka.musicplayer.ui.theme.OtoBodyFont
import com.yuka.musicplayer.ui.theme.OtoMotion
import com.yuka.musicplayer.ui.theme.m3OnSurface
import com.yuka.musicplayer.ui.theme.m3OnSurfaceVariant
import com.yuka.musicplayer.ui.theme.m3SubtleFill
import com.yuka.musicplayer.util.AlbumArtThumbnailCache
import com.yuka.musicplayer.ui.components.glyphs.GlyphMusicNote

/**
 * Oto Music-inspired 64dp Persistent Mini-Player:
 * - 1.5dp isolated top progress indicator.
 * - Single unified awaitEachGesture handler for tap expand, horizontal skip, and vertical drag.
 */
@Composable
internal fun MiniPlayerView(
    track: TrackInfo,
    isPlaying: Boolean,
    playbackPosition: Double = 0.0,
    durationSeconds: Double = 0.0,
    positionProvider: () -> Double = { playbackPosition },
    sheetProgressProvider: () -> Float = { 0f },
    isLyricsActive: Boolean = false,
    dismissDragState: MiniDismissDragState? = null,
    onMiniArtCoordinatesChanged: ((LayoutCoordinates, Float) -> Unit)? = null,
    onMiniMetaCoordinatesChanged: ((LayoutCoordinates) -> Unit)? = null,
    onTogglePlay: () -> Unit,
    onPlayNext: () -> Unit = {},
    onPlayPrev: () -> Unit = {},
    onNavigateToNowPlaying: () -> Unit,
    onStopAndDismiss: () -> Unit = {},
    onSheetPullUpDelta: ((Float) -> Unit)? = null,
    onSheetPullUpEnd: ((velocityY: Float) -> Unit)? = null,
    onSheetPullUpCancel: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val dynamicColor by animateColorAsState(
        targetValue = LocalAccentColor.current,
        animationSpec = tween(durationMillis = OtoMotion.MicroEnterMs, easing = OtoMotion.StandardEmphasized),
        label = "miniPlayerLocalAccent"
    )
    val density = LocalDensity.current

    val currentSheetProgressProvider by rememberUpdatedState(sheetProgressProvider)
    val currentOnMiniArtCoordinatesChanged by rememberUpdatedState(onMiniArtCoordinatesChanged)
    val currentOnMiniMetaCoordinatesChanged by rememberUpdatedState(onMiniMetaCoordinatesChanged)

    val dismissThresholdPx = with(density) { 48.dp.toPx() }
    val miniArtCornerPx = with(density) { 10.dp.toPx() }
    val dragXAnim = remember { Animatable(0f) }
    val localDismissDragState = remember { MiniDismissDragState() }
    val activeDismissState = dismissDragState ?: localDismissDragState

    val gestureModifier = rememberMiniPlayerGestureModifier(
        dragXAnim = dragXAnim,
        dismissDragState = activeDismissState,
        dismissThresholdPx = dismissThresholdPx,
        applyDismissTransformLocally = dismissDragState == null,
        sheetProgressProvider = currentSheetProgressProvider,
        onPlayNext = onPlayNext,
        onPlayPrev = onPlayPrev,
        onNavigateToNowPlaying = onNavigateToNowPlaying,
        onStopAndDismiss = onStopAndDismiss,
        onSheetPullUpDelta = onSheetPullUpDelta,
        onSheetPullUpEnd = onSheetPullUpEnd,
        onSheetPullUpCancel = onSheetPullUpCancel
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(64.dp)
            .graphicsLayer {
                val p = currentSheetProgressProvider().coerceIn(0f, 1f)
                alpha = if (p >= 0.14f) 0f else OtoSheetChoreography.computeMiniControlsAlpha(p)
            }
            .then(gestureModifier)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = 16.dp, end = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val currentIsLyricsActive by rememberUpdatedState(isLyricsActive)
            val imageMod = Modifier
                .size(42.5.dp)
                .onGloballyPositioned { coords ->
                    if (coords.isAttached && currentSheetProgressProvider() < 0.01f) {
                        currentOnMiniArtCoordinatesChanged?.invoke(coords, miniArtCornerPx)
                    }
                }
                .graphicsLayer {
                    translationX = dragXAnim.value * 0.45f
                    val p = currentSheetProgressProvider()
                    alpha = if (currentIsLyricsActive) {
                        OtoSheetChoreography.computeMiniControlsAlpha(p)
                    } else if (p > 0.0005f) {
                        0f
                    } else {
                        1f
                    }
                }
                .clip(RoundedCornerShape(10.dp))
                .background(m3SubtleFill(0.08f))

            val coverBitmap = remember(track.file.absolutePath, track.coverArt) {
                AlbumArtThumbnailCache.getImageBitmap(track.file.absolutePath)
                    ?: track.coverArt?.asImageBitmap()
            }
            if (coverBitmap != null) {
                Image(
                    bitmap = coverBitmap,
                    contentDescription = "Cover",
                    modifier = imageMod,
                    contentScale = ContentScale.Crop
                )
            } else {
                Box(
                    modifier = imageMod,
                    contentAlignment = Alignment.Center
                ) {
                    GlyphMusicNote(color = dynamicColor, modifier = Modifier.size(19.dp))
                }
            }

            Row(
                modifier = Modifier
                    .weight(1f)
                    .graphicsLayer {
                        translationX = dragXAnim.value * 0.45f
                    },
                verticalAlignment = Alignment.CenterVertically
            ) {
                Spacer(modifier = Modifier.width(10.dp))

                AnimatedContent(
                    targetState = track.file.absolutePath,
                    transitionSpec = {
                        fadeIn(animationSpec = tween(OtoMotion.TextCrossfadeMs))
                            .togetherWith(fadeOut(animationSpec = tween(OtoMotion.MicroExitMs)))
                            .using(null)
                    },
                    label = "miniPlayerTrackMetaCrossfade",
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 4.dp)
                        .onGloballyPositioned { coords ->
                            if (coords.isAttached && currentSheetProgressProvider() < 0.01f) {
                                currentOnMiniMetaCoordinatesChanged?.invoke(coords)
                            }
                        }
                        .graphicsLayer {
                            alpha = if (currentSheetProgressProvider() > 0.0005f) 0f else 1f
                        }
                ) { _ ->
                    Column(verticalArrangement = Arrangement.Center) {
                        Text(
                            text = track.title,
                            color = m3OnSurface(),
                            fontSize = 14.5.sp,
                            fontFamily = OtoBodyFont,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(1.dp))
                        Text(
                            text = track.artist,
                            color = m3OnSurfaceVariant().copy(alpha = 0.78f),
                            fontSize = 12.sp,
                            fontFamily = OtoBodyFont,
                            fontWeight = FontWeight.Normal,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(modifier = Modifier.width(6.dp))

                MiniPlayerTransportControls(
                    isPlaying = isPlaying,
                    dynamicColor = dynamicColor,
                    sheetProgressProvider = currentSheetProgressProvider,
                    onTogglePlay = onTogglePlay
                )
            }
        }

        OtoMiniPlayerBottomProgress(
            positionProvider = positionProvider,
            durationSeconds = durationSeconds,
            dynamicColor = dynamicColor,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .height(2.dp)
                .graphicsLayer {
                    alpha = OtoSheetChoreography.computeMiniProgressAlpha(currentSheetProgressProvider())
                }
        )
    }
}
