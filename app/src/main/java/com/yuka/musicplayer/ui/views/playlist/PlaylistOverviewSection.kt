package com.yuka.musicplayer.ui.views.playlist

import androidx.compose.animation.AnimatedContent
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yuka.musicplayer.model.Playlist
import com.yuka.musicplayer.model.PlaylistSortField
import com.yuka.musicplayer.model.SortOrder
import com.yuka.musicplayer.model.sortPlaylists
import com.yuka.musicplayer.ui.components.glyphs.GlyphAdd
import com.yuka.musicplayer.ui.components.glyphs.GlyphGrid
import com.yuka.musicplayer.ui.components.glyphs.GlyphList
import com.yuka.musicplayer.ui.components.glyphs.GlyphPlaylists
import com.yuka.musicplayer.ui.components.LocalListScrollStateFlow
import com.yuka.musicplayer.ui.components.OtoTonalButton
import com.yuka.musicplayer.ui.components.glyphs.TactileBox
import com.yuka.musicplayer.ui.components.nav.OtoLiquidGlassTopHeaderOverlay
import com.yuka.musicplayer.ui.components.rememberGridScrollStateFlow
import com.yuka.musicplayer.ui.components.rememberListScrollStateFlow
import com.yuka.musicplayer.ui.dialogs.CatalogSortModalSheet
import com.yuka.musicplayer.ui.dialogs.CatalogSortPill
import com.yuka.musicplayer.ui.theme.LocalAccentColor
import com.yuka.musicplayer.ui.theme.ModernSansFont
import com.yuka.musicplayer.ui.theme.OtoMotion
import com.yuka.musicplayer.ui.theme.OtoRadii
import com.yuka.musicplayer.ui.theme.m3OnSurfaceVariant
import com.yuka.musicplayer.ui.theme.m3SurfaceContainerHigh
import com.yuka.musicplayer.ui.theme.resolveGroupedPosition
import com.yuka.musicplayer.ui.theme.resolveOnAccentColor

@Composable
internal fun PlaylistOverviewSection(
    playlists: List<Playlist>,
    activePlayingPlaylistId: String?,
    onCreatePlaylistClick: () -> Unit,
    onSelectPlaylist: (String) -> Unit,
    onTogglePinPlaylist: (Playlist) -> Unit,
    onRenamePlaylistClick: (Playlist) -> Unit,
    onDeletePlaylistClick: (Playlist) -> Unit,
    topContentPadding: Dp = 0.dp,
    bottomContentPadding: Dp = 0.dp,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val accent = LocalAccentColor.current
    val onAccent = resolveOnAccentColor(accent)
    val density = LocalDensity.current
    var isGridMode by rememberSaveable { mutableStateOf(false) }
    var sortField by rememberSaveable { mutableStateOf(PlaylistSortField.NAME) }
    var sortOrder by rememberSaveable { mutableStateOf(SortOrder.ASCENDING) }
    var showSortSheet by remember { mutableStateOf(false) }
    val sortedPlaylists = remember(playlists, sortField, sortOrder) {
        sortPlaylists(playlists, sortField, sortOrder)
    }
    var headerHeightPx by remember { mutableIntStateOf(0) }
    val headerContentTopPad = if (headerHeightPx > 0) {
        with(density) { headerHeightPx.toDp() } + 8.dp
    } else {
        topContentPadding + 68.dp
    }

    Box(modifier = modifier.fillMaxSize()) {
        if (sortedPlaylists.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = headerContentTopPad, bottom = bottomContentPadding, start = 16.dp, end = 16.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    GlyphPlaylists(
                        color = m3OnSurfaceVariant().copy(alpha = 0.40f),
                        modifier = Modifier.size(54.dp)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "No playlists created yet",
                        color = m3OnSurfaceVariant(),
                        fontSize = 15.sp,
                        fontFamily = ModernSansFont
                    )
                    Spacer(modifier = Modifier.height(18.dp))
                    OtoTonalButton(
                        text = "New Playlist",
                        onClick = onCreatePlaylistClick,
                        filled = true,
                        leadingIcon = {
                            GlyphAdd(
                                color = onAccent,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    )
                }
            }
        } else {
            AnimatedContent(
                targetState = isGridMode,
                transitionSpec = { OtoMotion.microFadeScaleTransition(0.96f) },
                label = "playlistGridListTransition",
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp)
            ) { gridMode ->
                if (gridMode) {
                    val gridState = rememberLazyGridState()
                    val gridScrollFlow = rememberGridScrollStateFlow(gridState)
                    CompositionLocalProvider(LocalListScrollStateFlow provides gridScrollFlow) {
                        LazyVerticalGrid(
                            state = gridState,
                            columns = GridCells.Fixed(2),
                            modifier = Modifier.fillMaxSize(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            contentPadding = PaddingValues(top = headerContentTopPad, bottom = bottomContentPadding + 16.dp)
                        ) {
                            items(
                                items = sortedPlaylists,
                                key = { it.id },
                                contentType = { "playlist_grid_card" }
                            ) { playlist ->
                                PlaylistGridCard(
                                    playlist = playlist,
                                    isPlayingThis = activePlayingPlaylistId == playlist.id,
                                    accent = accent,
                                    onSelect = { onSelectPlaylist(playlist.id) },
                                    onTogglePin = { onTogglePinPlaylist(playlist) },
                                    onRename = { onRenamePlaylistClick(playlist) },
                                    onDelete = { onDeletePlaylistClick(playlist) }
                                )
                            }
                        }
                    }
                } else {
                    val listState = rememberLazyListState()
                    val listScrollFlow = rememberListScrollStateFlow(listState)
                    CompositionLocalProvider(LocalListScrollStateFlow provides listScrollFlow) {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(top = headerContentTopPad, bottom = bottomContentPadding + 16.dp),
                            verticalArrangement = Arrangement.spacedBy(OtoRadii.GroupedGap)
                        ) {
                            itemsIndexed(
                                items = sortedPlaylists,
                                key = { _, it -> it.id },
                                contentType = { _, _ -> "playlist_card_row" }
                            ) { index, playlist ->
                                PlaylistListCard(
                                    playlist = playlist,
                                    position = resolveGroupedPosition(index, sortedPlaylists.size),
                                    isPlayingThis = activePlayingPlaylistId == playlist.id,
                                    accent = accent,
                                    onSelect = { onSelectPlaylist(playlist.id) },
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

        OtoLiquidGlassTopHeaderOverlay(
            topContentPadding = topContentPadding,
            onControlsHeightChangedPx = { headerHeightPx = it },
            modifier = Modifier.align(Alignment.TopCenter)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 2.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "${playlists.size} ${if (playlists.size == 1) "playlist" else "playlists"}",
                    color = m3OnSurfaceVariant(),
                    fontSize = 12.sp,
                    fontFamily = ModernSansFont,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CatalogSortPill(
                        label = sortField.displayName,
                        sortOrder = sortOrder,
                        accent = accent,
                        onClick = { showSortSheet = true },
                        modifier = Modifier.weight(1f, fill = false)
                    )

                    Spacer(modifier = Modifier.width(8.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TactileBox(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onCreatePlaylistClick()
                            },
                            pressedScale = 0.94f,
                            contentPadding = PaddingValues(horizontal = 14.dp),
                            modifier = Modifier
                                .height(36.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(accent)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                GlyphAdd(color = onAccent, modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = "New Playlist",
                                    color = onAccent,
                                    fontSize = 12.sp,
                                    fontFamily = ModernSansFont,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }

                        TactileBox(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                isGridMode = !isGridMode
                            },
                            pressedScale = 0.90f,
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(m3SurfaceContainerHigh().copy(alpha = 0.96f))
                        ) {
                            if (isGridMode) {
                                GlyphList(color = accent, modifier = Modifier.size(16.dp))
                            } else {
                                GlyphGrid(color = m3OnSurfaceVariant(), modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }
        }

        CatalogSortModalSheet(
            visible = showSortSheet,
            eyebrow = "PLAYLISTS",
            title = "Sort Playlists",
            description = "Pinned playlists always stay at the top",
            fields = PlaylistSortField.values().toList(),
            fieldLabel = { it.displayName },
            currentField = sortField,
            currentOrder = sortOrder,
            onDismissRequest = { showSortSheet = false },
            onApplySort = { nextField, nextOrder ->
                sortField = nextField
                sortOrder = nextOrder
            }
        )
    }
}
