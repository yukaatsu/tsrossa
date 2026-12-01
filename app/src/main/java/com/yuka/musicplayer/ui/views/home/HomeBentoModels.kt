package com.yuka.musicplayer.ui.views.home

import androidx.compose.runtime.Immutable
import com.yuka.musicplayer.data.stats.PlaybackStatsSnapshot
import com.yuka.musicplayer.model.LibraryCatalogProjection
import com.yuka.musicplayer.model.Playlist
import com.yuka.musicplayer.model.ScannedMusicItem
import com.yuka.musicplayer.model.buildLibraryCatalogProjection
import com.yuka.musicplayer.player.QuickMixGenerator
import com.yuka.musicplayer.util.scanner.FolderBrowserSliceBuilder

@Immutable
internal data class HomeAlbumSummary(
    val albumName: String,
    val artistName: String,
    val representativeTrack: ScannedMusicItem,
    val trackCount: Int,
    val albumKey: String = "",
    val playCount: Int = 0,
    val totalListenMs: Long = 0L,
    val tracks: List<ScannedMusicItem> = emptyList()
)

@Immutable
internal data class HomeBentoState(
    val totalSongs: Int,
    val folderCount: Int,
    val playlistCount: Int,
    val quickMixTracks: List<ScannedMusicItem>,
    val recentTracks: List<ScannedMusicItem>,
    val topAlbums: List<HomeAlbumSummary>,
    val featuredPlaylists: List<Playlist>,
    val totalListenMs: Long = 0L,
    val totalPlays: Int = 0,
    val topDacName: String = "",
    val mostPlayedTrack: ScannedMusicItem? = null,
    val hasListeningStats: Boolean = false,
    val quickMixMoodLabel: String = "SMART MIX"
) {
    companion object {
        val EMPTY = HomeBentoState(
            totalSongs = 0,
            folderCount = 0,
            playlistCount = 0,
            quickMixTracks = emptyList(),
            recentTracks = emptyList(),
            topAlbums = emptyList(),
            featuredPlaylists = emptyList()
        )
    }
}

internal fun buildHomeFeaturedTracks(
    scannedItems: List<ScannedMusicItem>,
    maxItems: Int = 10
): List<ScannedMusicItem> {
    if (scannedItems.isEmpty() || maxItems <= 0) return emptyList()
    val supported = scannedItems.filter { it.isSupported }
    if (supported.isEmpty()) return emptyList()
    val hiRes = supported.filter { it.bitDepth >= 24 || it.sampleRateHz > 48_000 }
    val pool = if (hiRes.isNotEmpty()) hiRes else supported
    return pool.sortedWith(
        compareByDescending<ScannedMusicItem> { it.bitDepth >= 24 || it.sampleRateHz > 48_000 }
            .thenByDescending { it.sampleRateHz }
            .thenByDescending { it.dateAdded }
    ).take(maxItems)
}

internal fun buildHomeRecentTracks(
    scannedItems: List<ScannedMusicItem>,
    maxItems: Int = 6,
    firstSeenMap: Map<String, Long> = emptyMap()
): List<ScannedMusicItem> {
    if (scannedItems.isEmpty() || maxItems <= 0) return emptyList()
    return scannedItems.asSequence()
        .filter { it.isSupported }
        .sortedByDescending { firstSeenMap[it.filePath] ?: it.dateAdded }
        .take(maxItems)
        .toList()
}

internal fun buildHomeAlbumGroups(
    scannedItems: List<ScannedMusicItem>,
    maxItems: Int = 6
): List<HomeAlbumSummary> {
    if (scannedItems.isEmpty() || maxItems <= 0) return emptyList()
    return scannedItems.asSequence()
        .filter { it.isSupported }
        .groupBy { item ->
            item.album.trim().takeUnless {
                it.isEmpty() || it.equals("Unknown Album", ignoreCase = true)
            } ?: item.displayArtist.trim().ifBlank { item.artist.trim().ifBlank { "Singles & Misc" } }
        }
        .map { (album, tracks) ->
            val sorted = tracks.sortedWith(
                compareBy<ScannedMusicItem> { it.trackNumber }
                    .thenBy { it.displayTitle.ifBlank { it.title } }
            )
            val lead = sorted.first()
            val artist = lead.displayArtist.ifBlank { lead.artist.ifBlank { "Various Artists" } }
            HomeAlbumSummary(
                albumName = album,
                artistName = artist,
                representativeTrack = lead,
                trackCount = sorted.size,
                tracks = sorted
            )
        }
        .sortedByDescending { it.trackCount }
        .take(maxItems)
        .toList()
}

internal fun buildHomeBentoState(
    scannedItems: List<ScannedMusicItem>,
    playlists: List<Playlist>,
    stats: PlaybackStatsSnapshot = PlaybackStatsSnapshot.EMPTY,
    catalogProjection: LibraryCatalogProjection? = null
): HomeBentoState {
    val supported = scannedItems.filter { it.isSupported }
    val itemByPath = supported.associateBy { it.filePath }
    val distinctFolders = supported
        .asSequence()
        .map { item -> FolderBrowserSliceBuilder.normalizeFolderPath(item.parentPath.ifBlank { item.file.parent ?: "" }) }
        .filter { it.isNotEmpty() }
        .toSet()
    val quickMix = buildHomeFeaturedTracks(supported, maxItems = 4)
    val recent = buildHomeRecentTracks(supported, maxItems = 4, firstSeenMap = stats.firstSeenMap)

    val effectiveCatalog = catalogProjection ?: buildLibraryCatalogProjection(supported)
    val albumStatsByKey = stats.topAlbums.associateBy { it.albumKey }
    val catalogAlbums = effectiveCatalog.albums.mapNotNull { entry ->
        val lead = entry.tracks.firstOrNull { it.filePath == entry.coverTrackPath }
            ?: entry.tracks.firstOrNull()
            ?: return@mapNotNull null
        val stat = albumStatsByKey[entry.albumKey]
        HomeAlbumSummary(
            albumKey = entry.albumKey,
            albumName = entry.albumName,
            artistName = entry.artistName,
            representativeTrack = lead,
            trackCount = entry.trackCount,
            playCount = stat?.playCount ?: 0,
            totalListenMs = stat?.totalListenMs ?: 0L,
            tracks = entry.tracks
        )
    }
    val hasStats = stats.totalPlays > 0 || stats.totalListenMs > 0L
    val albums = if (catalogAlbums.isNotEmpty()) {
        val sorted = if (hasStats) {
            catalogAlbums.sortedWith(
                compareByDescending<HomeAlbumSummary> { it.playCount }
                    .thenByDescending { it.totalListenMs }
                    .thenByDescending { it.trackCount }
                    .thenBy { it.albumName.lowercase() }
            )
        } else {
            catalogAlbums.sortedWith(
                compareByDescending<HomeAlbumSummary> { it.trackCount }
                    .thenBy { it.albumName.lowercase() }
            )
        }
        sorted.take(4)
    } else {
        buildHomeAlbumGroups(supported, maxItems = 4)
    }

    val featuredPlaylists = playlists.sortedWith(
        compareByDescending<Playlist> { it.isPinned }
            .thenByDescending { it.trackPaths.size }
    ).take(4)
    val mostPlayedTrack = stats.topTracks.firstNotNullOfOrNull { itemByPath[it.filePath] }
    val topDacName = stats.topDacs.firstOrNull()?.displayName.orEmpty()
    val quickMixMoodLabel = QuickMixGenerator.peekMoodLabel(supported)

    return HomeBentoState(
        totalSongs = supported.size,
        folderCount = distinctFolders.size,
        playlistCount = playlists.size,
        quickMixTracks = quickMix,
        recentTracks = recent,
        topAlbums = albums,
        featuredPlaylists = featuredPlaylists,
        totalListenMs = stats.totalListenMs,
        totalPlays = stats.totalPlays,
        topDacName = topDacName,
        mostPlayedTrack = mostPlayedTrack,
        hasListeningStats = hasStats,
        quickMixMoodLabel = quickMixMoodLabel
    )
}
