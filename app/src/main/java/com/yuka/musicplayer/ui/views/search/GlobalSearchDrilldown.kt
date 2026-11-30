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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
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
import com.yuka.musicplayer.ui.components.GlyphArtist
import com.yuka.musicplayer.ui.components.GlyphFolder
import com.yuka.musicplayer.ui.components.GlyphPlay
import com.yuka.musicplayer.ui.components.GlyphShuffle
import com.yuka.musicplayer.ui.components.LocalListScrollStateFlow
import com.yuka.musicplayer.ui.components.OtoTonalButton
import com.yuka.musicplayer.ui.components.rememberListScrollStateFlow
import com.yuka.musicplayer.ui.theme.LocalAccentColor
import com.yuka.musicplayer.ui.theme.ModernSansFont
import com.yuka.musicplayer.ui.theme.OtoDisplayFont
import com.yuka.musicplayer.ui.theme.m3OnSurface
import com.yuka.musicplayer.ui.theme.m3OnSurfaceVariant
import com.yuka.musicplayer.ui.theme.m3SurfaceContainerLow
import com.yuka.musicplayer.ui.theme.resolveOnAccentColor
import com.yuka.musicplayer.ui.views.LibraryTrackRow
import com.yuka.musicplayer.ui.views.rememberLibraryTrackRowPalette
import com.yuka.musicplayer.util.TrackAlbumThumbnail
import java.io.File

internal sealed interface SearchDrilldownTarget {
    data class Artist(val artist: ArtistSearchResult) : SearchDrilldownTarget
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
    val isArtist: Boolean

    when (target) {
        is SearchDrilldownTarget.Artist -> {
            title = target.artist.artistName
            subtitle = "${target.artist.trackCount} ${if (target.artist.trackCount == 1) "song" else "songs"} • ${target.artist.albumCount} ${if (target.artist.albumCount == 1) "album" else "albums"}"
            coverPath = target.artist.coverTrackPath
            tracks = target.artist.tracks
            isArtist = true
        }
        is SearchDrilldownTarget.Folder -> {
            title = target.folder.folderName
            subtitle = "${target.folder.relativePath} • ${target.folder.trackCount} ${if (target.folder.trackCount == 1) "song" else "songs"}"
            coverPath = target.folder.coverTrackPath
            tracks = target.folder.tracks
            isArtist = false
        }
    }

    val playableTracks = remember(tracks) { tracks.filter { it.isSupported } }
    val listScrollFlow = rememberListScrollStateFlow(listState)

    CompositionLocalProvider(LocalListScrollStateFlow provides listScrollFlow) {
        LazyColumn(
            state = listState,
            modifier = modifier.fillMaxSize(),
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
                        currentTrackArt = null,
                        modifier = Modifier.size(64.dp),
                        cornerRadius = if (isArtist) 32.dp else 16.dp,
                        containerColor = m3SurfaceContainerLow()
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(accent.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            if (isArtist) {
                                GlyphArtist(color = accent, modifier = Modifier.size(28.dp), filled = true)
                            } else {
                                GlyphFolder(color = accent, modifier = Modifier.size(28.dp), filled = true)
                            }
                        }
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
                        text = "Play",
                        onClick = { if (playableTracks.isNotEmpty()) onPlayTracks(playableTracks, false) },
                        filled = true,
                        enabled = playableTracks.isNotEmpty(),
                        height = 44.dp,
                        cornerRadius = 22.dp,
                        leadingIcon = { GlyphPlay(color = onAccent, modifier = Modifier.size(16.dp), filled = true) },
                        modifier = Modifier.weight(1f)
                    )
                    OtoTonalButton(
                        text = "Shuffle",
                        onClick = { if (playableTracks.isNotEmpty()) onPlayTracks(playableTracks, true) },
                        filled = false,
                        enabled = playableTracks.isNotEmpty(),
                        height = 44.dp,
                        cornerRadius = 22.dp,
                        leadingIcon = { GlyphShuffle(color = accent, modifier = Modifier.size(16.dp)) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        items(
            items = tracks,
            key = { it.filePath },
            contentType = { "search_drilldown_track" }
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

        item(key = "drilldown_bottom_spacer") {
            Spacer(modifier = Modifier.height(24.dp))
        }
        }
    }
}
