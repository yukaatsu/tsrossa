package com.yuka.musicplayer.model

import androidx.compose.runtime.Immutable
import com.yuka.musicplayer.util.AlbumArtThumbnailCache
import com.yuka.musicplayer.util.ArtistNameNormalizer

@Immutable
data class ArtistCatalogEntry(
    val artistKey: String,
    val displayName: String,
    val tracks: List<ScannedMusicItem>,
    val appearsOnTracks: List<ScannedMusicItem> = emptyList(),
    val albumKeys: List<String> = emptyList(),
    val coverTrackPath: String = "",
    val coverTrackLastModified: Long = 0L
) {
    val trackCount: Int get() = tracks.size
    val albumCount: Int get() = albumKeys.size
}

@Immutable
data class AlbumCatalogEntry(
    val albumKey: String,
    val albumName: String,
    val artistName: String,
    val artistKey: String,
    val isCompilation: Boolean = false,
    val year: Int = 0,
    val tracks: List<ScannedMusicItem>,
    val coverTrackPath: String = "",
    val coverTrackLastModified: Long = 0L
) {
    val trackCount: Int get() = tracks.size
}

@Immutable
data class LibraryCatalogProjection(
    val artists: List<ArtistCatalogEntry> = emptyList(),
    val albums: List<AlbumCatalogEntry> = emptyList(),
    val artistByKey: Map<String, ArtistCatalogEntry> = emptyMap(),
    val albumByKey: Map<String, AlbumCatalogEntry> = emptyMap()
) {
    companion object {
        val EMPTY = LibraryCatalogProjection()
    }
}

private data class ResolvedAlbumSeed(
    val albumKey: String,
    val albumName: String,
    val ownerName: String,
    val ownerKey: String,
    val isCompilation: Boolean,
    val item: ScannedMusicItem
)

internal fun buildLibraryCatalogProjection(items: List<ScannedMusicItem>): LibraryCatalogProjection {
    val supported = items.filter { it.isSupported }
    if (supported.isEmpty()) return LibraryCatalogProjection.EMPTY

    val corpusCtx = ArtistNameNormalizer.buildCorpusContext(supported)

    val artistPrimaryTracks = HashMap<String, MutableList<ScannedMusicItem>>()
    val artistDisplayNames = HashMap<String, String>()
    val artistAlbumKeySets = HashMap<String, LinkedHashSet<String>>()
    val featuredLinks = ArrayList<Pair<String, ScannedMusicItem>>()

    // First resolve each track's artists so we can detect multi-artist compilation folders cleanly
    val trackArtistsMap = HashMap<String, com.yuka.musicplayer.util.ResolvedTrackArtists>(supported.size)
    val folderAlbumArtists = HashMap<Pair<String, String>, MutableSet<String>>()

    for (item in supported) {
        val rawArtist = item.displayArtist.ifBlank { item.artist }
        val resolved = ArtistNameNormalizer.resolveTrackArtists(
            rawAlbumArtist = item.albumArtist,
            rawArtist = rawArtist,
            ctx = corpusCtx
        )
        trackArtistsMap[item.filePath] = resolved

        artistDisplayNames.putIfAbsent(resolved.primaryKey, resolved.primaryArtist)
        artistPrimaryTracks.getOrPut(resolved.primaryKey) { ArrayList() }.add(item)
        for (featKey in resolved.featuredKeys) {
            featuredLinks.add(featKey to item)
        }

        val albumName = item.album.trim()
        if (albumName.isNotEmpty() &&
            !albumName.equals("Unknown Album", ignoreCase = true) &&
            ArtistNameNormalizer.isGenericPlaceholder(item.albumArtist)
        ) {
            folderAlbumArtists.getOrPut(albumName.lowercase() to item.parentPath) { HashSet() }
                .add(resolved.primaryKey)
        }
    }

    val albumBuckets = LinkedHashMap<String, MutableList<ResolvedAlbumSeed>>()
    for (item in supported) {
        val albumName = item.album.trim()
        if (albumName.isEmpty() || albumName.equals("Unknown Album", ignoreCase = true)) continue

        val resolved = trackArtistsMap[item.filePath] ?: continue
        val albumLower = albumName.lowercase()
        val hasCompilationTag = ArtistNameNormalizer.isCompilationMarker(item.albumArtist)
        val hasManyFolderArtists = ArtistNameNormalizer.isGenericPlaceholder(item.albumArtist) &&
            (folderAlbumArtists[albumLower to item.parentPath]?.size ?: 0) >= 3

        val isCompilation = hasCompilationTag || hasManyFolderArtists
        val ownerName = if (isCompilation) "Various Artists" else resolved.primaryArtist
        val ownerKey = if (isCompilation) "various_artists" else resolved.primaryKey
        val albumKey = "$albumLower::$ownerKey"

        albumBuckets.getOrPut(albumKey) { ArrayList() }.add(
            ResolvedAlbumSeed(
                albumKey = albumKey,
                albumName = albumName,
                ownerName = ownerName,
                ownerKey = ownerKey,
                isCompilation = isCompilation,
                item = item
            )
        )
        if (!isCompilation) {
            artistAlbumKeySets.getOrPut(resolved.primaryKey) { LinkedHashSet() }.add(albumKey)
        }
    }

    val albums = albumBuckets.entries.map { (albumKey, seeds) ->
        val sortedTracks = seeds.map { it.item }.sortedWith(
            compareBy<ScannedMusicItem> { if (it.trackNumber > 0) it.trackNumber else Int.MAX_VALUE }
                .thenBy { it.displayTitle.ifEmpty { it.title }.lowercase() }
        )
        val coverTrack = sortedTracks.firstOrNull { !AlbumArtThumbnailCache.isKnownMissingArt(it.filePath) }
            ?: sortedTracks.first()
        val representativeSeed = seeds.first()
        val bestYear = sortedTracks.maxOfOrNull { it.year } ?: 0
        AlbumCatalogEntry(
            albumKey = albumKey,
            albumName = representativeSeed.albumName,
            artistName = representativeSeed.ownerName,
            artistKey = representativeSeed.ownerKey,
            isCompilation = representativeSeed.isCompilation,
            year = bestYear,
            tracks = sortedTracks,
            coverTrackPath = coverTrack.filePath,
            coverTrackLastModified = coverTrack.dateModified
        )
    }.sortedBy { it.albumName.lowercase() }

    val primaryKeySet = artistPrimaryTracks.keys
    val appearsOnByKey = HashMap<String, MutableList<ScannedMusicItem>>()
    val appearsOnSeenPaths = HashMap<String, MutableSet<String>>()
    for ((featKey, item) in featuredLinks) {
        if (featKey !in primaryKeySet) continue
        val seen = appearsOnSeenPaths.getOrPut(featKey) { HashSet() }
        if (seen.add(item.filePath)) {
            appearsOnByKey.getOrPut(featKey) { ArrayList() }.add(item)
        }
    }

    val artists = artistPrimaryTracks.entries.map { (artistKey, primaryTracks) ->
        val sortedTracks = primaryTracks.sortedBy { it.displayTitle.ifEmpty { it.title }.lowercase() }
        val sortedAppears = appearsOnByKey[artistKey].orEmpty()
            .sortedBy { it.displayTitle.ifEmpty { it.title }.lowercase() }
        val coverTrack = sortedTracks.firstOrNull { !AlbumArtThumbnailCache.isKnownMissingArt(it.filePath) }
            ?: sortedTracks.first()
        ArtistCatalogEntry(
            artistKey = artistKey,
            displayName = artistDisplayNames[artistKey] ?: "Unknown Artist",
            tracks = sortedTracks,
            appearsOnTracks = sortedAppears,
            albumKeys = artistAlbumKeySets[artistKey]?.toList().orEmpty(),
            coverTrackPath = coverTrack.filePath,
            coverTrackLastModified = coverTrack.dateModified
        )
    }.sortedWith(
        compareBy<ArtistCatalogEntry> { it.artistKey == "unknown artist" }
            .thenBy { it.displayName.lowercase() }
    )

    return LibraryCatalogProjection(
        artists = artists,
        albums = albums,
        artistByKey = artists.associateBy { it.artistKey },
        albumByKey = albums.associateBy { it.albumKey }
    )
}
