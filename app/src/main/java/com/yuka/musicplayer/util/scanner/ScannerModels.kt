package com.yuka.musicplayer.util.scanner

import com.yuka.musicplayer.model.ScannedMusicItem

data class IncrementalScanResult(
    val items: List<ScannedMusicItem>,
    val hasChanges: Boolean
)

data class ScanDiagnosticsSummary(
    val timestampMs: Long,
    val rootPath: String,
    val allFilesAccessGranted: Boolean,
    val isForceRescan: Boolean,
    val layer1WalkCount: Int,
    val layer2ReindexTriggered: Boolean,
    val layer2AfterReindexCount: Int,
    val layer3MediaStoreAdded: Int,
    val layer4SafBridgeAdded: Int,
    val totalDiscovered: Int,
    val blockingNomediaPaths: List<String>,
    val elapsedMs: Long
)
