package com.yuka.musicplayer.ui.views

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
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
import com.yuka.musicplayer.player.PrecomputedFlatLibrary
import com.yuka.musicplayer.ui.dialogs.FilterSelectionModalSheet
import com.yuka.musicplayer.ui.dialogs.FolderSortModalSheet
import com.yuka.musicplayer.ui.dialogs.LibrarySortModalSheet
import com.yuka.musicplayer.util.FuzzySearchHelper
import com.yuka.musicplayer.util.MusicScannerHelper
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import java.io.File

/**
 * Material 3 Glassmorphic Library Screen:
 * - Search bar with Fuzzy Search (`FuzzySearchHelper`), folder picker & refresh actions.
 * - Multi-selection mode (Select All, Bulk to Playlist, Bulk Delete with warning).
 * - Sort Modal Sheet supporting 11 SortField criteria with Ascending/Descending order.
 * - Shuffle button to shuffle play library tracks.
 * - Category Filter chips (Artist, Genre, Album, Year, Format).
 * - Fast Scrollbar with A–Z bubble indicator.
 * - Flat track rows with real artwork thumbnails and 3-dot context menu.
 */
@Composable
internal fun LibraryView(
    musicRootDirectory: File,
    scannedItems: List<ScannedMusicItem>,
    isScanning: Boolean,
    currentTrack: TrackInfo?,
    playlistSet: Set<String>,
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
    onTrackLongPressed: (File) -> Unit,
    initialSelectedFile: File? = null,
    onConsumedInitialSelectedFile: () -> Unit = {},
    isNowPlayingVisible: Boolean = false,
    onPlayFolderTracks: ((List<File>, Boolean) -> Unit)? = null,
    forcedTab: LibraryTabMode? = null,
    externalIsSelectionMode: Boolean? = null,
    onExternalSelectionModeChange: ((Boolean) -> Unit)? = null,
    externalSelectedFilePaths: Set<String>? = null,
    onExternalSelectedFilePathsChange: ((Set<String>) -> Unit)? = null,
    onVisibleSelectablePathsChanged: ((List<String>) -> Unit)? = null,
    isTabActive: Boolean = true,
    precomputedRootFolderSlice: FolderBrowserSlice? = null,
    precomputedFlatLibrary: PrecomputedFlatLibrary? = null,
    topContentPadding: Dp = 0.dp,
    bottomContentPadding: Dp = 0.dp,
    modifier: Modifier = Modifier
) {
    val focusManager = LocalFocusManager.current
    val lazyListState = rememberLazyListState()

    // Library Tab Mode State (All Songs vs Folders)
    var localSelectedTab by rememberSaveable { mutableStateOf(LibraryTabMode.ALL_SONGS) }
    val selectedTab = forcedTab ?: localSelectedTab
    var currentFolderDirectory by remember(musicRootDirectory) { mutableStateOf(musicRootDirectory) }
    val folderListStates = remember(musicRootDirectory) { LinkedHashMap<String, LazyListState>() }
    val activeFolderStateKey = currentFolderDirectory.absolutePath
    val folderLazyListState = remember(activeFolderStateKey, musicRootDirectory) {
        folderListStates.getOrPut(activeFolderStateKey) { LazyListState() }
    }
    var folderSortField by rememberSaveable { mutableStateOf(FolderSortField.NAME) }
    var folderSortOrder by rememberSaveable { mutableStateOf(SortOrder.ASCENDING) }
    var showFolderSortModal by remember { mutableStateOf(false) }

    // Reset scroll position cleanly to top whenever search query changes so exact match #1 is immediately visible
    LaunchedEffect(searchQuery) {
        if (lazyListState.firstVisibleItemIndex > 0 || lazyListState.firstVisibleItemScrollOffset > 0) {
            lazyListState.scrollToItem(0)
        }
        if (folderLazyListState.firstVisibleItemIndex > 0 || folderLazyListState.firstVisibleItemScrollOffset > 0) {
            folderLazyListState.scrollToItem(0)
        }
    }

    // Multi-Selection State (supports hoisted controller for unified OtoTopSearchHeader)
    var localSelectionMode by remember { mutableStateOf(false) }
    var localSelectedFilePaths by remember { mutableStateOf(setOf<String>()) }
    val isSelectionMode = externalIsSelectionMode ?: localSelectionMode
    val selectedFilePaths = externalSelectedFilePaths ?: localSelectedFilePaths
    val setSelectionMode: (Boolean) -> Unit = { enabled ->
        localSelectionMode = enabled
        onExternalSelectionModeChange?.invoke(enabled)
    }
    val setSelectedFilePaths: (Set<String>) -> Unit = { next ->
        localSelectedFilePaths = next
        onExternalSelectedFilePathsChange?.invoke(next)
    }

    LaunchedEffect(initialSelectedFile) {
        if (initialSelectedFile != null) {
            setSelectionMode(true)
            setSelectedFilePaths(selectedFilePaths + initialSelectedFile.absolutePath)
            onConsumedInitialSelectedFile()
        }
    }

    // Dialog & Filter States
    var showSortModal by remember { mutableStateOf(false) }
    var activeFilterCategory by remember { mutableStateOf<String?>(null) } // "Artist", "Genre", "Album", "Year", "Format"
    var showFilterChips by rememberSaveable { mutableStateOf(false) }
    var filterArtist by remember { mutableStateOf<String?>(null) }
    var filterGenre by remember { mutableStateOf<String?>(null) }
    var filterAlbum by remember { mutableStateOf<String?>(null) }
    var filterYear by remember { mutableStateOf<String?>(null) }
    var filterFormat by remember { mutableStateOf<String?>(null) }

    // Category Filtering + Relevance-Ranked Search (gated by active tab so Folders avoids redundant work)
    val filteredItems = remember(
        selectedTab,
        scannedItems,
        searchQuery,
        filterArtist,
        filterGenre,
        filterAlbum,
        filterYear,
        filterFormat
    ) {
        if (selectedTab != LibraryTabMode.ALL_SONGS) {
            emptyList()
        } else {
            val hasCategoryFilter = filterArtist != null ||
                filterGenre != null ||
                filterAlbum != null ||
                filterYear != null ||
                filterFormat != null

            val categoryFiltered = if (!hasCategoryFilter) {
                scannedItems
            } else {
                scannedItems.filter { item ->
                    if (filterArtist != null && (item.artist.ifBlank { "Unknown Artist" }) != filterArtist) return@filter false
                    if (filterGenre != null && (item.genre.ifBlank { "Unknown Genre" }) != filterGenre) return@filter false
                    if (filterAlbum != null && (item.album.ifBlank { "Unknown Album" }) != filterAlbum) return@filter false
                    if (filterYear != null && ((if (item.year > 0) item.year.toString() else "Unknown Year") != filterYear)) return@filter false
                    if (filterFormat != null && item.formatLabel != filterFormat) return@filter false
                    true
                }
            }
            if (searchQuery.isBlank()) {
                categoryFiltered
            } else {
                FuzzySearchHelper.rankTracks(categoryFiltered, searchQuery)
            }
        }
    }

    // Fast Scroller adaptive label provider for All Songs across all 12 SortFields
    val letterProvider: (Int) -> String = remember(filteredItems, sortField) {
        { targetIndex ->
            if (targetIndex in filteredItems.indices) {
                LibrarySortPresentation.formatFastScrollLabel(filteredItems[targetIndex], sortField)
            } else {
                "#"
            }
        }
    }

    // Folder calculations
    val isInsideSubfolder = remember(musicRootDirectory, currentFolderDirectory, selectedTab) {
        if (selectedTab != LibraryTabMode.FOLDERS) false
        else {
            val rootPath = MusicScannerHelper.normalizeFolderPath(musicRootDirectory.path)
            val curPath = MusicScannerHelper.normalizeFolderPath(currentFolderDirectory.path)
            val rootPrefix = if (rootPath == "/") "/" else "$rootPath/"
            curPath != rootPath && curPath.startsWith(rootPrefix)
        }
    }

    val breadcrumbs = remember(musicRootDirectory, currentFolderDirectory, selectedTab) {
        if (selectedTab != LibraryTabMode.FOLDERS) emptyList()
        else {
            val rootPath = MusicScannerHelper.normalizeFolderPath(musicRootDirectory.path)
            val curPath = MusicScannerHelper.normalizeFolderPath(currentFolderDirectory.path)
            val rootPrefix = if (rootPath == "/") "/" else "$rootPath/"
            val rootFile = File(rootPath)
            if (curPath == rootPath || !curPath.startsWith(rootPrefix)) {
                listOf(rootFile)
            } else {
                val relSegments = curPath.substring(rootPrefix.length).split('/').filter { it.isNotEmpty() }
                val list = ArrayList<File>(relSegments.size + 1)
                list.add(rootFile)
                var runningPath = rootPath
                for (seg in relSegments) {
                    runningPath = if (runningPath == "/") "/$seg" else "$runningPath/$seg"
                    list.add(File(runningPath))
                }
                list
            }
        }
    }

    val isAtRootFolder = currentFolderDirectory.absolutePath == musicRootDirectory.absolutePath
    val producedFolderSlice by produceState<FolderBrowserSlice?>(
        initialValue = if (isAtRootFolder) precomputedRootFolderSlice else null,
        selectedTab,
        musicRootDirectory,
        currentFolderDirectory,
        scannedItems,
        precomputedRootFolderSlice
    ) {
        if (selectedTab != LibraryTabMode.FOLDERS) return@produceState
        if (isAtRootFolder && precomputedRootFolderSlice != null) {
            value = precomputedRootFolderSlice
            return@produceState
        }
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
            MusicScannerHelper.buildFolderBrowserSliceUnordered(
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
        if (selectedTab != LibraryTabMode.FOLDERS) {
            emptyList()
        } else {
            MusicScannerHelper.sortFolderNodes(
                nodes = rawFolderSlice.subfolders,
                folderSortField = folderSortField,
                folderSortOrder = folderSortOrder
            )
        }
    }

    val currentFolderPlayableTracks = rawFolderSlice.allRecursivePlayableFiles

    val searchFilteredSubfolders = remember(selectedTab, sortedSubfolders, searchQuery) {
        if (selectedTab != LibraryTabMode.FOLDERS) {
            emptyList()
        } else if (searchQuery.isBlank()) {
            sortedSubfolders
        } else {
            FuzzySearchHelper.rankItems(sortedSubfolders, searchQuery) { node ->
                listOf(FuzzySearchHelper.WeightedField(node.name, weight = 1.0, allowFuzzy = true))
            }
        }
    }

    val searchFilteredDirectTracks = remember(selectedTab, rawFolderSlice.directTracks, searchQuery) {
        if (selectedTab != LibraryTabMode.FOLDERS) {
            emptyList()
        } else if (searchQuery.isBlank()) {
            rawFolderSlice.directTracks
        } else {
            FuzzySearchHelper.rankTracks(rawFolderSlice.directTracks, searchQuery)
        }
    }

    LaunchedEffect(selectedTab, isSelectionMode, filteredItems, searchFilteredDirectTracks) {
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
        filterGenre != null ||
        filterAlbum != null ||
        filterYear != null ||
        filterFormat != null

    // Back handler for clearing active category filters in Songs tab
    BackHandler(enabled = isTabActive && !isNowPlayingVisible && !isSelectionMode && selectedTab == LibraryTabMode.ALL_SONGS && hasActiveCategoryFilters) {
        filterArtist = null
        filterGenre = null
        filterAlbum = null
        filterYear = null
        filterFormat = null
    }

    // Back handler for navigating up folder hierarchy
    BackHandler(enabled = isTabActive && !isNowPlayingVisible && !isSelectionMode && searchQuery.isEmpty() && selectedTab == LibraryTabMode.FOLDERS && isInsideSubfolder) {
        val rootPath = MusicScannerHelper.normalizeFolderPath(musicRootDirectory.path)
        val curPath = MusicScannerHelper.normalizeFolderPath(currentFolderDirectory.path)
        val rootPrefix = if (rootPath == "/") "/" else "$rootPath/"
        val parent = File(curPath).parentFile
        val parentPath = parent?.path?.let { MusicScannerHelper.normalizeFolderPath(it) } ?: ""
        if (parent != null && (parentPath == rootPath || parentPath.startsWith(rootPrefix))) {
            currentFolderDirectory = parent
        } else {
            currentFolderDirectory = musicRootDirectory
        }
    }

    // Observe scroll transitions without causing LibraryView recomposition on every frame
    LaunchedEffect(lazyListState, folderLazyListState) {
        snapshotFlow { lazyListState.isScrollInProgress || folderLazyListState.isScrollInProgress }
            .distinctUntilChanged()
            .filter { it }
            .collect { focusManager.clearFocus() }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(top = topContentPadding)
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        if (selectedTab == LibraryTabMode.ALL_SONGS) {
            LibraryAllSongsSection(
                filteredItems = filteredItems,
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
                onOpenSortModal = { showSortModal = true },
                onShufflePlay = onShufflePlay,
                showFilterChips = showFilterChips,
                onToggleFilterChips = { showFilterChips = !showFilterChips },
                filterArtist = filterArtist,
                filterGenre = filterGenre,
                filterAlbum = filterAlbum,
                filterYear = filterYear,
                filterFormat = filterFormat,
                onOpenFilterCategory = { activeFilterCategory = it },
                onClearArtist = { filterArtist = null },
                onClearGenre = { filterGenre = null },
                onClearAlbum = { filterAlbum = null },
                onClearYear = { filterYear = null },
                onClearFormat = { filterFormat = null },
                lazyListState = lazyListState,
                letterProvider = letterProvider,
                currentPlayingPath = currentTrack?.file?.absolutePath,
                playlistSet = playlistSet,
                isSelectionMode = isSelectionMode,
                selectedFilePaths = selectedFilePaths,
                onToggleTrackSelection = { path ->
                    val next = if (selectedFilePaths.contains(path)) selectedFilePaths - path else selectedFilePaths + path
                    setSelectedFilePaths(next)
                    if (next.isEmpty()) setSelectionMode(false)
                },
                onTrackSelected = onTrackSelected,
                onTrackLongPressed = onTrackLongPressed,
                precomputedFlatLibrary = precomputedFlatLibrary,
                bottomContentPadding = bottomContentPadding
            )
        } else {
            LibraryFolderBrowserSection(
                rawFolderSlice = rawFolderSlice,
                subfolders = searchFilteredSubfolders,
                directTracks = searchFilteredDirectTracks,
                isMusicDirectoryConfigured = isMusicDirectoryConfigured,
                isScanning = isScanning,
                searchQuery = searchQuery,
                folderSortField = folderSortField,
                folderSortOrder = folderSortOrder,
                onOpenFolderSortModal = { showFolderSortModal = true },
                onPlayFolderTracks = onPlayFolderTracks,
                currentFolderPlayableTracks = currentFolderPlayableTracks,
                breadcrumbs = breadcrumbs,
                musicRootDirectory = musicRootDirectory,
                onNavigateToFolder = { currentFolderDirectory = it },
                folderLazyListState = folderLazyListState,
                currentPlayingPath = currentTrack?.file?.absolutePath,
                playlistSet = playlistSet,
                isSelectionMode = isSelectionMode,
                selectedFilePaths = selectedFilePaths,
                onToggleTrackSelection = { path ->
                    val next = if (selectedFilePaths.contains(path)) selectedFilePaths - path else selectedFilePaths + path
                    setSelectedFilePaths(next)
                    if (next.isEmpty()) setSelectionMode(false)
                },
                onTrackSelected = onTrackSelected,
                onTrackLongPressed = onTrackLongPressed,
                onChangeDirectory = onChangeDirectory,
                bottomContentPadding = bottomContentPadding
            )
        }
    }

    // Mount only sheets belonging to the active tab so unused sheets add zero composition overhead
    if (selectedTab == LibraryTabMode.ALL_SONGS) {
        LibrarySortModalSheet(
            visible = showSortModal,
            currentField = sortField,
            currentOrder = sortOrder,
            onDismissRequest = { showSortModal = false },
            onApplySort = { field, order ->
                onSelectSortField?.invoke(field, order)
            }
        )

        var lastFilterCategory by remember { mutableStateOf("Artist") }
        if (activeFilterCategory != null) {
            lastFilterCategory = activeFilterCategory!!
        }
        val cat = activeFilterCategory ?: lastFilterCategory
        val isFilterOpen = activeFilterCategory != null
        val options: List<Pair<String, Int>> = remember(scannedItems, cat, isFilterOpen) {
            if (!isFilterOpen) emptyList()
            else when (cat) {
                "Artist" -> scannedItems
                    .map { it.artist.ifBlank { "Unknown Artist" } }
                    .groupingBy { it }
                    .eachCount()
                    .toList()
                    .sortedByDescending { it.second }
                "Genre" -> scannedItems
                    .map { it.genre.ifBlank { "Unknown Genre" } }
                    .groupingBy { it }
                    .eachCount()
                    .toList()
                    .sortedByDescending { it.second }
                "Album" -> scannedItems
                    .map { it.album.ifBlank { "Unknown Album" } }
                    .groupingBy { it }
                    .eachCount()
                    .toList()
                    .sortedByDescending { it.second }
                "Year" -> scannedItems
                    .map { if (it.year > 0) it.year.toString() else "Unknown Year" }
                    .groupingBy { it }
                    .eachCount()
                    .toList()
                    .sortedByDescending { it.first }
                "Format" -> scannedItems
                    .groupingBy { it.formatLabel }
                    .eachCount()
                    .toList()
                    .sortedByDescending { it.second }
                else -> emptyList()
            }
        }
        val currentVal = when (cat) {
            "Artist" -> filterArtist
            "Genre" -> filterGenre
            "Album" -> filterAlbum
            "Year" -> filterYear
            "Format" -> filterFormat
            else -> null
        }
        FilterSelectionModalSheet(
            visible = activeFilterCategory != null,
            title = cat,
            options = options,
            selectedValue = currentVal,
            onDismissRequest = { activeFilterCategory = null },
            onSelectOption = { selected ->
                when (cat) {
                    "Artist" -> filterArtist = selected
                    "Genre" -> filterGenre = selected
                    "Album" -> filterAlbum = selected
                    "Year" -> filterYear = selected
                    "Format" -> filterFormat = selected
                }
            }
        )
    } else {
        FolderSortModalSheet(
            visible = showFolderSortModal,
            currentField = folderSortField,
            currentOrder = folderSortOrder,
            onDismissRequest = { showFolderSortModal = false },
            onApplySort = { field, order ->
                folderSortField = field
                folderSortOrder = order
                showFolderSortModal = false
            }
        )
    }
}
