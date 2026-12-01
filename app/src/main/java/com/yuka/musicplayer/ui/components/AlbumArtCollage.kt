package com.yuka.musicplayer.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.yuka.musicplayer.ui.theme.m3SurfaceContainerHigh
import com.yuka.musicplayer.ui.components.glyphs.GlyphMusicNote

/**
 * Generic artwork preview tile: shows an empty fallback when [coverPaths] is empty,
 * a single rounded artwork when `< 4` covers exist, or a 2x2 collage grid when `>= 4` covers exist.
 */
@Composable
fun AlbumArtCollage(
    coverPaths: List<String>,
    accent: Color,
    modifier: Modifier = Modifier.size(64.dp),
    shape: Shape = RoundedCornerShape(14.dp),
    singleCoverCornerRadius: Dp = 14.dp,
    currentTrackFilePath: String? = null,
    containerColor: Color = m3SurfaceContainerHigh(),
    emptyContent: @Composable () -> Unit = {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            GlyphMusicNote(color = accent, modifier = Modifier.size(26.dp))
        }
    },
    singleFallbackContent: @Composable () -> Unit = emptyContent,
    quarterFallbackContent: @Composable () -> Unit = {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            GlyphMusicNote(color = accent.copy(alpha = 0.6f), modifier = Modifier.size(14.dp))
        }
    }
) {
    val paths = remember(coverPaths) { coverPaths.take(4) }
    Box(
        modifier = modifier
            .clip(shape)
            .background(containerColor)
    ) {
        when {
            paths.isEmpty() -> emptyContent()
            paths.size < 4 -> {
                val firstPath = paths.first()
                TrackAlbumThumbnail(
                    filePath = firstPath,
                    isCurrentTrack = currentTrackFilePath != null && currentTrackFilePath == firstPath,
                    modifier = Modifier.fillMaxSize(),
                    cornerRadius = singleCoverCornerRadius,
                    containerColor = containerColor,
                    fallback = singleFallbackContent
                )
            }
            else -> {
                Column(modifier = Modifier.fillMaxSize()) {
                    Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        CollageQuarterCell(
                            cellPath = paths[0],
                            currentTrackFilePath = currentTrackFilePath,
                            containerColor = containerColor,
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                            fallback = quarterFallbackContent
                        )
                        CollageQuarterCell(
                            cellPath = paths[1],
                            currentTrackFilePath = currentTrackFilePath,
                            containerColor = containerColor,
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                            fallback = quarterFallbackContent
                        )
                    }
                    Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        CollageQuarterCell(
                            cellPath = paths[2],
                            currentTrackFilePath = currentTrackFilePath,
                            containerColor = containerColor,
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                            fallback = quarterFallbackContent
                        )
                        CollageQuarterCell(
                            cellPath = paths[3],
                            currentTrackFilePath = currentTrackFilePath,
                            containerColor = containerColor,
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                            fallback = quarterFallbackContent
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CollageQuarterCell(
    cellPath: String,
    currentTrackFilePath: String?,
    containerColor: Color,
    modifier: Modifier = Modifier,
    fallback: @Composable () -> Unit
) {
    TrackAlbumThumbnail(
        filePath = cellPath,
        isCurrentTrack = currentTrackFilePath != null && currentTrackFilePath == cellPath,
        modifier = modifier,
        cornerRadius = 0.dp,
        containerColor = containerColor,
        fallback = fallback
    )
}
