package com.yuka.musicplayer.ui.dialogs

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yuka.musicplayer.ui.components.CyberBottomSheet
import com.yuka.musicplayer.ui.components.OtoDialogScaffold
import com.yuka.musicplayer.ui.theme.LocalAccentColor
import com.yuka.musicplayer.ui.theme.ModernSansFont
import com.yuka.musicplayer.ui.theme.m3OnSurface
import com.yuka.musicplayer.ui.theme.m3OnSurfaceVariant
import com.yuka.musicplayer.ui.theme.m3SubtleFill
import com.yuka.musicplayer.ui.theme.m3SurfaceContainerLow

@Composable
fun CreatePlaylistDialog(
    visible: Boolean,
    onDismissRequest: () -> Unit,
    onConfirmCreate: (String) -> Unit
) {
    var playlistName by remember(visible) { mutableStateOf("") }
    val accent = LocalAccentColor.current
    val focusManager = LocalFocusManager.current

    CyberBottomSheet(
        visible = visible,
        onDismissRequest = onDismissRequest,
        maxHeightFraction = 0.60f,
        wrapHeight = true
    ) {
        OtoDialogScaffold(
            title = "New Playlist",
            description = "Enter a name for your custom playlist.",
            negativeText = "Cancel",
            onNegative = {
                focusManager.clearFocus(force = true)
                onDismissRequest()
            },
            positiveText = "Create",
            positiveEnabled = playlistName.isNotBlank(),
            onPositive = {
                val trimmed = playlistName.trim()
                if (trimmed.isNotEmpty()) {
                    focusManager.clearFocus(force = true)
                    onConfirmCreate(trimmed)
                }
            }
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(m3SurfaceContainerLow())
                    .border(1.dp, m3SubtleFill(alpha = 0.14f), RoundedCornerShape(16.dp))
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                BasicTextField(
                    value = playlistName,
                    onValueChange = { playlistName = it },
                    modifier = Modifier.fillMaxWidth(),
                    textStyle = com.yuka.musicplayer.ui.theme.otoInputTextStyle(
                        color = m3OnSurface(),
                        fontFamily = ModernSansFont,
                        fontSize = 14.5.sp
                    ),
                    cursorBrush = SolidColor(accent),
                    singleLine = true,
                    decorationBox = { innerTextField ->
                        if (playlistName.isEmpty()) {
                            Text(
                                text = "Playlist name...",
                                color = m3OnSurfaceVariant().copy(alpha = 0.55f),
                                fontSize = 14.5.sp,
                                fontFamily = ModernSansFont
                            )
                        }
                        innerTextField()
                    }
                )
            }
        }
    }
}
