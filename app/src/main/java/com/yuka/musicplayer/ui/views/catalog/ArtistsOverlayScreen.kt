package com.yuka.musicplayer.ui.views.catalog

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import kotlinx.coroutines.launch
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yuka.musicplayer.model.AlbumCatalogEntry
import com.yuka.musicplayer.model.ArtistCatalogEntry
import com.yuka.musicplayer.model.ArtistSortField
import com.yuka.musicplayer.model.LibraryCatalogProjection
import com.yuka.musicplayer.model.ScannedMusicItem
import com.yuka.musicplayer.model.SortOrder
import com.yuka.musicplayer.model.sortArtists
import com.yuka.musicplayer.ui.components.LibraryFastScroller
import com.yuka.musicplayer.ui.components.LocalListScrollStateFlow
import com.yuka.musicplayer.ui.components.LocalListThumbnailCoordinator
import com.yuka.musicplayer.ui.components.OtoGroupedCard
import com.yuka.musicplayer.ui.components.OtoSectionEyebrow
import com.yuka.musicplayer.ui.components.OtoTonalButton
import com.yuka.musicplayer.ui.components.TrackAlbumThumbnail
import com.yuka.musicplayer.ui.components.glyphs.GlyphAlbum
import com.yuka.musicplayer.ui.components.glyphs.GlyphArrowBack
import com.yuka.musicplayer.ui.components.glyphs.GlyphArtist
import com.yuka.musicplayer.ui.components.glyphs.GlyphChevronRight
import com.yuka.musicplayer.ui.components.glyphs.GlyphClose
import com.yuka.musicplayer.ui.components.glyphs.GlyphDelete
import com.yuka.musicplayer.ui.components.glyphs.GlyphGrid
import com.yuka.musicplayer.ui.components.glyphs.GlyphList
import com.yuka.musicplayer.ui.components.glyphs.GlyphPlay
import com.yuka.musicplayer.ui.components.glyphs.GlyphPlaylists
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
import com.yuka.musicplayer.ui.theme.OtoBodyFont
import com.yuka.musicplayer.ui.theme.OtoDisplayFont
import com.yuka.musicplayer.ui.theme.OtoMotion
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
internal fun CatalogOverlayTopHeader(
    title: String,
    subtitle: String?,
    isSelectionMode: Boolean,
    selectedFilePaths: Set<String>,
    visibleSelectablePaths: List<String>,
    onBackClick: () -> Unit,
    onCloseSelection: () -> Unit,
    onSelectedFilePathsChange: (Set<String>) -> Unit,
    onBulkAddToPlaylist: (List<File>) -> Unit,
    onBulkDelete: (List<File>) -> Unit,
    showBackButton: Boolean = true
) {
    val accent = LocalAccentColor.current
    var lastDisplayedCount by remember { mutableIntStateOf(0) }
    if (selectedFilePaths.isNotEmpty()) {
        lastDisplayedCount = selectedFilePaths.size
    }
    val allVisibleSelected = visibleSelectablePaths.isNotEmpty() &&
        visibleSelectablePaths.all { it in selectedFilePaths }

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
        label = "catalogTopHeaderSelectionSwitch"
    ) { selecting ->
        if (selecting) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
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
                        onSelectedFilePathsChange(if (allVisibleSelected) emptySet() else visibleSelectablePaths.toSet())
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
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AnimatedVisibility(
                    visible = showBackButton,
                    enter = fadeIn(tween(180, easing = OtoMotion.EmphasizedDecelerate)) +
                        expandHorizontally(tween(OtoMotion.DrilldownEnterMs, easing = OtoMotion.StandardEmphasized)),
                    exit = fadeOut(tween(130, easing = OtoMotion.EmphasizedAccelerate)) +
                        shrinkHorizontally(tween(OtoMotion.DrilldownExitMs, easing = OtoMotion.StandardEmphasized))
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TactileBox(
                            onClick = onBackClick,
                            pressedScale = 0.88f,
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(m3SurfaceContainerHigh())
                        ) {
                            GlyphArrowBack(color = m3OnSurface(), modifier = Modifier.size(18.dp))
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                    }
                }
                AnimatedContent(
                    targetState = title to subtitle,
                    contentKey = { it.first },
                    transitionSpec = { OtoMotion.drilldownHeaderTransition(forward = showBackButton) },
                    label = "catalogTopHeaderTitle",
                    modifier = Modifier.weight(1f)
                ) { (displayTitle, displaySubtitle) ->
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = displayTitle,
                            color = m3OnSurface(),
                            fontFamily = OtoDisplayFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 20.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (!displaySubtitle.isNullOrBlank()) {
                            Text(
                                text = displaySubtitle,
                                color = m3OnSurfaceVariant(),
                                fontFamily = ModernSansFont,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun rememberCatalogBottomInsetPadding(hasActiveTrack: Boolean): Dp {
    val navInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    return navInset + if (hasActiveTrack) 84.dp else 20.dp
}

@Composable
internal fun ArtistsOverlayScreen(
    catalog: LibraryCatalogProjection,
    selectedArtistKey: String?,
    currentPlayingPath: String?,
    playlistSet: Set<String>,
    isSelectionMode: Boolean,
    selectedFilePaths: Set<String>,
    onToggleTrackSelection: (String) -> Unit,
    onSelectedFilePathsChange: (Set<String>) -> Unit,
    onCloseSelection: () -> Unit,
    onBulkAddToPlaylist: (List<File>) -> Unit,
    onBulkDelete: (List<File>) -> Unit,
    onOpenArtist: (String) -> Unit,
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
    val activeArtist = selectedArtistKey?.let { catalog.artistByKey[it] }
    var isGridMode by rememberSaveable { mutableStateOf(false) }
    var sortField by rememberSaveable { mutableStateOf(ArtistSortField.NAME) }
    var sortOrder by rememberSaveable { mutableStateOf(SortOrder.ASCENDING) }
    var showSortSheet by remember { mutableStateOf(false) }
    val sortedArtists = remember(catalog.artists, sortField, sortOrder) {
        sortArtists(catalog.artists, sortField, sortOrder)
    }
    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val effectiveHeaderTopPad = if (isEmbeddedTab) topContentPadding else statusTop
    var topHeaderHeightPx by remember { mutableIntStateOf(0) }
    var sortRowHeightPx by remember { mutableIntStateOf(0) }
    val showSortControls = activeArtist == null && !(isSelectionMode && !isEmbeddedTab)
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

    LaunchedEffect(isOverlayVisible, selectedArtistKey, activeArtist) {
        if (isOverlayVisible && selectedArtistKey != null && activeArtist == null) {
            onBackToRoot()
        }
    }

    val allArtistTracks = remember(activeArtist) {
        if (activeArtist == null) emptyList()
        else (activeArtist.tracks + activeArtist.appearsOnTracks).distinctBy { it.filePath }
    }
    val visibleSelectablePaths = remember(allArtistTracks) {
        allArtistTracks.filter { it.isSupported }.map { it.filePath }
    }
    LaunchedEffect(isEmbeddedTab, visibleSelectablePaths) {
        if (isEmbeddedTab) {
            onVisibleSelectablePathsChanged(visibleSelectablePaths)
        }
    }

    BackHandler(enabled = isOverlayVisible && (!isEmbeddedTab || isSelectionMode || selectedArtistKey != null)) {
        when {
            isSelectionMode -> onCloseSelection()
            selectedArtistKey != null -> onBackToRoot()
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
            targetState = activeArtist,
            contentKey = { it?.artistKey },
            transitionSpec = { OtoMotion.drilldownTransition(forward = targetState != null) },
            label = "artistsOverlayDrilldown",
            modifier = Modifier.fillMaxSize()
        ) { artistTarget ->
            if (artistTarget == null) {
                if (sortedArtists.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(top = rootListTopPad, bottom = bottomPad),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "No artists found",
                            color = m3OnSurfaceVariant(),
                            fontFamily = ModernSansFont,
                            fontSize = 14.sp
                        )
                    }
                } else {
                    AnimatedContent(
                        targetState = isGridMode,
                        transitionSpec = { OtoMotion.microFadeScaleTransition(0.96f) },
                        label = "artistsGridListMode",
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
                                    items(
                                        items = sortedArtists,
                                        key = { it.artistKey },
                                        contentType = { "artist_catalog_grid_card" }
                                    ) { artist ->
                                        BoxWithConstraints(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(18.dp))
                                                .background(m3SurfaceContainerLow())
                                                .border(1.dp, m3GlassBorder(), RoundedCornerShape(18.dp))
                                                .clickable { onOpenArtist(artist.artistKey) }
                                                .padding(10.dp)
                                        ) {
                                            val artSize = maxWidth
                                            Column(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalAlignment = Alignment.CenterHorizontally
                                            ) {
                                                TrackAlbumThumbnail(
                                                    filePath = artist.coverTrackPath,
                                                    isCurrentTrack = false,
                                                    knownLastModified = artist.coverTrackLastModified,
                                                    modifier = Modifier.size(artSize),
                                                    cornerRadius = artSize / 2f,
                                                    containerColor = accent.copy(alpha = 0.14f),
                                                    highResCard = true
                                                ) {
                                                    GlyphArtist(color = accent, modifier = Modifier.size(34.dp), filled = true)
                                                }
                                                Spacer(modifier = Modifier.height(8.dp))
                                                Text(
                                                    text = artist.displayName,
                                                    color = m3OnSurface(),
                                                    fontFamily = ModernSansFont,
                                                    fontWeight = FontWeight.SemiBold,
                                                    fontSize = 13.5.sp,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    textAlign = TextAlign.Center
                                                )
                                                Spacer(modifier = Modifier.height(2.dp))
                                                val albumsLabel = if (artist.albumCount == 1) "album" else "albums"
                                                val songsLabel = if (artist.trackCount == 1) "song" else "songs"
                                                Text(
                                                    text = "${artist.albumCount} $albumsLabel • ${artist.trackCount} $songsLabel",
                                                    color = m3OnSurfaceVariant(),
                                                    fontFamily = ModernSansFont,
                                                    fontSize = 11.5.sp,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    textAlign = TextAlign.Center
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        } else {
                            val listState = rememberLazyListState()
                            val coroutineScope = rememberCoroutineScope()
                            val scrollFlow = rememberListScrollStateFlow(listState)
                            val thumbCoordinator = rememberListThumbnailCoordinator(listState)
                            CompositionLocalProvider(
                                LocalListScrollStateFlow provides scrollFlow,
                                LocalListThumbnailCoordinator provides thumbCoordinator
                            ) {
                                Box(modifier = Modifier.fillMaxSize()) {
                                    LazyColumn(
                                        state = listState,
                                        modifier = Modifier.fillMaxSize(),
                                        contentPadding = PaddingValues(
                                            start = 14.dp,
                                            end = 22.dp,
                                            top = rootListTopPad,
                                            bottom = bottomPad
                                        )
                                    ) {
                                        itemsIndexed(
                                            items = sortedArtists,
                                            key = { _, entry -> entry.artistKey },
                                            contentType = { _, _ -> "artist_catalog_row" }
                                        ) { index, artist ->
                                            OtoGroupedCard(
                                                position = resolveGroupedPosition(index, sortedArtists.size),
                                                modifier = Modifier.padding(bottom = 2.dp)
                                            ) {
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .clickable { onOpenArtist(artist.artistKey) }
                                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    TrackAlbumThumbnail(
                                                        filePath = artist.coverTrackPath,
                                                        isCurrentTrack = false,
                                                        knownLastModified = artist.coverTrackLastModified,
                                                        modifier = Modifier.size(48.dp),
                                                        cornerRadius = 24.dp,
                                                        containerColor = accent.copy(alpha = 0.14f)
                                                    ) {
                                                        GlyphArtist(color = accent, modifier = Modifier.size(20.dp), filled = true)
                                                    }
                                                    Spacer(modifier = Modifier.width(12.dp))
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text(
                                                            text = artist.displayName,
                                                            color = m3OnSurface(),
                                                            fontFamily = ModernSansFont,
                                                            fontWeight = FontWeight.SemiBold,
                                                            fontSize = 15.sp,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                        Spacer(modifier = Modifier.height(2.dp))
                                                        Text(
                                                            text = "${artist.albumCount} ${if (artist.albumCount == 1) "album" else "albums"} • ${artist.trackCount} ${if (artist.trackCount == 1) "song" else "songs"}",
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
                                    LibraryFastScroller(
                                        lazyListState = listState,
                                        itemCount = sortedArtists.size,
                                        letterProvider = { idx ->
                                            sortedArtists.getOrNull(idx)?.displayName?.trimStart()?.firstOrNull { it.isLetter() }?.uppercaseChar()?.toString() ?: "#"
                                        },
                                        onScrollToIndex = { targetIdx ->
                                            coroutineScope.launch { listState.scrollToItem(targetIdx) }
                                        },
                                        modifier = Modifier
                                            .align(Alignment.CenterEnd)
                                            .padding(top = rootListTopPad, bottom = bottomPad)
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                ArtistDetailContent(
                    artist = artistTarget,
                    albums = artistTarget.albumKeys.mapNotNull { catalog.albumByKey[it] },
                    allArtistTracks = allArtistTracks,
                    currentPlayingPath = currentPlayingPath,
                    playlistSet = playlistSet,
                    isSelectionMode = isSelectionMode,
                    selectedFilePaths = selectedFilePaths,
                    topPad = detailListTopPad,
                    bottomPad = bottomPad,
                    onToggleTrackSelection = onToggleTrackSelection,
                    onSelectedFilePathsChange = onSelectedFilePathsChange,
                    onOpenAlbum = onOpenAlbum,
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
                    title = activeArtist?.displayName ?: "Artists",
                    subtitle = if (activeArtist != null) {
                        "${activeArtist.albumCount} ${if (activeArtist.albumCount == 1) "album" else "albums"} • ${activeArtist.trackCount} ${if (activeArtist.trackCount == 1) "song" else "songs"}"
                    } else {
                        "${catalog.artists.size} ${if (catalog.artists.size == 1) "artist" else "artists"}"
                    },
                    isSelectionMode = isSelectionMode && !isEmbeddedTab,
                    selectedFilePaths = selectedFilePaths,
                    visibleSelectablePaths = visibleSelectablePaths,
                    onBackClick = {
                        if (selectedArtistKey != null) onBackToRoot() else onClose()
                    },
                    onCloseSelection = onCloseSelection,
                    onSelectedFilePathsChange = onSelectedFilePathsChange,
                    onBulkAddToPlaylist = onBulkAddToPlaylist,
                    onBulkDelete = onBulkDelete,
                    showBackButton = !isEmbeddedTab || selectedArtistKey != null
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
            eyebrow = "ARTISTS",
            title = "Sort Artists",
            description = "Choose sort direction and criteria for artist browsing",
            fields = ArtistSortField.values().toList(),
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
private fun ArtistDetailContent(
    artist: ArtistCatalogEntry,
    albums: List<AlbumCatalogEntry>,
    allArtistTracks: List<ScannedMusicItem>,
    currentPlayingPath: String?,
    playlistSet: Set<String>,
    isSelectionMode: Boolean,
    selectedFilePaths: Set<String>,
    topPad: Dp,
    bottomPad: Dp,
    onToggleTrackSelection: (String) -> Unit,
    onSelectedFilePathsChange: (Set<String>) -> Unit,
    onOpenAlbum: (String) -> Unit,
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
        label = "artistDetailSelectionProgress"
    )
    var retainedSelected by remember { mutableStateOf(emptySet<String>()) }
    if (isSelectionMode && selectedFilePaths.isNotEmpty()) {
        retainedSelected = selectedFilePaths
    } else if (!isSelectionMode && selectionProgress <= 0.001f && retainedSelected.isNotEmpty()) {
        retainedSelected = emptySet()
    }
    val effectiveSelected = if (isSelectionMode) selectedFilePaths else retainedSelected
    val playableTracks = remember(allArtistTracks) { allArtistTracks.filter { it.isSupported } }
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
                        val s = key as? String
                        when {
                            s?.startsWith("pt_") == true -> s.removePrefix("pt_")
                            s?.startsWith("ap_") == true -> s.removePrefix("ap_")
                            else -> null
                        }
                    },
                    onSelectedPathsChange = onSelectedFilePathsChange
                ),
            contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = topPad, bottom = bottomPad)
        ) {
            item(key = "artist_hero", contentType = "artist_hero") {
                Column(modifier = Modifier.fillMaxWidth().padding(bottom = 14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TrackAlbumThumbnail(
                            filePath = artist.coverTrackPath,
                            isCurrentTrack = false,
                            knownLastModified = artist.coverTrackLastModified,
                            modifier = Modifier.size(76.dp),
                            cornerRadius = 38.dp,
                            containerColor = accent.copy(alpha = 0.14f)
                        ) {
                            GlyphArtist(color = accent, modifier = Modifier.size(30.dp), filled = true)
                        }
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = artist.displayName,
                                color = m3OnSurface(),
                                fontFamily = OtoDisplayFont,
                                fontWeight = FontWeight.Bold,
                                fontSize = 21.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                text = "${albums.size} ${if (albums.size == 1) "album" else "albums"} • ${artist.trackCount} ${if (artist.trackCount == 1) "song" else "songs"}",
                                color = m3OnSurfaceVariant(),
                                fontFamily = ModernSansFont,
                                fontSize = 12.5.sp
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

            if (albums.isNotEmpty()) {
                item(key = "artist_albums_hdr", contentType = "section_hdr") {
                    OtoSectionEyebrow(
                        text = "ALBUMS (${albums.size})",
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp)
                    )
                }
                item(key = "artist_albums_carousel", contentType = "artist_albums_carousel") {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(vertical = 4.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(albums, key = { it.albumKey }) { album ->
                            Column(
                                modifier = Modifier
                                    .width(126.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(m3SurfaceContainerLow())
                                    .clickable { onOpenAlbum(album.albumKey) }
                                    .padding(8.dp)
                            ) {
                                TrackAlbumThumbnail(
                                    filePath = album.coverTrackPath,
                                    isCurrentTrack = false,
                                    knownLastModified = album.coverTrackLastModified,
                                    modifier = Modifier.size(110.dp),
                                    cornerRadius = 10.dp,
                                    containerColor = accent.copy(alpha = 0.14f)
                                ) {
                                    GlyphAlbum(color = accent, modifier = Modifier.size(28.dp), filled = true)
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = album.albumName,
                                    color = m3OnSurface(),
                                    fontFamily = ModernSansFont,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 12.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${album.trackCount} ${if (album.trackCount == 1) "song" else "songs"}",
                                    color = m3OnSurfaceVariant(),
                                    fontFamily = ModernSansFont,
                                    fontSize = 11.sp,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                }
            }

            item(key = "artist_songs_hdr", contentType = "section_hdr") {
                OtoSectionEyebrow(
                    text = "SONGS (${artist.tracks.size})",
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp)
                )
            }
            itemsIndexed(
                items = artist.tracks,
                key = { _, it -> "pt_${it.filePath}" },
                contentType = { _, _ -> "artist_track_row" }
            ) { index, item ->
                val path = item.filePath
                val isSelected = effectiveSelected.contains(path)
                val prevSelected = selectionProgress > 0.001f && index > 0 && effectiveSelected.contains(artist.tracks[index - 1].filePath)
                val nextSelected = selectionProgress > 0.001f && index < artist.tracks.lastIndex && effectiveSelected.contains(artist.tracks[index + 1].filePath)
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
                        if (isSelectionMode) onToggleTrackSelection(path) else onSelectTrack(item, artist.tracks)
                    },
                    onLongClick = {
                        if (isSelectionMode) onToggleTrackSelection(path) else onTrackLongPressed(item.file)
                    },
                    onMenuClick = { onTrackLongPressed(item.file) }
                )
            }

            if (artist.appearsOnTracks.isNotEmpty()) {
                item(key = "artist_appears_hdr", contentType = "section_hdr") {
                    OtoSectionEyebrow(
                        text = "APPEARS ON (${artist.appearsOnTracks.size})",
                        modifier = Modifier.padding(start = 4.dp, end = 4.dp, top = 12.dp, bottom = 6.dp)
                    )
                }
                itemsIndexed(
                    items = artist.appearsOnTracks,
                    key = { _, it -> "ap_${it.filePath}" },
                    contentType = { _, _ -> "artist_appears_row" }
                ) { index, item ->
                    val path = item.filePath
                    val isSelected = effectiveSelected.contains(path)
                    val prevSelected = selectionProgress > 0.001f && index > 0 && effectiveSelected.contains(artist.appearsOnTracks[index - 1].filePath)
                    val nextSelected = selectionProgress > 0.001f && index < artist.appearsOnTracks.lastIndex && effectiveSelected.contains(artist.appearsOnTracks[index + 1].filePath)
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
                            if (isSelectionMode) onToggleTrackSelection(path) else onSelectTrack(item, artist.appearsOnTracks)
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
}
