package com.yuka.musicplayer.ui.views

import androidx.compose.runtime.Immutable
import com.yuka.musicplayer.model.Playlist
import com.yuka.musicplayer.model.ScannedMusicItem
import com.yuka.musicplayer.util.FolderBrowserSliceBuilder

@Immutable
internal data class HomeAlbumSummary(
    val albumName: String,
    val artistName: String,
    val representativeTrack: ScannedMusicItem,
    val trackCount: Int
)

@Immutable
internal data class HomeBentoState(
    val totalSongs: Int,
    val folderCount: Int,
    val playlistCount: Int,
    val quickMixTracks: List<ScannedMusicItem>,
    val recentTracks: List<ScannedMusicItem>,
    val topAlbums: List<HomeAlbumSummary>,
    val featuredPlaylists: List<Playlist>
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
    maxItems: Int = 6
): List<ScannedMusicItem> {
    if (scannedItems.isEmpty() || maxItems <= 0) return emptyList()
    return scannedItems.asSequence()
        .filter { it.isSupported }
        .sortedByDescending { it.dateAdded }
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
            item.album.trim().ifBlank {
                item.albumArtist.trim().ifBlank {
                    item.displayArtist.trim().ifBlank { item.artist.trim().ifBlank { "Singles & Misc" } }
                }
            }
        }
        .map { (album, tracks) ->
            val sorted = tracks.sortedWith(
                compareBy<ScannedMusicItem> { it.trackNumber }
                    .thenBy { it.displayTitle.ifBlank { it.title } }
            )
            val lead = sorted.first()
            val artist = lead.albumArtist.ifBlank {
                lead.displayArtist.ifBlank { lead.artist.ifBlank { "Various Artists" } }
            }
            HomeAlbumSummary(
                albumName = album,
                artistName = artist,
                representativeTrack = lead,
                trackCount = sorted.size
            )
        }
        .sortedByDescending { it.trackCount }
        .take(maxItems)
        .toList()
}

internal fun buildHomeBentoState(
    scannedItems: List<ScannedMusicItem>,
    playlists: List<Playlist>
): HomeBentoState {
    val supported = scannedItems.filter { it.isSupported }
    val distinctFolders = supported
        .asSequence()
        .map { item -> FolderBrowserSliceBuilder.normalizeFolderPath(item.parentPath.ifBlank { item.file.parent ?: "" }) }
        .filter { it.isNotEmpty() }
        .toSet()
    val quickMix = buildHomeFeaturedTracks(supported, maxItems = 4)
    val recent = buildHomeRecentTracks(supported, maxItems = 4)
    val albums = buildHomeAlbumGroups(supported, maxItems = 4)
    val featuredPlaylists = playlists.sortedWith(
        compareByDescending<Playlist> { it.isPinned }
            .thenByDescending { it.trackPaths.size }
    ).take(4)

    return HomeBentoState(
        totalSongs = supported.size,
        folderCount = distinctFolders.size,
        playlistCount = playlists.size,
        quickMixTracks = quickMix,
        recentTracks = recent,
        topAlbums = albums,
        featuredPlaylists = featuredPlaylists
    )
}
