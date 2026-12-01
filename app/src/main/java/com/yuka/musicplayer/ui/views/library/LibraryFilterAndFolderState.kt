package com.yuka.musicplayer.ui.views.library

import com.yuka.musicplayer.model.ScannedMusicItem
import com.yuka.musicplayer.util.scanner.FolderBrowserSliceBuilder
import com.yuka.musicplayer.util.FuzzySearchHelper
import com.yuka.musicplayer.util.SearchScoringEngine
import com.yuka.musicplayer.model.MusicFolderNode
import java.io.File

/**
 * Pure filtering, ranking, facet aggregation, and folder hierarchy navigation helpers for LibraryView.
 */
internal object LibraryFilterAndFolderState {

    fun filterAndRankAllSongs(
        scannedItems: List<ScannedMusicItem>,
        searchQuery: String,
        filterArtist: String?,
        filterGenre: String?,
        filterAlbum: String?,
        filterYear: String?,
        filterFormat: String?
    ): List<ScannedMusicItem> {
        val hasCategoryFilter = filterArtist != null ||
            filterGenre != null ||
            filterAlbum != null ||
            filterYear != null ||
            filterFormat != null

        val categoryFiltered = if (!hasCategoryFilter) {
            scannedItems
        } else {
            scannedItems.filter { item ->
                if (filterArtist != null && item.artist.ifBlank { "Unknown Artist" } != filterArtist) return@filter false
                if (filterGenre != null && item.genre.ifBlank { "Unknown Genre" } != filterGenre) return@filter false
                if (filterAlbum != null && item.album.ifBlank { "Unknown Album" } != filterAlbum) return@filter false
                val itemYear = if (item.year > 0) item.year.toString() else "Unknown Year"
                if (filterYear != null && itemYear != filterYear) return@filter false
                if (filterFormat != null && item.formatLabel != filterFormat) return@filter false
                true
            }
        }
        return if (searchQuery.isBlank()) {
            categoryFiltered
        } else {
            FuzzySearchHelper.rankTracks(categoryFiltered, searchQuery)
        }
    }

    fun isInsideSubfolder(rootDir: File, currentDir: File): Boolean {
        val rootPath = FolderBrowserSliceBuilder.normalizeFolderPath(rootDir.path)
        val curPath = FolderBrowserSliceBuilder.normalizeFolderPath(currentDir.path)
        val rootPrefix = if (rootPath == "/") "/" else "$rootPath/"
        return curPath != rootPath && curPath.startsWith(rootPrefix)
    }

    fun buildBreadcrumbs(rootDir: File, currentDir: File): List<File> {
        val rootPath = FolderBrowserSliceBuilder.normalizeFolderPath(rootDir.path)
        val curPath = FolderBrowserSliceBuilder.normalizeFolderPath(currentDir.path)
        val rootPrefix = if (rootPath == "/") "/" else "$rootPath/"
        val rootFile = File(rootPath)
        if (curPath == rootPath || !curPath.startsWith(rootPrefix)) {
            return listOf(rootFile)
        }
        val relSegments = curPath.substring(rootPrefix.length).split('/').filter { it.isNotEmpty() }
        val list = ArrayList<File>(relSegments.size + 1)
        list.add(rootFile)
        var runningPath = rootPath
        for (seg in relSegments) {
            runningPath = if (runningPath == "/") "/$seg" else "$runningPath/$seg"
            list.add(File(runningPath))
        }
        return list
    }

    fun resolveParentOrRoot(rootDir: File, currentDir: File): File {
        val rootPath = FolderBrowserSliceBuilder.normalizeFolderPath(rootDir.path)
        val curPath = FolderBrowserSliceBuilder.normalizeFolderPath(currentDir.path)
        val rootPrefix = if (rootPath == "/") "/" else "$rootPath/"
        val parent = File(curPath).parentFile
        val parentPath = parent?.path?.let { FolderBrowserSliceBuilder.normalizeFolderPath(it) } ?: ""
        return if (parent != null && (parentPath == rootPath || parentPath.startsWith(rootPrefix))) {
            parent
        } else {
            rootDir
        }
    }

    fun filterSubfolders(nodes: List<MusicFolderNode>, searchQuery: String): List<MusicFolderNode> {
        if (searchQuery.isBlank()) return nodes
        return FuzzySearchHelper.rankItems(nodes, searchQuery) { node ->
            listOf(SearchScoringEngine.WeightedField(node.name, weight = 1.0, allowFuzzy = true))
        }
    }

    fun computeFilterFacetCounts(
        scannedItems: List<ScannedMusicItem>,
        category: String
    ): List<Pair<String, Int>> {
        return when (category) {
            "Artist" -> scannedItems
                .map { it.artist.ifBlank { "Unknown Artist" } }
                .groupingBy { it }
                .eachCount()
                .toList()
                .sortedByDescending { it.second }
            "Genre" -> scannedItems
                .map { it.genre.ifBlank { "Unknown Genre" } }
                .groupingBy { it }
                .eachCount()
                .toList()
                .sortedByDescending { it.second }
            "Album" -> scannedItems
                .map { it.album.ifBlank { "Unknown Album" } }
                .groupingBy { it }
                .eachCount()
                .toList()
                .sortedByDescending { it.second }
            "Year" -> scannedItems
                .map { if (it.year > 0) it.year.toString() else "Unknown Year" }
                .groupingBy { it }
                .eachCount()
                .toList()
                .sortedByDescending { it.first }
            "Format" -> scannedItems
                .groupingBy { it.formatLabel }
                .eachCount()
                .toList()
                .sortedByDescending { it.second }
            else -> emptyList()
        }
    }
}
