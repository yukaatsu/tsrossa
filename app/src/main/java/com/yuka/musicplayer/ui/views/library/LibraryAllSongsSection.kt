package com.yuka.musicplayer.ui.views

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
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
import com.yuka.musicplayer.model.ScannedMusicItem
import com.yuka.musicplayer.model.SortField
import com.yuka.musicplayer.model.SortOrder
import com.yuka.musicplayer.player.PrecomputedFlatLibrary
import com.yuka.musicplayer.ui.components.*
import com.yuka.musicplayer.ui.theme.GroupedCardPosition
import com.yuka.musicplayer.ui.theme.LocalAccentColor
import com.yuka.musicplayer.ui.theme.ModernSansFont
import com.yuka.musicplayer.ui.theme.OtoMotion
import com.yuka.musicplayer.ui.theme.m3OnSurface
import com.yuka.musicplayer.ui.theme.m3OnSurfaceVariant
import com.yuka.musicplayer.ui.theme.m3SubtleFill
import com.yuka.musicplayer.ui.theme.m3SurfaceContainerLow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private val ControlPillShape = RoundedCornerShape(20.dp)
private val SelectedRowBottomGapModifier = Modifier.padding(bottom = 2.dp)

@Composable
internal fun LibraryAllSongsSection(
    filteredItems: List<ScannedMusicItem>,
    isMusicDirectoryConfigured: Boolean,
    isScanning: Boolean,
    searchQuery: String,
    musicRootDirectory: File,
    isAllFilesAccessGranted: Boolean,
    onRequestAllFilesAccess: () -> Unit,
    onRefresh: () -> Unit,
    onChangeDirectory: () -> Unit,
    sortField: SortField,
    sortOrder: SortOrder,
    onOpenSortModal: () -> Unit,
    onShufflePlay: () -> Unit,
    showFilterChips: Boolean,
    onToggleFilterChips: () -> Unit,
    filterArtist: String?,
    filterGenre: String?,
    filterAlbum: String?,
    filterYear: String?,
    filterFormat: String?,
    onOpenFilterCategory: (String) -> Unit,
    onClearArtist: () -> Unit,
    onClearGenre: () -> Unit,
    onClearAlbum: () -> Unit,
    onClearYear: () -> Unit,
    onClearFormat: () -> Unit,
    lazyListState: LazyListState,
    letterProvider: (Int) -> String,
    currentPlayingPath: String?,
    playlistSet: Set<String>,
    isSelectionMode: Boolean,
    selectedFilePaths: Set<String>,
    onToggleTrackSelection: (String) -> Unit,
    onTrackSelected: (ScannedMusicItem) -> Unit,
    onTrackLongPressed: (File) -> Unit,
    precomputedFlatLibrary: PrecomputedFlatLibrary? = null,
    bottomContentPadding: Dp = 0.dp,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val accent = LocalAccentColor.current
    val coroutineScope = rememberCoroutineScope()

    Column(modifier = modifier.fillMaxSize()) {
        // Oto Music ea.xml style Control Bar: Sort Pill + Shuffle Pill | Song Count + Filter Toggle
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
                // Sort Trigger Pill (40.dp)
                TactileBox(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onOpenSortModal()
                    },
                    pressedScale = 0.94f,
                    modifier = Modifier
                        .height(40.dp)
                        .clip(ControlPillShape)
                        .background(m3SurfaceContainerLow())
                        .border(1.dp, m3SubtleFill(alpha = 0.14f), ControlPillShape)
                        .padding(horizontal = 14.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        GlyphSort(color = accent, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        val orderSymbol = if (sortOrder == SortOrder.ASCENDING) "↑" else "↓"
                        Text(
                            text = "${sortField.displayName} $orderSymbol",
                            color = m3OnSurface(),
                            fontSize = 12.sp,
                            fontFamily = ModernSansFont,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        GlyphChevronDown(
                            color = m3OnSurfaceVariant(),
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }

                // Tonal Shuffle All Pill (40.dp)
                TactileBox(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onShufflePlay()
                    },
                    pressedScale = 0.94f,
                    modifier = Modifier
                        .height(40.dp)
                        .clip(ControlPillShape)
                        .background(accent.copy(alpha = 0.14f))
                        .padding(horizontal = 14.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        GlyphShuffle(color = accent, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Shuffle",
                            color = accent,
                            fontSize = 12.sp,
                            fontFamily = ModernSansFont,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            // Right side: Song count + Filter Chips toggle icon pill
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (isScanning) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(12.dp),
                        strokeWidth = 1.5.dp,
                        color = accent
                    )
                }
                Text(
                    text = "${filteredItems.size} ${if (filteredItems.size == 1) "song" else "songs"}",
                    color = m3OnSurfaceVariant(),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    fontFamily = ModernSansFont
                )

                val hasActiveFilters = filterArtist != null || filterGenre != null || filterAlbum != null || filterYear != null || filterFormat != null
                TactileBox(
                    onClick = onToggleFilterChips,
                    pressedScale = 0.90f,
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(
                            when {
                                hasActiveFilters -> accent.copy(alpha = 0.18f)
                                showFilterChips -> m3SurfaceContainerLow()
                                else -> Color.Transparent
                            }
                        )
                ) {
                    GlyphFilter(
                        color = if (hasActiveFilters || showFilterChips) accent else m3OnSurfaceVariant(),
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
        }

        // Category Filter Chips Row
        AnimatedVisibility(
            visible = showFilterChips,
            enter = fadeIn(tween(OtoMotion.MicroEnterMs, easing = OtoMotion.StandardEmphasized)),
            exit = fadeOut(tween(OtoMotion.MicroExitMs, easing = OtoMotion.EmphasizedAccelerate))
        ) {
            Column {
                Spacer(modifier = Modifier.height(6.dp))
                LibraryFilterChipsRow(
                    filterArtist = filterArtist,
                    filterGenre = filterGenre,
                    filterAlbum = filterAlbum,
                    filterYear = filterYear,
                    filterFormat = filterFormat,
                    onOpenCategory = onOpenFilterCategory,
                    onClearArtist = onClearArtist,
                    onClearGenre = onClearGenre,
                    onClearAlbum = onClearAlbum,
                    onClearYear = onClearYear,
                    onClearFormat = onClearFormat
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        // Track List with Fast Scroller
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
                                color = com.yuka.musicplayer.ui.theme.resolveOnAccentColor(accent),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    )
                }
            }
        } else if (filteredItems.isEmpty()) {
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
                            text = "Scanning music library...",
                            color = m3OnSurface(),
                            fontSize = 14.sp,
                            fontFamily = ModernSansFont,
                            fontWeight = FontWeight.Medium
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = musicRootDirectory.name,
                            color = m3OnSurfaceVariant(),
                            fontSize = 12.sp,
                            fontFamily = ModernSansFont
                        )
                    }
                } else if (searchQuery.isNotEmpty() || filterArtist != null || filterGenre != null) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        GlyphMusicNote(color = m3OnSurfaceVariant().copy(alpha = 0.40f), modifier = Modifier.size(48.dp))
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "No matching tracks found",
                            color = m3OnSurfaceVariant(),
                            fontSize = 14.sp,
                            fontFamily = ModernSansFont
                        )
                    }
                } else {
                    val isAndroid11Plus = android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R
                    val blockingNomedia = remember(musicRootDirectory) {
                        com.yuka.musicplayer.util.MusicScannerHelper.findBlockingNomediaFiles(musicRootDirectory)
                    }
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(horizontal = 24.dp)
                    ) {
                        GlyphFolder(color = m3OnSurfaceVariant().copy(alpha = 0.40f), modifier = Modifier.size(48.dp))
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "No music files found",
                            color = m3OnSurface(),
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = ModernSansFont
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Active Folder: ${musicRootDirectory.absolutePath}",
                            color = m3OnSurfaceVariant(),
                            fontSize = 12.sp,
                            fontFamily = ModernSansFont,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )

                        if (blockingNomedia.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(12.dp))
                            OtoGroupedCard(
                                position = GroupedCardPosition.SINGLE,
                                containerColor = Color(0xFFFF9100).copy(alpha = 0.14f)
                            ) {
                                Text(
                                    text = ".nomedia detected in ancestor folder:\n${File(blockingNomedia.first()).parentFile?.name ?: "parent"}",
                                    color = Color(0xFFFF9100),
                                    fontSize = 11.5.sp,
                                    fontFamily = ModernSansFont,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 10.dp)
                                )
                            }
                        }

                        if (isAndroid11Plus && !isAllFilesAccessGranted) {
                            Spacer(modifier = Modifier.height(14.dp))
                            OtoGroupedCard(
                                position = GroupedCardPosition.SINGLE,
                                containerColor = accent.copy(alpha = 0.14f),
                                onClick = onRequestAllFilesAccess
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 12.dp)
                                ) {
                                    Text(
                                        text = "Enable All Files Access",
                                        color = accent,
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = ModernSansFont
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = "Samsung One UI / Android 11 hides FLAC files under subfolders until All Files Access is granted.",
                                        color = m3OnSurfaceVariant(),
                                        fontSize = 11.sp,
                                        fontFamily = ModernSansFont,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OtoTonalButton(
                                text = "Rescan",
                                onClick = onRefresh,
                                height = 42.dp,
                                modifier = Modifier.weight(1f)
                            )
                            OtoTonalButton(
                                text = "Change Folder",
                                onClick = onChangeDirectory,
                                filled = true,
                                height = 42.dp,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        } else {
            val rowPalette = rememberLibraryTrackRowPalette()
            val scrollStateFlow = rememberListScrollStateFlow(lazyListState)
            val currentOnToggleSelection by rememberUpdatedState(onToggleTrackSelection)
            val currentOnTrackSelected by rememberUpdatedState(onTrackSelected)
            val currentOnTrackLongPressed by rememberUpdatedState(onTrackLongPressed)

            val precomputedMatch = remember(precomputedFlatLibrary, filteredItems, sortField, searchQuery) {
                if (searchQuery.isEmpty() &&
                    precomputedFlatLibrary != null &&
                    precomputedFlatLibrary.sourceItems === filteredItems &&
                    precomputedFlatLibrary.sortField == sortField
                ) {
                    precomputedFlatLibrary.entries
                } else {
                    null
                }
            }
            val retainedEntriesHolder = remember { arrayOf<List<LibrarySongListEntry>>(emptyList()) }
            val flatEntries by produceState(
                initialValue = precomputedMatch ?: if (filteredItems.size <= 200) {
                    LibrarySortPresentation.buildFlatLibraryEntries(filteredItems, sortField)
                } else {
                    retainedEntriesHolder[0]
                },
                filteredItems,
                sortField,
                precomputedMatch
            ) {
                val next = precomputedMatch ?: if (filteredItems.size <= 200) {
                    LibrarySortPresentation.buildFlatLibraryEntries(filteredItems, sortField)
                } else {
                    withContext(Dispatchers.Default) {
                        LibrarySortPresentation.buildFlatLibraryEntries(filteredItems, sortField)
                    }
                }
                retainedEntriesHolder[0] = next
                value = next
            }

            val flatLetterProvider: (Int) -> String = remember(flatEntries, filteredItems, letterProvider) {
                { flatIndex ->
                    when (val entry = flatEntries.getOrNull(flatIndex)) {
                        is LibrarySongListEntry.GroupHeader -> entry.fastScrollLabel
                        is LibrarySongListEntry.TrackEntry -> letterProvider(entry.sourceIndex)
                        null -> "#"
                    }
                }
            }

            CompositionLocalProvider(LocalListScrollStateFlow provides scrollStateFlow) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                ) {
                    LazyColumn(
                        state = lazyListState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = bottomContentPadding + 16.dp, end = 12.dp)
                    ) {
                        items(
                            items = flatEntries,
                            key = { it.stableKey },
                            contentType = { entry ->
                                if (entry is LibrarySongListEntry.GroupHeader) "group_header" else "library_track_row"
                            }
                        ) { entry ->
                            when (entry) {
                                is LibrarySongListEntry.GroupHeader -> {
                                    OtoSectionEyebrow(
                                        text = entry.label,
                                        modifier = Modifier.padding(
                                            start = 6.dp,
                                            end = 6.dp,
                                            top = if (entry === flatEntries.firstOrNull()) 2.dp else 10.dp,
                                            bottom = 4.dp
                                        )
                                    )
                                }
                                is LibrarySongListEntry.TrackEntry -> {
                                    val item = entry.item
                                    val path = item.filePath
                                    val index = entry.sourceIndex
                                    val isPlaying = path == currentPlayingPath
                                    val isSelected = selectedFilePaths.contains(path)
                                    val prevSelected = isSelectionMode && index > 0 && selectedFilePaths.contains(filteredItems[index - 1].filePath)
                                    val nextSelected = isSelectionMode && index < filteredItems.lastIndex && selectedFilePaths.contains(filteredItems[index + 1].filePath)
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
                                        subtitleOverride = entry.subtitle,
                                        modifier = if (isSelected && nextSelected) SelectedRowBottomGapModifier else Modifier,
                                        onClick = rowClick,
                                        onLongClick = rowLongClick,
                                        onMenuClick = rowMenuClick
                                    )
                                }
                            }
                        }
                    }

                    // Fast Scroller
                    LibraryFastScroller(
                        lazyListState = lazyListState,
                        itemCount = flatEntries.size,
                        letterProvider = flatLetterProvider,
                        onScrollToIndex = { targetIndex ->
                            coroutineScope.launch {
                                lazyListState.scrollToItem(targetIndex)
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
