package com.yuka.musicplayer.ui.views

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yuka.musicplayer.model.Playlist
import com.yuka.musicplayer.model.ScannedMusicItem
import com.yuka.musicplayer.ui.views.home.HomeBentoMetrics
import com.yuka.musicplayer.ui.components.GlyphChevronRight
import com.yuka.musicplayer.ui.components.GlyphEqualizer
import com.yuka.musicplayer.ui.components.GlyphFolder
import com.yuka.musicplayer.ui.components.GlyphLibrary
import com.yuka.musicplayer.ui.components.GlyphMusicNote
import com.yuka.musicplayer.ui.components.GlyphPlaylists
import com.yuka.musicplayer.ui.components.GlyphShuffle
import com.yuka.musicplayer.ui.components.TactileBox
import com.yuka.musicplayer.ui.theme.LocalAccentColor
import com.yuka.musicplayer.ui.theme.ModernSansFont
import com.yuka.musicplayer.ui.theme.OtoDisplayFont
import com.yuka.musicplayer.ui.theme.OtoMonoFont
import com.yuka.musicplayer.ui.theme.m3GlassBorder
import com.yuka.musicplayer.ui.theme.m3OnSurface
import com.yuka.musicplayer.ui.theme.m3OnSurfaceVariant
import com.yuka.musicplayer.ui.theme.m3SubtleFill
import com.yuka.musicplayer.ui.theme.m3SurfaceContainerHigh
import com.yuka.musicplayer.ui.theme.m3SurfaceContainerLow
import com.yuka.musicplayer.ui.theme.resolveOnAccentColor
import com.yuka.musicplayer.util.TrackAlbumThumbnail
import java.io.File

private val BentoCardShape = RoundedCornerShape(22.dp)
private val BentoSubTileShape = RoundedCornerShape(18.dp)

@Composable
internal fun HomeBentoHeroRow(
    state: HomeBentoState,
    onShuffleAll: () -> Unit,
    onNavigateToSongs: () -> Unit,
    onNavigateToFolders: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = LocalAccentColor.current
    val onAccent = resolveOnAccentColor(accent)
    val fontScale = LocalDensity.current.fontScale
    val bentoMetrics = remember(fontScale) { HomeBentoMetrics.computeHeroRowMetrics(fontScale) }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(bentoMetrics.rowHeightDp.dp)
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(bentoMetrics.tileGapDp.dp)
    ) {
        // Left (~62%): Quick Mix 2x2 Collage Hero Card
        TactileBox(
            onClick = onShuffleAll,
            pressedScale = 0.97f,
            modifier = Modifier
                .weight(1.55f)
                .fillMaxHeight()
                .clip(BentoCardShape)
                .background(accent.copy(alpha = 0.16f))
                .background(m3SurfaceContainerLow().copy(alpha = 0.72f))
                .border(1.dp, accent.copy(alpha = 0.26f), BentoCardShape)
                .padding(14.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    BentoMiniCollage(
                        coverPaths = state.quickMixTracks.map { it.filePath },
                        accent = accent
                    )
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(accent),
                        contentAlignment = Alignment.Center
                    ) {
                        GlyphShuffle(color = onAccent, modifier = Modifier.size(16.dp))
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Column {
                    Text(
                        text = "Quick Mix",
                        color = m3OnSurface(),
                        fontFamily = OtoDisplayFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        maxLines = 1
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = if (state.totalSongs > 0) "Shuffle ${state.totalSongs} songs" else "No songs scanned",
                        color = m3OnSurfaceVariant(),
                        fontFamily = ModernSansFont,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // Right (~38%): Stacked Songs & Folders Bento Tiles
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(bentoMetrics.tileGapDp.dp)
        ) {
            HomeBentoCounterTile(
                count = state.totalSongs,
                label = "Songs",
                icon = { GlyphLibrary(color = accent, modifier = Modifier.size(17.dp), filled = true) },
                onClick = onNavigateToSongs,
                modifier = Modifier.weight(1f)
            )
            HomeBentoCounterTile(
                count = state.folderCount,
                label = "Folders",
                icon = { GlyphFolder(color = accent, modifier = Modifier.size(17.dp), filled = true) },
                onClick = onNavigateToFolders,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun HomeBentoCounterTile(
    count: Int,
    label: String,
    icon: @Composable () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val crispTextStyle = LocalTextStyle.current.copy(
        platformStyle = PlatformTextStyle(includeFontPadding = false)
    )
    TactileBox(
        onClick = onClick,
        pressedScale = 0.96f,
        modifier = modifier
            .fillMaxWidth()
            .clip(BentoSubTileShape)
            .background(m3SurfaceContainerLow())
            .border(1.dp, m3GlassBorder(), BentoSubTileShape)
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                icon()
                GlyphChevronRight(
                    color = m3OnSurfaceVariant().copy(alpha = 0.55f),
                    modifier = Modifier.size(14.dp)
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    text = count.toString(),
                    color = m3OnSurface(),
                    fontFamily = OtoMonoFont,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    lineHeight = 20.sp,
                    maxLines = 1,
                    softWrap = false,
                    style = crispTextStyle
                )
                Text(
                    text = label,
                    color = m3OnSurfaceVariant(),
                    fontFamily = ModernSansFont,
                    fontSize = 12.sp,
                    lineHeight = 15.sp,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    style = crispTextStyle
                )
            }
        }
    }
}

@Composable
private fun BentoMiniCollage(
    coverPaths: List<String>,
    accent: Color
) {
    val paths = coverPaths.take(4)
    Box(
        modifier = Modifier
            .size(64.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(m3SurfaceContainerHigh())
    ) {
        if (paths.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                GlyphMusicNote(color = accent, modifier = Modifier.size(26.dp))
            }
        } else if (paths.size < 4) {
            TrackAlbumThumbnail(
                filePath = paths.first(),
                isCurrentTrack = false,
                currentTrackArt = null,
                modifier = Modifier.fillMaxSize(),
                cornerRadius = 14.dp,
                containerColor = m3SurfaceContainerHigh()
            ) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    GlyphMusicNote(color = accent, modifier = Modifier.size(24.dp))
                }
            }
        } else {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    CollageQuarterTile(path = paths[0], accent = accent, modifier = Modifier.weight(1f).fillMaxHeight())
                    CollageQuarterTile(path = paths[1], accent = accent, modifier = Modifier.weight(1f).fillMaxHeight())
                }
                Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    CollageQuarterTile(path = paths[2], accent = accent, modifier = Modifier.weight(1f).fillMaxHeight())
                    CollageQuarterTile(path = paths[3], accent = accent, modifier = Modifier.weight(1f).fillMaxHeight())
                }
            }
        }
    }
}

@Composable
private fun CollageQuarterTile(path: String, accent: Color, modifier: Modifier = Modifier) {
    TrackAlbumThumbnail(
        filePath = path,
        isCurrentTrack = false,
        currentTrackArt = null,
        modifier = modifier,
        cornerRadius = 0.dp,
        containerColor = m3SurfaceContainerHigh()
    ) {
        Box(modifier = Modifier.fillMaxSize().background(m3SubtleFill(0.08f)), contentAlignment = Alignment.Center) {
            GlyphMusicNote(color = accent.copy(alpha = 0.6f), modifier = Modifier.size(12.dp))
        }
    }
}

@Composable
internal fun HomeBentoRecentGrid(
    recentTracks: List<ScannedMusicItem>,
    activeFilePath: String?,
    onSeeAllClick: () -> Unit,
    onSelectTrack: (ScannedMusicItem) -> Unit,
    onTrackLongPressed: (File) -> Unit,
    modifier: Modifier = Modifier
) {
    if (recentTracks.isEmpty()) return
    val accent = LocalAccentColor.current
    val rows = recentTracks.chunked(2)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        HomeBentoSectionHeader(
            title = "Recently Added",
            actionLabel = "All songs",
            onActionClick = onSeeAllClick
        )
        rows.forEach { pair ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                pair.forEach { track ->
                    HomeBentoRecentTile(
                        track = track,
                        isPlaying = track.filePath == activeFilePath,
                        accent = accent,
                        onClick = { onSelectTrack(track) },
                        onLongClick = { onTrackLongPressed(track.file) },
                        modifier = Modifier.weight(1f)
                    )
                }
                if (pair.size == 1) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HomeBentoRecentTile(
    track: ScannedMusicItem,
    isPlaying: Boolean,
    accent: Color,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val title = track.displayTitle.ifEmpty { track.title }
    val artist = track.displayArtist.ifBlank { track.artist.ifBlank { "Unknown Artist" } }

    Row(
        modifier = modifier
            .clip(BentoSubTileShape)
            .background(if (isPlaying) accent.copy(alpha = 0.16f) else m3SurfaceContainerLow())
            .border(
                width = 1.dp,
                color = if (isPlaying) accent.copy(alpha = 0.35f) else m3GlassBorder(),
                shape = BentoSubTileShape
            )
            .combinedClickable(
                onClick = onClick,
                onLongClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onLongClick()
                }
            )
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        TrackAlbumThumbnail(
            filePath = track.filePath,
            isCurrentTrack = isPlaying,
            currentTrackArt = null,
            modifier = Modifier.size(44.dp),
            cornerRadius = 11.dp,
            containerColor = m3SurfaceContainerHigh()
        ) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                GlyphMusicNote(color = accent, modifier = Modifier.size(18.dp))
            }
        }
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = if (isPlaying) accent else m3OnSurface(),
                fontFamily = ModernSansFont,
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(1.dp))
            Text(
                text = artist,
                color = m3OnSurfaceVariant(),
                fontFamily = ModernSansFont,
                fontSize = 11.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
internal fun HomeBentoCollectionDuoRow(
    state: HomeBentoState,
    isPeqActive: Boolean,
    isCompressorActive: Boolean,
    onNavigateToPlaylists: () -> Unit,
    onSelectPlaylist: (Playlist) -> Unit,
    onOpenPeq: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = LocalAccentColor.current
    val topPlaylist = state.featuredPlaylists.firstOrNull()
    val dspStatus = when {
        isPeqActive && isCompressorActive -> "PEQ + Dynamics Active"
        isPeqActive -> "10-Band PEQ Active"
        isCompressorActive -> "Dynamics Active"
        else -> "Flat Response"
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(126.dp)
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Left: Playlists Spotlight
        TactileBox(
            onClick = {
                if (topPlaylist != null) onSelectPlaylist(topPlaylist)
                else onNavigateToPlaylists()
            },
            pressedScale = 0.96f,
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .clip(BentoSubTileShape)
                .background(m3SurfaceContainerLow())
                .border(1.dp, m3GlassBorder(), BentoSubTileShape)
                .padding(14.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TrackAlbumThumbnail(
                        filePath = topPlaylist?.trackPaths?.firstOrNull() ?: "",
                        isCurrentTrack = false,
                        currentTrackArt = null,
                        modifier = Modifier.size(38.dp),
                        cornerRadius = 10.dp,
                        containerColor = accent.copy(alpha = 0.14f)
                    ) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            GlyphPlaylists(color = accent, modifier = Modifier.size(18.dp))
                        }
                    }
                    Text(
                        text = "${state.playlistCount}",
                        color = m3OnSurfaceVariant(),
                        fontFamily = OtoMonoFont,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.sp
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                Column {
                    Text(
                        text = topPlaylist?.name ?: "Playlists",
                        color = m3OnSurface(),
                        fontFamily = ModernSansFont,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (topPlaylist != null) {
                            "${topPlaylist.trackPaths.size} songs"
                        } else {
                            "Organize collections"
                        },
                        color = m3OnSurfaceVariant(),
                        fontFamily = ModernSansFont,
                        fontSize = 11.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // Right: DSP Studio Quick Card (keeps PEQ/Dynamics 1 tap away without Home clutter)
        val dspActive = isPeqActive || isCompressorActive
        TactileBox(
            onClick = onOpenPeq,
            pressedScale = 0.96f,
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .clip(BentoSubTileShape)
                .background(if (dspActive) accent.copy(alpha = 0.14f) else m3SurfaceContainerLow())
                .border(
                    width = 1.dp,
                    color = if (dspActive) accent.copy(alpha = 0.30f) else m3GlassBorder(),
                    shape = BentoSubTileShape
                )
                .padding(14.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(accent.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        GlyphEqualizer(color = accent, modifier = Modifier.size(18.dp))
                    }
                    if (dspActive) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(accent)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Column {
                    Text(
                        text = "Audio DSP",
                        color = m3OnSurface(),
                        fontFamily = ModernSansFont,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp,
                        maxLines = 1
                    )
                    Text(
                        text = dspStatus,
                        color = if (dspActive) accent else m3OnSurfaceVariant(),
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

@Composable
internal fun HomeBentoAlbumsRow(
    albums: List<HomeAlbumSummary>,
    onSelectTrack: (ScannedMusicItem) -> Unit,
    modifier: Modifier = Modifier
) {
    if (albums.isEmpty()) return
    val accent = LocalAccentColor.current
    val shown = albums.take(2)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        HomeBentoSectionHeader(title = "Top Albums")
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            shown.forEach { album ->
                TactileBox(
                    onClick = { onSelectTrack(album.representativeTrack) },
                    pressedScale = 0.96f,
                    modifier = Modifier
                        .weight(1f)
                        .clip(BentoSubTileShape)
                        .background(m3SurfaceContainerLow())
                        .border(1.dp, m3GlassBorder(), BentoSubTileShape)
                        .padding(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TrackAlbumThumbnail(
                            filePath = album.representativeTrack.filePath,
                            isCurrentTrack = false,
                            currentTrackArt = null,
                            modifier = Modifier.size(44.dp),
                            cornerRadius = 11.dp,
                            containerColor = m3SurfaceContainerHigh()
                        ) {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                GlyphMusicNote(color = accent, modifier = Modifier.size(18.dp))
                            }
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = album.albumName,
                                color = m3OnSurface(),
                                fontFamily = ModernSansFont,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${album.artistName} • ${album.trackCount} ${if (album.trackCount == 1) "song" else "songs"}",
                                color = m3OnSurfaceVariant(),
                                fontFamily = ModernSansFont,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
            if (shown.size == 1) {
                Spacer(modifier = Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun HomeBentoSectionHeader(
    title: String,
    actionLabel: String? = null,
    onActionClick: (() -> Unit)? = null
) {
    val accent = LocalAccentColor.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            color = m3OnSurface(),
            fontFamily = OtoDisplayFont,
            fontWeight = FontWeight.Bold,
            fontSize = 16.sp
        )
        if (actionLabel != null && onActionClick != null) {
            TactileBox(
                onClick = onActionClick,
                pressedScale = 0.94f,
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(accent.copy(alpha = 0.14f))
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Text(
                    text = actionLabel,
                    color = accent,
                    fontFamily = ModernSansFont,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 11.5.sp
                )
            }
        }
    }
}
