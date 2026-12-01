package com.yuka.musicplayer.ui.dialogs

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yuka.musicplayer.model.PlaybackSource
import com.yuka.musicplayer.model.ScannedMusicItem
import com.yuka.musicplayer.model.ViewState
import com.yuka.musicplayer.ui.components.CyberBottomSheet
import com.yuka.musicplayer.ui.components.glyphs.GlyphCheck
import com.yuka.musicplayer.ui.components.glyphs.GlyphClose
import com.yuka.musicplayer.ui.components.glyphs.GlyphDelete
import com.yuka.musicplayer.ui.components.glyphs.GlyphInfo
import com.yuka.musicplayer.ui.components.glyphs.GlyphMusicNote
import com.yuka.musicplayer.ui.components.glyphs.GlyphNext
import com.yuka.musicplayer.ui.components.glyphs.GlyphPlay
import com.yuka.musicplayer.ui.components.glyphs.GlyphPlaylists
import com.yuka.musicplayer.ui.components.glyphs.GlyphQueue
import com.yuka.musicplayer.ui.components.OtoGroupedCard
import com.yuka.musicplayer.ui.components.TrackAlbumThumbnail
import com.yuka.musicplayer.ui.theme.GroupedCardPosition
import com.yuka.musicplayer.ui.theme.LocalAccentColor
import com.yuka.musicplayer.ui.theme.ModernSansFont
import com.yuka.musicplayer.ui.theme.OtoRadii
import com.yuka.musicplayer.ui.theme.m3OnSurface
import com.yuka.musicplayer.ui.theme.m3OnSurfaceVariant
import com.yuka.musicplayer.ui.theme.m3SurfaceContainerHigh
import com.yuka.musicplayer.ui.theme.m3SurfaceContainerLow
import com.yuka.musicplayer.ui.theme.resolveGroupedPosition
import com.yuka.musicplayer.util.TrackTitleParser
import java.io.File

/**
 * Oto Music b6.xml style Bottom Sheet menu for individual audio track actions.
 */
@Composable
fun TrackOptionsBottomSheet(
    target: File?,
    scannedItem: ScannedMusicItem? = null,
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
    onRemoveFromPlaylist: ((String, String) -> Unit)? = null,
    isSearchOpen: Boolean = false,
    isBrowseOverlayOpen: Boolean = false
) {
    var rememberedTarget by remember { mutableStateOf<File?>(null) }
    SideEffect {
        if (target != null) {
            rememberedTarget = target
        }
    }
    val activeTarget = target ?: rememberedTarget
    val inPlaylist = activeTarget != null && playlistSet.contains(activeTarget.absolutePath)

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
            val headerTitle = scannedItem?.displayTitle?.takeIf { it.isNotBlank() } ?: parsedTitle
            val headerSubtitle = remember(scannedItem, parsedArtist) {
                val precomputed = scannedItem?.secondaryMetadata?.takeIf { it.isNotBlank() }
                if (precomputed != null) {
                    precomputed
                } else {
                    val artist = scannedItem?.displayArtist?.takeIf { it.isNotBlank() } ?: parsedArtist
                    val album = scannedItem?.album?.trim()?.takeUnless {
                        it.isEmpty() || it.equals("Unknown Album", ignoreCase = true)
                    }.orEmpty()
                    listOf(artist, album).filter { it.isNotEmpty() }.joinToString(" • ")
                }
            }
            val targetSource = TrackOptionsBuilder.resolvePlaybackSource(viewState, inPlaylist)
            val optionSpecs = TrackOptionsBuilder.buildOptions(
                inPlaylist = inPlaylist,
                viewState = viewState,
                openedFromNowPlaying = openedFromNowPlaying,
                activePlaylistId = activePlaylistId,
                canRemoveFromPlaylist = onRemoveFromPlaylist != null,
                canSelectMultiple = onSelectMultiple != null,
                isSearchOpen = isSearchOpen,
                isBrowseOverlayOpen = isBrowseOverlayOpen
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 4.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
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
                            modifier = Modifier.size(48.dp),
                            cornerRadius = 14.dp,
                            containerColor = m3SurfaceContainerHigh()
                        ) {
                            GlyphMusicNote(color = accent, modifier = Modifier.size(22.dp))
                        }

                        Spacer(modifier = Modifier.width(14.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = headerTitle,
                                color = m3OnSurface(),
                                fontSize = 15.sp,
                                fontFamily = ModernSansFont,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (headerSubtitle.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = headerSubtitle,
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
                }

                Column(verticalArrangement = Arrangement.spacedBy(OtoRadii.GroupedGap)) {
                    optionSpecs.forEachIndexed { index, spec ->
                        OtoGroupedCard(
                            position = resolveGroupedPosition(index, optionSpecs.size),
                            containerColor = m3SurfaceContainerLow(),
                            onClick = {
                                onDismissRequest()
                                when (spec.kind) {
                                    TrackOptionKind.PLAY_NOW -> onPlayTrack(activeTarget, targetSource)
                                    TrackOptionKind.PLAY_NEXT -> onPlayNextInQueue(activeTarget)
                                    TrackOptionKind.ADD_TO_QUEUE -> onAddToQueue(activeTarget)
                                    TrackOptionKind.MANAGE_PLAYLIST -> onOpenAddToPlaylist(activeTarget)
                                    TrackOptionKind.REMOVE_FROM_PLAYLIST -> {
                                        if (!activePlaylistId.isNullOrEmpty()) {
                                            onRemoveFromPlaylist?.invoke(activePlaylistId, activeTarget.absolutePath)
                                        }
                                    }
                                    TrackOptionKind.SELECT_MULTIPLE -> onSelectMultiple?.invoke(activeTarget)
                                    TrackOptionKind.SONG_INFO -> onShowDetails(activeTarget)
                                }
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
                                    TrackOptionIcon(spec = spec, accent = accent)
                                }
                                Spacer(modifier = Modifier.width(14.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = spec.title,
                                        color = m3OnSurface(),
                                        fontSize = 14.5.sp,
                                        fontFamily = ModernSansFont,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = spec.subtitle,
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

@Composable
private fun TrackOptionIcon(spec: TrackOptionSpec, accent: Color) {
    val muted = m3OnSurfaceVariant()
    when (spec.kind) {
        TrackOptionKind.PLAY_NOW -> GlyphPlay(color = accent, modifier = Modifier.size(18.dp), filled = true)
        TrackOptionKind.PLAY_NEXT -> GlyphNext(color = muted, modifier = Modifier.size(18.dp))
        TrackOptionKind.ADD_TO_QUEUE -> GlyphQueue(color = muted, modifier = Modifier.size(18.dp))
        TrackOptionKind.MANAGE_PLAYLIST -> GlyphPlaylists(
            color = if (spec.highlightPlaylist) accent else muted,
            modifier = Modifier.size(18.dp)
        )
        TrackOptionKind.REMOVE_FROM_PLAYLIST -> GlyphClose(color = Color(0xFFFF8A65), modifier = Modifier.size(18.dp))
        TrackOptionKind.SELECT_MULTIPLE -> GlyphCheck(color = muted, modifier = Modifier.size(18.dp))
        TrackOptionKind.SONG_INFO -> GlyphInfo(color = muted, modifier = Modifier.size(18.dp))
    }
}
