package com.yuka.musicplayer.player

import android.content.Context
import android.content.SharedPreferences
import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.yuka.musicplayer.core.prefs.AppPreferences
import com.yuka.musicplayer.data.library.LibraryRepository
import com.yuka.musicplayer.data.library.PlaylistRepository
import com.yuka.musicplayer.model.Playlist
import com.yuka.musicplayer.model.ScannedMusicItem
import com.yuka.musicplayer.model.SortField
import com.yuka.musicplayer.model.SortOrder
import com.yuka.musicplayer.model.sortScannedItemsByField
import com.yuka.musicplayer.util.scanner.AudioDiscoveryEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@Stable
class LibraryStateHolder(
    initialMusicDir: File,
    initialIsMusicDirectoryConfigured: Boolean,
    initialSortField: SortField,
    initialSortOrder: SortOrder,
    val triggerFullRescan: () -> Unit,
    val refreshLibrary: () -> Unit,
    val reloadPlaylists: () -> Unit
) {
    var musicRootDirectory by mutableStateOf(initialMusicDir)
    var isMusicDirectoryConfigured by mutableStateOf(initialIsMusicDirectoryConfigured)
    var isScanningLibrary by mutableStateOf(false)
    var forceFullRescanRequested by mutableStateOf(false)
    var scannedLibraryItems by mutableStateOf<List<ScannedMusicItem>>(emptyList())
    var allPlaylists by mutableStateOf<List<Playlist>>(emptyList())
    var selectedPlaylistId by mutableStateOf<String?>(null)
    var librarySortField by mutableStateOf(initialSortField)
    var librarySortOrder by mutableStateOf(initialSortOrder)

    val selectedPlaylist: Playlist? by derivedStateOf {
        allPlaylists.find { it.id == selectedPlaylistId } ?: allPlaylists.firstOrNull()
    }

    val playlistPaths: List<String> by derivedStateOf {
        selectedPlaylist?.trackPaths ?: emptyList()
    }

    val playlistSet: Set<String> by derivedStateOf {
        playlistPaths.toHashSet()
    }

    val scannedItemsMap: Map<String, ScannedMusicItem> by derivedStateOf {
        val map = HashMap<String, ScannedMusicItem>(scannedLibraryItems.size * 2)
        for (item in scannedLibraryItems) {
            map[item.file.absolutePath] = item
        }
        map
    }

    val playableFiles: List<File> by derivedStateOf {
        AudioDiscoveryEngine.filterPlayableFiles(scannedLibraryItems)
    }

    val supportedFileMap: Map<String, File> by derivedStateOf {
        val playable = playableFiles
        val map = HashMap<String, File>(playable.size * 2)
        for (f in playable) {
            map[f.absolutePath] = f
        }
        map
    }
}

@Composable
fun rememberLibraryStateHolder(
    context: Context,
    sharedPref: SharedPreferences,
    isStorageGranted: Boolean,
    isAllFilesAccessGranted: Boolean,
    onShowFolderPicker: () -> Unit
): LibraryStateHolder {
    val coroutineScope = rememberCoroutineScope()
    val initialSort = remember { LibraryRepository.readInitialSortPreferences(sharedPref) }
    val initialConfiguredFlag = remember {
        sharedPref.getBoolean(LibraryRepository.KEY_DIRECTORY_CONFIGURED, false) &&
            !sharedPref.getString(AppPreferences.KEY_MUSIC_ROOT_DIRECTORY, null).isNullOrBlank()
    }
    val initialFallbackDir = remember { LibraryRepository.fallbackRootPath(sharedPref) }

    var scanGeneration by remember { mutableIntStateOf(0) }
    var lastKnownDirectoryFingerprint by remember { mutableStateOf(0L) }
    lateinit var state: LibraryStateHolder

    val triggerFullRescan: () -> Unit = {
        state.forceFullRescanRequested = true
        scanGeneration++
        Toast.makeText(context, "Rescanning entire library cleanly...", Toast.LENGTH_SHORT).show()
    }
    val refreshLibrary: () -> Unit = { scanGeneration++ }
    val reloadPlaylists: () -> Unit = {
        coroutineScope.launch {
            val loaded = PlaylistRepository.loadAll(context)
            state.allPlaylists = loaded
            if (state.selectedPlaylistId == null || loaded.none { it.id == state.selectedPlaylistId }) {
                state.selectedPlaylistId = loaded.firstOrNull()?.id
            }
        }
    }

    state = remember {
        LibraryStateHolder(
            initialMusicDir = initialFallbackDir,
            initialIsMusicDirectoryConfigured = initialConfiguredFlag,
            initialSortField = initialSort.first,
            initialSortOrder = initialSort.second,
            triggerFullRescan = triggerFullRescan,
            refreshLibrary = refreshLibrary,
            reloadPlaylists = reloadPlaylists
        )
    }

    LaunchedEffect(Unit) {
        val config = LibraryRepository.loadInitialConfig(sharedPref)
        state.musicRootDirectory = config.rootDirectory
        state.isMusicDirectoryConfigured = config.isConfigured
        val playlists = PlaylistRepository.migrateAndLoadAll(context, sharedPref)
        state.allPlaylists = playlists
        if (state.selectedPlaylistId == null || playlists.none { it.id == state.selectedPlaylistId }) {
            state.selectedPlaylistId = playlists.firstOrNull()?.id
        }
        if (isStorageGranted && !config.isConfigured) {
            onShowFolderPicker()
        }
    }

    LaunchedEffect(state.librarySortField, state.librarySortOrder) {
        LibraryRepository.persistSortOrder(sharedPref, state.librarySortField, state.librarySortOrder)
        if (state.scannedLibraryItems.isNotEmpty()) {
            val snapshot = state.scannedLibraryItems
            val sorted = withContext(Dispatchers.Default) {
                sortScannedItemsByField(snapshot, state.librarySortField, state.librarySortOrder)
            }
            if (sorted != state.scannedLibraryItems) {
                state.scannedLibraryItems = sorted
            }
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, isStorageGranted) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME && isStorageGranted && state.isMusicDirectoryConfigured) {
                coroutineScope.launch {
                    val currentFp = LibraryRepository.computeFingerprintIfAccessible(state.musicRootDirectory)
                    if (currentFp != 0L && currentFp != lastKnownDirectoryFingerprint && lastKnownDirectoryFingerprint != 0L) {
                        state.refreshLibrary()
                    }
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(
        isStorageGranted,
        isAllFilesAccessGranted,
        state.musicRootDirectory,
        state.isMusicDirectoryConfigured,
        scanGeneration
    ) {
        if (!isStorageGranted || !state.isMusicDirectoryConfigured) {
            state.scannedLibraryItems = emptyList()
            return@LaunchedEffect
        }
        val forceFull = state.forceFullRescanRequested
        state.forceFullRescanRequested = false
        var currentCached = state.scannedLibraryItems.takeIf { it.isNotEmpty() }

        if (!forceFull && currentCached == null) {
            val (rawCached, sortedCached) = LibraryRepository.loadCachedTracks(
                context = context,
                rootDir = state.musicRootDirectory,
                sortField = state.librarySortField,
                sortOrder = state.librarySortOrder
            )
            if (sortedCached.isNotEmpty()) {
                currentCached = rawCached
                state.scannedLibraryItems = sortedCached
            }
        }

        val showSpinner = forceFull || currentCached.isNullOrEmpty()
        if (showSpinner) state.isScanningLibrary = true
        try {
            if (forceFull) {
                val (sorted, fp) = LibraryRepository.runFullRescan(
                    context = context,
                    rootDir = state.musicRootDirectory,
                    sortField = state.librarySortField,
                    sortOrder = state.librarySortOrder
                )
                lastKnownDirectoryFingerprint = fp
                state.scannedLibraryItems = sorted
            } else {
                val result = LibraryRepository.runIncrementalScan(
                    context = context,
                    rootDir = state.musicRootDirectory,
                    cachedItems = currentCached,
                    sortField = state.librarySortField,
                    sortOrder = state.librarySortOrder
                )
                lastKnownDirectoryFingerprint = result.fingerprint
                if (result.hasChanges || currentCached.isNullOrEmpty()) {
                    state.scannedLibraryItems = result.items
                }
            }
        } finally {
            state.isScanningLibrary = false
        }
    }

    return state
}
