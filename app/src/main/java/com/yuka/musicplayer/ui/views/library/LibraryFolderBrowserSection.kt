package com.yuka.musicplayer.ui.views.library

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import com.yuka.musicplayer.model.FolderBrowserSlice
import com.yuka.musicplayer.model.FolderSortField
import com.yuka.musicplayer.model.MusicFolderNode
import com.yuka.musicplayer.model.ScannedMusicItem
import com.yuka.musicplayer.model.SortOrder
import com.yuka.musicplayer.ui.common.StableList
import com.yuka.musicplayer.ui.common.StableRef
import com.yuka.musicplayer.ui.common.StableSet
import com.yuka.musicplayer.ui.components.glyphs.GlyphFolder
import com.yuka.musicplayer.ui.components.LibraryFastScroller
import com.yuka.musicplayer.ui.components.LocalListScrollStateFlow
import com.yuka.musicplayer.ui.components.LocalListThumbnailCoordinator
import com.yuka.musicplayer.ui.components.OtoSectionEyebrow
import com.yuka.musicplayer.ui.components.multiSelectDragSweep
import com.yuka.musicplayer.ui.components.nav.OtoLiquidGlassTopHeaderOverlay
import com.yuka.musicplayer.ui.components.rememberListScrollStateFlow
import com.yuka.musicplayer.ui.components.rememberListThumbnailCoordinator
import com.yuka.musicplayer.ui.theme.LocalAccentColor
import com.yuka.musicplayer.ui.theme.ModernSansFont
import com.yuka.musicplayer.ui.theme.OtoMotion
import com.yuka.musicplayer.ui.theme.m3OnSurface
import com.yuka.musicplayer.ui.theme.m3OnSurfaceVariant
import com.yuka.musicplayer.ui.theme.m3SurfaceContainerLow
import com.yuka.musicplayer.ui.theme.resolveGroupedPosition
import com.yuka.musicplayer.ui.views.library.LibraryUnconfiguredDirectoryState
import kotlinx.coroutines.launch
import java.io.File

@Immutable
private data class FolderPageSnapshot(
    val path: String,
    val subfolders: List<MusicFolderNode>,
    val directTracks: List<ScannedMusicItem>
)

@Composable
internal fun LibraryFolderBrowserSection(
    rawFolderSliceState: StableRef<FolderBrowserSlice>,
    subfoldersState: StableList<MusicFolderNode>,
    directTracksState: StableList<ScannedMusicItem>,
    isMusicDirectoryConfigured: Boolean,
    isScanning: Boolean,
    searchQuery: String,
    folderSortField: FolderSortField,
    folderSortOrder: SortOrder,
    onOpenFolderSortModal: () -> Unit,
    onPlayFolderTracks: ((List<File>, Boolean) -> Unit)?,
    currentFolderPlayableTracksState: StableList<File>,
    breadcrumbsState: StableList<File>,
    musicRootDirectoryState: StableRef<File>,
    onNavigateToFolder: (File) -> Unit,
    resolveFolderListState: (String) -> LazyListState,
    currentPlayingPath: String?,
    playlistSetState: StableSet<String>,
    isSelectionMode: Boolean,
    selectedFilePathsState: StableSet<String>,
    onToggleTrackSelection: (String) -> Unit,
    onSelectedFilePathsChange: (Set<String>) -> Unit = {},
    onTrackSelected: (ScannedMusicItem) -> Unit,
    onSelectFolderTrack: ((ScannedMusicItem, List<File>) -> Unit)? = null,
    onTrackLongPressed: (File) -> Unit,
    onChangeDirectory: () -> Unit,
    topContentPadding: Dp = 0.dp,
    bottomContentPadding: Dp = 0.dp,
    modifier: Modifier = Modifier
) {
    val rawFolderSlice = rawFolderSliceState.value
    val subfolders = subfoldersState.items
    val directTracks = directTracksState.items
    val currentFolderPlayableTracks = currentFolderPlayableTracksState.items
    val breadcrumbs = breadcrumbsState.items
    val musicRootDirectory = musicRootDirectoryState.value
    val playlistSet = playlistSetState.items
    val selectedFilePaths = selectedFilePathsState.items
    val accent = LocalAccentColor.current
    val haptic = LocalHapticFeedback.current
    val coroutineScope = rememberCoroutineScope()
    val currentOnPlayFolderTracks by rememberUpdatedState(onPlayFolderTracks)
    val playFolderWithHaptic: ((List<File>, Boolean) -> Unit)? = remember(onPlayFolderTracks != null) {
        if (onPlayFolderTracks == null) null
        else { files, shuffle ->
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            currentOnPlayFolderTracks?.invoke(files, shuffle)
        }
    }

    val density = LocalDensity.current
    var headerOverlayHeightPx by remember { mutableIntStateOf(0) }
    val headerListTopPadding = with(density) { headerOverlayHeightPx.toDp() }
        .coerceAtLeast(topContentPadding + 88.dp) + 6.dp

    Box(modifier = modifier.fillMaxSize()) {
        if (!isMusicDirectoryConfigured) {
            LibraryUnconfiguredDirectoryState(
                accent = accent,
                onChangeDirectory = onChangeDirectory,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(
                        top = headerListTopPadding,
                        bottom = bottomContentPadding,
                        start = 10.dp,
                        end = 10.dp
                    )
            )
        } else if (subfolders.isEmpty() && directTracks.isEmpty()) {
            EmptyFolderStateBox(
                isScanning = isScanning,
                searchQuery = searchQuery,
                accent = accent,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(
                        top = headerListTopPadding,
                        bottom = bottomContentPadding,
                        start = 10.dp,
                        end = 10.dp
                    )
            )
        } else {
            val surfaceLowColor = m3SurfaceContainerLow()
            val onSurfaceColor = m3OnSurface()
            val onSurfaceVariantColor = m3OnSurfaceVariant()
            val folderIconBg = accent.copy(alpha = 0.14f)
            val chevronColor = onSurfaceVariantColor.copy(alpha = 0.6f)
            val rowPalette = rememberLibraryTrackRowPalette()

            val activeFolderPath = breadcrumbs.lastOrNull()?.absolutePath ?: musicRootDirectory.absolutePath
            val pageSnapshot = remember(activeFolderPath, subfolders, directTracks) {
                FolderPageSnapshot(
                    path = activeFolderPath,
                    subfolders = subfolders,
                    directTracks = directTracks
                )
            }
            AnimatedContent(
                targetState = pageSnapshot,
                contentKey = { it.path },
                transitionSpec = {
                    OtoMotion.drilldownTransition(
                        forward = targetState.path.length >= initialState.path.length
                    ).using(null)
                },
                label = "folderNavigationTransition",
                modifier = Modifier.fillMaxSize()
            ) { page ->
                val pageSubfolders = page.subfolders
                val pageDirectTracks = page.directTracks
                val pageTotalItems = (if (pageSubfolders.isNotEmpty()) 1 + pageSubfolders.size else 0) +
                    (if (pageDirectTracks.isNotEmpty()) 1 + pageDirectTracks.size else 0)
                val pageListState = remember(page.path) { resolveFolderListState(page.path) }
                val scrollStateFlow = rememberListScrollStateFlow(pageListState)
                val thumbnailCoordinator = rememberListThumbnailCoordinator(pageListState)
                val currentOnToggleSelection by rememberUpdatedState(onToggleTrackSelection)
                val currentOnTrackSelected by rememberUpdatedState(onTrackSelected)
                val currentOnSelectFolderTrack by rememberUpdatedState(onSelectFolderTrack)
                val currentOnTrackLongPressed by rememberUpdatedState(onTrackLongPressed)
                val selectionProgress by animateFloatAsState(
                    targetValue = if (isSelectionMode) 1f else 0f,
                    animationSpec = tween(
                        durationMillis = if (isSelectionMode) OtoMotion.MicroEnterMs else OtoMotion.MicroExitMs,
                        easing = if (isSelectionMode) OtoMotion.EmphasizedDecelerate else OtoMotion.EmphasizedAccelerate
                    ),
                    label = "folderSelectionModeProgress"
                )
                var retainedSelectedPaths by remember { mutableStateOf(emptySet<String>()) }
                if (isSelectionMode && selectedFilePaths.isNotEmpty()) {
                    retainedSelectedPaths = selectedFilePaths
                } else if (!isSelectionMode && selectionProgress <= 0.001f && retainedSelectedPaths.isNotEmpty()) {
                    retainedSelectedPaths = emptySet()
                }
                val effectiveSelectedPaths = if (isSelectionMode) selectedFilePaths else retainedSelectedPaths
                val folderSelectablePaths = remember(pageDirectTracks) { pageDirectTracks.map { it.filePath } }

                CompositionLocalProvider(
                    LocalListScrollStateFlow provides scrollStateFlow,
                    LocalListThumbnailCoordinator provides thumbnailCoordinator
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        LazyColumn(
                            state = pageListState,
                            modifier = Modifier
                                .fillMaxSize()
                                .multiSelectDragSweep(
                                    enabled = isSelectionMode,
                                    listState = pageListState,
                                    selectablePaths = folderSelectablePaths,
                                    selectedPaths = selectedFilePaths,
                                    itemKeyToPath = { key ->
                                        (key as? String)?.takeIf { it.startsWith("track_") }?.removePrefix("track_")
                                    },
                                    onSelectedPathsChange = onSelectedFilePathsChange
                                ),
                            contentPadding = PaddingValues(
                                top = headerListTopPadding,
                                bottom = bottomContentPadding + 16.dp,
                                start = 10.dp,
                                end = 12.dp
                            )
                        ) {
                            if (pageSubfolders.isNotEmpty()) {
                                item(key = "section_subfolders_header", contentType = "folder_section_header") {
                                    OtoSectionEyebrow(
                                        text = "FOLDERS (${pageSubfolders.size})",
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp)
                                    )
                                }
                                itemsIndexed(
                                    items = pageSubfolders,
                                    key = { _, item -> "folder_${item.directoryPath}" },
                                    contentType = { _, _ -> "folder_node_row" }
                                ) { index, node ->
                                    FolderSubfolderCardRow(
                                        node = node,
                                        position = resolveGroupedPosition(index, pageSubfolders.size),
                                        hasTrailingGap = index < pageSubfolders.lastIndex,
                                        surfaceLowColor = surfaceLowColor,
                                        folderIconBg = folderIconBg,
                                        accent = accent,
                                        onSurfaceColor = onSurfaceColor,
                                        onSurfaceVariantColor = onSurfaceVariantColor,
                                        chevronColor = chevronColor,
                                        onNavigateToFolder = onNavigateToFolder,
                                        onPlayFolderTracks = playFolderWithHaptic
                                    )
                                }
                            }

                            if (pageDirectTracks.isNotEmpty()) {
                                item(key = "section_tracks_header", contentType = "folder_section_header") {
                                    OtoSectionEyebrow(
                                        text = "SONGS (${pageDirectTracks.size})",
                                        modifier = Modifier.padding(
                                            start = 6.dp,
                                            end = 6.dp,
                                            top = if (pageSubfolders.isNotEmpty()) 14.dp else 6.dp,
                                            bottom = 6.dp
                                        )
                                    )
                                }
                                itemsIndexed(
                                    items = pageDirectTracks,
                                    key = { _, it -> "track_${it.filePath}" },
                                    contentType = { _, _ -> "folder_track_row" }
                                ) { index, item ->
                                    val path = item.filePath
                                    val isPlaying = path == currentPlayingPath
                                    val isSelected = effectiveSelectedPaths.contains(path)
                                    val prevSelected = selectionProgress > 0.001f && index > 0 && effectiveSelectedPaths.contains(pageDirectTracks[index - 1].filePath)
                                    val nextSelected = selectionProgress > 0.001f && index < pageDirectTracks.lastIndex && effectiveSelectedPaths.contains(pageDirectTracks[index + 1].filePath)
                                    val inPlaylist = playlistSet.contains(path)
                                    val rowClick: () -> Unit = remember(path, isSelectionMode, pageDirectTracks) {
                                        {
                                            if (isSelectionMode) {
                                                currentOnToggleSelection(path)
                                            } else if (currentOnSelectFolderTrack != null) {
                                                val folderFiles = pageDirectTracks.filter { it.isSupported }
                                                    .map { it.file }
                                                    .ifEmpty { listOf(item.file) }
                                                currentOnSelectFolderTrack?.invoke(item, folderFiles)
                                            } else {
                                                currentOnTrackSelected(item)
                                            }
                                        }
                                    }
                                    val rowLongClick = remember(path, isSelectionMode) {
                                        {
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            if (isSelectionMode) currentOnToggleSelection(path)
                                            else currentOnTrackLongPressed(item.file)
                                        }
                                    }
                                    val rowMenuClick = remember(path) {
                                        {
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            currentOnTrackLongPressed(item.file)
                                        }
                                    }

                                    LibraryTrackRow(
                                        item = item,
                                        isPlaying = isPlaying,
                                        isSelected = isSelected,
                                        isSelectionMode = isSelectionMode,
                                        inPlaylist = inPlaylist,
                                        palette = rowPalette,
                                        selectionRole = resolveContiguousSelectionRole(isSelected, prevSelected, nextSelected),
                                        selectionModeProgress = selectionProgress,
                                        modifier = Modifier,
                                        onClick = rowClick,
                                        onLongClick = rowLongClick,
                                        onMenuClick = rowMenuClick
                                    )
                                }
                            }
                        }

                        val folderLetterProvider: (Int) -> String = remember(pageSubfolders, pageDirectTracks) {
                            { targetIndex ->
                                val subHeaderCount = if (pageSubfolders.isNotEmpty()) 1 else 0
                                val subTotal = subHeaderCount + pageSubfolders.size
                                val label = when {
                                    pageSubfolders.isNotEmpty() && targetIndex in 1..pageSubfolders.size -> pageSubfolders[targetIndex - 1].name
                                    pageDirectTracks.isNotEmpty() && targetIndex >= subTotal + 1 -> {
                                        val trackIdx = targetIndex - (subTotal + 1)
                                        pageDirectTracks.getOrNull(trackIdx)?.displayTitle ?: ""
                                    }
                                    else -> pageSubfolders.firstOrNull()?.name ?: pageDirectTracks.firstOrNull()?.displayTitle ?: ""
                                }
                                label.trimStart().firstOrNull { it.isLetter() }?.uppercaseChar()?.toString() ?: "#"
                            }
                        }

                        LibraryFastScroller(
                            lazyListState = pageListState,
                            itemCount = pageTotalItems,
                            letterProvider = folderLetterProvider,
                            onScrollToIndex = { targetIndex ->
                                coroutineScope.launch { pageListState.scrollToItem(targetIndex) }
                            },
                            modifier = Modifier
                                .align(Alignment.CenterEnd)
                                .padding(
                                    top = headerListTopPadding,
                                    bottom = bottomContentPadding + 8.dp
                                )
                        )
                    }
                }
            }
        }

        OtoLiquidGlassTopHeaderOverlay(
            topContentPadding = topContentPadding + 4.dp,
            onControlsHeightChangedPx = { headerOverlayHeightPx = it },
            featherTailDp = 20.dp,
            modifier = Modifier.align(Alignment.TopCenter)
        ) {
            FolderControlAndBreadcrumbBar(
                totalRecursiveMusicCount = rawFolderSlice.totalRecursiveMusicCount,
                isScanning = isScanning,
                folderSortField = folderSortField,
                folderSortOrder = folderSortOrder,
                currentFolderPlayableTracks = currentFolderPlayableTracks,
                breadcrumbs = breadcrumbs,
                musicRootDirectory = musicRootDirectory,
                accent = accent,
                onOpenFolderSortModal = onOpenFolderSortModal,
                onPlayFolderTracks = onPlayFolderTracks,
                onNavigateToFolder = onNavigateToFolder
            )
        }
    }
}

@Composable
private fun EmptyFolderStateBox(
    isScanning: Boolean,
    searchQuery: String,
    accent: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center
    ) {
        if (isScanning) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(horizontal = 24.dp)
            ) {
                CircularProgressIndicator(
                    color = accent,
                    modifier = Modifier.size(36.dp),
                    strokeWidth = 3.dp
                )
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = "Scanning folders...",
                    color = m3OnSurface(),
                    fontSize = 14.sp,
                    fontFamily = ModernSansFont,
                    fontWeight = FontWeight.Medium
                )
            }
        } else {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                GlyphFolder(color = m3OnSurfaceVariant().copy(alpha = 0.40f), modifier = Modifier.size(48.dp))
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = if (searchQuery.isNotEmpty()) "No matching folders or tracks" else "This folder is empty",
                    color = m3OnSurfaceVariant(),
                    fontSize = 14.sp,
                    fontFamily = ModernSansFont
                )
            }
        }
    }
}
