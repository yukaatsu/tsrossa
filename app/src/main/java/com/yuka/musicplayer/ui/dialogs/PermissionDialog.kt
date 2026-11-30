package com.yuka.musicplayer.ui.dialogs

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yuka.musicplayer.ui.components.OtoGroupedCard
import com.yuka.musicplayer.ui.components.OtoM3ESheetChrome
import com.yuka.musicplayer.ui.components.OtoTonalButton
import com.yuka.musicplayer.ui.components.TactileBox
import com.yuka.musicplayer.ui.theme.GroupedCardPosition
import com.yuka.musicplayer.ui.theme.LocalAccentColor
import com.yuka.musicplayer.ui.theme.ModernSansFont
import com.yuka.musicplayer.ui.theme.m3OnSurface
import com.yuka.musicplayer.ui.theme.m3OnSurfaceVariant
import com.yuka.musicplayer.ui.theme.m3SubtleFill
import com.yuka.musicplayer.ui.theme.m3SurfaceContainerHigh
import com.yuka.musicplayer.ui.theme.m3SurfaceContainerLow

private val PermissionGreen = Color(0xFF16A34A)
private val PermissionAmber = Color(0xFFD97706)

@Composable
fun PermissionStatusRow(
    title: String,
    subtitle: String,
    isGranted: Boolean,
    grantedText: String,
    deniedText: String,
    onActionClick: () -> Unit
) {
    val accent = LocalAccentColor.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(m3SubtleFill(alpha = 0.08f))
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
            Text(
                text = title,
                color = m3OnSurface(),
                fontFamily = ModernSansFont,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                color = m3OnSurfaceVariant(),
                fontFamily = ModernSansFont,
                fontSize = 11.5.sp
            )
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = if (isGranted) grantedText else deniedText,
                color = if (isGranted) PermissionGreen else PermissionAmber,
                fontFamily = ModernSansFont,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold
            )
        }
        TactileBox(
            onClick = onActionClick,
            pressedScale = 0.90f,
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(accent.copy(alpha = 0.16f))
                .padding(horizontal = 12.dp, vertical = 6.dp)
        ) {
            Text(
                text = "SETUP",
                color = accent,
                fontFamily = ModernSansFont,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
fun PermissionCard(
    icon: @Composable () -> Unit,
    title: String,
    badge: String,
    isGranted: Boolean,
    isEssential: Boolean,
    desc: String,
    actionLabel: String,
    onAction: () -> Unit,
    secondaryActionLabel: String? = null,
    onSecondaryAction: (() -> Unit)? = null
) {
    val badgeColor = if (isGranted) PermissionGreen
    else if (isEssential) PermissionAmber
    else m3OnSurfaceVariant()

    OtoGroupedCard(
        position = GroupedCardPosition.SINGLE,
        containerColor = m3SurfaceContainerLow()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(m3SurfaceContainerHigh()),
                        contentAlignment = Alignment.Center
                    ) {
                        icon()
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = title,
                        color = m3OnSurface(),
                        fontFamily = ModernSansFont,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(badgeColor.copy(alpha = 0.16f))
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = badge,
                        color = badgeColor,
                        fontFamily = ModernSansFont,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = desc,
                color = m3OnSurfaceVariant(),
                fontFamily = ModernSansFont,
                fontSize = 11.5.sp,
                lineHeight = 16.5.sp
            )
            Spacer(modifier = Modifier.height(10.dp))

            if (!isGranted) {
                TactileBox(
                    onClick = onAction,
                    pressedScale = 0.94f,
                    contentPadding = PaddingValues(vertical = 11.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 44.dp)
                        .clip(RoundedCornerShape(50))
                        .background(badgeColor.copy(alpha = 0.18f))
                ) {
                    Text(
                        text = actionLabel,
                        color = badgeColor,
                        fontFamily = ModernSansFont,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                if (secondaryActionLabel != null && onSecondaryAction != null) {
                    Spacer(modifier = Modifier.height(6.dp))
                    TactileBox(
                        onClick = onSecondaryAction,
                        pressedScale = 0.94f,
                        contentPadding = PaddingValues(vertical = 10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 42.dp)
                            .clip(RoundedCornerShape(50))
                            .background(m3SubtleFill(alpha = 0.08f))
                    ) {
                        Text(
                            text = secondaryActionLabel,
                            color = m3OnSurfaceVariant(),
                            fontFamily = ModernSansFont,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    com.yuka.musicplayer.ui.components.GlyphCheck(
                        color = PermissionGreen,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = actionLabel,
                        color = m3OnSurfaceVariant(),
                        fontFamily = ModernSansFont,
                        fontSize = 11.5.sp
                    )
                }
            }
        }
    }
}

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

                val badge = if (isFullyGranted) "FULL ACCESS"
                else if (effectiveStorageGranted) "PARTIAL ACCESS"
                else "REQUIRED"

                val desc = if (isFullyGranted) {
                    "Full direct filesystem access enabled. All folders (including .nomedia bypass) and direct FLAC album subfolders are accessible."
                } else if (effectiveStorageGranted && isAndroid11Plus) {
                    "Basic media permission active. On Android 11+ (Samsung One UI), 'All Files Access' is recommended to bypass .nomedia and detect direct FLAC files in subfolders."
                } else {
                    "Required for the native engine (dr_flac & dr_wav) to read FLAC & WAV files directly from internal memory or MicroSD."
                }

                val actionLabel = if (isFullyGranted) {
                    "Full Access Granted"
                } else if (effectiveStorageGranted && isAndroid11Plus) {
                    "Upgrade to All Files Access"
                } else {
                    "Grant Storage Access"
                }

                val onAction = if (isAndroid11Plus && !isAllFilesAccessGranted) {
                    onRequestAllFilesAccess
                } else {
                    onRequestStorage
                }

                val secondaryLabel = if (isAndroid11Plus && !isAllFilesAccessGranted && !isStorageGranted) {
                    "Or use basic media access"
                } else null

                val onSecondary = if (isAndroid11Plus && !isAllFilesAccessGranted && !isStorageGranted) {
                    onRequestBasicStorage
                } else null

                PermissionCard(
                    icon = { com.yuka.musicplayer.ui.components.GlyphFolder(color = accent, modifier = Modifier.size(18.dp)) },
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
                    icon = { com.yuka.musicplayer.ui.components.GlyphNotification(color = accent, modifier = Modifier.size(18.dp)) },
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
                    icon = { com.yuka.musicplayer.ui.components.GlyphBolt(color = accent, modifier = Modifier.size(18.dp)) },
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
