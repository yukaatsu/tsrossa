package com.yuka.musicplayer.data.library

import android.content.Context
import android.content.SharedPreferences
import android.os.Environment
import com.yuka.musicplayer.core.prefs.AppPreferences
import com.yuka.musicplayer.model.ScannedMusicItem
import com.yuka.musicplayer.model.SortField
import com.yuka.musicplayer.model.SortOrder
import com.yuka.musicplayer.model.sortScannedItemsByField
import com.yuka.musicplayer.util.scanner.AudioDiscoveryEngine
import com.yuka.musicplayer.util.MusicLibraryDatabaseHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

internal data class InitialLibraryConfig(
    val rootDirectory: File,
    val isConfigured: Boolean,
    val sortField: SortField,
    val sortOrder: SortOrder
)

internal data class IncrementalLibraryLoadResult(
    val items: List<ScannedMusicItem>,
    val hasChanges: Boolean,
    val fingerprint: Long
)

/**
 * Data-layer repository handling library root resolution, SQLite two-stage cache loads,
 * incremental/full filesystem scans, and persisted sort preferences off the main thread.
 */
internal object LibraryRepository {

    const val KEY_DIRECTORY_CONFIGURED = "music_directory_configured"
    const val KEY_SORT_FIELD = "library_sort_field"
    const val KEY_SORT_ORDER = "library_sort_order"

    fun fallbackRootPath(sharedPref: SharedPreferences): File {
        val savedPath = sharedPref.getString(AppPreferences.KEY_MUSIC_ROOT_DIRECTORY, null)
        return if (!savedPath.isNullOrBlank()) {
            File(savedPath)
        } else {
            val standardMusic = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC)
            standardMusic ?: File(Environment.getExternalStorageDirectory(), "Music")
        }
    }

    fun readInitialSortPreferences(sharedPref: SharedPreferences): Pair<SortField, SortOrder> {
        val rawField = runCatching {
            SortField.valueOf(sharedPref.getString(KEY_SORT_FIELD, SortField.TITLE.name) ?: SortField.TITLE.name)
        }.getOrDefault(SortField.TITLE)
        val sortField = if (rawField == SortField.ALBUM_ARTIST) SortField.ARTIST else rawField
        val sortOrder = runCatching {
            SortOrder.valueOf(sharedPref.getString(KEY_SORT_ORDER, SortOrder.ASCENDING.name) ?: SortOrder.ASCENDING.name)
        }.getOrDefault(SortOrder.ASCENDING)
        return sortField to sortOrder
    }

    suspend fun loadInitialConfig(sharedPref: SharedPreferences): InitialLibraryConfig = withContext(Dispatchers.IO) {
        val savedPath = sharedPref.getString(AppPreferences.KEY_MUSIC_ROOT_DIRECTORY, null)
        val configuredFlag = sharedPref.getBoolean(KEY_DIRECTORY_CONFIGURED, false)
        val savedValid = !savedPath.isNullOrBlank() && File(savedPath).let { it.exists() && it.isDirectory }
        val rawDir = if (savedValid) {
            File(savedPath!!)
        } else {
            val standardMusic = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC)
            if (standardMusic != null && standardMusic.exists()) standardMusic
            else File(Environment.getExternalStorageDirectory(), "Music")
        }
        val (sortField, sortOrder) = readInitialSortPreferences(sharedPref)
        InitialLibraryConfig(
            rootDirectory = AudioDiscoveryEngine.canonicalizeFile(rawDir),
            isConfigured = configuredFlag && savedValid,
            sortField = sortField,
            sortOrder = sortOrder
        )
    }

    fun persistMusicRoot(sharedPref: SharedPreferences, rootPath: String) {
        sharedPref.edit()
            .putString(AppPreferences.KEY_MUSIC_ROOT_DIRECTORY, rootPath)
            .putBoolean(KEY_DIRECTORY_CONFIGURED, true)
            .apply()
    }

    fun persistSortOrder(sharedPref: SharedPreferences, sortField: SortField, sortOrder: SortOrder) {
        sharedPref.edit()
            .putString(KEY_SORT_FIELD, sortField.name)
            .putString(KEY_SORT_ORDER, sortOrder.name)
            .apply()
    }

    suspend fun computeFingerprintIfAccessible(rootDir: File): Long = withContext(Dispatchers.IO) {
        if (rootDir.exists()) AudioDiscoveryEngine.computeDirectoryStructureFingerprint(rootDir) else 0L
    }

    suspend fun loadCachedTracks(
        context: Context,
        rootDir: File,
        sortField: SortField,
        sortOrder: SortOrder
    ): Pair<List<ScannedMusicItem>, List<ScannedMusicItem>> = withContext(Dispatchers.IO) {
        val db = MusicLibraryDatabaseHelper.getInstance(context)
        val cached = db.getCachedTracksForRoot(rootDir)
        if (cached.isEmpty()) {
            emptyList<ScannedMusicItem>() to emptyList()
        } else {
            cached to sortScannedItemsByField(cached, sortField, sortOrder)
        }
    }

    suspend fun runFullRescan(
        context: Context,
        rootDir: File,
        sortField: SortField,
        sortOrder: SortOrder
    ): Pair<List<ScannedMusicItem>, Long> = withContext(Dispatchers.IO) {
        val db = MusicLibraryDatabaseHelper.getInstance(context)
        val freshItems = AudioDiscoveryEngine.scanMusicDirectory(
            rootDir = rootDir,
            context = context,
            isForceRescan = true
        )
        db.replaceAllTracksForRoot(rootDir, freshItems)
        val fp = AudioDiscoveryEngine.computeDirectoryStructureFingerprint(rootDir)
        sortScannedItemsByField(freshItems, sortField, sortOrder) to fp
    }

    suspend fun runIncrementalScan(
        context: Context,
        rootDir: File,
        cachedItems: List<ScannedMusicItem>?,
        sortField: SortField,
        sortOrder: SortOrder
    ): IncrementalLibraryLoadResult = withContext(Dispatchers.IO) {
        val scanResult = AudioDiscoveryEngine.scanMusicDirectoryIncremental(
            context = context,
            rootDir = rootDir,
            cachedItems = cachedItems
        )
        val fp = AudioDiscoveryEngine.computeDirectoryStructureFingerprint(rootDir)
        val sorted = if (scanResult.hasChanges || cachedItems.isNullOrEmpty()) {
            sortScannedItemsByField(scanResult.items, sortField, sortOrder)
        } else {
            emptyList()
        }
        IncrementalLibraryLoadResult(
            items = sorted,
            hasChanges = scanResult.hasChanges,
            fingerprint = fp
        )
    }
}
