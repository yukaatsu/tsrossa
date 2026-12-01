package com.yuka.musicplayer.ui.views.library

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.yuka.musicplayer.model.ScannedMusicItem
import com.yuka.musicplayer.model.SortField
import com.yuka.musicplayer.model.SortOrder
import com.yuka.musicplayer.ui.common.StableList
import com.yuka.musicplayer.ui.common.StableSet
import com.yuka.musicplayer.ui.state.PrecomputedFlatLibrary
import com.yuka.musicplayer.ui.components.LibraryFastScroller
import com.yuka.musicplayer.ui.components.LocalListScrollStateFlow
import com.yuka.musicplayer.ui.components.LocalListThumbnailCoordinator
import com.yuka.musicplayer.ui.components.OtoSectionEyebrow
import com.yuka.musicplayer.ui.components.multiSelectDragSweep
import com.yuka.musicplayer.ui.components.nav.OtoLiquidGlassTopHeaderOverlay
import com.yuka.musicplayer.ui.components.rememberListScrollStateFlow
import com.yuka.musicplayer.ui.components.rememberListThumbnailCoordinator
import com.yuka.musicplayer.ui.theme.LocalAccentColor
import com.yuka.musicplayer.ui.theme.OtoMotion
import com.yuka.musicplayer.ui.views.library.LibraryUnconfiguredDirectoryState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@Composable
internal fun LibraryAllSongsSection(
    filteredItemsState: StableList<ScannedMusicItem>,
    isMusicDirectoryConfigured: Boolean,
    isScanning: Boolean,
    searchQuery: String,
    musicRootDirectory: File,
    isAllFilesAccessGranted: Boolean,
    onRequestAllFilesAccess: () -> Unit,
    onRefresh: () -> Unit,
    onChangeDirectory: () -> Unit,
    sortField: SortField,
    sortOrder: SortOrder,
    onOpenSortModal: () -> Unit,
    onShufflePlay: () -> Unit,
    showFilterChips: Boolean,
    onToggleFilterChips: () -> Unit,
    filterArtist: String?,
    filterGenre: String?,
    filterAlbum: String?,
    filterYear: String?,
    filterFormat: String?,
    onOpenFilterCategory: (String) -> Unit,
    onClearArtist: () -> Unit,
    onClearGenre: () -> Unit,
    onClearAlbum: () -> Unit,
    onClearYear: () -> Unit,
    onClearFormat: () -> Unit,
    lazyListState: LazyListState,
    letterProvider: (Int) -> String,
    currentPlayingPath: String?,
    playlistSetState: StableSet<String>,
    isSelectionMode: Boolean,
    selectedFilePathsState: StableSet<String>,
    onToggleTrackSelection: (String) -> Unit,
    onSelectedFilePathsChange: (Set<String>) -> Unit = {},
    onTrackSelected: (ScannedMusicItem) -> Unit,
    onTrackLongPressed: (File) -> Unit,
    precomputedFlatLibrary: PrecomputedFlatLibrary? = null,
    topContentPadding: Dp = 0.dp,
    bottomContentPadding: Dp = 0.dp,
    modifier: Modifier = Modifier
) {
    val filteredItems = filteredItemsState.items
    val playlistSet = playlistSetState.items
    val selectedFilePaths = selectedFilePathsState.items
    val accent = LocalAccentColor.current
    val haptic = LocalHapticFeedback.current
    val coroutineScope = rememberCoroutineScope()
    val density = LocalDensity.current
    var headerOverlayHeightPx by remember { mutableIntStateOf(0) }
    val headerListTopPadding = with(density) { headerOverlayHeightPx.toDp() }
        .coerceAtLeast(topContentPadding + 48.dp) + 6.dp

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
        } else if (filteredItems.isEmpty()) {
            val hasActiveQueryOrFilter = searchQuery.isNotEmpty() ||
                filterArtist != null ||
                filterGenre != null ||
                filterAlbum != null ||
                filterYear != null ||
                filterFormat != null
            LibraryEmptyDiagnostics(
                isScanning = isScanning,
                hasActiveQueryOrFilter = hasActiveQueryOrFilter,
                musicRootDirectory = musicRootDirectory,
                isAllFilesAccessGranted = isAllFilesAccessGranted,
                accent = accent,
                onRequestAllFilesAccess = onRequestAllFilesAccess,
                onRefresh = onRefresh,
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
        } else {
            val rowPalette = rememberLibraryTrackRowPalette()
            val scrollStateFlow = rememberListScrollStateFlow(lazyListState)
            val thumbnailCoordinator = rememberListThumbnailCoordinator(lazyListState)
            val currentOnToggleSelection by rememberUpdatedState(onToggleTrackSelection)
            val currentOnTrackSelected by rememberUpdatedState(onTrackSelected)
            val currentOnTrackLongPressed by rememberUpdatedState(onTrackLongPressed)

            val precomputedMatch = remember(precomputedFlatLibrary, filteredItems, sortField, searchQuery) {
                if (searchQuery.isEmpty() &&
                    precomputedFlatLibrary != null &&
                    precomputedFlatLibrary.sourceItems === filteredItems &&
                    precomputedFlatLibrary.sortField == sortField
                ) {
                    precomputedFlatLibrary.entries
                } else {
                    null
                }
            }
            val retainedEntriesHolder = remember { arrayOf<List<LibrarySongListEntry>>(emptyList()) }
            val smallListEntries = remember(precomputedMatch, filteredItems, sortField) {
                if (precomputedMatch == null && filteredItems.size <= 200) {
                    LibrarySortPresentation.buildFlatLibraryEntries(filteredItems, sortField)
                } else {
                    null
                }
            }
            val computedLargeEntries by produceState<List<LibrarySongListEntry>?>(
                initialValue = null,
                filteredItems,
                sortField,
                precomputedMatch
            ) {
                if (precomputedMatch != null || filteredItems.size <= 200) {
                    value = null
                    return@produceState
                }
                val next = withContext(Dispatchers.Default) {
                    LibrarySortPresentation.buildFlatLibraryEntries(filteredItems, sortField)
                }
                retainedEntriesHolder[0] = next
                value = next
            }
            val fastEntries = precomputedMatch ?: smallListEntries
            if (fastEntries != null) {
                retainedEntriesHolder[0] = fastEntries
            }
            val flatEntries = fastEntries ?: computedLargeEntries ?: retainedEntriesHolder[0]

            val flatLetterProvider: (Int) -> String = remember(flatEntries, filteredItems, letterProvider) {
                { flatIndex ->
                    when (val entry = flatEntries.getOrNull(flatIndex)) {
                        is LibrarySongListEntry.GroupHeader -> entry.fastScrollLabel
                        is LibrarySongListEntry.TrackEntry -> letterProvider(entry.sourceIndex)
                        null -> "#"
                    }
                }
            }

            val selectionProgress by animateFloatAsState(
                targetValue = if (isSelectionMode) 1f else 0f,
                animationSpec = tween(
                    durationMillis = if (isSelectionMode) OtoMotion.MicroEnterMs else OtoMotion.MicroExitMs,
                    easing = if (isSelectionMode) OtoMotion.EmphasizedDecelerate else OtoMotion.EmphasizedAccelerate
                ),
                label = "allSongsSelectionModeProgress"
            )
            var retainedSelectedPaths by remember { mutableStateOf(emptySet<String>()) }
            if (isSelectionMode && selectedFilePaths.isNotEmpty()) {
                retainedSelectedPaths = selectedFilePaths
            } else if (!isSelectionMode && selectionProgress <= 0.001f && retainedSelectedPaths.isNotEmpty()) {
                retainedSelectedPaths = emptySet()
            }
            val effectiveSelectedPaths = if (isSelectionMode) selectedFilePaths else retainedSelectedPaths
            val selectablePathsList = remember(filteredItems) { filteredItems.map { it.filePath } }
            val sweepKeyToPath = remember(flatEntries) {
                flatEntries.filterIsInstance<LibrarySongListEntry.TrackEntry>().associate { it.stableKey to it.item.filePath }
            }

            CompositionLocalProvider(
                LocalListScrollStateFlow provides scrollStateFlow,
                LocalListThumbnailCoordinator provides thumbnailCoordinator
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    LazyColumn(
                        state = lazyListState,
                        modifier = Modifier
                            .fillMaxSize()
                            .multiSelectDragSweep(
                                enabled = isSelectionMode,
                                listState = lazyListState,
                                selectablePaths = selectablePathsList,
                                selectedPaths = selectedFilePaths,
                                itemKeyToPath = { key -> sweepKeyToPath[key] },
                                onSelectedPathsChange = onSelectedFilePathsChange
                            ),
                        contentPadding = PaddingValues(
                            top = headerListTopPadding,
                            bottom = bottomContentPadding + 16.dp,
                            start = 10.dp,
                            end = 12.dp
                        )
                    ) {
                        itemsIndexed(
                            items = flatEntries,
                            key = { _, it -> it.stableKey },
                            contentType = { _, entry ->
                                if (entry is LibrarySongListEntry.GroupHeader) "group_header" else "library_track_row"
                            }
                        ) { flatIndex, entry ->
                            when (entry) {
                                is LibrarySongListEntry.GroupHeader -> {
                                    OtoSectionEyebrow(
                                        text = entry.label,
                                        modifier = Modifier.padding(
                                            start = 6.dp,
                                            end = 6.dp,
                                            top = if (entry === flatEntries.firstOrNull()) 2.dp else 10.dp,
                                            bottom = 4.dp
                                        )
                                    )
                                }
                                is LibrarySongListEntry.TrackEntry -> {
                                    val item = entry.item
                                    val path = item.filePath
                                    val isPlaying = path == currentPlayingPath
                                    val isSelected = effectiveSelectedPaths.contains(path)
                                    val prevEntry = flatEntries.getOrNull(flatIndex - 1) as? LibrarySongListEntry.TrackEntry
                                    val nextEntry = flatEntries.getOrNull(flatIndex + 1) as? LibrarySongListEntry.TrackEntry
                                    val prevSelected = selectionProgress > 0.001f && prevEntry != null && effectiveSelectedPaths.contains(prevEntry.item.filePath)
                                    val nextSelected = selectionProgress > 0.001f && nextEntry != null && effectiveSelectedPaths.contains(nextEntry.item.filePath)
                                    val inPlaylist = playlistSet.contains(path)
                                    val rowClick = remember(path, isSelectionMode) {
                                        {
                                            if (isSelectionMode) currentOnToggleSelection(path)
                                            else currentOnTrackSelected(item)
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
                                        subtitleOverride = entry.subtitle,
                                        selectionModeProgress = selectionProgress,
                                        modifier = Modifier,
                                        onClick = rowClick,
                                        onLongClick = rowLongClick,
                                        onMenuClick = rowMenuClick
                                    )
                                }
                            }
                        }
                    }

                    LibraryFastScroller(
                        lazyListState = lazyListState,
                        itemCount = flatEntries.size,
                        letterProvider = flatLetterProvider,
                        onScrollToIndex = { targetIndex ->
                            coroutineScope.launch {
                                lazyListState.scrollToItem(targetIndex)
                            }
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

        OtoLiquidGlassTopHeaderOverlay(
            topContentPadding = topContentPadding + 4.dp,
            onControlsHeightChangedPx = { headerOverlayHeightPx = it },
            featherTailDp = 20.dp,
            modifier = Modifier.align(Alignment.TopCenter)
        ) {
            LibraryAllSongsControlBar(
                songCount = filteredItems.size,
                isScanning = isScanning,
                sortField = sortField,
                sortOrder = sortOrder,
                showFilterChips = showFilterChips,
                filterArtist = filterArtist,
                filterGenre = filterGenre,
                filterAlbum = filterAlbum,
                filterYear = filterYear,
                filterFormat = filterFormat,
                accent = accent,
                onOpenSortModal = onOpenSortModal,
                onShufflePlay = onShufflePlay,
                onToggleFilterChips = onToggleFilterChips,
                onOpenFilterCategory = onOpenFilterCategory,
                onClearArtist = onClearArtist,
                onClearGenre = onClearGenre,
                onClearAlbum = onClearAlbum,
                onClearYear = onClearYear,
                onClearFormat = onClearFormat
            )
        }
    }
}
