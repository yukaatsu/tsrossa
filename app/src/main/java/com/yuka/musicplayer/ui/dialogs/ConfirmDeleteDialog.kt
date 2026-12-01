package com.yuka.musicplayer.ui.dialogs

import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yuka.musicplayer.ui.components.CyberBottomSheet
import com.yuka.musicplayer.ui.components.glyphs.GlyphDelete
import com.yuka.musicplayer.ui.components.OtoDialogScaffold
import com.yuka.musicplayer.ui.theme.ModernSansFont
import com.yuka.musicplayer.ui.theme.m3OnSurfaceVariant
import java.io.File

/**
 * Confirmation dialog for deleting one or multiple audio tracks from local storage.
 */
@Composable
fun ConfirmDeleteDialog(
    visible: Boolean,
    tracksToDelete: List<File>,
    onDismissRequest: () -> Unit,
    onConfirmDelete: (List<File>) -> Unit
) {
    var rememberedTracks by remember { mutableStateOf<List<File>>(emptyList()) }
    if (tracksToDelete.isNotEmpty()) {
        rememberedTracks = tracksToDelete
    }
    val activeTracks = if (tracksToDelete.isNotEmpty()) tracksToDelete else rememberedTracks
    if (!visible && activeTracks.isEmpty()) return

    val isSingle = activeTracks.size == 1
    val titleText = if (isSingle) "Delete Track" else "Delete ${activeTracks.size} Tracks"
    val itemDescription = if (isSingle) {
        val file = activeTracks.first()
        file.nameWithoutExtension.ifEmpty { file.name }
    } else {
        "${activeTracks.size} selected tracks"
    }

    CyberBottomSheet(
        visible = visible && tracksToDelete.isNotEmpty(),
        onDismissRequest = onDismissRequest,
        maxWidth = 420.dp,
        wrapHeight = true
    ) {
        OtoDialogScaffold(
            title = titleText,
            description = "Are you sure you want to permanently delete $itemDescription from device storage?",
            icon = { GlyphDelete(color = Color(0xFFFF5252), modifier = Modifier.size(22.dp)) },
            negativeText = "Cancel",
            onNegative = onDismissRequest,
            positiveText = "Delete",
            positiveDestructive = true,
            onPositive = {
                onDismissRequest()
                onConfirmDelete(activeTracks)
            }
        ) {
            Text(
                text = "Physical audio files will be permanently removed from storage and cannot be restored.",
                color = m3OnSurfaceVariant(),
                fontSize = 12.5.sp,
                fontFamily = ModernSansFont,
                lineHeight = 18.sp
            )
        }
    }
}
