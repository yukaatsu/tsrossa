package com.yuka.musicplayer.util.scanner

import android.content.Context
import android.os.SystemClock
import com.yuka.musicplayer.core.logging.AppLogger
import com.yuka.musicplayer.model.ScannedMusicItem
import com.yuka.musicplayer.util.scanner.IncrementalScanResult
import com.yuka.musicplayer.util.scanner.ScanDiagnosticsSummary
import java.io.File
import com.yuka.musicplayer.util.isAllFilesAccessGranted

/**
 * 4-layer filesystem audio discovery coordinator (L1 direct FUSE walk -> L2 MediaScanner reindex
 * -> L3 MediaStore fallback -> L4 SAF document-tree bridge) and lightweight extension/fingerprint helpers.
 */
object AudioDiscoveryEngine {
    val SUPPORTED_EXTENSIONS = setOf("flac", "wav")

    val RECOGNIZED_UNSUPPORTED_EXTENSIONS = setOf(
        "mp3", "m4a", "aac", "ogg", "opus", "wma", "alac", "aiff", "dsf", "dff", "ape", "wv"
    )

    val ALL_AUDIO_EXTENSIONS = SUPPORTED_EXTENSIONS + RECOGNIZED_UNSUPPORTED_EXTENSIONS

    @Volatile
    var lastScanDiagnostics: ScanDiagnosticsSummary? = null

    fun canonicalizeFile(file: File): File =
        runCatching { file.canonicalFile }.getOrDefault(file.absoluteFile)

    internal fun escapeSqlLike(input: String): String =
        MediaStoreDiscoveryFallback.escapeSqlLike(input)

    internal fun resolveSafDocumentIdToFile(
        docId: String,
        primaryExternalRoot: String = "/storage/emulated/0"
    ): File? = SafTreeDiscoveryBridge.resolveSafDocumentIdToFile(docId, primaryExternalRoot)

    fun findBlockingNomediaFiles(rootDir: File): List<String> {
        val found = ArrayList<String>()
        val seen = HashSet<String>()
        var curr: File? = canonicalizeFile(rootDir)
        var hops = 0
        while (curr != null && hops < 16) {
            val nomedia = File(curr, ".nomedia")
            val key = nomedia.absolutePath
            if (seen.add(key) && runCatching { nomedia.exists() }.getOrDefault(false)) {
                found.add(key)
            }
            val p = curr.absolutePath
            if (p == "/" || p == "/storage" || p == "/storage/emulated" || p == "/storage/emulated/0") {
                break
            }
            if (curr.parentFile?.absolutePath == "/storage") {
                break
            }
            curr = curr.parentFile
            hops++
        }
        return found
    }

    fun shouldEnterDirectory(dir: File, rootDir: File): Boolean {
        if (dir == rootDir) return true
        return !dir.name.startsWith(".")
    }

    fun discoverAudioFilesResilient(
        rootDir: File,
        context: Context? = null,
        isForceRescan: Boolean = false
    ): List<File> {
        val canonRoot = canonicalizeFile(rootDir)
        if (!canonRoot.exists() || !canonRoot.isDirectory) return emptyList()

        val startTime = SystemClock.elapsedRealtime()
        val foundFiles = LinkedHashMap<String, File>()

        fun collectFromWalk() {
            canonRoot.walkTopDown()
                .onEnter { dir -> shouldEnterDirectory(dir, canonRoot) }
                .forEach { file ->
                    if (file.isFile && !file.name.startsWith(".")) {
                        val ext = file.extension.lowercase()
                        if (ext in ALL_AUDIO_EXTENSIONS) {
                            val canonF = canonicalizeFile(file)
                            foundFiles[canonF.absolutePath] = canonF
                        }
                    }
                }
        }

        collectFromWalk()
        val l1Count = foundFiles.size

        if (context == null) {
            val elapsedMs = SystemClock.elapsedRealtime() - startTime
            lastScanDiagnostics = ScanDiagnosticsSummary(
                timestampMs = System.currentTimeMillis(),
                rootPath = canonRoot.absolutePath,
                allFilesAccessGranted = false,
                isForceRescan = isForceRescan,
                layer1WalkCount = l1Count,
                layer2ReindexTriggered = false,
                layer2AfterReindexCount = l1Count,
                layer3MediaStoreAdded = 0,
                layer4SafBridgeAdded = 0,
                totalDiscovered = foundFiles.size,
                blockingNomediaPaths = findBlockingNomediaFiles(canonRoot),
                elapsedMs = elapsedMs
            )
            return foundFiles.values.toList()
        }

        val hasAllFilesAccess = isAllFilesAccessGranted(context)
        var l2Triggered = false
        var l2AfterCount = l1Count

        if (isForceRescan || foundFiles.isEmpty()) {
            l2Triggered = true
            MediaStoreDiscoveryFallback.triggerMediaScannerReindexSync(context, canonRoot)
            collectFromWalk()
            l2AfterCount = foundFiles.size
        }

        val preL3 = foundFiles.size
        if (foundFiles.isEmpty() || !hasAllFilesAccess) {
            val msFiles = MediaStoreDiscoveryFallback.queryMediaStoreForAudioFiles(context, canonRoot)
            for (f in msFiles) {
                val canonF = canonicalizeFile(f)
                foundFiles.putIfAbsent(canonF.absolutePath, canonF)
            }
        }
        val l3Added = foundFiles.size - preL3

        val preL4 = foundFiles.size
        if (foundFiles.isEmpty()) {
            val safFiles = SafTreeDiscoveryBridge.querySafDocumentTreeBridge(context, canonRoot)
            for (f in safFiles) {
                val canonF = canonicalizeFile(f)
                foundFiles.putIfAbsent(canonF.absolutePath, canonF)
            }
        }
        val l4Added = foundFiles.size - preL4

        val elapsedMs = SystemClock.elapsedRealtime() - startTime
        val blockingNomedia = findBlockingNomediaFiles(canonRoot)
        lastScanDiagnostics = ScanDiagnosticsSummary(
            timestampMs = System.currentTimeMillis(),
            rootPath = canonRoot.absolutePath,
            allFilesAccessGranted = hasAllFilesAccess,
            isForceRescan = isForceRescan,
            layer1WalkCount = l1Count,
            layer2ReindexTriggered = l2Triggered,
            layer2AfterReindexCount = l2AfterCount,
            layer3MediaStoreAdded = l3Added,
            layer4SafBridgeAdded = l4Added,
            totalDiscovered = foundFiles.size,
            blockingNomediaPaths = blockingNomedia,
            elapsedMs = elapsedMs
        )

        runCatching {
            AppLogger.i(
                "STORAGE",
                "Scan root='${canonRoot.absolutePath}' (exists=${canonRoot.exists()}, canRead=${canonRoot.canRead()}, " +
                    "allFilesAccess=$hasAllFilesAccess) -> ${foundFiles.size} tracks in ${elapsedMs}ms " +
                    "[L1=$l1Count, L2=${if (l2Triggered) l2AfterCount else "skip"}, L3=+$l3Added, L4=+$l4Added, " +
                    "nomediaAncestors=${blockingNomedia.size}]"
            )
        }
        return foundFiles.values.toList()
    }

    fun scanMusicDirectoryIncremental(
        context: Context,
        rootDir: File,
        cachedItems: List<ScannedMusicItem>? = null
    ): IncrementalScanResult =
        LibraryIncrementalSyncer.scanMusicDirectoryIncremental(context, rootDir, cachedItems)

    fun scanMusicDirectory(
        rootDir: File,
        context: Context? = null,
        isForceRescan: Boolean = false
    ): List<ScannedMusicItem> =
        LibraryIncrementalSyncer.scanMusicDirectory(rootDir, context, isForceRescan)

    fun getRelativeBreadcrumb(file: File, rootDir: File): String =
        LibraryIncrementalSyncer.getRelativeBreadcrumb(file, rootDir)

    fun filterPlayableFiles(items: List<ScannedMusicItem>): List<File> =
        items.asSequence().filter { it.isSupported }.map { it.file }.toList()

    fun isSupportedAudioFile(file: File): Boolean =
        file.extension.lowercase() in SUPPORTED_EXTENSIONS

    fun computeDirectoryStructureFingerprint(rootDir: File): Long {
        if (!rootDir.exists() || !rootDir.isDirectory) return 0L
        var hash = 1125899906842597L
        runCatching {
            rootDir.walkTopDown()
                .onEnter { dir -> shouldEnterDirectory(dir, rootDir) }
                .forEach { file ->
                    if (!file.name.startsWith(".")) {
                        hash = 31L * hash + file.name.hashCode()
                        hash = 31L * hash + (file.lastModified() xor (file.length() shl 16))
                    }
                }
        }
        return hash
    }
}
