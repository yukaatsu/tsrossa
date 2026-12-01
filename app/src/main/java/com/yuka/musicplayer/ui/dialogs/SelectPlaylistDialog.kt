package com.yuka.musicplayer.ui.dialogs

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yuka.musicplayer.model.Playlist
import com.yuka.musicplayer.ui.components.CyberBottomSheet
import com.yuka.musicplayer.ui.components.glyphs.GlyphAdd
import com.yuka.musicplayer.ui.components.glyphs.GlyphCheck
import com.yuka.musicplayer.ui.components.glyphs.GlyphPlaylists
import com.yuka.musicplayer.ui.components.OtoGroupedCard
import com.yuka.musicplayer.ui.components.OtoM3ESheetChrome
import com.yuka.musicplayer.ui.theme.GroupedCardPosition
import com.yuka.musicplayer.ui.theme.LocalAccentColor
import com.yuka.musicplayer.ui.theme.ModernSansFont
import com.yuka.musicplayer.ui.theme.OtoRadii
import com.yuka.musicplayer.ui.theme.m3OnSurface
import com.yuka.musicplayer.ui.theme.m3OnSurfaceVariant
import com.yuka.musicplayer.ui.theme.m3SurfaceContainerHigh
import com.yuka.musicplayer.ui.theme.m3SurfaceContainerLow
import com.yuka.musicplayer.ui.theme.resolveGroupedPosition
import java.io.File

@Composable
fun SelectPlaylistDialog(
    visible: Boolean,
    targetTrack: File? = null,
    targetTracks: List<File> = emptyList(),
    playlists: List<Playlist>,
    onDismissRequest: () -> Unit,
    onSelectPlaylist: (Playlist) -> Unit,
    onCreateNewPlaylist: () -> Unit
) {
    val accent = LocalAccentColor.current
    val effectiveTracks = if (targetTracks.isNotEmpty()) targetTracks else if (targetTrack != null) listOf(targetTrack) else emptyList()
    val subtitle = when {
        effectiveTracks.size > 1 -> "${effectiveTracks.size} tracks selected"
        effectiveTracks.size == 1 -> effectiveTracks.first().let { it.nameWithoutExtension.ifEmpty { it.name } }
        else -> null
    }

    CyberBottomSheet(
        visible = visible,
        onDismissRequest = onDismissRequest,
        maxHeightFraction = 0.65f,
        wrapHeight = true
    ) {
        OtoM3ESheetChrome(
            eyebrow = "PLAYLISTS",
            title = "Add to playlist",
            description = subtitle,
            modifier = Modifier.fillMaxWidth()
        ) {
            OtoGroupedCard(
                position = GroupedCardPosition.SINGLE,
                containerColor = accent.copy(alpha = 0.14f),
                onClick = {
                    onDismissRequest()
                    onCreateNewPlaylist()
                }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(accent.copy(alpha = 0.18f)),
                        contentAlignment = Alignment.Center
                    ) {
                        GlyphAdd(color = accent, modifier = Modifier.size(16.dp))
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = "New playlist",
                        color = accent,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = ModernSansFont
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (playlists.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No custom playlists yet",
                        color = m3OnSurfaceVariant().copy(alpha = 0.65f),
                        fontSize = 13.sp,
                        fontFamily = ModernSansFont
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(OtoRadii.GroupedGap)
                ) {
                    itemsIndexed(playlists, key = { _, p -> p.id }) { index, playlist ->
                        val containsTrack = targetTrack != null && playlist.trackPaths.contains(targetTrack.absolutePath)
                        OtoGroupedCard(
                            position = resolveGroupedPosition(index, playlists.size),
                            containerColor = if (containsTrack) accent.copy(alpha = 0.14f) else m3SurfaceContainerLow(),
                            onClick = { onSelectPlaylist(playlist) }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(38.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(m3SurfaceContainerHigh()),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        GlyphPlaylists(
                                            color = if (containsTrack) accent else m3OnSurfaceVariant(),
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column {
                                        Text(
                                            text = playlist.name,
                                            color = if (containsTrack) accent else m3OnSurface(),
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
                                }
                                if (containsTrack) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(accent.copy(alpha = 0.18f))
                                            .padding(horizontal = 8.dp, vertical = 4.dp)
                                    ) {
                                        GlyphCheck(color = accent, modifier = Modifier.size(12.dp))
                                        Text(
                                            text = "Added",
                                            color = accent,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            fontFamily = ModernSansFont
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
        }
    }
}
