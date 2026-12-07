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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yuka.musicplayer.model.ScannedMusicItem
import com.yuka.musicplayer.ui.components.glyphs.GlyphFolder
import com.yuka.musicplayer.ui.components.glyphs.GlyphPlay
import com.yuka.musicplayer.ui.components.glyphs.GlyphShuffle
import com.yuka.musicplayer.ui.components.LocalListScrollStateFlow
import com.yuka.musicplayer.ui.components.OtoTonalButton
import com.yuka.musicplayer.ui.components.multiSelectDragSweep
import com.yuka.musicplayer.ui.components.rememberListScrollStateFlow
import com.yuka.musicplayer.ui.theme.LocalAccentColor
import com.yuka.musicplayer.ui.theme.ModernSansFont
import com.yuka.musicplayer.ui.theme.OtoDisplayFont
import com.yuka.musicplayer.ui.theme.m3OnSurface
import com.yuka.musicplayer.ui.theme.m3OnSurfaceVariant
import com.yuka.musicplayer.ui.theme.m3SurfaceContainerLow
import com.yuka.musicplayer.ui.theme.resolveOnAccentColor
import com.yuka.musicplayer.ui.views.library.LibraryTrackRow
import com.yuka.musicplayer.ui.views.library.rememberLibraryTrackRowPalette
import com.yuka.musicplayer.ui.views.library.resolveContiguousSelectionRole
import com.yuka.musicplayer.ui.components.TrackAlbumThumbnail
import java.io.File

internal sealed interface SearchDrilldownTarget {
    data class Folder(val folder: FolderSearchResult) : SearchDrilldownTarget
}

@Composable
internal fun GlobalSearchDrilldownContent(
    target: SearchDrilldownTarget,
    currentPlayingPath: String?,
    playlistSet: Set<String>,
    onPlayTracks: (List<ScannedMusicItem>, Boolean) -> Unit,
    onSelectTrack: (ScannedMusicItem) -> Unit,
    onTrackLongPressed: (File) -> Unit,
    isSelectionMode: Boolean = false,
    selectedFilePaths: Set<String> = emptySet(),
    selectionModeProgress: Float = if (isSelectionMode) 1f else 0f,
    onToggleTrackSelection: (String) -> Unit = {},
    onSelectedFilePathsChange: (Set<String>) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val accent = LocalAccentColor.current
    val onAccent = resolveOnAccentColor(accent)
    val rowPalette = rememberLibraryTrackRowPalette()
    val listState = rememberLazyListState()

    val title: String
    val subtitle: String
    val coverPath: String
    val tracks: List<ScannedMusicItem>

    when (target) {
        is SearchDrilldownTarget.Folder -> {
            title = target.folder.folderName
            subtitle = "${target.folder.relativePath} • ${target.folder.trackCount} ${if (target.folder.trackCount == 1) "song" else "songs"}"
            coverPath = target.folder.coverTrackPath
            tracks = target.folder.tracks
        }
    }

    val playableTracks = remember(tracks) { tracks.filter { it.isSupported } }
    val selectablePaths = remember(playableTracks) { playableTracks.map { it.filePath } }
    val trackKeySet = remember(tracks) { tracks.mapTo(HashSet()) { it.filePath } }
    val listScrollFlow = rememberListScrollStateFlow(listState)

    CompositionLocalProvider(LocalListScrollStateFlow provides listScrollFlow) {
        LazyColumn(
            state = listState,
            modifier = modifier
                .fillMaxSize()
                .multiSelectDragSweep(
                    enabled = isSelectionMode,
                    listState = listState,
                    selectablePaths = selectablePaths,
                    selectedPaths = selectedFilePaths,
                    itemKeyToPath = { key -> (key as? String)?.takeIf { it in trackKeySet } },
                    onSelectedPathsChange = onSelectedFilePathsChange
                ),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
        item(key = "drilldown_hero", contentType = "drilldown_hero") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TrackAlbumThumbnail(
                        filePath = coverPath,
                        isCurrentTrack = false,
                        modifier = Modifier.size(64.dp),
                        cornerRadius = 16.dp,
                        containerColor = accent.copy(alpha = 0.14f)
                    ) {
                        GlyphFolder(color = accent, modifier = Modifier.size(28.dp), filled = true)
                    }

                    Spacer(modifier = Modifier.width(14.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title,
                            color = m3OnSurface(),
                            fontFamily = OtoDisplayFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 20.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = subtitle,
                            color = m3OnSurfaceVariant(),
                            fontFamily = ModernSansFont,
                            fontSize = 12.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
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
            items = tracks,
            key = { _, it -> it.filePath },
            contentType = { _, _ -> "search_drilldown_track" }
        ) { index, item ->
            val path = item.filePath
            val isSelected = selectedFilePaths.contains(path)
            val prevSelected = selectionModeProgress > 0.001f && index > 0 && selectedFilePaths.contains(tracks[index - 1].filePath)
            val nextSelected = selectionModeProgress > 0.001f && index < tracks.lastIndex && selectedFilePaths.contains(tracks[index + 1].filePath)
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

        item(key = "drilldown_bottom_spacer") {
            Spacer(modifier = Modifier.height(24.dp))
        }
        }
    }
}
