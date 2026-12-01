package com.yuka.musicplayer.ui.diagnostics

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.core.content.FileProvider
import com.yuka.musicplayer.audio.AudioEngine
import com.yuka.musicplayer.audio.AudioPlayerManager
import com.yuka.musicplayer.core.logging.AppLogger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Handles diagnostic report collection, clipboard export, and Android FileProvider sharing off the Main thread.
 */
object DiagnosticsExportController {

    suspend fun copyReportToClipboard(
        context: Context,
        request: DiagnosticReportInput,
        audioEngine: AudioEngine = AudioPlayerManager.audioEngine
    ) {
        withContext(Dispatchers.IO) {
            try {
                val enriched = buildEnrichedReportInput(context, request, audioEngine)
                val report = formatDiagnosticReport(enriched)
                withContext(Dispatchers.Main) {
                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    val clip = ClipData.newPlainText("tsrossa_diagnostics", report)
                    clipboard.setPrimaryClip(clip)
                    Toast.makeText(context, "Report copied to clipboard!", Toast.LENGTH_SHORT).show()
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    Toast.makeText(context, "Failed to copy report: ${e.message}", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    suspend fun shareReportFile(
        context: Context,
        request: DiagnosticReportInput,
        audioEngine: AudioEngine = AudioPlayerManager.audioEngine
    ) {
        withContext(Dispatchers.IO) {
            try {
                val enriched = buildEnrichedReportInput(context, request, audioEngine)
                val fullReport = formatDiagnosticReport(enriched)
                val diagDir = File(context.cacheDir, "diagnostics").apply { mkdirs() }
                diagDir.listFiles()?.forEach { it.delete() }
                val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
                val reportFile = File(diagDir, "tsrossa_diagnostics_$timestamp.txt")
                reportFile.writeText(fullReport, Charsets.UTF_8)

                val fileUri = FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    reportFile
                )
                withContext(Dispatchers.Main) {
                    val sendIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_STREAM, fileUri)
                        clipData = ClipData.newRawUri("tsrossa_diagnostics", fileUri)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    val shareIntent = Intent.createChooser(sendIntent, "Share tsrossa Diagnostics (.txt)")
                    context.startActivity(shareIntent)
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    Toast.makeText(context, "Failed to share report: ${e.message}", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private suspend fun buildEnrichedReportInput(
        context: Context,
        base: DiagnosticReportInput,
        audioEngine: AudioEngine
    ): DiagnosticReportInput {
        AppLogger.syncFromProcessLogcat(350)
        val procLogcat = AppLogger.readProcessLogcat(300)
        val currentAppLogs = AppLogger.entries.value
        val storage = DiagnosticsSnapshotLoader.loadStorageSnapshot(context)
        val traces = DiagnosticsSnapshotLoader.loadUsbAuditTraces(audioEngine)
        return base.copy(
            storageSnapshot = storage,
            javaTrace = traces.javaTrace,
            nativeAudit = traces.nativeAudit,
            appLogs = currentAppLogs,
            logcatLines = procLogcat
        )
    }
}
