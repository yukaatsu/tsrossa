package com.yuka.musicplayer.ui.views

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yuka.musicplayer.model.TrackInfo
import com.yuka.musicplayer.ui.components.GlyphLyrics
import com.yuka.musicplayer.ui.components.GlyphMusicNote
import com.yuka.musicplayer.ui.components.GlyphPause
import com.yuka.musicplayer.ui.components.GlyphPlay
import com.yuka.musicplayer.ui.components.TactileBox
import com.yuka.musicplayer.ui.theme.OtoBodyFont
import com.yuka.musicplayer.ui.theme.OtoDisplayFont
import com.yuka.musicplayer.ui.theme.OtoMonoFont
import com.yuka.musicplayer.ui.theme.m3OnSurface
import com.yuka.musicplayer.ui.theme.m3OnSurfaceVariant
import com.yuka.musicplayer.ui.theme.m3SubtleFill
import com.yuka.musicplayer.ui.theme.m3SurfaceContainerLow
import com.yuka.musicplayer.ui.theme.resolveOnAccentColor
import com.yuka.musicplayer.util.AlbumArtThumbnailCache
import com.yuka.musicplayer.util.ParsedLyrics
import kotlinx.coroutines.launch
import java.util.Locale

private fun formatLyricsClock(seconds: Double): String {
    val safeSec = seconds.coerceAtLeast(0.0).toInt()
    val min = safeSec / 60
    val sec = safeSec % 60
    return String.format(Locale.US, "%d:%02d", min, sec)
}

/**
 * Apple Music-inspired Full-Canvas Lyrics Mode:
 * - Zero boxed cards, borders, or "LYRICS/SYNCED" headers.
 * - Minimal compact track strip at top -> 80%+ screen canvas dedicated to animated lyrics ->
 *   slim integrated scrubber, Play/Pause, and Lyrics exit toggle at bottom.
 */
@Composable
internal fun NowPlayingLyricsScreen(
    track: TrackInfo,
    lyrics: ParsedLyrics?,
    isLoading: Boolean,
    positionProvider: () -> Double,
    isPlaying: Boolean,
    dynamicColor: Color,
    onSeekTo: (Double) -> Unit,
    onTogglePlay: () -> Unit,
    onCloseLyrics: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(enabled = true) {
        onCloseLyrics()
    }

    val trackPath = track.file.absolutePath
    val sharpCoverBitmap = remember(trackPath, track.coverArt) {
        AlbumArtThumbnailCache.getHeroCoverImageBitmap(trackPath)
            ?: track.coverArt?.asImageBitmap()
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(top = 6.dp, bottom = 10.dp)
    ) {
        // Minimal Floating Track Header (cover art + title/artist, no heavy box)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(m3SurfaceContainerLow()),
                contentAlignment = Alignment.Center
            ) {
                if (sharpCoverBitmap != null) {
                    Image(
                        bitmap = sharpCoverBitmap,
                        contentDescription = track.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    GlyphMusicNote(color = dynamicColor.copy(alpha = 0.7f), modifier = Modifier.size(18.dp))
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = track.title,
                    color = m3OnSurface(),
                    fontFamily = OtoDisplayFont,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(1.dp))
                Text(
                    text = track.artist,
                    color = m3OnSurfaceVariant().copy(alpha = 0.85f),
                    fontFamily = OtoBodyFont,
                    fontSize = 12.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // Expanded Full-Canvas Lyrics Stream (isolated so 5Hz playback ticks don't recompose header/footer)
        IsolatedNowPlayingLyrics(
            lyrics = lyrics,
            isLoading = isLoading,
            positionProvider = positionProvider,
            isPlaying = isPlaying,
            dynamicColor = dynamicColor,
            onSeekTo = onSeekTo,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 14.dp)
        )

        // Slim Footer Scrubber + Play/Pause + Close Lyrics Pill
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            LyricsFooterScrubber(
                durationSeconds = track.durationSeconds,
                positionProvider = positionProvider,
                dynamicColor = dynamicColor,
                onSeekTo = onSeekTo
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TactileBox(
                    onClick = onCloseLyrics,
                    pressedScale = 0.92f,
                    modifier = Modifier
                        .height(40.dp)
                        .clip(CircleShape)
                        .background(dynamicColor.copy(alpha = 0.22f))
                        .padding(horizontal = 14.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        GlyphLyrics(color = dynamicColor, modifier = Modifier.size(16.dp), filled = true)
                        Text(
                            text = "Artwork",
                            color = dynamicColor,
                            fontFamily = OtoBodyFont,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.5.sp
                        )
                    }
                }

                val playScale = remember { Animatable(1f) }
                val playScope = rememberCoroutineScope()
                val cornerRadius by animateDpAsState(
                    targetValue = if (isPlaying) 14.dp else 24.dp,
                    animationSpec = spring(dampingRatio = 0.7f, stiffness = 420f),
                    label = "lyricsPlayCorner"
                )
                val onAccent = resolveOnAccentColor(dynamicColor)
                TactileBox(
                    onClick = {
                        playScope.launch {
                            playScale.animateTo(0.84f, tween(70))
                            playScale.animateTo(1f, spring(dampingRatio = 0.55f, stiffness = 460f))
                        }
                        onTogglePlay()
                    },
                    pressedScale = 0.90f,
                    modifier = Modifier
                        .size(48.dp)
                        .graphicsLayer {
                            scaleX = playScale.value
                            scaleY = playScale.value
                        }
                        .clip(RoundedCornerShape(cornerRadius))
                        .background(dynamicColor)
                ) {
                    AnimatedContent(
                        targetState = isPlaying,
                        transitionSpec = {
                            (fadeIn(tween(150)) + scaleIn(initialScale = 0.78f))
                                .togetherWith(fadeOut(tween(120)) + scaleOut(targetScale = 0.78f))
                                .using(null)
                        },
                        label = "lyricsPlayIcon"
                    ) { playing ->
                        if (playing) {
                            GlyphPause(color = onAccent, modifier = Modifier.size(18.dp))
                        } else {
                            Box(modifier = Modifier.padding(start = 2.dp)) {
                                GlyphPlay(color = onAccent, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.width(88.dp))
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
private fun LyricsFooterScrubber(
    durationSeconds: Double,
    positionProvider: () -> Double,
    dynamicColor: Color,
    onSeekTo: (Double) -> Unit
) {
    val currentPosProvider by rememberUpdatedState(positionProvider)
    var isDragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(0f) }

    val trackInactiveColor = m3SubtleFill(0.24f)

    Column(modifier = Modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(26.dp)
                .pointerInput(durationSeconds) {
                    if (durationSeconds <= 0.0) return@pointerInput
                    detectTapGestures { offset ->
                        val frac = (offset.x / size.width.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
                        onSeekTo(frac * durationSeconds)
                    }
                }
                .pointerInput(durationSeconds) {
                    if (durationSeconds <= 0.0) return@pointerInput
                    detectHorizontalDragGestures(
                        onDragStart = { startOffset ->
                            isDragging = true
                            dragFraction = (startOffset.x / size.width.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
                        },
                        onDragEnd = {
                            if (isDragging) {
                                onSeekTo(dragFraction * durationSeconds)
                            }
                            isDragging = false
                        },
                        onDragCancel = { isDragging = false },
                        onHorizontalDrag = { change, _ ->
                            change.consume()
                            dragFraction = (change.position.x / size.width.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
                        }
                    )
                }
        ) {
            val activeFraction = if (isDragging) {
                dragFraction
            } else if (durationSeconds > 0.0) {
                (currentPosProvider() / durationSeconds).toFloat().coerceIn(0f, 1f)
            } else {
                0f
            }
            val cy = size.height / 2f
            val strokePx = if (isDragging) 6.dp.toPx() else 4.dp.toPx()
            drawLine(
                color = trackInactiveColor,
                start = Offset(0f, cy),
                end = Offset(size.width, cy),
                strokeWidth = strokePx,
                cap = StrokeCap.Round
            )
            if (activeFraction > 0f) {
                drawLine(
                    color = dynamicColor,
                    start = Offset(0f, cy),
                    end = Offset(size.width * activeFraction, cy),
                    strokeWidth = strokePx,
                    cap = StrokeCap.Round
                )
            }
        }
        IsolatedLyricsClockRow(
            durationSeconds = durationSeconds,
            positionProvider = currentPosProvider,
            isDragging = isDragging,
            dragFraction = dragFraction
        )
    }
}

@Composable
private fun IsolatedLyricsClockRow(
    durationSeconds: Double,
    positionProvider: () -> Double,
    isDragging: Boolean,
    dragFraction: Float
) {
    val posLabel = formatLyricsClock(if (isDragging) dragFraction * durationSeconds else positionProvider())
    val durLabel = formatLyricsClock(durationSeconds)
    val labelColor = m3OnSurfaceVariant().copy(alpha = 0.78f)
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = posLabel,
            color = labelColor,
            fontFamily = OtoMonoFont,
            fontSize = 11.sp
        )
        Text(
            text = durLabel,
            color = labelColor,
            fontFamily = OtoMonoFont,
            fontSize = 11.sp
        )
    }
}
