package com.yuka.musicplayer.ui.dialogs

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yuka.musicplayer.ui.components.*
import com.yuka.musicplayer.ui.components.glyphs.*
import com.yuka.musicplayer.ui.theme.*
import com.yuka.musicplayer.util.FuzzySearchHelper
import com.yuka.musicplayer.util.SearchScoringEngine

@Composable
fun FilterSelectionModalSheet(
    visible: Boolean,
    title: String,
    options: List<Pair<String, Int>>,
    selectedValue: String?,
    onDismissRequest: () -> Unit,
    onSelectOption: (String?) -> Unit
) {
    val accent = LocalAccentColor.current
    var searchQuery by remember(visible) { mutableStateOf("") }
    val filteredOptions = remember(options, searchQuery) {
        if (searchQuery.isBlank()) {
            options
        } else {
            FuzzySearchHelper.rankItems(options, searchQuery) { (label, _) ->
                listOf(SearchScoringEngine.WeightedField(label, weight = 1.0, allowFuzzy = false))
            }
        }
    }

    CyberBottomSheet(
        visible = visible,
        onDismissRequest = onDismissRequest,
        maxHeightFraction = 0.75f,
        wrapHeight = false
    ) {
        OtoM3ESheetChrome(
            eyebrow = "FILTER",
            title = "Filter by $title",
            description = "${filteredOptions.size} ${if (filteredOptions.size == 1) "option" else "options"} available",
            modifier = Modifier.fillMaxSize()
        ) {
            // Search Bar Pill (48.dp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(m3SurfaceContainerLow())
                    .border(1.dp, m3SubtleFill(alpha = 0.14f), RoundedCornerShape(24.dp))
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                GlyphSearch(color = accent, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(10.dp))
                Box(modifier = Modifier.weight(1f)) {
                    if (searchQuery.isEmpty()) {
                        Text(
                            text = "Search $title...",
                            color = m3OnSurfaceVariant().copy(alpha = 0.65f),
                            fontSize = 13.5.sp,
                            fontFamily = ModernSansFont
                        )
                    }
                    BasicTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        modifier = Modifier.fillMaxWidth(),
                        textStyle = com.yuka.musicplayer.ui.theme.otoInputTextStyle(
                            color = m3OnSurface(),
                            fontSize = 13.5.sp,
                            fontFamily = ModernSansFont
                        ),
                        singleLine = true,
                        cursorBrush = SolidColor(accent)
                    )
                }
                if (searchQuery.isNotEmpty()) {
                    TactileBox(
                        onClick = { searchQuery = "" },
                        pressedScale = 0.85f,
                        modifier = Modifier.size(32.dp).clip(CircleShape)
                    ) {
                        GlyphClose(color = m3OnSurfaceVariant(), modifier = Modifier.size(14.dp))
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            if (selectedValue != null) {
                OtoTonalButton(
                    text = "Clear Filter ($selectedValue)",
                    onClick = {
                        onSelectOption(null)
                        onDismissRequest()
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(10.dp))
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                verticalArrangement = Arrangement.spacedBy(OtoRadii.GroupedGap)
            ) {
                itemsIndexed(filteredOptions) { index, (name, count) ->
                    val isSelected = name == selectedValue
                    OtoGroupedCard(
                        position = resolveGroupedPosition(index, filteredOptions.size),
                        containerColor = if (isSelected) accent.copy(alpha = 0.14f) else m3SurfaceContainerLow(),
                        onClick = {
                            onSelectOption(name)
                            onDismissRequest()
                        }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 13.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = name,
                                color = if (isSelected) accent else m3OnSurface(),
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                fontSize = 14.sp,
                                fontFamily = ModernSansFont,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "$count",
                                color = if (isSelected) accent else m3OnSurfaceVariant(),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                fontFamily = ModernSansFont
                            )
                            if (isSelected) {
                                Spacer(modifier = Modifier.width(10.dp))
                                GlyphCheck(color = accent, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
        }
    }
}
