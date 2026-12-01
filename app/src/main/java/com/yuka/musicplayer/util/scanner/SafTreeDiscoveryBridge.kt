package com.yuka.musicplayer.util.scanner

import android.content.Context
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Environment
import android.os.SystemClock
import android.provider.DocumentsContract
import com.yuka.musicplayer.core.prefs.AppPreferences
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * L4 Storage Access Framework tree discovery bridge for removable storage / OTG volumes
 * and restricted OEM scoped folders.
 */
internal object SafTreeDiscoveryBridge {

    internal fun resolveSafDocumentIdToFile(
        docId: String,
        primaryExternalRoot: String = "/storage/emulated/0"
    ): File? {
        val colonIdx = docId.indexOf(':')
        if (colonIdx <= 0) {
            return if (docId.startsWith("/")) File(docId) else null
        }
        val volumeId = docId.substring(0, colonIdx)
        val relativePath = docId.substring(colonIdx + 1).trimStart('/', '\\')
        val baseDir = when {
            volumeId.equals("primary", ignoreCase = true) ||
                volumeId.equals("home", ignoreCase = true) -> primaryExternalRoot.trimEnd('/', '\\')
            else -> {
                val direct = "/storage/$volumeId"
                val mnt = "/mnt/media_rw/$volumeId"
                if (File(direct).exists()) direct else if (File(mnt).exists()) mnt else direct
            }
        }
        return if (relativePath.isEmpty()) File(baseDir) else File(baseDir, relativePath)
    }

    fun querySafDocumentTreeBridge(context: Context, rootDir: File): List<File> {
        val results = ArrayList<File>()
        runCatching {
            val sp = AppPreferences.get(context)
            val treeUriStr = sp.getString(AppPreferences.KEY_MUSIC_ROOT_TREE_URI, null) ?: return emptyList()
            val treeUri = Uri.parse(treeUriStr)
            val treeDocId = DocumentsContract.getTreeDocumentId(treeUri) ?: return emptyList()

            val primaryRoot = Environment.getExternalStorageDirectory()?.absolutePath ?: "/storage/emulated/0"
            val treeRootFile = resolveSafDocumentIdToFile(treeDocId, primaryRoot) ?: return emptyList()
            val canonTarget = AudioDiscoveryEngine.canonicalizeFile(rootDir).path.trimEnd('/')
            val canonTree = AudioDiscoveryEngine.canonicalizeFile(treeRootFile).path.trimEnd('/')

            val isTreeMatch = canonTarget == canonTree ||
                canonTarget.startsWith("$canonTree/") ||
                canonTree.startsWith("$canonTarget/")
            if (!isTreeMatch) return emptyList()

            val projection = arrayOf(
                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                DocumentsContract.Document.COLUMN_MIME_TYPE
            )

            val queue = ArrayDeque<String>()
            queue.add(treeDocId)
            val visitedDirs = HashSet<String>()
            val candidateFiles = ArrayList<File>()
            val maxDirsToVisit = 500

            while (queue.isNotEmpty() && visitedDirs.size < maxDirsToVisit) {
                val currentDocId = queue.removeFirst()
                if (!visitedDirs.add(currentDocId)) continue

                val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, currentDocId)
                context.contentResolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
                    val idCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                    val nameCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                    val mimeCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
                    if (idCol < 0 || nameCol < 0) return@use

                    while (cursor.moveToNext()) {
                        val docId = cursor.getString(idCol) ?: continue
                        val name = cursor.getString(nameCol) ?: continue
                        if (name.startsWith(".")) continue
                        val mime = if (mimeCol >= 0) cursor.getString(mimeCol) ?: "" else ""

                        if (mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                            queue.addLast(docId)
                        } else {
                            val ext = name.substringAfterLast('.', "").lowercase()
                            if (ext in AudioDiscoveryEngine.ALL_AUDIO_EXTENSIONS) {
                                val candidate = resolveSafDocumentIdToFile(docId, primaryRoot) ?: continue
                                val candCanon = AudioDiscoveryEngine.canonicalizeFile(candidate).path
                                if (candCanon.startsWith("$canonTarget/") || candCanon == canonTarget) {
                                    candidateFiles.add(candidate)
                                }
                            }
                        }
                    }
                }
            }

            if (candidateFiles.isEmpty()) return emptyList()

            val needScan = candidateFiles.filter { !it.exists() || !it.canRead() }
            if (needScan.isNotEmpty()) {
                val deadlineMs = SystemClock.elapsedRealtime() + 4000L
                needScan.chunked(64).forEach { chunk ->
                    val remaining = deadlineMs - SystemClock.elapsedRealtime()
                    if (remaining <= 100L) return@forEach
                    val paths = chunk.map { it.absolutePath }.toTypedArray()
                    val latch = CountDownLatch(paths.size)
                    MediaScannerConnection.scanFile(context, paths, null) { _, _ ->
                        latch.countDown()
                    }
                    latch.await(remaining.coerceAtMost(2500L), TimeUnit.MILLISECONDS)
                }
            }

            for (candidate in candidateFiles) {
                val canonF = AudioDiscoveryEngine.canonicalizeFile(candidate)
                if (canonF.exists() && canonF.canRead()) {
                    results.add(canonF)
                }
            }
        }
        return results
    }
}
