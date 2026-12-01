package com.yuka.musicplayer.ui.views.library

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yuka.musicplayer.model.SortField
import com.yuka.musicplayer.model.SortOrder
import com.yuka.musicplayer.ui.components.glyphs.GlyphChevronDown
import com.yuka.musicplayer.ui.components.glyphs.GlyphFilter
import com.yuka.musicplayer.ui.components.glyphs.GlyphShuffle
import com.yuka.musicplayer.ui.components.glyphs.GlyphSort
import com.yuka.musicplayer.ui.components.glyphs.TactileBox
import com.yuka.musicplayer.ui.theme.ModernSansFont
import com.yuka.musicplayer.ui.theme.OtoMotion
import com.yuka.musicplayer.ui.theme.m3OnSurface
import com.yuka.musicplayer.ui.theme.m3OnSurfaceVariant
import com.yuka.musicplayer.ui.theme.m3SubtleFill
import com.yuka.musicplayer.ui.theme.m3SurfaceBase
import com.yuka.musicplayer.ui.theme.m3SurfaceContainerHigh

private val ControlPillShape = RoundedCornerShape(20.dp)

/**
 * Oto Music ea.xml-inspired All Songs action bar (Sort + Shuffle pills, track count, Filter chips row).
 */
@Composable
internal fun LibraryAllSongsControlBar(
    songCount: Int,
    isScanning: Boolean,
    sortField: SortField,
    sortOrder: SortOrder,
    showFilterChips: Boolean,
    filterArtist: String?,
    filterGenre: String?,
    filterAlbum: String?,
    filterYear: String?,
    filterFormat: String?,
    accent: Color,
    onOpenSortModal: () -> Unit,
    onShufflePlay: () -> Unit,
    onToggleFilterChips: () -> Unit,
    onOpenFilterCategory: (String) -> Unit,
    onClearArtist: () -> Unit,
    onClearGenre: () -> Unit,
    onClearAlbum: () -> Unit,
    onClearYear: () -> Unit,
    onClearFormat: () -> Unit
) {
    val haptic = LocalHapticFeedback.current

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            TactileBox(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onOpenSortModal()
                },
                pressedScale = 0.94f,
                contentPadding = PaddingValues(horizontal = 14.dp),
                modifier = Modifier
                    .height(40.dp)
                    .clip(ControlPillShape)
                    .background(m3SurfaceContainerHigh().copy(alpha = 0.96f))
                    .border(1.dp, m3SubtleFill(alpha = 0.14f), ControlPillShape)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    GlyphSort(color = accent, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    val orderSymbol = if (sortOrder == SortOrder.ASCENDING) "↑" else "↓"
                    Text(
                        text = "${sortField.displayName} $orderSymbol",
                        color = m3OnSurface(),
                        fontSize = 12.sp,
                        fontFamily = ModernSansFont,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    GlyphChevronDown(
                        color = m3OnSurfaceVariant(),
                        modifier = Modifier.size(14.dp)
                    )
                }
            }

            val solidAccentPill = lerp(m3SurfaceBase().copy(alpha = 1f), accent, 0.20f)
            TactileBox(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onShufflePlay()
                },
                pressedScale = 0.94f,
                contentPadding = PaddingValues(horizontal = 14.dp),
                modifier = Modifier
                    .height(40.dp)
                    .clip(ControlPillShape)
                    .background(solidAccentPill)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    GlyphShuffle(color = accent, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Shuffle",
                        color = accent,
                        fontSize = 12.sp,
                        fontFamily = ModernSansFont,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (isScanning) {
                CircularProgressIndicator(
                    modifier = Modifier.size(12.dp),
                    strokeWidth = 1.5.dp,
                    color = accent
                )
            }
            Text(
                text = "$songCount ${if (songCount == 1) "song" else "songs"}",
                color = m3OnSurfaceVariant(),
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                fontFamily = ModernSansFont
            )

            val hasActiveFilters = filterArtist != null ||
                filterGenre != null ||
                filterAlbum != null ||
                filterYear != null ||
                filterFormat != null
            val activeFilterBg = lerp(m3SurfaceBase().copy(alpha = 1f), accent, 0.22f)
            TactileBox(
                onClick = onToggleFilterChips,
                pressedScale = 0.90f,
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(
                        when {
                            hasActiveFilters -> activeFilterBg
                            else -> m3SurfaceContainerHigh().copy(alpha = 0.96f)
                        }
                    )
            ) {
                GlyphFilter(
                    color = if (hasActiveFilters || showFilterChips) accent else m3OnSurfaceVariant(),
                    modifier = Modifier.size(15.dp)
                )
            }
        }
    }

    AnimatedVisibility(
        visible = showFilterChips,
        enter = fadeIn(tween(OtoMotion.MicroEnterMs, easing = OtoMotion.StandardEmphasized)),
        exit = fadeOut(tween(OtoMotion.MicroExitMs, easing = OtoMotion.EmphasizedAccelerate))
    ) {
        Column {
            Spacer(modifier = Modifier.height(6.dp))
            LibraryFilterChipsRow(
                filterArtist = filterArtist,
                filterGenre = filterGenre,
                filterAlbum = filterAlbum,
                filterYear = filterYear,
                filterFormat = filterFormat,
                onOpenCategory = onOpenFilterCategory,
                onClearArtist = onClearArtist,
                onClearGenre = onClearGenre,
                onClearAlbum = onClearAlbum,
                onClearYear = onClearYear,
                onClearFormat = onClearFormat
            )
        }
    }
}
