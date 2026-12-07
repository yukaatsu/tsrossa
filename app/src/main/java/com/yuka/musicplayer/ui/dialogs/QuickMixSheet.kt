package com.yuka.musicplayer.ui.dialogs

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yuka.musicplayer.model.Playlist
import com.yuka.musicplayer.model.ScannedMusicItem
import com.yuka.musicplayer.player.QuickMixResult
import com.yuka.musicplayer.ui.components.CyberBottomSheet
import com.yuka.musicplayer.ui.components.OtoTonalButton
import com.yuka.musicplayer.ui.components.TrackAlbumThumbnail
import com.yuka.musicplayer.ui.components.glyphs.GlyphClose
import com.yuka.musicplayer.ui.components.glyphs.GlyphMusicNote
import com.yuka.musicplayer.ui.components.glyphs.GlyphPlay
import com.yuka.musicplayer.ui.components.glyphs.GlyphPlaylists
import com.yuka.musicplayer.ui.components.glyphs.GlyphRefresh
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
import com.yuka.musicplayer.ui.theme.otoInputTextStyle
import com.yuka.musicplayer.ui.theme.resolveOnAccentColor

@Composable
internal fun QuickMixSheet(
    visible: Boolean,
    mix: QuickMixResult?,
    playlists: List<Playlist>,
    onDismiss: () -> Unit,
    onPlayMix: (List<ScannedMusicItem>) -> Unit,
    onRegenerate: (String?) -> Unit,
    onSaveAsNewPlaylist: (String, List<ScannedMusicItem>) -> Unit,
    onAddToExistingPlaylist: (Playlist, List<ScannedMusicItem>) -> Unit
) {
    val palette = LocalAccentPalette.current
    val primary = palette.primary
    val secondary = palette.secondary
    val tertiary = palette.tertiary
    val onPrimary = resolveOnAccentColor(primary)

    var isSaveMode by remember(visible) { mutableStateOf(false) }
    var newPlaylistName by remember(mix?.id) { mutableStateOf(mix?.title ?: "Quick Mix") }
    var selectedGenre by remember(mix?.id) { mutableStateOf<String?>(mix?.genreFamily) }

    LaunchedEffect(visible, mix?.id) {
        if (!visible) isSaveMode = false
    }

    if (visible && isSaveMode) {
        BackHandler(enabled = true) { isSaveMode = false }
    }

    CyberBottomSheet(
        visible = visible && mix != null,
        onDismissRequest = onDismiss,
        maxHeightFraction = 0.80f,
        wrapHeight = false
    ) {
        if (mix == null) return@CyberBottomSheet
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "QUICK MIX",
                            color = tertiary,
                            fontFamily = ModernSansFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(tertiary.copy(alpha = 0.16f))
                                .padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                        Text(
                            text = mix.genreFamily.uppercase(),
                            color = secondary,
                            fontFamily = ModernSansFont,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 10.5.sp
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = mix.title,
                        color = m3OnSurface(),
                        fontFamily = OtoDisplayFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 20.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = mix.subtitle,
                        color = m3OnSurfaceVariant(),
                        fontFamily = ModernSansFont,
                        fontSize = 12.sp
                    )
                }

                TactileBox(
                    onClick = onDismiss,
                    pressedScale = 0.90f,
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(m3SurfaceContainerHigh())
                ) {
                    GlyphClose(color = m3OnSurfaceVariant(), modifier = Modifier.size(16.dp))
                }
            }

            if (isSaveMode) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .clip(RoundedCornerShape(18.dp))
                        .background(m3SurfaceContainerLow())
                        .border(1.dp, m3GlassBorder(), RoundedCornerShape(18.dp))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Save ${mix.tracks.size} tracks to playlist",
                        color = m3OnSurface(),
                        fontFamily = OtoDisplayFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(m3SurfaceContainerHigh())
                            .border(1.dp, primary.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        BasicTextField(
                            value = newPlaylistName,
                            onValueChange = { newPlaylistName = it },
                            singleLine = true,
                            textStyle = otoInputTextStyle(
                                color = m3OnSurface(),
                                fontSize = 14.sp,
                                fontFamily = ModernSansFont
                            ),
                            cursorBrush = SolidColor(primary),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OtoTonalButton(
                            text = "Back",
                            onClick = { isSaveMode = false },
                            filled = false,
                            modifier = Modifier.weight(0.8f)
                        )
                        OtoTonalButton(
                            text = "Create Playlist",
                            onClick = {
                                val resolvedName = newPlaylistName.trim().ifBlank { mix.title }
                                onSaveAsNewPlaylist(resolvedName, mix.tracks)
                                isSaveMode = false
                                onDismiss()
                            },
                            filled = true,
                            modifier = Modifier.weight(1.2f)
                        )
                    }

                    if (playlists.isNotEmpty()) {
                        Text(
                            text = "OR ADD TO EXISTING PLAYLIST",
                            color = m3OnSurfaceVariant(),
                            fontFamily = ModernSansFont,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 10.5.sp
                        )
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f, fill = false),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            itemsIndexed(playlists, key = { _, p -> p.id }) { _, pl ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(m3SurfaceContainerHigh())
                                        .clickable {
                                            onAddToExistingPlaylist(pl, mix.tracks)
                                            isSaveMode = false
                                            onDismiss()
                                        }
                                        .padding(horizontal = 12.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = pl.name,
                                        color = m3OnSurface(),
                                        fontFamily = ModernSansFont,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 13.5.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = "${pl.trackPaths.size} songs",
                                        color = primary,
                                        fontFamily = OtoMonoFont,
                                        fontSize = 11.sp
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                // Genre/Mood quick pills
                if (mix.availableGenres.size > 1) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        mix.availableGenres.forEach { genre ->
                            val isSelected = genre.equals(selectedGenre, ignoreCase = true)
                            TactileBox(
                                onClick = {
                                    selectedGenre = genre
                                    onRegenerate(genre)
                                },
                                pressedScale = 0.94f,
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(if (isSelected) secondary.copy(alpha = 0.22f) else m3SurfaceContainerHigh())
                                    .border(
                                        1.dp,
                                        if (isSelected) secondary.copy(alpha = 0.45f) else m3SubtleFill(0.12f),
                                        RoundedCornerShape(50)
                                    )
                            ) {
                                Text(
                                    text = genre,
                                    color = if (isSelected) secondary else m3OnSurfaceVariant(),
                                    fontFamily = ModernSansFont,
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                    fontSize = 11.5.sp
                                )
                            }
                        }
                    }
                }

                // Action Row: Play Mix + Regenerate + Save
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OtoTonalButton(
                        text = "",
                        contentDescription = "Play Mix",
                        onClick = {
                            onPlayMix(mix.tracks)
                            onDismiss()
                        },
                        filled = true,
                        leadingIcon = {
                            GlyphPlay(color = onPrimary, modifier = Modifier.size(18.dp), filled = true)
                        },
                        modifier = Modifier.weight(1f)
                    )
                    TactileBox(
                        onClick = { onRegenerate(null) },
                        pressedScale = 0.92f,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(m3SurfaceContainerHigh())
                            .border(1.dp, m3GlassBorder(), RoundedCornerShape(14.dp))
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            GlyphRefresh(color = primary, modifier = Modifier.size(15.dp))
                            Text(
                                text = "Refresh",
                                color = m3OnSurface(),
                                fontFamily = ModernSansFont,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 12.sp
                            )
                        }
                    }
                    TactileBox(
                        onClick = { isSaveMode = true },
                        pressedScale = 0.92f,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(secondary.copy(alpha = 0.16f))
                            .border(1.dp, secondary.copy(alpha = 0.34f), RoundedCornerShape(14.dp))
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            GlyphPlaylists(color = secondary, modifier = Modifier.size(15.dp))
                            Text(
                                text = "Save",
                                color = secondary,
                                fontFamily = ModernSansFont,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 12.sp
                            )
                        }
                    }
                }

                // Track list preview
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    itemsIndexed(mix.tracks, key = { idx, t -> "${t.filePath}#$idx" }) { _, track ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(m3SurfaceContainerLow())
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TrackAlbumThumbnail(
                                filePath = track.filePath,
                                isCurrentTrack = false,
                                knownLastModified = track.dateModified,
                                modifier = Modifier.size(40.dp),
                                cornerRadius = 10.dp,
                                containerColor = m3SurfaceContainerHigh()
                            ) {
                                GlyphMusicNote(color = primary, modifier = Modifier.size(16.dp))
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = track.displayTitle.ifEmpty { track.title },
                                    color = m3OnSurface(),
                                    fontFamily = ModernSansFont,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 13.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = track.displayArtist.ifBlank { track.artist.ifBlank { "Unknown Artist" } },
                                    color = m3OnSurfaceVariant(),
                                    fontFamily = ModernSansFont,
                                    fontSize = 11.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (track.formatLabel.isNotBlank()) {
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = track.formatLabel,
                                    color = primary,
                                    fontFamily = OtoMonoFont,
                                    fontSize = 10.sp,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(primary.copy(alpha = 0.12f))
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
