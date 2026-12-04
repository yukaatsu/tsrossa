package com.yuka.musicplayer.ui.views.player

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yuka.musicplayer.ui.components.glyphs.GlyphLyrics
import com.yuka.musicplayer.ui.theme.ModernSansFont
import com.yuka.musicplayer.ui.theme.OtoMonoFont
import com.yuka.musicplayer.model.ParsedLyrics
import com.yuka.musicplayer.util.LyricsHelper
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlin.math.roundToInt

/**
 * 60 FPS smooth playback position interpolator backed by a reactive Compose [State]
 * so `derivedStateOf` lyric selectors always track frame updates and seeks accurately.
 */
@Composable
internal fun rememberSmoothPlaybackPositionState(
    positionProvider: () -> Double,
    isPlaying: Boolean,
    isSurfaceActive: Boolean = true
): State<Double> {
    val smoothPositionState = remember { mutableDoubleStateOf(positionProvider()) }
    val currentPositionProvider by rememberUpdatedState(positionProvider)

    LaunchedEffect(isPlaying, isSurfaceActive) {
        if (!isPlaying || !isSurfaceActive) {
            snapshotFlow { currentPositionProvider() }.collect { pos ->
                smoothPositionState.doubleValue = pos
            }
        } else {
            smoothPositionState.doubleValue = currentPositionProvider()
            var lastFrameNanos = withFrameNanos { it }
            while (isActive) {
                val frameNanos = withFrameNanos { it }
                val deltaSec = ((frameNanos - lastFrameNanos) / 1_000_000_000.0).coerceIn(0.0, 0.08)
                lastFrameNanos = frameNanos
                val externalPos = currentPositionProvider()
                val candidate = smoothPositionState.doubleValue + deltaSec
                smoothPositionState.doubleValue = if (kotlin.math.abs(candidate - externalPos) > 0.35) {
                    externalPos
                } else {
                    candidate + (externalPos - candidate) * 0.15
                }
            }
        }
    }

    return smoothPositionState
}

/**
 * Apple Music style "Beauty Lyrics" view with 60 FPS interpolation, word-by-word karaoke sweep,
 * depth-of-field progressive blur, instrumental breathing dots, and vertical edge vignette mask.
 */
@Composable
internal fun NowPlayingLyricsView(
    lyrics: ParsedLyrics?,
    isLoading: Boolean,
    playbackPosition: Double = 0.0,
    positionProvider: () -> Double = { playbackPosition },
    isPlaying: Boolean,
    isSurfaceActive: Boolean = true,
    dynamicColor: Color,
    onSeekTo: (Double) -> Unit,
    onSheetVerticalDragDelta: ((Float) -> Unit)? = null,
    onSheetVerticalDragEnd: ((Float) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val isWordSyncedActive = lyrics != null && lyrics.isSynced && lyrics.isWordSynced
    val currentPositionProvider by rememberUpdatedState(positionProvider)
    val smoothPositionState = if (isWordSyncedActive) {
        rememberSmoothPlaybackPositionState(
            positionProvider = currentPositionProvider,
            isPlaying = isPlaying,
            isSurfaceActive = isSurfaceActive
        )
    } else {
        null
    }
    val currentDragDelta by rememberUpdatedState(onSheetVerticalDragDelta)
    val currentDragEnd by rememberUpdatedState(onSheetVerticalDragEnd)
    val sheetNestedScroll = remember {
        object : NestedScrollConnection {
            private var isDraggingSheet = false

            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                val deltaCb = currentDragDelta ?: return Offset.Zero
                if (isDraggingSheet && source == NestedScrollSource.Drag) {
                    deltaCb(available.y)
                    return Offset(0f, available.y)
                }
                return Offset.Zero
            }

            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                val deltaCb = currentDragDelta ?: return Offset.Zero
                if (source == NestedScrollSource.Drag && available.y > 0f && consumed.y == 0f) {
                    isDraggingSheet = true
                    deltaCb(available.y)
                    return Offset(0f, available.y)
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (isDraggingSheet) {
                    isDraggingSheet = false
                    currentDragEnd?.invoke(available.y)
                    return available
                }
                return Velocity.Zero
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                if (isDraggingSheet) {
                    isDraggingSheet = false
                    currentDragEnd?.invoke(available.y)
                }
                return Velocity.Zero
            }
        }
    }

    val lyricsVignetteBrush = remember {
        Brush.verticalGradient(
            0.00f to Color.Transparent,
            0.10f to Color.Black,
            0.88f to Color.Black,
            1.00f to Color.Transparent
        )
    }

    // Full-canvas feather vignette mask floating directly over ambient Now Playing backdrop
    Box(
        modifier = modifier
            .nestedScroll(sheetNestedScroll)
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithContent {
                drawContent()
                drawRect(
                    brush = lyricsVignetteBrush,
                    blendMode = BlendMode.DstIn
                )
            },
        contentAlignment = Alignment.Center
    ) {
                if (isLoading) {
                    Text(
                        text = "Loading lyrics...",
                        color = com.yuka.musicplayer.ui.theme.m3OnSurfaceVariant(),
                        fontFamily = ModernSansFont,
                        fontSize = 14.sp
                    )
                } else if (lyrics == null || (lyrics.lines.isEmpty() && lyrics.plainText.isBlank())) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier.padding(16.dp)
                    ) {
                        GlyphLyrics(
                            color = dynamicColor.copy(alpha = 0.45f),
                            modifier = Modifier.size(40.dp)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "No lyrics found",
                            color = com.yuka.musicplayer.ui.theme.m3OnSurface(),
                            fontFamily = ModernSansFont,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 15.sp,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Supports embedded track lyrics or companion .lrc files in song folder",
                            color = com.yuka.musicplayer.ui.theme.m3OnSurfaceVariant(),
                            fontFamily = OtoMonoFont,
                            fontSize = 11.sp,
                            textAlign = TextAlign.Center,
                            lineHeight = 16.sp
                        )
                    }
                } else if (lyrics.isSynced) {
                    val activeIndex by remember(lyrics, isWordSyncedActive) {
                        derivedStateOf {
                            val pos = smoothPositionState?.value ?: currentPositionProvider()
                            LyricsHelper.findActiveLineIndex(lyrics.lines, pos)
                        }
                    }
                    val listState = rememberLazyListState()
                    val viewportHeightPx by remember {
                        derivedStateOf { listState.layoutInfo.viewportSize.height }
                    }
                    val isUserDragging by listState.interactionSource.collectIsDraggedAsState()
                    var isUserBrowsing by remember { mutableStateOf(false) }

                    LaunchedEffect(isUserDragging) {
                        if (isUserDragging) {
                            isUserBrowsing = true
                        } else if (isUserBrowsing) {
                            delay(2200L)
                            isUserBrowsing = false
                        }
                    }

                    // Breathing dots conditions
                    val showIntroDots by remember(lyrics, isWordSyncedActive) {
                        derivedStateOf {
                            val pos = smoothPositionState?.value ?: currentPositionProvider()
                            lyrics.lines.isNotEmpty() &&
                                pos < lyrics.lines.first().timeSec - 0.5 &&
                                lyrics.lines.first().timeSec >= 3.0
                        }
                    }

                    val showMidBreakDots by remember(lyrics, isWordSyncedActive) {
                        derivedStateOf {
                            val pos = smoothPositionState?.value ?: currentPositionProvider()
                            val idx = activeIndex
                            idx >= 0 && idx < lyrics.lines.size - 1 && run {
                                val activeLine = lyrics.lines[idx]
                                val nextLine = lyrics.lines[idx + 1]
                                pos > activeLine.endTimeSec + 0.8 && (nextLine.timeSec - activeLine.endTimeSec >= 5.0)
                            }
                        }
                    }

                    var hasInitialScrolled by remember(lyrics) { mutableStateOf(false) }
                    LaunchedEffect(activeIndex, showIntroDots, isUserDragging, isUserBrowsing, viewportHeightPx > 0) {
                        if (activeIndex >= 0 && viewportHeightPx > 0 && !isUserDragging && !isUserBrowsing) {
                            val targetListIndex = activeIndex + (if (showIntroDots) 1 else 0)
                            val centerOffsetPx = (viewportHeightPx * 0.32f).roundToInt()
                            if (!hasInitialScrolled) {
                                hasInitialScrolled = true
                                listState.scrollToItem(
                                    index = targetListIndex,
                                    scrollOffset = -centerOffsetPx
                                )
                            } else {
                                listState.animateScrollToItem(
                                    index = targetListIndex,
                                    scrollOffset = -centerOffsetPx
                                )
                            }
                        }
                    }

                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(top = 36.dp, bottom = 56.dp, start = 10.dp, end = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(18.dp),
                        horizontalAlignment = Alignment.Start
                    ) {
                        if (showIntroDots) {
                            item(key = "intro_breathing_dots") {
                                InterludeBreathingDots(dynamicColor = dynamicColor)
                            }
                        }

                        itemsIndexed(
                            items = lyrics.lines,
                            key = { idx, line -> "${idx}_${(line.timeSec * 1000.0).toLong()}" }
                        ) { index, line ->
                            val isActive = index == activeIndex
                            val distance = kotlin.math.abs(index - activeIndex)

                            val targetAlpha = if (isUserDragging || isUserBrowsing) {
                                0.84f
                            } else {
                                when {
                                    isActive -> 1f
                                    distance == 1 -> 0.42f
                                    distance == 2 -> 0.24f
                                    else -> 0.14f
                                }
                            }

                            val animAlpha by animateFloatAsState(
                                targetValue = targetAlpha,
                                animationSpec = tween(durationMillis = 280),
                                label = "lyricAlpha"
                            )

                            Column(modifier = Modifier.fillMaxWidth()) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .graphicsLayer {
                                            alpha = animAlpha
                                        }
                                ) {
                                    if (line.words.isNotEmpty()) {
                                        val lineSmoothPos = if (isActive) {
                                            smoothPositionState?.value ?: currentPositionProvider()
                                        } else if (index < activeIndex) {
                                            Double.MAX_VALUE
                                        } else {
                                            0.0
                                        }
                                        WordSyncedLyricLine(
                                            line = line,
                                            smoothPosition = lineSmoothPos,
                                            isActive = isActive,
                                            dynamicColor = dynamicColor,
                                            onClick = { onSeekTo(line.timeSec) }
                                        )
                                    } else {
                                        StandardLyricLine(
                                            line = line,
                                            isActive = isActive,
                                            dynamicColor = dynamicColor,
                                            onClick = { onSeekTo(line.timeSec) }
                                        )
                                    }
                                }

                                if (showMidBreakDots && index == activeIndex) {
                                    InterludeBreathingDots(dynamicColor = dynamicColor)
                                }
                            }
                        }
                    }
                } else {
                    // Plain unsynced text
                    val textScrollState = rememberScrollState()
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(textScrollState)
                            .padding(vertical = 14.dp, horizontal = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = lyrics.plainText,
                            color = com.yuka.musicplayer.ui.theme.m3OnSurface().copy(alpha = 0.85f),
                            fontFamily = ModernSansFont,
                            fontSize = 18.sp,
                            lineHeight = 27.sp,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
}
