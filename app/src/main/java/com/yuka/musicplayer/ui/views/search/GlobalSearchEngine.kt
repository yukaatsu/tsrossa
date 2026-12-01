package com.yuka.musicplayer.ui.views.search

import androidx.compose.runtime.Immutable
import com.yuka.musicplayer.model.LibraryCatalogProjection
import com.yuka.musicplayer.model.Playlist
import com.yuka.musicplayer.model.ScannedMusicItem
import com.yuka.musicplayer.model.buildLibraryCatalogProjection
import com.yuka.musicplayer.util.FuzzySearchHelper
import com.yuka.musicplayer.util.SearchScoringEngine
import com.yuka.musicplayer.util.scanner.FolderBrowserSliceBuilder

enum class SearchCategoryTab(val label: String) {
    ALL("All"),
    SONGS("Songs"),
    ALBUMS("Albums"),
    ARTISTS("Artists"),
    FOLDERS("Folders"),
    PLAYLISTS("Playlists")
}

internal enum class SearchBackAction {
    CLEAR_SELECTION,
    CLEAR_FOCUS,
    CLOSE_DRILLDOWN,
    CLOSE_SEARCH
}

@Immutable
data class ArtistSearchResult(
    val artistKey: String = "",
    val artistName: String,
    val tracks: List<ScannedMusicItem>,
    val albumCount: Int,
    val coverTrackPath: String,
    val coverTrackLastModified: Long
) {
    val trackCount: Int get() = tracks.size
}

@Immutable
data class AlbumSearchResult(
    val albumKey: String,
    val albumName: String,
    val artistName: String,
    val year: Int,
    val tracks: List<ScannedMusicItem>,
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
    val albums: List<AlbumSearchResult> = emptyList(),
    val artists: List<ArtistSearchResult> = emptyList(),
    val folders: List<FolderSearchResult> = emptyList(),
    val playlists: List<Playlist> = emptyList()
) {
    val isEmpty: Boolean
        get() = songs.isEmpty() && albums.isEmpty() && artists.isEmpty() && folders.isEmpty() && playlists.isEmpty()

    val totalCount: Int
        get() = songs.size + albums.size + artists.size + folders.size + playlists.size

    fun countFor(tab: SearchCategoryTab): Int = when (tab) {
        SearchCategoryTab.ALL -> totalCount
        SearchCategoryTab.SONGS -> songs.size
        SearchCategoryTab.ALBUMS -> albums.size
        SearchCategoryTab.ARTISTS -> artists.size
        SearchCategoryTab.FOLDERS -> folders.size
        SearchCategoryTab.PLAYLISTS -> playlists.size
    }

    fun isEmptyFor(tab: SearchCategoryTab): Boolean = countFor(tab) == 0
}

object GlobalSearchEngine {

    internal fun resolveBackAction(
        isSelectionMode: Boolean = false,
        hasActiveInputFocus: Boolean,
        hasDrilldown: Boolean
    ): SearchBackAction = when {
        isSelectionMode -> SearchBackAction.CLEAR_SELECTION
        hasActiveInputFocus -> SearchBackAction.CLEAR_FOCUS
        hasDrilldown -> SearchBackAction.CLOSE_DRILLDOWN
        else -> SearchBackAction.CLOSE_SEARCH
    }

    fun artistResultsFromCatalog(catalog: LibraryCatalogProjection): List<ArtistSearchResult> {
        return catalog.artists.map { entry ->
            ArtistSearchResult(
                artistKey = entry.artistKey,
                artistName = entry.displayName,
                tracks = entry.tracks,
                albumCount = entry.albumCount.coerceAtLeast(1),
                coverTrackPath = entry.coverTrackPath,
                coverTrackLastModified = entry.coverTrackLastModified
            )
        }
    }

    fun albumResultsFromCatalog(catalog: LibraryCatalogProjection): List<AlbumSearchResult> {
        return catalog.albums
            .filter { it.albumName.isNotBlank() && !it.albumName.equals("Unknown Album", ignoreCase = true) }
            .map { entry ->
                AlbumSearchResult(
                    albumKey = entry.albumKey,
                    albumName = entry.albumName,
                    artistName = entry.artistName,
                    year = entry.year,
                    tracks = entry.tracks,
                    coverTrackPath = entry.coverTrackPath,
                    coverTrackLastModified = entry.coverTrackLastModified
                )
            }
    }

    fun buildArtistIndex(items: List<ScannedMusicItem>): List<ArtistSearchResult> {
        if (items.isEmpty()) return emptyList()
        return artistResultsFromCatalog(buildLibraryCatalogProjection(items))
    }

    fun buildAlbumIndex(items: List<ScannedMusicItem>): List<AlbumSearchResult> {
        if (items.isEmpty()) return emptyList()
        return albumResultsFromCatalog(buildLibraryCatalogProjection(items))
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
        activeCategory: SearchCategoryTab = SearchCategoryTab.ALL,
        allTracks: List<ScannedMusicItem>,
        albumIndex: List<AlbumSearchResult> = emptyList(),
        artistIndex: List<ArtistSearchResult>,
        folderIndex: List<FolderSearchResult>,
        allPlaylists: List<Playlist>
    ): GlobalSearchResults {
        if (query.isBlank()) return GlobalSearchResults()

        // Always compute all categories so tab counts and 0ms tab switches stay consistent (BUG-09).
        @Suppress("UNUSED_VARIABLE")
        val unusedCategory = activeCategory

        val songs = FuzzySearchHelper.rankTracks(allTracks, query)

        val albums = FuzzySearchHelper.rankItems(albumIndex, query) { album ->
            listOf(
                SearchScoringEngine.WeightedField(album.albumName, weight = 1.0, allowFuzzy = true),
                SearchScoringEngine.WeightedField(album.artistName, weight = 0.65, allowFuzzy = false)
            )
        }

        val artists = FuzzySearchHelper.rankItems(artistIndex, query) { artist ->
            listOf(SearchScoringEngine.WeightedField(artist.artistName, weight = 1.0, allowFuzzy = true))
        }

        val folders = FuzzySearchHelper.rankItems(folderIndex, query) { folder ->
            listOf(
                SearchScoringEngine.WeightedField(folder.folderName, weight = 1.0, allowFuzzy = true),
                SearchScoringEngine.WeightedField(folder.relativePath, weight = 0.55, allowFuzzy = false)
            )
        }

        val playlists = FuzzySearchHelper.rankItems(allPlaylists, query) { playlist ->
            listOf(SearchScoringEngine.WeightedField(playlist.name, weight = 1.0, allowFuzzy = true))
        }

        return GlobalSearchResults(
            songs = songs,
            albums = albums,
            artists = artists,
            folders = folders,
            playlists = playlists
        )
    }
}
