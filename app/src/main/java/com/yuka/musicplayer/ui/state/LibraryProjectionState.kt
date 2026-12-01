package com.yuka.musicplayer.ui.state

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.yuka.musicplayer.data.stats.PlaybackStatsSnapshot
import com.yuka.musicplayer.model.FolderBrowserSlice
import com.yuka.musicplayer.model.LibraryCatalogProjection
import com.yuka.musicplayer.model.Playlist
import com.yuka.musicplayer.model.ScannedMusicItem
import com.yuka.musicplayer.model.SortField
import com.yuka.musicplayer.model.SortOrder
import com.yuka.musicplayer.model.buildLibraryCatalogProjection
import com.yuka.musicplayer.ui.views.home.HomeBentoState
import com.yuka.musicplayer.ui.views.library.LibrarySongListEntry
import com.yuka.musicplayer.ui.views.library.LibrarySortPresentation
import com.yuka.musicplayer.ui.views.home.buildHomeBentoState
import com.yuka.musicplayer.util.AlbumArtThumbnailCache
import com.yuka.musicplayer.util.scanner.FolderBrowserSliceBuilder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

@Immutable
internal data class PrecomputedFlatLibrary(
    val sourceItems: List<ScannedMusicItem>,
    val sortField: SortField,
    val entries: List<LibrarySongListEntry>
)

@Stable
internal class LibraryProjectionStateHolder {
    var homeBentoState by mutableStateOf(HomeBentoState.EMPTY)
    var rootFolderSlice by mutableStateOf<FolderBrowserSlice?>(null)
    var precomputedFlatLibrary by mutableStateOf<PrecomputedFlatLibrary?>(null)
    var catalogProjection by mutableStateOf(LibraryCatalogProjection.EMPTY)
}

/**
 * UI-state precomputation pipeline keeping UI view projections (`HomeBentoState`, flat grouped songs,
 * root folder slice, thumbnail prewarming) cleanly decoupled from [com.yuka.musicplayer.player.LibraryStateHolder].
 */
@Composable
internal fun rememberLibraryProjectionState(
    musicRootDirectory: File,
    scannedItems: List<ScannedMusicItem>,
    allPlaylists: List<Playlist>,
    librarySortField: SortField,
    statsSnapshot: PlaybackStatsSnapshot = PlaybackStatsSnapshot.EMPTY
): LibraryProjectionStateHolder {
    val holder = remember { LibraryProjectionStateHolder() }

    LaunchedEffect(scannedItems) {
        val nextCatalog = withContext(Dispatchers.Default) {
            buildLibraryCatalogProjection(scannedItems)
        }
        holder.catalogProjection = nextCatalog
    }

    LaunchedEffect(scannedItems, allPlaylists, statsSnapshot, holder.catalogProjection) {
        val nextBento = withContext(Dispatchers.Default) {
            buildHomeBentoState(
                scannedItems = scannedItems,
                playlists = allPlaylists,
                stats = statsSnapshot,
                catalogProjection = holder.catalogProjection
            )
        }
        holder.homeBentoState = nextBento
    }

    LaunchedEffect(musicRootDirectory, scannedItems) {
        val nextRootSlice = withContext(Dispatchers.Default) {
            FolderBrowserSliceBuilder.buildFolderBrowserSliceUnordered(
                rootDir = musicRootDirectory,
                currentDir = musicRootDirectory,
                scannedItems = scannedItems
            )
        }
        holder.rootFolderSlice = nextRootSlice
    }

    LaunchedEffect(scannedItems, librarySortField) {
        val entries = withContext(Dispatchers.Default) {
            LibrarySortPresentation.buildFlatLibraryEntries(scannedItems, librarySortField)
        }
        holder.precomputedFlatLibrary = PrecomputedFlatLibrary(
            sourceItems = scannedItems,
            sortField = librarySortField,
            entries = entries
        )
    }

    LaunchedEffect(scannedItems) {
        if (scannedItems.isNotEmpty()) {
            AlbumArtThumbnailCache.prewarmLibraryThumbnails(scannedItems)
        }
    }

    return holder
}
