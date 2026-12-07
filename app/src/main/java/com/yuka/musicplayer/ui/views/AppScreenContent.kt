package com.yuka.musicplayer.ui.views

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.yuka.musicplayer.data.stats.PlaybackStatsSnapshot
import com.yuka.musicplayer.model.FolderBrowserSlice
import com.yuka.musicplayer.model.LibraryCatalogProjection
import com.yuka.musicplayer.model.LibraryTabMode
import com.yuka.musicplayer.model.Playlist
import com.yuka.musicplayer.model.RepeatMode
import com.yuka.musicplayer.model.ScannedMusicItem
import com.yuka.musicplayer.model.SortField
import com.yuka.musicplayer.model.SortOrder
import com.yuka.musicplayer.model.TrackInfo
import com.yuka.musicplayer.model.ViewState
import com.yuka.musicplayer.ui.state.PrecomputedFlatLibrary
import com.yuka.musicplayer.ui.common.StableList
import com.yuka.musicplayer.ui.common.StableMap
import com.yuka.musicplayer.ui.common.StableRef
import com.yuka.musicplayer.ui.common.StableSet
import com.yuka.musicplayer.ui.navigation.DEFAULT_NAV_BAR_TABS
import com.yuka.musicplayer.ui.navigation.KeepAliveTabLayout
import com.yuka.musicplayer.ui.navigation.LocalActiveMainTabState
import com.yuka.musicplayer.ui.navigation.normalizeNavBarTabs
import com.yuka.musicplayer.ui.navigation.resolveTabPageIndex
import java.io.File
import com.yuka.musicplayer.ui.views.catalog.AlbumsOverlayScreen
import com.yuka.musicplayer.ui.views.catalog.ArtistsOverlayScreen
import com.yuka.musicplayer.ui.views.home.HomeBentoState
import com.yuka.musicplayer.ui.views.home.HomeDashboardView
import com.yuka.musicplayer.ui.views.library.LibraryView
import com.yuka.musicplayer.ui.views.playlist.PlaylistView
import com.yuka.musicplayer.ui.views.stats.StatisticsView

@Immutable
internal data class HomeActions(
    val onOpenStatistics: () -> Unit = {},
    val onOpenAlbumDetail: (String) -> Unit = {},
    val onOpenAlbumsOverlay: () -> Unit = {},
    val onPlayTracksSequential: (List<ScannedMusicItem>) -> Unit = {},
    val onOpenPeq: () -> Unit = {},
    val onNavigateToTab: (ViewState) -> Unit = {},
    val onOpenPlaylistDetail: (String) -> Unit = {},
    val onShuffleLibrary: () -> Unit = {},
    val onOpenQuickMix: () -> Unit = {},
    val onSelectLibraryItem: (ScannedMusicItem) -> Unit = {},
    val onTrackActionTarget: (File) -> Unit = {}
)

@Immutable
internal data class LibraryActions(
    val onRequestAllFilesAccess: () -> Unit = {},
    val onChangeDirectory: () -> Unit = {},
    val onSelectSortField: (SortField, SortOrder) -> Unit = { _, _ -> },
    val onShuffleLibrary: () -> Unit = {},
    val onRefreshLibrary: () -> Unit = {},
    val onTrackActionTarget: (File) -> Unit = {},
    val onSelectLibraryItem: (ScannedMusicItem) -> Unit = {},
    val onSelectFolderTrack: (ScannedMusicItem, List<File>) -> Unit = { _, _ -> },
    val onPlayFolderTracks: (List<File>, Boolean) -> Unit = { _, _ -> },
    val onSelectionModeChange: (Boolean) -> Unit = {},
    val onSelectedFilePathsChange: (Set<String>) -> Unit = {},
    val onVisibleSelectablePathsChanged: (List<String>) -> Unit = {},
    val onConsumedInitialSelectedFile: () -> Unit = {}
)

@Immutable
internal data class PlaylistActions(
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
    val onTrackActionTarget: (File) -> Unit = {},
    val onConsumedPendingOpenPlaylistId: () -> Unit = {},
    val onActiveDetailPlaylistChanged: (String?) -> Unit = {},
    val onOpenedPlaylistFromOverview: () -> Unit = {},
    val onExitPlaylistDetailToOrigin: () -> Unit = {},
    val onToggleTrackSelection: (String) -> Unit = {},
    val onSelectedFilePathsChange: (Set<String>) -> Unit = {},
    val onCloseSelection: () -> Unit = {},
    val onVisibleSelectablePathsChanged: (List<String>) -> Unit = {}
)

@Immutable
internal data class ModularBrowseActions(
    val onOpenAlbum: (String) -> Unit = {},
    val onOpenArtist: (String) -> Unit = {},
    val onClearBrowseDetail: () -> Unit = {},
    val onOpenEmbeddedAlbum: (String) -> Unit = {},
    val onOpenEmbeddedArtist: (String) -> Unit = {},
    val onClearEmbeddedAlbum: () -> Unit = {},
    val onClearEmbeddedArtist: () -> Unit = {},
    val onPlayCatalogTrack: (ScannedMusicItem, List<ScannedMusicItem>) -> Unit = { _, _ -> },
    val onPlayCatalogTracks: (List<ScannedMusicItem>, Boolean) -> Unit = { _, _ -> },
    val onBulkAddToPlaylist: (List<File>) -> Unit = {},
    val onBulkDelete: (List<File>) -> Unit = {}
)

@Immutable
internal data class AppTabActions(
    val home: HomeActions = HomeActions(),
    val library: LibraryActions = LibraryActions(),
    val playlist: PlaylistActions = PlaylistActions(),
    val modular: ModularBrowseActions = ModularBrowseActions()
)

internal fun resolvePagerTargetPage(
    viewState: ViewState,
    currentPage: Int
): Int = resolveTabPageIndex(viewState, currentPage)

/**
 * Top-level modular 2..4 destination Oto Music navigation host using SaveableStateHolder + KeepAliveTabLayout.
 */
@Composable
internal fun AppScreenContent(
    activeTab: ViewState,
    activeNavTabs: List<ViewState> = DEFAULT_NAV_BAR_TABS,
    actions: AppTabActions,
    homeBentoState: HomeBentoState,
    statsSnapshot: PlaybackStatsSnapshot = PlaybackStatsSnapshot.EMPTY,
    catalogProjection: LibraryCatalogProjection = LibraryCatalogProjection.EMPTY,
    connectedDacName: String = "",
    isDacConnected: Boolean = false,
    isPeqActive: Boolean,
    isCompressorActive: Boolean,
    musicRootDirectory: StableRef<File>,
    scannedItems: StableList<ScannedMusicItem>,
    isScanningLibrary: Boolean,
    isMusicDirectoryConfigured: Boolean,
    isAllFilesAccessGranted: Boolean,
    currentTrack: StableRef<TrackInfo?>,
    playlistSet: StableSet<String>,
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
    playlistTabReselectNonce: Int = 0,
    playlistDetailReturnToOrigin: Boolean = false,
    embeddedArtistDetailKey: String? = null,
    embeddedAlbumDetailKey: String? = null,
    isSearchOpen: Boolean = false,
    topContentPadding: Dp = 0.dp,
    bottomContentPadding: Dp = 0.dp,
    modifier: Modifier = Modifier
) {
    val saveableStateHolder = rememberSaveableStateHolder()
    val resolvedTabs = remember(activeNavTabs) { normalizeNavBarTabs(activeNavTabs) }
    val safeTab = if (activeTab in resolvedTabs) activeTab else ViewState.HOME
    val activeTabState = rememberUpdatedState(safeTab)

    CompositionLocalProvider(LocalActiveMainTabState provides activeTabState) {
        KeepAliveTabLayout(
            activeTab = safeTab,
            activeTabs = resolvedTabs,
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
                    actions = actions.home,
                    topContentPadding = topContentPadding,
                    bottomContentPadding = bottomContentPadding
                )
                ViewState.LIBRARY -> LibraryTabSlot(
                    forcedTab = LibraryTabMode.ALL_SONGS,
                    musicRootDirectory = musicRootDirectory,
                    scannedItems = scannedItems,
                    isScanningLibrary = isScanningLibrary,
                    isMusicDirectoryConfigured = isMusicDirectoryConfigured,
                    isAllFilesAccessGranted = isAllFilesAccessGranted,
                    currentTrack = currentTrack,
                    playlistSet = playlistSet,
                    librarySortField = librarySortField,
                    librarySortOrder = librarySortOrder,
                    initialSelectedFile = initialSelectedFile,
                    isNowPlayingVisible = isNowPlayingVisible,
                    isSelectionMode = isSelectionMode,
                    selectedFilePaths = selectedFilePaths,
                    precomputedRootFolderSlice = precomputedRootFolderSlice,
                    precomputedFlatLibrary = precomputedFlatLibrary,
                    isSearchOpen = isSearchOpen,
                    actions = actions.library,
                    topContentPadding = topContentPadding,
                    bottomContentPadding = bottomContentPadding
                )
                ViewState.FOLDERS -> LibraryTabSlot(
                    forcedTab = LibraryTabMode.FOLDERS,
                    musicRootDirectory = musicRootDirectory,
                    scannedItems = scannedItems,
                    isScanningLibrary = isScanningLibrary,
                    isMusicDirectoryConfigured = isMusicDirectoryConfigured,
                    isAllFilesAccessGranted = isAllFilesAccessGranted,
                    currentTrack = currentTrack,
                    playlistSet = playlistSet,
                    librarySortField = librarySortField,
                    librarySortOrder = librarySortOrder,
                    initialSelectedFile = initialSelectedFile,
                    isNowPlayingVisible = isNowPlayingVisible,
                    isSelectionMode = isSelectionMode,
                    selectedFilePaths = selectedFilePaths,
                    precomputedRootFolderSlice = precomputedRootFolderSlice,
                    precomputedFlatLibrary = precomputedFlatLibrary,
                    isSearchOpen = isSearchOpen,
                    actions = actions.library,
                    topContentPadding = topContentPadding,
                    bottomContentPadding = bottomContentPadding
                )
                ViewState.PLAYLIST -> PlaylistTabSlot(
                    playlists = playlists,
                    selectedPlaylistId = selectedPlaylistId,
                    activePlayingPlaylistId = activePlayingPlaylistId,
                    currentTrack = currentTrack,
                    repeatMode = repeatMode,
                    priorityQueueSize = priorityQueueSize,
                    isNowPlayingVisible = isNowPlayingVisible,
                    scannedItemsMap = scannedItemsMap,
                    pendingOpenPlaylistId = pendingOpenPlaylistId,
                    playlistTabReselectNonce = playlistTabReselectNonce,
                    returnToOriginOnBack = playlistDetailReturnToOrigin,
                    isSelectionMode = isSelectionMode,
                    selectedFilePaths = selectedFilePaths,
                    isSearchOpen = isSearchOpen,
                    actions = actions.playlist,
                    topContentPadding = topContentPadding,
                    bottomContentPadding = bottomContentPadding
                )
                ViewState.STATISTICS -> StatisticsView(
                    liveSnapshot = statsSnapshot,
                    catalogProjection = catalogProjection,
                    scannedItems = scannedItems.items,
                    scannedItemsMap = scannedItemsMap.items,
                    connectedDacName = connectedDacName,
                    isDacConnected = isDacConnected,
                    hasMiniPlayer = currentTrack.value != null,
                    onPlayTrack = actions.modular.onPlayCatalogTrack,
                    onOpenAlbum = actions.modular.onOpenAlbum,
                    onOpenArtist = actions.modular.onOpenArtist,
                    onClose = {},
                    isEmbeddedTab = true,
                    topContentPadding = topContentPadding,
                    bottomContentPadding = bottomContentPadding,
                    modifier = Modifier.fillMaxSize()
                )
                ViewState.ARTISTS -> ArtistsOverlayScreen(
                    catalog = catalogProjection,
                    selectedArtistKey = embeddedArtistDetailKey,
                    currentPlayingPath = currentTrack.value?.file?.absolutePath,
                    playlistSet = playlistSet.items,
                    isSelectionMode = isSelectionMode,
                    selectedFilePaths = selectedFilePaths.items,
                    onToggleTrackSelection = actions.playlist.onToggleTrackSelection,
                    onSelectedFilePathsChange = actions.library.onSelectedFilePathsChange,
                    onCloseSelection = actions.playlist.onCloseSelection,
                    onBulkAddToPlaylist = actions.modular.onBulkAddToPlaylist,
                    onBulkDelete = actions.modular.onBulkDelete,
                    onOpenArtist = actions.modular.onOpenEmbeddedArtist,
                    onOpenAlbum = actions.modular.onOpenAlbum,
                    onBackToRoot = actions.modular.onClearEmbeddedArtist,
                    onSelectTrack = actions.modular.onPlayCatalogTrack,
                    onPlayTracks = actions.modular.onPlayCatalogTracks,
                    onTrackLongPressed = actions.library.onTrackActionTarget,
                    onClose = {},
                    isEmbeddedTab = true,
                    topContentPadding = topContentPadding,
                    bottomContentPadding = bottomContentPadding,
                    onVisibleSelectablePathsChanged = actions.library.onVisibleSelectablePathsChanged,
                    modifier = Modifier.fillMaxSize()
                )
                ViewState.ALBUMS -> AlbumsOverlayScreen(
                    catalog = catalogProjection,
                    selectedAlbumKey = embeddedAlbumDetailKey,
                    currentPlayingPath = currentTrack.value?.file?.absolutePath,
                    playlistSet = playlistSet.items,
                    isSelectionMode = isSelectionMode,
                    selectedFilePaths = selectedFilePaths.items,
                    onToggleTrackSelection = actions.playlist.onToggleTrackSelection,
                    onSelectedFilePathsChange = actions.library.onSelectedFilePathsChange,
                    onCloseSelection = actions.playlist.onCloseSelection,
                    onBulkAddToPlaylist = actions.modular.onBulkAddToPlaylist,
                    onBulkDelete = actions.modular.onBulkDelete,
                    onOpenAlbum = actions.modular.onOpenEmbeddedAlbum,
                    onBackToRoot = actions.modular.onClearEmbeddedAlbum,
                    onSelectTrack = actions.modular.onPlayCatalogTrack,
                    onPlayTracks = actions.modular.onPlayCatalogTracks,
                    onTrackLongPressed = actions.library.onTrackActionTarget,
                    onClose = {},
                    isEmbeddedTab = true,
                    topContentPadding = topContentPadding,
                    bottomContentPadding = bottomContentPadding,
                    onVisibleSelectablePathsChanged = actions.library.onVisibleSelectablePathsChanged,
                    modifier = Modifier.fillMaxSize()
                )
                else -> HomeTabSlot(
                    scannedItems = scannedItems,
                    playlists = playlists,
                    currentTrack = currentTrack,
                    isPeqActive = isPeqActive,
                    isCompressorActive = isCompressorActive,
                    homeBentoState = homeBentoState,
                    actions = actions.home,
                    topContentPadding = topContentPadding,
                    bottomContentPadding = bottomContentPadding
                )
            }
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
    actions: HomeActions,
    topContentPadding: Dp,
    bottomContentPadding: Dp
) {
    val onNavSongs = remember(actions) { { actions.onNavigateToTab(ViewState.LIBRARY) } }
    val onNavFolders = remember(actions) { { actions.onNavigateToTab(ViewState.FOLDERS) } }
    val onNavPlaylists = remember(actions) { { actions.onNavigateToTab(ViewState.PLAYLIST) } }
    val onSelectPlaylist = remember(actions) { { p: Playlist -> actions.onOpenPlaylistDetail(p.id) } }

    HomeDashboardView(
        scannedItemsState = scannedItems,
        playlistsState = playlists,
        currentTrackState = currentTrack,
        isPeqActive = isPeqActive,
        isCompressorActive = isCompressorActive,
        onOpenStatistics = actions.onOpenStatistics,
        onOpenAlbumDetail = actions.onOpenAlbumDetail,
        onOpenAlbumsOverlay = actions.onOpenAlbumsOverlay,
        onPlayAlbumTracks = actions.onPlayTracksSequential,
        onOpenPeq = actions.onOpenPeq,
        onShuffleAll = actions.onShuffleLibrary,
        onOpenQuickMix = actions.onOpenQuickMix,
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
internal fun LibraryTabSlot(
    forcedTab: LibraryTabMode,
    musicRootDirectory: StableRef<File>,
    scannedItems: StableList<ScannedMusicItem>,
    isScanningLibrary: Boolean,
    isMusicDirectoryConfigured: Boolean,
    isAllFilesAccessGranted: Boolean,
    currentTrack: StableRef<TrackInfo?>,
    playlistSet: StableSet<String>,
    librarySortField: SortField,
    librarySortOrder: SortOrder,
    initialSelectedFile: StableRef<File?>,
    isNowPlayingVisible: Boolean,
    isSelectionMode: Boolean,
    selectedFilePaths: StableSet<String>,
    precomputedRootFolderSlice: StableRef<FolderBrowserSlice?>,
    precomputedFlatLibrary: PrecomputedFlatLibrary?,
    isSearchOpen: Boolean = false,
    actions: LibraryActions,
    topContentPadding: Dp,
    bottomContentPadding: Dp
) {
    val isSongsTab = forcedTab == LibraryTabMode.ALL_SONGS
    val emptyFileRef = remember { StableRef<File?>(null) }
    val emptySliceRef = remember { StableRef<FolderBrowserSlice?>(null) }
    val noopCallback = remember { {} }
    LibraryView(
        musicRootDirectoryState = musicRootDirectory,
        scannedItemsState = scannedItems,
        isScanning = isScanningLibrary,
        isMusicDirectoryConfigured = isMusicDirectoryConfigured,
        isAllFilesAccessGranted = isAllFilesAccessGranted,
        onRequestAllFilesAccess = actions.onRequestAllFilesAccess,
        currentTrackState = currentTrack,
        playlistSetState = playlistSet,
        searchQuery = "",
        sortField = librarySortField,
        sortOrder = librarySortOrder,
        onSelectSortField = actions.onSelectSortField,
        onShufflePlay = actions.onShuffleLibrary,
        onRefresh = actions.onRefreshLibrary,
        onChangeDirectory = actions.onChangeDirectory,
        onTrackSelected = actions.onSelectLibraryItem,
        onSelectFolderTrack = actions.onSelectFolderTrack,
        onTrackLongPressed = actions.onTrackActionTarget,
        onPlayFolderTracks = actions.onPlayFolderTracks,
        initialSelectedFileState = if (isSongsTab) initialSelectedFile else emptyFileRef,
        onConsumedInitialSelectedFile = if (isSongsTab) actions.onConsumedInitialSelectedFile else noopCallback,
        isNowPlayingVisible = isNowPlayingVisible,
        forcedTab = forcedTab,
        externalIsSelectionMode = isSelectionMode,
        onExternalSelectionModeChange = actions.onSelectionModeChange,
        externalSelectedFilePathsState = selectedFilePaths,
        onExternalSelectedFilePathsChange = actions.onSelectedFilePathsChange,
        onVisibleSelectablePathsChanged = actions.onVisibleSelectablePathsChanged,
        isSearchOpen = isSearchOpen,
        precomputedRootFolderSliceState = if (!isSongsTab) precomputedRootFolderSlice else emptySliceRef,
        precomputedFlatLibrary = if (isSongsTab) precomputedFlatLibrary else null,
        topContentPadding = topContentPadding,
        bottomContentPadding = bottomContentPadding,
        modifier = Modifier.fillMaxSize()
    )
}

@Composable
internal fun PlaylistTabSlot(
    playlists: StableList<Playlist>,
    selectedPlaylistId: String,
    activePlayingPlaylistId: String?,
    currentTrack: StableRef<TrackInfo?>,
    repeatMode: RepeatMode,
    priorityQueueSize: Int,
    isNowPlayingVisible: Boolean,
    isPlaylistTabActive: Boolean = true,
    scannedItemsMap: StableMap<String, ScannedMusicItem>,
    pendingOpenPlaylistId: String?,
    playlistTabReselectNonce: Int = 0,
    returnToOriginOnBack: Boolean = false,
    isSelectionMode: Boolean = false,
    selectedFilePaths: StableSet<String> = StableSet(emptySet()),
    isSearchOpen: Boolean = false,
    actions: PlaylistActions,
    topContentPadding: Dp,
    bottomContentPadding: Dp
) {
    PlaylistView(
        playlistsState = playlists,
        selectedPlaylistId = selectedPlaylistId,
        activePlayingPlaylistId = activePlayingPlaylistId,
        currentTrackState = currentTrack,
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
        scannedItemsMapState = scannedItemsMap,
        pendingOpenPlaylistId = pendingOpenPlaylistId,
        playlistTabReselectNonce = playlistTabReselectNonce,
        returnToOriginOnBack = returnToOriginOnBack,
        onConsumedPendingOpenPlaylistId = actions.onConsumedPendingOpenPlaylistId,
        onActiveDetailPlaylistChanged = actions.onActiveDetailPlaylistChanged,
        onOpenedFromOverview = actions.onOpenedPlaylistFromOverview,
        onExitDetailToOrigin = actions.onExitPlaylistDetailToOrigin,
        isSelectionMode = isSelectionMode,
        selectedFilePathsState = selectedFilePaths,
        onToggleTrackSelection = actions.onToggleTrackSelection,
        onSelectedFilePathsChange = actions.onSelectedFilePathsChange,
        onCloseSelection = actions.onCloseSelection,
        onVisibleSelectablePathsChanged = actions.onVisibleSelectablePathsChanged,
        isSearchOpen = isSearchOpen,
        topContentPadding = topContentPadding,
        bottomContentPadding = bottomContentPadding,
        modifier = Modifier.fillMaxSize()
    )
}
