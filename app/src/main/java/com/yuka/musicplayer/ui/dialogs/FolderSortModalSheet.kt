package com.yuka.musicplayer.ui.dialogs

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yuka.musicplayer.model.FolderSortField
import com.yuka.musicplayer.model.SortOrder
import com.yuka.musicplayer.ui.components.CyberBottomSheet
import com.yuka.musicplayer.ui.components.glyphs.GlyphCheck
import com.yuka.musicplayer.ui.components.OtoGroupedCard
import com.yuka.musicplayer.ui.components.OtoM3ESheetChrome
import com.yuka.musicplayer.ui.components.OtoSectionEyebrow
import com.yuka.musicplayer.ui.components.OtoSegmentedPillRow
import com.yuka.musicplayer.ui.theme.LocalAccentColor
import com.yuka.musicplayer.ui.theme.ModernSansFont
import com.yuka.musicplayer.ui.theme.OtoRadii
import com.yuka.musicplayer.ui.theme.m3OnSurface
import com.yuka.musicplayer.ui.theme.m3SurfaceContainerLow
import com.yuka.musicplayer.ui.theme.resolveGroupedPosition

@Composable
fun FolderSortModalSheet(
    visible: Boolean,
    currentField: FolderSortField,
    currentOrder: SortOrder,
    onDismissRequest: () -> Unit,
    onApplySort: (FolderSortField, SortOrder) -> Unit
) {
    val accent = LocalAccentColor.current
    var selectedOrder by remember(currentOrder) { mutableStateOf(currentOrder) }
    val folderFields = FolderSortField.values()

    CyberBottomSheet(
        visible = visible,
        onDismissRequest = onDismissRequest,
        maxHeightFraction = 0.55f,
        wrapHeight = true
    ) {
        OtoM3ESheetChrome(
            eyebrow = "FOLDERS",
            title = "Sort Folders",
            description = "Choose sort direction and criteria for directory browsing"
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
                folderFields.forEachIndexed { index, field ->
                    val isSelected = field == currentField
                    OtoGroupedCard(
                        position = resolveGroupedPosition(index, folderFields.size),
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
                                text = field.displayName,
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
