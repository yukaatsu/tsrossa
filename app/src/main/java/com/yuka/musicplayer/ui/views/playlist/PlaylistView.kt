package com.yuka.musicplayer.ui.views.playlist

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.yuka.musicplayer.model.Playlist
import com.yuka.musicplayer.model.RepeatMode
import com.yuka.musicplayer.model.ScannedMusicItem
import com.yuka.musicplayer.model.TrackInfo
import com.yuka.musicplayer.model.ViewState
import com.yuka.musicplayer.ui.common.StableList
import com.yuka.musicplayer.ui.common.StableMap
import com.yuka.musicplayer.ui.common.StableRef
import com.yuka.musicplayer.ui.common.StableSet
import com.yuka.musicplayer.ui.navigation.LocalActiveMainTabState
import com.yuka.musicplayer.ui.theme.OtoMotion
import java.io.File
import kotlin.math.roundToInt

/**
 * Material 3 Glassmorphic Playlist Screen:
 * - Level 1: Playlist Cards Overview with Fuzzy Search & New Playlist button.
 * - Level 2: Playlist Detail with sequential Play & random Shuffle buttons, track list, and search.
 */
@Composable
internal fun PlaylistView(
    playlistsState: StableList<Playlist>,
    selectedPlaylistId: String,
    activePlayingPlaylistId: String?,
    currentTrackState: StableRef<TrackInfo?>,
    repeatMode: RepeatMode,
    priorityQueueSize: Int,
    onSelectPlaylistTab: (String) -> Unit,
    onCreatePlaylistClick: () -> Unit,
    onRenamePlaylistClick: (Playlist) -> Unit,
    onDeletePlaylistClick: (Playlist) -> Unit,
    onCycleRepeat: () -> Unit,
    onOpenQueue: () -> Unit,
    onFileSelected: (File, String) -> Unit,
    onFileRemoved: (String, String) -> Unit,
    onClearPlaylist: (String) -> Unit,
    onPlayPlaylistSequential: (Playlist) -> Unit = {},
    onPlayPlaylistShuffled: (Playlist) -> Unit = {},
    onTrackLongPressed: (File) -> Unit = {},
    isPlaylistTabActive: Boolean = true,
    isNowPlayingVisible: Boolean = false,
    onTogglePinPlaylist: (Playlist) -> Unit = {},
    scannedItemsMapState: StableMap<String, ScannedMusicItem> = StableMap(emptyMap()),
    pendingOpenPlaylistId: String? = null,
    playlistTabReselectNonce: Int = 0,
    onConsumedPendingOpenPlaylistId: () -> Unit = {},
    onActiveDetailPlaylistChanged: (String?) -> Unit = {},
    isSelectionMode: Boolean = false,
    selectedFilePathsState: StableSet<String> = StableSet(emptySet()),
    onToggleTrackSelection: (String) -> Unit = {},
    onSelectedFilePathsChange: (Set<String>) -> Unit = {},
    onCloseSelection: () -> Unit = {},
    onVisibleSelectablePathsChanged: (List<String>) -> Unit = {},
    isSearchOpen: Boolean = false,
    topContentPadding: Dp = 0.dp,
    bottomContentPadding: Dp = 0.dp,
    modifier: Modifier = Modifier
) {
    val playlists = playlistsState.items
    val currentTrack = currentTrackState.value
    val focusManager = LocalFocusManager.current
    val activeMainTab = LocalActiveMainTabState.current?.value
    val isTabActiveNow = if (activeMainTab != null) activeMainTab == ViewState.PLAYLIST else isPlaylistTabActive

    // Navigation state: null = Level 1 (Cards Overview), non-null = Level 2 (Playlist Detail)
    var activeDetailPlaylistId by rememberSaveable {
        mutableStateOf(pendingOpenPlaylistId?.takeIf { it.isNotEmpty() })
    }
    var suppressNextDrilldownAnim by remember { mutableStateOf(false) }
    var wasTabActive by remember { mutableStateOf(isTabActiveNow) }
    var handledReselectNonce by remember { mutableIntStateOf(playlistTabReselectNonce) }

    if (isTabActiveNow && !wasTabActive) {
        suppressNextDrilldownAnim = true
        if (!pendingOpenPlaylistId.isNullOrEmpty()) {
            activeDetailPlaylistId = pendingOpenPlaylistId
        } else {
            activeDetailPlaylistId = null
            focusManager.clearFocus()
        }
    }
    wasTabActive = isTabActiveNow

    LaunchedEffect(playlistTabReselectNonce) {
        if (playlistTabReselectNonce != handledReselectNonce) {
            handledReselectNonce = playlistTabReselectNonce
            if (activeDetailPlaylistId != null) {
                activeDetailPlaylistId = null
                focusManager.clearFocus()
            }
        }
    }

    // Synchronize if selectedPlaylistId was changed externally
    LaunchedEffect(selectedPlaylistId) {
        if (selectedPlaylistId.isNotEmpty() && activeDetailPlaylistId != null && activeDetailPlaylistId != selectedPlaylistId) {
            activeDetailPlaylistId = selectedPlaylistId
        }
    }

    if (!pendingOpenPlaylistId.isNullOrEmpty()) {
        if (activeDetailPlaylistId != pendingOpenPlaylistId) {
            suppressNextDrilldownAnim = true
            activeDetailPlaylistId = pendingOpenPlaylistId
        }
    }

    LaunchedEffect(pendingOpenPlaylistId) {
        if (!pendingOpenPlaylistId.isNullOrEmpty()) {
            onConsumedPendingOpenPlaylistId()
        }
    }

    LaunchedEffect(activeDetailPlaylistId) {
        onActiveDetailPlaylistChanged(activeDetailPlaylistId)
    }

    val currentPlaylist = remember(playlists, activeDetailPlaylistId) {
        playlists.firstOrNull { it.id == activeDetailPlaylistId }
    }

    // Exit multi-select cleanly before leaving Playlist Detail on Android Back
    PlaylistTabScopedBackHandler(
        fallbackIsTabActive = isPlaylistTabActive,
        enabled = !isNowPlayingVisible && isSelectionMode && activeDetailPlaylistId != null,
        onBack = { onCloseSelection() }
    )

    // Handle Android system back gesture to navigate from Detail -> Cards Overview
    // Only active when Now Playing is NOT displayed over it
    PlaylistTabScopedBackHandler(
        fallbackIsTabActive = isPlaylistTabActive,
        enabled = !isNowPlayingVisible && !isSelectionMode && activeDetailPlaylistId != null,
        onBack = {
            activeDetailPlaylistId = null
            focusManager.clearFocus()
        }
    )

    AnimatedContent(
        targetState = currentPlaylist,
        contentKey = { it?.id },
        transitionSpec = {
            val skipAnim = suppressNextDrilldownAnim
            if (skipAnim) {
                suppressNextDrilldownAnim = false
                (EnterTransition.None togetherWith ExitTransition.None).using(null)
            } else {
                val forward = targetState != null
                val transform = if (forward) {
                    (slideInHorizontally(tween(240, easing = OtoMotion.StandardEmphasized)) { (it * 0.14f).roundToInt() } +
                        fadeIn(tween(200, easing = OtoMotion.StandardEmphasized)))
                        .togetherWith(
                            slideOutHorizontally(tween(150, easing = OtoMotion.EmphasizedAccelerate)) { -(it * 0.08f).roundToInt() } +
                                fadeOut(tween(110, easing = OtoMotion.EmphasizedAccelerate))
                        )
                } else {
                    (slideInHorizontally(tween(240, easing = OtoMotion.StandardEmphasized)) { -(it * 0.08f).roundToInt() } +
                        fadeIn(tween(200, easing = OtoMotion.StandardEmphasized)))
                        .togetherWith(
                            slideOutHorizontally(tween(150, easing = OtoMotion.EmphasizedAccelerate)) { (it * 0.14f).roundToInt() } +
                                fadeOut(tween(110, easing = OtoMotion.EmphasizedAccelerate))
                        )
                }
                transform.apply {
                    targetContentZIndex = if (forward) 1f else 0f
                }.using(null)
            }
        },
        label = "playlistNavigationTransition",
        modifier = modifier.fillMaxSize()
    ) { playlistTarget ->
        if (playlistTarget == null) {
            val sortedPlaylists = remember(playlists) {
                playlists.sortedWith(
                    compareByDescending<Playlist> { it.isPinned }.thenBy { it.createdAt }
                )
            }

            PlaylistOverviewSection(
                playlists = sortedPlaylists,
                activePlayingPlaylistId = activePlayingPlaylistId,
                onCreatePlaylistClick = onCreatePlaylistClick,
                onSelectPlaylist = { id ->
                    activeDetailPlaylistId = id
                    onSelectPlaylistTab(id)
                },
                onTogglePinPlaylist = onTogglePinPlaylist,
                onRenamePlaylistClick = onRenamePlaylistClick,
                onDeletePlaylistClick = onDeletePlaylistClick,
                topContentPadding = topContentPadding,
                bottomContentPadding = bottomContentPadding
            )
        } else {
            PlaylistDetailSection(
                playlist = playlistTarget,
                isCurrentPlaying = activePlayingPlaylistId == playlistTarget.id,
                currentTrack = currentTrack,
                repeatMode = repeatMode,
                priorityQueueSize = priorityQueueSize,
                onBackClick = {
                    onCloseSelection()
                    activeDetailPlaylistId = null
                    focusManager.clearFocus()
                },
                onClearPlaylist = onClearPlaylist,
                onRenamePlaylistClick = onRenamePlaylistClick,
                onPlayPlaylistSequential = onPlayPlaylistSequential,
                onPlayPlaylistShuffled = onPlayPlaylistShuffled,
                onCycleRepeat = onCycleRepeat,
                onOpenQueue = onOpenQueue,
                onFileSelected = onFileSelected,
                onFileRemoved = onFileRemoved,
                onTrackLongPressed = onTrackLongPressed,
                scannedItemsMapState = scannedItemsMapState,
                isSelectionMode = isSelectionMode,
                selectedFilePathsState = selectedFilePathsState,
                onToggleTrackSelection = onToggleTrackSelection,
                onSelectedFilePathsChange = onSelectedFilePathsChange,
                onVisibleSelectablePathsChanged = onVisibleSelectablePathsChanged,
                isDetailActive = isTabActiveNow && !isSearchOpen,
                topContentPadding = topContentPadding,
                bottomContentPadding = bottomContentPadding
            )
        }
    }
}

@Composable
private fun PlaylistTabScopedBackHandler(
    fallbackIsTabActive: Boolean,
    enabled: Boolean,
    onBack: () -> Unit
) {
    val activeMainTab = LocalActiveMainTabState.current?.value
    val isTabActive = if (activeMainTab != null) activeMainTab == ViewState.PLAYLIST else fallbackIsTabActive
    BackHandler(enabled = isTabActive && enabled, onBack = onBack)
}
