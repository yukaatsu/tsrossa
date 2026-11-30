package com.yuka.musicplayer.ui.views

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yuka.musicplayer.model.Playlist
import com.yuka.musicplayer.model.RepeatMode
import com.yuka.musicplayer.model.TrackInfo
import com.yuka.musicplayer.ui.components.GlyphArrowBack
import com.yuka.musicplayer.ui.components.GlyphClose
import com.yuka.musicplayer.ui.components.GlyphDelete
import com.yuka.musicplayer.ui.components.GlyphEdit
import com.yuka.musicplayer.ui.components.GlyphMoreVert
import com.yuka.musicplayer.ui.components.GlyphMusicNote
import com.yuka.musicplayer.ui.components.GlyphNowPlaying
import com.yuka.musicplayer.ui.components.GlyphPlay
import com.yuka.musicplayer.ui.components.GlyphPlaylists
import com.yuka.musicplayer.ui.components.GlyphQueue
import com.yuka.musicplayer.ui.components.GlyphRepeat
import com.yuka.musicplayer.ui.components.GlyphRepeatOne
import com.yuka.musicplayer.ui.components.GlyphSearch
import com.yuka.musicplayer.ui.components.GlyphShuffle
import com.yuka.musicplayer.ui.components.LocalListScrollStateFlow
import com.yuka.musicplayer.ui.components.OtoTonalButton
import com.yuka.musicplayer.ui.components.TactileBox
import com.yuka.musicplayer.ui.components.rememberListScrollStateFlow
import com.yuka.musicplayer.ui.components.dismissFocusOnOutsideTap
import com.yuka.musicplayer.ui.components.trackFocusBounds
import com.yuka.musicplayer.ui.theme.LocalAccentColor
import com.yuka.musicplayer.ui.theme.ModernSansFont
import com.yuka.musicplayer.ui.theme.OtoDisplayFont
import com.yuka.musicplayer.ui.theme.m3GlassBorder
import com.yuka.musicplayer.ui.theme.m3OnSurface
import com.yuka.musicplayer.ui.theme.m3OnSurfaceVariant
import com.yuka.musicplayer.ui.theme.m3SubtleFill
import com.yuka.musicplayer.ui.theme.m3SurfaceContainerHigh
import com.yuka.musicplayer.ui.theme.m3SurfaceContainerLow
import com.yuka.musicplayer.ui.theme.otoInputTextStyle
import com.yuka.musicplayer.ui.theme.resolveOnAccentColor
import com.yuka.musicplayer.util.FuzzySearchHelper
import com.yuka.musicplayer.util.TrackAlbumThumbnail
import com.yuka.musicplayer.util.TrackTitleParser
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import java.io.File

private val DetailControlPillShape = RoundedCornerShape(20.dp)
private val DetailTrackRowShape = RoundedCornerShape(16.dp)
private val HeroBannerShape = RoundedCornerShape(22.dp)
private val HeroCollageTileShape = RoundedCornerShape(14.dp)

@Immutable
private data class PlaylistTrackRowPalette(
    val accent: Color,
    val onSurface: Color,
    val onSurfaceVariant: Color,
    val playingRowBg: Color,
    val playingThumbBg: Color,
    val playingSubColor: Color,
    val idleThumbBg: Color
)

@Composable
private fun rememberPlaylistTrackRowPalette(): PlaylistTrackRowPalette {
    val accent = LocalAccentColor.current
    val onSurface = m3OnSurface()
    val onSurfaceVariant = m3OnSurfaceVariant()
    val idleThumbBg = m3SubtleFill(alpha = 0.08f)
    return remember(accent, onSurface, onSurfaceVariant, idleThumbBg) {
        PlaylistTrackRowPalette(
            accent = accent,
            onSurface = onSurface,
            onSurfaceVariant = onSurfaceVariant,
            playingRowBg = accent.copy(alpha = 0.13f),
            playingThumbBg = accent.copy(alpha = 0.22f),
            playingSubColor = accent.copy(alpha = 0.85f),
            idleThumbBg = idleThumbBg
        )
    }
}

@Composable
internal fun PlaylistDetailSection(
    playlist: Playlist,
    isCurrentPlaying: Boolean,
    currentTrack: TrackInfo?,
    repeatMode: RepeatMode,
    priorityQueueSize: Int,
    trackSearchQuery: String,
    onTrackSearchQueryChange: (String) -> Unit,
    onBackClick: () -> Unit,
    onClearPlaylist: (String) -> Unit,
    onRenamePlaylistClick: (Playlist) -> Unit,
    onPlayPlaylistSequential: (Playlist) -> Unit,
    onPlayPlaylistShuffled: (Playlist) -> Unit,
    onCycleRepeat: () -> Unit,
    onOpenQueue: () -> Unit,
    onFileSelected: (File, String) -> Unit,
    onFileRemoved: (String, String) -> Unit,
    onTrackLongPressed: (File) -> Unit,
    scannedItemsMap: Map<String, com.yuka.musicplayer.model.ScannedMusicItem> = emptyMap(),
    bottomContentPadding: Dp = 0.dp,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val focusManager = LocalFocusManager.current
    val accent = LocalAccentColor.current
    val onAccent = resolveOnAccentColor(accent)
    val currentTracks = playlist.trackPaths
    val listState = rememberLazyListState()
    var searchBounds by remember { mutableStateOf<Rect?>(null) }

    LaunchedEffect(listState) {
        snapshotFlow { listState.isScrollInProgress }
            .distinctUntilChanged()
            .filter { it }
            .collect { focusManager.clearFocus() }
    }

    val filteredTracks = remember(currentTracks, trackSearchQuery, scannedItemsMap) {
        val prepared = FuzzySearchHelper.prepareQuery(trackSearchQuery)
        if (prepared.isBlank) {
            currentTracks
        } else {
            FuzzySearchHelper.rankByResult(currentTracks) { path ->
                val cached = scannedItemsMap[path]
                if (cached != null) {
                    FuzzySearchHelper.scoreTrack(cached, prepared)
                } else {
                    val fileNameWithoutExt = path.substringAfterLast('/').substringBeforeLast('.')
                    val (parsedTitle, parsedArtist) = TrackTitleParser.parse(fileNameWithoutExt)
                    FuzzySearchHelper.scoreTrackFallback(
                        title = parsedTitle,
                        artist = parsedArtist,
                        fileNameWithoutExtension = fileNameWithoutExt,
                        query = prepared
                    )
                }
            }
        }
    }

    val rowPalette = rememberPlaylistTrackRowPalette()
    val scrollStateFlow = rememberListScrollStateFlow(listState)

    Column(
        modifier = modifier
            .fillMaxSize()
            .dismissFocusOnOutsideTap(focusManager = focusManager, activeInputBoundsProvider = { searchBounds })
            .padding(horizontal = 16.dp, vertical = 6.dp)
    ) {
        // Slim sticky navigation & playlist action bar (Hero collage scrolls off with the list)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            TactileBox(
                onClick = onBackClick,
                pressedScale = 0.94f,
                modifier = Modifier
                    .height(38.dp)
                    .clip(DetailControlPillShape)
                    .background(m3SurfaceContainerLow())
                    .border(1.dp, m3SubtleFill(alpha = 0.14f), DetailControlPillShape)
                    .padding(horizontal = 14.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    GlyphArrowBack(color = accent, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Playlists",
                        color = m3OnSurface(),
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = ModernSansFont
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (currentTracks.isNotEmpty()) {
                    TactileBox(
                        onClick = { onClearPlaylist(playlist.id) },
                        pressedScale = 0.92f,
                        modifier = Modifier
                            .height(38.dp)
                            .clip(DetailControlPillShape)
                            .background(m3SurfaceContainerLow())
                            .border(1.dp, m3SubtleFill(alpha = 0.14f), DetailControlPillShape)
                            .padding(horizontal = 12.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            GlyphDelete(color = Color(0xFFFF5252), modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = "Clear",
                                color = m3OnSurface(),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                fontFamily = ModernSansFont
                            )
                        }
                    }
                }

                TactileBox(
                    onClick = { onRenamePlaylistClick(playlist) },
                    pressedScale = 0.92f,
                    modifier = Modifier
                        .height(38.dp)
                        .clip(DetailControlPillShape)
                        .background(m3SurfaceContainerLow())
                        .border(1.dp, m3SubtleFill(alpha = 0.14f), DetailControlPillShape)
                        .padding(horizontal = 12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        GlyphEdit(color = accent, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = "Rename",
                            color = m3OnSurface(),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = ModernSansFont
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        CompositionLocalProvider(LocalListScrollStateFlow provides scrollStateFlow) {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentPadding = PaddingValues(bottom = bottomContentPadding + 16.dp)
            ) {
                item(key = "playlist_hero_header", contentType = "playlist_hero_header") {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        PlaylistHeroCard(
                            playlist = playlist,
                            trackCount = currentTracks.size,
                            currentTrack = currentTrack,
                            accent = accent
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OtoTonalButton(
                                text = "Play",
                                onClick = {
                                    if (currentTracks.isNotEmpty()) {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        onPlayPlaylistSequential(playlist)
                                    }
                                },
                                filled = true,
                                enabled = currentTracks.isNotEmpty(),
                                height = 48.dp,
                                cornerRadius = 24.dp,
                                leadingIcon = {
                                    GlyphPlay(color = onAccent, modifier = Modifier.size(17.dp), filled = true)
                                },
                                modifier = Modifier.weight(1f)
                            )

                            OtoTonalButton(
                                text = "Shuffle",
                                onClick = {
                                    if (currentTracks.isNotEmpty()) {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        onPlayPlaylistShuffled(playlist)
                                    }
                                },
                                filled = false,
                                enabled = currentTracks.isNotEmpty(),
                                height = 48.dp,
                                cornerRadius = 24.dp,
                                leadingIcon = {
                                    GlyphShuffle(color = accent, modifier = Modifier.size(17.dp))
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val isRepActive = repeatMode != RepeatMode.OFF
                            TactileBox(
                                onClick = onCycleRepeat,
                                pressedScale = 0.94f,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(36.dp)
                                    .clip(DetailControlPillShape)
                                    .background(if (isRepActive) accent.copy(alpha = 0.16f) else m3SurfaceContainerLow())
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    if (repeatMode == RepeatMode.ONE) {
                                        GlyphRepeatOne(color = accent, modifier = Modifier.size(14.dp))
                                    } else {
                                        GlyphRepeat(color = if (isRepActive) accent else m3OnSurfaceVariant(), modifier = Modifier.size(14.dp))
                                    }
                                    Spacer(modifier = Modifier.width(6.dp))
                                    val repText = when (repeatMode) {
                                        RepeatMode.OFF -> "Repeat"
                                        RepeatMode.ALL -> "Repeat All"
                                        RepeatMode.ONE -> "Repeat One"
                                    }
                                    Text(
                                        text = repText,
                                        color = if (isRepActive) accent else m3OnSurfaceVariant(),
                                        fontSize = 11.5.sp,
                                        fontFamily = ModernSansFont,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }

                            TactileBox(
                                onClick = onOpenQueue,
                                pressedScale = 0.94f,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(36.dp)
                                    .clip(DetailControlPillShape)
                                    .background(if (priorityQueueSize > 0) accent.copy(alpha = 0.16f) else m3SurfaceContainerLow())
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    GlyphQueue(color = if (priorityQueueSize > 0) accent else m3OnSurfaceVariant(), modifier = Modifier.size(14.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Queue ($priorityQueueSize)",
                                        color = if (priorityQueueSize > 0) accent else m3OnSurfaceVariant(),
                                        fontSize = 11.5.sp,
                                        fontFamily = ModernSansFont,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }

                        if (currentTracks.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(10.dp))
                            PlaylistDetailSearchBar(
                                query = trackSearchQuery,
                                onQueryChange = onTrackSearchQueryChange,
                                accent = accent,
                                modifier = Modifier.trackFocusBounds { searchBounds = it }
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                }

                if (currentTracks.isEmpty()) {
                    item(key = "playlist_empty_state", contentType = "playlist_empty_state") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 48.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                GlyphMusicNote(color = m3OnSurfaceVariant().copy(alpha = 0.40f), modifier = Modifier.size(48.dp))
                                Spacer(modifier = Modifier.height(10.dp))
                                Text(
                                    text = "This playlist is empty",
                                    color = m3OnSurface(),
                                    fontSize = 15.sp,
                                    fontFamily = ModernSansFont,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "Long-press a song in Songs or Folders to add it here",
                                    color = m3OnSurfaceVariant(),
                                    fontSize = 12.sp,
                                    fontFamily = ModernSansFont
                                )
                            }
                        }
                    }
                } else if (filteredTracks.isEmpty()) {
                    item(key = "playlist_no_matches", contentType = "playlist_no_matches") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 42.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "No matching songs",
                                color = m3OnSurfaceVariant(),
                                fontSize = 13.5.sp,
                                fontFamily = ModernSansFont
                            )
                        }
                    }
                } else {
                    items(
                        items = filteredTracks,
                        key = { it },
                        contentType = { "playlist_track_row" }
                    ) { path ->
                        val cachedItem = scannedItemsMap[path]
                        val isPlaying = path == currentTrack?.file?.absolutePath && isCurrentPlaying
                        val parsedTitle = cachedItem?.displayTitle?.ifEmpty { cachedItem.title }
                            ?: remember(path) {
                                val name = path.substringAfterLast('/').substringBeforeLast('.')
                                TrackTitleParser.parse(name).first
                            }
                        val secondary = cachedItem?.secondaryMetadata?.ifEmpty {
                            cachedItem.displayArtist.ifBlank { cachedItem.artist }
                        } ?: remember(path) {
                            val name = path.substringAfterLast('/').substringBeforeLast('.')
                            TrackTitleParser.parse(name).second.ifBlank { "Unknown Artist" }
                        }

                        PlaylistDetailTrackRow(
                            path = path,
                            knownLastModified = cachedItem?.dateModified ?: 0L,
                            title = parsedTitle,
                            subtitle = secondary,
                            isPlaying = isPlaying,
                            currentTrackArt = if (isPlaying) currentTrack?.coverArt else null,
                            palette = rowPalette,
                            onRowClick = { onFileSelected(cachedItem?.file ?: File(path), playlist.id) },
                            onRowLongClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onTrackLongPressed(cachedItem?.file ?: File(path))
                            },
                            onRemoveClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onFileRemoved(playlist.id, path)
                            },
                            onMenuClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onTrackLongPressed(cachedItem?.file ?: File(path))
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PlaylistHeroCard(
    playlist: Playlist,
    trackCount: Int,
    currentTrack: TrackInfo?,
    accent: Color
) {
    val previewPaths = remember(playlist.trackPaths) { playlist.trackPaths.take(4) }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(HeroBannerShape)
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        accent.copy(alpha = 0.24f),
                        m3SurfaceContainerHigh()
                    )
                )
            )
            .border(1.dp, m3GlassBorder(), HeroBannerShape)
            .padding(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(92.dp)
                    .clip(HeroCollageTileShape)
                    .background(m3SurfaceContainerHigh())
            ) {
                when {
                    previewPaths.isEmpty() -> {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            GlyphPlaylists(color = accent, modifier = Modifier.size(34.dp))
                        }
                    }
                    previewPaths.size < 4 -> {
                        TrackAlbumThumbnail(
                            filePath = previewPaths.first(),
                            isCurrentTrack = false,
                            currentTrackArt = currentTrack?.coverArt,
                            modifier = Modifier.fillMaxSize(),
                            cornerRadius = 14.dp,
                            containerColor = m3SurfaceContainerHigh()
                        ) {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                GlyphPlaylists(color = accent, modifier = Modifier.size(32.dp))
                            }
                        }
                    }
                    else -> {
                        Column(modifier = Modifier.fillMaxSize()) {
                            Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                                HeroCollageQuarter(previewPaths[0], currentTrack, accent, Modifier.weight(1f).fillMaxHeight())
                                HeroCollageQuarter(previewPaths[1], currentTrack, accent, Modifier.weight(1f).fillMaxHeight())
                            }
                            Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                                HeroCollageQuarter(previewPaths[2], currentTrack, accent, Modifier.weight(1f).fillMaxHeight())
                                HeroCollageQuarter(previewPaths[3], currentTrack, accent, Modifier.weight(1f).fillMaxHeight())
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = playlist.name,
                    color = m3OnSurface(),
                    fontSize = 21.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = OtoDisplayFont,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "$trackCount ${if (trackCount == 1) "song" else "songs"}",
                    color = m3OnSurfaceVariant(),
                    fontSize = 12.5.sp,
                    fontFamily = ModernSansFont
                )
            }
        }
    }
}

@Composable
private fun HeroCollageQuarter(
    cellPath: String,
    currentTrack: TrackInfo?,
    accent: Color,
    modifier: Modifier = Modifier
) {
    TrackAlbumThumbnail(
        filePath = cellPath,
        isCurrentTrack = currentTrack?.file?.absolutePath == cellPath,
        currentTrackArt = currentTrack?.coverArt,
        modifier = modifier,
        cornerRadius = 0.dp,
        containerColor = m3SurfaceContainerHigh()
    ) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            GlyphMusicNote(color = accent.copy(alpha = 0.6f), modifier = Modifier.size(16.dp))
        }
    }
}

@Composable
private fun PlaylistDetailSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(46.dp)
            .clip(RoundedCornerShape(23.dp))
            .background(m3SurfaceContainerLow())
            .border(1.dp, m3SubtleFill(alpha = 0.12f), RoundedCornerShape(23.dp))
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        GlyphSearch(color = accent, modifier = Modifier.size(16.dp))
        Spacer(modifier = Modifier.width(10.dp))

        Box(modifier = Modifier.weight(1f)) {
            if (query.isEmpty()) {
                Text(
                    text = "Search songs in playlist...",
                    color = m3OnSurfaceVariant().copy(alpha = 0.60f),
                    fontSize = 13.5.sp,
                    fontFamily = ModernSansFont
                )
            }
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                modifier = Modifier.fillMaxWidth(),
                textStyle = otoInputTextStyle(
                    color = m3OnSurface(),
                    fontSize = 13.5.sp,
                    fontFamily = ModernSansFont
                ),
                singleLine = true,
                cursorBrush = SolidColor(accent)
            )
        }

        if (query.isNotEmpty()) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .clickable { onQueryChange("") },
                contentAlignment = Alignment.Center
            ) {
                GlyphClose(color = m3OnSurfaceVariant(), modifier = Modifier.size(14.dp))
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PlaylistDetailTrackRow(
    path: String,
    knownLastModified: Long,
    title: String,
    subtitle: String,
    isPlaying: Boolean,
    currentTrackArt: android.graphics.Bitmap?,
    palette: PlaylistTrackRowPalette,
    onRowClick: () -> Unit,
    onRowLongClick: () -> Unit,
    onRemoveClick: () -> Unit,
    onMenuClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 72.dp)
            .clip(DetailTrackRowShape)
            .background(if (isPlaying) palette.playingRowBg else Color.Transparent)
            .then(
                if (isPlaying) {
                    Modifier.border(1.dp, palette.accent.copy(alpha = 0.24f), DetailTrackRowShape)
                } else {
                    Modifier
                }
            )
            .combinedClickable(
                onClick = onRowClick,
                onLongClick = onRowLongClick
            )
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        TrackAlbumThumbnail(
            filePath = path,
            isCurrentTrack = isPlaying,
            currentTrackArt = currentTrackArt,
            knownLastModified = knownLastModified,
            modifier = Modifier.size(50.dp),
            cornerRadius = 12.dp
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(if (isPlaying) palette.playingThumbBg else palette.idleThumbBg),
                contentAlignment = Alignment.Center
            ) {
                if (isPlaying) {
                    GlyphNowPlaying(color = palette.accent, modifier = Modifier.size(20.dp))
                } else {
                    GlyphMusicNote(color = palette.onSurfaceVariant, modifier = Modifier.size(20.dp))
                }
            }
        }

        Spacer(modifier = Modifier.width(14.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = if (isPlaying) palette.accent else palette.onSurface,
                fontFamily = ModernSansFont,
                fontWeight = if (isPlaying) FontWeight.Bold else FontWeight.SemiBold,
                fontSize = 15.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = subtitle,
                color = if (isPlaying) palette.playingSubColor else palette.onSurfaceVariant,
                fontSize = 12.5.sp,
                fontFamily = ModernSansFont,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .clickable(onClick = onRemoveClick),
            contentAlignment = Alignment.Center
        ) {
            GlyphClose(color = palette.onSurfaceVariant, modifier = Modifier.size(14.dp))
        }

        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .clickable(onClick = onMenuClick),
            contentAlignment = Alignment.Center
        ) {
            GlyphMoreVert(color = palette.onSurfaceVariant, modifier = Modifier.size(18.dp))
        }
    }
}
