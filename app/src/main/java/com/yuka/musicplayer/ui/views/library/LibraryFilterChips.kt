package com.yuka.musicplayer.ui.views.library

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yuka.musicplayer.ui.components.glyphs.GlyphClose
import com.yuka.musicplayer.ui.theme.LocalAccentColor
import com.yuka.musicplayer.ui.theme.ModernSansFont
import com.yuka.musicplayer.ui.theme.m3OnSurface
import com.yuka.musicplayer.ui.theme.m3SubtleFill
import com.yuka.musicplayer.ui.theme.m3SurfaceBase
import com.yuka.musicplayer.ui.theme.m3SurfaceContainerHigh

private val FilterChipShape = RoundedCornerShape(18.dp)

@Composable
internal fun FilterChipItem(
    label: String,
    activeValue: String?,
    onClick: () -> Unit,
    onClear: () -> Unit
) {
    val accent = LocalAccentColor.current
    val isActive = activeValue != null

    val chipBg = if (isActive) {
        lerp(m3SurfaceBase().copy(alpha = 1f), accent, 0.20f)
    } else {
        m3SurfaceContainerHigh().copy(alpha = 0.96f)
    }

    Row(
        modifier = Modifier
            .heightIn(min = 34.dp)
            .clip(FilterChipShape)
            .background(chipBg)
            .border(
                width = 1.dp,
                color = if (isActive) accent.copy(alpha = 0.45f) else m3SubtleFill(alpha = 0.14f),
                shape = FilterChipShape
            )
            .clickable { onClick() }
            .padding(start = 12.dp, top = 6.dp, end = if (isActive) 8.dp else 12.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = if (isActive) "$label: $activeValue" else label,
            color = if (isActive) accent else m3OnSurface(),
            fontSize = 12.sp,
            fontFamily = ModernSansFont,
            fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (isActive) {
            Spacer(modifier = Modifier.width(6.dp))
            Box(
                modifier = Modifier
                    .size(18.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.18f))
                    .clickable { onClear() },
                contentAlignment = Alignment.Center
            ) {
                GlyphClose(color = accent, modifier = Modifier.size(10.dp))
            }
        }
    }
}

@Composable
internal fun LibraryFilterChipsRow(
    filterArtist: String?,
    filterGenre: String?,
    filterAlbum: String?,
    filterYear: String?,
    filterFormat: String?,
    onOpenCategory: (String) -> Unit,
    onClearArtist: () -> Unit,
    onClearGenre: () -> Unit,
    onClearAlbum: () -> Unit,
    onClearYear: () -> Unit,
    onClearFormat: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 2.dp)
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        FilterChipItem(
            label = "Artist",
            activeValue = filterArtist,
            onClick = { onOpenCategory("Artist") },
            onClear = onClearArtist
        )
        FilterChipItem(
            label = "Genre",
            activeValue = filterGenre,
            onClick = { onOpenCategory("Genre") },
            onClear = onClearGenre
        )
        FilterChipItem(
            label = "Album",
            activeValue = filterAlbum,
            onClick = { onOpenCategory("Album") },
            onClear = onClearAlbum
        )
        FilterChipItem(
            label = "Year",
            activeValue = filterYear,
            onClick = { onOpenCategory("Year") },
            onClear = onClearYear
        )
        FilterChipItem(
            label = "Format",
            activeValue = filterFormat,
            onClick = { onOpenCategory("Format") },
            onClear = onClearFormat
        )
    }
}
