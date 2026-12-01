package com.yuka.musicplayer.util.scanner

import android.content.Context
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.SystemClock
import android.provider.MediaStore
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * L2 / L3 MediaStore fallback & re-indexing bridge used when direct FUSE traversal
 * encounters Android 11+ / OEM scoped-storage visibility gaps.
 */
internal object MediaStoreDiscoveryFallback {

    fun escapeSqlLike(input: String): String {
        return input
            .replace("\\", "\\\\")
            .replace("%", "\\%")
            .replace("_", "\\_")
    }

    fun triggerMediaScannerReindexSync(
        context: Context,
        rootDir: File,
        timeoutMs: Long = 3500L
    ) {
        runCatching {
            val canonRoot = AudioDiscoveryEngine.canonicalizeFile(rootDir)
            val pathsToScan = LinkedHashSet<String>()
            pathsToScan.add(canonRoot.absolutePath)
            canonRoot.walkTopDown()
                .maxDepth(8)
                .onEnter { AudioDiscoveryEngine.shouldEnterDirectory(it, canonRoot) }
                .forEach { dir ->
                    if (dir.isDirectory && !dir.name.startsWith(".")) {
                        pathsToScan.add(dir.absolutePath)
                    }
                }

            if (pathsToScan.isNotEmpty()) {
                val batchList = pathsToScan.take(256)
                val deadlineMs = SystemClock.elapsedRealtime() + timeoutMs
                batchList.chunked(32).forEach { chunk ->
                    val remaining = deadlineMs - SystemClock.elapsedRealtime()
                    if (remaining <= 50L) return@forEach
                    val paths = chunk.toTypedArray()
                    val latch = CountDownLatch(paths.size)
                    MediaScannerConnection.scanFile(context, paths, null) { _, _ ->
                        latch.countDown()
                    }
                    latch.await(remaining.coerceAtMost(1500L), TimeUnit.MILLISECONDS)
                }
            }
        }
    }

    fun queryMediaStoreForAudioFiles(context: Context, rootDir: File): List<File> {
        val results = ArrayList<File>()
        runCatching {
            val cr = context.contentResolver ?: return emptyList()
            val canonRoot = AudioDiscoveryEngine.canonicalizeFile(rootDir)
            val rootPath = canonRoot.absolutePath.trimEnd('/', '\\')
            val escapedPath = escapeSqlLike(rootPath)

            val projection = arrayOf(MediaStore.Audio.Media.DATA)
            val selection = "${MediaStore.Audio.Media.DATA} LIKE ? ESCAPE '\\'"
            val selectionArgs = arrayOf("$escapedPath/%")

            fun parseCursor(uri: Uri, isFilesUri: Boolean = false) {
                cr.query(uri, projection, selection, selectionArgs, null)?.use { cursor ->
                    val dataCol = cursor.getColumnIndex(MediaStore.Audio.Media.DATA)
                    if (dataCol >= 0) {
                        val filesToReindex = ArrayList<String>()
                        while (cursor.moveToNext()) {
                            val path = cursor.getString(dataCol)
                            if (!path.isNullOrBlank()) {
                                val canonF = AudioDiscoveryEngine.canonicalizeFile(File(path))
                                if (canonF.extension.lowercase() in AudioDiscoveryEngine.ALL_AUDIO_EXTENSIONS &&
                                    canonF.absolutePath.startsWith("$rootPath/")
                                ) {
                                    if (canonF.exists() && canonF.canRead()) {
                                        results.add(canonF)
                                    } else if (isFilesUri) {
                                        filesToReindex.add(canonF.absolutePath)
                                    }
                                }
                            }
                        }
                        if (filesToReindex.isNotEmpty()) {
                            val latch = CountDownLatch(filesToReindex.size)
                            MediaScannerConnection.scanFile(
                                context,
                                filesToReindex.toTypedArray(),
                                null
                            ) { _, _ -> latch.countDown() }
                            latch.await(1500L, TimeUnit.MILLISECONDS)
                            for (p in filesToReindex) {
                                val f = File(p)
                                if (f.exists() && f.canRead()) results.add(f)
                            }
                        }
                    }
                }
            }

            parseCursor(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI)
            if (results.isEmpty()) {
                parseCursor(MediaStore.Files.getContentUri("external"), isFilesUri = true)
            }
        }
        return results
    }
}
