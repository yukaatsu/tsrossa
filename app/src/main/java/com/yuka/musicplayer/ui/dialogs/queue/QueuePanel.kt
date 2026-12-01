package com.yuka.musicplayer.ui.dialogs.queue

import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yuka.musicplayer.model.ScannedMusicItem
import com.yuka.musicplayer.model.TrackInfo
import com.yuka.musicplayer.ui.components.glyphs.GlyphQueue
import com.yuka.musicplayer.ui.components.OtoSearchBarPill
import com.yuka.musicplayer.ui.components.OtoSectionEyebrow
import com.yuka.musicplayer.ui.components.glyphs.TactileBox
import com.yuka.musicplayer.ui.theme.LocalAccentColor
import com.yuka.musicplayer.ui.theme.ModernSansFont
import com.yuka.musicplayer.ui.theme.OtoDisplayFont
import com.yuka.musicplayer.ui.theme.m3OnSurface
import com.yuka.musicplayer.ui.theme.m3OnSurfaceVariant
import com.yuka.musicplayer.ui.theme.m3SurfaceContainerLow
import com.yuka.musicplayer.ui.theme.resolveOnAccentColor
import com.yuka.musicplayer.util.FuzzySearchHelper
import kotlinx.coroutines.launch
import java.io.File

@Composable
fun QueuePanel(
    currentTrack: TrackInfo?,
    priorityQueue: List<File>,
    upcomingTracks: List<File>,
    onRemoveFromQueue: (Int) -> Unit,
    onClearQueue: () -> Unit,
    onSelectTrack: (File) -> Unit,
    scannedItemsMap: Map<String, ScannedMusicItem> = emptyMap()
) {
    val accent = LocalAccentColor.current
    val onAccent = resolveOnAccentColor(accent)
    var queueSearchQuery by remember { mutableStateOf("") }
    val queueListState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()
    val showJumpToCurrent by remember {
        derivedStateOf { queueListState.firstVisibleItemIndex > 2 }
    }

    LaunchedEffect(queueSearchQuery) {
        if (queueListState.firstVisibleItemIndex > 0 || queueListState.firstVisibleItemScrollOffset > 0) {
            queueListState.scrollToItem(0)
        }
    }

    val preparedQuery = remember(queueSearchQuery) {
        FuzzySearchHelper.prepareQuery(queueSearchQuery)
    }
    val filteredPriorityQueue = remember(priorityQueue, preparedQuery, scannedItemsMap) {
        QueueFilterHelper.rankQueueFiles(priorityQueue, preparedQuery, scannedItemsMap)
    }
    val filteredUpcomingTracks = remember(upcomingTracks, preparedQuery, scannedItemsMap) {
        QueueFilterHelper.rankQueueFiles(upcomingTracks, preparedQuery, scannedItemsMap)
    }
    val totalQueuedCount = priorityQueue.size + upcomingTracks.size

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 4.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .padding(horizontal = 4.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(accent.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    GlyphQueue(color = accent, modifier = Modifier.size(19.dp))
                }
                Column {
                    Text(
                        text = "Up next",
                        color = m3OnSurface(),
                        fontFamily = OtoDisplayFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 20.sp
                    )
                    Text(
                        text = "$totalQueuedCount ${if (totalQueuedCount == 1) "song" else "songs"} queued",
                        color = m3OnSurfaceVariant(),
                        fontFamily = ModernSansFont,
                        fontSize = 11.5.sp
                    )
                }
            }

            if (priorityQueue.isNotEmpty()) {
                TactileBox(
                    onClick = onClearQueue,
                    pressedScale = 0.92f,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 7.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(Color(0xFFFF5252).copy(alpha = 0.14f))
                ) {
                    Text(
                        text = "Clear Queue",
                        color = Color(0xFFFF5252),
                        fontFamily = ModernSansFont,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 11.5.sp
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        OtoSearchBarPill(
            query = queueSearchQuery,
            onQueryChange = { queueSearchQuery = it },
            placeholder = "Search queue..."
        )

        Spacer(modifier = Modifier.height(10.dp))

        if (currentTrack != null) {
            QueueNowPlayingBanner(currentTrack = currentTrack, accent = accent)
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            LazyColumn(
                state = queueListState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 24.dp)
            ) {
                if (priorityQueue.isNotEmpty()) {
                    val pCountLabel = if (queueSearchQuery.isNotBlank() && filteredPriorityQueue.size != priorityQueue.size) {
                        "UP NEXT (${filteredPriorityQueue.size}/${priorityQueue.size})"
                    } else {
                        "UP NEXT (${priorityQueue.size})"
                    }
                    item {
                        OtoSectionEyebrow(text = pCountLabel, modifier = Modifier.padding(horizontal = 4.dp))
                        Spacer(modifier = Modifier.height(6.dp))
                    }

                    if (filteredPriorityQueue.isEmpty()) {
                        item {
                            EmptyQueueFilterPlaceholder("No matches in priority queue")
                            Spacer(modifier = Modifier.height(16.dp))
                        }
                    } else {
                        items(
                            items = filteredPriorityQueue,
                            key = { (idx, file) -> "priority_${idx}_${file.absolutePath}" }
                        ) { (idx, file) ->
                            val (title, artist) = QueueFilterHelper.resolveTrackDisplay(file, scannedItemsMap)
                            QueueTrackRow(
                                file = file,
                                title = title,
                                artist = artist,
                                accentColor = accent,
                                isPriority = true,
                                onSelectTrack = onSelectTrack,
                                onRemoveFromQueue = { onRemoveFromQueue(idx) }
                            )
                        }
                        item { Spacer(modifier = Modifier.height(16.dp)) }
                    }
                }

                if (upcomingTracks.isNotEmpty()) {
                    val upCountLabel = if (queueSearchQuery.isNotBlank() && filteredUpcomingTracks.size != upcomingTracks.size) {
                        "UPCOMING (${filteredUpcomingTracks.size}/${upcomingTracks.size})"
                    } else {
                        "UPCOMING (${upcomingTracks.size})"
                    }
                    item {
                        OtoSectionEyebrow(text = upCountLabel, modifier = Modifier.padding(horizontal = 4.dp))
                        Spacer(modifier = Modifier.height(6.dp))
                    }

                    if (filteredUpcomingTracks.isEmpty()) {
                        item {
                            EmptyQueueFilterPlaceholder("No matches in upcoming tracks")
                        }
                    } else {
                        items(
                            items = filteredUpcomingTracks,
                            key = { (idx, file) -> "upcoming_${idx}_${file.absolutePath}" }
                        ) { (_, file) ->
                            val (title, artist) = QueueFilterHelper.resolveTrackDisplay(file, scannedItemsMap)
                            QueueTrackRow(
                                file = file,
                                title = title,
                                artist = artist,
                                accentColor = accent,
                                isPriority = false,
                                onSelectTrack = onSelectTrack,
                                onRemoveFromQueue = null
                            )
                        }
                    }
                }
            }

            androidx.compose.animation.AnimatedVisibility(
                visible = showJumpToCurrent,
                enter = fadeIn() + scaleIn(initialScale = 0.85f),
                exit = fadeOut() + scaleOut(targetScale = 0.85f),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 4.dp, bottom = 12.dp)
            ) {
                TactileBox(
                    onClick = {
                        coroutineScope.launch { queueListState.animateScrollToItem(0) }
                    },
                    pressedScale = 0.92f,
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 9.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(accent)
                ) {
                    Text(
                        text = "Current",
                        color = onAccent,
                        fontFamily = OtoDisplayFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyQueueFilterPlaceholder(message: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(m3SurfaceContainerLow())
            .padding(14.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = message,
            color = m3OnSurfaceVariant().copy(alpha = 0.60f),
            fontFamily = ModernSansFont,
            fontSize = 12.sp
        )
    }
}
