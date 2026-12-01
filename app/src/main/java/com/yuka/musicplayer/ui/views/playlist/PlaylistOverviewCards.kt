package com.yuka.musicplayer.ui.views.playlist

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import com.yuka.musicplayer.ui.components.glyphs.GlyphDelete
import com.yuka.musicplayer.ui.components.glyphs.GlyphEdit
import com.yuka.musicplayer.ui.components.glyphs.GlyphMoreVert
import com.yuka.musicplayer.ui.components.glyphs.GlyphPin
import com.yuka.musicplayer.ui.components.glyphs.GlyphPlaylists
import com.yuka.musicplayer.ui.components.OtoGroupedCard
import com.yuka.musicplayer.ui.components.TrackAlbumThumbnail
import com.yuka.musicplayer.ui.theme.GroupedCardPosition
import com.yuka.musicplayer.ui.theme.ModernSansFont
import com.yuka.musicplayer.ui.theme.OtoRadii
import com.yuka.musicplayer.ui.theme.m3OnSurface
import com.yuka.musicplayer.ui.theme.m3OnSurfaceVariant
import com.yuka.musicplayer.ui.theme.m3SubtleFill
import com.yuka.musicplayer.ui.theme.m3SurfaceContainerHigh
import com.yuka.musicplayer.ui.theme.m3SurfaceContainerLow

@Composable
internal fun PlaylistGridCard(
    playlist: Playlist,
    isPlayingThis: Boolean,
    accent: Color,
    onSelect: () -> Unit,
    onTogglePin: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val firstTrackPath = playlist.trackPaths.firstOrNull() ?: ""
    var showOverflow by remember(playlist.id) { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(OtoRadii.GroupedOuter))
            .background(if (isPlayingThis) accent.copy(alpha = 0.14f) else m3SurfaceContainerLow())
            .then(
                if (isPlayingThis) {
                    Modifier.border(1.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(OtoRadii.GroupedOuter))
                } else Modifier
            )
            .clickable {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                onSelect()
            }
            .padding(10.dp)
    ) {
        TrackAlbumThumbnail(
            filePath = firstTrackPath,
            isCurrentTrack = isPlayingThis,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f),
            cornerRadius = 14.dp,
            containerColor = if (isPlayingThis) accent.copy(alpha = 0.22f) else m3SubtleFill(alpha = 0.08f)
        ) {
            GlyphPlaylists(color = accent, modifier = Modifier.size(34.dp))
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = playlist.name,
                    color = if (isPlayingThis) accent else m3OnSurface(),
                    fontSize = 14.sp,
                    fontFamily = ModernSansFont,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${playlist.trackPaths.size} ${if (playlist.trackPaths.size == 1) "song" else "songs"}",
                    color = m3OnSurfaceVariant(),
                    fontSize = 11.5.sp,
                    fontFamily = ModernSansFont
                )
            }
            Box {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .clickable { showOverflow = true },
                    contentAlignment = Alignment.Center
                ) {
                    GlyphMoreVert(color = m3OnSurfaceVariant(), modifier = Modifier.size(16.dp))
                }
                PlaylistCardOverflowMenu(
                    expanded = showOverflow,
                    playlist = playlist,
                    accent = accent,
                    onDismiss = { showOverflow = false },
                    onTogglePin = onTogglePin,
                    onRename = onRename,
                    onDelete = onDelete
                )
            }
        }
    }
}

@Composable
internal fun PlaylistListCard(
    playlist: Playlist,
    position: GroupedCardPosition,
    isPlayingThis: Boolean,
    accent: Color,
    onSelect: () -> Unit,
    onTogglePin: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val firstTrackPath = playlist.trackPaths.firstOrNull() ?: ""
    var showOverflow by remember(playlist.id) { mutableStateOf(false) }

    OtoGroupedCard(
        position = position,
        containerColor = if (isPlayingThis) accent.copy(alpha = 0.14f) else m3SurfaceContainerLow(),
        onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            onSelect()
        }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TrackAlbumThumbnail(
                filePath = firstTrackPath,
                isCurrentTrack = isPlayingThis,
                modifier = Modifier.size(52.dp),
                cornerRadius = 14.dp,
                containerColor = if (isPlayingThis) accent.copy(alpha = 0.22f) else m3SubtleFill(alpha = 0.08f)
            ) {
                GlyphPlaylists(color = accent, modifier = Modifier.size(24.dp))
            }

            Spacer(modifier = Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = playlist.name,
                        color = if (isPlayingThis) accent else m3OnSurface(),
                        fontSize = 15.sp,
                        fontFamily = ModernSansFont,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (playlist.isPinned) {
                        Spacer(modifier = Modifier.width(6.dp))
                        GlyphPin(color = accent, modifier = Modifier.size(13.dp))
                    }
                    if (isPlayingThis) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(accent.copy(alpha = 0.22f))
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = "PLAYING",
                                color = accent,
                                fontSize = 8.5.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = ModernSansFont
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = "${playlist.trackPaths.size} ${if (playlist.trackPaths.size == 1) "song" else "songs"}",
                    color = m3OnSurfaceVariant(),
                    fontSize = 12.sp,
                    fontFamily = ModernSansFont
                )
            }

            Box {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .clickable { showOverflow = true },
                    contentAlignment = Alignment.Center
                ) {
                    GlyphMoreVert(color = m3OnSurfaceVariant(), modifier = Modifier.size(18.dp))
                }
                PlaylistCardOverflowMenu(
                    expanded = showOverflow,
                    playlist = playlist,
                    accent = accent,
                    onDismiss = { showOverflow = false },
                    onTogglePin = onTogglePin,
                    onRename = onRename,
                    onDelete = onDelete
                )
            }
        }
    }
}

@Composable
internal fun PlaylistCardOverflowMenu(
    expanded: Boolean,
    playlist: Playlist,
    accent: Color,
    onDismiss: () -> Unit,
    onTogglePin: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit
) {
    val destructiveRed = Color(0xFFFF5252)
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        modifier = Modifier.background(m3SurfaceContainerHigh())
    ) {
        DropdownMenuItem(
            text = {
                Text(
                    text = if (playlist.isPinned) "Unpin Playlist" else "Pin to Top",
                    color = m3OnSurface(),
                    fontSize = 13.5.sp,
                    fontFamily = ModernSansFont
                )
            },
            leadingIcon = {
                GlyphPin(
                    color = if (playlist.isPinned) accent else m3OnSurfaceVariant(),
                    modifier = Modifier.size(16.dp)
                )
            },
            onClick = {
                onDismiss()
                onTogglePin()
            }
        )
        DropdownMenuItem(
            text = {
                Text(
                    text = "Rename",
                    color = m3OnSurface(),
                    fontSize = 13.5.sp,
                    fontFamily = ModernSansFont
                )
            },
            leadingIcon = { GlyphEdit(color = m3OnSurfaceVariant(), modifier = Modifier.size(16.dp)) },
            onClick = {
                onDismiss()
                onRename()
            }
        )
        DropdownMenuItem(
            text = {
                Text(
                    text = "Delete Playlist",
                    color = destructiveRed,
                    fontSize = 13.5.sp,
                    fontFamily = ModernSansFont
                )
            },
            leadingIcon = { GlyphDelete(color = destructiveRed, modifier = Modifier.size(16.dp)) },
            onClick = {
                onDismiss()
                onDelete()
            }
        )
    }
}
