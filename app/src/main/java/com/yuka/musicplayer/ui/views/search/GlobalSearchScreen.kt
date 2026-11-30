package com.yuka.musicplayer.ui.views.search

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yuka.musicplayer.model.Playlist
import com.yuka.musicplayer.model.ScannedMusicItem
import com.yuka.musicplayer.ui.app.rememberIsKeyboardOpen
import com.yuka.musicplayer.ui.components.ClearFocusWhenImeClosesEffect
import com.yuka.musicplayer.ui.components.GlyphArrowBack
import com.yuka.musicplayer.ui.components.LocalListScrollStateFlow
import com.yuka.musicplayer.ui.components.rememberListScrollStateFlow
import com.yuka.musicplayer.ui.components.GlyphArtist
import com.yuka.musicplayer.ui.components.GlyphChevronRight
import com.yuka.musicplayer.ui.components.GlyphClose
import com.yuka.musicplayer.ui.components.GlyphFolder
import com.yuka.musicplayer.ui.components.GlyphPlaylists
import com.yuka.musicplayer.ui.components.GlyphSearch
import com.yuka.musicplayer.ui.components.OtoGroupedCard
import com.yuka.musicplayer.ui.components.OtoSectionEyebrow
import com.yuka.musicplayer.ui.components.TactileBox
import com.yuka.musicplayer.ui.components.dismissFocusOnOutsideTap
import com.yuka.musicplayer.ui.components.trackFocusBounds
import com.yuka.musicplayer.ui.theme.LocalAccentColor
import com.yuka.musicplayer.ui.theme.ModernSansFont
import com.yuka.musicplayer.ui.theme.OtoBodyFont
import com.yuka.musicplayer.ui.theme.OtoDisplayFont
import com.yuka.musicplayer.ui.theme.OtoMotion
import com.yuka.musicplayer.ui.theme.m3GlassBorder
import com.yuka.musicplayer.ui.theme.m3OnSurface
import com.yuka.musicplayer.ui.theme.m3OnSurfaceVariant
import com.yuka.musicplayer.ui.theme.m3SubtleFill
import com.yuka.musicplayer.ui.theme.m3SurfaceBase
import com.yuka.musicplayer.ui.theme.m3SurfaceContainerHigh
import com.yuka.musicplayer.ui.theme.m3SurfaceContainerLow
import com.yuka.musicplayer.ui.theme.otoInputTextStyle
import com.yuka.musicplayer.ui.theme.resolveGroupedPosition
import com.yuka.musicplayer.ui.theme.resolveOnAccentColor
import com.yuka.musicplayer.ui.views.LibraryTrackRow
import com.yuka.musicplayer.ui.views.rememberLibraryTrackRowPalette
import com.yuka.musicplayer.util.TrackAlbumThumbnail
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import java.io.File

private const val MAX_PREVIEW_PER_CATEGORY = 5

@Composable
fun GlobalSearchScreen(
    scannedItems: List<ScannedMusicItem>,
    playlists: List<Playlist>,
    rootDirectoryPath: String,
    currentPlayingPath: String?,
    playlistSet: Set<String>,
    onSelectTrack: (ScannedMusicItem) -> Unit,
    onPlayTracks: (List<ScannedMusicItem>, Boolean) -> Unit,
    onOpenPlaylist: (Playlist) -> Unit,
    onTrackLongPressed: (File) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = LocalAccentColor.current
    val onAccent = resolveOnAccentColor(accent)
    val focusManager = LocalFocusManager.current
    val focusRequester = remember { FocusRequester() }
    val isImeVisible = rememberIsKeyboardOpen()

    var query by remember { mutableStateOf("") }
    var activeCategory by remember { mutableStateOf(SearchCategoryTab.ALL) }
    var drilldownTarget by remember { mutableStateOf<SearchDrilldownTarget?>(null) }
    var hasInputFocus by remember { mutableStateOf(false) }
    var searchBarBounds by remember { mutableStateOf<Rect?>(null) }

    val artistIndex = remember(scannedItems) { GlobalSearchEngine.buildArtistIndex(scannedItems) }
    val folderIndex = remember(scannedItems, rootDirectoryPath) {
        GlobalSearchEngine.buildFolderIndex(scannedItems, rootDirectoryPath)
    }
    val results = remember(query, activeCategory, scannedItems, artistIndex, folderIndex, playlists) {
        GlobalSearchEngine.search(
            query = query,
            activeCategory = activeCategory,
            allTracks = scannedItems,
            artistIndex = artistIndex,
            folderIndex = folderIndex,
            allPlaylists = playlists
        )
    }

    val resultsListState = rememberLazyListState()

    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(180)
        runCatching { focusRequester.requestFocus() }
    }

    LaunchedEffect(resultsListState) {
        snapshotFlow { resultsListState.isScrollInProgress }
            .distinctUntilChanged()
            .filter { it }
            .collect { focusManager.clearFocus() }
    }

    ClearFocusWhenImeClosesEffect(
        isImeVisible = isImeVisible,
        focusManager = focusManager
    )

    fun handleNavigateBack() {
        when (GlobalSearchEngine.resolveBackAction(hasActiveInputFocus = hasInputFocus && isImeVisible, hasDrilldown = drilldownTarget != null)) {
            SearchBackAction.CLEAR_FOCUS -> focusManager.clearFocus(force = true)
            SearchBackAction.CLOSE_DRILLDOWN -> drilldownTarget = null
            SearchBackAction.CLOSE_SEARCH -> {
                focusManager.clearFocus(force = true)
                onClose()
            }
        }
    }

    BackHandler(enabled = true) {
        handleNavigateBack()
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(m3SurfaceBase().copy(alpha = 1f))
            .dismissFocusOnOutsideTap(
                focusManager = focusManager,
                activeInputBoundsProvider = { searchBarBounds }
            )
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
    ) {
        // Floating-style Oto Music Search Bar Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp)
                .trackFocusBounds { bounds -> searchBarBounds = bounds }
                .height(48.dp)
                .clip(RoundedCornerShape(50))
                .background(m3SurfaceContainerHigh())
                .border(1.dp, m3GlassBorder(), RoundedCornerShape(50))
                .padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TactileBox(
                onClick = {
                    if (drilldownTarget != null) {
                        drilldownTarget = null
                    } else {
                        focusManager.clearFocus(force = true)
                        onClose()
                    }
                },
                pressedScale = 0.88f,
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
            ) {
                GlyphArrowBack(color = m3OnSurface(), modifier = Modifier.size(18.dp))
            }

            Spacer(modifier = Modifier.width(6.dp))

            Box(modifier = Modifier.weight(1f)) {
                if (query.isEmpty()) {
                    Text(
                        text = "Search for songs, artist, folder, or playlist",
                        color = m3OnSurfaceVariant().copy(alpha = 0.68f),
                        fontFamily = OtoBodyFont,
                        fontSize = 13.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = { next ->
                        query = next
                        if (drilldownTarget != null) {
                            drilldownTarget = null
                        }
                    },
                    singleLine = true,
                    textStyle = otoInputTextStyle(
                        color = m3OnSurface(),
                        fontFamily = OtoBodyFont,
                        fontSize = 14.sp
                    ),
                    cursorBrush = SolidColor(accent),
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focusRequester)
                        .onFocusChanged { hasInputFocus = it.isFocused }
                )
            }

            if (query.isNotEmpty()) {
                TactileBox(
                    onClick = {
                        query = ""
                        drilldownTarget = null
                        runCatching { focusRequester.requestFocus() }
                    },
                    pressedScale = 0.85f,
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                ) {
                    GlyphClose(color = m3OnSurfaceVariant(), modifier = Modifier.size(16.dp))
                }
            }
        }

        // Category Filter Pills (All | Songs | Artists | Folders | Playlists)
        AnimatedVisibility(
            visible = drilldownTarget == null,
            enter = fadeIn(tween(OtoMotion.OverlayEnterMs, easing = OtoMotion.EmphasizedDecelerate)),
            exit = fadeOut(tween(OtoMotion.OverlayExitMs, easing = OtoMotion.EmphasizedAccelerate))
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SearchCategoryTab.entries.forEach { tab ->
                        val selected = activeCategory == tab
                        val countSuffix = if (query.isBlank() || tab == SearchCategoryTab.ALL) {
                            ""
                        } else {
                            val c = when (tab) {
                                SearchCategoryTab.SONGS -> results.songs.size
                                SearchCategoryTab.ARTISTS -> results.artists.size
                                SearchCategoryTab.FOLDERS -> results.folders.size
                                SearchCategoryTab.PLAYLISTS -> results.playlists.size
                                SearchCategoryTab.ALL -> results.totalCount
                            }
                            if (c > 0) " ($c)" else ""
                        }
                        TactileBox(
                            onClick = {
                                activeCategory = tab
                                focusManager.clearFocus()
                            },
                            pressedScale = 0.94f,
                            modifier = Modifier
                                .height(34.dp)
                                .clip(RoundedCornerShape(50))
                                .background(if (selected) accent else m3SurfaceContainerLow())
                                .border(
                                    width = 1.dp,
                                    color = if (selected) accent else m3SubtleFill(0.14f),
                                    shape = RoundedCornerShape(50)
                                )
                                .padding(horizontal = 14.dp)
                        ) {
                            Text(
                                text = "${tab.label}$countSuffix",
                                color = if (selected) onAccent else m3OnSurfaceVariant(),
                                fontFamily = ModernSansFont,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                fontSize = 12.5.sp
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
            }
        }

        AnimatedContent(
            targetState = drilldownTarget,
            transitionSpec = {
                OtoMotion.drilldownTransition(forward = targetState != null)
            },
            label = "globalSearchDrilldownTransition",
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) { target ->
            if (target != null) {
                GlobalSearchDrilldownContent(
                    target = target,
                    currentPlayingPath = currentPlayingPath,
                    playlistSet = playlistSet,
                    onPlayTracks = onPlayTracks,
                    onSelectTrack = onSelectTrack,
                    onTrackLongPressed = onTrackLongPressed
                )
            } else if (query.isBlank()) {
                GlobalSearchPromptState(
                    songCount = scannedItems.size,
                    artistCount = artistIndex.size,
                    folderCount = folderIndex.size,
                    playlistCount = playlists.size
                )
            } else if (results.isEmpty) {
                GlobalSearchNoResultsState(query = query)
            } else {
                GlobalSearchResultsList(
                    results = results,
                    activeCategory = activeCategory,
                    listState = resultsListState,
                    currentPlayingPath = currentPlayingPath,
                    playlistSet = playlistSet,
                    onShowAllCategory = { tab ->
                        activeCategory = tab
                        focusManager.clearFocus()
                    },
                    onSelectTrack = onSelectTrack,
                    onTrackLongPressed = onTrackLongPressed,
                    onOpenArtist = { artist ->
                        focusManager.clearFocus()
                        drilldownTarget = SearchDrilldownTarget.Artist(artist)
                    },
                    onOpenFolder = { folder ->
                        focusManager.clearFocus()
                        drilldownTarget = SearchDrilldownTarget.Folder(folder)
                    },
                    onOpenPlaylist = { playlist ->
                        focusManager.clearFocus()
                        onOpenPlaylist(playlist)
                    }
                )
            }
        }
    }
}

@Composable
private fun GlobalSearchPromptState(
    songCount: Int,
    artistCount: Int,
    folderCount: Int,
    playlistCount: Int
) {
    val accent = LocalAccentColor.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 32.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                GlyphSearch(color = accent, modifier = Modifier.size(24.dp))
            }
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = "Search your library",
                color = m3OnSurface(),
                fontFamily = OtoDisplayFont,
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "$songCount songs • $artistCount artists • $folderCount folders • $playlistCount playlists",
                color = m3OnSurfaceVariant(),
                fontFamily = ModernSansFont,
                fontSize = 12.5.sp
            )
        }
    }
}

@Composable
private fun GlobalSearchNoResultsState(query: String) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 32.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            GlyphSearch(color = m3OnSurfaceVariant().copy(alpha = 0.45f), modifier = Modifier.size(40.dp))
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = "No results for \"$query\"",
                color = m3OnSurface(),
                fontFamily = OtoDisplayFont,
                fontWeight = FontWeight.SemiBold,
                fontSize = 16.sp
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Try a different song title, artist, folder, or playlist name.",
                color = m3OnSurfaceVariant(),
                fontFamily = ModernSansFont,
                fontSize = 12.5.sp
            )
        }
    }
}

@Composable
private fun GlobalSearchResultsList(
    results: GlobalSearchResults,
    activeCategory: SearchCategoryTab,
    listState: androidx.compose.foundation.lazy.LazyListState,
    currentPlayingPath: String?,
    playlistSet: Set<String>,
    onShowAllCategory: (SearchCategoryTab) -> Unit,
    onSelectTrack: (ScannedMusicItem) -> Unit,
    onTrackLongPressed: (File) -> Unit,
    onOpenArtist: (ArtistSearchResult) -> Unit,
    onOpenFolder: (FolderSearchResult) -> Unit,
    onOpenPlaylist: (Playlist) -> Unit
) {
    val accent = LocalAccentColor.current
    val rowPalette = rememberLibraryTrackRowPalette()
    val showAllMode = activeCategory == SearchCategoryTab.ALL

    val songsToShow = if (showAllMode) results.songs.take(MAX_PREVIEW_PER_CATEGORY) else results.songs
    val artistsToShow = if (showAllMode) results.artists.take(MAX_PREVIEW_PER_CATEGORY) else results.artists
    val foldersToShow = if (showAllMode) results.folders.take(MAX_PREVIEW_PER_CATEGORY) else results.folders
    val playlistsToShow = if (showAllMode) results.playlists.take(MAX_PREVIEW_PER_CATEGORY) else results.playlists

    val listScrollFlow = rememberListScrollStateFlow(listState)
    CompositionLocalProvider(LocalListScrollStateFlow provides listScrollFlow) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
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
            items(
                items = songsToShow,
                key = { "song_${it.filePath}" },
                contentType = { "search_song_row" }
            ) { item ->
                LibraryTrackRow(
                    item = item,
                    isPlaying = item.filePath == currentPlayingPath,
                    isSelected = false,
                    isSelectionMode = false,
                    inPlaylist = playlistSet.contains(item.filePath),
                    palette = rowPalette,
                    onClick = { onSelectTrack(item) },
                    onLongClick = { onTrackLongPressed(item.file) },
                    onMenuClick = { onTrackLongPressed(item.file) }
                )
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
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(accent.copy(alpha = 0.14f))
                    .padding(horizontal = 10.dp, vertical = 4.dp)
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
            currentTrackArt = null,
            modifier = Modifier.size(44.dp),
            cornerRadius = if (circularThumb) 22.dp else 11.dp,
            containerColor = m3SurfaceContainerHigh()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(accent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                fallbackIcon()
            }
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
