package com.yuka.musicplayer.ui.dialogs

import com.yuka.musicplayer.model.PlaybackSource
import com.yuka.musicplayer.model.ViewState

internal enum class TrackOptionKind {
    PLAY_NOW,
    PLAY_NEXT,
    ADD_TO_QUEUE,
    MANAGE_PLAYLIST,
    REMOVE_FROM_PLAYLIST,
    SELECT_MULTIPLE,
    SONG_INFO
}

internal data class TrackOptionSpec(
    val kind: TrackOptionKind,
    val title: String,
    val subtitle: String,
    val highlightPlaylist: Boolean = false
)

/**
 * Pure menu specification builder for the track context bottom sheet.
 */
internal object TrackOptionsBuilder {

    fun resolvePlaybackSource(viewState: ViewState, inPlaylist: Boolean): PlaybackSource {
        return when (viewState) {
            ViewState.PLAYLIST -> PlaybackSource.PLAYLIST
            ViewState.LIBRARY, ViewState.FOLDERS -> PlaybackSource.LIBRARY
            else -> if (inPlaylist) PlaybackSource.PLAYLIST else PlaybackSource.LIBRARY
        }
    }

    fun buildOptions(
        inPlaylist: Boolean,
        viewState: ViewState,
        openedFromNowPlaying: Boolean,
        activePlaylistId: String?,
        canRemoveFromPlaylist: Boolean,
        canSelectMultiple: Boolean,
        isSearchOpen: Boolean = false,
        isBrowseOverlayOpen: Boolean = false
    ): List<TrackOptionSpec> = buildList {
        add(
            TrackOptionSpec(
                kind = TrackOptionKind.PLAY_NOW,
                title = "Play Now",
                subtitle = "Start playing this track immediately"
            )
        )
        add(
            TrackOptionSpec(
                kind = TrackOptionKind.PLAY_NEXT,
                title = "Play Next",
                subtitle = "Insert at the top of your active playback queue"
            )
        )
        add(
            TrackOptionSpec(
                kind = TrackOptionKind.ADD_TO_QUEUE,
                title = "Add to Queue",
                subtitle = "Append to the end of your priority queue"
            )
        )
        add(
            TrackOptionSpec(
                kind = TrackOptionKind.MANAGE_PLAYLIST,
                title = if (inPlaylist) "Manage in Playlist" else "Add to Playlist",
                subtitle = "Save or organize this track inside your playlists",
                highlightPlaylist = inPlaylist
            )
        )
        if (!openedFromNowPlaying &&
            viewState == ViewState.PLAYLIST &&
            !activePlaylistId.isNullOrEmpty() &&
            canRemoveFromPlaylist
        ) {
            add(
                TrackOptionSpec(
                    kind = TrackOptionKind.REMOVE_FROM_PLAYLIST,
                    title = "Remove from Playlist",
                    subtitle = "Remove this song from the active playlist only"
                )
            )
        }
        if (!openedFromNowPlaying &&
            canSelectMultiple &&
            (isSearchOpen ||
                isBrowseOverlayOpen ||
                viewState == ViewState.LIBRARY ||
                viewState == ViewState.FOLDERS ||
                (viewState == ViewState.PLAYLIST && !activePlaylistId.isNullOrEmpty()))
        ) {
            add(
                TrackOptionSpec(
                    kind = TrackOptionKind.SELECT_MULTIPLE,
                    title = "Select Multiple Tracks",
                    subtitle = "Select several songs for batch playlist or file actions"
                )
            )
        }
        add(
            TrackOptionSpec(
                kind = TrackOptionKind.SONG_INFO,
                title = "Song Info",
                subtitle = "Audio format, sample rate, bitrate, and file path"
            )
        )
    }
}
