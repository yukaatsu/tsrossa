package com.yuka.musicplayer.ui.views.catalog

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yuka.musicplayer.model.AlbumCatalogEntry
import com.yuka.musicplayer.model.AlbumSortField
import com.yuka.musicplayer.model.LibraryCatalogProjection
import com.yuka.musicplayer.model.ScannedMusicItem
import com.yuka.musicplayer.model.SortOrder
import com.yuka.musicplayer.model.sortAlbums
import com.yuka.musicplayer.ui.components.LocalListScrollStateFlow
import com.yuka.musicplayer.ui.components.LocalListThumbnailCoordinator
import com.yuka.musicplayer.ui.components.OtoGroupedCard
import com.yuka.musicplayer.ui.components.OtoTonalButton
import com.yuka.musicplayer.ui.components.TrackAlbumThumbnail
import com.yuka.musicplayer.ui.components.glyphs.GlyphAlbum
import com.yuka.musicplayer.ui.components.glyphs.GlyphChevronRight
import com.yuka.musicplayer.ui.components.glyphs.GlyphGrid
import com.yuka.musicplayer.ui.components.glyphs.GlyphList
import com.yuka.musicplayer.ui.components.glyphs.GlyphPlay
import com.yuka.musicplayer.ui.components.glyphs.GlyphShuffle
import com.yuka.musicplayer.ui.components.glyphs.TactileBox
import com.yuka.musicplayer.ui.components.multiSelectDragSweep
import com.yuka.musicplayer.ui.components.nav.OtoLiquidGlassTopHeaderOverlay
import com.yuka.musicplayer.ui.components.rememberGridScrollStateFlow
import com.yuka.musicplayer.ui.components.rememberListScrollStateFlow
import com.yuka.musicplayer.ui.components.rememberListThumbnailCoordinator
import com.yuka.musicplayer.ui.dialogs.CatalogSortModalSheet
import com.yuka.musicplayer.ui.dialogs.CatalogSortPill
import com.yuka.musicplayer.ui.theme.LocalAccentColor
import com.yuka.musicplayer.ui.theme.ModernSansFont
import com.yuka.musicplayer.ui.theme.OtoDisplayFont
import com.yuka.musicplayer.ui.theme.OtoMotion
import com.yuka.musicplayer.ui.theme.OtoRadii
import com.yuka.musicplayer.ui.theme.m3GlassBorder
import com.yuka.musicplayer.ui.theme.m3OnSurface
import com.yuka.musicplayer.ui.theme.m3OnSurfaceVariant
import com.yuka.musicplayer.ui.theme.m3SurfaceBase
import com.yuka.musicplayer.ui.theme.m3SurfaceContainerHigh
import com.yuka.musicplayer.ui.theme.m3SurfaceContainerLow
import com.yuka.musicplayer.ui.theme.resolveGroupedPosition
import com.yuka.musicplayer.ui.theme.resolveOnAccentColor
import com.yuka.musicplayer.ui.views.library.LibraryTrackRow
import com.yuka.musicplayer.ui.views.library.rememberLibraryTrackRowPalette
import com.yuka.musicplayer.ui.views.library.resolveContiguousSelectionRole
import java.io.File

@Composable
internal fun AlbumsOverlayScreen(
    catalog: LibraryCatalogProjection,
    selectedAlbumKey: String?,
    currentPlayingPath: String?,
    playlistSet: Set<String>,
    isSelectionMode: Boolean,
    selectedFilePaths: Set<String>,
    onToggleTrackSelection: (String) -> Unit,
    onSelectedFilePathsChange: (Set<String>) -> Unit,
    onCloseSelection: () -> Unit,
    onBulkAddToPlaylist: (List<File>) -> Unit,
    onBulkDelete: (List<File>) -> Unit,
    onOpenAlbum: (String) -> Unit,
    onBackToRoot: () -> Unit,
    onSelectTrack: (ScannedMusicItem, List<ScannedMusicItem>) -> Unit,
    onPlayTracks: (List<ScannedMusicItem>, Boolean) -> Unit,
    onTrackLongPressed: (File) -> Unit,
    onClose: () -> Unit,
    isOverlayVisible: Boolean = true,
    isEmbeddedTab: Boolean = false,
    topContentPadding: Dp = 0.dp,
    bottomContentPadding: Dp = 0.dp,
    onVisibleSelectablePathsChanged: (List<String>) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val accent = LocalAccentColor.current
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val activeAlbum = selectedAlbumKey?.let { catalog.albumByKey[it] }
    var isGridMode by rememberSaveable { mutableStateOf(true) }
    var sortField by rememberSaveable { mutableStateOf(AlbumSortField.NAME) }
    var sortOrder by rememberSaveable { mutableStateOf(SortOrder.ASCENDING) }
    var showSortSheet by remember { mutableStateOf(false) }
    val sortedAlbums = remember(catalog.albums, sortField, sortOrder) {
        sortAlbums(catalog.albums, sortField, sortOrder)
    }
    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val effectiveHeaderTopPad = if (isEmbeddedTab) topContentPadding else statusTop
    var topHeaderHeightPx by remember { mutableIntStateOf(0) }
    var sortRowHeightPx by remember { mutableIntStateOf(0) }
    val showSortControls = activeAlbum == null && !(isSelectionMode && !isEmbeddedTab)
    val sortControlsVisibleState = remember { MutableTransitionState(showSortControls) }
    LaunchedEffect(showSortControls) {
        sortControlsVisibleState.targetState = showSortControls
    }
    val detailListTopPad = with(density) {
        if (topHeaderHeightPx > 0) effectiveHeaderTopPad + topHeaderHeightPx.toDp() + 10.dp else effectiveHeaderTopPad + 72.dp
    }
    val rootListTopPad = with(density) {
        if (topHeaderHeightPx > 0) {
            val sortExtra = if (sortRowHeightPx > 0) sortRowHeightPx.toDp() else 42.dp
            effectiveHeaderTopPad + topHeaderHeightPx.toDp() + sortExtra + 10.dp
        } else {
            effectiveHeaderTopPad + 108.dp
        }
    }
    val overlayBottomPad = rememberCatalogBottomInsetPadding(hasActiveTrack = currentPlayingPath != null)
    val bottomPad = if (isEmbeddedTab) bottomContentPadding else overlayBottomPad

    LaunchedEffect(isOverlayVisible, selectedAlbumKey, activeAlbum) {
        if (isOverlayVisible && selectedAlbumKey != null && activeAlbum == null) {
            onBackToRoot()
        }
    }

    val visibleSelectablePaths = remember(activeAlbum) {
        activeAlbum?.tracks?.filter { it.isSupported }?.map { it.filePath } ?: emptyList()
    }
    LaunchedEffect(isEmbeddedTab, visibleSelectablePaths) {
        if (isEmbeddedTab) {
            onVisibleSelectablePathsChanged(visibleSelectablePaths)
        }
    }

    BackHandler(enabled = isOverlayVisible && (!isEmbeddedTab || isSelectionMode || selectedAlbumKey != null)) {
        when {
            isSelectionMode -> onCloseSelection()
            selectedAlbumKey != null -> onBackToRoot()
            !isEmbeddedTab -> onClose()
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .then(if (isEmbeddedTab) Modifier else Modifier.background(m3SurfaceBase().copy(alpha = 1f)))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {}
    ) {
        AnimatedContent(
            targetState = activeAlbum,
            contentKey = { it?.albumKey },
            transitionSpec = { OtoMotion.drilldownTransition(forward = targetState != null) },
            label = "albumsOverlayDrilldown",
            modifier = Modifier.fillMaxSize()
        ) { albumTarget ->
            if (albumTarget == null) {
                if (sortedAlbums.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(top = rootListTopPad, bottom = bottomPad),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "No albums found",
                            color = m3OnSurfaceVariant(),
                            fontFamily = ModernSansFont,
                            fontSize = 14.sp
                        )
                    }
                } else {
                    AnimatedContent(
                        targetState = isGridMode,
                        transitionSpec = { OtoMotion.microFadeScaleTransition(0.96f) },
                        label = "albumsGridListMode",
                        modifier = Modifier.fillMaxSize()
                    ) { gridMode ->
                        if (gridMode) {
                            val gridState = rememberLazyGridState()
                            val scrollFlow = rememberGridScrollStateFlow(gridState)
                            CompositionLocalProvider(LocalListScrollStateFlow provides scrollFlow) {
                                LazyVerticalGrid(
                                    columns = GridCells.Fixed(2),
                                    state = gridState,
                                    modifier = Modifier.fillMaxSize(),
                                    contentPadding = PaddingValues(
                                        start = 14.dp,
                                        end = 14.dp,
                                        top = rootListTopPad,
                                        bottom = bottomPad
                                    ),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    items(sortedAlbums, key = { it.albumKey }) { album ->
                                        BoxWithConstraints(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(18.dp))
                                                .background(m3SurfaceContainerLow())
                                                .border(1.dp, m3GlassBorder(), RoundedCornerShape(18.dp))
                                                .clickable { onOpenAlbum(album.albumKey) }
                                                .padding(10.dp)
                                        ) {
                                            val artSize = maxWidth
                                            Column(modifier = Modifier.fillMaxWidth()) {
                                                TrackAlbumThumbnail(
                                                    filePath = album.coverTrackPath,
                                                    isCurrentTrack = false,
                                                    knownLastModified = album.coverTrackLastModified,
                                                    modifier = Modifier.size(artSize),
                                                    cornerRadius = 14.dp,
                                                    containerColor = accent.copy(alpha = 0.14f),
                                                    highResCard = true
                                                ) {
                                                    GlyphAlbum(color = accent, modifier = Modifier.size(34.dp), filled = true)
                                                }
                                                Spacer(modifier = Modifier.height(8.dp))
                                                Text(
                                                    text = album.albumName,
                                                    color = m3OnSurface(),
                                                    fontFamily = ModernSansFont,
                                                    fontWeight = FontWeight.SemiBold,
                                                    fontSize = 13.5.sp,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Spacer(modifier = Modifier.height(2.dp))
                                                val meta = if (album.year > 0) "${album.artistName} • ${album.year}" else album.artistName
                                                Text(
                                                    text = meta,
                                                    color = m3OnSurfaceVariant(),
                                                    fontFamily = ModernSansFont,
                                                    fontSize = 11.5.sp,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        } else {
                            val listState = rememberLazyListState()
                            val scrollFlow = rememberListScrollStateFlow(listState)
                            val thumbCoordinator = rememberListThumbnailCoordinator(listState)
                            CompositionLocalProvider(
                                LocalListScrollStateFlow provides scrollFlow,
                                LocalListThumbnailCoordinator provides thumbCoordinator
                            ) {
                                LazyColumn(
                                    state = listState,
                                    modifier = Modifier.fillMaxSize(),
                                    contentPadding = PaddingValues(
                                        start = 14.dp,
                                        end = 14.dp,
                                        top = rootListTopPad,
                                        bottom = bottomPad
                                    ),
                                    verticalArrangement = Arrangement.spacedBy(OtoRadii.GroupedGap)
                                ) {
                                    itemsIndexed(
                                        items = sortedAlbums,
                                        key = { _, entry -> entry.albumKey },
                                        contentType = { _, _ -> "album_catalog_list_row" }
                                    ) { index, album ->
                                        OtoGroupedCard(
                                            position = resolveGroupedPosition(index, sortedAlbums.size),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clickable { onOpenAlbum(album.albumKey) }
                                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                TrackAlbumThumbnail(
                                                    filePath = album.coverTrackPath,
                                                    isCurrentTrack = false,
                                                    knownLastModified = album.coverTrackLastModified,
                                                    modifier = Modifier.size(52.dp),
                                                    cornerRadius = 12.dp,
                                                    containerColor = accent.copy(alpha = 0.14f),
                                                    highResCard = false
                                                ) {
                                                    GlyphAlbum(color = accent, modifier = Modifier.size(22.dp), filled = true)
                                                }
                                                Spacer(modifier = Modifier.width(12.dp))
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = album.albumName,
                                                        color = m3OnSurface(),
                                                        fontFamily = ModernSansFont,
                                                        fontWeight = FontWeight.SemiBold,
                                                        fontSize = 15.sp,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    Spacer(modifier = Modifier.height(2.dp))
                                                    val yearPart = if (album.year > 0) " • ${album.year}" else ""
                                                    val songsLabel = if (album.trackCount == 1) "song" else "songs"
                                                    Text(
                                                        text = "${album.artistName}$yearPart • ${album.trackCount} $songsLabel",
                                                        color = m3OnSurfaceVariant(),
                                                        fontFamily = ModernSansFont,
                                                        fontSize = 12.sp,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                                GlyphChevronRight(color = m3OnSurfaceVariant(), modifier = Modifier.size(16.dp))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                AlbumDetailContent(
                    album = albumTarget,
                    currentPlayingPath = currentPlayingPath,
                    playlistSet = playlistSet,
                    isSelectionMode = isSelectionMode,
                    selectedFilePaths = selectedFilePaths,
                    topPad = detailListTopPad,
                    bottomPad = bottomPad,
                    onToggleTrackSelection = onToggleTrackSelection,
                    onSelectedFilePathsChange = onSelectedFilePathsChange,
                    onSelectTrack = onSelectTrack,
                    onPlayTracks = onPlayTracks,
                    onTrackLongPressed = onTrackLongPressed
                )
            }
        }

        OtoLiquidGlassTopHeaderOverlay(
            topContentPadding = effectiveHeaderTopPad,
            featherTailDp = 20.dp,
            modifier = Modifier.align(Alignment.TopCenter)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .onSizeChanged { if (it.height > 0) topHeaderHeightPx = it.height }
            ) {
                CatalogOverlayTopHeader(
                    title = activeAlbum?.albumName ?: "Albums",
                    subtitle = if (activeAlbum != null) {
                        val yr = if (activeAlbum.year > 0) "${activeAlbum.year} • " else ""
                        "${activeAlbum.artistName} • $yr${activeAlbum.trackCount} ${if (activeAlbum.trackCount == 1) "song" else "songs"}"
                    } else {
                        "${catalog.albums.size} ${if (catalog.albums.size == 1) "album" else "albums"}"
                    },
                    isSelectionMode = isSelectionMode && !isEmbeddedTab,
                    selectedFilePaths = selectedFilePaths,
                    visibleSelectablePaths = visibleSelectablePaths,
                    onBackClick = {
                        if (selectedAlbumKey != null) onBackToRoot() else onClose()
                    },
                    onCloseSelection = onCloseSelection,
                    onSelectedFilePathsChange = onSelectedFilePathsChange,
                    onBulkAddToPlaylist = onBulkAddToPlaylist,
                    onBulkDelete = onBulkDelete,
                    showBackButton = !isEmbeddedTab || selectedAlbumKey != null
                )
            }
            AnimatedVisibility(
                visibleState = sortControlsVisibleState,
                enter = fadeIn(tween(200, easing = OtoMotion.EmphasizedDecelerate)) +
                    expandVertically(tween(OtoMotion.DrilldownEnterMs, easing = OtoMotion.StandardEmphasized)),
                exit = fadeOut(tween(130, easing = OtoMotion.EmphasizedAccelerate)) +
                    shrinkVertically(tween(OtoMotion.DrilldownExitMs, easing = OtoMotion.StandardEmphasized))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .onSizeChanged {
                            if (sortControlsVisibleState.currentState && sortControlsVisibleState.targetState && it.height > 0) {
                                sortRowHeightPx = it.height
                            }
                        }
                        .padding(start = 16.dp, end = 16.dp, top = 2.dp, bottom = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CatalogSortPill(
                        label = sortField.displayName,
                        sortOrder = sortOrder,
                        accent = accent,
                        onClick = { showSortSheet = true }
                    )
                    TactileBox(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            isGridMode = !isGridMode
                        },
                        pressedScale = 0.90f,
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(m3SurfaceContainerHigh().copy(alpha = 0.96f))
                    ) {
                        if (isGridMode) {
                            GlyphList(color = accent, modifier = Modifier.size(16.dp))
                        } else {
                            GlyphGrid(color = m3OnSurfaceVariant(), modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }

        CatalogSortModalSheet(
            visible = showSortSheet,
            eyebrow = "ALBUMS",
            title = "Sort Albums",
            description = "Choose sort direction and criteria for album browsing",
            fields = AlbumSortField.values().toList(),
            fieldLabel = { it.displayName },
            currentField = sortField,
            currentOrder = sortOrder,
            onDismissRequest = { showSortSheet = false },
            onApplySort = { nextField, nextOrder ->
                sortField = nextField
                sortOrder = nextOrder
            }
        )
    }
}

@Composable
private fun AlbumDetailContent(
    album: AlbumCatalogEntry,
    currentPlayingPath: String?,
    playlistSet: Set<String>,
    isSelectionMode: Boolean,
    selectedFilePaths: Set<String>,
    topPad: Dp,
    bottomPad: Dp,
    onToggleTrackSelection: (String) -> Unit,
    onSelectedFilePathsChange: (Set<String>) -> Unit,
    onSelectTrack: (ScannedMusicItem, List<ScannedMusicItem>) -> Unit,
    onPlayTracks: (List<ScannedMusicItem>, Boolean) -> Unit,
    onTrackLongPressed: (File) -> Unit
) {
    val accent = LocalAccentColor.current
    val onAccent = resolveOnAccentColor(accent)
    val listState = rememberLazyListState()
    val scrollFlow = rememberListScrollStateFlow(listState)
    val thumbCoordinator = rememberListThumbnailCoordinator(listState)
    val rowPalette = rememberLibraryTrackRowPalette()
    val selectionProgress by animateFloatAsState(
        targetValue = if (isSelectionMode) 1f else 0f,
        animationSpec = tween(
            durationMillis = if (isSelectionMode) OtoMotion.MicroEnterMs else OtoMotion.MicroExitMs,
            easing = if (isSelectionMode) OtoMotion.EmphasizedDecelerate else OtoMotion.EmphasizedAccelerate
        ),
        label = "albumDetailSelectionProgress"
    )
    var retainedSelected by remember { mutableStateOf(emptySet<String>()) }
    if (isSelectionMode && selectedFilePaths.isNotEmpty()) {
        retainedSelected = selectedFilePaths
    } else if (!isSelectionMode && selectionProgress <= 0.001f && retainedSelected.isNotEmpty()) {
        retainedSelected = emptySet()
    }
    val effectiveSelected = if (isSelectionMode) selectedFilePaths else retainedSelected
    val playableTracks = remember(album.tracks) { album.tracks.filter { it.isSupported } }
    val selectablePaths = remember(playableTracks) { playableTracks.map { it.filePath } }

    CompositionLocalProvider(
        LocalListScrollStateFlow provides scrollFlow,
        LocalListThumbnailCoordinator provides thumbCoordinator
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .multiSelectDragSweep(
                    enabled = isSelectionMode,
                    listState = listState,
                    selectablePaths = selectablePaths,
                    selectedPaths = selectedFilePaths,
                    itemKeyToPath = { key ->
                        (key as? String)?.takeIf { it.startsWith("al_") }?.removePrefix("al_")
                    },
                    onSelectedPathsChange = onSelectedFilePathsChange
                ),
            contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = topPad, bottom = bottomPad)
        ) {
            item(key = "album_hero", contentType = "album_hero") {
                Column(modifier = Modifier.fillMaxWidth().padding(bottom = 14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TrackAlbumThumbnail(
                            filePath = album.coverTrackPath,
                            isCurrentTrack = false,
                            knownLastModified = album.coverTrackLastModified,
                            modifier = Modifier.size(88.dp),
                            cornerRadius = 16.dp,
                            containerColor = accent.copy(alpha = 0.14f)
                        ) {
                            GlyphAlbum(color = accent, modifier = Modifier.size(34.dp), filled = true)
                        }
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = album.albumName,
                                color = m3OnSurface(),
                                fontFamily = OtoDisplayFont,
                                fontWeight = FontWeight.Bold,
                                fontSize = 20.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(3.dp))
                            val yearLabel = if (album.year > 0) " • ${album.year}" else ""
                            Text(
                                text = "${album.artistName}$yearLabel",
                                color = m3OnSurfaceVariant(),
                                fontFamily = ModernSansFont,
                                fontSize = 13.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "${album.trackCount} ${if (album.trackCount == 1) "song" else "songs"}",
                                color = m3OnSurfaceVariant(),
                                fontFamily = ModernSansFont,
                                fontSize = 12.sp
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OtoTonalButton(
                            text = "",
                            contentDescription = "Play",
                            onClick = { if (playableTracks.isNotEmpty()) onPlayTracks(playableTracks, false) },
                            filled = true,
                            enabled = playableTracks.isNotEmpty(),
                            height = 44.dp,
                            cornerRadius = 22.dp,
                            leadingIcon = { GlyphPlay(color = onAccent, modifier = Modifier.size(18.dp), filled = true) },
                            modifier = Modifier.weight(1f)
                        )
                        OtoTonalButton(
                            text = "",
                            contentDescription = "Shuffle",
                            onClick = { if (playableTracks.isNotEmpty()) onPlayTracks(playableTracks, true) },
                            filled = false,
                            enabled = playableTracks.isNotEmpty(),
                            height = 44.dp,
                            cornerRadius = 22.dp,
                            leadingIcon = { GlyphShuffle(color = accent, modifier = Modifier.size(18.dp)) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            itemsIndexed(
                items = album.tracks,
                key = { _, it -> "al_${it.filePath}" },
                contentType = { _, _ -> "album_track_row" }
            ) { index, item ->
                val path = item.filePath
                val isSelected = effectiveSelected.contains(path)
                val prevSelected = selectionProgress > 0.001f && index > 0 && effectiveSelected.contains(album.tracks[index - 1].filePath)
                val nextSelected = selectionProgress > 0.001f && index < album.tracks.lastIndex && effectiveSelected.contains(album.tracks[index + 1].filePath)
                LibraryTrackRow(
                    item = item,
                    isPlaying = path == currentPlayingPath,
                    isSelected = isSelected,
                    isSelectionMode = isSelectionMode,
                    selectionModeProgress = selectionProgress,
                    selectionRole = resolveContiguousSelectionRole(isSelected, prevSelected, nextSelected),
                    inPlaylist = playlistSet.contains(path),
                    palette = rowPalette,
                    onClick = {
                        if (isSelectionMode) onToggleTrackSelection(path) else onSelectTrack(item, album.tracks)
                    },
                    onLongClick = {
                        if (isSelectionMode) onToggleTrackSelection(path) else onTrackLongPressed(item.file)
                    },
                    onMenuClick = { onTrackLongPressed(item.file) }
                )
            }
        }
    }
}
