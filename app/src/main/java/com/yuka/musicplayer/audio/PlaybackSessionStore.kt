package com.yuka.musicplayer.audio

import com.yuka.musicplayer.model.PlaybackSource
import com.yuka.musicplayer.model.TrackInfo
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.io.File

internal data class PlaybackSessionSnapshot(
    val currentTrack: TrackInfo? = null,
    val isPlaying: Boolean = false,
    val isDacConnected: Boolean = false,
    val currentPlaybackSource: PlaybackSource = PlaybackSource.LIBRARY,
    val activePlayingPlaylistId: String? = null,
    val playlistPaths: List<String> = emptyList(),
    val priorityQueue: List<File> = emptyList(),
    val playbackLibraryFiles: List<File> = emptyList(),
    val shuffledList: List<File> = emptyList(),
    val currentShuffleIndex: Int = -1,
    val sequenceAnchorTrackFile: File? = null
)

internal sealed interface PlaybackUiEvent {
    data object ShowDacRequiredNotice : PlaybackUiEvent
    data class FormatIncompatible(val message: String) : PlaybackUiEvent
    data class ToastMessage(val message: String, val isLong: Boolean = false) : PlaybackUiEvent
    data object NotificationSyncRequested : PlaybackUiEvent
}

/**
 * Thread-safe reactive session state store backing [AudioPlayerManager] and [PlaybackController]
 * via [StateFlow] and buffered [SharedFlow] UI events instead of unsynchronized shared globals.
 */
internal class PlaybackSessionStore {

    private val _state = MutableStateFlow(PlaybackSessionSnapshot())
    val state: StateFlow<PlaybackSessionSnapshot> = _state.asStateFlow()

    private val _events = MutableSharedFlow<PlaybackUiEvent>(extraBufferCapacity = 32)
    val events: SharedFlow<PlaybackUiEvent> = _events.asSharedFlow()

    val current: PlaybackSessionSnapshot
        get() = _state.value

    fun update(transform: (PlaybackSessionSnapshot) -> PlaybackSessionSnapshot) {
        _state.update(transform)
    }

    fun emitEvent(event: PlaybackUiEvent) {
        _events.tryEmit(event)
    }

    fun resetSession() {
        _state.update {
            it.copy(
                currentTrack = null,
                isPlaying = false,
                isDacConnected = false,
                priorityQueue = emptyList(),
                playbackLibraryFiles = emptyList(),
                shuffledList = emptyList(),
                currentShuffleIndex = -1,
                sequenceAnchorTrackFile = null
            )
        }
    }
}
