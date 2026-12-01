package com.yuka.musicplayer.ui.views.search

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yuka.musicplayer.model.Playlist
import com.yuka.musicplayer.model.ScannedMusicItem
import com.yuka.musicplayer.ui.components.glyphs.GlyphAlbum
import com.yuka.musicplayer.ui.components.glyphs.GlyphArtist
import com.yuka.musicplayer.ui.components.glyphs.GlyphChevronRight
import com.yuka.musicplayer.ui.components.glyphs.GlyphFolder
import com.yuka.musicplayer.ui.components.glyphs.GlyphPlaylists
import com.yuka.musicplayer.ui.components.LocalListScrollStateFlow
import com.yuka.musicplayer.ui.components.OtoGroupedCard
import com.yuka.musicplayer.ui.components.OtoSectionEyebrow
import com.yuka.musicplayer.ui.components.glyphs.TactileBox
import com.yuka.musicplayer.ui.components.TrackAlbumThumbnail
import com.yuka.musicplayer.ui.components.multiSelectDragSweep
import com.yuka.musicplayer.ui.components.rememberListScrollStateFlow
import com.yuka.musicplayer.ui.theme.LocalAccentColor
import com.yuka.musicplayer.ui.theme.ModernSansFont
import com.yuka.musicplayer.ui.theme.m3OnSurface
import com.yuka.musicplayer.ui.theme.m3OnSurfaceVariant
import com.yuka.musicplayer.ui.theme.m3SurfaceContainerHigh
import com.yuka.musicplayer.ui.theme.resolveGroupedPosition
import com.yuka.musicplayer.ui.views.library.LibraryTrackRow
import com.yuka.musicplayer.ui.views.library.rememberLibraryTrackRowPalette
import com.yuka.musicplayer.ui.views.library.resolveContiguousSelectionRole
import java.io.File

private const val MAX_PREVIEW_PER_CATEGORY = 5

@Composable
internal fun GlobalSearchResultsList(
    results: GlobalSearchResults,
    activeCategory: SearchCategoryTab,
    listState: LazyListState,
    currentPlayingPath: String?,
    playlistSet: Set<String>,
    onShowAllCategory: (SearchCategoryTab) -> Unit,
    onSelectTrack: (ScannedMusicItem) -> Unit,
    onTrackLongPressed: (File) -> Unit,
    onOpenAlbum: (AlbumSearchResult) -> Unit = {},
    onOpenArtist: (ArtistSearchResult) -> Unit,
    onOpenFolder: (FolderSearchResult) -> Unit,
    onOpenPlaylist: (Playlist) -> Unit,
    isSelectionMode: Boolean = false,
    selectedFilePaths: Set<String> = emptySet(),
    selectionModeProgress: Float = if (isSelectionMode) 1f else 0f,
    onToggleTrackSelection: (String) -> Unit = {},
    onSelectedFilePathsChange: (Set<String>) -> Unit = {}
) {
    val accent = LocalAccentColor.current
    val rowPalette = rememberLibraryTrackRowPalette()
    val showAllMode = activeCategory == SearchCategoryTab.ALL

    val songsToShow = when (activeCategory) {
        SearchCategoryTab.ALL -> results.songs.take(MAX_PREVIEW_PER_CATEGORY)
        SearchCategoryTab.SONGS -> results.songs
        else -> emptyList()
    }
    val albumsToShow = when (activeCategory) {
        SearchCategoryTab.ALL -> results.albums.take(MAX_PREVIEW_PER_CATEGORY)
        SearchCategoryTab.ALBUMS -> results.albums
        else -> emptyList()
    }
    val artistsToShow = when (activeCategory) {
        SearchCategoryTab.ALL -> results.artists.take(MAX_PREVIEW_PER_CATEGORY)
        SearchCategoryTab.ARTISTS -> results.artists
        else -> emptyList()
    }
    val foldersToShow = when (activeCategory) {
        SearchCategoryTab.ALL -> results.folders.take(MAX_PREVIEW_PER_CATEGORY)
        SearchCategoryTab.FOLDERS -> results.folders
        else -> emptyList()
    }
    val playlistsToShow = when (activeCategory) {
        SearchCategoryTab.ALL -> results.playlists.take(MAX_PREVIEW_PER_CATEGORY)
        SearchCategoryTab.PLAYLISTS -> results.playlists
        else -> emptyList()
    }
    val songPathsToShow = androidx.compose.runtime.remember(songsToShow) {
        songsToShow.filter { it.isSupported }.map { it.filePath }
    }

    val listScrollFlow = rememberListScrollStateFlow(listState)
    CompositionLocalProvider(LocalListScrollStateFlow provides listScrollFlow) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .multiSelectDragSweep(
                    enabled = isSelectionMode,
                    listState = listState,
                    selectablePaths = songPathsToShow,
                    selectedPaths = selectedFilePaths,
                    itemKeyToPath = { key ->
                        (key as? String)?.takeIf { it.startsWith("song_") }?.removePrefix("song_")
                    },
                    onSelectedPathsChange = onSelectedFilePathsChange
                ),
            contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 4.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            if (songsToShow.isNotEmpty()) {
                item(key = "header_songs", contentType = "search_section_header") {
                    SearchSectionHeader(
                        title = "SONGS (${results.songs.size})",
                        showViewAll = showAllMode && results.songs.size > MAX_PREVIEW_PER_CATEGORY,
                        onViewAll = { onShowAllCategory(SearchCategoryTab.SONGS) }
                    )
                }
                itemsIndexed(
                    items = songsToShow,
                    key = { _, it -> "song_${it.filePath}" },
                    contentType = { _, _ -> "search_song_row" }
                ) { index, item ->
                    val path = item.filePath
                    val isSelected = selectedFilePaths.contains(path)
                    val prevSelected = selectionModeProgress > 0.001f && index > 0 && selectedFilePaths.contains(songsToShow[index - 1].filePath)
                    val nextSelected = selectionModeProgress > 0.001f && index < songsToShow.lastIndex && selectedFilePaths.contains(songsToShow[index + 1].filePath)
                    LibraryTrackRow(
                        item = item,
                        isPlaying = path == currentPlayingPath,
                        isSelected = isSelected,
                        isSelectionMode = isSelectionMode,
                        selectionModeProgress = selectionModeProgress,
                        selectionRole = resolveContiguousSelectionRole(isSelected, prevSelected, nextSelected),
                        inPlaylist = playlistSet.contains(path),
                        palette = rowPalette,
                        onClick = {
                            if (isSelectionMode) onToggleTrackSelection(path) else onSelectTrack(item)
                        },
                        onLongClick = {
                            if (isSelectionMode) onToggleTrackSelection(path) else onTrackLongPressed(item.file)
                        },
                        onMenuClick = { onTrackLongPressed(item.file) }
                    )
                }
            }

            if (albumsToShow.isNotEmpty()) {
                item(key = "header_albums", contentType = "search_section_header") {
                    SearchSectionHeader(
                        title = "ALBUMS (${results.albums.size})",
                        showViewAll = showAllMode && results.albums.size > MAX_PREVIEW_PER_CATEGORY,
                        onViewAll = { onShowAllCategory(SearchCategoryTab.ALBUMS) }
                    )
                }
                itemsIndexed(
                    items = albumsToShow,
                    key = { _, album -> "album_${album.albumKey}" },
                    contentType = { _, _ -> "search_album_row" }
                ) { index, album ->
                    OtoGroupedCard(
                        position = resolveGroupedPosition(index, albumsToShow.size),
                        onClick = { onOpenAlbum(album) }
                    ) {
                        SearchCollectionRow(
                            title = album.albumName,
                            subtitle = "${album.artistName} • ${album.trackCount} ${if (album.trackCount == 1) "song" else "songs"}",
                            coverPath = album.coverTrackPath,
                            circularThumb = false,
                            fallbackIcon = { GlyphAlbum(color = accent, modifier = Modifier.size(20.dp), filled = true) }
                        )
                    }
                }
            }

            if (artistsToShow.isNotEmpty()) {
                item(key = "header_artists", contentType = "search_section_header") {
                    SearchSectionHeader(
                        title = "ARTISTS (${results.artists.size})",
                        showViewAll = showAllMode && results.artists.size > MAX_PREVIEW_PER_CATEGORY,
                        onViewAll = { onShowAllCategory(SearchCategoryTab.ARTISTS) }
                    )
                }
                itemsIndexed(
                    items = artistsToShow,
                    key = { _, artist -> "artist_${artist.artistName}" },
                    contentType = { _, _ -> "search_artist_row" }
                ) { index, artist ->
                    OtoGroupedCard(
                        position = resolveGroupedPosition(index, artistsToShow.size),
                        onClick = { onOpenArtist(artist) }
                    ) {
                        SearchCollectionRow(
                            title = artist.artistName,
                            subtitle = "${artist.trackCount} ${if (artist.trackCount == 1) "song" else "songs"} • ${artist.albumCount} ${if (artist.albumCount == 1) "album" else "albums"}",
                            coverPath = artist.coverTrackPath,
                            circularThumb = true,
                            fallbackIcon = { GlyphArtist(color = accent, modifier = Modifier.size(20.dp), filled = true) }
                        )
                    }
                }
            }

            if (foldersToShow.isNotEmpty()) {
                item(key = "header_folders", contentType = "search_section_header") {
                    SearchSectionHeader(
                        title = "FOLDERS (${results.folders.size})",
                        showViewAll = showAllMode && results.folders.size > MAX_PREVIEW_PER_CATEGORY,
                        onViewAll = { onShowAllCategory(SearchCategoryTab.FOLDERS) }
                    )
                }
                itemsIndexed(
                    items = foldersToShow,
                    key = { _, folder -> "folder_${folder.folderPath}" },
                    contentType = { _, _ -> "search_folder_row" }
                ) { index, folder ->
                    OtoGroupedCard(
                        position = resolveGroupedPosition(index, foldersToShow.size),
                        onClick = { onOpenFolder(folder) }
                    ) {
                        SearchCollectionRow(
                            title = folder.folderName,
                            subtitle = "${folder.relativePath} • ${folder.trackCount} ${if (folder.trackCount == 1) "song" else "songs"}",
                            coverPath = folder.coverTrackPath,
                            circularThumb = false,
                            fallbackIcon = { GlyphFolder(color = accent, modifier = Modifier.size(20.dp), filled = true) }
                        )
                    }
                }
            }

            if (playlistsToShow.isNotEmpty()) {
                item(key = "header_playlists", contentType = "search_section_header") {
                    SearchSectionHeader(
                        title = "PLAYLISTS (${results.playlists.size})",
                        showViewAll = showAllMode && results.playlists.size > MAX_PREVIEW_PER_CATEGORY,
                        onViewAll = { onShowAllCategory(SearchCategoryTab.PLAYLISTS) }
                    )
                }
                itemsIndexed(
                    items = playlistsToShow,
                    key = { _, playlist -> "playlist_${playlist.id}" },
                    contentType = { _, _ -> "search_playlist_row" }
                ) { index, playlist ->
                    OtoGroupedCard(
                        position = resolveGroupedPosition(index, playlistsToShow.size),
                        onClick = { onOpenPlaylist(playlist) }
                    ) {
                        SearchCollectionRow(
                            title = playlist.name,
                            subtitle = "${playlist.trackPaths.size} ${if (playlist.trackPaths.size == 1) "song" else "songs"}",
                            coverPath = playlist.trackPaths.firstOrNull() ?: "",
                            circularThumb = false,
                            fallbackIcon = { GlyphPlaylists(color = accent, modifier = Modifier.size(20.dp)) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchSectionHeader(
    title: String,
    showViewAll: Boolean,
    onViewAll: () -> Unit
) {
    val accent = LocalAccentColor.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 4.dp, end = 4.dp, top = 12.dp, bottom = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        OtoSectionEyebrow(text = title)
        if (showViewAll) {
            TactileBox(
                onClick = onViewAll,
                pressedScale = 0.94f,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(accent.copy(alpha = 0.14f))
            ) {
                Text(
                    text = "See all",
                    color = accent,
                    fontFamily = ModernSansFont,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 11.sp
                )
            }
        }
    }
}

@Composable
private fun SearchCollectionRow(
    title: String,
    subtitle: String,
    coverPath: String,
    circularThumb: Boolean,
    fallbackIcon: @Composable () -> Unit
) {
    val accent = LocalAccentColor.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        TrackAlbumThumbnail(
            filePath = coverPath,
            isCurrentTrack = false,
            modifier = Modifier.size(44.dp),
            cornerRadius = if (circularThumb) 22.dp else 11.dp,
            containerColor = accent.copy(alpha = 0.14f)
        ) {
            fallbackIcon()
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = m3OnSurface(),
                fontFamily = ModernSansFont,
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                color = m3OnSurfaceVariant(),
                fontFamily = ModernSansFont,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        GlyphChevronRight(
            color = m3OnSurfaceVariant().copy(alpha = 0.6f),
            modifier = Modifier.size(16.dp)
        )
    }
}
