package com.yuka.musicplayer.ui.dialogs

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yuka.musicplayer.model.SortOrder
import com.yuka.musicplayer.ui.components.CyberBottomSheet
import com.yuka.musicplayer.ui.components.OtoGroupedCard
import com.yuka.musicplayer.ui.components.OtoM3ESheetChrome
import com.yuka.musicplayer.ui.components.OtoSectionEyebrow
import com.yuka.musicplayer.ui.components.OtoSegmentedPillRow
import com.yuka.musicplayer.ui.components.glyphs.GlyphCheck
import com.yuka.musicplayer.ui.components.glyphs.GlyphChevronDown
import com.yuka.musicplayer.ui.components.glyphs.GlyphSort
import com.yuka.musicplayer.ui.components.glyphs.TactileBox
import com.yuka.musicplayer.ui.theme.LocalAccentColor
import com.yuka.musicplayer.ui.theme.ModernSansFont
import com.yuka.musicplayer.ui.theme.OtoRadii
import com.yuka.musicplayer.ui.theme.m3OnSurface
import com.yuka.musicplayer.ui.theme.m3OnSurfaceVariant
import com.yuka.musicplayer.ui.theme.m3SubtleFill
import com.yuka.musicplayer.ui.theme.m3SurfaceContainerHigh
import com.yuka.musicplayer.ui.theme.m3SurfaceContainerLow
import com.yuka.musicplayer.ui.theme.resolveGroupedPosition

private val SortPillShape = RoundedCornerShape(18.dp)

@Composable
internal fun CatalogSortPill(
    label: String,
    sortOrder: SortOrder,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    TactileBox(
        onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            onClick()
        },
        pressedScale = 0.94f,
        contentPadding = PaddingValues(horizontal = 12.dp),
        modifier = modifier
            .height(36.dp)
            .clip(SortPillShape)
            .background(m3SurfaceContainerHigh().copy(alpha = 0.96f))
            .border(1.dp, m3SubtleFill(alpha = 0.14f), SortPillShape)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            GlyphSort(color = accent, modifier = Modifier.size(14.dp))
            Spacer(modifier = Modifier.width(6.dp))
            val orderSymbol = if (sortOrder == SortOrder.ASCENDING) "↑" else "↓"
            Text(
                text = "$label $orderSymbol",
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
}

@Composable
internal fun <T> CatalogSortModalSheet(
    visible: Boolean,
    eyebrow: String,
    title: String,
    description: String,
    fields: List<T>,
    fieldLabel: (T) -> String,
    currentField: T,
    currentOrder: SortOrder,
    onDismissRequest: () -> Unit,
    onApplySort: (T, SortOrder) -> Unit
) {
    val accent = LocalAccentColor.current
    var selectedOrder by remember(currentOrder) { mutableStateOf(currentOrder) }

    CyberBottomSheet(
        visible = visible,
        onDismissRequest = onDismissRequest,
        maxHeightFraction = 0.58f,
        wrapHeight = true
    ) {
        OtoM3ESheetChrome(
            eyebrow = eyebrow,
            title = title,
            description = description
        ) {
            OtoSegmentedPillRow(
                options = listOf("Ascending", "Descending"),
                selectedIndex = if (selectedOrder == SortOrder.ASCENDING) 0 else 1,
                onSelect = { index ->
                    val nextOrder = if (index == 0) SortOrder.ASCENDING else SortOrder.DESCENDING
                    selectedOrder = nextOrder
                    onApplySort(currentField, nextOrder)
                }
            )

            Spacer(modifier = Modifier.height(14.dp))
            OtoSectionEyebrow(text = "SORT CRITERIA")
            Spacer(modifier = Modifier.height(8.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(OtoRadii.GroupedGap)
            ) {
                fields.forEachIndexed { index, field ->
                    val isSelected = field == currentField
                    OtoGroupedCard(
                        position = resolveGroupedPosition(index, fields.size),
                        containerColor = if (isSelected) accent.copy(alpha = 0.14f) else m3SurfaceContainerLow(),
                        onClick = {
                            onApplySort(field, selectedOrder)
                            onDismissRequest()
                        }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = fieldLabel(field),
                                color = if (isSelected) accent else m3OnSurface(),
                                fontSize = 14.5.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                fontFamily = ModernSansFont
                            )
                            if (isSelected) {
                                GlyphCheck(color = accent, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}
