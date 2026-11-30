package com.yuka.musicplayer.ui.dialogs

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yuka.musicplayer.ui.components.GlyphRefresh
import com.yuka.musicplayer.ui.components.GlyphSparkle
import com.yuka.musicplayer.ui.components.OtoGroupedCard
import com.yuka.musicplayer.ui.components.OtoM3ESheetChrome
import com.yuka.musicplayer.ui.components.OtoTonalButton
import com.yuka.musicplayer.ui.theme.GroupedCardPosition
import com.yuka.musicplayer.ui.theme.LocalAccentColor
import com.yuka.musicplayer.ui.theme.ModernSansFont
import com.yuka.musicplayer.ui.theme.m3OnSurface
import com.yuka.musicplayer.ui.theme.m3OnSurfaceVariant
import com.yuka.musicplayer.ui.theme.m3SurfaceContainerHigh
import com.yuka.musicplayer.ui.theme.m3SurfaceContainerLow
import com.yuka.musicplayer.ui.theme.resolveOnAccentColor
import com.yuka.musicplayer.update.DownloadState
import com.yuka.musicplayer.update.ReleaseInfo
import com.yuka.musicplayer.update.UpdateCheckState
import java.io.File
import java.util.Locale

@Composable
fun UpdatePanel(
    currentVersion: String,
    updateCheckState: UpdateCheckState,
    downloadState: DownloadState,
    onCheckForUpdate: () -> Unit,
    onDownloadAndInstall: (ReleaseInfo) -> Unit,
    onInstallFile: (File) -> Unit,
    onOpenPermissionSettings: () -> Unit,
    canInstallPackages: Boolean
) {
    val accent = LocalAccentColor.current
    val readyGreen = Color(0xFF16A34A)
    val amberWarn = Color(0xFFD97706)

    OtoM3ESheetChrome(
        eyebrow = "RELEASE TIMELINE",
        title = "Software Updates",
        description = "GitHub releases & direct APK changelog timeline",
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Oto i2/i4.xml Version Timeline Card
            OtoGroupedCard(
                position = GroupedCardPosition.SINGLE,
                containerColor = m3SurfaceContainerLow()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Node 1: Installed Build
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(accent)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "Installed Version",
                            color = m3OnSurfaceVariant(),
                            fontFamily = ModernSansFont,
                            fontSize = 13.sp,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "v$currentVersion",
                            color = m3OnSurface(),
                            fontFamily = ModernSansFont,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    // Connector line
                    Box(
                        modifier = Modifier
                            .padding(start = 4.dp)
                            .width(2.dp)
                            .height(14.dp)
                            .background(m3OnSurfaceVariant().copy(alpha = 0.25f))
                    )

                    // Node 2: Remote Release State
                    when (updateCheckState) {
                        is UpdateCheckState.Checking -> {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(amberWarn)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = "Checking GitHub releases...",
                                    color = amberWarn,
                                    fontFamily = ModernSansFont,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                        is UpdateCheckState.UpToDate -> {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(readyGreen)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = "Up to date (${updateCheckState.latestTag})",
                                    color = readyGreen,
                                    fontFamily = ModernSansFont,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                        is UpdateCheckState.UpdateAvailable -> {
                            val rel = updateCheckState.release
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier
                                            .size(10.dp)
                                            .clip(CircleShape)
                                            .background(readyGreen)
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    GlyphSparkle(color = readyGreen, modifier = Modifier.size(15.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "UPDATE AVAILABLE: ${rel.tagName}",
                                        color = readyGreen,
                                        fontFamily = ModernSansFont,
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 20.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("Target Version", color = m3OnSurfaceVariant(), fontFamily = ModernSansFont, fontSize = 12.sp)
                                    Text("v$currentVersion -> ${rel.tagName}", color = readyGreen, fontFamily = ModernSansFont, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 20.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("Package Size", color = m3OnSurfaceVariant(), fontFamily = ModernSansFont, fontSize = 12.sp)
                                    Text(
                                        text = String.format(Locale.US, "%.1f MB", rel.apkSize / (1024.0 * 1024.0)),
                                        color = m3OnSurface(),
                                        fontFamily = ModernSansFont,
                                        fontSize = 12.sp
                                    )
                                }
                            }
                        }
                        is UpdateCheckState.Error -> {
                            Column {
                                Text("Status: Error", color = Color(0xFFFF5252), fontFamily = ModernSansFont, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(updateCheckState.message, color = m3OnSurfaceVariant(), fontFamily = ModernSansFont, fontSize = 12.sp)
                            }
                        }
                        is UpdateCheckState.Idle -> {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(m3OnSurfaceVariant().copy(alpha = 0.45f))
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text("Ready to check GitHub releases", color = m3OnSurfaceVariant(), fontFamily = ModernSansFont, fontSize = 13.sp)
                            }
                        }
                    }
                }
            }

            // Permission Warning if cannot install packages
            if (!canInstallPackages) {
                OtoGroupedCard(
                    position = GroupedCardPosition.SINGLE,
                    containerColor = amberWarn.copy(alpha = 0.14f)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text("Permission Required: Install Unknown Apps", color = amberWarn, fontFamily = ModernSansFont, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        Spacer(modifier = Modifier.height(3.dp))
                        Text("Android requires permission to install APK updates from this app.", color = m3OnSurfaceVariant(), fontFamily = ModernSansFont, fontSize = 12.sp)
                        Spacer(modifier = Modifier.height(10.dp))
                        OtoTonalButton(
                            text = "Grant in Settings",
                            onClick = onOpenPermissionSettings,
                            height = 38.dp
                        )
                    }
                }
            }

            // Release Notes Timeline Content
            val activeRelease = when (updateCheckState) {
                is UpdateCheckState.UpdateAvailable -> updateCheckState.release
                is UpdateCheckState.UpToDate -> updateCheckState.release
                else -> null
            }
            if (activeRelease != null) {
                OtoGroupedCard(
                    position = GroupedCardPosition.SINGLE,
                    containerColor = m3SurfaceContainerLow()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            text = "Release Notes (${activeRelease.tagName})",
                            color = m3OnSurface(),
                            fontFamily = ModernSansFont,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 64.dp, max = 160.dp)
                                .verticalScroll(rememberScrollState())
                        ) {
                            Text(
                                text = if (activeRelease.changelog.isNotBlank()) activeRelease.changelog else "No release notes provided.",
                                color = m3OnSurfaceVariant(),
                                fontFamily = ModernSansFont,
                                fontSize = 12.sp,
                                lineHeight = 16.5.sp
                            )
                        }
                    }
                }
            }

            // Download & Progress Section
            when (downloadState) {
                is DownloadState.Downloading -> {
                    OtoGroupedCard(
                        position = GroupedCardPosition.SINGLE,
                        containerColor = m3SurfaceContainerLow()
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Downloading update...", color = m3OnSurface(), fontFamily = ModernSansFont, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                Text("${(downloadState.progress * 100).toInt()}%", color = accent, fontFamily = ModernSansFont, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = String.format(
                                    Locale.US,
                                    "%.1f MB / %.1f MB",
                                    downloadState.downloadedBytes / 1048576.0,
                                    downloadState.totalBytes / 1048576.0
                                ),
                                color = m3OnSurfaceVariant(),
                                fontFamily = ModernSansFont,
                                fontSize = 11.5.sp
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(m3OnSurfaceVariant().copy(alpha = 0.2f))
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(downloadState.progress)
                                        .fillMaxHeight()
                                        .clip(RoundedCornerShape(3.dp))
                                        .background(accent)
                                )
                            }
                        }
                    }
                }
                is DownloadState.ReadyToInstall -> {
                    OtoTonalButton(
                        text = "Launch Package Installer",
                        onClick = { onInstallFile(downloadState.apkFile) },
                        filled = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                is DownloadState.Error -> {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Download failed: ${downloadState.message}", color = Color(0xFFFF5252), fontFamily = ModernSansFont, fontSize = 12.sp)
                        if (updateCheckState is UpdateCheckState.UpdateAvailable) {
                            OtoTonalButton(
                                text = "Retry Download",
                                onClick = { onDownloadAndInstall(updateCheckState.release) },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
                is DownloadState.Idle -> {
                    if (updateCheckState is UpdateCheckState.UpdateAvailable) {
                        val sizeLabel = String.format(Locale.US, "%.1f MB", updateCheckState.release.apkSize / (1024.0 * 1024.0))
                        OtoTonalButton(
                            text = "Download & Install ($sizeLabel)",
                            onClick = { onDownloadAndInstall(updateCheckState.release) },
                            filled = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            OtoTonalButton(
                text = if (updateCheckState is UpdateCheckState.Checking) "Checking releases..." else "Check for Updates",
                onClick = onCheckForUpdate,
                leadingIcon = {
                    GlyphRefresh(color = accent, modifier = Modifier.size(16.dp))
                },
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(6.dp))
        }
    }
}
