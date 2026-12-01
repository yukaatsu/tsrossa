package com.yuka.musicplayer.ui.views.player

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.yuka.musicplayer.model.ParsedLyrics

/**
 * Isolated lyrics slot host shared between Portrait inline artwork-slot swap and Landscape stage.
 */
@Composable
internal fun IsolatedNowPlayingLyrics(
    lyrics: ParsedLyrics?,
    isLoading: Boolean,
    positionProvider: () -> Double,
    isPlaying: Boolean,
    isSurfaceActive: Boolean = true,
    dynamicColor: Color,
    onSeekTo: (Double) -> Unit,
    onSheetVerticalDragDelta: ((Float) -> Unit)? = null,
    onSheetVerticalDragEnd: ((Float) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    NowPlayingLyricsView(
        lyrics = lyrics,
        isLoading = isLoading,
        positionProvider = positionProvider,
        isPlaying = isPlaying,
        isSurfaceActive = isSurfaceActive,
        dynamicColor = dynamicColor,
        onSeekTo = onSeekTo,
        onSheetVerticalDragDelta = onSheetVerticalDragDelta,
        onSheetVerticalDragEnd = onSheetVerticalDragEnd,
        modifier = modifier
    )
}
