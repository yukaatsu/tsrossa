package com.yuka.musicplayer.ui.views.search

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yuka.musicplayer.model.LibraryCatalogProjection
import com.yuka.musicplayer.model.Playlist
import com.yuka.musicplayer.model.ScannedMusicItem
import com.yuka.musicplayer.model.buildLibraryCatalogProjection
import com.yuka.musicplayer.ui.app.rememberIsKeyboardOpen
import com.yuka.musicplayer.ui.components.nav.ClearFocusWhenImeClosesEffect
import com.yuka.musicplayer.ui.components.glyphs.GlyphArrowBack
import com.yuka.musicplayer.ui.components.glyphs.GlyphClose
import com.yuka.musicplayer.ui.components.glyphs.GlyphDelete
import com.yuka.musicplayer.ui.components.glyphs.GlyphPlaylists
import com.yuka.musicplayer.ui.components.OtoSearchBarPill
import com.yuka.musicplayer.ui.components.glyphs.TactileBox
import com.yuka.musicplayer.ui.components.nav.dismissFocusOnOutsideTap
import com.yuka.musicplayer.ui.theme.OtoDisplayFont
import com.yuka.musicplayer.ui.components.nav.trackFocusBounds
import com.yuka.musicplayer.ui.theme.LocalAccentColor
import com.yuka.musicplayer.ui.theme.ModernSansFont
import com.yuka.musicplayer.ui.theme.OtoBodyFont
import com.yuka.musicplayer.ui.theme.OtoMotion
import com.yuka.musicplayer.ui.theme.m3GlassBorder
import com.yuka.musicplayer.ui.theme.m3OnSurface
import com.yuka.musicplayer.ui.theme.m3OnSurfaceVariant
import com.yuka.musicplayer.ui.theme.m3SubtleFill
import com.yuka.musicplayer.ui.theme.m3SurfaceBase
import com.yuka.musicplayer.ui.theme.m3SurfaceContainerHigh
import com.yuka.musicplayer.ui.theme.m3SurfaceContainerLow
import com.yuka.musicplayer.ui.theme.resolveOnAccentColor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun GlobalSearchScreen(
    scannedItems: List<ScannedMusicItem>,
    catalogProjection: LibraryCatalogProjection = LibraryCatalogProjection.EMPTY,
    playlists: List<Playlist>,
    rootDirectoryPath: String,
    currentPlayingPath: String?,
    playlistSet: Set<String>,
    onSelectTrack: (ScannedMusicItem) -> Unit,
    onPlayTracks: (List<ScannedMusicItem>, Boolean) -> Unit,
    onOpenPlaylist: (Playlist) -> Unit,
    onOpenAlbumsRoot: () -> Unit = {},
    onOpenArtistsRoot: () -> Unit = {},
    onOpenAlbumPage: (String) -> Unit = {},
    onOpenArtistPage: (String) -> Unit = {},
    onTrackLongPressed: (File) -> Unit,
    isSelectionMode: Boolean = false,
    selectedFilePaths: Set<String> = emptySet(),
    onToggleTrackSelection: (String) -> Unit = {},
    onSelectedFilePathsChange: (Set<String>) -> Unit = {},
    onCloseSelection: () -> Unit = {},
    onBulkAddToPlaylist: (List<File>) -> Unit = {},
    onBulkDelete: (List<File>) -> Unit = {},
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

    val effectiveCatalog by produceState(
        initialValue = catalogProjection,
        catalogProjection,
        scannedItems
    ) {
        value = if (
            catalogProjection.artists.isNotEmpty() ||
            catalogProjection.albums.isNotEmpty() ||
            scannedItems.isEmpty()
        ) {
            catalogProjection
        } else {
            withContext(Dispatchers.Default) {
                buildLibraryCatalogProjection(scannedItems)
            }
        }
    }
    val artistIndex = remember(effectiveCatalog) {
        GlobalSearchEngine.artistResultsFromCatalog(effectiveCatalog)
    }
    val albumIndex = remember(effectiveCatalog) {
        GlobalSearchEngine.albumResultsFromCatalog(effectiveCatalog)
    }
    val folderIndex by produceState(initialValue = emptyList<FolderSearchResult>(), scannedItems, rootDirectoryPath) {
        value = withContext(Dispatchers.Default) {
            GlobalSearchEngine.buildFolderIndex(scannedItems, rootDirectoryPath)
        }
    }
    val results by produceState(
        initialValue = GlobalSearchResults(),
        query,
        scannedItems,
        albumIndex,
        artistIndex,
        folderIndex,
        playlists
    ) {
        if (query.isBlank()) {
            value = GlobalSearchResults()
        } else {
            value = withContext(Dispatchers.Default) {
                GlobalSearchEngine.search(
                    query = query,
                    allTracks = scannedItems,
                    albumIndex = albumIndex,
                    artistIndex = artistIndex,
                    folderIndex = folderIndex,
                    allPlaylists = playlists
                )
            }
        }
    }

    val resultsListState = rememberLazyListState()

    LaunchedEffect(Unit) {
        delay(180)
        runCatching { focusRequester.requestFocus() }
    }

    LaunchedEffect(resultsListState) {
        snapshotFlow { resultsListState.isScrollInProgress }
            .distinctUntilChanged()
            .filter { it }
            .collect { focusManager.clearFocus() }
    }

    LaunchedEffect(isSelectionMode) {
        if (isSelectionMode) {
            focusManager.clearFocus(force = true)
        }
    }

    val searchSelectionProgress by animateFloatAsState(
        targetValue = if (isSelectionMode) 1f else 0f,
        animationSpec = tween(
            durationMillis = if (isSelectionMode) OtoMotion.MicroEnterMs else OtoMotion.MicroExitMs,
            easing = if (isSelectionMode) OtoMotion.EmphasizedDecelerate else OtoMotion.EmphasizedAccelerate
        ),
        label = "searchSelectionModeProgress"
    )
    var retainedSelectedPaths by remember { mutableStateOf(emptySet<String>()) }
    if (isSelectionMode && selectedFilePaths.isNotEmpty()) {
        retainedSelectedPaths = selectedFilePaths
    } else if (!isSelectionMode && searchSelectionProgress <= 0.001f && retainedSelectedPaths.isNotEmpty()) {
        retainedSelectedPaths = emptySet()
    }
    val effectiveSelectedPaths = if (isSelectionMode) selectedFilePaths else retainedSelectedPaths
    var lastDisplayedCount by remember { mutableIntStateOf(0) }
    if (selectedFilePaths.isNotEmpty()) {
        lastDisplayedCount = selectedFilePaths.size
    }

    val visibleSongPaths = remember(drilldownTarget, results, activeCategory) {
        val t = drilldownTarget
        when (t) {
            is SearchDrilldownTarget.Folder -> t.folder.tracks.filter { it.isSupported }.map { it.filePath }
            null -> {
                val base = when (activeCategory) {
                    SearchCategoryTab.ALL -> results.songs.take(5)
                    SearchCategoryTab.SONGS -> results.songs
                    else -> emptyList()
                }
                base.filter { it.isSupported }.map { it.filePath }
            }
        }
    }
    val allVisibleSelected = visibleSongPaths.isNotEmpty() && visibleSongPaths.all { it in selectedFilePaths }

    ClearFocusWhenImeClosesEffect(
        isImeVisible = isImeVisible,
        focusManager = focusManager
    )

    BackHandler(enabled = true) {
        when (
            GlobalSearchEngine.resolveBackAction(
                isSelectionMode = isSelectionMode,
                hasActiveInputFocus = hasInputFocus && isImeVisible,
                hasDrilldown = drilldownTarget != null
            )
        ) {
            SearchBackAction.CLEAR_SELECTION -> onCloseSelection()
            SearchBackAction.CLEAR_FOCUS -> focusManager.clearFocus(force = true)
            SearchBackAction.CLOSE_DRILLDOWN -> {
                if (isSelectionMode) onCloseSelection()
                drilldownTarget = null
            }
            SearchBackAction.CLOSE_SEARCH -> {
                if (isSelectionMode) onCloseSelection()
                focusManager.clearFocus(force = true)
                onClose()
            }
        }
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
        AnimatedContent(
            targetState = isSelectionMode,
            transitionSpec = {
                (fadeIn(tween(200, easing = OtoMotion.EmphasizedDecelerate)) +
                    scaleIn(initialScale = 0.95f, animationSpec = tween(200, easing = OtoMotion.EmphasizedDecelerate)))
                    .togetherWith(
                        fadeOut(tween(180, easing = OtoMotion.EmphasizedAccelerate)) +
                            scaleOut(targetScale = 0.95f, animationSpec = tween(180, easing = OtoMotion.EmphasizedAccelerate))
                    )
                    .using(null)
            },
            label = "globalSearchTopBarSelectionSwitch"
        ) { selecting ->
            if (selecting) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                        .height(48.dp)
                        .clip(RoundedCornerShape(50))
                        .background(m3SurfaceContainerHigh().copy(alpha = 0.97f))
                        .background(accent.copy(alpha = 0.16f))
                        .border(1.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(50))
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TactileBox(
                        onClick = onCloseSelection,
                        pressedScale = 0.88f,
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                    ) {
                        GlyphClose(color = m3OnSurface(), modifier = Modifier.size(18.dp))
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "${if (isSelectionMode) selectedFilePaths.size else lastDisplayedCount} selected",
                        color = m3OnSurface(),
                        fontFamily = OtoDisplayFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        modifier = Modifier.weight(1f)
                    )
                    TactileBox(
                        onClick = {
                            val next = if (allVisibleSelected) emptySet() else visibleSongPaths.toSet()
                            onSelectedFilePathsChange(next)
                        },
                        pressedScale = 0.90f,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(m3SurfaceContainerLow().copy(alpha = 0.72f))
                    ) {
                        Text(
                            text = if (allVisibleSelected) "None" else "All",
                            color = accent,
                            fontFamily = OtoBodyFont,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 11.5.sp
                        )
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    TactileBox(
                        onClick = {
                            val files = selectedFilePaths.map { File(it) }
                            if (files.isNotEmpty()) onBulkAddToPlaylist(files)
                        },
                        pressedScale = 0.88f,
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                    ) {
                        GlyphPlaylists(color = accent, modifier = Modifier.size(18.dp))
                    }
                    TactileBox(
                        onClick = {
                            val files = selectedFilePaths.map { File(it) }
                            if (files.isNotEmpty()) onBulkDelete(files)
                        },
                        pressedScale = 0.88f,
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                    ) {
                        GlyphDelete(color = Color(0xFFEF5350), modifier = Modifier.size(18.dp))
                    }
                }
            } else {
                OtoSearchBarPill(
                    query = query,
                    onQueryChange = { next ->
                        query = next
                        if (isSelectionMode) onCloseSelection()
                        if (drilldownTarget != null) {
                            drilldownTarget = null
                        }
                    },
                    placeholder = "Search for songs, album, artist, folder, or playlist",
                    modifier = Modifier
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                        .trackFocusBounds { bounds -> searchBarBounds = bounds },
                    inputModifier = Modifier
                        .focusRequester(focusRequester)
                        .onFocusChanged { hasInputFocus = it.isFocused },
                    height = 48.dp,
                    shape = RoundedCornerShape(50),
                    containerColor = m3SurfaceContainerHigh(),
                    borderColor = m3GlassBorder(),
                    contentPadding = PaddingValues(horizontal = 6.dp),
                    textSize = 14.sp,
                    placeholderSize = 13.5.sp,
                    placeholderAlpha = 0.68f,
                    fontFamily = OtoBodyFont,
                    clearButtonSize = 34.dp,
                    clearIconSize = 16.dp,
                    accent = accent,
                    onClearClick = {
                        query = ""
                        if (isSelectionMode) onCloseSelection()
                        drilldownTarget = null
                        runCatching { focusRequester.requestFocus() }
                    },
                    leadingContent = {
                        TactileBox(
                            onClick = {
                                if (isSelectionMode) {
                                    onCloseSelection()
                                } else if (drilldownTarget != null) {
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
                    },
                    leadingSpacing = 6.dp
                )
            }
        }

        val categoryRowScrollState = rememberScrollState()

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
                    onTrackLongPressed = onTrackLongPressed,
                    isSelectionMode = isSelectionMode,
                    selectedFilePaths = effectiveSelectedPaths,
                    selectionModeProgress = searchSelectionProgress,
                    onToggleTrackSelection = onToggleTrackSelection,
                    onSelectedFilePathsChange = onSelectedFilePathsChange
                )
            } else {
                Column(modifier = Modifier.fillMaxSize()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(categoryRowScrollState)
                            .padding(horizontal = 16.dp, vertical = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SearchCategoryTab.entries.forEach { tab ->
                            val selected = activeCategory == tab
                            val count = if (query.isBlank()) 0 else results.countFor(tab)
                            TactileBox(
                                onClick = {
                                    when (tab) {
                                        SearchCategoryTab.ALBUMS -> {
                                            if (isSelectionMode) onCloseSelection()
                                            focusManager.clearFocus(force = true)
                                            onOpenAlbumsRoot()
                                        }
                                        SearchCategoryTab.ARTISTS -> {
                                            if (isSelectionMode) onCloseSelection()
                                            focusManager.clearFocus(force = true)
                                            onOpenArtistsRoot()
                                        }
                                        else -> {
                                            activeCategory = tab
                                            focusManager.clearFocus()
                                        }
                                    }
                                },
                                pressedScale = 0.94f,
                                contentPadding = PaddingValues(horizontal = 14.dp),
                                modifier = Modifier
                                    .height(34.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(if (selected) accent else m3SurfaceContainerLow())
                                    .border(
                                        width = 1.dp,
                                        color = if (selected) accent else m3SubtleFill(0.14f),
                                        shape = RoundedCornerShape(50)
                                    )
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = tab.label,
                                        color = if (selected) onAccent else m3OnSurfaceVariant(),
                                        fontFamily = ModernSansFont,
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                        fontSize = 12.5.sp
                                    )
                                    if (query.isNotBlank() && count > 0) {
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(50))
                                                .background(if (selected) onAccent.copy(alpha = 0.22f) else accent.copy(alpha = 0.14f))
                                                .padding(horizontal = 6.dp, vertical = 1.dp)
                                        ) {
                                            Text(
                                                text = "$count",
                                                color = if (selected) onAccent else accent,
                                                fontFamily = ModernSansFont,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 10.5.sp
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    ) {
                        if (query.isBlank()) {
                            GlobalSearchPromptState(
                                songCount = scannedItems.size,
                                albumCount = albumIndex.size,
                                artistCount = artistIndex.size,
                                folderCount = folderIndex.size,
                                playlistCount = playlists.size
                            )
                        } else if (results.isEmptyFor(activeCategory)) {
                            GlobalSearchNoResultsState(query = query)
                        } else {
                            GlobalSearchResultsList(
                                results = results,
                                activeCategory = activeCategory,
                                listState = resultsListState,
                                currentPlayingPath = currentPlayingPath,
                                playlistSet = playlistSet,
                                onShowAllCategory = { tab ->
                                    when (tab) {
                                        SearchCategoryTab.ALBUMS -> {
                                            if (isSelectionMode) onCloseSelection()
                                            focusManager.clearFocus(force = true)
                                            onOpenAlbumsRoot()
                                        }
                                        SearchCategoryTab.ARTISTS -> {
                                            if (isSelectionMode) onCloseSelection()
                                            focusManager.clearFocus(force = true)
                                            onOpenArtistsRoot()
                                        }
                                        else -> {
                                            activeCategory = tab
                                            focusManager.clearFocus()
                                        }
                                    }
                                },
                                onSelectTrack = onSelectTrack,
                                onTrackLongPressed = onTrackLongPressed,
                                onOpenAlbum = { album ->
                                    if (isSelectionMode) onCloseSelection()
                                    focusManager.clearFocus(force = true)
                                    onOpenAlbumPage(album.albumKey)
                                },
                                onOpenArtist = { artist ->
                                    if (isSelectionMode) onCloseSelection()
                                    focusManager.clearFocus(force = true)
                                    onOpenArtistPage(artist.artistKey)
                                },
                                onOpenFolder = { folder ->
                                    if (isSelectionMode) onCloseSelection()
                                    focusManager.clearFocus()
                                    drilldownTarget = SearchDrilldownTarget.Folder(folder)
                                },
                                onOpenPlaylist = { playlist ->
                                    if (isSelectionMode) onCloseSelection()
                                    focusManager.clearFocus()
                                    onOpenPlaylist(playlist)
                                },
                                isSelectionMode = isSelectionMode,
                                selectedFilePaths = effectiveSelectedPaths,
                                selectionModeProgress = searchSelectionProgress,
                                onToggleTrackSelection = onToggleTrackSelection,
                                onSelectedFilePathsChange = onSelectedFilePathsChange
                            )
                        }
                    }
                }
            }
        }
    }
}
