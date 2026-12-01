package com.yuka.musicplayer.util.scanner

import android.content.Context
import com.yuka.musicplayer.data.stats.PlaybackActivityRecorder
import com.yuka.musicplayer.metadata.AudioTagReader
import com.yuka.musicplayer.model.ScannedMusicItem
import com.yuka.musicplayer.util.scanner.IncrementalScanResult
import java.io.File
import com.yuka.musicplayer.util.MusicLibraryDatabaseHelper

/**
 * Incremental & full library synchronization engine mapping discovered filesystem audio files
 * to cached/tag-parsed [ScannedMusicItem] models persisted via SQLite.
 */
internal object LibraryIncrementalSyncer {

    fun scanMusicDirectoryIncremental(
        context: Context,
        rootDir: File,
        cachedItems: List<ScannedMusicItem>? = null
    ): IncrementalScanResult {
        if (!rootDir.exists() || !rootDir.isDirectory) {
            return IncrementalScanResult(emptyList(), cachedItems?.isNotEmpty() == true)
        }
        val db = MusicLibraryDatabaseHelper.getInstance(context)
        val existingList = cachedItems ?: db.getCachedTracksForRoot(rootDir)
        val existingByPath = HashMap<String, ScannedMusicItem>(existingList.size * 2)
        for (item in existingList) {
            existingByPath[item.file.absolutePath] = item
        }

        val rootPath = rootDir.absolutePath
        val currentFiles = AudioDiscoveryEngine.discoverAudioFilesResilient(rootDir, context, isForceRescan = false)

        val finalItems = ArrayList<ScannedMusicItem>(currentFiles.size)
        val itemsToUpsert = ArrayList<ScannedMusicItem>()
        val seenPaths = HashSet<String>(currentFiles.size * 2)

        for (file in currentFiles) {
            val absPath = file.absolutePath
            seenPaths.add(absPath)
            val lastMod = file.lastModified()
            val length = file.length()

            val cached = existingByPath[absPath]
            if (cached != null && cached.dateModified == lastMod && cached.fileSize == length) {
                finalItems.add(cached)
            } else {
                val scanned = buildScannedMusicItem(file, rootPath, lastMod, length)
                finalItems.add(scanned)
                itemsToUpsert.add(scanned)
            }
        }

        val deletedPaths = existingByPath.keys.filter { it !in seenPaths }
        val hasChanges = itemsToUpsert.isNotEmpty() || deletedPaths.isNotEmpty() || finalItems.size != existingList.size

        if (hasChanges) {
            db.saveTracksForRoot(rootDir, itemsToUpsert, deletedPaths)
        }

        val sortedDefault = finalItems.sortedWith(
            compareByDescending<ScannedMusicItem> { it.isSupported }
                .thenBy { it.title.lowercase() }
        )
        PlaybackActivityRecorder.syncLibraryFirstSeen(
            sortedDefault.filter { it.isSupported }.map { it.filePath to it.dateModified }
        )
        return IncrementalScanResult(sortedDefault, hasChanges)
    }

    fun scanMusicDirectory(
        rootDir: File,
        context: Context? = null,
        isForceRescan: Boolean = false
    ): List<ScannedMusicItem> {
        if (!rootDir.exists() || !rootDir.isDirectory) return emptyList()
        val rootPath = rootDir.absolutePath
        val currentFiles = AudioDiscoveryEngine.discoverAudioFilesResilient(rootDir, context, isForceRescan)
        return currentFiles
            .map { file -> buildScannedMusicItem(file, rootPath, file.lastModified(), file.length()) }
            .sortedWith(
                compareByDescending<ScannedMusicItem> { it.isSupported }
                    .thenBy { it.file.name.lowercase() }
            )
    }

    fun getRelativeBreadcrumb(file: File, rootDir: File): String {
        val parent = file.parentFile ?: return ""
        val rootPath = AudioDiscoveryEngine.canonicalizeFile(rootDir).path.trimEnd('/', '\\')
        val parentPath = AudioDiscoveryEngine.canonicalizeFile(parent).path.trimEnd('/', '\\')

        if (parentPath == rootPath) {
            return ""
        }
        if (!parentPath.startsWith("$rootPath/") && !parentPath.startsWith("$rootPath\\")) {
            return ""
        }

        val relative = parentPath.removePrefix(rootPath).trim('/', '\\')
        return relative.replace("/", " / ").replace("\\", " / ")
    }

    fun buildScannedMusicItem(
        file: File,
        rootPath: String,
        lastMod: Long,
        fileSize: Long
    ): ScannedMusicItem {
        val canonFile = AudioDiscoveryEngine.canonicalizeFile(file)
        val ext = canonFile.extension.lowercase()
        val isSupported = ext in AudioDiscoveryEngine.SUPPORTED_EXTENSIONS
        val breadcrumb = getRelativeBreadcrumb(canonFile, File(rootPath))
        val tags = if (isSupported) AudioTagReader.readTags(canonFile) else null
        return ScannedMusicItem.createWithPrecomputedDisplay(
            file = canonFile,
            isSupported = isSupported,
            formatLabel = ext.uppercase(),
            breadcrumb = breadcrumb,
            title = tags?.title?.takeIf { it.isNotBlank() } ?: canonFile.nameWithoutExtension.ifEmpty { canonFile.name },
            artist = tags?.artist ?: "",
            album = tags?.album ?: "",
            albumArtist = tags?.albumArtist ?: "",
            genre = tags?.genre ?: "",
            trackNumber = tags?.trackNumber ?: 0,
            durationMs = tags?.durationMs ?: 0L,
            year = tags?.year ?: 0,
            composer = tags?.composer ?: "",
            fileSize = fileSize,
            sampleRateHz = tags?.sampleRate ?: 0,
            bitDepth = tags?.bitsPerSample ?: 0,
            bitrateKbps = tags?.bitrateKbps ?: 0,
            dateAdded = lastMod,
            dateModified = lastMod
        )
    }
}
