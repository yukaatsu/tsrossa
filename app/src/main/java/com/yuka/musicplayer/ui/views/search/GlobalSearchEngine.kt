package com.yuka.musicplayer.ui.views.search

import androidx.compose.runtime.Immutable
import com.yuka.musicplayer.model.Playlist
import com.yuka.musicplayer.model.ScannedMusicItem
import com.yuka.musicplayer.util.FolderBrowserSliceBuilder
import com.yuka.musicplayer.util.FuzzySearchHelper

enum class SearchCategoryTab(val label: String) {
    ALL("All"),
    SONGS("Songs"),
    ARTISTS("Artists"),
    FOLDERS("Folders"),
    PLAYLISTS("Playlists")
}

internal enum class SearchBackAction {
    CLEAR_FOCUS,
    CLOSE_DRILLDOWN,
    CLOSE_SEARCH
}

@Immutable
data class ArtistSearchResult(
    val artistName: String,
    val tracks: List<ScannedMusicItem>,
    val albumCount: Int,
    val coverTrackPath: String,
    val coverTrackLastModified: Long
) {
    val trackCount: Int get() = tracks.size
}

@Immutable
data class FolderSearchResult(
    val folderName: String,
    val folderPath: String,
    val relativePath: String,
    val tracks: List<ScannedMusicItem>,
    val coverTrackPath: String,
    val coverTrackLastModified: Long
) {
    val trackCount: Int get() = tracks.size
}

@Immutable
data class GlobalSearchResults(
    val songs: List<ScannedMusicItem> = emptyList(),
    val artists: List<ArtistSearchResult> = emptyList(),
    val folders: List<FolderSearchResult> = emptyList(),
    val playlists: List<Playlist> = emptyList()
) {
    val isEmpty: Boolean
        get() = songs.isEmpty() && artists.isEmpty() && folders.isEmpty() && playlists.isEmpty()

    val totalCount: Int
        get() = songs.size + artists.size + folders.size + playlists.size
}

object GlobalSearchEngine {

    internal fun resolveBackAction(
        hasActiveInputFocus: Boolean,
        hasDrilldown: Boolean
    ): SearchBackAction = when {
        hasActiveInputFocus -> SearchBackAction.CLEAR_FOCUS
        hasDrilldown -> SearchBackAction.CLOSE_DRILLDOWN
        else -> SearchBackAction.CLOSE_SEARCH
    }

    fun buildArtistIndex(items: List<ScannedMusicItem>): List<ArtistSearchResult> {
        if (items.isEmpty()) return emptyList()
        val grouped = LinkedHashMap<String, MutableList<ScannedMusicItem>>()
        val displayNames = HashMap<String, String>()

        for (item in items) {
            val rawArtist = item.displayArtist.ifBlank { item.artist }.trim()
            val canonicalName = rawArtist.ifBlank { "Unknown Artist" }
            val key = canonicalName.lowercase()
            displayNames.putIfAbsent(key, canonicalName)
            grouped.getOrPut(key) { ArrayList() }.add(item)
        }

        return grouped.entries.map { (key, tracks) ->
            val sortedTracks = tracks.sortedWith(
                compareBy<ScannedMusicItem> { it.album.lowercase() }
                    .thenBy { if (it.trackNumber > 0) it.trackNumber else Int.MAX_VALUE }
                    .thenBy { it.displayTitle.ifBlank { it.title }.lowercase() }
            )
            val distinctAlbums = sortedTracks.mapNotNull { it.album.trim().takeIf(String::isNotEmpty)?.lowercase() }.toSet()
            val cover = sortedTracks.first()
            ArtistSearchResult(
                artistName = displayNames[key] ?: "Unknown Artist",
                tracks = sortedTracks,
                albumCount = distinctAlbums.size.coerceAtLeast(1),
                coverTrackPath = cover.filePath,
                coverTrackLastModified = cover.dateModified
            )
        }.sortedWith(
            compareBy<ArtistSearchResult> { it.artistName == "Unknown Artist" }
                .thenBy { it.artistName.lowercase() }
        )
    }

    fun buildFolderIndex(
        items: List<ScannedMusicItem>,
        rootDirectoryPath: String
    ): List<FolderSearchResult> {
        if (items.isEmpty()) return emptyList()
        val normalizedRoot = FolderBrowserSliceBuilder.normalizeFolderPath(rootDirectoryPath)
        val rootPrefix = if (normalizedRoot == "/") "/" else "$normalizedRoot/"
        val grouped = LinkedHashMap<String, MutableList<ScannedMusicItem>>()

        for (item in items) {
            val rawParent = item.parentPath.ifBlank { item.file.parent ?: "" }
            val folderPath = FolderBrowserSliceBuilder.normalizeFolderPath(rawParent)
            if (folderPath.isNotEmpty()) {
                grouped.getOrPut(folderPath) { ArrayList() }.add(item)
            }
        }

        return grouped.entries.map { (folderPath, tracks) ->
            val sortedTracks = tracks.sortedBy { it.displayTitle.ifBlank { it.title }.lowercase() }
            val folderName = folderPath.substringAfterLast('/').ifBlank { "Storage" }
            val relativePath = when {
                folderPath == normalizedRoot -> folderName
                folderPath.startsWith(rootPrefix) -> folderPath.removePrefix(rootPrefix)
                else -> folderName
            }
            val cover = sortedTracks.first()
            FolderSearchResult(
                folderName = folderName,
                folderPath = folderPath,
                relativePath = relativePath,
                tracks = sortedTracks,
                coverTrackPath = cover.filePath,
                coverTrackLastModified = cover.dateModified
            )
        }.sortedBy { it.folderName.lowercase() }
    }

    fun search(
        query: String,
        activeCategory: SearchCategoryTab,
        allTracks: List<ScannedMusicItem>,
        artistIndex: List<ArtistSearchResult>,
        folderIndex: List<FolderSearchResult>,
        allPlaylists: List<Playlist>
    ): GlobalSearchResults {
        if (query.isBlank()) return GlobalSearchResults()

        val includeAll = activeCategory == SearchCategoryTab.ALL
        val songs = if (includeAll || activeCategory == SearchCategoryTab.SONGS) {
            FuzzySearchHelper.rankTracks(allTracks, query)
        } else {
            emptyList()
        }

        val artists = if (includeAll || activeCategory == SearchCategoryTab.ARTISTS) {
            FuzzySearchHelper.rankItems(artistIndex, query) { artist ->
                listOf(FuzzySearchHelper.WeightedField(artist.artistName, weight = 1.0, allowFuzzy = true))
            }
        } else {
            emptyList()
        }

        val folders = if (includeAll || activeCategory == SearchCategoryTab.FOLDERS) {
            FuzzySearchHelper.rankItems(folderIndex, query) { folder ->
                listOf(
                    FuzzySearchHelper.WeightedField(folder.folderName, weight = 1.0, allowFuzzy = true),
                    FuzzySearchHelper.WeightedField(folder.relativePath, weight = 0.55, allowFuzzy = false)
                )
            }
        } else {
            emptyList()
        }

        val playlists = if (includeAll || activeCategory == SearchCategoryTab.PLAYLISTS) {
            FuzzySearchHelper.rankItems(allPlaylists, query) { playlist ->
                listOf(FuzzySearchHelper.WeightedField(playlist.name, weight = 1.0, allowFuzzy = true))
            }
        } else {
            emptyList()
        }

        return GlobalSearchResults(
            songs = songs,
            artists = artists,
            folders = folders,
            playlists = playlists
        )
    }
}
