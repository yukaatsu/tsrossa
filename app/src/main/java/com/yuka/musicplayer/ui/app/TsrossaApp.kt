package com.yuka.musicplayer.ui.app

import android.content.Context
import android.hardware.usb.UsbManager
import android.os.Build
import android.widget.Toast
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.statusBars
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.unit.dp
import com.yuka.musicplayer.audio.AudioEngine
import com.yuka.musicplayer.audio.AudioPlayerManager
import com.yuka.musicplayer.audio.rememberDacVolumeState
import com.yuka.musicplayer.core.prefs.AppPreferences
import com.yuka.musicplayer.data.stats.PlaybackActivityRecorder
import com.yuka.musicplayer.model.PlaybackSource
import com.yuka.musicplayer.model.ViewState
import com.yuka.musicplayer.player.QuickMixGenerator
import com.yuka.musicplayer.player.queue.QueueHelper
import com.yuka.musicplayer.player.rememberLibraryStateHolder
import com.yuka.musicplayer.player.rememberPlaybackStateHolder
import com.yuka.musicplayer.ui.components.nav.OtoNavigationDrawer
import com.yuka.musicplayer.ui.dialogs.QuickMixSheet
import com.yuka.musicplayer.util.PlaylistStorageHelper
import com.yuka.musicplayer.ui.diagnostics.rememberDacTelemetry
import com.yuka.musicplayer.ui.dialogs.AppModalActionHandler
import com.yuka.musicplayer.ui.state.rememberLibraryProjectionState
import com.yuka.musicplayer.ui.views.settings.SettingsSubPage
import com.yuka.musicplayer.update.UpdateCheckState
import com.yuka.musicplayer.util.findComponentActivity
import com.yuka.musicplayer.util.rememberAppPermissionState
import kotlinx.coroutines.launch

@Composable
fun TsrossaApp(audioEngine: AudioEngine) {
    val context = LocalContext.current
    val sharedPref = remember { AppPreferences.get(context) }
    val settingsState = rememberAppSettingsState(sharedPref, audioEngine)
    val permState = rememberAppPermissionState(context)
    val coroutineScope = rememberCoroutineScope()

    val hasCompletedOnboarding = remember {
        sharedPref.getBoolean("completed_permission_onboarding", false)
    }
    val modalState = rememberAppModalStateHolder(
        initialShowPermissionDialog = !permState.isStorageGranted ||
            (!permState.isNotificationGranted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasCompletedOnboarding)
    )

    val initialViewState = remember {
        val parsed = runCatching { ViewState.valueOf(settingsState.defaultScreenStr) }.getOrDefault(ViewState.HOME)
        if (parsed in settingsState.navBarTabs) parsed else ViewState.HOME
    }
    var viewState by remember { mutableStateOf(initialViewState) }
    LaunchedEffect(settingsState.navBarTabs) {
        if (ViewState.ARTISTS !in settingsState.navBarTabs) {
            modalState.embeddedArtistDetailKey = null
        }
        if (ViewState.ALBUMS !in settingsState.navBarTabs) {
            modalState.embeddedAlbumDetailKey = null
        }
        if (viewState !in settingsState.navBarTabs) {
            viewState = ViewState.HOME
        }
    }
    val tabBackStack = remember(initialViewState) { TabBackStack(rootTab = initialViewState) }
    val rootExitGuard = remember { RootBackExitGuard(windowMs = 2000L) }
    val navigateToTab: (ViewState) -> Unit = remember(settingsState) {
        { targetView ->
            modalState.playlistDetailReturnToOrigin = false
            val attachedTabs = settingsState.navBarTabs
            if (targetView in attachedTabs) {
                if (targetView == ViewState.PLAYLIST && viewState == ViewState.PLAYLIST && modalState.activeDetailPlaylistId != null) {
                    modalState.playlistTabReselectNonce++
                }
                if (targetView == ViewState.ARTISTS && viewState == ViewState.ARTISTS && modalState.embeddedArtistDetailKey != null) {
                    modalState.embeddedArtistDetailKey = null
                }
                if (targetView == ViewState.ALBUMS && viewState == ViewState.ALBUMS && modalState.embeddedAlbumDetailKey != null) {
                    modalState.embeddedAlbumDetailKey = null
                }
                modalState.clearLibrarySelection()
                modalState.isSearchPageOpen = false
                modalState.activeBrowseOverlay = null
                modalState.showStatisticsModal = false
                tabBackStack.pushTransition(fromTab = viewState, toTab = targetView)
                viewState = targetView
            } else {
                modalState.clearLibrarySelection()
                modalState.isSearchPageOpen = false
                when (targetView) {
                    ViewState.STATISTICS -> {
                        modalState.activeBrowseOverlay = null
                        modalState.showStatisticsModal = true
                    }
                    ViewState.ARTISTS -> {
                        modalState.showStatisticsModal = false
                        modalState.activeBrowseOverlay = LibraryBrowseDestination.ArtistsRoot
                    }
                    ViewState.ALBUMS -> {
                        modalState.showStatisticsModal = false
                        modalState.activeBrowseOverlay = LibraryBrowseDestination.AlbumsRoot
                    }
                    ViewState.LIBRARY -> {
                        modalState.showStatisticsModal = false
                        modalState.activeBrowseOverlay = LibraryBrowseDestination.SongsRoot
                    }
                    ViewState.FOLDERS -> {
                        modalState.showStatisticsModal = false
                        modalState.activeBrowseOverlay = LibraryBrowseDestination.FoldersRoot
                    }
                    ViewState.PLAYLIST -> {
                        modalState.showStatisticsModal = false
                        modalState.activeBrowseOverlay = LibraryBrowseDestination.PlaylistsRoot
                    }
                    else -> Unit
                }
            }
        }
    }

    val activity = remember(context) { context.findComponentActivity() }
    val libraryState = rememberLibraryStateHolder(
        context = context,
        sharedPref = sharedPref,
        isStorageGranted = permState.isStorageGranted,
        isAllFilesAccessGranted = permState.isAllFilesAccessGranted,
        onShowFolderPicker = { modalState.showFolderPickerDialog = true }
    )
    LaunchedEffect(Unit) {
        PlaybackActivityRecorder.init(context)
    }
    val statsSnapshot by PlaybackActivityRecorder.snapshotFlow.collectAsState()
    LaunchedEffect(libraryState.scannedLibraryItems) {
        val supported = libraryState.scannedLibraryItems.filter { it.isSupported }
        if (supported.isNotEmpty()) {
            PlaybackActivityRecorder.syncLibraryFirstSeen(
                supported.map { it.filePath to it.dateModified }
            )
        }
    }
    val projectionState = rememberLibraryProjectionState(
        musicRootDirectory = libraryState.musicRootDirectory,
        scannedItems = libraryState.scannedLibraryItems,
        allPlaylists = libraryState.allPlaylists,
        librarySortField = libraryState.librarySortField,
        statsSnapshot = statsSnapshot
    )
    val dacConnection = rememberDacConnectionStateHolder(audioEngine = audioEngine)
    val dacVolume = rememberDacVolumeState(
        audioEngine = audioEngine,
        sharedPref = sharedPref,
        isDacConnected = dacConnection.isDacConnected,
        isPeqEnabled = settingsState.peqConfig.enabled,
        isCompressorEnabled = settingsState.compressorConfig.enabled
    )
    val playbackState = rememberPlaybackStateHolder(
        audioEngine = audioEngine,
        libraryState = libraryState,
        dacVolumeState = dacVolume,
        sharedPref = sharedPref,
        context = context
    )
    BindDacConnectionEffects(
        state = dacConnection,
        context = context,
        audioEngine = audioEngine,
        dacVolume = dacVolume,
        playbackState = playbackState,
        modalState = modalState
    )
    val externalActions = rememberAppExternalActionsController(
        context = context,
        sharedPref = sharedPref,
        audioEngine = audioEngine,
        playbackState = playbackState,
        settingsState = settingsState,
        modalState = modalState,
        isHardwareVolumeEnabled = dacVolume.isHardwareVolumeEnabled
    )
    val welcomeModalCycle = rememberWelcomeModalCycleState(
        sharedPref = sharedPref,
        isStorageGranted = permState.isStorageGranted,
        isMusicDirectoryConfigured = libraryState.isMusicDirectoryConfigured,
        showPermissionDialog = modalState.showPermissionDialog,
        showFolderPickerDialog = modalState.showFolderPickerDialog,
        isPlaying = playbackState.isPlaying,
        currentTrack = playbackState.currentTrack,
        updateCheckState = externalActions.updateCheckStateProvider()
    )
    val (backdropState, effectiveMainCoverBitmap) = rememberAppBackdropState(
        bgMode = settingsState.bgMode,
        currentTrack = playbackState.currentTrack,
        scannedItems = libraryState.scannedLibraryItems,
        settingsState = settingsState,
        lastExpandTimestampMsProvider = { playbackState.lastExpandTimestampMs }
    )
    val usbManager = remember { context.getSystemService(Context.USB_SERVICE) as UsbManager }
    val telemetry = rememberDacTelemetry(
        audioEngine = audioEngine,
        isDacConnected = dacConnection.isDacConnected,
        isDiagnosticsOpen = modalState.showSystemLogs,
        currentTrack = playbackState.currentTrack,
        isPlaying = playbackState.isPlaying,
        isHardwareVolumeEnabled = dacVolume.isHardwareVolumeEnabled,
        isHardwareVolumeActive = dacVolume.isHardwareVolumeActive,
        isPeqEnabled = settingsState.peqConfig.enabled,
        isCompressorEnabled = settingsState.compressorConfig.enabled
    )
    val focusManager = LocalFocusManager.current
    val queueRevealFractionRef = remember { mutableFloatStateOf(0f) }
    var isQueueDragging by remember { mutableStateOf(false) }
    val upcomingTracks = remember(
        modalState.showQueuePanel, isQueueDragging, playbackState.priorityQueue,
        playbackState.currentTrack, playbackState.sequenceAnchorTrackFile, playbackState.isShuffleEnabled,
        playbackState.shuffledList, playbackState.currentShuffleIndex, playbackState.repeatMode,
        playbackState.currentPlaybackSourceStr, playbackState.activePlayingPlaylistId,
        playbackState.playbackLibraryFiles, libraryState.allPlaylists
    ) {
        if (!modalState.showQueuePanel && !isQueueDragging) {
            emptyList()
        } else {
            QueueHelper.calculateUpcomingTracks(
                currentTrack = playbackState.currentTrack,
                activeList = playbackState.getActiveTrackList(playbackState.currentPlaybackSource),
                isShuffleEnabled = playbackState.isShuffleEnabled,
                shuffledList = playbackState.shuffledList,
                currentShuffleIndex = playbackState.currentShuffleIndex,
                repeatMode = playbackState.repeatMode,
                sequenceAnchorFile = playbackState.sequenceAnchorTrackFile
            )
        }
    }
    val triggerDacWarmupConfirm = {
        if (dacConnection.isDacConnected) {
            modalState.showWarmupConfirmModal = true
        } else {
            Toast.makeText(context, "Connect a USB DAC to warm up", Toast.LENGTH_SHORT).show()
        }
    }
    val modalActionHandler = remember(
        context, coroutineScope, sharedPref, playbackState, libraryState, modalState
    ) {
        AppModalActionHandler(
            context = context,
            coroutineScope = coroutineScope,
            sharedPref = sharedPref,
            getPriorityQueue = { playbackState.priorityQueue },
            setPriorityQueue = { playbackState.priorityQueue = it },
            getAllPlaylists = { libraryState.allPlaylists },
            setAllPlaylists = { libraryState.allPlaylists = it },
            getSelectedPlaylistId = { modalState.activeDetailPlaylistId ?: libraryState.selectedPlaylistId ?: "" },
            setSelectedPlaylistId = { libraryState.selectedPlaylistId = it },
            getPlaylistPaths = { libraryState.playlistPaths },
            getCurrentPlaybackSourceStr = { playbackState.currentPlaybackSourceStr },
            getActivePlayingPlaylistId = { playbackState.activePlayingPlaylistId },
            isShuffleEnabled = { playbackState.isShuffleEnabled },
            getShuffledList = { playbackState.shuffledList },
            setShuffledList = { playbackState.shuffledList = it },
            syncPreparedNextTrack = playbackState.syncPreparedNextTrack,
            playTrack = { f, auto, rec, src, pId, tSrc, seek, fromQueue, expand, ctxFiles, shufOverride ->
                playbackState.playTrack(f, auto, rec, src, pId, tSrc, seek, fromQueue, expand, ctxFiles, shufOverride)
            },
            onDismissPermissionDialog = { modalState.showPermissionDialog = false },
            onDismissQueuePanel = { modalState.showQueuePanel = false },
            onDismissTrackOptions = { modalState.trackActionTarget = null },
            onShowSelectPlaylistDialog = { file ->
                modalState.trackToAddForPlaylist = file
                modalState.showSelectPlaylistDialog = true
            }
        )
    }

    if (playbackState.currentTrack == null && modalState.isNowPlayingLyricsVisible) {
        modalState.isNowPlayingLyricsVisible = false
    }

    AppThemeHost(
        context = context,
        activity = activity,
        settingsState = settingsState,
        backdropState = backdropState,
        effectiveMainCoverBitmap = effectiveMainCoverBitmap,
        currentTrack = playbackState.currentTrack,
        isPlaying = playbackState.isPlaying,
        isNowPlayingExpanded = playbackState.isNowPlayingExpanded,
        isNowPlayingVisible = playbackState.isNowPlayingVisible,
        isLyricsVisible = modalState.isNowPlayingLyricsVisible,
        viewState = viewState,
        focusManager = focusManager,
        backgroundLayerContent = {
            val navBarInsetBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
            val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
            val reserveMiniPlayerSpace = playbackState.currentTrack != null && !playbackState.isNowPlayingVisible
            val bottomContentPadding = navBarInsetBottom + if (reserveMiniPlayerSpace) 138.dp else 74.dp
            val floatingHeaderTopPadding = statusBarTop + 68.dp

            AppNavigationHost(
                context = context,
                activity = activity,
                audioEngine = audioEngine,
                viewState = viewState,
                onViewStateChange = { viewState = it },
                tabBackStack = tabBackStack,
                rootExitGuard = rootExitGuard,
                navigateToTab = navigateToTab,
                libraryState = libraryState,
                projectionState = projectionState,
                playbackState = playbackState,
                settingsState = settingsState,
                modalState = modalState,
                permState = permState,
                modalActionHandler = modalActionHandler,
                floatingHeaderTopPadding = floatingHeaderTopPadding,
                bottomContentPadding = bottomContentPadding,
                statsSnapshot = statsSnapshot,
                connectedDacName = dacConnection.connectedDacName,
                isDacConnected = dacConnection.isDacConnected
            )

            val sheetProgressBridge = remember { NowPlayingProgressBridge() }
            val isTopHeaderModalBlocked = modalState.showStatisticsModal ||
                modalState.activeBrowseOverlay != null ||
                modalState.isSearchPageOpen ||
                modalState.showSettingsModal
            val shouldMountTopSearchHeader by remember(isTopHeaderModalBlocked, playbackState) {
                derivedStateOf {
                    !isTopHeaderModalBlocked &&
                        (!playbackState.isNowPlayingVisible || sheetProgressBridge.progressProvider() < 0.25f)
                }
            }
            if (shouldMountTopSearchHeader) {
                TopSelectionHeaderHost(
                    modalState = modalState,
                    viewState = viewState,
                    scannedLibraryItemsProvider = { libraryState.scannedLibraryItems },
                    scannedItemsMapProvider = { libraryState.scannedItemsMap },
                    playlistsProvider = { libraryState.allPlaylists },
                    hasUpdateAvailable = externalActions.updateCheckStateProvider() is UpdateCheckState.UpdateAvailable,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .graphicsLayer {
                            val p = if (playbackState.currentTrack != null) {
                                sheetProgressBridge.progressProvider().coerceIn(0f, 1f)
                            } else {
                                0f
                            }
                            val t = OtoSheetChoreography.remapClamped(p, 0f, 0.18f, 0f, 1f)
                            alpha = 1f - t
                            translationY = -12.dp.toPx() * t
                        }
                )
            }

            AppFullScreenOverlays(
                modalState = modalState,
                playbackState = playbackState,
                libraryState = libraryState,
                settingsState = settingsState,
                permState = permState,
                welcomeModalCycle = welcomeModalCycle,
                updateCheckState = externalActions.updateCheckStateProvider(),
                catalogProjection = projectionState.catalogProjection,
                statsSnapshot = statsSnapshot,
                connectedDacName = dacConnection.connectedDacName,
                isDacConnected = dacConnection.isDacConnected,
                onNavigateToPlaylist = { playlistId ->
                    libraryState.selectedPlaylistId = playlistId
                    modalState.pendingOpenPlaylistId = playlistId
                    navigateToTab(ViewState.PLAYLIST)
                }
            )

            NowPlayingSheetHost(
                playbackState = playbackState,
                dacVolume = dacVolume,
                telemetry = telemetry,
                peqConfig = settingsState.peqConfig,
                compressorConfig = settingsState.compressorConfig,
                isDacConnected = dacConnection.isDacConnected,
                connectedDacName = dacConnection.connectedDacName,
                showQueuePanel = modalState.showQueuePanel,
                upcomingTracks = upcomingTracks,
                modalActionHandler = modalActionHandler,
                scannedItemsMap = libraryState.scannedItemsMap,
                activeTab = viewState,
                activeNavTabs = settingsState.navBarTabs,
                hideBottomNav = modalState.isSearchPageOpen ||
                    modalState.showSettingsModal ||
                    modalState.activeBrowseOverlay != null ||
                    modalState.showStatisticsModal,
                hideMiniPlayer = modalState.isSearchPageOpen || modalState.showSettingsModal,
                fallbackBackdropBitmap = effectiveMainCoverBitmap,
                showLyrics = modalState.isNowPlayingLyricsVisible,
                onShowLyricsChange = { modalState.isNowPlayingLyricsVisible = it },
                progressBridge = sheetProgressBridge,
                onQueueDragFractionChanged = { frac ->
                    queueRevealFractionRef.floatValue = frac
                    if (frac > 0.005f) {
                        if (!isQueueDragging) isQueueDragging = true
                    } else if (!isQueueDragging) {
                        queueRevealFractionRef.floatValue = 0f
                    }
                },
                onQueueDragEnd = { frac, _, shouldOpen ->
                    queueRevealFractionRef.floatValue = frac
                    if (shouldOpen) {
                        modalState.showQueuePanel = true
                    }
                    isQueueDragging = false
                },
                onNavClick = navigateToTab,
                onStopAndDismiss = {
                    PlaybackActivityRecorder.onPlaybackStopped(completed = false)
                    audioEngine.pauseAudio()
                    playbackState.isPlaying = false
                    AudioPlayerManager.isPlaying = false
                    playbackState.currentTrack = null
                    AudioPlayerManager.currentTrack = null
                    playbackState.stopEngineAsync()
                },
                onSeekTo = { targetSec ->
                    audioEngine.seekTo(targetSec)
                    playbackState.playbackPositionHolder.forceSet(targetSec)
                },
                onOpenSignalPath = { modalState.showSignalPathModal = true },
                onLongPressDacWarmup = triggerDacWarmupConfirm,
                onOpenVolumeModal = { modalState.showVolumeModal = true },
                onOpenPeq = { modalState.showPeqModal = true },
                onOpenTrackDetails = { targetFile -> modalState.trackDetailsTarget = targetFile },
                onOpenTrackOptions = { targetFile ->
                    modalState.trackOptionsOpenedFromNowPlaying = true
                    modalState.trackActionTarget = targetFile
                },
                onOpenQueue = { modalState.showQueuePanel = true }
            )
        },
        overlayLayerContent = {
            OtoNavigationDrawer(
                visible = modalState.showDrawer && !playbackState.isNowPlayingVisible,
                onDismiss = { modalState.showDrawer = false },
                currentTrack = playbackState.currentTrack,
                isDacConnected = dacConnection.isDacConnected,
                isBitPerfectDirectPass = telemetry.isBitPerfectDirectPass,
                isPeqActive = settingsState.peqConfig.enabled,
                isCompressorActive = settingsState.compressorConfig.enabled,
                currentVolume = dacVolume.currentVolume,
                musicFolderName = libraryState.musicRootDirectory.name.ifBlank { "Storage" },
                hasUpdateAvailable = externalActions.updateCheckStateProvider() is UpdateCheckState.UpdateAvailable,
                onOpenSignalPath = { modalState.showSignalPathModal = true },
                onTriggerDacWarmup = triggerDacWarmupConfirm,
                onOpenPeq = { modalState.showPeqModal = true },
                onOpenVolume = { modalState.showVolumeModal = true },
                onOpenSystemLogs = { modalState.showSystemLogs = true },
                onOpenFolderPicker = { modalState.showFolderPickerDialog = true },
                onRefreshLibrary = libraryState.refreshLibrary,
                onOpenSettings = {
                    modalState.clearLibrarySelection()
                    modalState.showStatisticsModal = false
                    modalState.settingsInitialSubPage = SettingsSubPage.ROOT
                    modalState.showSettingsModal = true
                },
                onOpenUpdates = {
                    welcomeModalCycle.showUpdatePanel = true
                    if (externalActions.updateCheckStateProvider() is UpdateCheckState.Idle) {
                        externalActions.triggerCheckUpdate()
                    }
                },
                onOpenPermissions = { modalState.showPermissionDialog = true },
                onOpenAbout = {
                    modalState.showStatisticsModal = false
                    modalState.settingsInitialSubPage = SettingsSubPage.ABOUT
                    modalState.showSettingsModal = true
                },
                artistCount = projectionState.catalogProjection.artists.size,
                albumCount = projectionState.catalogProjection.albums.size,
                songCount = projectionState.homeBentoState.totalSongs,
                folderCount = projectionState.homeBentoState.folderCount,
                playlistCount = projectionState.homeBentoState.playlistCount,
                onOpenSongs = { navigateToTab(ViewState.LIBRARY) },
                onOpenFolders = { navigateToTab(ViewState.FOLDERS) },
                onOpenPlaylists = { navigateToTab(ViewState.PLAYLIST) },
                onOpenArtists = { navigateToTab(ViewState.ARTISTS) },
                onOpenAlbums = { navigateToTab(ViewState.ALBUMS) },
                onOpenStatistics = { navigateToTab(ViewState.STATISTICS) }
            )

            val sheetBundles = buildAppSheetBundles(
                audioEngine = audioEngine,
                usbManager = usbManager,
                viewState = viewState,
                navigateToTab = navigateToTab,
                libraryState = libraryState,
                playbackState = playbackState,
                dacConnection = dacConnection,
                dacVolume = dacVolume,
                telemetry = telemetry,
                settingsState = settingsState,
                modalState = modalState,
                welcomeModalCycle = welcomeModalCycle,
                permState = permState,
                modalActionHandler = modalActionHandler,
                externalActions = externalActions,
                upcomingTracks = upcomingTracks,
                queueRevealFractionProvider = { queueRevealFractionRef.floatValue },
                isQueueDragging = isQueueDragging,
                triggerDacWarmupConfirm = triggerDacWarmupConfirm
            )

            FolderAndHardwareDialogsHost(
                context = context,
                sharedPref = sharedPref,
                libraryState = libraryState,
                diagnostics = sheetBundles.diagnostics,
                onboarding = sheetBundles.onboarding,
                trackAndQueue = sheetBundles.trackAndQueue,
                showWarmupConfirmModal = modalState.showWarmupConfirmModal,
                onDismissWarmupConfirm = { modalState.showWarmupConfirmModal = false },
                onConfirmWarmup = { name -> triggerDacWarmupProcess(context, audioEngine, modalState, name) },
                showWarmupHud = modalState.showWarmupHud,
                warmupDacName = modalState.warmupDacName,
                onWarmupFinished = {
                    modalState.showWarmupHud = false
                    modalState.isWarmingUpState = false
                },
                showFolderPickerDialog = modalState.showFolderPickerDialog,
                onDismissFolderPickerDialog = { modalState.showFolderPickerDialog = false }
            )

            PlaylistDialogsHost(
                context = context,
                libraryState = libraryState,
                modalActionHandler = modalActionHandler,
                showCreatePlaylistDialog = modalState.showCreatePlaylistDialog,
                onDismissCreatePlaylistDialog = { modalState.showCreatePlaylistDialog = false },
                onOpenCreatePlaylistDialog = { modalState.showCreatePlaylistDialog = true },
                playlistToRename = modalState.playlistToRename,
                onDismissRenamePlaylist = { modalState.playlistToRename = null },
                playlistToClear = modalState.playlistToClear,
                onDismissClearPlaylist = { modalState.playlistToClear = null },
                onConfirmClearPlaylist = { playlistId ->
                    coroutineScope.launch(kotlinx.coroutines.Dispatchers.IO) {
                        val updated = com.yuka.musicplayer.data.library.PlaylistRepository.clearTracks(context, playlistId)
                        if (updated != null) {
                            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                                libraryState.allPlaylists = updated
                                if (playbackState.currentPlaybackSourceStr == com.yuka.musicplayer.model.PlaybackSource.PLAYLIST.name &&
                                    playbackState.activePlayingPlaylistId == playlistId
                                ) {
                                    playbackState.shuffledList = emptyList()
                                    playbackState.currentShuffleIndex = -1
                                    audioEngine.pauseAudio()
                                    playbackState.isPlaying = false
                                    playbackState.stopEngineAsync()
                                }
                                Toast.makeText(context, "Playlist cleared", Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                },
                pendingPlaylistTrackRemoval = modalState.pendingPlaylistTrackRemoval,
                onDismissRemovePlaylistTracks = { modalState.pendingPlaylistTrackRemoval = null },
                onConfirmRemovePlaylistTracks = { pending ->
                    modalActionHandler.onRemoveTracksFromPlaylist(
                        playlistId = pending.playlistId,
                        pathsToRemove = pending.trackPaths.toSet(),
                        onComplete = { modalState.clearLibrarySelection() }
                    )
                },
                playlistToDeleteConfirm = modalState.playlistToDeleteConfirm,
                onDismissDeletePlaylistConfirm = { modalState.playlistToDeleteConfirm = null },
                onConfirmDeletePlaylist = { playlist ->
                    coroutineScope.launch(kotlinx.coroutines.Dispatchers.IO) {
                        val updated = com.yuka.musicplayer.data.library.PlaylistRepository.delete(context, playlist.id)
                        if (updated != null) {
                            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                                libraryState.allPlaylists = updated
                                if (libraryState.selectedPlaylistId == playlist.id) {
                                    libraryState.selectedPlaylistId = updated.firstOrNull()?.id
                                }
                                Toast.makeText(context, "Playlist deleted", Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                },
                onClearMultiSelection = { modalState.clearLibrarySelection() },
                showSelectPlaylistDialog = modalState.showSelectPlaylistDialog,
                onDismissSelectPlaylistDialog = { modalState.showSelectPlaylistDialog = false },
                trackToAddForPlaylist = modalState.trackToAddForPlaylist,
                onTrackToAddForPlaylistChange = { modalState.trackToAddForPlaylist = it },
                selectedTracksForPlaylist = modalState.selectedTracksForPlaylist,
                onSelectedTracksForPlaylistChange = { modalState.selectedTracksForPlaylist = it }
            )

            DspDialogsHost(
                context = context,
                audioEngine = audioEngine,
                sharedPref = sharedPref,
                playbackState = playbackState,
                dacVolumeState = dacVolume,
                isDacConnected = dacConnection.isDacConnected,
                showPeqModal = modalState.showPeqModal,
                onDismissPeqModal = { modalState.showPeqModal = false },
                pendingPeqEnableConfig = modalState.pendingImportPeqEnableConfig,
                onPendingPeqEnableConfigChange = { modalState.pendingImportPeqEnableConfig = it },
                peqConfig = settingsState.peqConfig,
                onPeqConfigChange = { settingsState.peqConfig = it },
                userPeqPresets = settingsState.userPeqPresets,
                onUserPeqPresetsChange = { settingsState.userPeqPresets = it },
                compressorConfig = settingsState.compressorConfig,
                onCompressorConfigChange = { settingsState.compressorConfig = it },
                savedCustomCompressorProfile = settingsState.savedCustomCompressorProfile,
                onSavedCustomCompressorProfileChange = { settingsState.savedCustomCompressorProfile = it },
                onExportJsonFileRequest = externalActions.requestExportPeqJson,
                onImportJsonFileRequest = externalActions.requestImportPeqJson
            )

            QuickMixSheet(
                visible = modalState.showQuickMixSheet,
                mix = modalState.activeQuickMix,
                playlists = libraryState.allPlaylists,
                onDismiss = { modalState.showQuickMixSheet = false },
                onPlayMix = { mixTracks ->
                    val playableFiles = mixTracks.filter { it.isSupported }.map { it.file }
                    if (playableFiles.isNotEmpty()) {
                        playbackState.isShuffleEnabled = false
                        playbackState.playTrack(
                            file = playableFiles.first(),
                            isAutoAdvance = false,
                            recordHistory = true,
                            source = PlaybackSource.LIBRARY,
                            playlistId = null,
                            targetSource = PlaybackSource.LIBRARY,
                            initialSeekSeconds = -1.0,
                            fromPriorityQueue = false,
                            expandNowPlaying = true,
                            queueContextFiles = playableFiles,
                            shuffleOverride = false
                        )
                    }
                },
                onRegenerate = { genreOverride ->
                    modalState.quickMixSeedCounter += 1
                    modalState.activeQuickMix = QuickMixGenerator.buildQuickMix(
                        scannedItems = libraryState.scannedLibraryItems,
                        favoritePaths = libraryState.playlistSet,
                        seed = modalState.quickMixSeedCounter,
                        preferredGenreFamily = genreOverride
                    )
                },
                onSaveAsNewPlaylist = { name, mixTracks ->
                    val paths = mixTracks.filter { it.isSupported }.map { it.filePath }
                    if (paths.isNotEmpty()) {
                        coroutineScope.launch(kotlinx.coroutines.Dispatchers.IO) {
                            val (created, _) = PlaylistStorageHelper.createPlaylist(context, name)
                            val added = PlaylistStorageHelper.addTracksToPlaylist(context, created.id, paths)
                            val finalList = added?.second ?: PlaylistStorageHelper.loadAllPlaylists(context)
                            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                                libraryState.allPlaylists = finalList
                                Toast.makeText(context, "Saved '${created.name}' (${paths.size} tracks)", Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                },
                onAddToExistingPlaylist = { playlist, mixTracks ->
                    val paths = mixTracks.filter { it.isSupported }.map { it.filePath }
                    if (paths.isNotEmpty()) {
                        coroutineScope.launch(kotlinx.coroutines.Dispatchers.IO) {
                            val result = PlaylistStorageHelper.addTracksToPlaylist(context, playlist.id, paths)
                            if (result != null) {
                                val (addedCount, updatedList) = result
                                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                                    libraryState.allPlaylists = updatedList
                                    val msg = if (addedCount > 0) "Added $addedCount tracks to '${playlist.name}'" else "Tracks already in '${playlist.name}'"
                                    Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                }
                            }
                        }
                    }
                }
            )
        }
    )
}
