package com.yuka.musicplayer.ui.dialogs

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yuka.musicplayer.model.ScannedMusicItem
import com.yuka.musicplayer.model.TrackInfo
import com.yuka.musicplayer.ui.components.GlyphClose
import com.yuka.musicplayer.ui.components.GlyphMusicNote
import com.yuka.musicplayer.ui.components.GlyphNowPlaying
import com.yuka.musicplayer.ui.components.GlyphQueue
import com.yuka.musicplayer.ui.components.GlyphSearch
import com.yuka.musicplayer.ui.components.OtoGroupedCard
import com.yuka.musicplayer.ui.components.OtoSectionEyebrow
import com.yuka.musicplayer.ui.components.TactileBox
import com.yuka.musicplayer.ui.theme.GroupedCardPosition
import com.yuka.musicplayer.ui.theme.LocalAccentColor
import com.yuka.musicplayer.ui.theme.ModernSansFont
import com.yuka.musicplayer.ui.theme.OtoDisplayFont
import com.yuka.musicplayer.ui.theme.m3OnSurface
import com.yuka.musicplayer.ui.theme.m3OnSurfaceVariant
import com.yuka.musicplayer.ui.theme.m3SubtleFill
import com.yuka.musicplayer.ui.theme.m3SurfaceContainerLow
import com.yuka.musicplayer.ui.theme.resolveOnAccentColor
import com.yuka.musicplayer.util.FuzzySearchHelper
import com.yuka.musicplayer.util.TrackTitleParser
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

    fun getTrackMetadata(file: File): Pair<String, String> {
        val scanned = scannedItemsMap[file.absolutePath]
        if (scanned != null) {
            val t = scanned.displayTitle.ifBlank { scanned.title }.trim().ifEmpty { file.nameWithoutExtension }
            val a = scanned.displayArtist.ifBlank { scanned.artist }.trim().ifEmpty { "Unknown Artist" }
            return t to a
        }
        val (parsedTitle, parsedArtist) = TrackTitleParser.parse(file.nameWithoutExtension.ifEmpty { file.name })
        val finalTitle = parsedTitle.ifEmpty { file.nameWithoutExtension }
        val finalArtist = parsedArtist.ifEmpty { "Unknown Artist" }
        return finalTitle to finalArtist
    }

    fun rankQueueFiles(
        files: List<File>,
        prepared: FuzzySearchHelper.PreparedQuery
    ): List<Pair<Int, File>> {
        val indexed = files.mapIndexed { idx, file -> idx to file }
        if (prepared.isBlank) return indexed
        return FuzzySearchHelper.rankByResult(indexed) { (_, file) ->
            val scanned = scannedItemsMap[file.absolutePath]
            if (scanned != null) {
                FuzzySearchHelper.scoreTrack(scanned, prepared)
            } else {
                val (title, artist) = getTrackMetadata(file)
                val cleanArtist = if (artist == "Unknown Artist") "" else artist
                FuzzySearchHelper.scoreTrackFallback(
                    title = title,
                    artist = cleanArtist,
                    fileNameWithoutExtension = file.nameWithoutExtension,
                    query = prepared
                )
            }
        }
    }

    val filteredPriorityQueue = remember(priorityQueue, queueSearchQuery, scannedItemsMap) {
        rankQueueFiles(priorityQueue, FuzzySearchHelper.prepareQuery(queueSearchQuery))
    }

    val filteredUpcomingTracks = remember(upcomingTracks, queueSearchQuery, scannedItemsMap) {
        rankQueueFiles(upcomingTracks, FuzzySearchHelper.prepareQuery(queueSearchQuery))
    }

    val totalQueuedCount = priorityQueue.size + upcomingTracks.size

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 4.dp)
    ) {
        // Oto ca.xml Header Bar (70.dp generous rhythm)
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
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(Color(0xFFFF5252).copy(alpha = 0.14f))
                        .padding(horizontal = 12.dp, vertical = 7.dp)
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

        // M3E Search Bar Pill (48.dp)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(m3SurfaceContainerLow())
                .border(1.dp, m3SubtleFill(alpha = 0.14f), RoundedCornerShape(24.dp))
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            GlyphSearch(
                color = accent,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Box(modifier = Modifier.weight(1f)) {
                if (queueSearchQuery.isEmpty()) {
                    Text(
                        text = "Search queue...",
                        color = m3OnSurfaceVariant().copy(alpha = 0.55f),
                        fontFamily = ModernSansFont,
                        fontSize = 13.5.sp
                    )
                }
                BasicTextField(
                    value = queueSearchQuery,
                    onValueChange = { queueSearchQuery = it },
                    singleLine = true,
                    textStyle = com.yuka.musicplayer.ui.theme.otoInputTextStyle(
                        color = m3OnSurface(),
                        fontFamily = ModernSansFont,
                        fontSize = 13.5.sp
                    ),
                    cursorBrush = SolidColor(accent),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            if (queueSearchQuery.isNotEmpty()) {
                TactileBox(
                    onClick = { queueSearchQuery = "" },
                    pressedScale = 0.85f,
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                ) {
                    GlyphClose(
                        color = m3OnSurfaceVariant(),
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Now Playing Card
        if (currentTrack != null) {
            OtoSectionEyebrow(text = "NOW PLAYING", modifier = Modifier.padding(horizontal = 4.dp))
            Spacer(modifier = Modifier.height(6.dp))
            OtoGroupedCard(
                position = GroupedCardPosition.SINGLE,
                containerColor = accent.copy(alpha = 0.13f)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val cover = currentTrack.coverArt
                    if (cover != null) {
                        Image(
                            bitmap = cover.asImageBitmap(),
                            contentDescription = "Now Playing Cover",
                            modifier = Modifier
                                .size(46.dp)
                                .clip(RoundedCornerShape(12.dp)),
                            contentScale = ContentScale.Crop
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(accent.copy(alpha = 0.20f)),
                            contentAlignment = Alignment.Center
                        ) {
                            GlyphMusicNote(color = accent, modifier = Modifier.size(22.dp))
                        }
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = currentTrack.title,
                            color = m3OnSurface(),
                            fontFamily = ModernSansFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = currentTrack.artist,
                            color = accent.copy(alpha = 0.85f),
                            fontFamily = ModernSansFont,
                            fontWeight = FontWeight.Medium,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    GlyphNowPlaying(color = accent, modifier = Modifier.size(18.dp))
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
        }

        // Scrollable Content + Floating "Current" Jump Pill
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
                // Priority Queue Section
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
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(m3SurfaceContainerLow())
                                    .padding(14.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "No matches in priority queue",
                                    color = m3OnSurfaceVariant().copy(alpha = 0.60f),
                                    fontFamily = ModernSansFont,
                                    fontSize = 12.sp
                                )
                            }
                            Spacer(modifier = Modifier.height(16.dp))
                        }
                    } else {
                        items(
                            items = filteredPriorityQueue,
                            key = { (idx, file) -> "priority_${idx}_${file.absolutePath}" }
                        ) { (idx, file) ->
                            val (title, artist) = getTrackMetadata(file)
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

                // Upcoming in Playlist / Folder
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
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(m3SurfaceContainerLow())
                                    .padding(14.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "No matches in upcoming tracks",
                                    color = m3OnSurfaceVariant().copy(alpha = 0.60f),
                                    fontFamily = ModernSansFont,
                                    fontSize = 12.sp
                                )
                            }
                        }
                    } else {
                        items(
                            items = filteredUpcomingTracks,
                            key = { (idx, file) -> "upcoming_${idx}_${file.absolutePath}" }
                        ) { (_, file) ->
                            val (title, artist) = getTrackMetadata(file)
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
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(accent)
                        .padding(horizontal = 16.dp, vertical = 9.dp)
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