package com.yuka.musicplayer.data.library

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.provider.DocumentsContract
import android.provider.MediaStore
import androidx.compose.runtime.Immutable
import com.yuka.musicplayer.core.prefs.AppPreferences
import com.yuka.musicplayer.util.StorageVolumeRoot
import com.yuka.musicplayer.util.discoverAvailableMusicRoots
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

@Immutable
data class DetectedAudioFolder(
    val directory: File,
    val displayName: String,
    val displayPath: String,
    val audioCount: Int
)

@Immutable
data class BreadcrumbSegment(
    val title: String,
    val directory: File
)

@Immutable
data class DirectoryListing(
    val directory: File,
    val subdirectories: List<File>,
    val canNavigateParent: Boolean,
    val breadcrumbs: List<BreadcrumbSegment>
)

/**
 * Off-main-thread repository for storage volume enumeration, directory browsing,
 * SAF document tree persistence, and MediaStore folder discovery.
 */
object FolderPickerRepository {

    fun fallbackStoragePath(): File = File("/storage/emulated/0")

    suspend fun resolveInitialDirectory(currentPath: File): Pair<File, File> = withContext(Dispatchers.IO) {
        val defaultDir = Environment.getExternalStorageDirectory()
            ?.takeIf { it.exists() && it.canRead() }
            ?: fallbackStoragePath()
        val initialDir = if (currentPath.exists() && currentPath.isDirectory && currentPath.canRead()) {
            currentPath
        } else {
            defaultDir
        }
        defaultDir to initialDir
    }

    suspend fun loadStorageRoots(context: Context): List<StorageVolumeRoot> = withContext(Dispatchers.IO) {
        discoverAvailableMusicRoots(context)
    }

    suspend fun loadDetectedAudioFolders(context: Context): List<DetectedAudioFolder> = withContext(Dispatchers.IO) {
        val folderCounts = linkedMapOf<String, Int>()
        runCatching {
            val projection = arrayOf(MediaStore.Audio.Media.DATA)
            context.contentResolver.query(
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                projection,
                null,
                null,
                null
            )?.use { cursor ->
                val dataCol = cursor.getColumnIndex(MediaStore.Audio.Media.DATA)
                if (dataCol != -1) {
                    while (cursor.moveToNext()) {
                        val filePath = cursor.getString(dataCol) ?: continue
                        val parent = File(filePath).parent ?: continue
                        folderCounts[parent] = (folderCounts[parent] ?: 0) + 1
                    }
                }
            }
        }
        val internalStorage = Environment.getExternalStorageDirectory()?.absolutePath ?: "/storage/emulated/0"
        folderCounts.entries.mapNotNull { (path, count) ->
            val dir = File(path)
            if (dir.exists() && dir.isDirectory && dir.canRead()) {
                val shortPath = if (path.startsWith(internalStorage)) {
                    "Internal" + path.removePrefix(internalStorage)
                } else path
                DetectedAudioFolder(
                    directory = dir,
                    displayName = dir.name.ifBlank { shortPath },
                    displayPath = shortPath,
                    audioCount = count
                )
            } else {
                null
            }
        }.sortedByDescending { it.audioCount }
    }

    suspend fun browseDirectory(
        browsingDir: File,
        availableRoots: List<StorageVolumeRoot>
    ): DirectoryListing = withContext(Dispatchers.IO) {
        val subdirs = runCatching {
            if (browsingDir.exists() && browsingDir.canRead() && browsingDir.isDirectory) {
                browsingDir.listFiles { file ->
                    file.isDirectory && !file.name.startsWith(".") && file.canRead()
                }?.sortedBy { it.name.lowercase() } ?: emptyList()
            } else {
                emptyList()
            }
        }.getOrDefault(emptyList())

        val activeRootVolume = availableRoots.firstOrNull {
            browsingDir.absolutePath.startsWith(it.directory.absolutePath)
        }
        val internalStorageRoot = runCatching {
            Environment.getExternalStorageDirectory()?.canonicalPath
        }.getOrNull() ?: "/storage/emulated/0"

        val canNavigateParent = browsingDir.parentFile?.let { parent ->
            val parentCanonical = runCatching { parent.canonicalPath }.getOrDefault(parent.absolutePath)
            val browsingCanonical = runCatching { browsingDir.canonicalPath }.getOrDefault(browsingDir.absolutePath)
            when {
                browsingCanonical == internalStorageRoot -> false
                activeRootVolume?.isExternalRemovable == true -> {
                    val rootCanonical = runCatching { activeRootVolume.directory.canonicalPath }
                        .getOrDefault(activeRootVolume.directory.absolutePath)
                    browsingCanonical != rootCanonical && parent.canRead()
                }
                else -> {
                    parent.canRead() &&
                        (parentCanonical.startsWith(internalStorageRoot) || parentCanonical == internalStorageRoot)
                }
            }
        } ?: false

        DirectoryListing(
            directory = browsingDir,
            subdirectories = subdirs,
            canNavigateParent = canNavigateParent,
            breadcrumbs = buildBreadcrumbSegments(browsingDir, availableRoots)
        )
    }

    suspend fun tryResolveReadableDirectory(rawPath: String): File? = withContext(Dispatchers.IO) {
        val candidate = File(rawPath.trim())
        if (candidate.exists() && candidate.isDirectory && candidate.canRead()) candidate else null
    }

    suspend fun persistDocumentTreeSelection(context: Context, uri: Uri): File? = withContext(Dispatchers.IO) {
        runCatching {
            context.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        }
        AppPreferences.setMusicRootTreeUri(context, uri.toString())

        val resolved = resolvePhysicalPathFromUri(uri) ?: return@withContext null
        AppPreferences.setMusicRootTreePath(context, resolved)
        val folder = File(resolved)
        if (folder.exists() && folder.isDirectory) folder else null
    }

    internal fun buildBreadcrumbSegments(
        currentDir: File,
        roots: List<StorageVolumeRoot>
    ): List<BreadcrumbSegment> {
        val segments = mutableListOf<BreadcrumbSegment>()
        var curr: File? = currentDir
        while (curr != null) {
            val matchingRoot = roots.firstOrNull {
                runCatching { it.directory.canonicalPath == curr?.canonicalPath }.getOrDefault(false)
            }
            val name = when {
                matchingRoot != null -> matchingRoot.label
                curr.parent == null || curr.name.isEmpty() -> "/"
                else -> curr.name
            }
            segments.add(0, BreadcrumbSegment(title = name, directory = curr))
            if (matchingRoot != null) break
            curr = curr.parentFile
        }
        return segments
    }

    internal fun resolvePhysicalPathFromUri(treeUri: Uri): String? {
        return runCatching {
            val docId = DocumentsContract.getTreeDocumentId(treeUri) ?: return null
            val parts = docId.split(":", limit = 2)
            val volumeId = parts.getOrNull(0) ?: return null
            val subPath = parts.getOrNull(1)?.trimStart('/', '\\') ?: ""

            if (volumeId.equals("primary", ignoreCase = true) || volumeId.equals("home", ignoreCase = true)) {
                val base = Environment.getExternalStorageDirectory()?.absolutePath ?: "/storage/emulated/0"
                if (subPath.isNotEmpty()) "$base/$subPath" else base
            } else {
                val directPath = if (subPath.isNotEmpty()) "/storage/$volumeId/$subPath" else "/storage/$volumeId"
                if (File(directPath).exists()) {
                    directPath
                } else {
                    val mntPath = if (subPath.isNotEmpty()) "/mnt/media_rw/$volumeId/$subPath" else "/mnt/media_rw/$volumeId"
                    if (File(mntPath).exists()) mntPath else directPath
                }
            }
        }.getOrNull()
    }
}
