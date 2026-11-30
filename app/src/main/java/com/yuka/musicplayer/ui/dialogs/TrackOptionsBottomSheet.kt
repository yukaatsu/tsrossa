package com.yuka.musicplayer.ui.dialogs

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yuka.musicplayer.model.PlaybackSource
import com.yuka.musicplayer.model.ViewState
import com.yuka.musicplayer.ui.components.CyberBottomSheet
import com.yuka.musicplayer.ui.components.GlyphCheck
import com.yuka.musicplayer.ui.components.GlyphDelete
import com.yuka.musicplayer.ui.components.GlyphInfo
import com.yuka.musicplayer.ui.components.GlyphMusicNote
import com.yuka.musicplayer.ui.components.GlyphNext
import com.yuka.musicplayer.ui.components.GlyphPlay
import com.yuka.musicplayer.ui.components.GlyphPlaylists
import com.yuka.musicplayer.ui.components.GlyphQueue
import com.yuka.musicplayer.ui.components.OtoGroupedCard
import com.yuka.musicplayer.ui.theme.GroupedCardPosition
import com.yuka.musicplayer.ui.theme.LocalAccentColor
import com.yuka.musicplayer.ui.theme.ModernSansFont
import com.yuka.musicplayer.ui.theme.OtoRadii
import com.yuka.musicplayer.ui.theme.m3OnSurface
import com.yuka.musicplayer.ui.theme.m3OnSurfaceVariant
import com.yuka.musicplayer.ui.theme.m3SurfaceContainerHigh
import com.yuka.musicplayer.ui.theme.m3SurfaceContainerLow
import com.yuka.musicplayer.ui.theme.resolveGroupedPosition
import com.yuka.musicplayer.util.TrackAlbumThumbnail
import com.yuka.musicplayer.util.TrackTitleParser
import java.io.File

private data class TrackOptionEntry(
    val title: String,
    val subtitle: String,
    val icon: @Composable () -> Unit,
    val onClick: () -> Unit
)

/**
 * Oto Music b6.xml style Bottom Sheet menu for individual audio track actions:
 * - Compact 48.dp track art header card
 * - Single M3E grouped option list (`OtoGroupedCard` TOP..BOTTOM with 2.dp gap)
 * - Dedicated destructive action pill
 */
@Composable
fun TrackOptionsBottomSheet(
    target: File?,
    onDismissRequest: () -> Unit,
    playlistSet: Set<String>,
    viewState: ViewState,
    onPlayTrack: (File, PlaybackSource) -> Unit,
    onPlayNextInQueue: (File) -> Unit,
    onAddToQueue: (File) -> Unit,
    onOpenAddToPlaylist: (File) -> Unit,
    onShowDetails: (File) -> Unit = {},
    onDeleteTrack: (File) -> Unit = {},
    onSelectMultiple: ((File) -> Unit)? = null,
    openedFromNowPlaying: Boolean = false,
    activePlaylistId: String? = null,
    onRemoveFromPlaylist: ((String, String) -> Unit)? = null
) {
    var rememberedTarget by remember { mutableStateOf<File?>(null) }
    if (target != null) {
        rememberedTarget = target
    }
    val activeTarget = target ?: rememberedTarget
    val inPlaylist = if (activeTarget != null) playlistSet.contains(activeTarget.absolutePath) else false

    CyberBottomSheet(
        visible = target != null,
        onDismissRequest = onDismissRequest,
        maxHeightFraction = 0.78f,
        wrapHeight = true
    ) {
        if (activeTarget != null) {
            val accent = LocalAccentColor.current
            val displayName = activeTarget.nameWithoutExtension.ifEmpty { activeTarget.name }
            val (parsedTitle, parsedArtist) = remember(displayName) {
                TrackTitleParser.parse(displayName)
            }
            val targetSource = when (viewState) {
                ViewState.PLAYLIST -> PlaybackSource.PLAYLIST
                ViewState.LIBRARY, ViewState.FOLDERS -> PlaybackSource.LIBRARY
                else -> if (inPlaylist) PlaybackSource.PLAYLIST else PlaybackSource.LIBRARY
            }

            val options = buildList {
                add(
                    TrackOptionEntry(
                        title = "Play Now",
                        subtitle = "Start playing this track immediately",
                        icon = { GlyphPlay(color = accent, modifier = Modifier.size(18.dp), filled = true) },
                        onClick = {
                            onDismissRequest()
                            onPlayTrack(activeTarget, targetSource)
                        }
                    )
                )
                add(
                    TrackOptionEntry(
                        title = "Play Next",
                        subtitle = "Insert at the top of your active playback queue",
                        icon = { GlyphNext(color = m3OnSurfaceVariant(), modifier = Modifier.size(18.dp)) },
                        onClick = {
                            onDismissRequest()
                            onPlayNextInQueue(activeTarget)
                        }
                    )
                )
                add(
                    TrackOptionEntry(
                        title = "Add to Queue",
                        subtitle = "Append to the end of your priority queue",
                        icon = { GlyphQueue(color = m3OnSurfaceVariant(), modifier = Modifier.size(18.dp)) },
                        onClick = {
                            onDismissRequest()
                            onAddToQueue(activeTarget)
                        }
                    )
                )
                add(
                    TrackOptionEntry(
                        title = if (inPlaylist) "Manage in Playlist" else "Add to Playlist",
                        subtitle = "Save or organize this track inside your playlists",
                        icon = {
                            GlyphPlaylists(
                                color = if (inPlaylist) accent else m3OnSurfaceVariant(),
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        onClick = {
                            onDismissRequest()
                            onOpenAddToPlaylist(activeTarget)
                        }
                    )
                )
                if (!openedFromNowPlaying && viewState == ViewState.PLAYLIST && !activePlaylistId.isNullOrEmpty() && onRemoveFromPlaylist != null) {
                    add(
                        TrackOptionEntry(
                            title = "Remove from Playlist",
                            subtitle = "Remove this song from the active playlist only",
                            icon = {
                                com.yuka.musicplayer.ui.components.GlyphClose(
                                    color = Color(0xFFFF8A65),
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            onClick = {
                                onDismissRequest()
                                onRemoveFromPlaylist(activePlaylistId, activeTarget.absolutePath)
                            }
                        )
                    )
                }
                if (!openedFromNowPlaying && (viewState == ViewState.LIBRARY || viewState == ViewState.FOLDERS) && onSelectMultiple != null) {
                    add(
                        TrackOptionEntry(
                            title = "Select Multiple Tracks",
                            subtitle = "Select several songs for batch playlist or file actions",
                            icon = { GlyphCheck(color = m3OnSurfaceVariant(), modifier = Modifier.size(18.dp)) },
                            onClick = {
                                onDismissRequest()
                                onSelectMultiple(activeTarget)
                            }
                        )
                    )
                }
                add(
                    TrackOptionEntry(
                        title = "Song Info",
                        subtitle = "Audio format, sample rate, bitrate, and file path",
                        icon = { GlyphInfo(color = m3OnSurfaceVariant(), modifier = Modifier.size(18.dp)) },
                        onClick = {
                            onDismissRequest()
                            onShowDetails(activeTarget)
                        }
                    )
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 4.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // 48.dp Track Header Card
                OtoGroupedCard(
                    position = GroupedCardPosition.SINGLE,
                    containerColor = m3SurfaceContainerLow()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TrackAlbumThumbnail(
                            filePath = activeTarget.absolutePath,
                            isCurrentTrack = false,
                            currentTrackArt = null,
                            modifier = Modifier.size(48.dp),
                            cornerRadius = 14.dp
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(m3SurfaceContainerHigh()),
                                contentAlignment = Alignment.Center
                            ) {
                                GlyphMusicNote(
                                    color = accent,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(14.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = parsedTitle,
                                color = m3OnSurface(),
                                fontSize = 15.sp,
                                fontFamily = ModernSansFont,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = if (parsedArtist.isNotEmpty()) {
                                    "$parsedArtist • ${activeTarget.extension.uppercase()}"
                                } else {
                                    activeTarget.extension.uppercase()
                                },
                                color = accent,
                                fontSize = 12.sp,
                                fontFamily = ModernSansFont,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // Compact Grouped M3E Option Rows (b6.xml)
                Column(verticalArrangement = Arrangement.spacedBy(OtoRadii.GroupedGap)) {
                    options.forEachIndexed { index, entry ->
                        OtoGroupedCard(
                            position = resolveGroupedPosition(index, options.size),
                            containerColor = m3SurfaceContainerLow(),
                            onClick = entry.onClick
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 52.dp)
                                    .padding(horizontal = 16.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier.size(26.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    entry.icon()
                                }
                                Spacer(modifier = Modifier.width(14.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = entry.title,
                                        color = m3OnSurface(),
                                        fontSize = 14.5.sp,
                                        fontFamily = ModernSansFont,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = entry.subtitle,
                                        color = m3OnSurfaceVariant(),
                                        fontSize = 11.5.sp,
                                        fontFamily = ModernSansFont,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }

                // Destructive Action Pill
                val dangerColor = Color(0xFFFF5252)
                OtoGroupedCard(
                    position = GroupedCardPosition.SINGLE,
                    containerColor = dangerColor.copy(alpha = 0.11f),
                    onClick = {
                        onDismissRequest()
                        onDeleteTrack(activeTarget)
                    }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier.size(26.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            GlyphDelete(color = dangerColor, modifier = Modifier.size(18.dp))
                        }
                        Spacer(modifier = Modifier.width(14.dp))
                        Text(
                            text = "Delete Track",
                            color = dangerColor,
                            fontSize = 14.5.sp,
                            fontFamily = ModernSansFont,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))
            }
        }
    }
}
