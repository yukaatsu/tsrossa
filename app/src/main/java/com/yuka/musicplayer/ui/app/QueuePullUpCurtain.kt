package com.yuka.musicplayer.ui.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.yuka.musicplayer.model.ScannedMusicItem
import com.yuka.musicplayer.model.TrackInfo
import com.yuka.musicplayer.ui.dialogs.queue.QueuePanel
import com.yuka.musicplayer.ui.theme.OtoRadii
import com.yuka.musicplayer.ui.theme.m3SurfaceBase
import java.io.File

/**
 * Live pull-up curtain previewing the playback queue while dragging upward on the Now Playing screen.
 */
@Deprecated("Replaced by unified CyberBottomSheet interactive reveal in BUG-16")
@Composable
internal fun QueuePullUpCurtain(
    queueRevealFractionProvider: () -> Float,
    currentTrack: TrackInfo?,
    priorityQueue: List<File>,
    upcomingTracks: List<File>,
    onRemoveFromQueue: (Int) -> Unit,
    onClearQueue: () -> Unit,
    onSelectTrack: (File) -> Unit,
    scannedItemsMap: Map<String, ScannedMusicItem>,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .zIndex(3f)
            .drawBehind {
                drawRect(
                    color = Color.Black,
                    alpha = (0.55f * queueRevealFractionProvider()).coerceIn(0f, 0.55f)
                )
            }
    ) {
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .fillMaxHeight(0.84f)
                .statusBarsPadding()
                .graphicsLayer {
                    val reveal = queueRevealFractionProvider().coerceIn(0f, 1f)
                    translationY = (1f - reveal) * size.height
                    alpha = reveal
                }
                .clip(RoundedCornerShape(topStart = OtoRadii.QueueSheetTop, topEnd = OtoRadii.QueueSheetTop))
                .background(m3SurfaceBase().copy(alpha = 1f))
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 6.dp)
        ) {
            QueuePanel(
                currentTrack = currentTrack,
                priorityQueue = priorityQueue,
                upcomingTracks = upcomingTracks,
                onRemoveFromQueue = onRemoveFromQueue,
                onClearQueue = onClearQueue,
                onSelectTrack = onSelectTrack,
                scannedItemsMap = scannedItemsMap
            )
        }
    }
}
