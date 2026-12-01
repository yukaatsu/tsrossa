package com.yuka.musicplayer.model

import android.graphics.Bitmap
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import java.io.File

enum class ViewState { HOME, LIBRARY, FOLDERS, PLAYLIST, STATISTICS, ARTISTS, ALBUMS, TRACK, SETTINGS }

enum class LibraryTabMode(val displayName: String) {
    ALL_SONGS("All Songs"),
    FOLDERS("Folders")
}

enum class FolderSortField(val displayName: String) {
    NAME("Folder Name"),
    TRACK_COUNT("Track Count"),
    DATE_MODIFIED("Date Modified")
}

@Immutable
data class MusicFolderNode(
    val directory: File,
    val directoryPath: String = directory.path,
    val relativePath: String,
    val name: String,
    val directMusicFiles: List<File>,
    val recursivePlayableFiles: List<File> = emptyList(),
    val directMusicCount: Int,
    val recursiveMusicCount: Int,
    val subfoldersCount: Int,
    val lastModified: Long,
    val coverTrackPath: String = "",
    val coverTrackLastModified: Long = 0L
)

@Immutable
data class FolderBrowserSlice(
    val currentDirectory: File,
    val isRoot: Boolean,
    val parentDirectory: File?,
    val subfolders: List<MusicFolderNode>,
    val directTracks: List<ScannedMusicItem>,
    val allRecursivePlayableFiles: List<File> = emptyList(),
    val totalDirectMusicCount: Int,
    val totalRecursiveMusicCount: Int
)

enum class PlaybackSource { LIBRARY, PLAYLIST }

enum class RepeatMode { OFF, ALL, ONE }

enum class SortField(val displayName: String) {
    TITLE("Title"),
    ALBUM("Album"),
    ARTIST("Artist"),
    ALBUM_ARTIST("Album Artist"),
    GENRE("Genre"),
    TRACK_NUMBER("Track Number"),
    DURATION("Duration"),
    YEAR("Year"),
    COMPOSER("Composer"),
    SIZE("File Size"),
    DATE_ADDED("Date Added"),
    DATE_MODIFIED("Date Modified")
}

enum class SortOrder(val displayName: String) {
    ASCENDING("Ascending"),
    DESCENDING("Descending")
}

fun sortScannedItemsByField(
    items: List<ScannedMusicItem>,
    field: SortField,
    order: SortOrder = SortOrder.ASCENDING
): List<ScannedMusicItem> {
    if (items.size <= 1) return items
    val isMissing: (ScannedMusicItem) -> Boolean = when (field) {
        SortField.TITLE -> { _ -> false }
        SortField.ALBUM -> { it -> it.album.isBlank() }
        SortField.ARTIST -> { it -> it.artist.isBlank() }
        SortField.ALBUM_ARTIST -> { it -> it.albumArtist.isBlank() && it.artist.isBlank() }
        SortField.GENRE -> { it -> it.genre.isBlank() }
        SortField.TRACK_NUMBER -> { it -> it.trackNumber <= 0 }
        SortField.DURATION -> { it -> it.durationMs <= 0L }
        SortField.YEAR -> { it -> it.year <= 0 }
        SortField.COMPOSER -> { it -> it.composer.isBlank() }
        SortField.SIZE -> { it -> it.fileSize <= 0L }
        SortField.DATE_ADDED -> { it -> it.dateAdded <= 0L }
        SortField.DATE_MODIFIED -> { it -> it.dateModified <= 0L }
    }
    val primaryComparator: Comparator<ScannedMusicItem> = when (field) {
        SortField.TITLE -> compareBy(String.CASE_INSENSITIVE_ORDER) { it.displayTitle.ifBlank { it.title } }
        SortField.ALBUM -> compareBy(String.CASE_INSENSITIVE_ORDER) { it.album }
        SortField.ARTIST -> compareBy(String.CASE_INSENSITIVE_ORDER) { it.artist }
        SortField.ALBUM_ARTIST -> compareBy(String.CASE_INSENSITIVE_ORDER) { it.albumArtist.ifEmpty { it.artist } }
        SortField.GENRE -> compareBy(String.CASE_INSENSITIVE_ORDER) { it.genre }
        SortField.TRACK_NUMBER -> compareBy { it.trackNumber }
        SortField.DURATION -> compareBy { it.durationMs }
        SortField.YEAR -> compareBy { it.year }
        SortField.COMPOSER -> compareBy(String.CASE_INSENSITIVE_ORDER) { it.composer }
        SortField.SIZE -> compareBy { it.fileSize }
        SortField.DATE_ADDED -> compareBy { it.dateAdded }
        SortField.DATE_MODIFIED -> compareBy { it.dateModified }
    }
    val orientedPrimary = if (order == SortOrder.ASCENDING) primaryComparator else primaryComparator.reversed()
    val fullComparator = compareBy<ScannedMusicItem> { isMissing(it) }
        .then(orientedPrimary)
        .thenBy(String.CASE_INSENSITIVE_ORDER) { it.displayTitle.ifBlank { it.title } }
    return items.sortedWith(fullComparator)
}

@Immutable
data class AltSettingInfo(
    val interfaceNum: Int,
    val altSetting: Int,
    val subframeSize: Int
)

@Immutable
data class RefusedTrackEntry(
    val filename: String,
    val bitDepth: Int,
    val sampleRate: Int,
    val reason: String
)

@Immutable
data class TrackInfo(
    val file: File,
    val title: String,
    val artist: String,
    val album: String,
    val year: String,
    val durationSeconds: Double,
    val coverArt: Bitmap?,
    val dominantColor: Color,
    val isMqa: Boolean = false,
    val blurredCoverArt: Bitmap? = null,
    val isMqaStudio: Boolean = false,
    val mqaOriginalSampleRate: Int = 0,
    val albumArtist: String = "",
    val genre: String = "",
    val trackNumber: String = "",
    val composer: String = "",
    val sampleRateHz: Int = 0,
    val bitDepth: Int = 0,
    val channels: Int = 2,
    val fileSizeBytes: Long = 0L,
    val explicitCodec: String? = null,
    val explicitBitrateKbps: Int = 0,
    val isFloatPcm: Boolean = false,
    val secondaryColor: Color = dominantColor,
    val tertiaryColor: Color = secondaryColor,
    val accentColorCount: Int = 1
) {
    val codec: String
        get() = explicitCodec ?: when (file.extension.lowercase()) {
            "flac" -> "FLAC"
            "wav", "wave" -> "WAV"
            else -> file.extension.uppercase().ifEmpty { "AUDIO" }
        }

    val bitrateKbps: Int
        get() {
            if (explicitBitrateKbps > 0) return explicitBitrateKbps
            val size = if (fileSizeBytes > 0L) fileSizeBytes else try { file.length() } catch (_: Exception) { 0L }
            return if (durationSeconds > 0 && size > 0) {
                ((size * 8.0) / (durationSeconds * 1000.0)).toInt()
            } else {
                0
            }
        }
}
