package com.yuka.musicplayer.ui.app

import android.app.Activity
import android.content.Context
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yuka.musicplayer.audio.AudioEngine
import com.yuka.musicplayer.data.library.PlaylistRepository
import com.yuka.musicplayer.data.stats.PlaybackStatsSnapshot
import com.yuka.musicplayer.model.LibraryCatalogProjection
import com.yuka.musicplayer.model.PlaybackSource
import com.yuka.musicplayer.model.ViewState
import com.yuka.musicplayer.player.LibraryStateHolder
import com.yuka.musicplayer.player.PlaybackStateHolder
import com.yuka.musicplayer.player.QuickMixGenerator
import com.yuka.musicplayer.player.queue.QueueHelper
import com.yuka.musicplayer.ui.common.StableList
import com.yuka.musicplayer.ui.common.StableMap
import com.yuka.musicplayer.ui.common.StableRef
import com.yuka.musicplayer.ui.common.StableSet
import com.yuka.musicplayer.ui.components.glyphs.GlyphArrowBack
import com.yuka.musicplayer.ui.components.glyphs.TactileBox
import com.yuka.musicplayer.ui.dialogs.AppModalActionHandler
import com.yuka.musicplayer.ui.state.LibraryProjectionStateHolder
import com.yuka.musicplayer.ui.theme.OtoDisplayFont
import com.yuka.musicplayer.ui.theme.OtoMotion
import com.yuka.musicplayer.ui.theme.m3OnSurface
import com.yuka.musicplayer.ui.theme.m3SurfaceBase
import com.yuka.musicplayer.ui.theme.m3SurfaceContainerHigh
import com.yuka.musicplayer.ui.views.AppScreenContent
import com.yuka.musicplayer.ui.views.AppTabActions
import com.yuka.musicplayer.ui.views.HomeActions
import com.yuka.musicplayer.ui.views.LibraryActions
import com.yuka.musicplayer.ui.views.LibraryTabSlot
import com.yuka.musicplayer.ui.views.ModularBrowseActions
import com.yuka.musicplayer.ui.views.PlaylistActions
import com.yuka.musicplayer.ui.views.PlaylistTabSlot
import com.yuka.musicplayer.model.LibraryTabMode
import com.yuka.musicplayer.ui.views.SettingsView
import com.yuka.musicplayer.ui.views.catalog.AlbumsOverlayScreen
import com.yuka.musicplayer.ui.views.catalog.ArtistsOverlayScreen
import com.yuka.musicplayer.ui.views.search.GlobalSearchScreen
import com.yuka.musicplayer.ui.views.stats.StatisticsView
import com.yuka.musicplayer.update.UpdateCheckState
import com.yuka.musicplayer.util.AppPermissionState
import com.yuka.musicplayer.util.scanner.AudioDiscoveryEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Coordinates the 3-level LIFO BackHandler hierarchy, 4-tab navigation screen content,
 * and fullscreen Global Search / Settings overlays.
 */
@Composable
internal fun AppNavigationHost(
    context: Context,
    activity: Activity?,
    audioEngine: AudioEngine,
    viewState: ViewState,
    onViewStateChange: (ViewState) -> Unit,
    tabBackStack: TabBackStack,
    rootExitGuard: RootBackExitGuard,
    navigateToTab: (ViewState) -> Unit,
    libraryState: LibraryStateHolder,
    projectionState: LibraryProjectionStateHolder,
    playbackState: PlaybackStateHolder,
    settingsState: AppSettingsStateHolder,
    modalState: AppModalStateHolder,
    permState: AppPermissionState,
    modalActionHandler: AppModalActionHandler,
    floatingHeaderTopPadding: Dp,
    bottomContentPadding: Dp,
    statsSnapshot: PlaybackStatsSnapshot = PlaybackStatsSnapshot.EMPTY,
    connectedDacName: String = "",
    isDacConnected: Boolean = false
) {
    val coroutineScope = rememberCoroutineScope()

    // Priority 1 (Lowest LIFO): Double-back guard prevents accidental edge-swipe exit
    BackHandler(enabled = true) {
        val isAudioActive = playbackState.isPlaying || playbackState.currentTrack != null
        when (rootExitGuard.onRootBackPressed(android.os.SystemClock.uptimeMillis(), isAudioActive)) {
            RootBackDecision.SHOW_EXIT_PROMPT -> {
                Toast.makeText(context, "Press back again to exit", Toast.LENGTH_SHORT).show()
            }
            RootBackDecision.EXIT_TO_BACKGROUND -> activity?.moveTaskToBack(true)
            RootBackDecision.FINISH_ACTIVITY -> activity?.finish()
        }
    }

    // Priority 2: Pop top-level tab history
    BackHandler(enabled = tabBackStack.canPop(viewState)) {
        modalState.clearLibrarySelection()
        val previousTab = tabBackStack.pop(viewState)
        if (previousTab != null) {
            onViewStateChange(previousTab)
        }
    }

    // Priority 3: Exit multi-selection mode
    BackHandler(enabled = !playbackState.isNowPlayingVisible && modalState.isLibrarySelectionMode) {
        modalState.clearLibrarySelection()
    }

    val triggerShuffleLibrary = remember(libraryState, playbackState) {
        {
            val playable = libraryState.playableFiles
            if (playable.isNotEmpty()) {
                playbackState.playTrack(
                    file = playable.random(),
                    isAutoAdvance = false,
                    recordHistory = true,
                    source = PlaybackSource.LIBRARY,
                    playlistId = null,
                    targetSource = PlaybackSource.LIBRARY,
                    initialSeekSeconds = -1.0,
                    fromPriorityQueue = false,
                    expandNowPlaying = true,
                    queueContextFiles = playable,
                    shuffleOverride = true
                )
            }
        }
    }
    val onOpenPlaylistDetail = remember(libraryState, modalState, navigateToTab) {
        { playlistId: String ->
            libraryState.selectedPlaylistId = playlistId
            modalState.pendingOpenPlaylistId = playlistId
            navigateToTab(ViewState.PLAYLIST)
        }
    }
    val onSelectLibraryItem = remember(playbackState, libraryState) {
        { scannedItem: com.yuka.musicplayer.model.ScannedMusicItem ->
            playbackState.playTrack(
                file = scannedItem.file,
                isAutoAdvance = false,
                recordHistory = true,
                source = PlaybackSource.LIBRARY,
                playlistId = null,
                targetSource = PlaybackSource.LIBRARY,
                initialSeekSeconds = -1.0,
                fromPriorityQueue = false,
                expandNowPlaying = true,
                queueContextFiles = libraryState.playableFiles
            )
        }
    }
    val onTrackActionTarget = remember(modalState) {
        { file: java.io.File ->
            modalState.trackOptionsOpenedFromNowPlaying = false
            modalState.trackActionTarget = file
        }
    }

    val tabActions = remember(
        libraryState, playbackState, modalState, permState, audioEngine,
        modalActionHandler, navigateToTab, coroutineScope, context, settingsState.navBarTabs
    ) {
        AppTabActions(
            home = HomeActions(
                onOpenStatistics = { navigateToTab(ViewState.STATISTICS) },
                onOpenAlbumDetail = { albumKey ->
                    modalState.clearLibrarySelection()
                    modalState.activeBrowseOverlay = LibraryBrowseDestination.AlbumDetail(
                        albumKey = albumKey,
                        returnTo = null
                    )
                },
                onOpenAlbumsOverlay = { navigateToTab(ViewState.ALBUMS) },
                onPlayTracksSequential = { items ->
                    val playable = items.filter { it.isSupported }.map { it.file }
                    if (playable.isNotEmpty()) {
                        playbackState.playTrack(
                            file = playable.first(),
                            isAutoAdvance = false,
                            recordHistory = true,
                            source = PlaybackSource.LIBRARY,
                            playlistId = null,
                            targetSource = PlaybackSource.LIBRARY,
                            initialSeekSeconds = -1.0,
                            fromPriorityQueue = false,
                            expandNowPlaying = true,
                            queueContextFiles = playable,
                            shuffleOverride = false
                        )
                    }
                },
                onOpenPeq = { modalState.showPeqModal = true },
                onNavigateToTab = navigateToTab,
                onOpenPlaylistDetail = onOpenPlaylistDetail,
                onShuffleLibrary = triggerShuffleLibrary,
                onOpenQuickMix = {
                    modalState.clearLibrarySelection()
                    val seed = modalState.quickMixSeedCounter
                    modalState.activeQuickMix = QuickMixGenerator.buildQuickMix(
                        scannedItems = libraryState.scannedLibraryItems,
                        favoritePaths = libraryState.playlistSet,
                        seed = seed
                    )
                    modalState.showQuickMixSheet = true
                },
                onSelectLibraryItem = onSelectLibraryItem,
                onTrackActionTarget = onTrackActionTarget
            ),
            library = LibraryActions(
                onRequestAllFilesAccess = permState.requestAllFilesAccessPermission,
                onChangeDirectory = { modalState.showFolderPickerDialog = true },
                onSelectSortField = { field, order ->
                    libraryState.librarySortField = field
                    libraryState.librarySortOrder = order
                },
                onShuffleLibrary = triggerShuffleLibrary,
                onRefreshLibrary = libraryState.refreshLibrary,
                onTrackActionTarget = onTrackActionTarget,
                onSelectLibraryItem = onSelectLibraryItem,
                onSelectFolderTrack = { scannedItem, folderFiles ->
                    val playableFolder = folderFiles.filter { AudioDiscoveryEngine.isSupportedAudioFile(it) }
                        .ifEmpty { listOf(scannedItem.file) }
                    playbackState.playTrack(
                        file = scannedItem.file,
                        isAutoAdvance = false,
                        recordHistory = true,
                        source = PlaybackSource.LIBRARY,
                        playlistId = null,
                        targetSource = PlaybackSource.LIBRARY,
                        initialSeekSeconds = -1.0,
                        fromPriorityQueue = false,
                        expandNowPlaying = true,
                        queueContextFiles = playableFolder
                    )
                },
                onPlayFolderTracks = { files, shuffle ->
                    val playable = files.filter { AudioDiscoveryEngine.isSupportedAudioFile(it) }
                    if (playable.isNotEmpty()) {
                        val target = if (shuffle) playable.random() else playable.first()
                        playbackState.playTrack(
                            file = target,
                            isAutoAdvance = false,
                            recordHistory = true,
                            source = PlaybackSource.LIBRARY,
                            playlistId = null,
                            targetSource = PlaybackSource.LIBRARY,
                            initialSeekSeconds = -1.0,
                            fromPriorityQueue = false,
                            expandNowPlaying = true,
                            queueContextFiles = playable,
                            shuffleOverride = shuffle
                        )
                    }
                },
                onSelectionModeChange = { modalState.isLibrarySelectionMode = it },
                onSelectedFilePathsChange = { modalState.selectedLibraryFilePaths = it },
                onVisibleSelectablePathsChanged = { modalState.visibleSelectablePaths = it },
                onConsumedInitialSelectedFile = { modalState.initialMultiSelectFile = null }
            ),
            playlist = PlaylistActions(
                onSelectPlaylistTab = { id -> libraryState.selectedPlaylistId = id },
                onCreatePlaylistClick = { modalState.showCreatePlaylistDialog = true },
                onRenamePlaylistClick = { playlist -> modalState.playlistToRename = playlist },
                onDeletePlaylistClick = { playlist ->
                    modalState.playlistToDeleteConfirm = playlist
                },
                onCycleRepeat = playbackState.cycleRepeat,
                onOpenQueue = { modalState.showQueuePanel = true },
                onPlayPlaylistFile = { file, playlistId ->
                    playbackState.playTrack(file, false, true, PlaybackSource.PLAYLIST, playlistId, PlaybackSource.PLAYLIST, -1.0, false, true)
                },
                onPlaylistFileRemoved = { playlistId, path ->
                    val pl = libraryState.allPlaylists.firstOrNull { it.id == playlistId }
                    val item = libraryState.scannedItemsMap[path]
                    val label = item?.displayTitle?.takeIf { it.isNotBlank() }
                        ?: item?.title?.takeIf { it.isNotBlank() }
                        ?: File(path).nameWithoutExtension.ifBlank { File(path).name }
                    modalState.pendingPlaylistTrackRemoval = PendingPlaylistTrackRemoval(
                        playlistId = playlistId,
                        playlistName = pl?.name ?: "Playlist",
                        trackPaths = listOf(path),
                        displayLabel = label
                    )
                },
                onClearPlaylistAction = { playlistId ->
                    val pl = libraryState.allPlaylists.firstOrNull { it.id == playlistId }
                    if (pl != null && pl.trackPaths.isNotEmpty()) {
                        modalState.playlistToClear = pl
                    }
                },
                onPlayPlaylistSequential = { playlist ->
                    val tracks = PlaylistRepository.resolvePlaylistTracks(playlist.trackPaths, emptyList(), libraryState.supportedFileMap)
                    if (tracks.isNotEmpty()) {
                        playbackState.isShuffleEnabled = false
                        playbackState.playTrack(tracks.first(), false, true, PlaybackSource.PLAYLIST, playlist.id, PlaybackSource.PLAYLIST, -1.0, false, true)
                    } else {
                        Toast.makeText(context, "No playable tracks in this playlist", Toast.LENGTH_SHORT).show()
                    }
                },
                onPlayPlaylistShuffled = { playlist ->
                    val tracks = PlaylistRepository.resolvePlaylistTracks(playlist.trackPaths, emptyList(), libraryState.supportedFileMap)
                    if (tracks.isNotEmpty()) {
                        playbackState.isShuffleEnabled = true
                        playbackState.playTrack(tracks.random(), false, true, PlaybackSource.PLAYLIST, playlist.id, PlaybackSource.PLAYLIST, -1.0, false, true)
                    } else {
                        Toast.makeText(context, "No playable tracks in this playlist", Toast.LENGTH_SHORT).show()
                    }
                },
                onTogglePinPlaylist = { playlist ->
                    coroutineScope.launch(Dispatchers.IO) {
                        val updated = PlaylistRepository.togglePin(context, playlist.id)
                        if (updated != null) {
                            withContext(Dispatchers.Main) {
                                libraryState.allPlaylists = updated
                                val msg = if (!playlist.isPinned) "Pinned '${playlist.name}'" else "Unpinned '${playlist.name}'"
                                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                },
                onTrackActionTarget = onTrackActionTarget,
                onConsumedPendingOpenPlaylistId = { modalState.pendingOpenPlaylistId = null },
                onActiveDetailPlaylistChanged = { modalState.activeDetailPlaylistId = it },
                onToggleTrackSelection = { path ->
                    val current = modalState.selectedLibraryFilePaths
                    modalState.selectedLibraryFilePaths = if (path in current) current - path else current + path
                },
                onSelectedFilePathsChange = { modalState.selectedLibraryFilePaths = it },
                onCloseSelection = { modalState.clearLibrarySelection() },
                onVisibleSelectablePathsChanged = { modalState.visibleSelectablePaths = it }
            ),
            modular = ModularBrowseActions(
                onOpenAlbum = { albumKey ->
                    modalState.clearLibrarySelection()
                    modalState.activeBrowseOverlay = LibraryBrowseDestination.AlbumDetail(
                        albumKey = albumKey,
                        returnTo = null
                    )
                },
                onOpenArtist = { artistKey ->
                    modalState.clearLibrarySelection()
                    modalState.activeBrowseOverlay = LibraryBrowseDestination.ArtistDetail(
                        artistKey = artistKey,
                        returnTo = null
                    )
                },
                onClearBrowseDetail = {
                    modalState.clearLibrarySelection()
                    modalState.activeBrowseOverlay = null
                },
                onOpenEmbeddedAlbum = { albumKey ->
                    modalState.clearLibrarySelection()
                    modalState.embeddedAlbumDetailKey = albumKey
                },
                onOpenEmbeddedArtist = { artistKey ->
                    modalState.clearLibrarySelection()
                    modalState.embeddedArtistDetailKey = artistKey
                },
                onClearEmbeddedAlbum = {
                    modalState.clearLibrarySelection()
                    modalState.embeddedAlbumDetailKey = null
                },
                onClearEmbeddedArtist = {
                    modalState.clearLibrarySelection()
                    modalState.embeddedArtistDetailKey = null
                },
                onPlayCatalogTrack = { item, queueList ->
                    val contextFiles = queueList.filter { it.isSupported }.map { it.file }.ifEmpty { listOf(item.file) }
                    playbackState.playTrack(
                        file = item.file,
                        isAutoAdvance = false,
                        recordHistory = true,
                        source = PlaybackSource.LIBRARY,
                        playlistId = null,
                        targetSource = PlaybackSource.LIBRARY,
                        initialSeekSeconds = -1.0,
                        fromPriorityQueue = false,
                        expandNowPlaying = true,
                        queueContextFiles = contextFiles
                    )
                },
                onPlayCatalogTracks = { items, shuffle ->
                    val files = items.filter { it.isSupported }.map { it.file }
                    if (files.isNotEmpty()) {
                        val target = if (shuffle) files.random() else files.first()
                        playbackState.playTrack(
                            file = target,
                            isAutoAdvance = false,
                            recordHistory = true,
                            source = PlaybackSource.LIBRARY,
                            playlistId = null,
                            targetSource = PlaybackSource.LIBRARY,
                            initialSeekSeconds = -1.0,
                            fromPriorityQueue = false,
                            expandNowPlaying = true,
                            queueContextFiles = files,
                            shuffleOverride = shuffle
                        )
                    }
                },
                onBulkAddToPlaylist = { files ->
                    modalState.selectedTracksForPlaylist = files
                    modalState.trackToAddForPlaylist = null
                    modalState.showSelectPlaylistDialog = true
                },
                onBulkDelete = { files ->
                    modalState.tracksToDelete = files
                }
            )
        )
    }

    val stableScannedItems = remember(libraryState.scannedLibraryItems) { StableList(libraryState.scannedLibraryItems) }
    val stablePlaylists = remember(libraryState.allPlaylists) { StableList(libraryState.allPlaylists) }
    val stablePlaylistSet = remember(libraryState.playlistSet) { StableSet(libraryState.playlistSet) }
    val stableSelectedPaths = remember(modalState.selectedLibraryFilePaths) { StableSet(modalState.selectedLibraryFilePaths) }
    val stableScannedMap = remember(libraryState.scannedItemsMap) { StableMap(libraryState.scannedItemsMap) }
    val stableMusicRootDir = remember(libraryState.musicRootDirectory) { StableRef(libraryState.musicRootDirectory) }
    val stableCurrentTrack = remember(playbackState.currentTrack) { StableRef(playbackState.currentTrack) }
    val stableInitialSelectedFile = remember(modalState.initialMultiSelectFile) { StableRef(modalState.initialMultiSelectFile) }
    val stableRootFolderSlice = remember(projectionState.rootFolderSlice) { StableRef(projectionState.rootFolderSlice) }

    AppScreenContent(
        activeTab = viewState,
        activeNavTabs = settingsState.navBarTabs,
        actions = tabActions,
        homeBentoState = projectionState.homeBentoState,
        statsSnapshot = statsSnapshot,
        catalogProjection = projectionState.catalogProjection,
        connectedDacName = connectedDacName,
        isDacConnected = isDacConnected,
        isPeqActive = settingsState.peqConfig.enabled,
        isCompressorActive = settingsState.compressorConfig.enabled,
        musicRootDirectory = stableMusicRootDir,
        scannedItems = stableScannedItems,
        isScanningLibrary = libraryState.isScanningLibrary,
        isMusicDirectoryConfigured = libraryState.isMusicDirectoryConfigured,
        isAllFilesAccessGranted = permState.isAllFilesAccessGranted,
        currentTrack = stableCurrentTrack,
        playlistSet = stablePlaylistSet,
        librarySortField = libraryState.librarySortField,
        librarySortOrder = libraryState.librarySortOrder,
        isSelectionMode = modalState.isLibrarySelectionMode,
        selectedFilePaths = stableSelectedPaths,
        initialSelectedFile = stableInitialSelectedFile,
        playlists = stablePlaylists,
        selectedPlaylistId = libraryState.selectedPlaylistId ?: "",
        activePlayingPlaylistId = playbackState.activePlayingPlaylistId,
        repeatMode = playbackState.repeatMode,
        priorityQueueSize = playbackState.priorityQueue.size,
        scannedItemsMap = stableScannedMap,
        precomputedRootFolderSlice = stableRootFolderSlice,
        precomputedFlatLibrary = projectionState.precomputedFlatLibrary,
        isNowPlayingVisible = playbackState.isNowPlayingVisible,
        pendingOpenPlaylistId = modalState.pendingOpenPlaylistId,
        playlistTabReselectNonce = modalState.playlistTabReselectNonce,
        embeddedArtistDetailKey = modalState.embeddedArtistDetailKey,
        embeddedAlbumDetailKey = modalState.embeddedAlbumDetailKey,
        isSearchOpen = modalState.isSearchPageOpen,
        topContentPadding = floatingHeaderTopPadding,
        bottomContentPadding = bottomContentPadding,
        modifier = Modifier.fillMaxSize()
    )

    val detachedDest = modalState.activeBrowseOverlay
    val isDetachedPrimaryOverlayVisible = (detachedDest is LibraryBrowseDestination.SongsRoot ||
        detachedDest is LibraryBrowseDestination.FoldersRoot ||
        detachedDest is LibraryBrowseDestination.PlaylistsRoot) &&
        !playbackState.isNowPlayingVisible &&
        !modalState.isSearchPageOpen &&
        !modalState.showSettingsModal

    if (isDetachedPrimaryOverlayVisible) {
        BackHandler(enabled = true) {
            modalState.clearLibrarySelection()
            modalState.activeBrowseOverlay = null
        }
    }

    AnimatedVisibility(
        visible = isDetachedPrimaryOverlayVisible,
        enter = slideInHorizontally(
            initialOffsetX = { (it * 0.22f).toInt() },
            animationSpec = tween(durationMillis = OtoMotion.DrilldownEnterMs, easing = OtoMotion.EmphasizedDecelerate)
        ) + fadeIn(animationSpec = tween(durationMillis = OtoMotion.DrilldownEnterMs, easing = OtoMotion.EmphasizedDecelerate)),
        exit = slideOutHorizontally(
            targetOffsetX = { (it * 0.22f).toInt() },
            animationSpec = tween(durationMillis = OtoMotion.DrilldownExitMs, easing = OtoMotion.EmphasizedAccelerate)
        ) + fadeOut(animationSpec = tween(durationMillis = OtoMotion.DrilldownExitMs, easing = OtoMotion.EmphasizedAccelerate)),
        modifier = Modifier.fillMaxSize()
    ) {
        val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
        val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        val detachedTopPad = statusTop + 58.dp
        val detachedBottomPad = navBottom + if (playbackState.currentTrack != null) 88.dp else 18.dp
        val pageTitle = when (detachedDest) {
            is LibraryBrowseDestination.SongsRoot -> "Songs"
            is LibraryBrowseDestination.FoldersRoot -> "Folders"
            is LibraryBrowseDestination.PlaylistsRoot -> "Playlists"
            else -> ""
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(m3SurfaceBase().copy(alpha = 1f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) {}
        ) {
            when (detachedDest) {
                is LibraryBrowseDestination.SongsRoot -> LibraryTabSlot(
                    forcedTab = LibraryTabMode.ALL_SONGS,
                    musicRootDirectory = stableMusicRootDir,
                    scannedItems = stableScannedItems,
                    isScanningLibrary = libraryState.isScanningLibrary,
                    isMusicDirectoryConfigured = libraryState.isMusicDirectoryConfigured,
                    isAllFilesAccessGranted = permState.isAllFilesAccessGranted,
                    currentTrack = stableCurrentTrack,
                    playlistSet = stablePlaylistSet,
                    librarySortField = libraryState.librarySortField,
                    librarySortOrder = libraryState.librarySortOrder,
                    initialSelectedFile = stableInitialSelectedFile,
                    isNowPlayingVisible = playbackState.isNowPlayingVisible,
                    isSelectionMode = modalState.isLibrarySelectionMode,
                    selectedFilePaths = stableSelectedPaths,
                    precomputedRootFolderSlice = stableRootFolderSlice,
                    precomputedFlatLibrary = projectionState.precomputedFlatLibrary,
                    isSearchOpen = modalState.isSearchPageOpen,
                    actions = tabActions.library,
                    topContentPadding = detachedTopPad,
                    bottomContentPadding = detachedBottomPad
                )
                is LibraryBrowseDestination.FoldersRoot -> LibraryTabSlot(
                    forcedTab = LibraryTabMode.FOLDERS,
                    musicRootDirectory = stableMusicRootDir,
                    scannedItems = stableScannedItems,
                    isScanningLibrary = libraryState.isScanningLibrary,
                    isMusicDirectoryConfigured = libraryState.isMusicDirectoryConfigured,
                    isAllFilesAccessGranted = permState.isAllFilesAccessGranted,
                    currentTrack = stableCurrentTrack,
                    playlistSet = stablePlaylistSet,
                    librarySortField = libraryState.librarySortField,
                    librarySortOrder = libraryState.librarySortOrder,
                    initialSelectedFile = stableInitialSelectedFile,
                    isNowPlayingVisible = playbackState.isNowPlayingVisible,
                    isSelectionMode = modalState.isLibrarySelectionMode,
                    selectedFilePaths = stableSelectedPaths,
                    precomputedRootFolderSlice = stableRootFolderSlice,
                    precomputedFlatLibrary = projectionState.precomputedFlatLibrary,
                    isSearchOpen = modalState.isSearchPageOpen,
                    actions = tabActions.library,
                    topContentPadding = detachedTopPad,
                    bottomContentPadding = detachedBottomPad
                )
                is LibraryBrowseDestination.PlaylistsRoot -> PlaylistTabSlot(
                    playlists = stablePlaylists,
                    selectedPlaylistId = libraryState.selectedPlaylistId ?: "",
                    activePlayingPlaylistId = playbackState.activePlayingPlaylistId,
                    currentTrack = stableCurrentTrack,
                    repeatMode = playbackState.repeatMode,
                    priorityQueueSize = playbackState.priorityQueue.size,
                    isNowPlayingVisible = playbackState.isNowPlayingVisible,
                    scannedItemsMap = stableScannedMap,
                    pendingOpenPlaylistId = modalState.pendingOpenPlaylistId,
                    playlistTabReselectNonce = modalState.playlistTabReselectNonce,
                    isSelectionMode = modalState.isLibrarySelectionMode,
                    selectedFilePaths = stableSelectedPaths,
                    isSearchOpen = modalState.isSearchPageOpen,
                    actions = tabActions.playlist,
                    topContentPadding = detachedTopPad,
                    bottomContentPadding = detachedBottomPad
                )
                else -> Unit
            }

            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TactileBox(
                    onClick = {
                        modalState.clearLibrarySelection()
                        modalState.activeBrowseOverlay = null
                    },
                    pressedScale = 0.88f,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(m3SurfaceContainerHigh().copy(alpha = 0.96f))
                ) {
                    GlyphArrowBack(color = m3OnSurface(), modifier = Modifier.size(18.dp))
                }
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = pageTitle,
                    color = m3OnSurface(),
                    fontFamily = OtoDisplayFont,
                    fontWeight = FontWeight.Bold,
                    fontSize = 20.sp
                )
            }
        }
    }
}

@Composable
internal fun AppFullScreenOverlays(
    modalState: AppModalStateHolder,
    playbackState: PlaybackStateHolder,
    libraryState: LibraryStateHolder,
    settingsState: AppSettingsStateHolder,
    permState: AppPermissionState,
    welcomeModalCycle: WelcomeModalCycleState,
    updateCheckState: UpdateCheckState,
    catalogProjection: LibraryCatalogProjection = LibraryCatalogProjection.EMPTY,
    statsSnapshot: PlaybackStatsSnapshot = PlaybackStatsSnapshot.EMPTY,
    connectedDacName: String = "",
    isDacConnected: Boolean = false,
    onNavigateToPlaylist: (String) -> Unit,
    onNavigateToModularPage: (ViewState) -> Unit = {}
) {
    val activeBrowse = modalState.activeBrowseOverlay
    val isArtistsOverlayVisible = (activeBrowse is LibraryBrowseDestination.ArtistsRoot ||
        activeBrowse is LibraryBrowseDestination.ArtistDetail) &&
        !playbackState.isNowPlayingVisible &&
        !modalState.isSearchPageOpen &&
        !modalState.showSettingsModal

    val isAlbumsOverlayVisible = (activeBrowse is LibraryBrowseDestination.AlbumsRoot ||
        activeBrowse is LibraryBrowseDestination.AlbumDetail) &&
        !playbackState.isNowPlayingVisible &&
        !modalState.isSearchPageOpen &&
        !modalState.showSettingsModal

    val isStatisticsVisible = modalState.showStatisticsModal &&
        !playbackState.isNowPlayingVisible &&
        !modalState.isSearchPageOpen &&
        !modalState.showSettingsModal &&
        !isArtistsOverlayVisible &&
        !isAlbumsOverlayVisible

    AnimatedVisibility(
        visible = isStatisticsVisible,
        enter = slideInHorizontally(
            initialOffsetX = { (it * 0.22f).toInt() },
            animationSpec = tween(durationMillis = OtoMotion.DrilldownEnterMs, easing = OtoMotion.EmphasizedDecelerate)
        ) + fadeIn(animationSpec = tween(durationMillis = OtoMotion.DrilldownEnterMs, easing = OtoMotion.EmphasizedDecelerate)),
        exit = slideOutHorizontally(
            targetOffsetX = { (it * 0.22f).toInt() },
            animationSpec = tween(durationMillis = OtoMotion.DrilldownExitMs, easing = OtoMotion.EmphasizedAccelerate)
        ) + fadeOut(animationSpec = tween(durationMillis = OtoMotion.DrilldownExitMs, easing = OtoMotion.EmphasizedAccelerate)),
        modifier = Modifier.fillMaxSize()
    ) {
        StatisticsView(
            liveSnapshot = statsSnapshot,
            catalogProjection = catalogProjection,
            scannedItems = libraryState.scannedLibraryItems,
            scannedItemsMap = libraryState.scannedItemsMap,
            connectedDacName = connectedDacName,
            isDacConnected = isDacConnected,
            hasMiniPlayer = playbackState.currentTrack != null,
            onPlayTrack = { item, queueList ->
                val contextFiles = queueList.filter { it.isSupported }.map { it.file }.ifEmpty { listOf(item.file) }
                playbackState.playTrack(
                    file = item.file,
                    isAutoAdvance = false,
                    recordHistory = true,
                    source = PlaybackSource.LIBRARY,
                    playlistId = null,
                    targetSource = PlaybackSource.LIBRARY,
                    initialSeekSeconds = -1.0,
                    fromPriorityQueue = false,
                    expandNowPlaying = true,
                    queueContextFiles = contextFiles
                )
            },
            onOpenAlbum = { albumKey ->
                modalState.clearLibrarySelection()
                modalState.activeBrowseOverlay = LibraryBrowseDestination.AlbumDetail(
                    albumKey = albumKey,
                    returnTo = null
                )
            },
            onOpenArtist = { artistKey ->
                modalState.clearLibrarySelection()
                modalState.activeBrowseOverlay = LibraryBrowseDestination.ArtistDetail(
                    artistKey = artistKey,
                    returnTo = null
                )
            },
            onClose = { modalState.showStatisticsModal = false },
            modifier = Modifier.fillMaxSize()
        )
    }

    AnimatedVisibility(
        visible = isArtistsOverlayVisible,
        enter = slideInHorizontally(
            initialOffsetX = { (it * 0.22f).toInt() },
            animationSpec = tween(durationMillis = OtoMotion.DrilldownEnterMs, easing = OtoMotion.EmphasizedDecelerate)
        ) + fadeIn(animationSpec = tween(durationMillis = OtoMotion.DrilldownEnterMs, easing = OtoMotion.EmphasizedDecelerate)),
        exit = slideOutHorizontally(
            targetOffsetX = { (it * 0.22f).toInt() },
            animationSpec = tween(durationMillis = OtoMotion.DrilldownExitMs, easing = OtoMotion.EmphasizedAccelerate)
        ) + fadeOut(animationSpec = tween(durationMillis = OtoMotion.DrilldownExitMs, easing = OtoMotion.EmphasizedAccelerate)),
        modifier = Modifier.fillMaxSize()
    ) {
        ArtistsOverlayScreen(
            catalog = catalogProjection,
            selectedArtistKey = (activeBrowse as? LibraryBrowseDestination.ArtistDetail)?.artistKey,
            currentPlayingPath = playbackState.currentTrack?.file?.absolutePath,
            playlistSet = libraryState.playlistSet,
            isSelectionMode = modalState.isLibrarySelectionMode,
            selectedFilePaths = modalState.selectedLibraryFilePaths,
            onToggleTrackSelection = { path ->
                val cur = modalState.selectedLibraryFilePaths
                modalState.selectedLibraryFilePaths = if (path in cur) cur - path else cur + path
            },
            onSelectedFilePathsChange = { modalState.selectedLibraryFilePaths = it },
            onCloseSelection = { modalState.clearLibrarySelection() },
            onBulkAddToPlaylist = { files ->
                modalState.selectedTracksForPlaylist = files
                modalState.trackToAddForPlaylist = null
                modalState.showSelectPlaylistDialog = true
            },
            onBulkDelete = { files -> modalState.tracksToDelete = files },
            onOpenArtist = { key ->
                modalState.clearLibrarySelection()
                modalState.activeBrowseOverlay = LibraryBrowseDestination.ArtistDetail(
                    artistKey = key,
                    returnTo = LibraryBrowseDestination.ArtistsRoot
                )
            },
            onOpenAlbum = { albumKey ->
                val originArtist = modalState.activeBrowseOverlay as? LibraryBrowseDestination.ArtistDetail
                modalState.clearLibrarySelection()
                modalState.activeBrowseOverlay = LibraryBrowseDestination.AlbumDetail(
                    albumKey = albumKey,
                    returnTo = originArtist
                )
            },
            onBackToRoot = {
                modalState.clearLibrarySelection()
                modalState.activeBrowseOverlay = resolveBrowseBackDestination(modalState.activeBrowseOverlay)
            },
            onSelectTrack = { item, queueList ->
                val contextFiles = queueList.filter { it.isSupported }.map { it.file }.ifEmpty { listOf(item.file) }
                playbackState.playTrack(
                    file = item.file,
                    isAutoAdvance = false,
                    recordHistory = true,
                    source = PlaybackSource.LIBRARY,
                    playlistId = null,
                    targetSource = PlaybackSource.LIBRARY,
                    initialSeekSeconds = -1.0,
                    fromPriorityQueue = false,
                    expandNowPlaying = true,
                    queueContextFiles = contextFiles
                )
            },
            onPlayTracks = { items, shuffle ->
                val files = items.filter { it.isSupported }.map { it.file }
                if (files.isNotEmpty()) {
                    val target = if (shuffle) files.random() else files.first()
                    playbackState.playTrack(
                        file = target,
                        isAutoAdvance = false,
                        recordHistory = true,
                        source = PlaybackSource.LIBRARY,
                        playlistId = null,
                        targetSource = PlaybackSource.LIBRARY,
                        initialSeekSeconds = -1.0,
                        fromPriorityQueue = false,
                        expandNowPlaying = true,
                        queueContextFiles = files,
                        shuffleOverride = shuffle
                    )
                }
            },
            onTrackLongPressed = { file ->
                modalState.trackOptionsOpenedFromNowPlaying = false
                modalState.trackActionTarget = file
            },
            onClose = {
                modalState.clearLibrarySelection()
                modalState.activeBrowseOverlay = null
            },
            modifier = Modifier.fillMaxSize()
        )
    }

    AnimatedVisibility(
        visible = isAlbumsOverlayVisible,
        enter = slideInHorizontally(
            initialOffsetX = { (it * 0.22f).toInt() },
            animationSpec = tween(durationMillis = OtoMotion.DrilldownEnterMs, easing = OtoMotion.EmphasizedDecelerate)
        ) + fadeIn(animationSpec = tween(durationMillis = OtoMotion.DrilldownEnterMs, easing = OtoMotion.EmphasizedDecelerate)),
        exit = slideOutHorizontally(
            targetOffsetX = { (it * 0.22f).toInt() },
            animationSpec = tween(durationMillis = OtoMotion.DrilldownExitMs, easing = OtoMotion.EmphasizedAccelerate)
        ) + fadeOut(animationSpec = tween(durationMillis = OtoMotion.DrilldownExitMs, easing = OtoMotion.EmphasizedAccelerate)),
        modifier = Modifier.fillMaxSize()
    ) {
        AlbumsOverlayScreen(
            catalog = catalogProjection,
            selectedAlbumKey = (activeBrowse as? LibraryBrowseDestination.AlbumDetail)?.albumKey,
            currentPlayingPath = playbackState.currentTrack?.file?.absolutePath,
            playlistSet = libraryState.playlistSet,
            isSelectionMode = modalState.isLibrarySelectionMode,
            selectedFilePaths = modalState.selectedLibraryFilePaths,
            onToggleTrackSelection = { path ->
                val cur = modalState.selectedLibraryFilePaths
                modalState.selectedLibraryFilePaths = if (path in cur) cur - path else cur + path
            },
            onSelectedFilePathsChange = { modalState.selectedLibraryFilePaths = it },
            onCloseSelection = { modalState.clearLibrarySelection() },
            onBulkAddToPlaylist = { files ->
                modalState.selectedTracksForPlaylist = files
                modalState.trackToAddForPlaylist = null
                modalState.showSelectPlaylistDialog = true
            },
            onBulkDelete = { files -> modalState.tracksToDelete = files },
            onOpenAlbum = { albumKey ->
                modalState.clearLibrarySelection()
                modalState.activeBrowseOverlay = LibraryBrowseDestination.AlbumDetail(
                    albumKey = albumKey,
                    returnTo = LibraryBrowseDestination.AlbumsRoot
                )
            },
            onBackToRoot = {
                modalState.clearLibrarySelection()
                modalState.activeBrowseOverlay = resolveBrowseBackDestination(modalState.activeBrowseOverlay)
            },
            onSelectTrack = { item, queueList ->
                val contextFiles = queueList.filter { it.isSupported }.map { it.file }.ifEmpty { listOf(item.file) }
                playbackState.playTrack(
                    file = item.file,
                    isAutoAdvance = false,
                    recordHistory = true,
                    source = PlaybackSource.LIBRARY,
                    playlistId = null,
                    targetSource = PlaybackSource.LIBRARY,
                    initialSeekSeconds = -1.0,
                    fromPriorityQueue = false,
                    expandNowPlaying = true,
                    queueContextFiles = contextFiles
                )
            },
            onPlayTracks = { items, shuffle ->
                val files = items.filter { it.isSupported }.map { it.file }
                if (files.isNotEmpty()) {
                    val target = if (shuffle) files.random() else files.first()
                    playbackState.playTrack(
                        file = target,
                        isAutoAdvance = false,
                        recordHistory = true,
                        source = PlaybackSource.LIBRARY,
                        playlistId = null,
                        targetSource = PlaybackSource.LIBRARY,
                        initialSeekSeconds = -1.0,
                        fromPriorityQueue = false,
                        expandNowPlaying = true,
                        queueContextFiles = files,
                        shuffleOverride = shuffle
                    )
                }
            },
            onTrackLongPressed = { file ->
                modalState.trackOptionsOpenedFromNowPlaying = false
                modalState.trackActionTarget = file
            },
            onClose = {
                modalState.clearLibrarySelection()
                modalState.activeBrowseOverlay = null
            },
            modifier = Modifier.fillMaxSize()
        )
    }

    AnimatedVisibility(
        visible = modalState.isSearchPageOpen && !playbackState.isNowPlayingVisible && !modalState.showSettingsModal,
        enter = OtoMotion.overlayFadeScaleEnter(),
        exit = OtoMotion.overlayFadeScaleExit(),
        modifier = Modifier.fillMaxSize()
    ) {
        GlobalSearchScreen(
            scannedItems = libraryState.scannedLibraryItems,
            catalogProjection = catalogProjection,
            playlists = libraryState.allPlaylists,
            rootDirectoryPath = libraryState.musicRootDirectory.absolutePath,
            currentPlayingPath = playbackState.currentTrack?.file?.absolutePath,
            playlistSet = libraryState.playlistSet,
            onSelectTrack = { scannedItem ->
                modalState.isSearchPageOpen = false
                playbackState.playTrack(
                    file = scannedItem.file,
                    isAutoAdvance = false,
                    recordHistory = true,
                    source = PlaybackSource.LIBRARY,
                    playlistId = null,
                    targetSource = PlaybackSource.LIBRARY,
                    initialSeekSeconds = -1.0,
                    fromPriorityQueue = false,
                    expandNowPlaying = true,
                    queueContextFiles = libraryState.playableFiles
                )
            },
            onPlayTracks = { items, shuffle ->
                val files = items.filter { it.isSupported }.map { it.file }
                if (files.isNotEmpty()) {
                    modalState.isSearchPageOpen = false
                    val target = if (shuffle) files.random() else files.first()
                    playbackState.playTrack(
                        file = target,
                        isAutoAdvance = false,
                        recordHistory = true,
                        source = PlaybackSource.LIBRARY,
                        playlistId = null,
                        targetSource = PlaybackSource.LIBRARY,
                        initialSeekSeconds = -1.0,
                        fromPriorityQueue = false,
                        expandNowPlaying = true,
                        queueContextFiles = files,
                        shuffleOverride = shuffle
                    )
                }
            },
            onOpenPlaylist = { playlist ->
                modalState.isSearchPageOpen = false
                onNavigateToPlaylist(playlist.id)
            },
            onOpenAlbumsRoot = {
                modalState.clearLibrarySelection()
                modalState.isSearchPageOpen = false
                onNavigateToModularPage(ViewState.ALBUMS)
            },
            onOpenArtistsRoot = {
                modalState.clearLibrarySelection()
                modalState.isSearchPageOpen = false
                onNavigateToModularPage(ViewState.ARTISTS)
            },
            onOpenAlbumPage = { albumKey ->
                modalState.clearLibrarySelection()
                modalState.isSearchPageOpen = false
                modalState.activeBrowseOverlay = if (albumKey.isNotEmpty()) {
                    LibraryBrowseDestination.AlbumDetail(albumKey)
                } else {
                    LibraryBrowseDestination.AlbumsRoot
                }
            },
            onOpenArtistPage = { artistKey ->
                modalState.clearLibrarySelection()
                modalState.isSearchPageOpen = false
                modalState.activeBrowseOverlay = if (artistKey.isNotEmpty()) {
                    LibraryBrowseDestination.ArtistDetail(artistKey)
                } else {
                    LibraryBrowseDestination.ArtistsRoot
                }
            },
            onTrackLongPressed = { file ->
                modalState.trackOptionsOpenedFromNowPlaying = false
                modalState.trackActionTarget = file
            },
            isSelectionMode = modalState.isLibrarySelectionMode,
            selectedFilePaths = modalState.selectedLibraryFilePaths,
            onToggleTrackSelection = { path ->
                val current = modalState.selectedLibraryFilePaths
                modalState.selectedLibraryFilePaths = if (path in current) current - path else current + path
            },
            onSelectedFilePathsChange = { modalState.selectedLibraryFilePaths = it },
            onCloseSelection = { modalState.clearLibrarySelection() },
            onBulkAddToPlaylist = { files ->
                modalState.selectedTracksForPlaylist = files
                modalState.trackToAddForPlaylist = null
                modalState.showSelectPlaylistDialog = true
            },
            onBulkDelete = { files ->
                modalState.tracksToDelete = files
            },
            onClose = {
                modalState.clearLibrarySelection()
                modalState.isSearchPageOpen = false
            },
            modifier = Modifier.fillMaxSize()
        )
    }

    AnimatedVisibility(
        visible = modalState.showSettingsModal && !playbackState.isNowPlayingVisible,
        enter = slideInHorizontally(
            initialOffsetX = { (it * 0.22f).toInt() },
            animationSpec = tween(durationMillis = OtoMotion.DrilldownEnterMs, easing = OtoMotion.EmphasizedDecelerate)
        ) + fadeIn(animationSpec = tween(durationMillis = OtoMotion.DrilldownEnterMs, easing = OtoMotion.EmphasizedDecelerate)),
        exit = slideOutHorizontally(
            targetOffsetX = { (it * 0.22f).toInt() },
            animationSpec = tween(durationMillis = OtoMotion.DrilldownExitMs, easing = OtoMotion.EmphasizedAccelerate)
        ) + fadeOut(animationSpec = tween(durationMillis = OtoMotion.DrilldownExitMs, easing = OtoMotion.EmphasizedAccelerate)),
        modifier = Modifier.fillMaxSize()
    ) {
        SettingsView(
            settingsState = settingsState,
            isNotificationGranted = permState.isNotificationGranted,
            isStorageGranted = permState.isStorageGranted,
            isAllFilesAccessGranted = permState.isAllFilesAccessGranted,
            isBatteryOptimizationIgnored = permState.isBatteryOptimizationIgnored,
            visible = modalState.showSettingsModal,
            onRequestNotification = permState.requestNotificationPermission,
            onRequestStorage = permState.requestStoragePermission,
            onRequestAllFilesAccess = permState.requestAllFilesAccessPermission,
            onRequestBatteryOptimization = permState.requestBatteryOptimizationPermission,
            onOpenPermissionDialog = {
                modalState.showSettingsModal = false
                modalState.showPermissionDialog = true
            },
            onOpenHelp = {
                modalState.showSettingsModal = false
                modalState.showHelpPanel = true
            },
            updateCheckState = updateCheckState,
            onOpenUpdateDialog = {
                modalState.showSettingsModal = false
                welcomeModalCycle.showUpdatePanel = true
            },
            onOpenLogs = {
                modalState.showSettingsModal = false
                modalState.showSystemLogs = true
            },
            onOpenDonationModal = {
                modalState.showSettingsModal = false
                welcomeModalCycle.showDonationModal = true
            },
            onOpenPeq = {
                modalState.showSettingsModal = false
                modalState.showPeqModal = true
            },
            initialSubPage = modalState.settingsInitialSubPage,
            onBackFromRoot = { modalState.showSettingsModal = false },
            modifier = Modifier.fillMaxSize()
        )
    }
}
