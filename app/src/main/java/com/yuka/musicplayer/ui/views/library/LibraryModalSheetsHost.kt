package com.yuka.musicplayer.ui.views.library

import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.yuka.musicplayer.model.FolderSortField
import com.yuka.musicplayer.model.LibraryTabMode
import com.yuka.musicplayer.model.ScannedMusicItem
import com.yuka.musicplayer.model.SortField
import com.yuka.musicplayer.model.SortOrder
import com.yuka.musicplayer.ui.dialogs.FilterSelectionModalSheet
import com.yuka.musicplayer.ui.dialogs.FolderSortModalSheet
import com.yuka.musicplayer.ui.dialogs.LibrarySortModalSheet

/**
 * Mounts only modal bottom sheets belonging to the active Library tab (All Songs vs Folders).
 */
@Composable
internal fun LibraryModalSheetsHost(
    selectedTab: LibraryTabMode,
    scannedItems: List<ScannedMusicItem>,
    showSortModal: Boolean,
    sortField: SortField,
    sortOrder: SortOrder,
    activeFilterCategory: String?,
    filterArtist: String?,
    filterGenre: String?,
    filterAlbum: String?,
    filterYear: String?,
    filterFormat: String?,
    showFolderSortModal: Boolean,
    folderSortField: FolderSortField,
    folderSortOrder: SortOrder,
    onDismissSortModal: () -> Unit,
    onApplySort: (SortField, SortOrder) -> Unit,
    onDismissFilterCategory: () -> Unit,
    onSelectFilterOption: (category: String, value: String?) -> Unit,
    onDismissFolderSortModal: () -> Unit,
    onApplyFolderSort: (FolderSortField, SortOrder) -> Unit
) {
    if (selectedTab == LibraryTabMode.ALL_SONGS) {
        LibrarySortModalSheet(
            visible = showSortModal,
            currentField = sortField,
            currentOrder = sortOrder,
            onDismissRequest = onDismissSortModal,
            onApplySort = onApplySort
        )

        var lastFilterCategory by remember { mutableStateOf("Artist") }
        SideEffect {
            if (activeFilterCategory != null) {
                lastFilterCategory = activeFilterCategory
            }
        }
        val cat = activeFilterCategory ?: lastFilterCategory
        val isFilterOpen = activeFilterCategory != null
        val options = remember(scannedItems, cat, isFilterOpen) {
            if (!isFilterOpen) emptyList()
            else LibraryFilterAndFolderState.computeFilterFacetCounts(scannedItems, cat)
        }
        val currentVal = when (cat) {
            "Artist" -> filterArtist
            "Genre" -> filterGenre
            "Album" -> filterAlbum
            "Year" -> filterYear
            "Format" -> filterFormat
            else -> null
        }
        FilterSelectionModalSheet(
            visible = isFilterOpen,
            title = cat,
            options = options,
            selectedValue = currentVal,
            onDismissRequest = onDismissFilterCategory,
            onSelectOption = { selected -> onSelectFilterOption(cat, selected) }
        )
    } else {
        FolderSortModalSheet(
            visible = showFolderSortModal,
            currentField = folderSortField,
            currentOrder = folderSortOrder,
            onDismissRequest = onDismissFolderSortModal,
            onApplySort = onApplyFolderSort
        )
    }
}
