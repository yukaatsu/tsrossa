package com.yuka.musicplayer.ui.dialogs

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yuka.musicplayer.ui.components.glyphs.GlyphRefresh
import com.yuka.musicplayer.ui.components.OtoGroupedCard
import com.yuka.musicplayer.ui.components.OtoM3ESheetChrome
import com.yuka.musicplayer.ui.components.OtoMarkdownText
import com.yuka.musicplayer.ui.components.OtoTonalButton
import com.yuka.musicplayer.ui.theme.GroupedCardPosition
import com.yuka.musicplayer.ui.theme.LocalAccentColor
import com.yuka.musicplayer.ui.theme.ModernSansFont
import com.yuka.musicplayer.ui.theme.m3OnSurface
import com.yuka.musicplayer.ui.theme.m3OnSurfaceVariant
import com.yuka.musicplayer.ui.theme.m3SurfaceContainerLow
import com.yuka.musicplayer.update.DownloadState
import com.yuka.musicplayer.update.ReleaseInfo
import com.yuka.musicplayer.update.UpdateCheckState
import com.yuka.musicplayer.util.AudioFormatters
import java.io.File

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
            UpdateVersionTimelineCard(
                currentVersion = currentVersion,
                updateCheckState = updateCheckState,
                accent = accent,
                readyGreen = readyGreen,
                amberWarn = amberWarn
            )

            if (!canInstallPackages) {
                OtoGroupedCard(
                    position = GroupedCardPosition.SINGLE,
                    containerColor = amberWarn.copy(alpha = 0.14f)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            "Permission Required: Install Unknown Apps",
                            color = amberWarn,
                            fontFamily = ModernSansFont,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            "Android requires permission to install APK updates from this app.",
                            color = m3OnSurfaceVariant(),
                            fontFamily = ModernSansFont,
                            fontSize = 12.sp
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        OtoTonalButton(
                            text = "Grant in Settings",
                            onClick = onOpenPermissionSettings,
                            height = 38.dp
                        )
                    }
                }
            }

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
                                .heightIn(min = 64.dp, max = 180.dp)
                                .verticalScroll(rememberScrollState())
                        ) {
                            OtoMarkdownText(
                                markdown = activeRelease.changelog.ifBlank { "No release notes provided." }
                            )
                        }
                    }
                }
            }

            UpdateDownloadSection(
                updateCheckState = updateCheckState,
                downloadState = downloadState,
                accent = accent,
                onDownloadAndInstall = onDownloadAndInstall,
                onInstallFile = onInstallFile
            )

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

@Composable
private fun UpdateDownloadSection(
    updateCheckState: UpdateCheckState,
    downloadState: DownloadState,
    accent: Color,
    onDownloadAndInstall: (ReleaseInfo) -> Unit,
    onInstallFile: (File) -> Unit
) {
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
                        text = "${AudioFormatters.formatFileSizeMb(downloadState.downloadedBytes, 1)} / ${AudioFormatters.formatFileSizeMb(downloadState.totalBytes, 1)}",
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
                val sizeLabel = AudioFormatters.formatFileSizeMb(updateCheckState.release.apkSize, decimals = 1)
                OtoTonalButton(
                    text = "Download & Install ($sizeLabel)",
                    onClick = { onDownloadAndInstall(updateCheckState.release) },
                    filled = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}
