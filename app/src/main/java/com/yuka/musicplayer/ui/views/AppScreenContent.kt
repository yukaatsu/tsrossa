package com.yuka.musicplayer.ui.views

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.yuka.musicplayer.model.FolderBrowserSlice
import com.yuka.musicplayer.model.LibraryTabMode
import com.yuka.musicplayer.model.Playlist
import com.yuka.musicplayer.model.RepeatMode
import com.yuka.musicplayer.model.ScannedMusicItem
import com.yuka.musicplayer.model.SortField
import com.yuka.musicplayer.model.SortOrder
import com.yuka.musicplayer.model.TrackInfo
import com.yuka.musicplayer.model.ViewState
import com.yuka.musicplayer.player.PrecomputedFlatLibrary
import com.yuka.musicplayer.ui.theme.OtoMotion
import java.io.File

internal const val MAIN_PAGER_PAGE_COUNT = 4

private val MainTabOrder = listOf(
    ViewState.HOME,
    ViewState.LIBRARY,
    ViewState.FOLDERS,
    ViewState.PLAYLIST
)

@Immutable
internal data class StableList<T>(val items: List<T>) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is StableList<*>) return false
        return items === other.items || items == other.items
    }

    override fun hashCode(): Int = items.hashCode()
}

@Immutable
internal data class StableSet<T>(val items: Set<T>) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is StableSet<*>) return false
        return items === other.items || items == other.items
    }

    override fun hashCode(): Int = items.hashCode()
}

@Immutable
internal data class StableMap<K, V>(val items: Map<K, V>) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is StableMap<*, *>) return false
        return items === other.items || items == other.items
    }

    override fun hashCode(): Int = items.hashCode()
}

@Immutable
internal data class StableRef<T>(val value: T)

@Immutable
internal data class AppTabActions(
    val onOpenPeq: () -> Unit = {},
    val onNavigateToTab: (ViewState) -> Unit = {},
    val onOpenPlaylistDetail: (String) -> Unit = {},
    val onRequestAllFilesAccess: () -> Unit = {},
    val onChangeDirectory: () -> Unit = {},
    val onSelectSortField: (SortField, SortOrder) -> Unit = { _, _ -> },
    val onShuffleLibrary: () -> Unit = {},
    val onRefreshLibrary: () -> Unit = {},
    val onTrackActionTarget: (File) -> Unit = {},
    val onSelectLibraryItem: (ScannedMusicItem) -> Unit = {},
    val onPlayFolderTracks: (List<File>, Boolean) -> Unit = { _, _ -> },
    val onSelectionModeChange: (Boolean) -> Unit = {},
    val onSelectedFilePathsChange: (Set<String>) -> Unit = {},
    val onVisibleSelectablePathsChanged: (List<String>) -> Unit = {},
    val onConsumedInitialSelectedFile: () -> Unit = {},
    val onSelectPlaylistTab: (String) -> Unit = {},
    val onCreatePlaylistClick: () -> Unit = {},
    val onRenamePlaylistClick: (Playlist) -> Unit = {},
    val onDeletePlaylistClick: (Playlist) -> Unit = {},
    val onCycleRepeat: () -> Unit = {},
    val onOpenQueue: () -> Unit = {},
    val onPlayPlaylistFile: (File, String) -> Unit = { _, _ -> },
    val onPlaylistFileRemoved: (String, String) -> Unit = { _, _ -> },
    val onClearPlaylistAction: (String) -> Unit = {},
    val onPlayPlaylistSequential: (Playlist) -> Unit = {},
    val onPlayPlaylistShuffled: (Playlist) -> Unit = {},
    val onTogglePinPlaylist: (Playlist) -> Unit = {},
    val onConsumedPendingOpenPlaylistId: () -> Unit = {},
    val onActiveDetailPlaylistChanged: (String?) -> Unit = {}
)

/**
 * Maps the active [ViewState] to its corresponding 4-tab index:
 * 0 = HOME, 1 = LIBRARY (Songs), 2 = FOLDERS, 3 = PLAYLIST.
 * Non-tab states (TRACK, SETTINGS) preserve [currentPage].
 */
internal fun resolvePagerTargetPage(
    viewState: ViewState,
    currentPage: Int
): Int {
    return when (viewState) {
        ViewState.HOME -> 0
        ViewState.LIBRARY -> 1
        ViewState.FOLDERS -> 2
        ViewState.PLAYLIST -> 3
        else -> currentPage.coerceIn(0, MAIN_PAGER_PAGE_COUNT - 1)
    }
}

/**
 * Top-level 4-destination Oto Music navigation host using SaveableStateHolder + KeepAliveTabLayout
 * with strict Compose 1.5.3 stability (@Immutable wrappers + per-tab slot isolation) so switching
 * tabs never triggers multi-tab recomposition storms.
 */
@Composable
internal fun AppScreenContent(
    activeTab: ViewState,
    actions: AppTabActions,
    homeBentoState: HomeBentoState,
    isPeqActive: Boolean,
    isCompressorActive: Boolean,
    musicRootDirectory: StableRef<File>,
    scannedItems: StableList<ScannedMusicItem>,
    isScanningLibrary: Boolean,
    isMusicDirectoryConfigured: Boolean,
    isAllFilesAccessGranted: Boolean,
    currentTrack: StableRef<TrackInfo?>,
    playlistSet: StableSet<String>,
    searchQuery: String,
    librarySortField: SortField,
    librarySortOrder: SortOrder,
    isSelectionMode: Boolean,
    selectedFilePaths: StableSet<String>,
    initialSelectedFile: StableRef<File?>,
    playlists: StableList<Playlist>,
    selectedPlaylistId: String,
    activePlayingPlaylistId: String?,
    repeatMode: RepeatMode,
    priorityQueueSize: Int,
    scannedItemsMap: StableMap<String, ScannedMusicItem>,
    precomputedRootFolderSlice: StableRef<FolderBrowserSlice?>,
    precomputedFlatLibrary: PrecomputedFlatLibrary?,
    isNowPlayingVisible: Boolean,
    pendingOpenPlaylistId: String?,
    topContentPadding: Dp = 0.dp,
    bottomContentPadding: Dp = 0.dp,
    modifier: Modifier = Modifier
) {
    val saveableStateHolder = rememberSaveableStateHolder()
    val safeTab = when (activeTab) {
        ViewState.HOME, ViewState.LIBRARY, ViewState.FOLDERS, ViewState.PLAYLIST -> activeTab
        else -> ViewState.HOME
    }

    KeepAliveTabLayout(
        activeTab = safeTab,
        saveableStateHolder = saveableStateHolder,
        modifier = modifier.fillMaxSize()
    ) { tab ->
        when (tab) {
            ViewState.HOME -> HomeTabSlot(
                scannedItems = scannedItems,
                playlists = playlists,
                currentTrack = currentTrack,
                isPeqActive = isPeqActive,
                isCompressorActive = isCompressorActive,
                homeBentoState = homeBentoState,
                actions = actions,
                topContentPadding = topContentPadding,
                bottomContentPadding = bottomContentPadding
            )
            ViewState.LIBRARY -> LibrarySongsTabSlot(
                musicRootDirectory = musicRootDirectory,
                scannedItems = scannedItems,
                isScanningLibrary = isScanningLibrary,
                isMusicDirectoryConfigured = isMusicDirectoryConfigured,
                isAllFilesAccessGranted = isAllFilesAccessGranted,
                currentTrack = currentTrack,
                playlistSet = playlistSet,
                searchQuery = searchQuery,
                librarySortField = librarySortField,
                librarySortOrder = librarySortOrder,
                initialSelectedFile = initialSelectedFile,
                isNowPlayingVisible = isNowPlayingVisible,
                isSelectionMode = isSelectionMode,
                selectedFilePaths = selectedFilePaths,
                isTabActive = safeTab == ViewState.LIBRARY,
                precomputedFlatLibrary = precomputedFlatLibrary,
                actions = actions,
                topContentPadding = topContentPadding,
                bottomContentPadding = bottomContentPadding
            )
            ViewState.FOLDERS -> LibraryFoldersTabSlot(
                musicRootDirectory = musicRootDirectory,
                scannedItems = scannedItems,
                isScanningLibrary = isScanningLibrary,
                isMusicDirectoryConfigured = isMusicDirectoryConfigured,
                isAllFilesAccessGranted = isAllFilesAccessGranted,
                currentTrack = currentTrack,
                playlistSet = playlistSet,
                searchQuery = searchQuery,
                librarySortField = librarySortField,
                librarySortOrder = librarySortOrder,
                isNowPlayingVisible = isNowPlayingVisible,
                isSelectionMode = isSelectionMode,
                selectedFilePaths = selectedFilePaths,
                isTabActive = safeTab == ViewState.FOLDERS,
                precomputedRootFolderSlice = precomputedRootFolderSlice,
                actions = actions,
                topContentPadding = topContentPadding,
                bottomContentPadding = bottomContentPadding
            )
            else -> PlaylistTabSlot(
                playlists = playlists,
                selectedPlaylistId = selectedPlaylistId,
                activePlayingPlaylistId = activePlayingPlaylistId,
                currentTrack = currentTrack,
                repeatMode = repeatMode,
                priorityQueueSize = priorityQueueSize,
                isPlaylistTabActive = safeTab == ViewState.PLAYLIST,
                isNowPlayingVisible = isNowPlayingVisible,
                scannedItemsMap = scannedItemsMap,
                pendingOpenPlaylistId = pendingOpenPlaylistId,
                actions = actions,
                topContentPadding = topContentPadding,
                bottomContentPadding = bottomContentPadding
            )
        }
    }
}

@Composable
private fun HomeTabSlot(
    scannedItems: StableList<ScannedMusicItem>,
    playlists: StableList<Playlist>,
    currentTrack: StableRef<TrackInfo?>,
    isPeqActive: Boolean,
    isCompressorActive: Boolean,
    homeBentoState: HomeBentoState,
    actions: AppTabActions,
    topContentPadding: Dp,
    bottomContentPadding: Dp
) {
    val onNavSongs = remember(actions) { { actions.onNavigateToTab(ViewState.LIBRARY) } }
    val onNavFolders = remember(actions) { { actions.onNavigateToTab(ViewState.FOLDERS) } }
    val onNavPlaylists = remember(actions) { { actions.onNavigateToTab(ViewState.PLAYLIST) } }
    val onSelectPlaylist = remember(actions) { { p: Playlist -> actions.onOpenPlaylistDetail(p.id) } }

    HomeDashboardView(
        scannedItems = scannedItems.items,
        playlists = playlists.items,
        currentTrack = currentTrack.value,
        isPeqActive = isPeqActive,
        isCompressorActive = isCompressorActive,
        onOpenPeq = actions.onOpenPeq,
        onShuffleAll = actions.onShuffleLibrary,
        onNavigateToSongs = onNavSongs,
        onNavigateToFolders = onNavFolders,
        onNavigateToPlaylists = onNavPlaylists,
        onSelectPlaylist = onSelectPlaylist,
        onSelectTrack = actions.onSelectLibraryItem,
        onTrackLongPressed = actions.onTrackActionTarget,
        topContentPadding = topContentPadding,
        bottomContentPadding = bottomContentPadding,
        bentoState = homeBentoState,
        modifier = Modifier.fillMaxSize()
    )
}

@Composable
private fun LibrarySongsTabSlot(
    musicRootDirectory: StableRef<File>,
    scannedItems: StableList<ScannedMusicItem>,
    isScanningLibrary: Boolean,
    isMusicDirectoryConfigured: Boolean,
    isAllFilesAccessGranted: Boolean,
    currentTrack: StableRef<TrackInfo?>,
    playlistSet: StableSet<String>,
    searchQuery: String,
    librarySortField: SortField,
    librarySortOrder: SortOrder,
    initialSelectedFile: StableRef<File?>,
    isNowPlayingVisible: Boolean,
    isSelectionMode: Boolean,
    selectedFilePaths: StableSet<String>,
    isTabActive: Boolean,
    precomputedFlatLibrary: PrecomputedFlatLibrary?,
    actions: AppTabActions,
    topContentPadding: Dp,
    bottomContentPadding: Dp
) {
    LibraryView(
        musicRootDirectory = musicRootDirectory.value,
        scannedItems = scannedItems.items,
        isScanning = isScanningLibrary,
        isMusicDirectoryConfigured = isMusicDirectoryConfigured,
        isAllFilesAccessGranted = isAllFilesAccessGranted,
        onRequestAllFilesAccess = actions.onRequestAllFilesAccess,
        currentTrack = currentTrack.value,
        playlistSet = playlistSet.items,
        searchQuery = searchQuery,
        sortField = librarySortField,
        sortOrder = librarySortOrder,
        onSelectSortField = actions.onSelectSortField,
        onShufflePlay = actions.onShuffleLibrary,
        onRefresh = actions.onRefreshLibrary,
        onChangeDirectory = actions.onChangeDirectory,
        onTrackSelected = actions.onSelectLibraryItem,
        onTrackLongPressed = actions.onTrackActionTarget,
        onPlayFolderTracks = actions.onPlayFolderTracks,
        initialSelectedFile = initialSelectedFile.value,
        onConsumedInitialSelectedFile = actions.onConsumedInitialSelectedFile,
        isNowPlayingVisible = isNowPlayingVisible,
        forcedTab = LibraryTabMode.ALL_SONGS,
        externalIsSelectionMode = isSelectionMode,
        onExternalSelectionModeChange = actions.onSelectionModeChange,
        externalSelectedFilePaths = selectedFilePaths.items,
        onExternalSelectedFilePathsChange = actions.onSelectedFilePathsChange,
        onVisibleSelectablePathsChanged = actions.onVisibleSelectablePathsChanged,
        isTabActive = isTabActive,
        precomputedFlatLibrary = precomputedFlatLibrary,
        topContentPadding = topContentPadding,
        bottomContentPadding = bottomContentPadding,
        modifier = Modifier.fillMaxSize()
    )
}

@Composable
private fun LibraryFoldersTabSlot(
    musicRootDirectory: StableRef<File>,
    scannedItems: StableList<ScannedMusicItem>,
    isScanningLibrary: Boolean,
    isMusicDirectoryConfigured: Boolean,
    isAllFilesAccessGranted: Boolean,
    currentTrack: StableRef<TrackInfo?>,
    playlistSet: StableSet<String>,
    searchQuery: String,
    librarySortField: SortField,
    librarySortOrder: SortOrder,
    isNowPlayingVisible: Boolean,
    isSelectionMode: Boolean,
    selectedFilePaths: StableSet<String>,
    isTabActive: Boolean,
    precomputedRootFolderSlice: StableRef<FolderBrowserSlice?>,
    actions: AppTabActions,
    topContentPadding: Dp,
    bottomContentPadding: Dp
) {
    LibraryView(
        musicRootDirectory = musicRootDirectory.value,
        scannedItems = scannedItems.items,
        isScanning = isScanningLibrary,
        isMusicDirectoryConfigured = isMusicDirectoryConfigured,
        isAllFilesAccessGranted = isAllFilesAccessGranted,
        onRequestAllFilesAccess = actions.onRequestAllFilesAccess,
        currentTrack = currentTrack.value,
        playlistSet = playlistSet.items,
        searchQuery = searchQuery,
        sortField = librarySortField,
        sortOrder = librarySortOrder,
        onSelectSortField = actions.onSelectSortField,
        onShufflePlay = actions.onShuffleLibrary,
        onRefresh = actions.onRefreshLibrary,
        onChangeDirectory = actions.onChangeDirectory,
        onTrackSelected = actions.onSelectLibraryItem,
        onTrackLongPressed = actions.onTrackActionTarget,
        onPlayFolderTracks = actions.onPlayFolderTracks,
        isNowPlayingVisible = isNowPlayingVisible,
        forcedTab = LibraryTabMode.FOLDERS,
        externalIsSelectionMode = isSelectionMode,
        onExternalSelectionModeChange = actions.onSelectionModeChange,
        externalSelectedFilePaths = selectedFilePaths.items,
        onExternalSelectedFilePathsChange = actions.onSelectedFilePathsChange,
        isTabActive = isTabActive,
        precomputedRootFolderSlice = precomputedRootFolderSlice.value,
        topContentPadding = topContentPadding,
        bottomContentPadding = bottomContentPadding,
        modifier = Modifier.fillMaxSize()
    )
}

@Composable
private fun PlaylistTabSlot(
    playlists: StableList<Playlist>,
    selectedPlaylistId: String,
    activePlayingPlaylistId: String?,
    currentTrack: StableRef<TrackInfo?>,
    repeatMode: RepeatMode,
    priorityQueueSize: Int,
    isPlaylistTabActive: Boolean,
    isNowPlayingVisible: Boolean,
    scannedItemsMap: StableMap<String, ScannedMusicItem>,
    pendingOpenPlaylistId: String?,
    actions: AppTabActions,
    topContentPadding: Dp,
    bottomContentPadding: Dp
) {
    PlaylistView(
        playlists = playlists.items,
        selectedPlaylistId = selectedPlaylistId,
        activePlayingPlaylistId = activePlayingPlaylistId,
        currentTrack = currentTrack.value,
        repeatMode = repeatMode,
        priorityQueueSize = priorityQueueSize,
        onSelectPlaylistTab = actions.onSelectPlaylistTab,
        onCreatePlaylistClick = actions.onCreatePlaylistClick,
        onRenamePlaylistClick = actions.onRenamePlaylistClick,
        onDeletePlaylistClick = actions.onDeletePlaylistClick,
        onCycleRepeat = actions.onCycleRepeat,
        onOpenQueue = actions.onOpenQueue,
        onFileSelected = actions.onPlayPlaylistFile,
        onFileRemoved = actions.onPlaylistFileRemoved,
        onClearPlaylist = actions.onClearPlaylistAction,
        onPlayPlaylistSequential = actions.onPlayPlaylistSequential,
        onPlayPlaylistShuffled = actions.onPlayPlaylistShuffled,
        onTrackLongPressed = actions.onTrackActionTarget,
        isPlaylistTabActive = isPlaylistTabActive,
        isNowPlayingVisible = isNowPlayingVisible,
        onTogglePinPlaylist = actions.onTogglePinPlaylist,
        scannedItemsMap = scannedItemsMap.items,
        pendingOpenPlaylistId = pendingOpenPlaylistId,
        onConsumedPendingOpenPlaylistId = actions.onConsumedPendingOpenPlaylistId,
        onActiveDetailPlaylistChanged = actions.onActiveDetailPlaylistChanged,
        topContentPadding = topContentPadding,
        bottomContentPadding = bottomContentPadding,
        modifier = Modifier.fillMaxSize()
    )
}

/**
 * Idle-Prewarmed + Keep-Alive 4-tab container with Single-Pass GPU Entrance:
 * - Pre-warms secondary tabs sequentially on idle after startup Frame 1 settles (zero cold-mount stall on tap).
 * - Only measures the active destination tab on switch (eliminates 2x full LazyColumn measure stall on Frame 1).
 * - Transition progress is read solely inside `placeWithLayer {}` (0 recompositions per frame).
 */
@Composable
private fun KeepAliveTabLayout(
    activeTab: ViewState,
    saveableStateHolder: androidx.compose.runtime.saveable.SaveableStateHolder,
    modifier: Modifier = Modifier,
    tabContent: @Composable (ViewState) -> Unit
) {
    val mountedTabs = remember { mutableStateMapOf<ViewState, Boolean>() }
    if (mountedTabs[activeTab] != true) {
        mountedTabs[activeTab] = true
    }

    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(650)
        for (tab in MainTabOrder) {
            if (mountedTabs[tab] != true) {
                mountedTabs[tab] = true
                kotlinx.coroutines.delay(180)
            }
        }
    }

    val transitionAnim = remember { Animatable(1f) }
    var lastTab by remember { mutableStateOf(activeTab) }
    var slideDirection by remember { mutableStateOf(1f) }

    LaunchedEffect(activeTab) {
        if (activeTab != lastTab) {
            slideDirection = if (resolvePagerTargetPage(activeTab, 0) >= resolvePagerTargetPage(lastTab, 0)) 1f else -1f
            lastTab = activeTab
            transitionAnim.snapTo(0.18f)
            transitionAnim.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = 175,
                    easing = OtoMotion.EmphasizedDecelerate
                )
            )
        }
    }

    Layout(
        modifier = modifier,
        content = {
            MainTabOrder.forEach { tab ->
                if (mountedTabs[tab] == true) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .layoutId(tab)
                    ) {
                        saveableStateHolder.SaveableStateProvider(key = tab) {
                            tabContent(tab)
                        }
                    }
                }
            }
        }
    ) { measurables, constraints ->
        val activeMeasurable = measurables.firstOrNull { it.layoutId == activeTab }
        val activePlaceable = activeMeasurable?.measure(constraints)

        layout(constraints.maxWidth, constraints.maxHeight) {
            val enterShiftPx = (constraints.maxWidth * 0.04f).coerceAtMost(48f)
            activePlaceable?.placeWithLayer(0, 0, zIndex = 1f) {
                val p = transitionAnim.value.coerceIn(0f, 1f)
                translationX = slideDirection * enterShiftPx * (1f - p)
                alpha = p
            }
        }
    }
}
