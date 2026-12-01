package com.yuka.musicplayer.ui.views.search

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yuka.musicplayer.ui.components.glyphs.GlyphSearch
import com.yuka.musicplayer.ui.theme.LocalAccentColor
import com.yuka.musicplayer.ui.theme.ModernSansFont
import com.yuka.musicplayer.ui.theme.OtoDisplayFont
import com.yuka.musicplayer.ui.theme.m3OnSurface
import com.yuka.musicplayer.ui.theme.m3OnSurfaceVariant

@Composable
internal fun GlobalSearchPromptState(
    songCount: Int,
    albumCount: Int,
    artistCount: Int,
    folderCount: Int,
    playlistCount: Int
) {
    val accent = LocalAccentColor.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 32.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                GlyphSearch(color = accent, modifier = Modifier.size(24.dp))
            }
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = "Search your library",
                color = m3OnSurface(),
                fontFamily = OtoDisplayFont,
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "$songCount songs • $albumCount albums • $artistCount artists • $folderCount folders • $playlistCount playlists",
                color = m3OnSurfaceVariant(),
                fontFamily = ModernSansFont,
                fontSize = 12.5.sp
            )
        }
    }
}

@Composable
internal fun GlobalSearchNoResultsState(query: String) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 32.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            GlyphSearch(color = m3OnSurfaceVariant().copy(alpha = 0.45f), modifier = Modifier.size(40.dp))
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = "No results for \"$query\"",
                color = m3OnSurface(),
                fontFamily = OtoDisplayFont,
                fontWeight = FontWeight.SemiBold,
                fontSize = 16.sp
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Try a different song title, album, artist, folder, or playlist name.",
                color = m3OnSurfaceVariant(),
                fontFamily = ModernSansFont,
                fontSize = 12.5.sp
            )
        }
    }
}
