package com.yuka.musicplayer.ui.views

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import com.yuka.musicplayer.util.TrackAlbumThumbnail
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yuka.musicplayer.model.FolderBrowserSlice
import com.yuka.musicplayer.model.FolderSortField
import com.yuka.musicplayer.model.MusicFolderNode
import com.yuka.musicplayer.model.ScannedMusicItem
import com.yuka.musicplayer.model.SortOrder
import com.yuka.musicplayer.ui.components.*
import com.yuka.musicplayer.ui.theme.LocalAccentColor
import com.yuka.musicplayer.ui.theme.ModernSansFont
import com.yuka.musicplayer.ui.theme.OtoRadii
import com.yuka.musicplayer.ui.theme.m3OnSurface
import com.yuka.musicplayer.ui.theme.m3OnSurfaceVariant
import com.yuka.musicplayer.ui.theme.m3SubtleFill
import com.yuka.musicplayer.ui.theme.m3SurfaceContainerLow
import com.yuka.musicplayer.ui.theme.resolveGroupedPosition
import com.yuka.musicplayer.ui.theme.resolveOnAccentColor
import kotlinx.coroutines.launch
import java.io.File

private val FolderControlPillShape = RoundedCornerShape(20.dp)
private val BreadcrumbChipShape = RoundedCornerShape(16.dp)
private val FolderSelectedRowBottomGapModifier = Modifier.padding(bottom = 2.dp)

@Immutable
private data class FolderPageSnapshot(
    val path: String,
    val subfolders: List<MusicFolderNode>,
    val directTracks: List<ScannedMusicItem>
)

@Composable
internal fun LibraryFolderBrowserSection(
    rawFolderSlice: FolderBrowserSlice,
    subfolders: List<MusicFolderNode>,
    directTracks: List<ScannedMusicItem>,
    isMusicDirectoryConfigured: Boolean,
    isScanning: Boolean,
    searchQuery: String,
    folderSortField: FolderSortField,
    folderSortOrder: SortOrder,
    onOpenFolderSortModal: () -> Unit,
    onPlayFolderTracks: ((List<File>, Boolean) -> Unit)?,
    currentFolderPlayableTracks: List<File>,
    breadcrumbs: List<File>,
    musicRootDirectory: File,
    onNavigateToFolder: (File) -> Unit,
    folderLazyListState: LazyListState,
    currentPlayingPath: String?,
    playlistSet: Set<String>,
    isSelectionMode: Boolean,
    selectedFilePaths: Set<String>,
    onToggleTrackSelection: (String) -> Unit,
    onTrackSelected: (ScannedMusicItem) -> Unit,
    onTrackLongPressed: (File) -> Unit,
    onChangeDirectory: () -> Unit,
    bottomContentPadding: Dp = 0.dp,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val accent = LocalAccentColor.current
    val coroutineScope = rememberCoroutineScope()

    val totalFolderListItems = (if (subfolders.isNotEmpty()) 1 + subfolders.size else 0) +
        (if (directTracks.isNotEmpty()) 1 + directTracks.size else 0)

    Column(modifier = modifier.fillMaxSize()) {
        // Oto Music ea.xml style Control Bar: Sort Folder + Play + Shuffle | Stats
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Folder Sort Pill (40.dp)
                TactileBox(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onOpenFolderSortModal()
                    },
                    pressedScale = 0.94f,
                    modifier = Modifier
                        .height(40.dp)
                        .clip(FolderControlPillShape)
                        .background(m3SurfaceContainerLow())
                        .border(1.dp, m3SubtleFill(alpha = 0.14f), FolderControlPillShape)
                        .padding(horizontal = 12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        GlyphSort(color = accent, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        val orderSymbol = if (folderSortOrder == SortOrder.ASCENDING) "↑" else "↓"
                        Text(
                            text = "${folderSortField.displayName} $orderSymbol",
                            color = m3OnSurface(),
                            fontSize = 12.sp,
                            fontFamily = ModernSansFont,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        GlyphChevronDown(color = m3OnSurfaceVariant(), modifier = Modifier.size(14.dp))
                    }
                }

                // Tonal Play Folder Pill (40.dp)
                TactileBox(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onPlayFolderTracks?.invoke(currentFolderPlayableTracks, false)
                    },
                    pressedScale = 0.94f,
                    modifier = Modifier
                        .height(40.dp)
                        .clip(FolderControlPillShape)
                        .background(accent.copy(alpha = 0.14f))
                        .padding(horizontal = 12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        GlyphPlay(color = accent, modifier = Modifier.size(13.dp), filled = true)
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = "Play",
                            color = accent,
                            fontSize = 12.sp,
                            fontFamily = ModernSansFont,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                // Tonal Shuffle Folder Icon/Pill (40.dp)
                TactileBox(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onPlayFolderTracks?.invoke(currentFolderPlayableTracks, true)
                    },
                    pressedScale = 0.94f,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(accent.copy(alpha = 0.14f))
                ) {
                    GlyphShuffle(color = accent, modifier = Modifier.size(15.dp))
                }
            }

            // Stats: Recursive track count
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (isScanning) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(12.dp),
                        strokeWidth = 1.5.dp,
                        color = accent
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                }
                Text(
                    text = "${rawFolderSlice.totalRecursiveMusicCount} ${if (rawFolderSlice.totalRecursiveMusicCount == 1) "song" else "songs"}",
                    color = m3OnSurfaceVariant(),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    fontFamily = ModernSansFont
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        // Oto Music bw.xml style Horizontal Breadcrumb Chips Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 2.dp)
                .horizontalScroll(rememberScrollState()),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            breadcrumbs.forEachIndexed { index, dir ->
                val isLast = index == breadcrumbs.lastIndex
                val isRootCrumb = index == 0
                val label = if (isRootCrumb) "Root (${musicRootDirectory.name})" else dir.name

                Row(verticalAlignment = Alignment.CenterVertically) {
                    TactileBox(
                        onClick = {
                            if (!isLast) {
                                onNavigateToFolder(dir)
                            }
                        },
                        pressedScale = 0.95f,
                        modifier = Modifier
                            .heightIn(min = 32.dp)
                            .clip(BreadcrumbChipShape)
                            .background(
                                if (isLast) accent.copy(alpha = 0.16f) else m3SurfaceContainerLow()
                            )
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (isRootCrumb) {
                                GlyphFolder(
                                    color = if (isLast) accent else m3OnSurfaceVariant(),
                                    modifier = Modifier.size(13.dp)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                            }
                            Text(
                                text = label,
                                color = if (isLast) accent else m3OnSurfaceVariant(),
                                fontWeight = if (isLast) FontWeight.Bold else FontWeight.Medium,
                                fontSize = 12.sp,
                                fontFamily = ModernSansFont
                            )
                        }
                    }
                    if (!isLast) {
                        Spacer(modifier = Modifier.width(2.dp))
                        GlyphChevronRight(
                            color = m3OnSurfaceVariant().copy(alpha = 0.55f),
                            modifier = Modifier.size(12.dp)
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Folder & Track Lists
        if (!isMusicDirectoryConfigured) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(horizontal = 28.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(76.dp)
                            .clip(CircleShape)
                            .background(accent.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        GlyphFolderOpen(color = accent, modifier = Modifier.size(38.dp))
                    }
                    Spacer(modifier = Modifier.height(18.dp))
                    Text(
                        text = "Set Your Music Directory",
                        color = m3OnSurface(),
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = ModernSansFont,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Choose the folder where your audio collection is stored to load your library.",
                        color = m3OnSurfaceVariant(),
                        fontSize = 13.sp,
                        fontFamily = ModernSansFont,
                        textAlign = TextAlign.Center,
                        lineHeight = 18.sp
                    )
                    Spacer(modifier = Modifier.height(20.dp))
                    OtoTonalButton(
                        text = "Select Music Directory",
                        onClick = onChangeDirectory,
                        filled = true,
                        leadingIcon = {
                            GlyphFolder(
                                color = resolveOnAccentColor(accent),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    )
                }
            }
        } else if (subfolders.isEmpty() && directTracks.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                if (isScanning) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(horizontal = 24.dp)
                    ) {
                        CircularProgressIndicator(
                            color = accent,
                            modifier = Modifier.size(36.dp),
                            strokeWidth = 3.dp
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = "Scanning folders...",
                            color = m3OnSurface(),
                            fontSize = 14.sp,
                            fontFamily = ModernSansFont,
                            fontWeight = FontWeight.Medium
                        )
                    }
                } else {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        GlyphFolder(color = m3OnSurfaceVariant().copy(alpha = 0.40f), modifier = Modifier.size(48.dp))
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = if (searchQuery.isNotEmpty()) {
                                "No matching folders or tracks"
                            } else {
                                "This folder is empty"
                            },
                            color = m3OnSurfaceVariant(),
                            fontSize = 14.sp,
                            fontFamily = ModernSansFont
                        )
                    }
                }
            }
        } else {
            val folderIconShape = remember { RoundedCornerShape(14.dp) }
            val surfaceLowColor = m3SurfaceContainerLow()
            val onSurfaceColor = m3OnSurface()
            val onSurfaceVariantColor = m3OnSurfaceVariant()
            val folderIconBg = accent.copy(alpha = 0.14f)
            val chevronColor = onSurfaceVariantColor.copy(alpha = 0.6f)
            val rowPalette = rememberLibraryTrackRowPalette()

            val activeFolderPath = breadcrumbs.lastOrNull()?.absolutePath ?: musicRootDirectory.absolutePath
            val pageSnapshot = remember(activeFolderPath, subfolders, directTracks) {
                FolderPageSnapshot(
                    path = activeFolderPath,
                    subfolders = subfolders,
                    directTracks = directTracks
                )
            }
            AnimatedContent(
                targetState = pageSnapshot,
                contentKey = { it.path },
                transitionSpec = {
                    com.yuka.musicplayer.ui.theme.OtoMotion.drilldownTransition(
                        forward = targetState.path.length >= initialState.path.length
                    ).using(null)
                },
                label = "folderNavigationTransition",
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) { page ->
                val pageSubfolders = page.subfolders
                val pageDirectTracks = page.directTracks
                val pageTotalItems = (if (pageSubfolders.isNotEmpty()) 1 + pageSubfolders.size else 0) +
                    (if (pageDirectTracks.isNotEmpty()) 1 + pageDirectTracks.size else 0)
                val pageListState = remember(page.path) { LazyListState() }
                val scrollStateFlow = rememberListScrollStateFlow(pageListState)
                val currentOnToggleSelection by rememberUpdatedState(onToggleTrackSelection)
                val currentOnTrackSelected by rememberUpdatedState(onTrackSelected)
                val currentOnTrackLongPressed by rememberUpdatedState(onTrackLongPressed)
                CompositionLocalProvider(LocalListScrollStateFlow provides scrollStateFlow) {
                Box(modifier = Modifier.fillMaxSize()) {
                LazyColumn(
                    state = pageListState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = bottomContentPadding + 16.dp, end = 12.dp)
                ) {
                    // Subfolders M3E grouped section (ej.xml + OtoGroupedCard)
                    if (pageSubfolders.isNotEmpty()) {
                        item(
                            key = "section_subfolders_header",
                            contentType = "folder_section_header"
                        ) {
                            OtoSectionEyebrow(
                                text = "FOLDERS (${pageSubfolders.size})",
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp)
                            )
                        }
                        itemsIndexed(
                            items = pageSubfolders,
                            key = { _, item -> "folder_${item.directoryPath}" },
                            contentType = { _, _ -> "folder_node_row" }
                        ) { index, node ->
                            val nodePlayableTracks = node.recursivePlayableFiles
                            Column {
                                OtoGroupedCard(
                                    position = resolveGroupedPosition(index, pageSubfolders.size),
                                    containerColor = surfaceLowColor,
                                    onClick = { onNavigateToFolder(node.directory) }
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        TrackAlbumThumbnail(
                                            filePath = node.coverTrackPath,
                                            isCurrentTrack = false,
                                            currentTrackArt = null,
                                            knownLastModified = node.coverTrackLastModified,
                                            modifier = Modifier.size(46.dp),
                                            cornerRadius = 14.dp,
                                            containerColor = folderIconBg
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .clip(folderIconShape)
                                                    .background(folderIconBg),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                GlyphFolder(color = accent, modifier = Modifier.size(22.dp))
                                            }
                                        }

                                        Spacer(modifier = Modifier.width(12.dp))

                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = node.name,
                                                color = onSurfaceColor,
                                                fontFamily = ModernSansFont,
                                                fontWeight = FontWeight.SemiBold,
                                                fontSize = 14.5.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Spacer(modifier = Modifier.height(2.dp))
                                            val trackLabel = if (node.recursiveMusicCount == 1) "song" else "songs"
                                            val subInfo = if (node.subfoldersCount > 0) {
                                                val folderLabel = if (node.subfoldersCount == 1) "folder" else "folders"
                                                "${node.recursiveMusicCount} $trackLabel • ${node.subfoldersCount} $folderLabel"
                                            } else {
                                                "${node.recursiveMusicCount} $trackLabel"
                                            }
                                            Text(
                                                text = subInfo,
                                                color = onSurfaceVariantColor,
                                                fontSize = 12.sp,
                                                fontFamily = ModernSansFont,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }

                                        if (nodePlayableTracks.isNotEmpty()) {
                                            Box(
                                                modifier = Modifier
                                                    .size(34.dp)
                                                    .clip(CircleShape)
                                                    .clickable {
                                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                        onPlayFolderTracks?.invoke(nodePlayableTracks, false)
                                                    },
                                                contentAlignment = Alignment.Center
                                            ) {
                                                GlyphPlay(color = accent, modifier = Modifier.size(16.dp), filled = true)
                                            }

                                            Spacer(modifier = Modifier.width(4.dp))

                                            Box(
                                                modifier = Modifier
                                                    .size(34.dp)
                                                    .clip(CircleShape)
                                                    .clickable {
                                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                        onPlayFolderTracks?.invoke(nodePlayableTracks, true)
                                                    },
                                                contentAlignment = Alignment.Center
                                            ) {
                                                GlyphShuffle(color = accent, modifier = Modifier.size(16.dp))
                                            }
                                        }

                                        Spacer(modifier = Modifier.width(4.dp))

                                        GlyphChevronRight(
                                            color = chevronColor,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                                if (index < pageSubfolders.lastIndex) {
                                    Spacer(modifier = Modifier.height(OtoRadii.GroupedGap))
                                }
                            }
                        }
                    }

                    // Direct tracks section
                    if (pageDirectTracks.isNotEmpty()) {
                        item(
                            key = "section_tracks_header",
                            contentType = "folder_section_header"
                        ) {
                            OtoSectionEyebrow(
                                text = "SONGS (${pageDirectTracks.size})",
                                modifier = Modifier.padding(
                                    start = 6.dp,
                                    end = 6.dp,
                                    top = if (pageSubfolders.isNotEmpty()) 14.dp else 6.dp,
                                    bottom = 6.dp
                                )
                            )
                        }
                        itemsIndexed(
                            items = pageDirectTracks,
                            key = { _, it -> "track_${it.filePath}" },
                            contentType = { _, _ -> "folder_track_row" }
                        ) { index, item ->
                            val path = item.filePath
                            val isPlaying = path == currentPlayingPath
                            val isSelected = selectedFilePaths.contains(path)
                            val prevSelected = isSelectionMode && index > 0 && selectedFilePaths.contains(pageDirectTracks[index - 1].filePath)
                            val nextSelected = isSelectionMode && index < pageDirectTracks.lastIndex && selectedFilePaths.contains(pageDirectTracks[index + 1].filePath)
                            val inPlaylist = playlistSet.contains(path)
                            val rowClick = remember(path, isSelectionMode) {
                                {
                                    if (isSelectionMode) {
                                        currentOnToggleSelection(path)
                                    } else {
                                        currentOnTrackSelected(item)
                                    }
                                }
                            }
                            val rowLongClick = remember(path, isSelectionMode) {
                                {
                                    if (isSelectionMode) {
                                        currentOnToggleSelection(path)
                                    } else {
                                        currentOnTrackLongPressed(item.file)
                                    }
                                }
                            }
                            val rowMenuClick = remember(path) {
                                { currentOnTrackLongPressed(item.file) }
                            }

                            LibraryTrackRow(
                                item = item,
                                isPlaying = isPlaying,
                                isSelected = isSelected,
                                isSelectionMode = isSelectionMode,
                                inPlaylist = inPlaylist,
                                palette = rowPalette,
                                selectionRole = resolveContiguousSelectionRole(isSelected, prevSelected, nextSelected),
                                modifier = if (isSelected && nextSelected) FolderSelectedRowBottomGapModifier else Modifier,
                                onClick = rowClick,
                                onLongClick = rowLongClick,
                                onMenuClick = rowMenuClick
                            )
                        }
                    }
                }

                // Accurate Folder/DirectTrack Letter Provider for Fast Scroller
                val folderLetterProvider: (Int) -> String = remember(pageSubfolders, pageDirectTracks) {
                    { targetIndex ->
                        val subHeaderCount = if (pageSubfolders.isNotEmpty()) 1 else 0
                        val subTotal = subHeaderCount + pageSubfolders.size
                        val label = when {
                            pageSubfolders.isNotEmpty() && targetIndex in 1..pageSubfolders.size -> pageSubfolders[targetIndex - 1].name
                            pageDirectTracks.isNotEmpty() && targetIndex >= subTotal + 1 -> {
                                val trackIdx = targetIndex - (subTotal + 1)
                                pageDirectTracks.getOrNull(trackIdx)?.displayTitle ?: ""
                            }
                            else -> pageSubfolders.firstOrNull()?.name ?: pageDirectTracks.firstOrNull()?.displayTitle ?: ""
                        }
                        label.trimStart().firstOrNull { it.isLetter() }?.uppercaseChar()?.toString() ?: "#"
                    }
                }

                // Fast Scroller for Folder Tab
                LibraryFastScroller(
                    lazyListState = pageListState,
                    itemCount = pageTotalItems,
                    letterProvider = folderLetterProvider,
                    onScrollToIndex = { targetIndex ->
                        coroutineScope.launch {
                            pageListState.scrollToItem(targetIndex)
                        }
                    },
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .padding(bottom = bottomContentPadding + 8.dp)
                )
            }
                }
            }
        }
    }
}
