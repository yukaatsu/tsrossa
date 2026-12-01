package com.yuka.musicplayer.ui.views.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yuka.musicplayer.model.Playlist
import com.yuka.musicplayer.model.ScannedMusicItem
import com.yuka.musicplayer.model.TrackInfo
import com.yuka.musicplayer.ui.common.StableList
import com.yuka.musicplayer.ui.common.StableRef
import com.yuka.musicplayer.ui.components.glyphs.GlyphFolder
import com.yuka.musicplayer.ui.components.glyphs.GlyphMusicNote
import com.yuka.musicplayer.ui.components.LocalListScrollStateFlow
import com.yuka.musicplayer.ui.components.OtoTonalButton
import com.yuka.musicplayer.ui.components.nav.OtoLiquidGlassTopHeaderOverlay
import com.yuka.musicplayer.ui.components.rememberListScrollStateFlow
import com.yuka.musicplayer.ui.theme.LocalAccentColor
import com.yuka.musicplayer.ui.theme.ModernSansFont
import com.yuka.musicplayer.ui.theme.OtoDisplayFont
import com.yuka.musicplayer.ui.theme.m3GlassBorder
import com.yuka.musicplayer.ui.theme.m3OnSurface
import com.yuka.musicplayer.ui.theme.m3OnSurfaceVariant
import com.yuka.musicplayer.ui.theme.m3SurfaceContainerLow
import com.yuka.musicplayer.ui.theme.resolveOnAccentColor
import java.io.File

/**
 * Clean Oto Music-inspired Bento Grid Home Dashboard:
 * - Zero redundant Audio Engine / DAC hardware clutter or FLAC format badges.
 * - Balanced ~1-screen Bento composition: Quick Mix Hero + Songs/Folders counters,
 *   Recently Added 2x2 tiles, Playlists & DSP Studio duo, and Top Albums.
 */
@Composable
internal fun HomeDashboardView(
    scannedItemsState: StableList<ScannedMusicItem>,
    playlistsState: StableList<Playlist>,
    currentTrackState: StableRef<TrackInfo?>,
    isPeqActive: Boolean,
    isCompressorActive: Boolean,
    onOpenStatistics: () -> Unit = {},
    onOpenAlbumDetail: (String) -> Unit = {},
    onOpenAlbumsOverlay: () -> Unit = {},
    onPlayAlbumTracks: (List<ScannedMusicItem>) -> Unit = {},
    onOpenPeq: () -> Unit,
    onShuffleAll: () -> Unit,
    onOpenQuickMix: () -> Unit = onShuffleAll,
    onNavigateToSongs: () -> Unit,
    onNavigateToFolders: () -> Unit,
    onNavigateToPlaylists: () -> Unit,
    onSelectPlaylist: (Playlist) -> Unit,
    onSelectTrack: (ScannedMusicItem) -> Unit,
    onTrackLongPressed: (File) -> Unit,
    topContentPadding: Dp = 0.dp,
    bottomContentPadding: Dp = 0.dp,
    bentoState: HomeBentoState? = null,
    modifier: Modifier = Modifier
) {
    val scannedItems = scannedItemsState.items
    val playlists = playlistsState.items
    val currentTrack = currentTrackState.value
    val accent = LocalAccentColor.current
    val resolvedBentoState = bentoState ?: remember(scannedItems, playlists) {
        buildHomeBentoState(scannedItems = scannedItems, playlists = playlists)
    }
    val activeFilePath = currentTrack?.file?.absolutePath
    val listState = rememberLazyListState()
    val scrollStateFlow = rememberListScrollStateFlow(listState)

    CompositionLocalProvider(LocalListScrollStateFlow provides scrollStateFlow) {
        Box(modifier = modifier.fillMaxSize()) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = topContentPadding + 8.dp, bottom = bottomContentPadding + 18.dp),
                verticalArrangement = Arrangement.spacedBy(BentoGridTokens.GUTTER_DP.dp)
            ) {
            if (resolvedBentoState.totalSongs == 0) {
                item(key = "home_empty_library", contentType = "home_empty_library") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 16.dp)
                            .clip(RoundedCornerShape(24.dp))
                            .background(m3SurfaceContainerLow())
                            .border(1.dp, m3GlassBorder(), RoundedCornerShape(24.dp))
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            GlyphMusicNote(color = accent, modifier = Modifier.size(40.dp))
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = "No Music Loaded",
                                color = m3OnSurface(),
                                fontFamily = OtoDisplayFont,
                                fontWeight = FontWeight.Bold,
                                fontSize = 18.sp
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Pick your music folder in Songs or Folders to build your library.",
                                color = m3OnSurfaceVariant(),
                                fontFamily = ModernSansFont,
                                fontSize = 13.sp
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            OtoTonalButton(
                                text = "Open Folders",
                                onClick = onNavigateToFolders,
                                filled = true,
                                leadingIcon = {
                                    GlyphFolder(
                                        color = resolveOnAccentColor(accent),
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            )
                        }
                    }
                }
            } else {
                item(key = "home_bento_hero", contentType = "home_bento_hero") {
                    HomeBentoHeroRow(
                        state = resolvedBentoState,
                        onShuffleAll = onShuffleAll,
                        onOpenQuickMix = onOpenQuickMix,
                        onNavigateToSongs = onNavigateToSongs,
                        onNavigateToFolders = onNavigateToFolders
                    )
                }

                item(key = "home_bento_duo", contentType = "home_bento_duo") {
                    HomeBentoCollectionDuoRow(
                        state = resolvedBentoState,
                        isPeqActive = isPeqActive,
                        isCompressorActive = isCompressorActive,
                        onOpenStatistics = onOpenStatistics,
                        onOpenPeq = onOpenPeq
                    )
                }

                if (resolvedBentoState.topAlbums.isNotEmpty()) {
                    item(key = "home_bento_albums", contentType = "home_bento_albums") {
                        HomeBentoAlbumsRow(
                            albums = resolvedBentoState.topAlbums,
                            onOpenAlbum = onOpenAlbumDetail,
                            onOpenAlbumsOverlay = onOpenAlbumsOverlay,
                            onPlayAlbumTracks = onPlayAlbumTracks,
                            onSelectTrack = onSelectTrack
                        )
                    }
                }

                item(key = "home_bento_recent", contentType = "home_bento_recent") {
                    HomeBentoRecentGrid(
                        recentTracks = resolvedBentoState.recentTracks,
                        featuredPlaylists = resolvedBentoState.featuredPlaylists,
                        playlistCount = resolvedBentoState.playlistCount,
                        activeFilePath = activeFilePath,
                        onNavigateToPlaylists = onNavigateToPlaylists,
                        onSelectPlaylist = onSelectPlaylist,
                        onSelectTrack = onSelectTrack,
                        onTrackLongPressed = onTrackLongPressed
                    )
                }
            }
            }

            OtoLiquidGlassTopHeaderOverlay(
                topContentPadding = topContentPadding,
                featherTailDp = 22.dp,
                modifier = Modifier.align(Alignment.TopCenter)
            ) {}
        }
    }
}
