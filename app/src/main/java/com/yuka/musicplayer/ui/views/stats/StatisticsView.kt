package com.yuka.musicplayer.ui.views.stats

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yuka.musicplayer.data.stats.PlaybackActivityRecorder
import com.yuka.musicplayer.data.stats.PlaybackStatsSnapshot
import com.yuka.musicplayer.data.stats.StatsTimeRange
import com.yuka.musicplayer.data.stats.formatListeningDuration
import com.yuka.musicplayer.model.LibraryCatalogProjection
import com.yuka.musicplayer.model.ScannedMusicItem
import com.yuka.musicplayer.ui.components.CyberBottomSheet
import com.yuka.musicplayer.ui.components.LocalListScrollStateFlow
import com.yuka.musicplayer.ui.components.OtoGroupedCard
import com.yuka.musicplayer.ui.components.OtoSectionEyebrow
import com.yuka.musicplayer.ui.components.OtoTonalButton
import com.yuka.musicplayer.ui.components.TrackAlbumThumbnail
import com.yuka.musicplayer.ui.components.glyphs.GlyphAlbum
import com.yuka.musicplayer.ui.components.glyphs.GlyphArrowBack
import com.yuka.musicplayer.ui.components.glyphs.GlyphArtist
import com.yuka.musicplayer.ui.components.glyphs.GlyphDelete
import com.yuka.musicplayer.ui.components.glyphs.GlyphMusicNote
import com.yuka.musicplayer.ui.components.glyphs.GlyphSignalPulse
import com.yuka.musicplayer.ui.components.glyphs.GlyphUsbDac
import com.yuka.musicplayer.ui.components.glyphs.TactileBox
import com.yuka.musicplayer.ui.components.nav.OtoLiquidGlassTopHeaderOverlay
import com.yuka.musicplayer.ui.components.rememberListScrollStateFlow
import com.yuka.musicplayer.ui.theme.LocalAccentColor
import com.yuka.musicplayer.ui.theme.ModernSansFont
import com.yuka.musicplayer.ui.theme.OtoDisplayFont
import com.yuka.musicplayer.ui.theme.OtoMonoFont
import com.yuka.musicplayer.ui.theme.m3GlassBorder
import com.yuka.musicplayer.ui.theme.m3OnSurface
import com.yuka.musicplayer.ui.theme.m3OnSurfaceVariant
import com.yuka.musicplayer.ui.theme.m3SubtleFill
import com.yuka.musicplayer.ui.theme.m3SurfaceBase
import com.yuka.musicplayer.ui.theme.m3SurfaceContainerHigh
import com.yuka.musicplayer.ui.theme.m3SurfaceContainerLow
import com.yuka.musicplayer.ui.theme.resolveGroupedPosition
import com.yuka.musicplayer.ui.theme.resolveOnAccentColor
import kotlinx.coroutines.launch
import java.util.Locale

@Composable
internal fun StatisticsView(
    liveSnapshot: PlaybackStatsSnapshot,
    catalogProjection: LibraryCatalogProjection,
    scannedItems: List<ScannedMusicItem>,
    scannedItemsMap: Map<String, ScannedMusicItem>,
    connectedDacName: String,
    isDacConnected: Boolean,
    hasMiniPlayer: Boolean,
    onPlayTrack: (ScannedMusicItem, List<ScannedMusicItem>) -> Unit,
    onOpenAlbum: (String) -> Unit,
    onOpenArtist: (String) -> Unit,
    onClose: () -> Unit,
    isEmbeddedTab: Boolean = false,
    topContentPadding: Dp = 0.dp,
    bottomContentPadding: Dp = 0.dp,
    modifier: Modifier = Modifier
) {
    val accent = LocalAccentColor.current
    val onAccent = resolveOnAccentColor(accent)
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current

    var selectedRange by remember { mutableStateOf(StatsTimeRange.ALL_TIME) }
    var activeSnapshot by remember(liveSnapshot) { mutableStateOf(liveSnapshot) }
    var showResetConfirm by remember { mutableStateOf(false) }

    LaunchedEffect(selectedRange, liveSnapshot) {
        activeSnapshot = if (selectedRange == StatsTimeRange.ALL_TIME) {
            liveSnapshot
        } else {
            PlaybackActivityRecorder.querySnapshotForRange(selectedRange)
        }
    }

    BackHandler(enabled = !isEmbeddedTab || showResetConfirm) {
        if (showResetConfirm) {
            showResetConfirm = false
        } else if (!isEmbeddedTab) {
            onClose()
        }
    }

    val supportedItems = remember(scannedItems) { scannedItems.filter { it.isSupported } }
    val recentlyAddedTracks = remember(supportedItems, activeSnapshot.firstSeenMap) {
        val seenMap = activeSnapshot.firstSeenMap
        supportedItems.sortedByDescending { seenMap[it.filePath] ?: it.dateAdded }.take(10)
    }

    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val effectiveHeaderTopPad = if (isEmbeddedTab) topContentPadding + 2.dp else statusTop + 6.dp
    val bottomContentPad = if (isEmbeddedTab) bottomContentPadding + 16.dp else navBottom + if (hasMiniPlayer) 96.dp else 24.dp
    var headerHeightPx by remember { mutableIntStateOf(0) }
    val headerListTopPad = with(density) { headerHeightPx.toDp() }
        .coerceAtLeast(effectiveHeaderTopPad + 104.dp) + 8.dp
    val listState = rememberLazyListState()
    val scrollFlow = rememberListScrollStateFlow(listState)

    val activeDacLabel = when {
        isDacConnected && connectedDacName.isNotBlank() -> connectedDacName
        activeSnapshot.topDacs.isNotEmpty() -> activeSnapshot.topDacs.first().displayName
        else -> "Not Connected"
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .then(if (isEmbeddedTab) Modifier else Modifier.background(m3SurfaceBase().copy(alpha = 1f)))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {}
    ) {
        CompositionLocalProvider(LocalListScrollStateFlow provides scrollFlow) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = headerListTopPad,
                    bottom = bottomContentPad
                ),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                    // KPI Summary Grid (2x2 + Streaks & Insights Duo)
                    item(key = "stats_kpi_grid", contentType = "stats_kpi_grid") {
                        val completionPct = if (activeSnapshot.totalSessions > 0) {
                            ((activeSnapshot.completedPlays * 100) / activeSnapshot.totalSessions).coerceIn(0, 100)
                        } else 0
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                StatsKpiCard(
                                    label = "Listening Time",
                                    value = formatListeningDuration(activeSnapshot.totalListenMs),
                                    accent = accent,
                                    highlighted = !activeSnapshot.isEmpty,
                                    modifier = Modifier.weight(1f)
                                )
                                StatsKpiCard(
                                    label = "Total Plays",
                                    value = activeSnapshot.totalPlays.toString(),
                                    accent = accent,
                                    highlighted = false,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                StatsKpiCard(
                                    label = if (isDacConnected) "Active DAC" else "Primary DAC",
                                    value = activeDacLabel,
                                    accent = accent,
                                    highlighted = isDacConnected,
                                    modifier = Modifier.weight(1f)
                                )
                                StatsKpiCard(
                                    label = "Streak & Completion",
                                    value = "${activeSnapshot.activeStreakDays}d • $completionPct%",
                                    accent = accent,
                                    highlighted = activeSnapshot.activeStreakDays >= 2,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                StatsKpiCard(
                                    label = "Unique Tracks",
                                    value = "${activeSnapshot.uniqueTracksPlayed} / ${supportedItems.size}",
                                    accent = accent,
                                    highlighted = false,
                                    modifier = Modifier.weight(1f)
                                )
                                StatsKpiCard(
                                    label = "Unique Artists",
                                    value = activeSnapshot.uniqueArtistsPlayed.toString(),
                                    accent = accent,
                                    highlighted = false,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }

                    if (!activeSnapshot.isEmpty) {
                        item(key = "stats_daily_chart", contentType = "stats_daily_chart") {
                            StatsDailyActivityChartCard(bars = activeSnapshot.dailyListeningBars)
                        }
                        if (activeSnapshot.formatBreakdown.isNotEmpty()) {
                            item(key = "stats_format_donut", contentType = "stats_format_donut") {
                                StatsFormatDonutCard(entries = activeSnapshot.formatBreakdown)
                            }
                        }
                        if (activeSnapshot.timeOfDayBuckets.any { it.listenMs > 0L }) {
                            item(key = "stats_rhythm_card", contentType = "stats_rhythm_card") {
                                StatsListeningRhythmCard(buckets = activeSnapshot.timeOfDayBuckets)
                            }
                        }
                    }

                    if (supportedItems.isNotEmpty()) {
                        item(key = "stats_genre_profile", contentType = "stats_genre_profile") {
                            StatsLibraryGenresCard(scannedItems = supportedItems)
                        }
                    }

                    if (activeSnapshot.isEmpty) {
                        item(key = "stats_empty_banner", contentType = "stats_empty_banner") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(m3SurfaceContainerLow())
                                    .border(1.dp, m3GlassBorder(), RoundedCornerShape(20.dp))
                                    .padding(22.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    GlyphSignalPulse(color = accent, modifier = Modifier.size(30.dp))
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Text(
                                        text = "No playback recorded yet",
                                        color = m3OnSurface(),
                                        fontFamily = OtoDisplayFont,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 16.sp
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "Play tracks over your USB DAC to populate play counts, Top Albums, and DAC telemetry.",
                                        color = m3OnSurfaceVariant(),
                                        fontFamily = ModernSansFont,
                                        fontSize = 12.sp
                                    )
                                }
                            }
                        }
                    }

                    // USB DAC Usage
                    if (activeSnapshot.topDacs.isNotEmpty()) {
                        item(key = "hdr_dacs", contentType = "stats_section_hdr") {
                            OtoSectionEyebrow(
                                text = "USB DAC USAGE",
                                modifier = Modifier.padding(start = 2.dp, top = 6.dp)
                            )
                        }
                        item(key = "dac_list_card", contentType = "dac_list_card") {
                            val totalDacMs = activeSnapshot.topDacs.sumOf { it.totalListenMs }.coerceAtLeast(1L)
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(m3SurfaceContainerLow())
                                    .border(1.dp, m3GlassBorder(), RoundedCornerShape(20.dp))
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                activeSnapshot.topDacs.forEach { dac ->
                                    val share = (dac.totalListenMs.toFloat() / totalDacMs.toFloat()).coerceIn(0.04f, 1f)
                                    val vidPid = if (dac.vid > 0 || dac.pid > 0) {
                                        String.format(Locale.US, " (%04X:%04X)", dac.vid and 0xFFFF, dac.pid and 0xFFFF)
                                    } else {
                                        ""
                                    }
                                    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            GlyphUsbDac(color = accent, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text(
                                                text = "${dac.displayName}$vidPid",
                                                color = m3OnSurface(),
                                                fontFamily = ModernSansFont,
                                                fontWeight = FontWeight.SemiBold,
                                                fontSize = 13.5.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text(
                                                text = formatListeningDuration(dac.totalListenMs),
                                                color = accent,
                                                fontFamily = OtoMonoFont,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 12.sp
                                            )
                                        }
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(6.dp)
                                                .clip(RoundedCornerShape(3.dp))
                                                .background(m3SurfaceContainerHigh())
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth(share)
                                                    .fillMaxHeight()
                                                    .clip(RoundedCornerShape(3.dp))
                                                    .background(accent)
                                            )
                                        }
                                        Text(
                                            text = "${dac.sessionCount} sessions • ${dac.trackPlays} counted plays • ${(share * 100f).toInt()}%",
                                            color = m3OnSurfaceVariant(),
                                            fontFamily = ModernSansFont,
                                            fontSize = 11.sp
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Top Albums
                    if (activeSnapshot.topAlbums.isNotEmpty()) {
                        item(key = "hdr_albums", contentType = "stats_section_hdr") {
                            OtoSectionEyebrow(
                                text = "TOP ALBUMS",
                                modifier = Modifier.padding(start = 2.dp, top = 6.dp)
                            )
                        }
                        item(key = "top_albums_row", contentType = "top_albums_row") {
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                items(
                                    items = activeSnapshot.topAlbums.take(12),
                                    key = { it.albumKey }
                                ) { album ->
                                    val catalogAlbum = catalogProjection.albumByKey[album.albumKey]
                                    TactileBox(
                                        onClick = {
                                            if (catalogAlbum != null) {
                                                onOpenAlbum(album.albumKey)
                                            }
                                        },
                                        pressedScale = 0.96f,
                                        contentPadding = PaddingValues(10.dp),
                                        modifier = Modifier
                                            .width(142.dp)
                                            .clip(RoundedCornerShape(18.dp))
                                            .background(m3SurfaceContainerLow())
                                            .border(1.dp, m3GlassBorder(), RoundedCornerShape(18.dp))
                                    ) {
                                        Column {
                                            TrackAlbumThumbnail(
                                                filePath = catalogAlbum?.coverTrackPath ?: album.coverTrackPath,
                                                isCurrentTrack = false,
                                                highResCard = true,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(112.dp),
                                                cornerRadius = 12.dp,
                                                containerColor = m3SurfaceContainerHigh()
                                            ) {
                                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                                    GlyphAlbum(color = accent, modifier = Modifier.size(28.dp), filled = true)
                                                }
                                            }
                                            Spacer(modifier = Modifier.height(8.dp))
                                            Text(
                                                text = catalogAlbum?.albumName ?: album.albumName,
                                                color = m3OnSurface(),
                                                fontFamily = ModernSansFont,
                                                fontWeight = FontWeight.SemiBold,
                                                fontSize = 13.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "${album.playCount} plays • ${formatListeningDuration(album.totalListenMs)}",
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
                        }
                    }

                    // Top Artists
                    if (activeSnapshot.topArtists.isNotEmpty()) {
                        item(key = "hdr_artists", contentType = "stats_section_hdr") {
                            OtoSectionEyebrow(
                                text = "TOP ARTISTS",
                                modifier = Modifier.padding(start = 2.dp, top = 6.dp)
                            )
                        }
                        item(key = "top_artists_row", contentType = "top_artists_row") {
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                items(
                                    items = activeSnapshot.topArtists.take(12),
                                    key = { it.primaryArtistKey }
                                ) { artist ->
                                    val catalogArtist = catalogProjection.artistByKey[artist.primaryArtistKey]
                                    TactileBox(
                                        onClick = {
                                            if (catalogArtist != null) {
                                                onOpenArtist(artist.primaryArtistKey)
                                            }
                                        },
                                        pressedScale = 0.96f,
                                        contentPadding = PaddingValues(12.dp),
                                        modifier = Modifier
                                            .width(128.dp)
                                            .clip(RoundedCornerShape(18.dp))
                                            .background(m3SurfaceContainerLow())
                                            .border(1.dp, m3GlassBorder(), RoundedCornerShape(18.dp))
                                    ) {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            TrackAlbumThumbnail(
                                                filePath = catalogArtist?.coverTrackPath ?: artist.coverTrackPath,
                                                isCurrentTrack = false,
                                                modifier = Modifier.size(60.dp),
                                                cornerRadius = 30.dp,
                                                containerColor = accent.copy(alpha = 0.14f)
                                            ) {
                                                GlyphArtist(color = accent, modifier = Modifier.size(24.dp), filled = true)
                                            }
                                            Spacer(modifier = Modifier.height(8.dp))
                                            Text(
                                                text = catalogArtist?.displayName ?: artist.artistName,
                                                color = m3OnSurface(),
                                                fontFamily = ModernSansFont,
                                                fontWeight = FontWeight.SemiBold,
                                                fontSize = 12.5.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "${artist.playCount} plays",
                                                color = m3OnSurfaceVariant(),
                                                fontFamily = ModernSansFont,
                                                fontSize = 11.sp
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Most Played Tracks
                    if (activeSnapshot.topTracks.isNotEmpty()) {
                        val topTrackList = activeSnapshot.topTracks.take(15)
                        val playableQueue = topTrackList.mapNotNull { scannedItemsMap[it.filePath] }
                        item(key = "hdr_tracks", contentType = "stats_section_hdr") {
                            OtoSectionEyebrow(
                                text = "MOST PLAYED TRACKS",
                                modifier = Modifier.padding(start = 2.dp, top = 6.dp)
                            )
                        }
                        itemsIndexed(
                            items = topTrackList,
                            key = { _, entry -> "stat_trk_${entry.filePath}" },
                            contentType = { _, _ -> "stat_track_row" }
                        ) { index, entry ->
                            val liveItem = scannedItemsMap[entry.filePath]
                            OtoGroupedCard(
                                position = resolveGroupedPosition(index, topTrackList.size),
                                modifier = Modifier.padding(bottom = 2.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable(enabled = liveItem != null) {
                                            if (liveItem != null) {
                                                onPlayTrack(liveItem, playableQueue.ifEmpty { listOf(liveItem) })
                                            }
                                        }
                                        .padding(horizontal = 12.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${index + 1}",
                                        color = if (index < 3) accent else m3OnSurfaceVariant(),
                                        fontFamily = OtoMonoFont,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp,
                                        modifier = Modifier.width(24.dp)
                                    )
                                    TrackAlbumThumbnail(
                                        filePath = entry.filePath,
                                        isCurrentTrack = false,
                                        modifier = Modifier.size(42.dp),
                                        cornerRadius = 10.dp,
                                        containerColor = m3SurfaceContainerHigh()
                                    ) {
                                        GlyphMusicNote(color = accent, modifier = Modifier.size(18.dp))
                                    }
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = entry.title,
                                            color = m3OnSurface(),
                                            fontFamily = ModernSansFont,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 14.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${entry.artist} • ${formatListeningDuration(entry.totalListenMs)}",
                                            color = m3OnSurfaceVariant(),
                                            fontFamily = ModernSansFont,
                                            fontSize = 11.5.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Text(
                                        text = "${entry.playCount}×",
                                        color = accent,
                                        fontFamily = OtoMonoFont,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp
                                    )
                                }
                            }
                        }
                    }

                    // Recently Added (backed by library_first_seen)
                    if (recentlyAddedTracks.isNotEmpty()) {
                        item(key = "hdr_recent", contentType = "stats_section_hdr") {
                            OtoSectionEyebrow(
                                text = "RECENTLY ADDED",
                                modifier = Modifier.padding(start = 2.dp, top = 6.dp)
                            )
                        }
                        itemsIndexed(
                            items = recentlyAddedTracks,
                            key = { _, item -> "stat_rec_${item.filePath}" },
                            contentType = { _, _ -> "stat_recent_row" }
                        ) { index, item ->
                            OtoGroupedCard(
                                position = resolveGroupedPosition(index, recentlyAddedTracks.size),
                                modifier = Modifier.padding(bottom = 2.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onPlayTrack(item, recentlyAddedTracks) }
                                        .padding(horizontal = 12.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    TrackAlbumThumbnail(
                                        filePath = item.filePath,
                                        isCurrentTrack = false,
                                        knownLastModified = item.dateModified,
                                        modifier = Modifier.size(42.dp),
                                        cornerRadius = 10.dp,
                                        containerColor = m3SurfaceContainerHigh()
                                    ) {
                                        GlyphMusicNote(color = accent, modifier = Modifier.size(18.dp))
                                    }
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = item.displayTitle.ifEmpty { item.title },
                                            color = m3OnSurface(),
                                            fontFamily = ModernSansFont,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 14.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = item.displayArtist.ifBlank { item.artist.ifBlank { "Unknown Artist" } },
                                            color = m3OnSurfaceVariant(),
                                            fontFamily = ModernSansFont,
                                            fontSize = 11.5.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Text(
                                        text = item.formatLabel,
                                        color = m3OnSurfaceVariant(),
                                        fontFamily = OtoMonoFont,
                                        fontSize = 11.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }

        OtoLiquidGlassTopHeaderOverlay(
            topContentPadding = effectiveHeaderTopPad,
            onControlsHeightChangedPx = { headerHeightPx = it },
            featherTailDp = 20.dp,
            modifier = Modifier.align(Alignment.TopCenter)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (!isEmbeddedTab) {
                    TactileBox(
                        onClick = onClose,
                        pressedScale = 0.88f,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(m3SurfaceContainerHigh().copy(alpha = 0.96f))
                    ) {
                        GlyphArrowBack(color = m3OnSurface(), modifier = Modifier.size(20.dp))
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Statistics",
                        color = m3OnSurface(),
                        fontFamily = OtoDisplayFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 21.sp,
                        maxLines = 1
                    )
                    Text(
                        text = "Listening activity & USB DAC telemetry",
                        color = m3OnSurfaceVariant(),
                        fontFamily = ModernSansFont,
                        fontSize = 11.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                TactileBox(
                    onClick = { showResetConfirm = true },
                    pressedScale = 0.92f,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 7.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(m3SurfaceContainerHigh().copy(alpha = 0.96f))
                        .border(1.dp, m3GlassBorder(), RoundedCornerShape(50))
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        GlyphDelete(color = Color(0xFFEF5350), modifier = Modifier.size(14.dp))
                        Text(
                            text = "Reset",
                            color = m3OnSurface(),
                            fontFamily = ModernSansFont,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.sp
                        )
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StatsTimeRange.entries.forEach { range ->
                    val selected = selectedRange == range
                    TactileBox(
                        onClick = { selectedRange = range },
                        pressedScale = 0.94f,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 7.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(if (selected) accent else m3SurfaceContainerHigh().copy(alpha = 0.96f))
                            .border(
                                width = 1.dp,
                                color = if (selected) accent else m3SubtleFill(0.14f),
                                shape = RoundedCornerShape(50)
                            )
                    ) {
                        Text(
                            text = range.label,
                            color = if (selected) onAccent else m3OnSurfaceVariant(),
                            fontFamily = ModernSansFont,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                            fontSize = 12.5.sp
                        )
                    }
                }
            }
        }

        CyberBottomSheet(
            visible = showResetConfirm,
            onDismissRequest = { showResetConfirm = false },
            wrapHeight = true
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Reset Statistics?",
                    color = m3OnSurface(),
                    fontFamily = OtoDisplayFont,
                    fontWeight = FontWeight.Bold,
                    fontSize = 19.sp
                )
                Text(
                    text = "This permanently clears all recorded play counts, listening time, and USB DAC history.",
                    color = m3OnSurfaceVariant(),
                    fontFamily = ModernSansFont,
                    fontSize = 13.5.sp
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OtoTonalButton(
                        text = "Cancel",
                        onClick = { showResetConfirm = false },
                        filled = false,
                        modifier = Modifier.weight(1f)
                    )
                    OtoTonalButton(
                        text = "Reset All",
                        onClick = {
                            showResetConfirm = false
                            scope.launch {
                                PlaybackActivityRecorder.resetAllStats()
                            }
                        },
                        filled = true,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun StatsKpiCard(
    label: String,
    value: String,
    accent: Color,
    highlighted: Boolean,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(if (highlighted) accent.copy(alpha = 0.14f) else m3SurfaceContainerLow())
            .border(
                width = 1.dp,
                color = if (highlighted) accent.copy(alpha = 0.30f) else m3GlassBorder(),
                shape = RoundedCornerShape(18.dp)
            )
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Text(
            text = label,
            color = m3OnSurfaceVariant(),
            fontFamily = ModernSansFont,
            fontSize = 11.5.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = value,
            color = if (highlighted) accent else m3OnSurface(),
            fontFamily = OtoDisplayFont,
            fontWeight = FontWeight.Bold,
            fontSize = 17.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
