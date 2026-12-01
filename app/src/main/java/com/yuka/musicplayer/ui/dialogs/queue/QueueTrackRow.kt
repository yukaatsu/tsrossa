package com.yuka.musicplayer.ui.dialogs.queue

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yuka.musicplayer.model.TrackInfo
import com.yuka.musicplayer.ui.components.handleTrackRowPress
import com.yuka.musicplayer.ui.components.rememberTrackRowPressDepthState
import com.yuka.musicplayer.ui.components.trackRowPressDepthLayer
import com.yuka.musicplayer.ui.components.glyphs.GlyphClose
import com.yuka.musicplayer.ui.components.glyphs.GlyphMusicNote
import com.yuka.musicplayer.ui.components.glyphs.GlyphNowPlaying
import com.yuka.musicplayer.ui.components.OtoGroupedCard
import com.yuka.musicplayer.ui.components.OtoSectionEyebrow
import com.yuka.musicplayer.ui.components.glyphs.TactileBox
import com.yuka.musicplayer.ui.components.TrackAlbumThumbnail
import com.yuka.musicplayer.ui.theme.GroupedCardPosition
import com.yuka.musicplayer.ui.theme.ModernSansFont
import com.yuka.musicplayer.ui.theme.m3OnSurface
import com.yuka.musicplayer.ui.theme.m3OnSurfaceVariant
import com.yuka.musicplayer.ui.theme.m3SurfaceContainerHigh
import com.yuka.musicplayer.ui.theme.m3SurfaceContainerLow
import java.io.File

@Composable
internal fun QueueNowPlayingBanner(
    currentTrack: TrackInfo,
    accent: Color
) {
    OtoSectionEyebrow(text = "NOW PLAYING", modifier = Modifier.padding(horizontal = 4.dp))
    Spacer(modifier = Modifier.height(6.dp))
    OtoGroupedCard(
        position = GroupedCardPosition.SINGLE,
        containerColor = accent.copy(alpha = 0.13f)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val cover = currentTrack.coverArt
            if (cover != null) {
                val coverImage = remember(cover) { cover.asImageBitmap() }
                Image(
                    bitmap = coverImage,
                    contentDescription = "Now Playing Cover",
                    modifier = Modifier
                        .size(46.dp)
                        .clip(RoundedCornerShape(12.dp)),
                    contentScale = ContentScale.Crop
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(accent.copy(alpha = 0.20f)),
                    contentAlignment = Alignment.Center
                ) {
                    GlyphMusicNote(color = accent, modifier = Modifier.size(22.dp))
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = currentTrack.title,
                    color = m3OnSurface(),
                    fontFamily = ModernSansFont,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = currentTrack.artist,
                    color = accent.copy(alpha = 0.85f),
                    fontFamily = ModernSansFont,
                    fontWeight = FontWeight.Medium,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            GlyphNowPlaying(color = accent, modifier = Modifier.size(18.dp))
        }
    }
    Spacer(modifier = Modifier.height(12.dp))
}

@Composable
internal fun QueueTrackRow(
    file: File,
    title: String,
    artist: String,
    accentColor: Color,
    isPriority: Boolean,
    onSelectTrack: (File) -> Unit,
    onRemoveFromQueue: (() -> Unit)? = null
) {
    val pressScope = rememberCoroutineScope()
    val pressDepth = rememberTrackRowPressDepthState()
    val cornerDp = if (isPriority) 16.dp else 14.dp

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = if (isPriority) 64.dp else 60.dp)
            .padding(vertical = 2.dp)
            .trackRowPressDepthLayer(pressDepth)
            .clip(RoundedCornerShape(cornerDp))
            .background(if (isPriority) m3SurfaceContainerLow() else m3SurfaceContainerLow().copy(alpha = 0.65f))
            .drawWithCache {
                val cr = CornerRadius(cornerDp.toPx(), cornerDp.toPx())
                onDrawWithContent {
                    drawContent()
                    val pressP = pressDepth.value
                    if (pressP > 0.001f) {
                        drawRoundRect(
                            color = accentColor.copy(alpha = 0.08f * pressP),
                            cornerRadius = cr
                        )
                    }
                }
            }
            .pointerInput(file) {
                detectTapGestures(
                    onPress = {
                        handleTrackRowPress(pressScope, pressDepth, true) {
                            tryAwaitRelease()
                        }
                    },
                    onTap = { onSelectTrack(file) }
                )
            }
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val thumbSize = if (isPriority) 46.dp else 42.dp
        val cornerRad = 12.dp

        TrackAlbumThumbnail(
            filePath = file.absolutePath,
            isCurrentTrack = false,
            modifier = Modifier.size(thumbSize),
            cornerRadius = cornerRad,
            containerColor = if (isPriority) accentColor.copy(alpha = 0.16f) else m3SurfaceContainerHigh()
        ) {
            GlyphMusicNote(
                color = if (isPriority) accentColor else m3OnSurfaceVariant().copy(alpha = 0.60f),
                modifier = Modifier.size(if (isPriority) 20.dp else 18.dp)
            )
        }

        Spacer(modifier = Modifier.width(if (isPriority) 12.dp else 10.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = m3OnSurface(),
                fontFamily = ModernSansFont,
                fontWeight = if (isPriority) FontWeight.SemiBold else FontWeight.Medium,
                fontSize = if (isPriority) 13.5.sp else 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = artist,
                color = m3OnSurfaceVariant(),
                fontFamily = ModernSansFont,
                fontWeight = FontWeight.Normal,
                fontSize = if (isPriority) 12.sp else 11.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (onRemoveFromQueue != null) {
            Spacer(modifier = Modifier.width(8.dp))
            TactileBox(
                onClick = onRemoveFromQueue,
                pressedScale = 0.85f,
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
            ) {
                GlyphClose(
                    color = Color(0xFFFF5252).copy(alpha = 0.85f),
                    modifier = Modifier.size(14.dp)
                )
            }
        }
    }
}
