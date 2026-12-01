package com.yuka.musicplayer.ui.diagnostics

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Divider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yuka.musicplayer.model.RefusedTrackEntry
import com.yuka.musicplayer.ui.components.glyphs.GlyphClipboard
import com.yuka.musicplayer.ui.components.OtoTonalButton
import com.yuka.musicplayer.ui.theme.LocalAccentColor
import com.yuka.musicplayer.ui.theme.ModernSansFont
import com.yuka.musicplayer.ui.theme.m3OnSurface
import com.yuka.musicplayer.ui.theme.m3OnSurfaceVariant
import com.yuka.musicplayer.ui.theme.m3SubtleFill

/**
 * Pure presentation Composable for System Logs & Diagnostics.
 * All disk, SharedPreferences, USB hardware, and export side effects live in
 * [DiagnosticsSnapshotLoader] and [DiagnosticsExportController].
 */
@Composable
fun SystemLogsPanel(
    dacName: String,
    storageSnapshot: StorageDiagnosticsSnapshot,
    javaAudit: String,
    nativeAudit: String,
    isDeviceWedged: Boolean,
    isDacConnected: Boolean,
    isPlaying: Boolean,
    sourceSampleRate: Int,
    sourceBitDepth: Int,
    outputSampleRate: Int,
    outputBitDepth: Int,
    uacVersion: Int,
    claimedInterfaces: String,
    isSampleRateUnverified: Boolean,
    negotiatedSampleRate: Int,
    recentErrorCount: Int,
    supportedSampleRates: String,
    supportedBitDepths: String,
    refusedTrackHistory: List<RefusedTrackEntry>,
    isHardwareVolumeActive: Boolean = false,
    isPeqEnabled: Boolean = false,
    isCompressorEnabled: Boolean = false,
    isBitPerfectDirectPass: Boolean = false,
    isGaplessReady: Boolean = false,
    onCopyReport: () -> Unit,
    onShareReport: () -> Unit,
    onReconnectDac: () -> Unit,
    logsContent: @Composable () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 4.dp, vertical = 2.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f, fill = false)
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .background(
                            if (isDacConnected && !isDeviceWedged) LocalAccentColor.current else Color.Red,
                            shape = CircleShape
                        )
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column {
                    Text(
                        text = "System Logs & Diagnostics",
                        color = m3OnSurface(),
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = ModernSansFont,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Bit-perfect UAC2 & hardware audit",
                        color = m3OnSurfaceVariant(),
                        fontSize = 11.5.sp,
                        fontFamily = ModernSansFont
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OtoTonalButton(
                text = "Copy Report",
                onClick = onCopyReport,
                height = 42.dp,
                leadingIcon = {
                    GlyphClipboard(
                        color = LocalAccentColor.current,
                        modifier = Modifier.size(14.dp)
                    )
                },
                modifier = Modifier.weight(1f)
            )

            OtoTonalButton(
                text = "Share Report",
                onClick = onShareReport,
                height = 42.dp,
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(modifier = Modifier.height(10.dp))
        Divider(color = m3SubtleFill(alpha = 0.12f), thickness = 1.dp)

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.Start,
            verticalArrangement = Arrangement.Top
        ) {
            StorageDiagnosticsSection(storage = storageSnapshot)

            HardwareDiagnosticsSection(
                dacName = dacName,
                isDacConnected = isDacConnected,
                isDeviceWedged = isDeviceWedged,
                uacVersion = uacVersion,
                claimedInterfaces = claimedInterfaces,
                supportedSampleRates = supportedSampleRates,
                supportedBitDepths = supportedBitDepths,
                onReconnectDac = onReconnectDac
            )

            SignalPathDiagnosticsSection(
                isDacConnected = isDacConnected,
                isPlaying = isPlaying,
                sourceSampleRate = sourceSampleRate,
                sourceBitDepth = sourceBitDepth,
                outputSampleRate = outputSampleRate,
                outputBitDepth = outputBitDepth,
                negotiatedSampleRate = negotiatedSampleRate,
                isSampleRateUnverified = isSampleRateUnverified,
                recentErrorCount = recentErrorCount
            )

            EngineConfigSection(
                outputBitDepth = outputBitDepth,
                isGaplessReady = isGaplessReady,
                isHardwareVolumeActive = isHardwareVolumeActive,
                isBitPerfectDirectPass = isBitPerfectDirectPass,
                isPeqEnabled = isPeqEnabled,
                isCompressorEnabled = isCompressorEnabled
            )

            UsbAuditSection(
                isDacConnected = isDacConnected,
                javaAudit = javaAudit,
                nativeAudit = nativeAudit
            )

            RefusedTracksSection(refusedTrackHistory = refusedTrackHistory)

            LogSectionHeader("LOGCAT")
            logsContent()

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}
