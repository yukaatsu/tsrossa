package com.yuka.musicplayer.ui.views.library

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yuka.musicplayer.model.MusicFolderNode
import com.yuka.musicplayer.ui.components.glyphs.GlyphChevronRight
import com.yuka.musicplayer.ui.components.glyphs.GlyphFolder
import com.yuka.musicplayer.ui.components.glyphs.GlyphPlay
import com.yuka.musicplayer.ui.components.glyphs.GlyphShuffle
import com.yuka.musicplayer.ui.components.OtoGroupedCard
import com.yuka.musicplayer.ui.components.TrackAlbumThumbnail
import com.yuka.musicplayer.ui.theme.GroupedCardPosition
import com.yuka.musicplayer.ui.theme.ModernSansFont
import com.yuka.musicplayer.ui.theme.OtoRadii
import java.io.File

@Composable
internal fun FolderSubfolderCardRow(
    node: MusicFolderNode,
    position: GroupedCardPosition,
    hasTrailingGap: Boolean,
    surfaceLowColor: Color,
    folderIconBg: Color,
    accent: Color,
    onSurfaceColor: Color,
    onSurfaceVariantColor: Color,
    chevronColor: Color,
    onNavigateToFolder: (File) -> Unit,
    onPlayFolderTracks: ((List<File>, Boolean) -> Unit)?
) {
    val nodePlayableTracks = node.recursivePlayableFiles
    val currentPlayFolderTracks by rememberUpdatedState(onPlayFolderTracks)
    val currentPlayableTracks by rememberUpdatedState(nodePlayableTracks)
    val currentOnNavigate by rememberUpdatedState(onNavigateToFolder)
    val onCardClick = remember(node.directoryPath) {
        { currentOnNavigate(node.directory) }
    }

    Column {
        OtoGroupedCard(
            position = position,
            containerColor = surfaceLowColor,
            onClick = onCardClick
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
                    knownLastModified = node.coverTrackLastModified,
                    modifier = Modifier.size(46.dp),
                    cornerRadius = 14.dp,
                    containerColor = folderIconBg
                ) {
                    GlyphFolder(color = accent, modifier = Modifier.size(22.dp))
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
                            .pointerInput(Unit) {
                                detectTapGestures(
                                    onTap = {
                                        currentPlayFolderTracks?.invoke(currentPlayableTracks, false)
                                    }
                                )
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        GlyphPlay(color = accent, modifier = Modifier.size(16.dp), filled = true)
                    }

                    Spacer(modifier = Modifier.width(4.dp))

                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .pointerInput(Unit) {
                                detectTapGestures(
                                    onTap = {
                                        currentPlayFolderTracks?.invoke(currentPlayableTracks, true)
                                    }
                                )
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
        if (hasTrailingGap) {
            Spacer(modifier = Modifier.height(OtoRadii.GroupedGap))
        }
    }
}
