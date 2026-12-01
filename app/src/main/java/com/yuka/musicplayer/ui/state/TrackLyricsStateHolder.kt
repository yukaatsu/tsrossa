package com.yuka.musicplayer.ui.state

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import com.yuka.musicplayer.model.ParsedLyrics
import com.yuka.musicplayer.util.LyricsHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File

@Immutable
internal data class TrackLyricsState(
    val parsedLyrics: ParsedLyrics? = null,
    val isLoading: Boolean = false
)

/**
 * Loads synced/plain lyrics off the UI thread so composable screens stay free of direct disk I/O.
 */
@Composable
internal fun rememberTrackLyricsState(
    trackFile: File?,
    showLyrics: Boolean
): TrackLyricsState {
    val trackPath = trackFile?.absolutePath
    var parsedLyrics by remember(trackPath) { mutableStateOf<ParsedLyrics?>(null) }
    var isLyricsLoading by remember(trackPath) { mutableStateOf(false) }
    val currentShowLyrics by rememberUpdatedState(showLyrics)

    LaunchedEffect(trackPath) {
        if (trackFile != null && trackFile.exists()) {
            if (!currentShowLyrics) {
                // Defer disk lyrics parsing by 280ms so slide-up entrance animation completes without disk I/O interference.
                delay(280L)
            }
            isLyricsLoading = true
            parsedLyrics = withContext(Dispatchers.IO) {
                LyricsHelper.findLyricsForTrack(trackFile)
            }
            isLyricsLoading = false
        } else {
            parsedLyrics = null
            isLyricsLoading = false
        }
    }

    return TrackLyricsState(
        parsedLyrics = parsedLyrics,
        isLoading = isLyricsLoading
    )
}
