package com.yuka.musicplayer.ui.views.home

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yuka.musicplayer.model.Playlist
import com.yuka.musicplayer.model.ScannedMusicItem
import com.yuka.musicplayer.ui.components.AlbumArtCollage
import com.yuka.musicplayer.ui.components.TrackAlbumThumbnail
import com.yuka.musicplayer.ui.components.glyphs.GlyphAlbum
import com.yuka.musicplayer.ui.components.glyphs.GlyphMusicNote
import com.yuka.musicplayer.ui.components.glyphs.GlyphPlay
import com.yuka.musicplayer.ui.components.glyphs.GlyphPlaylists
import com.yuka.musicplayer.ui.components.glyphs.TactileBox
import com.yuka.musicplayer.ui.theme.LocalAccentPalette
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
import java.io.File

@Composable
internal fun HomeBentoAlbumsRow(
    albums: List<HomeAlbumSummary>,
    onOpenAlbum: (String) -> Unit,
    onOpenAlbumsOverlay: () -> Unit,
    onPlayAlbumTracks: (List<ScannedMusicItem>) -> Unit,
    onSelectTrack: (ScannedMusicItem) -> Unit,
    modifier: Modifier = Modifier
) {
    if (albums.isEmpty()) return
    val palette = LocalAccentPalette.current
    val accent = palette.primary
    val onAccent = resolveOnAccentColor(accent)
    val outerShape = RoundedCornerShape(BentoGridTokens.OUTER_RADIUS_DP.dp)
    val innerArtShape = RoundedCornerShape(BentoGridTokens.INNER_PILL_RADIUS_DP.dp)
    val shown = albums.take(3)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(BentoGridTokens.GUTTER_DP.dp)
    ) {
        HomeBentoSectionHeader(
            title = "Top Albums",
            actionLabel = "All albums",
            onActionClick = onOpenAlbumsOverlay
        )

        if (shown.size >= 3) {
            val leadAlbum = shown[0]
            val sideAlbums = listOf(shown[1], shown[2])
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(226.dp),
                horizontalArrangement = Arrangement.spacedBy(BentoGridTokens.GUTTER_DP.dp)
            ) {
                BentoFeaturedAlbumCard(
                    album = leadAlbum,
                    accent = accent,
                    onAccent = onAccent,
                    outerShape = outerShape,
                    innerArtShape = innerArtShape,
                    onOpenAlbum = onOpenAlbum,
                    onPlayAlbumTracks = onPlayAlbumTracks,
                    onSelectTrack = onSelectTrack,
                    modifier = Modifier
                        .weight(1.04f)
                        .fillMaxHeight()
                )
                Column(
                    modifier = Modifier
                        .weight(0.96f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(BentoGridTokens.GUTTER_DP.dp)
                ) {
                    sideAlbums.forEach { album ->
                        BentoCompactAlbumCard(
                            album = album,
                            accent = accent,
                            outerShape = outerShape,
                            onOpenAlbum = onOpenAlbum,
                            onPlayAlbumTracks = onPlayAlbumTracks,
                            onSelectTrack = onSelectTrack,
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                        )
                    }
                }
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(BentoGridTokens.GUTTER_DP.dp)
            ) {
                shown.forEach { album ->
                    BentoFeaturedAlbumCard(
                        album = album,
                        accent = accent,
                        onAccent = onAccent,
                        outerShape = outerShape,
                        innerArtShape = innerArtShape,
                        onOpenAlbum = onOpenAlbum,
                        onPlayAlbumTracks = onPlayAlbumTracks,
                        onSelectTrack = onSelectTrack,
                        modifier = Modifier
                            .weight(1f)
                            .height(198.dp)
                    )
                }
                if (shown.size == 1) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun BentoFeaturedAlbumCard(
    album: HomeAlbumSummary,
    accent: Color,
    onAccent: Color,
    outerShape: RoundedCornerShape,
    innerArtShape: RoundedCornerShape,
    onOpenAlbum: (String) -> Unit,
    onPlayAlbumTracks: (List<ScannedMusicItem>) -> Unit,
    onSelectTrack: (ScannedMusicItem) -> Unit,
    modifier: Modifier = Modifier
) {
    val metricLabel = if (album.playCount > 0) {
        "${album.playCount} ${if (album.playCount == 1) "play" else "plays"}"
    } else {
        "${album.trackCount} ${if (album.trackCount == 1) "track" else "tracks"}"
    }
    TactileBox(
        onClick = {
            if (album.albumKey.isNotEmpty()) onOpenAlbum(album.albumKey)
            else onSelectTrack(album.representativeTrack)
        },
        pressedScale = 0.96f,
        contentPadding = PaddingValues(10.dp),
        modifier = modifier
            .clip(outerShape)
            .background(m3SurfaceContainerLow())
            .border(1.dp, m3GlassBorder(), outerShape)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                TrackAlbumThumbnail(
                    filePath = album.representativeTrack.filePath,
                    isCurrentTrack = false,
                    knownLastModified = album.representativeTrack.dateModified,
                    highResCard = true,
                    modifier = Modifier.fillMaxSize(),
                    cornerRadius = BentoGridTokens.INNER_PILL_RADIUS_DP.dp,
                    containerColor = m3SurfaceContainerHigh()
                ) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        GlyphAlbum(color = accent, modifier = Modifier.size(32.dp), filled = true)
                    }
                }
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(6.dp)
                        .clip(innerArtShape)
                        .background(Color.Black.copy(alpha = 0.62f))
                        .padding(horizontal = 7.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = metricLabel,
                        color = Color.White,
                        fontFamily = OtoMonoFont,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 10.sp,
                        maxLines = 1
                    )
                }
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(6.dp)
                ) {
                    TactileBox(
                        onClick = {
                            val tracks = album.tracks.ifEmpty { listOf(album.representativeTrack) }
                            onPlayAlbumTracks(tracks)
                        },
                        pressedScale = 0.88f,
                        contentPadding = PaddingValues(0.dp),
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(accent)
                    ) {
                        GlyphPlay(color = onAccent, modifier = Modifier.size(14.dp), filled = true)
                    }
                }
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
            Text(
                text = album.artistName,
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
private fun BentoCompactAlbumCard(
    album: HomeAlbumSummary,
    accent: Color,
    outerShape: RoundedCornerShape,
    onOpenAlbum: (String) -> Unit,
    onPlayAlbumTracks: (List<ScannedMusicItem>) -> Unit,
    onSelectTrack: (ScannedMusicItem) -> Unit,
    modifier: Modifier = Modifier
) {
    val metricLabel = if (album.playCount > 0) {
        "${album.playCount}p"
    } else {
        "${album.trackCount}t"
    }
    TactileBox(
        onClick = {
            if (album.albumKey.isNotEmpty()) onOpenAlbum(album.albumKey)
            else onSelectTrack(album.representativeTrack)
        },
        pressedScale = 0.96f,
        contentPadding = PaddingValues(10.dp),
        modifier = modifier
            .clip(outerShape)
            .background(m3SurfaceContainerLow())
            .border(1.dp, m3GlassBorder(), outerShape)
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TrackAlbumThumbnail(
                filePath = album.representativeTrack.filePath,
                isCurrentTrack = false,
                knownLastModified = album.representativeTrack.dateModified,
                highResCard = true,
                modifier = Modifier.size(56.dp),
                cornerRadius = 12.dp,
                containerColor = m3SurfaceContainerHigh()
            ) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    GlyphAlbum(color = accent, modifier = Modifier.size(22.dp), filled = true)
                }
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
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
                    text = album.artistName,
                    color = m3OnSurfaceVariant(),
                    fontFamily = ModernSansFont,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(3.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = metricLabel,
                        color = accent,
                        fontFamily = OtoMonoFont,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 10.sp
                    )
                    TactileBox(
                        onClick = {
                            val tracks = album.tracks.ifEmpty { listOf(album.representativeTrack) }
                            onPlayAlbumTracks(tracks)
                        },
                        pressedScale = 0.88f,
                        contentPadding = PaddingValues(0.dp),
                        modifier = Modifier
                            .size(22.dp)
                            .clip(CircleShape)
                            .background(accent.copy(alpha = 0.16f))
                    ) {
                        GlyphPlay(color = accent, modifier = Modifier.size(11.dp), filled = true)
                    }
                }
            }
        }
    }
}

@Composable
internal fun HomeBentoRecentGrid(
    recentTracks: List<ScannedMusicItem>,
    featuredPlaylists: List<Playlist>,
    playlistCount: Int,
    activeFilePath: String?,
    onNavigateToPlaylists: () -> Unit,
    onSelectPlaylist: (Playlist) -> Unit,
    onSelectTrack: (ScannedMusicItem) -> Unit,
    onTrackLongPressed: (File) -> Unit,
    modifier: Modifier = Modifier
) {
    if (recentTracks.isEmpty() && featuredPlaylists.isEmpty()) return
    val palette = LocalAccentPalette.current
    val accent = palette.primary
    val secondary = palette.secondary
    val outerShape = RoundedCornerShape(BentoGridTokens.OUTER_RADIUS_DP.dp)
    val tileShape = RoundedCornerShape(16.dp)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Recently Added — 2x2 Bento tiles with ZERO "See all" clutter
        if (recentTracks.isNotEmpty()) {
            val recentPairs = recentTracks.take(4).chunked(2)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(outerShape)
                    .background(m3SurfaceContainerLow())
                    .border(1.dp, m3GlassBorder(), outerShape)
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                HomeBentoSectionHeader(title = "Recently Added")
                recentPairs.forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        pair.forEach { track ->
                            HomeBentoRecentTile(
                                track = track,
                                isPlaying = track.filePath == activeFilePath,
                                accent = accent,
                                tileShape = tileShape,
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

        // Playlists — True 2-column Bento grid
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(outerShape)
                .background(m3SurfaceContainerLow())
                .border(1.dp, m3GlassBorder(), outerShape)
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            HomeBentoSectionHeader(
                title = "Playlists",
                actionLabel = "All ($playlistCount)",
                onActionClick = onNavigateToPlaylists
            )
            if (featuredPlaylists.isEmpty()) {
                TactileBox(
                    onClick = onNavigateToPlaylists,
                    pressedScale = 0.97f,
                    contentPadding = PaddingValues(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(tileShape)
                        .background(m3SubtleFill(0.06f))
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(secondary.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            GlyphPlaylists(color = secondary, modifier = Modifier.size(18.dp))
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Create your first playlist",
                                color = m3OnSurface(),
                                fontFamily = ModernSansFont,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.5.sp
                            )
                            Text(
                                text = "Curate albums, moods, or Quick Mix saves",
                                color = m3OnSurfaceVariant(),
                                fontFamily = ModernSansFont,
                                fontSize = 11.5.sp
                            )
                        }
                    }
                }
            } else {
                val playlistPairs = featuredPlaylists.take(4).chunked(2)
                playlistPairs.forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        pair.forEach { playlist ->
                            TactileBox(
                                onClick = { onSelectPlaylist(playlist) },
                                pressedScale = 0.96f,
                                contentPadding = PaddingValues(10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(tileShape)
                                    .background(m3SubtleFill(0.06f))
                                    .border(
                                        1.dp,
                                        if (playlist.isPinned) secondary.copy(alpha = 0.28f) else Color.Transparent,
                                        tileShape
                                    )
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    AlbumArtCollage(
                                        coverPaths = playlist.trackPaths.take(4),
                                        accent = secondary,
                                        modifier = Modifier.size(44.dp),
                                        shape = RoundedCornerShape(11.dp),
                                        singleCoverCornerRadius = 11.dp,
                                        containerColor = m3SurfaceContainerHigh(),
                                        emptyContent = {
                                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                                GlyphPlaylists(color = secondary, modifier = Modifier.size(18.dp))
                                            }
                                        },
                                        singleFallbackContent = {
                                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                                GlyphPlaylists(color = secondary, modifier = Modifier.size(18.dp))
                                            }
                                        },
                                        quarterFallbackContent = {
                                            Box(Modifier.fillMaxSize().background(m3SubtleFill(0.08f)))
                                        }
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = playlist.name,
                                            color = m3OnSurface(),
                                            fontFamily = ModernSansFont,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 13.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${playlist.trackPaths.size} ${if (playlist.trackPaths.size == 1) "song" else "songs"}",
                                            color = if (playlist.isPinned) secondary else m3OnSurfaceVariant(),
                                            fontFamily = ModernSansFont,
                                            fontSize = 11.sp,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                        if (pair.size == 1) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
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
    tileShape: RoundedCornerShape,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val title = track.displayTitle.ifEmpty { track.title }
    val artist = track.displayArtist.ifBlank { track.artist.ifBlank { "Unknown Artist" } }

    Row(
        modifier = modifier
            .clip(tileShape)
            .background(if (isPlaying) accent.copy(alpha = 0.16f) else m3SubtleFill(0.05f))
            .border(
                width = 1.dp,
                color = if (isPlaying) accent.copy(alpha = 0.34f) else Color.Transparent,
                shape = tileShape
            )
            .combinedClickable(
                onClick = onClick,
                onLongClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onLongClick()
                }
            )
            .padding(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        TrackAlbumThumbnail(
            filePath = track.filePath,
            isCurrentTrack = isPlaying,
            knownLastModified = track.dateModified,
            highResCard = true,
            modifier = Modifier.size(44.dp),
            cornerRadius = 10.dp,
            containerColor = m3SurfaceContainerHigh()
        ) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                GlyphMusicNote(color = accent, modifier = Modifier.size(16.dp))
            }
        }
        Spacer(modifier = Modifier.width(8.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = if (isPlaying) accent else m3OnSurface(),
                fontFamily = ModernSansFont,
                fontWeight = FontWeight.SemiBold,
                fontSize = 12.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = artist,
                color = m3OnSurfaceVariant(),
                fontFamily = ModernSansFont,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun HomeBentoSectionHeader(
    title: String,
    actionLabel: String? = null,
    onActionClick: (() -> Unit)? = null
) {
    val accent = LocalAccentPalette.current.primary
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
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(accent.copy(alpha = 0.14f))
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
