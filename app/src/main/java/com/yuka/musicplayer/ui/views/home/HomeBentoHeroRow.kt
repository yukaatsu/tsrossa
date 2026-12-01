package com.yuka.musicplayer.ui.views.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yuka.musicplayer.ui.components.AlbumArtCollage
import com.yuka.musicplayer.ui.components.glyphs.GlyphChevronRight
import com.yuka.musicplayer.ui.components.glyphs.GlyphFolder
import com.yuka.musicplayer.ui.components.glyphs.GlyphLibrary
import com.yuka.musicplayer.ui.components.glyphs.GlyphMusicNote
import com.yuka.musicplayer.ui.components.glyphs.GlyphShuffle
import com.yuka.musicplayer.ui.components.glyphs.TactileBox
import com.yuka.musicplayer.ui.theme.LocalAccentColor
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
import com.yuka.musicplayer.ui.views.home.HomeBentoMetrics

private val BentoCardShape = RoundedCornerShape(BentoGridTokens.OUTER_RADIUS_DP.dp)
internal val BentoSubTileShape = RoundedCornerShape(BentoGridTokens.OUTER_RADIUS_DP.dp)

@Composable
internal fun HomeBentoHeroRow(
    state: HomeBentoState,
    onShuffleAll: () -> Unit,
    onOpenQuickMix: () -> Unit = onShuffleAll,
    onNavigateToSongs: () -> Unit,
    onNavigateToFolders: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAccentPalette.current
    val accent = palette.primary
    val tertiary = palette.tertiary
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
        TactileBox(
            onClick = onOpenQuickMix,
            pressedScale = 0.97f,
            contentPadding = PaddingValues(14.dp),
            modifier = Modifier
                .weight(1.55f)
                .fillMaxHeight()
                .clip(BentoCardShape)
                .background(accent.copy(alpha = 0.16f))
                .background(m3SurfaceContainerLow().copy(alpha = 0.72f))
                .border(1.dp, accent.copy(alpha = 0.26f), BentoCardShape)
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
                    val quickMixCoverPaths = remember(state.mostPlayedTrack, state.quickMixTracks) {
                        buildList {
                            state.mostPlayedTrack?.let { add(it.filePath) }
                            state.quickMixTracks.forEach { if (it.filePath !in this) add(it.filePath) }
                        }.take(4)
                    }
                    BentoMiniCollage(
                        coverPaths = quickMixCoverPaths,
                        accent = accent
                    )
                    TactileBox(
                        onClick = onShuffleAll,
                        pressedScale = 0.88f,
                        contentPadding = PaddingValues(0.dp),
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(accent)
                    ) {
                        GlyphShuffle(color = onAccent, modifier = Modifier.size(16.dp))
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                Column {
                    Text(
                        text = state.quickMixMoodLabel,
                        color = tertiary,
                        fontFamily = ModernSansFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 9.5.sp,
                        letterSpacing = 0.8.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(tertiary.copy(alpha = 0.14f))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Quick Mix",
                        color = m3OnSurface(),
                        fontFamily = OtoDisplayFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        maxLines = 1
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    val heroSubtitle = when {
                        state.totalSongs > 0 -> "Smart mix • ${state.totalSongs} library tracks"
                        else -> "No songs scanned"
                    }
                    Text(
                        text = heroSubtitle,
                        color = m3OnSurfaceVariant(),
                        fontFamily = ModernSansFont,
                        fontSize = 11.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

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
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
        modifier = modifier
            .fillMaxWidth()
            .clip(BentoSubTileShape)
            .background(m3SurfaceContainerLow())
            .border(1.dp, m3GlassBorder(), BentoSubTileShape)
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
    AlbumArtCollage(
        coverPaths = coverPaths,
        accent = accent,
        modifier = Modifier.size(64.dp),
        shape = RoundedCornerShape(14.dp),
        singleCoverCornerRadius = 14.dp,
        containerColor = m3SurfaceContainerHigh(),
        emptyContent = {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                GlyphMusicNote(color = accent, modifier = Modifier.size(26.dp))
            }
        },
        singleFallbackContent = {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                GlyphMusicNote(color = accent, modifier = Modifier.size(24.dp))
            }
        },
        quarterFallbackContent = {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(m3SubtleFill(0.08f)),
                contentAlignment = Alignment.Center
            ) {
                GlyphMusicNote(color = accent.copy(alpha = 0.6f), modifier = Modifier.size(12.dp))
            }
        }
    )
}
