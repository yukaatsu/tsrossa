package com.yuka.musicplayer.ui.dialogs

import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yuka.musicplayer.ui.components.glyphs.GlyphBolt
import com.yuka.musicplayer.ui.components.glyphs.GlyphFolder
import com.yuka.musicplayer.ui.components.glyphs.GlyphNotification
import com.yuka.musicplayer.ui.components.OtoM3ESheetChrome
import com.yuka.musicplayer.ui.components.OtoTonalButton
import com.yuka.musicplayer.ui.theme.LocalAccentColor
import com.yuka.musicplayer.ui.theme.ModernSansFont

@Composable
fun PermissionSetupDialog(
    isNotificationGranted: Boolean,
    isStorageGranted: Boolean,
    isAllFilesAccessGranted: Boolean = false,
    isBatteryOptimizationIgnored: Boolean = true,
    onRequestNotification: () -> Unit,
    onRequestStorage: () -> Unit,
    onRequestBasicStorage: () -> Unit = onRequestStorage,
    onRequestAllFilesAccess: () -> Unit = {},
    onRequestBatteryOptimization: () -> Unit = {},
    onComplete: () -> Unit
) {
    val accent = LocalAccentColor.current
    val canProceed = isStorageGranted || isAllFilesAccessGranted

    OtoM3ESheetChrome(
        eyebrow = "PERMISSIONS & ACCESS",
        title = "System Access Setup",
        description = "tsrossa requires these permissions so the C++ bit-perfect audio engine and media controls run uninterrupted.",
        modifier = Modifier.fillMaxSize()
    ) {
        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                val isAndroid11Plus = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R
                val effectiveStorageGranted = if (isAndroid11Plus) (isAllFilesAccessGranted || isStorageGranted) else isStorageGranted
                val isFullyGranted = if (isAndroid11Plus) isAllFilesAccessGranted else isStorageGranted

                val badge = when {
                    isFullyGranted -> "FULL ACCESS"
                    effectiveStorageGranted -> "PARTIAL ACCESS"
                    else -> "REQUIRED"
                }
                val desc = when {
                    isFullyGranted -> "Full direct filesystem access enabled. All folders (including .nomedia bypass) and direct FLAC album subfolders are accessible."
                    effectiveStorageGranted && isAndroid11Plus -> "Basic media permission active. On Android 11+ (Samsung One UI), 'All Files Access' is recommended to bypass .nomedia and detect direct FLAC files in subfolders."
                    else -> "Required for the native engine (dr_flac & dr_wav) to read FLAC & WAV files directly from internal memory or MicroSD."
                }
                val actionLabel = when {
                    isFullyGranted -> "Full Access Granted"
                    effectiveStorageGranted && isAndroid11Plus -> "Upgrade to All Files Access"
                    else -> "Grant Storage Access"
                }
                val onAction = if (isAndroid11Plus && !isAllFilesAccessGranted) onRequestAllFilesAccess else onRequestStorage
                val secondaryLabel = if (isAndroid11Plus && !isAllFilesAccessGranted && !isStorageGranted) "Or use basic media access" else null
                val onSecondary = if (secondaryLabel != null) onRequestBasicStorage else null

                PermissionCard(
                    icon = { GlyphFolder(color = accent, modifier = Modifier.size(18.dp)) },
                    title = "Audio Storage Access",
                    badge = badge,
                    isGranted = isFullyGranted,
                    isEssential = true,
                    desc = desc,
                    actionLabel = actionLabel,
                    onAction = onAction,
                    secondaryActionLabel = secondaryLabel,
                    onSecondaryAction = onSecondary
                )
            }

            item {
                PermissionCard(
                    icon = { GlyphNotification(color = accent, modifier = Modifier.size(18.dp)) },
                    title = "Notification & Lockscreen Controls",
                    badge = if (isNotificationGranted) "GRANTED" else "REQUIRED",
                    isGranted = isNotificationGranted,
                    isEssential = true,
                    desc = "Required on Android 13+ to display MediaStyle player controls and bit-perfect DAC status on your notification shade and lockscreen.",
                    actionLabel = if (isNotificationGranted) "Already Granted" else "Grant Notification Permission",
                    onAction = onRequestNotification
                )
            }

            item {
                PermissionCard(
                    icon = { GlyphBolt(color = accent, modifier = Modifier.size(18.dp)) },
                    title = "OEM Background Power (Anti-Kill)",
                    badge = if (isBatteryOptimizationIgnored) "UNRESTRICTED" else "RECOMMENDED",
                    isGranted = isBatteryOptimizationIgnored,
                    isEssential = false,
                    desc = "Important on Xiaomi (HyperOS), OnePlus, Oppo, Vivo, & Samsung so bit-perfect playback isn't terminated when the screen turns off.",
                    actionLabel = if (isBatteryOptimizationIgnored) "Configured" else "Configure Battery Settings",
                    onAction = onRequestBatteryOptimization
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        if (!canProceed) {
            Text(
                text = "Please grant Storage Access to begin scanning and playing music.",
                color = PermissionAmber,
                fontFamily = ModernSansFont,
                fontSize = 11.5.sp,
                modifier = Modifier.padding(bottom = 6.dp)
            )
        }

        OtoTonalButton(
            text = if (canProceed) "Continue to Player" else "Grant Permissions Above",
            onClick = onComplete,
            filled = true,
            enabled = canProceed,
            modifier = Modifier.fillMaxWidth()
        )
    }
}
