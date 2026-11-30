package com.yuka.musicplayer.ui.views

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yuka.musicplayer.model.Playlist
import com.yuka.musicplayer.model.TrackInfo
import com.yuka.musicplayer.ui.components.*
import com.yuka.musicplayer.ui.theme.LocalAccentColor
import com.yuka.musicplayer.ui.theme.ModernSansFont
import com.yuka.musicplayer.ui.theme.OtoRadii
import com.yuka.musicplayer.ui.theme.m3OnSurface
import com.yuka.musicplayer.ui.theme.m3OnSurfaceVariant
import com.yuka.musicplayer.ui.theme.m3SubtleFill
import com.yuka.musicplayer.ui.theme.m3SurfaceContainerHigh
import com.yuka.musicplayer.ui.theme.m3SurfaceContainerLow
import com.yuka.musicplayer.ui.theme.otoInputTextStyle
import com.yuka.musicplayer.ui.theme.resolveGroupedPosition
import com.yuka.musicplayer.util.TrackAlbumThumbnail

private val PlaylistSearchPillShape = RoundedCornerShape(24.dp)

@Composable
internal fun PlaylistOverviewSection(
    filteredPlaylists: List<Playlist>,
    playlistSearchQuery: String,
    onPlaylistSearchQueryChange: (String) -> Unit,
    activePlayingPlaylistId: String?,
    currentTrack: TrackInfo?,
    onCreatePlaylistClick: () -> Unit,
    onSelectPlaylist: (String) -> Unit,
    onTogglePinPlaylist: (Playlist) -> Unit,
    onRenamePlaylistClick: (Playlist) -> Unit,
    onDeletePlaylistClick: (Playlist) -> Unit,
    bottomContentPadding: Dp = 0.dp,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val focusManager = LocalFocusManager.current
    val accent = LocalAccentColor.current
    var isGridMode by rememberSaveable { mutableStateOf(false) }
    var searchBounds by remember { mutableStateOf<Rect?>(null) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .dismissFocusOnOutsideTap(focusManager = focusManager, activeInputBoundsProvider = { searchBounds })
            .padding(horizontal = 16.dp, vertical = 6.dp)
    ) {
        // M3E Search Bar Pill with "+ New" Tonal Action
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .trackFocusBounds { searchBounds = it }
                .height(48.dp)
                .clip(PlaylistSearchPillShape)
                .background(m3SurfaceContainerLow())
                .border(1.dp, m3SubtleFill(alpha = 0.14f), PlaylistSearchPillShape)
                .padding(start = 16.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            GlyphSearch(color = accent, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(12.dp))

            Box(modifier = Modifier.weight(1f)) {
                if (playlistSearchQuery.isEmpty()) {
                    Text(
                        text = "Search playlists...",
                        color = m3OnSurfaceVariant().copy(alpha = 0.65f),
                        fontSize = 14.sp,
                        fontFamily = ModernSansFont
                    )
                }
                BasicTextField(
                    value = playlistSearchQuery,
                    onValueChange = onPlaylistSearchQueryChange,
                    modifier = Modifier.fillMaxWidth(),
                    textStyle = otoInputTextStyle(
                        color = m3OnSurface(),
                        fontSize = 14.sp,
                        fontFamily = ModernSansFont
                    ),
                    singleLine = true,
                    cursorBrush = SolidColor(accent)
                )
            }

            if (playlistSearchQuery.isNotEmpty()) {
                TactileBox(
                    onClick = { onPlaylistSearchQueryChange("") },
                    pressedScale = 0.85f,
                    modifier = Modifier.size(32.dp).clip(CircleShape)
                ) {
                    GlyphClose(color = m3OnSurfaceVariant(), modifier = Modifier.size(15.dp))
                }
                Spacer(modifier = Modifier.width(4.dp))
            }

            // "+ New" Playlist Pill
            TactileBox(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onCreatePlaylistClick()
                },
                pressedScale = 0.94f,
                modifier = Modifier
                    .height(36.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(accent.copy(alpha = 0.16f))
                    .padding(horizontal = 12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    GlyphAdd(color = accent, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "New",
                        color = accent,
                        fontSize = 12.sp,
                        fontFamily = ModernSansFont,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Oto ea.xml style Control Row: Playlist count | Grid/List toggle
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "${filteredPlaylists.size} ${if (filteredPlaylists.size == 1) "playlist" else "playlists"}",
                color = m3OnSurfaceVariant(),
                fontSize = 12.5.sp,
                fontFamily = ModernSansFont,
                fontWeight = FontWeight.Medium
            )

            TactileBox(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    isGridMode = !isGridMode
                },
                pressedScale = 0.90f,
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(m3SurfaceContainerLow())
            ) {
                if (isGridMode) {
                    GlyphList(color = accent, modifier = Modifier.size(16.dp))
                } else {
                    GlyphGrid(color = m3OnSurfaceVariant(), modifier = Modifier.size(16.dp))
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        if (filteredPlaylists.isEmpty()) {
            Box(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    GlyphPlaylists(
                        color = m3OnSurfaceVariant().copy(alpha = 0.40f),
                        modifier = Modifier.size(54.dp)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = if (playlistSearchQuery.isNotEmpty()) "No matching playlists" else "No playlists created yet",
                        color = m3OnSurfaceVariant(),
                        fontSize = 15.sp,
                        fontFamily = ModernSansFont
                    )
                    if (playlistSearchQuery.isEmpty()) {
                        Spacer(modifier = Modifier.height(18.dp))
                        OtoTonalButton(
                            text = "New Playlist",
                            onClick = onCreatePlaylistClick,
                            filled = true,
                            leadingIcon = {
                                GlyphAdd(
                                    color = com.yuka.musicplayer.ui.theme.resolveOnAccentColor(accent),
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        )
                    }
                }
            }
        } else {
            AnimatedContent(
                targetState = isGridMode,
                transitionSpec = {
                    com.yuka.musicplayer.ui.theme.OtoMotion.microFadeScaleTransition(0.96f)
                },
                label = "playlistGridListTransition",
                modifier = Modifier.fillMaxWidth().weight(1f)
            ) { gridMode ->
                if (gridMode) {
                    // Oto 2-Column Grid Mode
                    val gridState = rememberLazyGridState()
                    val gridScrollFlow = rememberGridScrollStateFlow(gridState)
                    CompositionLocalProvider(LocalListScrollStateFlow provides gridScrollFlow) {
                        LazyVerticalGrid(
                            state = gridState,
                            columns = GridCells.Fixed(2),
                            modifier = Modifier.fillMaxSize(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            contentPadding = PaddingValues(bottom = bottomContentPadding + 16.dp)
                        ) {
                items(
                    items = filteredPlaylists,
                    key = { it.id },
                    contentType = { "playlist_grid_card" }
                ) { playlist ->
                    val isPlayingThis = activePlayingPlaylistId == playlist.id
                    val firstTrackPath = playlist.trackPaths.firstOrNull() ?: ""
                    var showOverflow by remember(playlist.id) { mutableStateOf(false) }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(OtoRadii.GroupedOuter))
                            .background(if (isPlayingThis) accent.copy(alpha = 0.14f) else m3SurfaceContainerLow())
                            .then(
                                if (isPlayingThis) {
                                    Modifier.border(
                                        1.dp,
                                        accent.copy(alpha = 0.35f),
                                        RoundedCornerShape(OtoRadii.GroupedOuter)
                                    )
                                } else {
                                    Modifier
                                }
                            )
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onSelectPlaylist(playlist.id)
                            }
                            .padding(10.dp)
                    ) {
                        TrackAlbumThumbnail(
                            filePath = firstTrackPath,
                            isCurrentTrack = isPlayingThis,
                            currentTrackArt = if (isPlayingThis) currentTrack?.coverArt else null,
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(1f),
                            cornerRadius = 14.dp,
                            containerColor = m3SurfaceContainerHigh()
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        if (isPlayingThis) accent.copy(alpha = 0.22f) else m3SubtleFill(alpha = 0.08f)
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                GlyphPlaylists(color = accent, modifier = Modifier.size(34.dp))
                            }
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
                                    onTogglePin = { onTogglePinPlaylist(playlist) },
                                    onRename = { onRenamePlaylistClick(playlist) },
                                    onDelete = { onDeletePlaylistClick(playlist) }
                                )
                            }
                        }
                    }
                }
            }
                    }
                } else {
                    // M3E Grouped List Mode
                    val listState = rememberLazyListState()
                    val listScrollFlow = rememberListScrollStateFlow(listState)
                    CompositionLocalProvider(LocalListScrollStateFlow provides listScrollFlow) {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(bottom = bottomContentPadding + 16.dp),
                            verticalArrangement = Arrangement.spacedBy(OtoRadii.GroupedGap)
                        ) {
                itemsIndexed(
                    items = filteredPlaylists,
                    key = { _, it -> it.id },
                    contentType = { _, _ -> "playlist_card_row" }
                ) { index, playlist ->
                    val isPlayingThis = activePlayingPlaylistId == playlist.id
                    val firstTrackPath = playlist.trackPaths.firstOrNull() ?: ""
                    var showOverflow by remember(playlist.id) { mutableStateOf(false) }

                    OtoGroupedCard(
                        position = resolveGroupedPosition(index, filteredPlaylists.size),
                        containerColor = if (isPlayingThis) accent.copy(alpha = 0.14f) else m3SurfaceContainerLow(),
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onSelectPlaylist(playlist.id)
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
                                currentTrackArt = if (isPlayingThis) currentTrack?.coverArt else null,
                                modifier = Modifier.size(52.dp),
                                cornerRadius = 14.dp,
                                containerColor = m3SurfaceContainerHigh()
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(
                                            if (isPlayingThis) accent.copy(alpha = 0.22f) else m3SubtleFill(alpha = 0.08f)
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    GlyphPlaylists(color = accent, modifier = Modifier.size(24.dp))
                                }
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

                            // Clean Single Overflow Menu Button (replaces crowded inline icons & GlyphClipboard)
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
                                    onTogglePin = { onTogglePinPlaylist(playlist) },
                                    onRename = { onRenamePlaylistClick(playlist) },
                                    onDelete = { onDeletePlaylistClick(playlist) }
                                )
                            }
                        }
                    }
                }
            }
            }
                    }
        }
    }
}
}

@Composable
private fun PlaylistCardOverflowMenu(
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
            leadingIcon = {
                GlyphEdit(color = m3OnSurfaceVariant(), modifier = Modifier.size(16.dp))
            },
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
            leadingIcon = {
                GlyphDelete(color = destructiveRed, modifier = Modifier.size(16.dp))
            },
            onClick = {
                onDismiss()
                onDelete()
            }
        )
    }
}
