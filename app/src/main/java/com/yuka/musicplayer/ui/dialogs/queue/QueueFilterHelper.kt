package com.yuka.musicplayer.ui.dialogs.queue

import com.yuka.musicplayer.model.ScannedMusicItem
import com.yuka.musicplayer.util.FuzzySearchHelper
import com.yuka.musicplayer.util.SearchScoringEngine
import com.yuka.musicplayer.util.TrackTitleParser
import java.io.File

/**
 * Pure metadata resolution and fuzzy queue ranking helpers shared by the Queue UI.
 */
internal object QueueFilterHelper {

    fun resolveTrackDisplay(
        file: File,
        scannedItemsMap: Map<String, ScannedMusicItem>
    ): Pair<String, String> {
        val scanned = scannedItemsMap[file.absolutePath]
        if (scanned != null) {
            val title = scanned.displayTitle.ifBlank { scanned.title }.trim().ifEmpty { file.nameWithoutExtension }
            val artist = scanned.displayArtist.ifBlank { scanned.artist }.trim().ifEmpty { "Unknown Artist" }
            return title to artist
        }
        val (parsedTitle, parsedArtist) = TrackTitleParser.parse(file.nameWithoutExtension.ifEmpty { file.name })
        return parsedTitle.ifEmpty { file.nameWithoutExtension } to parsedArtist.ifEmpty { "Unknown Artist" }
    }

    fun rankQueueFiles(
        files: List<File>,
        prepared: SearchScoringEngine.PreparedQuery,
        scannedItemsMap: Map<String, ScannedMusicItem>
    ): List<Pair<Int, File>> {
        val indexed = files.mapIndexed { idx, file -> idx to file }
        if (prepared.isBlank) return indexed
        return FuzzySearchHelper.rankByResult(indexed) { (_, file) ->
            val scanned = scannedItemsMap[file.absolutePath]
            if (scanned != null) {
                FuzzySearchHelper.scoreTrack(scanned, prepared)
            } else {
                val (title, artist) = resolveTrackDisplay(file, scannedItemsMap)
                val cleanArtist = if (artist == "Unknown Artist") "" else artist
                FuzzySearchHelper.scoreTrackFallback(
                    title = title,
                    artist = cleanArtist,
                    fileNameWithoutExtension = file.nameWithoutExtension,
                    query = prepared
                )
            }
        }
    }
}
