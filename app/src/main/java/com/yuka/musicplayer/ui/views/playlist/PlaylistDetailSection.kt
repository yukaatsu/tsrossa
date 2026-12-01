package com.yuka.musicplayer.ui.views.playlist

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yuka.musicplayer.model.Playlist
import com.yuka.musicplayer.model.RepeatMode
import com.yuka.musicplayer.model.ScannedMusicItem
import com.yuka.musicplayer.model.TrackInfo
import com.yuka.musicplayer.ui.common.StableMap
import com.yuka.musicplayer.ui.common.StableSet
import com.yuka.musicplayer.ui.components.multiSelectDragSweep
import com.yuka.musicplayer.ui.components.glyphs.GlyphMusicNote
import com.yuka.musicplayer.ui.components.LocalListScrollStateFlow
import com.yuka.musicplayer.ui.components.LocalListThumbnailCoordinator
import com.yuka.musicplayer.ui.components.nav.OtoLiquidGlassTopHeaderOverlay
import com.yuka.musicplayer.ui.components.rememberListScrollStateFlow
import com.yuka.musicplayer.ui.components.rememberListThumbnailCoordinator
import com.yuka.musicplayer.ui.theme.LocalAccentColor
import com.yuka.musicplayer.ui.theme.ModernSansFont
import com.yuka.musicplayer.ui.theme.OtoMotion
import com.yuka.musicplayer.ui.theme.m3OnSurface
import com.yuka.musicplayer.ui.theme.m3OnSurfaceVariant
import com.yuka.musicplayer.ui.theme.resolveOnAccentColor
import com.yuka.musicplayer.ui.views.library.resolveContiguousSelectionRole
import com.yuka.musicplayer.util.TrackTitleParser
import java.io.File

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun PlaylistDetailSection(
    playlist: Playlist,
    isCurrentPlaying: Boolean,
    currentTrack: TrackInfo?,
    repeatMode: RepeatMode,
    priorityQueueSize: Int,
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
    scannedItemsMapState: StableMap<String, ScannedMusicItem> = StableMap(emptyMap()),
    isSelectionMode: Boolean = false,
    selectedFilePathsState: StableSet<String> = StableSet(emptySet()),
    onToggleTrackSelection: (String) -> Unit = {},
    onSelectedFilePathsChange: (Set<String>) -> Unit = {},
    onVisibleSelectablePathsChanged: (List<String>) -> Unit = {},
    isDetailActive: Boolean = true,
    topContentPadding: Dp = 0.dp,
    bottomContentPadding: Dp = 0.dp,
    modifier: Modifier = Modifier
) {
    val scannedItemsMap = scannedItemsMapState.items
    val selectedFilePaths = selectedFilePathsState.items
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val accent = LocalAccentColor.current
    val onAccent = resolveOnAccentColor(accent)
    val currentTracks = playlist.trackPaths
    val listState = rememberLazyListState()
    val currentOnFileSelected by rememberUpdatedState(onFileSelected)
    val currentOnFileRemoved by rememberUpdatedState(onFileRemoved)
    val currentOnTrackLongPressed by rememberUpdatedState(onTrackLongPressed)
    val currentOnToggleSelection by rememberUpdatedState(onToggleTrackSelection)

    LaunchedEffect(isDetailActive, isSelectionMode, currentTracks) {
        if (!isDetailActive) return@LaunchedEffect
        onVisibleSelectablePathsChanged(if (isSelectionMode) currentTracks else emptyList())
    }

    val selectionProgress by animateFloatAsState(
        targetValue = if (isSelectionMode) 1f else 0f,
        animationSpec = tween(
            durationMillis = if (isSelectionMode) OtoMotion.MicroEnterMs else OtoMotion.MicroExitMs,
            easing = if (isSelectionMode) OtoMotion.EmphasizedDecelerate else OtoMotion.EmphasizedAccelerate
        ),
        label = "playlistSelectionModeProgress"
    )
    var retainedSelectedPaths by remember { mutableStateOf(emptySet<String>()) }
    if (isSelectionMode && selectedFilePaths.isNotEmpty()) {
        retainedSelectedPaths = selectedFilePaths
    } else if (!isSelectionMode && selectionProgress <= 0.001f && retainedSelectedPaths.isNotEmpty()) {
        retainedSelectedPaths = emptySet()
    }
    val effectiveSelectedPaths = if (isSelectionMode) selectedFilePaths else retainedSelectedPaths

    val rowPalette = rememberPlaylistTrackRowPalette()
    val scrollStateFlow = rememberListScrollStateFlow(listState)
    val thumbnailCoordinator = rememberListThumbnailCoordinator(listState)
    val collapseThresholdPx = with(density) { 160.dp.toPx().coerceAtLeast(1f) }
    val collapseFraction by remember(collapseThresholdPx) {
        derivedStateOf {
            if (listState.firstVisibleItemIndex > 0) 1f
            else (listState.firstVisibleItemScrollOffset / collapseThresholdPx).coerceIn(0f, 1f)
        }
    }
    var headerHeightPx by remember { mutableIntStateOf(0) }
    val headerContentTopPad = if (headerHeightPx > 0) {
        with(density) { headerHeightPx.toDp() } + 8.dp
    } else {
        topContentPadding + 50.dp
    }

    LaunchedEffect(playlist.id) {
        listState.scrollToItem(0)
    }

    Box(modifier = modifier.fillMaxSize()) {
        CompositionLocalProvider(
            LocalListScrollStateFlow provides scrollStateFlow,
            LocalListThumbnailCoordinator provides thumbnailCoordinator
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp)
                    .multiSelectDragSweep(
                        enabled = isSelectionMode,
                        listState = listState,
                        selectablePaths = currentTracks,
                        selectedPaths = selectedFilePaths,
                        itemKeyToPath = { key ->
                            val s = key as? String
                            if (s != null && s != "playlist_hero_header" && s != "playlist_empty_state") s else null
                        },
                        onSelectedPathsChange = onSelectedFilePathsChange
                    ),
                contentPadding = PaddingValues(top = headerContentTopPad, bottom = bottomContentPadding + 16.dp)
            ) {
                item(key = "playlist_hero_header", contentType = "playlist_hero_header") {
                    PlaylistHeroHeader(
                        playlist = playlist,
                        trackCount = currentTracks.size,
                        currentTrack = currentTrack,
                        repeatMode = repeatMode,
                        priorityQueueSize = priorityQueueSize,
                        accent = accent,
                        onAccent = onAccent,
                        scannedItemsMap = scannedItemsMap,
                        scrollPxProvider = {
                            if (listState.firstVisibleItemIndex > 0) collapseThresholdPx
                            else listState.firstVisibleItemScrollOffset.toFloat()
                        },
                        collapseFractionProvider = { collapseFraction },
                        onPlaySequential = { onPlayPlaylistSequential(playlist) },
                        onPlayShuffled = { onPlayPlaylistShuffled(playlist) },
                        onCycleRepeat = onCycleRepeat,
                        onOpenQueue = onOpenQueue
                    )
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
                } else {
                    items(
                        items = currentTracks,
                        key = { it },
                        contentType = { "playlist_track_row" }
                    ) { path ->
                        val cachedItem = scannedItemsMap[path]
                        val isPlaying = path == currentTrack?.file?.absolutePath && isCurrentPlaying
                        val isSelected = effectiveSelectedPaths.contains(path)
                        val rowIdx = currentTracks.indexOf(path)
                        val prevSelected = selectionProgress > 0.001f && rowIdx > 0 && effectiveSelectedPaths.contains(currentTracks[rowIdx - 1])
                        val nextSelected = selectionProgress > 0.001f && rowIdx in 0 until currentTracks.lastIndex && effectiveSelectedPaths.contains(currentTracks[rowIdx + 1])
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

                        val onRowClick = remember(path, cachedItem, playlist.id, isSelectionMode) {
                            {
                                if (isSelectionMode) currentOnToggleSelection(path)
                                else currentOnFileSelected(cachedItem?.file ?: File(path), playlist.id)
                            }
                        }
                        val onRowLongClick = remember(path, cachedItem, isSelectionMode) {
                            {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                if (isSelectionMode) currentOnToggleSelection(path)
                                else currentOnTrackLongPressed(cachedItem?.file ?: File(path))
                            }
                        }
                        val onRemoveClick = remember(path, playlist.id) {
                            {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                currentOnFileRemoved(playlist.id, path)
                            }
                        }
                        val onMenuClick = remember(path, cachedItem) {
                            {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                currentOnTrackLongPressed(cachedItem?.file ?: File(path))
                            }
                        }

                        PlaylistDetailTrackRow(
                            path = path,
                            knownLastModified = cachedItem?.dateModified ?: 0L,
                            title = parsedTitle,
                            subtitle = secondary,
                            isPlaying = isPlaying,
                            palette = rowPalette,
                            onRowClick = onRowClick,
                            onRowLongClick = onRowLongClick,
                            onRemoveClick = onRemoveClick,
                            onMenuClick = onMenuClick,
                            isSelected = isSelected,
                            isSelectionMode = isSelectionMode,
                            selectionModeProgress = selectionProgress,
                            selectionRole = resolveContiguousSelectionRole(isSelected, prevSelected, nextSelected),
                            modifier = Modifier.animateItemPlacement()
                        )
                    }
                }
            }
        }

        OtoLiquidGlassTopHeaderOverlay(
            topContentPadding = topContentPadding,
            onControlsHeightChangedPx = { headerHeightPx = it },
            modifier = Modifier.align(Alignment.TopCenter)
        ) {
            Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                PlaylistDetailTopBar(
                    hasTracks = currentTracks.isNotEmpty(),
                    accent = accent,
                    collapseFractionProvider = { collapseFraction },
                    onBackClick = onBackClick,
                    onPlaySequential = { onPlayPlaylistSequential(playlist) },
                    onPlayShuffled = { onPlayPlaylistShuffled(playlist) },
                    onClearClick = { onClearPlaylist(playlist.id) },
                    onRenameClick = { onRenamePlaylistClick(playlist) }
                )
            }
        }
    }
}
