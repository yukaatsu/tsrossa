package com.yuka.musicplayer.ui.app

import android.content.Context
import android.graphics.Color as AndroidColor
import android.os.Build
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.yuka.musicplayer.audio.AudioEngine
import com.yuka.musicplayer.audio.rememberDacVolumeState
import com.yuka.musicplayer.core.prefs.AppPreferences
import com.yuka.musicplayer.model.PlaybackSource
import com.yuka.musicplayer.model.ViewState
import com.yuka.musicplayer.player.queue.QueueHelper
import com.yuka.musicplayer.player.rememberLibraryStateHolder
import com.yuka.musicplayer.player.rememberPlaybackStateHolder
import com.yuka.musicplayer.ui.components.ClearFocusWhenImeClosesEffect
import com.yuka.musicplayer.ui.components.LocalModalOverlayHost
import com.yuka.musicplayer.ui.components.ModalOverlayHostContainer
import com.yuka.musicplayer.ui.components.ModalOverlayHostState
import com.yuka.musicplayer.ui.components.OtoNavigationDrawer
import com.yuka.musicplayer.ui.components.OtoTopSearchHeader
import com.yuka.musicplayer.ui.views.search.GlobalSearchScreen
import com.yuka.musicplayer.ui.dialogs.AppModalActionHandler
import com.yuka.musicplayer.ui.diagnostics.rememberDacTelemetry
import com.yuka.musicplayer.ui.theme.KewMobileTheme
import com.yuka.musicplayer.ui.theme.LocalAccentColor
import com.yuka.musicplayer.ui.theme.LocalBgMode
import com.yuka.musicplayer.ui.theme.LocalIsDarkTheme
import com.yuka.musicplayer.ui.theme.LocalModalBlurCount
import com.yuka.musicplayer.ui.theme.LocalModalBlurEnabled
import com.yuka.musicplayer.ui.theme.LocalNowPlayingStyle
import com.yuka.musicplayer.ui.theme.ModalBlurContainer
import com.yuka.musicplayer.ui.theme.NowPlayingStyle
import com.yuka.musicplayer.ui.theme.OtoMotion
import com.yuka.musicplayer.ui.views.AppBackgroundContainer
import com.yuka.musicplayer.ui.views.AppScreenContent
import com.yuka.musicplayer.ui.views.AppTabActions
import com.yuka.musicplayer.ui.views.SettingsView
import com.yuka.musicplayer.ui.views.StableList
import com.yuka.musicplayer.ui.views.StableMap
import com.yuka.musicplayer.ui.views.StableRef
import com.yuka.musicplayer.ui.views.StableSet
import com.yuka.musicplayer.ui.views.settings.SettingsSubPage
import com.yuka.musicplayer.update.UpdateCheckState
import com.yuka.musicplayer.util.ColorContrastHelper
import com.yuka.musicplayer.util.MusicScannerHelper
import com.yuka.musicplayer.util.PlaylistStorageHelper
import com.yuka.musicplayer.util.findComponentActivity
import com.yuka.musicplayer.util.rememberAppPermissionState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun KewApp(audioEngine: AudioEngine) {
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
        when (runCatching { ViewState.valueOf(settingsState.defaultScreenStr) }.getOrDefault(ViewState.HOME)) {
            ViewState.HOME -> ViewState.HOME
            ViewState.LIBRARY -> ViewState.LIBRARY
            ViewState.FOLDERS -> ViewState.FOLDERS
            ViewState.PLAYLIST -> ViewState.PLAYLIST
            else -> ViewState.HOME
        }
    }
    var viewState by remember { mutableStateOf(initialViewState) }
    val tabBackStack = remember(initialViewState) { TabBackStack(rootTab = initialViewState) }
    val rootExitGuard = remember { RootBackExitGuard(windowMs = 2000L) }
    val navigateToTab: (ViewState) -> Unit = remember {
        { targetView ->
            if (targetView == ViewState.HOME ||
                targetView == ViewState.LIBRARY ||
                targetView == ViewState.FOLDERS ||
                targetView == ViewState.PLAYLIST
            ) {
                modalState.clearLibrarySelection()
                modalState.isSearchPageOpen = false
                tabBackStack.pushTransition(fromTab = viewState, toTab = targetView)
                viewState = targetView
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
        settingsState = settingsState
    )

    val accentFixedColor = remember(settingsState.accentFixedColorStr) {
        try { Color(AndroidColor.parseColor(settingsState.accentFixedColorStr)) } catch (_: Exception) { Color(0xFF00FF00) }
    }
    val wallpaperAccent = remember(context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            try { dynamicDarkColorScheme(context).primary } catch (_: Exception) { null }
        } else {
            null
        }
    }
    val isDarkThemeActive = settingsState.isDarkThemeActive
    val effectiveTrackDominantColor = resolveColdStartDominantColor(
        trackDominantColor = playbackState.currentTrack?.dominantColor,
        previewDominantColor = backdropState.previewBackdrop?.dominantColor,
        persistedDynamicAccent = settingsState.lastDynamicAccentColor
    )

    val targetAccentColor = remember(
        settingsState.accentMode,
        accentFixedColor,
        effectiveTrackDominantColor,
        wallpaperAccent,
        isDarkThemeActive
    ) {
        val rawAccent = ColorContrastHelper.resolveAccent(
            accentMode = settingsState.accentMode,
            trackDominantColor = effectiveTrackDominantColor,
            userFixedColor = accentFixedColor,
            wallpaperColor = wallpaperAccent
        )
        ColorContrastHelper.ensureThemeContrast(rawAccent, isDarkTheme = isDarkThemeActive)
    }

    LaunchedEffect(viewState, playbackState.isNowPlayingExpanded, playbackState.isPlaying, settingsState.keepAwake) {
        if (settingsState.keepAwake && (playbackState.isNowPlayingExpanded || viewState == ViewState.TRACK) && playbackState.isPlaying) {
            activity?.window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    val usbManager = remember { context.getSystemService(Context.USB_SERVICE) as android.hardware.usb.UsbManager }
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

    val currentDensity = LocalDensity.current
    val modalBlurCount = remember { mutableIntStateOf(0) }
    val modalOverlayHostState = remember { ModalOverlayHostState() }

    CompositionLocalProvider(
        LocalDensity provides Density(
            density = currentDensity.density,
            fontScale = currentDensity.fontScale * settingsState.fontScale
        ),
        LocalAccentColor provides targetAccentColor,
        LocalBgMode provides settingsState.bgMode,
        LocalIsDarkTheme provides isDarkThemeActive,
        LocalModalBlurEnabled provides settingsState.modalBlurEnabled,
        LocalModalBlurCount provides modalBlurCount,
        LocalModalOverlayHost provides modalOverlayHostState,
        LocalNowPlayingStyle provides NowPlayingStyle.fromKey(settingsState.nowPlayingStyleStr)
    ) {
        KewMobileTheme(isDarkTheme = isDarkThemeActive) {
            Box(modifier = Modifier.fillMaxSize()) {
            AppBackgroundContainer(
                bgMode = settingsState.bgMode,
                coverArtBitmap = effectiveMainCoverBitmap
            ) {
                val upcomingTracks = remember(
                    modalState.showQueuePanel,
                    playbackState.priorityQueue,
                    playbackState.currentTrack,
                    playbackState.sequenceAnchorTrackFile,
                    playbackState.isShuffleEnabled,
                    playbackState.shuffledList,
                    playbackState.currentShuffleIndex,
                    playbackState.repeatMode
                ) {
                    if (!modalState.showQueuePanel) {
                        emptyList()
                    } else {
                        val activeList = playbackState.getActiveTrackList(playbackState.currentPlaybackSource)
                        QueueHelper.calculateUpcomingTracks(
                            currentTrack = playbackState.currentTrack,
                            activeList = activeList,
                            isShuffleEnabled = playbackState.isShuffleEnabled,
                            shuffledList = playbackState.shuffledList,
                            currentShuffleIndex = playbackState.currentShuffleIndex,
                            repeatMode = playbackState.repeatMode,
                            sequenceAnchorFile = playbackState.sequenceAnchorTrackFile
                        )
                    }
                }

                val modalActionHandler = remember(
                    context, coroutineScope, sharedPref, playbackState.priorityQueue,
                    libraryState.allPlaylists, libraryState.selectedPlaylistId,
                    playbackState.currentPlaybackSourceStr, playbackState.isShuffleEnabled,
                    playbackState.shuffledList
                ) {
                    AppModalActionHandler(
                        context = context,
                        coroutineScope = coroutineScope,
                        sharedPref = sharedPref,
                        getPriorityQueue = { playbackState.priorityQueue },
                        setPriorityQueue = { playbackState.priorityQueue = it },
                        getAllPlaylists = { libraryState.allPlaylists },
                        setAllPlaylists = { libraryState.allPlaylists = it },
                        getSelectedPlaylistId = { libraryState.selectedPlaylistId ?: "" },
                        setSelectedPlaylistId = { libraryState.selectedPlaylistId = it },
                        getPlaylistPaths = { libraryState.playlistPaths },
                        getCurrentPlaybackSourceStr = { playbackState.currentPlaybackSourceStr },
                        isShuffleEnabled = { playbackState.isShuffleEnabled },
                        getShuffledList = { playbackState.shuffledList },
                        setShuffledList = { playbackState.shuffledList = it },
                        syncPreparedNextTrack = playbackState.syncPreparedNextTrack,
                        playTrack = { f, auto, rec, src, pId, tSrc, seek, fromQueue, expand ->
                            playbackState.playTrack(f, auto, rec, src, pId, tSrc, seek, fromQueue, expand)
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

                val focusManager = LocalFocusManager.current
                val triggerDacWarmupConfirm = {
                    if (dacConnection.isDacConnected) {
                        modalState.showWarmupConfirmModal = true
                    } else {
                        Toast.makeText(context, "Connect a USB DAC to warm up", Toast.LENGTH_SHORT).show()
                    }
                }

                ModalBlurContainer(
                    modifier = Modifier.fillMaxSize(),
                    suppressBlur = playbackState.isNowPlayingVisible,
                    maxBlurRadius = 3.dp
                ) {
                    ImeFocusDismissObserver(focusManager = focusManager)
                    val navBarInsetBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
                    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
                    val bottomContentPadding = navBarInsetBottom + if (playbackState.currentTrack != null) 138.dp else 74.dp
                    val floatingHeaderTopPadding = statusBarTop + 68.dp

                    Box(modifier = Modifier.fillMaxSize()) {
                        // Priority 1 (Lowest LIFO): Double-back guard prevents accidental left/right edge swipe exit
                        BackHandler(enabled = true) {
                            val isAudioActive = playbackState.isPlaying || playbackState.currentTrack != null
                            when (rootExitGuard.onRootBackPressed(android.os.SystemClock.uptimeMillis(), isAudioActive)) {
                                RootBackDecision.SHOW_EXIT_PROMPT -> {
                                    Toast.makeText(context, "Press back again to exit", Toast.LENGTH_SHORT).show()
                                }
                                RootBackDecision.EXIT_TO_BACKGROUND -> {
                                    activity?.moveTaskToBack(true)
                                }
                                RootBackDecision.FINISH_ACTIVITY -> {
                                    activity?.finish()
                                }
                            }
                        }

                        // Priority 2: Pop top-level tab history (Songs / Folders / Playlists -> previous -> Home)
                        BackHandler(enabled = tabBackStack.canPop(viewState)) {
                            modalState.clearLibrarySelection()
                            val previousTab = tabBackStack.pop(viewState)
                            if (previousTab != null) {
                                viewState = previousTab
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
                                    playbackState.isShuffleEnabled = true
                                    val randomTrack = playable.random()
                                    playbackState.currentPlaybackSourceStr = PlaybackSource.LIBRARY.name
                                    playbackState.playbackLibraryFiles = playable
                                    playbackState.playTrack(randomTrack, false, true, PlaybackSource.LIBRARY, null, null, -1.0, false, true)
                                }
                            }
                        }
                        val tabActions = remember(
                            libraryState,
                            playbackState,
                            modalState,
                            permState,
                            audioEngine,
                            modalActionHandler,
                            navigateToTab,
                            coroutineScope,
                            context
                        ) {
                            AppTabActions(
                                onOpenPeq = { modalState.showPeqModal = true },
                                onNavigateToTab = navigateToTab,
                                onOpenPlaylistDetail = { playlistId ->
                                    libraryState.selectedPlaylistId = playlistId
                                    modalState.pendingOpenPlaylistId = playlistId
                                    navigateToTab(ViewState.PLAYLIST)
                                },
                                onRequestAllFilesAccess = permState.requestAllFilesAccessPermission,
                                onChangeDirectory = { modalState.showFolderPickerDialog = true },
                                onSelectSortField = { field, order ->
                                    libraryState.librarySortField = field
                                    libraryState.librarySortOrder = order
                                },
                                onShuffleLibrary = triggerShuffleLibrary,
                                onRefreshLibrary = libraryState.refreshLibrary,
                                onTrackActionTarget = { file ->
                                    modalState.trackOptionsOpenedFromNowPlaying = false
                                    modalState.trackActionTarget = file
                                },
                                onSelectLibraryItem = { scannedItem ->
                                    playbackState.playTrack(scannedItem.file, false, true, PlaybackSource.LIBRARY, null, null, -1.0, false, true)
                                },
                                onPlayFolderTracks = { files, shuffle ->
                                    val playable = files.filter { MusicScannerHelper.isSupportedAudioFile(it) }
                                    if (playable.isNotEmpty()) {
                                        playbackState.playbackLibraryFiles = playable
                                        playbackState.currentPlaybackSourceStr = PlaybackSource.LIBRARY.name
                                        if (shuffle) {
                                            playbackState.isShuffleEnabled = true
                                            playbackState.playTrack(playable.random(), false, true, PlaybackSource.LIBRARY, null, null, -1.0, false, true)
                                        } else {
                                            playbackState.playTrack(playable.first(), false, true, PlaybackSource.LIBRARY, null, null, -1.0, false, true)
                                        }
                                    }
                                },
                                onSelectionModeChange = { modalState.isLibrarySelectionMode = it },
                                onSelectedFilePathsChange = { modalState.selectedLibraryFilePaths = it },
                                onVisibleSelectablePathsChanged = { modalState.visibleSelectablePaths = it },
                                onConsumedInitialSelectedFile = { modalState.initialMultiSelectFile = null },
                                onSelectPlaylistTab = { id -> libraryState.selectedPlaylistId = id },
                                onCreatePlaylistClick = { modalState.showCreatePlaylistDialog = true },
                                onRenamePlaylistClick = { playlist -> modalState.playlistToRename = playlist },
                                onDeletePlaylistClick = { playlist ->
                                    coroutineScope.launch(Dispatchers.IO) {
                                        val updated = PlaylistStorageHelper.deletePlaylist(context, playlist.id)
                                        if (updated != null) {
                                            withContext(Dispatchers.Main) {
                                                libraryState.allPlaylists = updated
                                                if (libraryState.selectedPlaylistId == playlist.id) {
                                                    libraryState.selectedPlaylistId = updated.firstOrNull()?.id
                                                }
                                                Toast.makeText(context, "Playlist deleted", Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                    }
                                },
                                onCycleRepeat = playbackState.cycleRepeat,
                                onOpenQueue = { modalState.showQueuePanel = true },
                                onPlayPlaylistFile = { file, playlistId ->
                                    playbackState.playTrack(file, false, true, PlaybackSource.PLAYLIST, playlistId, PlaybackSource.PLAYLIST, -1.0, false, true)
                                },
                                onPlaylistFileRemoved = modalActionHandler::onRemoveFromPlaylist,
                                onClearPlaylistAction = { playlistId ->
                                    coroutineScope.launch(Dispatchers.IO) {
                                        val updated = PlaylistStorageHelper.clearPlaylistTracks(context, playlistId)
                                        if (updated != null) {
                                            withContext(Dispatchers.Main) {
                                                libraryState.allPlaylists = updated
                                                if (playbackState.currentPlaybackSourceStr == PlaybackSource.PLAYLIST.name && playbackState.activePlayingPlaylistId == playlistId) {
                                                    playbackState.shuffledList = emptyList()
                                                    playbackState.currentShuffleIndex = -1
                                                    audioEngine.clearNextTrack()
                                                    audioEngine.stopAudio()
                                                    playbackState.isPlaying = false
                                                }
                                                Toast.makeText(context, "Playlist cleared", Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                    }
                                },
                                onPlayPlaylistSequential = { playlist ->
                                    val tracks = QueueHelper.resolvePlaylistTracks(
                                        playlistTrackPaths = playlist.trackPaths,
                                        fallbackTrackPaths = emptyList(),
                                        supportedFileMap = libraryState.supportedFileMap
                                    )
                                    if (tracks.isNotEmpty()) {
                                        playbackState.isShuffleEnabled = false
                                        playbackState.playTrack(tracks.first(), false, true, PlaybackSource.PLAYLIST, playlist.id, PlaybackSource.PLAYLIST, -1.0, false, true)
                                    } else {
                                        Toast.makeText(context, "No playable tracks in this playlist", Toast.LENGTH_SHORT).show()
                                    }
                                },
                                onPlayPlaylistShuffled = { playlist ->
                                    val tracks = QueueHelper.resolvePlaylistTracks(
                                        playlistTrackPaths = playlist.trackPaths,
                                        fallbackTrackPaths = emptyList(),
                                        supportedFileMap = libraryState.supportedFileMap
                                    )
                                    if (tracks.isNotEmpty()) {
                                        playbackState.isShuffleEnabled = true
                                        playbackState.playTrack(tracks.random(), false, true, PlaybackSource.PLAYLIST, playlist.id, PlaybackSource.PLAYLIST, -1.0, false, true)
                                    } else {
                                        Toast.makeText(context, "No playable tracks in this playlist", Toast.LENGTH_SHORT).show()
                                    }
                                },
                                onTogglePinPlaylist = { playlist ->
                                    coroutineScope.launch(Dispatchers.IO) {
                                        val updated = PlaylistStorageHelper.togglePinPlaylist(context, playlist.id)
                                        if (updated != null) {
                                            withContext(Dispatchers.Main) {
                                                libraryState.allPlaylists = updated
                                                val msg = if (!playlist.isPinned) "Pinned '${playlist.name}'" else "Unpinned '${playlist.name}'"
                                                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                    }
                                },
                                onConsumedPendingOpenPlaylistId = { modalState.pendingOpenPlaylistId = null },
                                onActiveDetailPlaylistChanged = { modalState.activeDetailPlaylistId = it }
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
                        val stableRootFolderSlice = remember(libraryState.rootFolderSlice) { StableRef(libraryState.rootFolderSlice) }

                        AppScreenContent(
                            activeTab = viewState,
                            actions = tabActions,
                            homeBentoState = libraryState.homeBentoState,
                            isPeqActive = settingsState.peqConfig.enabled,
                            isCompressorActive = settingsState.compressorConfig.enabled,
                            musicRootDirectory = stableMusicRootDir,
                            scannedItems = stableScannedItems,
                            isScanningLibrary = libraryState.isScanningLibrary,
                            isMusicDirectoryConfigured = libraryState.isMusicDirectoryConfigured,
                            isAllFilesAccessGranted = permState.isAllFilesAccessGranted,
                            currentTrack = stableCurrentTrack,
                            playlistSet = stablePlaylistSet,
                            searchQuery = "",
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
                            precomputedFlatLibrary = libraryState.precomputedFlatLibrary,
                            isNowPlayingVisible = playbackState.isNowPlayingVisible,
                            pendingOpenPlaylistId = modalState.pendingOpenPlaylistId,
                            topContentPadding = floatingHeaderTopPadding,
                            bottomContentPadding = bottomContentPadding,
                            modifier = Modifier.fillMaxSize()
                        )

                        TopSelectionHeaderHost(
                            modalState = modalState,
                            scannedLibraryItemsProvider = { libraryState.scannedLibraryItems },
                            hasUpdateAvailable = externalActions.updateCheckStateProvider() is UpdateCheckState.UpdateAvailable,
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .fillMaxWidth()
                        )

                        AnimatedVisibility(
                            visible = modalState.isSearchPageOpen && !playbackState.isNowPlayingVisible && !modalState.showSettingsModal,
                            enter = OtoMotion.overlayFadeScaleEnter(),
                            exit = OtoMotion.overlayFadeScaleExit(),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            GlobalSearchScreen(
                                scannedItems = libraryState.scannedLibraryItems,
                                playlists = libraryState.allPlaylists,
                                rootDirectoryPath = libraryState.musicRootDirectory.absolutePath,
                                currentPlayingPath = playbackState.currentTrack?.file?.absolutePath,
                                playlistSet = libraryState.playlistSet,
                                onSelectTrack = { scannedItem ->
                                    playbackState.playTrack(scannedItem.file, false, true, PlaybackSource.LIBRARY, null, null, -1.0, false, true)
                                },
                                onPlayTracks = { items, shuffle ->
                                    val files = items.filter { it.isSupported }.map { it.file }
                                    if (files.isNotEmpty()) {
                                        playbackState.playbackLibraryFiles = files
                                        playbackState.currentPlaybackSourceStr = PlaybackSource.LIBRARY.name
                                        if (shuffle) {
                                            playbackState.isShuffleEnabled = true
                                            playbackState.playTrack(files.random(), false, true, PlaybackSource.LIBRARY, null, null, -1.0, false, true)
                                        } else {
                                            playbackState.playTrack(files.first(), false, true, PlaybackSource.LIBRARY, null, null, -1.0, false, true)
                                        }
                                    }
                                },
                                onOpenPlaylist = { playlist ->
                                    modalState.isSearchPageOpen = false
                                    libraryState.selectedPlaylistId = playlist.id
                                    modalState.pendingOpenPlaylistId = playlist.id
                                    navigateToTab(ViewState.PLAYLIST)
                                },
                                onTrackLongPressed = { file ->
                                    modalState.trackOptionsOpenedFromNowPlaying = false
                                    modalState.trackActionTarget = file
                                },
                                onClose = { modalState.isSearchPageOpen = false },
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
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
                        updateCheckState = externalActions.updateCheckStateProvider(),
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

                NowPlayingSheetHost(
                    audioEngine = audioEngine,
                    playbackState = playbackState,
                    dacVolume = dacVolume,
                    telemetry = telemetry,
                    peqConfig = settingsState.peqConfig,
                    compressorConfig = settingsState.compressorConfig,
                    isDacConnected = dacConnection.isDacConnected,
                    connectedDacName = dacConnection.connectedDacName,
                    showQueuePanel = modalState.showQueuePanel,
                    modalActionHandler = modalActionHandler,
                    scannedItemsMap = libraryState.scannedItemsMap,
                    activeTab = viewState,
                    showSkipButtons = settingsState.miniPlayerSkipButtons,
                    hideDockedBar = modalState.isSearchPageOpen || modalState.showSettingsModal,
                    onNavClick = navigateToTab,
                    onStopAndDismiss = {
                        audioEngine.stopAudio()
                        audioEngine.clearNextTrack()
                        playbackState.isPlaying = false
                        playbackState.currentTrack = null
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

                OtoNavigationDrawer(
                    visible = modalState.showDrawer && !playbackState.isNowPlayingVisible,
                    onDismiss = { modalState.showDrawer = false },
                    currentTrack = playbackState.currentTrack,
                    backdropBitmap = effectiveMainCoverBitmap,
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
                        modalState.settingsInitialSubPage = SettingsSubPage.ABOUT
                        modalState.showSettingsModal = true
                    }
                )

                KewAppDialogs(
                    context = context,
                    audioEngine = audioEngine,
                    usbManager = usbManager,
                    sharedPref = sharedPref,
                    libraryState = libraryState,
                    playbackState = playbackState,
                    dacVolumeState = dacVolume,
                    welcomeModalState = welcomeModalCycle,
                    telemetry = telemetry,
                    viewState = viewState,
                    modalActionHandler = modalActionHandler,
                    upcomingTracks = upcomingTracks,
                    isDacConnected = dacConnection.isDacConnected,
                    dacIdentity = dacConnection.connectedDacIdentity,
                    showSystemLogs = modalState.showSystemLogs,
                    onDismissSystemLogs = { modalState.showSystemLogs = false },
                    onOpenSystemLogs = { modalState.showSystemLogs = true },
                    showSignalPathModal = modalState.showSignalPathModal,
                    onDismissSignalPathModal = { modalState.showSignalPathModal = false },
                    onOpenSignalPathModal = { modalState.showSignalPathModal = true },
                    onTriggerDacWarmup = triggerDacWarmupConfirm,
                    showVolumeModal = modalState.showVolumeModal,
                    onDismissVolumeModal = { modalState.showVolumeModal = false },
                    onOpenVolumeModal = { modalState.showVolumeModal = true },
                    pendingPeqEnableConfig = modalState.pendingImportPeqEnableConfig,
                    onPendingPeqEnableConfigChange = { modalState.pendingImportPeqEnableConfig = it },
                    showHelpPanel = modalState.showHelpPanel,
                    onDismissHelpPanel = { modalState.showHelpPanel = false },
                    showQueuePanel = modalState.showQueuePanel,
                    onDismissQueuePanel = { modalState.showQueuePanel = false },
                    showPeqModal = modalState.showPeqModal,
                    onDismissPeqModal = { modalState.showPeqModal = false },
                    showFolderPickerDialog = modalState.showFolderPickerDialog,
                    onDismissFolderPickerDialog = { modalState.showFolderPickerDialog = false },
                    showCreatePlaylistDialog = modalState.showCreatePlaylistDialog,
                    onDismissCreatePlaylistDialog = { modalState.showCreatePlaylistDialog = false },
                    onOpenCreatePlaylistDialog = { modalState.showCreatePlaylistDialog = true },
                    playlistToRename = modalState.playlistToRename,
                    onDismissRenamePlaylist = { modalState.playlistToRename = null },
                    showSelectPlaylistDialog = modalState.showSelectPlaylistDialog,
                    onDismissSelectPlaylistDialog = { modalState.showSelectPlaylistDialog = false },
                    onOpenSelectPlaylistDialog = { modalState.showSelectPlaylistDialog = true },
                    trackToAddForPlaylist = modalState.trackToAddForPlaylist,
                    onTrackToAddForPlaylistChange = { modalState.trackToAddForPlaylist = it },
                    selectedTracksForPlaylist = modalState.selectedTracksForPlaylist,
                    onSelectedTracksForPlaylistChange = { modalState.selectedTracksForPlaylist = it },
                    trackDetailsTarget = modalState.trackDetailsTarget,
                    onDismissTrackDetails = { modalState.trackDetailsTarget = null },
                    onOpenTrackDetails = { modalState.trackDetailsTarget = it },
                    tracksToDelete = modalState.tracksToDelete,
                    onDismissConfirmDelete = { modalState.tracksToDelete = emptyList() },
                    onRequestDeleteTracks = { modalState.tracksToDelete = it },
                    onConfirmDeleteTracks = externalActions.requestConfirmDeleteTracks,
                    trackActionTarget = modalState.trackActionTarget,
                    onDismissTrackAction = {
                        modalState.trackActionTarget = null
                        modalState.trackOptionsOpenedFromNowPlaying = false
                    },
                    onSelectMultiple = { file ->
                        modalState.initialMultiSelectFile = file
                        navigateToTab(ViewState.LIBRARY)
                    },
                    openedFromNowPlaying = modalState.trackOptionsOpenedFromNowPlaying,
                    activePlaylistId = if (viewState == ViewState.PLAYLIST && !modalState.isSearchPageOpen) modalState.activeDetailPlaylistId else null,
                    showWarmupConfirmModal = modalState.showWarmupConfirmModal,
                    onDismissWarmupConfirm = { modalState.showWarmupConfirmModal = false },
                    onConfirmWarmup = { name ->
                        triggerDacWarmupProcess(context, audioEngine, modalState, name)
                    },
                    showWarmupHud = modalState.showWarmupHud,
                    warmupDacName = modalState.warmupDacName,
                    onWarmupFinished = {
                        modalState.showWarmupHud = false
                        modalState.isWarmingUpState = false
                    },
                    showPermissionDialog = modalState.showPermissionDialog,
                    onDismissPermissionDialog = {
                        if (permState.isStorageGranted) {
                            modalActionHandler.onCompletePermissions()
                            if (!libraryState.isMusicDirectoryConfigured) {
                                modalState.showFolderPickerDialog = true
                            }
                        }
                    },
                    isNotificationGranted = permState.isNotificationGranted,
                    isStorageGranted = permState.isStorageGranted,
                    isAllFilesAccessGranted = permState.isAllFilesAccessGranted,
                    isBatteryOptimizationIgnored = permState.isBatteryOptimizationIgnored,
                    onRequestNotification = permState.requestNotificationPermission,
                    onRequestStorage = permState.requestStoragePermission,
                    onRequestAllFilesAccess = permState.requestAllFilesAccessPermission,
                    onRequestBatteryOptimization = permState.requestBatteryOptimizationPermission,
                    updateCheckState = externalActions.updateCheckStateProvider(),
                    downloadState = externalActions.downloadStateProvider(),
                    onTriggerCheckUpdate = externalActions.triggerCheckUpdate,
                    onTriggerDownloadAndInstall = externalActions.triggerDownloadAndInstall,
                    peqConfig = settingsState.peqConfig,
                    onPeqConfigChange = { settingsState.peqConfig = it },
                    userPeqPresets = settingsState.userPeqPresets,
                    onUserPeqPresetsChange = { settingsState.userPeqPresets = it },
                    compressorConfig = settingsState.compressorConfig,
                    onCompressorConfigChange = { settingsState.compressorConfig = it },
                    savedCustomCompressorProfile = settingsState.savedCustomCompressorProfile,
                    onSavedCustomCompressorProfileChange = { settingsState.savedCustomCompressorProfile = it },
                    onExportJsonFileRequest = externalActions.requestExportPeqJson,
                    onImportJsonFileRequest = externalActions.requestImportPeqJson,
                    usbBufferProfile = settingsState.usbBufferProfile
                )
            }
        }
            ModalOverlayHostContainer(
                state = modalOverlayHostState,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

@Composable
private fun ImeFocusDismissObserver(focusManager: FocusManager) {
    val isImeVisible = rememberIsKeyboardOpen()
    ClearFocusWhenImeClosesEffect(
        isImeVisible = isImeVisible,
        focusManager = focusManager
    )
}

@Composable
private fun TopSelectionHeaderHost(
    modalState: AppModalStateHolder,
    scannedLibraryItemsProvider: () -> List<com.yuka.musicplayer.model.ScannedMusicItem>,
    hasUpdateAvailable: Boolean,
    modifier: Modifier = Modifier
) {
    val allSelectableSelected = modalState.visibleSelectablePaths.isNotEmpty() &&
        modalState.visibleSelectablePaths.all { it in modalState.selectedLibraryFilePaths }
    OtoTopSearchHeader(
        onActivateSearch = {
            modalState.clearLibrarySelection()
            modalState.isSearchPageOpen = true
        },
        onOpenDrawer = {
            modalState.clearLibrarySelection()
            modalState.showDrawer = true
        },
        hasUpdateAvailable = hasUpdateAvailable,
        isSelectionMode = modalState.isLibrarySelectionMode,
        selectedCount = modalState.selectedLibraryFilePaths.size,
        allSelected = allSelectableSelected,
        onCloseSelection = { modalState.clearLibrarySelection() },
        onToggleSelectAll = { modalState.toggleSelectAllVisible() },
        onBulkAddToPlaylist = {
            val selectedFiles = scannedLibraryItemsProvider()
                .filter { it.file.absolutePath in modalState.selectedLibraryFilePaths }
                .map { it.file }
            modalState.selectedTracksForPlaylist = selectedFiles
            modalState.trackToAddForPlaylist = null
            modalState.showSelectPlaylistDialog = true
        },
        onBulkDelete = {
            val selectedFiles = scannedLibraryItemsProvider()
                .filter { it.file.absolutePath in modalState.selectedLibraryFilePaths }
                .map { it.file }
            modalState.tracksToDelete = selectedFiles
        },
        modifier = modifier
    )
}
