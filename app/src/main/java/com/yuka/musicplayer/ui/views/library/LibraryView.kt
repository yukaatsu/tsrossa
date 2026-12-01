package com.yuka.musicplayer.ui.views.library

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.yuka.musicplayer.model.FolderBrowserSlice
import com.yuka.musicplayer.model.FolderSortField
import com.yuka.musicplayer.model.LibraryTabMode
import com.yuka.musicplayer.model.ScannedMusicItem
import com.yuka.musicplayer.model.SortField
import com.yuka.musicplayer.model.SortOrder
import com.yuka.musicplayer.model.TrackInfo
import com.yuka.musicplayer.model.ViewState
import com.yuka.musicplayer.ui.common.StableList
import com.yuka.musicplayer.ui.common.StableRef
import com.yuka.musicplayer.ui.common.StableSet
import com.yuka.musicplayer.ui.navigation.LocalActiveMainTabState
import com.yuka.musicplayer.ui.state.PrecomputedFlatLibrary
import com.yuka.musicplayer.util.scanner.FolderBrowserSliceBuilder
import com.yuka.musicplayer.util.FuzzySearchHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Material 3 Glassmorphic Library Screen coordinating All Songs and Folders tabs,
 * multi-selection, sorting, category filtering, and back-navigation stack.
 */
@Composable
internal fun LibraryView(
    musicRootDirectoryState: StableRef<File>,
    scannedItemsState: StableList<ScannedMusicItem>,
    isScanning: Boolean,
    currentTrackState: StableRef<TrackInfo?>,
    playlistSetState: StableSet<String>,
    searchQuery: String,
    sortField: SortField = SortField.TITLE,
    sortOrder: SortOrder = SortOrder.ASCENDING,
    isMusicDirectoryConfigured: Boolean = true,
    isAllFilesAccessGranted: Boolean = true,
    onRequestAllFilesAccess: () -> Unit = {},
    onSelectSortField: ((SortField, SortOrder) -> Unit)? = null,
    onShufflePlay: () -> Unit = {},
    onRefresh: () -> Unit,
    onChangeDirectory: () -> Unit,
    onTrackSelected: (ScannedMusicItem) -> Unit,
    onSelectFolderTrack: ((ScannedMusicItem, List<File>) -> Unit)? = null,
    onTrackLongPressed: (File) -> Unit,
    initialSelectedFileState: StableRef<File?> = StableRef(null),
    onConsumedInitialSelectedFile: () -> Unit = {},
    isNowPlayingVisible: Boolean = false,
    onPlayFolderTracks: ((List<File>, Boolean) -> Unit)? = null,
    forcedTab: LibraryTabMode? = null,
    externalIsSelectionMode: Boolean? = null,
    onExternalSelectionModeChange: ((Boolean) -> Unit)? = null,
    externalSelectedFilePathsState: StableSet<String>? = null,
    onExternalSelectedFilePathsChange: ((Set<String>) -> Unit)? = null,
    onVisibleSelectablePathsChanged: ((List<String>) -> Unit)? = null,
    isTabActive: Boolean = true,
    isSearchOpen: Boolean = false,
    precomputedRootFolderSliceState: StableRef<FolderBrowserSlice?> = StableRef(null),
    precomputedFlatLibrary: PrecomputedFlatLibrary? = null,
    topContentPadding: Dp = 0.dp,
    bottomContentPadding: Dp = 0.dp,
    modifier: Modifier = Modifier
) {
    val musicRootDirectory = musicRootDirectoryState.value
    val scannedItems = scannedItemsState.items
    val currentTrack = currentTrackState.value
    val initialSelectedFile = initialSelectedFileState.value
    val externalSelectedFilePaths = externalSelectedFilePathsState?.items
    val precomputedRootFolderSlice = precomputedRootFolderSliceState.value
    val focusManager = LocalFocusManager.current
    val lazyListState = rememberLazyListState()

    val localSelectedTab by rememberSaveable { mutableStateOf(LibraryTabMode.ALL_SONGS) }
    val selectedTab = forcedTab ?: localSelectedTab
    var currentFolderDirectory by remember(musicRootDirectory) { mutableStateOf(musicRootDirectory) }
    val folderListStates = remember(musicRootDirectory) { LinkedHashMap<String, LazyListState>() }
    val resolveFolderListState: (String) -> LazyListState = remember(folderListStates) {
        { path -> folderListStates.getOrPut(path) { LazyListState() } }
    }
    val activeFolderStateKey = currentFolderDirectory.absolutePath
    val folderLazyListState = remember(activeFolderStateKey, folderListStates) {
        resolveFolderListState(activeFolderStateKey)
    }
    var folderSortField by rememberSaveable { mutableStateOf(FolderSortField.NAME) }
    var folderSortOrder by rememberSaveable { mutableStateOf(SortOrder.ASCENDING) }
    var showFolderSortModal by remember { mutableStateOf(false) }

    LaunchedEffect(searchQuery) {
        if (lazyListState.firstVisibleItemIndex > 0 || lazyListState.firstVisibleItemScrollOffset > 0) {
            lazyListState.scrollToItem(0)
        }
        if (folderLazyListState.firstVisibleItemIndex > 0 || folderLazyListState.firstVisibleItemScrollOffset > 0) {
            folderLazyListState.scrollToItem(0)
        }
    }

    var localSelectionMode by remember { mutableStateOf(false) }
    var localSelectedFilePaths by remember { mutableStateOf(setOf<String>()) }
    val isSelectionMode = externalIsSelectionMode ?: localSelectionMode
    val selectedFilePaths = externalSelectedFilePaths ?: localSelectedFilePaths
    val currentSelectionModeChange by rememberUpdatedState(onExternalSelectionModeChange)
    val currentSelectedPathsChange by rememberUpdatedState(onExternalSelectedFilePathsChange)
    val currentSelectedPathsState by rememberUpdatedState(selectedFilePaths)
    val setSelectionMode: (Boolean) -> Unit = remember {
        { enabled ->
            localSelectionMode = enabled
            currentSelectionModeChange?.invoke(enabled)
        }
    }
    val setSelectedFilePaths: (Set<String>) -> Unit = remember {
        { next ->
            localSelectedFilePaths = next
            currentSelectedPathsChange?.invoke(next)
        }
    }

    LaunchedEffect(initialSelectedFile) {
        if (initialSelectedFile != null) {
            setSelectionMode(true)
            setSelectedFilePaths(selectedFilePaths + initialSelectedFile.absolutePath)
            onConsumedInitialSelectedFile()
        }
    }

    var showSortModal by remember { mutableStateOf(false) }
    var activeFilterCategory by remember { mutableStateOf<String?>(null) }
    var showFilterChips by rememberSaveable { mutableStateOf(false) }
    var filterArtist by remember { mutableStateOf<String?>(null) }
    var filterGenre by remember { mutableStateOf<String?>(null) }
    var filterAlbum by remember { mutableStateOf<String?>(null) }
    var filterYear by remember { mutableStateOf<String?>(null) }
    var filterFormat by remember { mutableStateOf<String?>(null) }

    val filteredItems = remember(
        selectedTab, scannedItems, searchQuery,
        filterArtist, filterGenre, filterAlbum, filterYear, filterFormat
    ) {
        if (selectedTab != LibraryTabMode.ALL_SONGS) emptyList()
        else LibraryFilterAndFolderState.filterAndRankAllSongs(
            scannedItems = scannedItems,
            searchQuery = searchQuery,
            filterArtist = filterArtist,
            filterGenre = filterGenre,
            filterAlbum = filterAlbum,
            filterYear = filterYear,
            filterFormat = filterFormat
        )
    }

    val letterProvider: (Int) -> String = remember(filteredItems, sortField) {
        { targetIndex ->
            if (targetIndex in filteredItems.indices) {
                LibrarySortPresentation.formatFastScrollLabel(filteredItems[targetIndex], sortField)
            } else "#"
        }
    }

    val isInsideSubfolder = remember(musicRootDirectory, currentFolderDirectory, selectedTab) {
        selectedTab == LibraryTabMode.FOLDERS &&
            LibraryFilterAndFolderState.isInsideSubfolder(musicRootDirectory, currentFolderDirectory)
    }
    val breadcrumbs = remember(musicRootDirectory, currentFolderDirectory, selectedTab) {
        if (selectedTab != LibraryTabMode.FOLDERS) emptyList()
        else LibraryFilterAndFolderState.buildBreadcrumbs(musicRootDirectory, currentFolderDirectory)
    }

    val isAtRootFolder = currentFolderDirectory.absolutePath == musicRootDirectory.absolutePath
    val producedFolderSlice by produceState<FolderBrowserSlice?>(
        initialValue = if (isAtRootFolder) precomputedRootFolderSlice else null,
        selectedTab, musicRootDirectory, currentFolderDirectory, scannedItems, precomputedRootFolderSlice
    ) {
        if (selectedTab != LibraryTabMode.FOLDERS) return@produceState
        if (isAtRootFolder && precomputedRootFolderSlice != null) {
            value = precomputedRootFolderSlice
            return@produceState
        }
        value = withContext(Dispatchers.Default) {
            FolderBrowserSliceBuilder.buildFolderBrowserSliceUnordered(
                rootDir = musicRootDirectory,
                currentDir = currentFolderDirectory,
                scannedItems = scannedItems
            )
        }
    }
    val rawFolderSlice = producedFolderSlice ?: precomputedRootFolderSlice.takeIf { isAtRootFolder } ?: FolderBrowserSlice(
        currentDirectory = currentFolderDirectory,
        isRoot = isAtRootFolder,
        parentDirectory = if (isAtRootFolder) null else currentFolderDirectory.parentFile,
        subfolders = emptyList(),
        directTracks = emptyList(),
        allRecursivePlayableFiles = emptyList(),
        totalDirectMusicCount = 0,
        totalRecursiveMusicCount = 0
    )

    val sortedSubfolders = remember(selectedTab, rawFolderSlice.subfolders, folderSortField, folderSortOrder) {
        if (selectedTab != LibraryTabMode.FOLDERS) emptyList()
        else FolderBrowserSliceBuilder.sortFolderNodes(rawFolderSlice.subfolders, folderSortField, folderSortOrder)
    }
    val searchFilteredSubfolders = remember(selectedTab, sortedSubfolders, searchQuery) {
        if (selectedTab != LibraryTabMode.FOLDERS) emptyList()
        else LibraryFilterAndFolderState.filterSubfolders(sortedSubfolders, searchQuery)
    }
    val searchFilteredDirectTracks = remember(selectedTab, rawFolderSlice.directTracks, searchQuery) {
        if (selectedTab != LibraryTabMode.FOLDERS) emptyList()
        else if (searchQuery.isBlank()) rawFolderSlice.directTracks
        else FuzzySearchHelper.rankTracks(rawFolderSlice.directTracks, searchQuery)
    }

    val activeMainTab = LocalActiveMainTabState.current?.value
    val expectedMainTab = if (selectedTab == LibraryTabMode.ALL_SONGS) ViewState.LIBRARY else ViewState.FOLDERS
    val isTabCurrentlyActive = (if (activeMainTab != null) activeMainTab == expectedMainTab else isTabActive) && !isSearchOpen

    LaunchedEffect(isTabCurrentlyActive, selectedTab, isSelectionMode, filteredItems, searchFilteredDirectTracks) {
        if (!isTabCurrentlyActive) return@LaunchedEffect
        if (!isSelectionMode) {
            onVisibleSelectablePathsChanged?.invoke(emptyList())
        } else {
            val visiblePaths = when (selectedTab) {
                LibraryTabMode.ALL_SONGS -> filteredItems.map { it.filePath }
                LibraryTabMode.FOLDERS -> searchFilteredDirectTracks.map { it.filePath }
            }
            onVisibleSelectablePathsChanged?.invoke(visiblePaths)
        }
    }

    val hasActiveCategoryFilters = filterArtist != null ||
        filterGenre != null || filterAlbum != null || filterYear != null || filterFormat != null

    LibraryTabScopedBackHandlers(
        fallbackIsTabActive = isTabActive,
        selectedTab = selectedTab,
        isNowPlayingVisible = isNowPlayingVisible,
        isSelectionMode = isSelectionMode,
        searchQuery = searchQuery,
        hasActiveCategoryFilters = hasActiveCategoryFilters,
        isInsideSubfolder = isInsideSubfolder,
        onClearCategoryFilters = {
            filterArtist = null
            filterGenre = null
            filterAlbum = null
            filterYear = null
            filterFormat = null
        },
        onNavigateParentFolder = {
            currentFolderDirectory = LibraryFilterAndFolderState.resolveParentOrRoot(musicRootDirectory, currentFolderDirectory)
        }
    )

    LaunchedEffect(lazyListState, folderLazyListState) {
        snapshotFlow { lazyListState.isScrollInProgress || folderLazyListState.isScrollInProgress }
            .distinctUntilChanged()
            .filter { it }
            .collect { focusManager.clearFocus() }
    }

    val onToggleTrackSelection: (String) -> Unit = remember {
        { path ->
            val current = currentSelectedPathsState
            val next = if (current.contains(path)) current - path else current + path
            setSelectedFilePaths(next)
            if (next.isEmpty()) setSelectionMode(false)
        }
    }
    val openSortModalCallback = remember { { showSortModal = true } }
    val toggleFilterChipsCallback = remember { { showFilterChips = !showFilterChips } }
    val openFilterCategoryCallback = remember { { cat: String -> activeFilterCategory = cat } }
    val clearArtistCallback = remember { { filterArtist = null } }
    val clearGenreCallback = remember { { filterGenre = null } }
    val clearAlbumCallback = remember { { filterAlbum = null } }
    val clearYearCallback = remember { { filterYear = null } }
    val clearFormatCallback = remember { { filterFormat = null } }
    val openFolderSortModalCallback = remember { { showFolderSortModal = true } }
    val navigateToFolderCallback = remember { { dir: File -> currentFolderDirectory = dir } }

    val filteredItemsWrapper = remember(filteredItems) { StableList(filteredItems) }
    val activeSelectedPathsWrapper = externalSelectedFilePathsState
        ?: remember(localSelectedFilePaths) { StableSet(localSelectedFilePaths) }
    val rawFolderSliceWrapper = remember(rawFolderSlice) { StableRef(rawFolderSlice) }
    val subfoldersWrapper = remember(searchFilteredSubfolders) { StableList(searchFilteredSubfolders) }
    val directTracksWrapper = remember(searchFilteredDirectTracks) { StableList(searchFilteredDirectTracks) }
    val playableTracksWrapper = remember(rawFolderSlice.allRecursivePlayableFiles) {
        StableList(rawFolderSlice.allRecursivePlayableFiles)
    }
    val breadcrumbsWrapper = remember(breadcrumbs) { StableList(breadcrumbs) }

    Box(
        modifier = modifier.fillMaxSize()
    ) {
        if (selectedTab == LibraryTabMode.ALL_SONGS) {
            LibraryAllSongsSection(
                filteredItemsState = filteredItemsWrapper,
                isMusicDirectoryConfigured = isMusicDirectoryConfigured,
                isScanning = isScanning,
                searchQuery = searchQuery,
                musicRootDirectory = musicRootDirectory,
                isAllFilesAccessGranted = isAllFilesAccessGranted,
                onRequestAllFilesAccess = onRequestAllFilesAccess,
                onRefresh = onRefresh,
                onChangeDirectory = onChangeDirectory,
                sortField = sortField,
                sortOrder = sortOrder,
                onOpenSortModal = openSortModalCallback,
                onShufflePlay = onShufflePlay,
                showFilterChips = showFilterChips,
                onToggleFilterChips = toggleFilterChipsCallback,
                filterArtist = filterArtist,
                filterGenre = filterGenre,
                filterAlbum = filterAlbum,
                filterYear = filterYear,
                filterFormat = filterFormat,
                onOpenFilterCategory = openFilterCategoryCallback,
                onClearArtist = clearArtistCallback,
                onClearGenre = clearGenreCallback,
                onClearAlbum = clearAlbumCallback,
                onClearYear = clearYearCallback,
                onClearFormat = clearFormatCallback,
                lazyListState = lazyListState,
                letterProvider = letterProvider,
                currentPlayingPath = currentTrack?.file?.absolutePath,
                playlistSetState = playlistSetState,
                isSelectionMode = isSelectionMode,
                selectedFilePathsState = activeSelectedPathsWrapper,
                onToggleTrackSelection = onToggleTrackSelection,
                onSelectedFilePathsChange = setSelectedFilePaths,
                onTrackSelected = onTrackSelected,
                onTrackLongPressed = onTrackLongPressed,
                precomputedFlatLibrary = precomputedFlatLibrary,
                topContentPadding = topContentPadding,
                bottomContentPadding = bottomContentPadding
            )
        } else {
            LibraryFolderBrowserSection(
                rawFolderSliceState = rawFolderSliceWrapper,
                subfoldersState = subfoldersWrapper,
                directTracksState = directTracksWrapper,
                isMusicDirectoryConfigured = isMusicDirectoryConfigured,
                isScanning = isScanning,
                searchQuery = searchQuery,
                folderSortField = folderSortField,
                folderSortOrder = folderSortOrder,
                onOpenFolderSortModal = openFolderSortModalCallback,
                onPlayFolderTracks = onPlayFolderTracks,
                currentFolderPlayableTracksState = playableTracksWrapper,
                breadcrumbsState = breadcrumbsWrapper,
                musicRootDirectoryState = musicRootDirectoryState,
                onNavigateToFolder = navigateToFolderCallback,
                resolveFolderListState = resolveFolderListState,
                currentPlayingPath = currentTrack?.file?.absolutePath,
                playlistSetState = playlistSetState,
                isSelectionMode = isSelectionMode,
                selectedFilePathsState = activeSelectedPathsWrapper,
                onToggleTrackSelection = onToggleTrackSelection,
                onSelectedFilePathsChange = setSelectedFilePaths,
                onTrackSelected = onTrackSelected,
                onSelectFolderTrack = onSelectFolderTrack,
                onTrackLongPressed = onTrackLongPressed,
                onChangeDirectory = onChangeDirectory,
                topContentPadding = topContentPadding,
                bottomContentPadding = bottomContentPadding
            )
        }
    }

    LibraryModalSheetsHost(
        selectedTab = selectedTab,
        scannedItems = scannedItems,
        showSortModal = showSortModal,
        sortField = sortField,
        sortOrder = sortOrder,
        activeFilterCategory = activeFilterCategory,
        filterArtist = filterArtist,
        filterGenre = filterGenre,
        filterAlbum = filterAlbum,
        filterYear = filterYear,
        filterFormat = filterFormat,
        showFolderSortModal = showFolderSortModal,
        folderSortField = folderSortField,
        folderSortOrder = folderSortOrder,
        onDismissSortModal = { showSortModal = false },
        onApplySort = { field, order -> onSelectSortField?.invoke(field, order) },
        onDismissFilterCategory = { activeFilterCategory = null },
        onSelectFilterOption = { category, selected ->
            when (category) {
                "Artist" -> filterArtist = selected
                "Genre" -> filterGenre = selected
                "Album" -> filterAlbum = selected
                "Year" -> filterYear = selected
                "Format" -> filterFormat = selected
            }
        },
        onDismissFolderSortModal = { showFolderSortModal = false },
        onApplyFolderSort = { field, order ->
            folderSortField = field
            folderSortOrder = order
            showFolderSortModal = false
        }
    )
}

@Composable
private fun LibraryTabScopedBackHandlers(
    fallbackIsTabActive: Boolean,
    selectedTab: LibraryTabMode,
    isNowPlayingVisible: Boolean,
    isSelectionMode: Boolean,
    searchQuery: String,
    hasActiveCategoryFilters: Boolean,
    isInsideSubfolder: Boolean,
    onClearCategoryFilters: () -> Unit,
    onNavigateParentFolder: () -> Unit
) {
    val activeMainTab = LocalActiveMainTabState.current?.value
    val isTabCurrentlyActive = when (activeMainTab) {
        null -> fallbackIsTabActive
        else -> when (selectedTab) {
            LibraryTabMode.ALL_SONGS -> activeMainTab == ViewState.LIBRARY
            LibraryTabMode.FOLDERS -> activeMainTab == ViewState.FOLDERS
        }
    }

    BackHandler(
        enabled = isTabCurrentlyActive &&
            !isNowPlayingVisible &&
            !isSelectionMode &&
            selectedTab == LibraryTabMode.ALL_SONGS &&
            hasActiveCategoryFilters,
        onBack = onClearCategoryFilters
    )

    BackHandler(
        enabled = isTabCurrentlyActive &&
            !isNowPlayingVisible &&
            !isSelectionMode &&
            searchQuery.isEmpty() &&
            selectedTab == LibraryTabMode.FOLDERS &&
            isInsideSubfolder,
        onBack = onNavigateParentFolder
    )
}
