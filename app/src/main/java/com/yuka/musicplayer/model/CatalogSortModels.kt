package com.yuka.musicplayer.model

enum class AlbumSortField(val displayName: String) {
    NAME("Album Name"),
    ARTIST("Artist"),
    YEAR("Year"),
    TRACK_COUNT("Track Count")
}

enum class ArtistSortField(val displayName: String) {
    NAME("Artist Name"),
    ALBUM_COUNT("Album Count"),
    TRACK_COUNT("Track Count")
}

enum class PlaylistSortField(val displayName: String) {
    NAME("Name"),
    TRACK_COUNT("Track Count"),
    DATE_CREATED("Date Created")
}

fun sortAlbums(
    albums: List<AlbumCatalogEntry>,
    field: AlbumSortField,
    order: SortOrder = SortOrder.ASCENDING
): List<AlbumCatalogEntry> {
    if (albums.size <= 1) return albums
    val isMissing: (AlbumCatalogEntry) -> Boolean = when (field) {
        AlbumSortField.YEAR -> { it -> it.year <= 0 }
        AlbumSortField.ARTIST -> { it -> it.artistName.isBlank() }
        AlbumSortField.NAME,
        AlbumSortField.TRACK_COUNT -> { _ -> false }
    }
    val primary: Comparator<AlbumCatalogEntry> = when (field) {
        AlbumSortField.NAME -> compareBy(String.CASE_INSENSITIVE_ORDER) { it.albumName }
        AlbumSortField.ARTIST -> compareBy(String.CASE_INSENSITIVE_ORDER) { it.artistName }
        AlbumSortField.YEAR -> compareBy { it.year }
        AlbumSortField.TRACK_COUNT -> compareBy { it.trackCount }
    }
    val oriented = if (order == SortOrder.ASCENDING) primary else primary.reversed()
    val full = compareBy<AlbumCatalogEntry> { isMissing(it) }
        .then(oriented)
        .thenBy(String.CASE_INSENSITIVE_ORDER) { it.albumName }
    return albums.sortedWith(full)
}

fun sortArtists(
    artists: List<ArtistCatalogEntry>,
    field: ArtistSortField,
    order: SortOrder = SortOrder.ASCENDING
): List<ArtistCatalogEntry> {
    if (artists.size <= 1) return artists
    val primary: Comparator<ArtistCatalogEntry> = when (field) {
        ArtistSortField.NAME -> compareBy(String.CASE_INSENSITIVE_ORDER) { it.displayName }
        ArtistSortField.ALBUM_COUNT -> compareBy { it.albumCount }
        ArtistSortField.TRACK_COUNT -> compareBy { it.trackCount }
    }
    val oriented = if (order == SortOrder.ASCENDING) primary else primary.reversed()
    val full = oriented.thenBy(String.CASE_INSENSITIVE_ORDER) { it.displayName }
    return artists.sortedWith(full)
}

fun sortPlaylists(
    playlists: List<Playlist>,
    field: PlaylistSortField,
    order: SortOrder = SortOrder.ASCENDING
): List<Playlist> {
    if (playlists.size <= 1) return playlists
    val primary: Comparator<Playlist> = when (field) {
        PlaylistSortField.NAME -> compareBy(String.CASE_INSENSITIVE_ORDER) { it.name }
        PlaylistSortField.TRACK_COUNT -> compareBy { it.trackPaths.size }
        PlaylistSortField.DATE_CREATED -> compareBy { it.createdAt }
    }
    val oriented = if (order == SortOrder.ASCENDING) primary else primary.reversed()
    val full = compareByDescending<Playlist> { it.isPinned }
        .then(oriented)
        .thenBy(String.CASE_INSENSITIVE_ORDER) { it.name }
    return playlists.sortedWith(full)
}
