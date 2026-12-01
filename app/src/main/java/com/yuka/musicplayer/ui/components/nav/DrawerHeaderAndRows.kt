package com.yuka.musicplayer.ui.components.nav

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yuka.musicplayer.model.TrackInfo
import com.yuka.musicplayer.ui.components.TrackAlbumThumbnail
import com.yuka.musicplayer.ui.components.glyphs.GlyphMusicNote
import com.yuka.musicplayer.ui.components.glyphs.GlyphTsrossaLogoSilhouette
import com.yuka.musicplayer.ui.components.glyphs.TactileBox
import com.yuka.musicplayer.ui.theme.LocalAccentColor
import com.yuka.musicplayer.ui.theme.LocalIsDarkTheme
import com.yuka.musicplayer.ui.theme.OtoBodyFont
import com.yuka.musicplayer.ui.theme.OtoDisplayFont
import com.yuka.musicplayer.ui.theme.OtoMonoFont
import com.yuka.musicplayer.ui.theme.m3OnSurface
import com.yuka.musicplayer.ui.theme.m3OnSurfaceVariant
import com.yuka.musicplayer.ui.theme.m3SurfaceBase
import com.yuka.musicplayer.ui.theme.m3SurfaceContainerHigh
import com.yuka.musicplayer.ui.theme.m3SurfaceContainerLow
import com.yuka.musicplayer.ui.theme.resolveM3TonalSurface

@Composable
internal fun DrawerHeroHeader(
    currentTrack: TrackInfo?,
    accent: Color
) {
    val isDark = LocalIsDarkTheme.current
    val baseSurface = m3SurfaceBase()
    val headerBrush = Brush.linearGradient(
        listOf(
            resolveM3TonalSurface(baseSurface, accent, tintRatio = if (isDark) 0.28f else 0.18f, alpha = 1f),
            resolveM3TonalSurface(baseSurface, accent, tintRatio = if (isDark) 0.10f else 0.06f, alpha = 1f)
        )
    )
    val badgeSurface = accent.copy(alpha = if (isDark) 0.24f else 0.18f).compositeOver(baseSurface)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = if (currentTrack != null) 188.dp else 164.dp)
            .background(headerBrush)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.Bottom
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(badgeSurface)
                        .border(1.dp, accent.copy(alpha = 0.30f), RoundedCornerShape(16.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    GlyphTsrossaLogoSilhouette(
                        color = accent,
                        monochrome = true,
                        modifier = Modifier.size(30.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "tsrossa",
                        color = m3OnSurface(),
                        fontFamily = OtoDisplayFont,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 30.sp,
                        letterSpacing = (-0.8).sp
                    )
                    if (currentTrack == null) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Bit-Perfect USB Audio",
                            color = m3OnSurfaceVariant(),
                            fontFamily = OtoBodyFont,
                            fontSize = 12.sp
                        )
                    }
                }
            }

            if (currentTrack != null) {
                Spacer(modifier = Modifier.height(14.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(baseSurface.copy(alpha = 0.55f))
                        .border(1.dp, accent.copy(alpha = 0.22f), RoundedCornerShape(14.dp))
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    TrackAlbumThumbnail(
                        filePath = currentTrack.file.absolutePath,
                        isCurrentTrack = true,
                        knownLastModified = currentTrack.file.lastModified(),
                        modifier = Modifier.size(40.dp),
                        cornerRadius = 10.dp,
                        containerColor = accent.copy(alpha = 0.14f)
                    ) {
                        GlyphMusicNote(color = accent, modifier = Modifier.size(18.dp))
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = currentTrack.title,
                            color = m3OnSurface(),
                            fontFamily = OtoDisplayFont,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(1.dp))
                        Text(
                            text = currentTrack.artist,
                            color = m3OnSurfaceVariant(),
                            fontFamily = OtoBodyFont,
                            fontSize = 11.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .align(Alignment.BottomCenter)
                .background(accent.copy(alpha = 0.18f))
        )
    }
}

@Composable
internal fun DrawerMenuRow(
    title: String,
    trailingBadge: String? = null,
    highlighted: Boolean = false,
    icon: @Composable () -> Unit,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null
) {
    val accent = LocalAccentColor.current
    TactileBox(
        onClick = onClick,
        onLongClick = onLongClick,
        pressedScale = 0.97f,
        contentPadding = PaddingValues(horizontal = 18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 2.dp)
            .height(52.dp)
            .clip(RoundedCornerShape(26.dp))
            .background(if (highlighted) accent.copy(alpha = 0.10f) else Color.Transparent)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            icon()
            Spacer(modifier = Modifier.width(16.dp))
            Text(
                text = title,
                color = m3OnSurface(),
                fontFamily = OtoBodyFont,
                fontWeight = FontWeight.Medium,
                fontSize = 15.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (!trailingBadge.isNullOrBlank()) {
                Spacer(modifier = Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(if (highlighted) accent.copy(alpha = 0.18f) else m3SurfaceContainerHigh())
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = trailingBadge,
                        color = if (highlighted) accent else m3OnSurfaceVariant(),
                        fontFamily = OtoMonoFont,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 10.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
