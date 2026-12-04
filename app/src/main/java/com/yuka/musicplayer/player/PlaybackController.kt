package com.yuka.musicplayer.player

import android.content.Context
import android.os.SystemClock
import android.util.Log
import android.widget.Toast
import com.yuka.musicplayer.audio.AudioEngine
import com.yuka.musicplayer.audio.AudioPlayerManager
import com.yuka.musicplayer.core.logging.AppLogger
import com.yuka.musicplayer.data.library.PlaylistRepository
import com.yuka.musicplayer.data.stats.PlaybackActivityRecorder
import com.yuka.musicplayer.model.PlaybackSource
import com.yuka.musicplayer.model.RepeatMode
import com.yuka.musicplayer.player.queue.QueueHelper
import com.yuka.musicplayer.util.MusicLibraryDatabaseHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

/**
 * Pure Kotlin playback coordinator orchestrating track queuing, shuffle/repeat transitions,
 * gapless track handover, stall teardown, and deleted-track cleanup.
 */
internal class PlaybackController(
    private val context: Context,
    private val coroutineScope: CoroutineScope,
    private val audioEngine: AudioEngine,
    private val state: PlaybackStateHolder,
    private val libraryState: LibraryStateHolder,
    private val preloadCoordinator: GaplessPreloadCoordinator,
    private val trackLoader: TrackPlaybackLoader
) {
    var lastNowPlayingExpandTimestampMs: Long = 0L
        private set

    private val playbackGeneration = AtomicLong(0L)
    private var resumeJob: Job? = null
    private val resumeInFlight = AtomicBoolean(false)

    fun isPlaybackTransitionInFlight(): Boolean =
        trackLoader.hasActivePlayInFlight() || resumeInFlight.get()

    fun stopEngineAsync() {
        val stopGen = playbackGeneration.incrementAndGet()
        resumeJob?.cancel()
        resumeInFlight.set(false)
        trackLoader.invalidateActivePlayRequest()
        coroutineScope.launch(Dispatchers.IO) {
            if (playbackGeneration.get() != stopGen || AudioPlayerManager.isPlaying) return@launch
            audioEngine.stopAudio()
            audioEngine.clearNextTrack()
        }
    }

    fun getActiveTrackList(source: PlaybackSource = state.currentPlaybackSource): List<File> = when (source) {
        PlaybackSource.LIBRARY -> {
            if (state.playbackLibraryFiles.isNotEmpty()) {
                state.playbackLibraryFiles
            } else {
                val playable = libraryState.playableFiles
                if (playable.isNotEmpty()) {
                    state.playbackLibraryFiles = playable
                    AudioPlayerManager.playbackLibraryFiles = playable
                }
                state.playbackLibraryFiles
            }
        }
        PlaybackSource.PLAYLIST -> {
            val livePlaylists = libraryState.allPlaylists
            val activeId = state.activePlayingPlaylistId
                ?: AudioPlayerManager.activePlayingPlaylistId
                ?: libraryState.selectedPlaylistId?.ifEmpty { null }
            val playingPlaylist = if (activeId != null) {
                livePlaylists.firstOrNull { it.id == activeId }
            } else {
                livePlaylists.firstOrNull()
            }
            PlaylistRepository.resolvePlaylistTracks(
                playlistTrackPaths = playingPlaylist?.trackPaths,
                fallbackTrackPaths = AudioPlayerManager.playlistPaths,
                supportedFileMap = libraryState.supportedFileMap
            )
        }
    }

    private fun ensureShuffleDeck(activeList: List<File>, currentFile: File?) {
        val (deck, idx) = QueueHelper.ensureShuffleDeck(
            activeList = activeList,
            currentFile = currentFile,
            currentShuffledList = state.shuffledList,
            currentShuffleIndex = state.currentShuffleIndex
        )
        state.shuffledList = deck
        state.currentShuffleIndex = idx
        AudioPlayerManager.shuffledList = deck
        AudioPlayerManager.currentShuffleIndex = idx
    }

    private fun getNextTrackFile(isAutoAdvance: Boolean, consumeQueue: Boolean): Pair<File?, Boolean> {
        val currentSource = runCatching {
            PlaybackSource.valueOf(state.currentPlaybackSourceStr)
        }.getOrDefault(AudioPlayerManager.currentPlaybackSource)

        val result = QueueHelper.resolveNextTrack(
            isAutoAdvance = isAutoAdvance,
            consumeQueue = consumeQueue,
            priorityQueue = state.priorityQueue,
            currentTrack = state.currentTrack,
            repeatMode = state.repeatMode,
            activeList = getActiveTrackList(currentSource),
            isShuffleEnabled = state.isShuffleEnabled,
            shuffledList = state.shuffledList,
            currentShuffleIndex = state.currentShuffleIndex,
            sequenceAnchorFile = state.sequenceAnchorTrackFile
        )
        if (consumeQueue) {
            state.priorityQueue = result.updatedQueue
            AudioPlayerManager.priorityQueue = result.updatedQueue
            state.shuffledList = result.updatedShuffledList
            state.currentShuffleIndex = result.updatedShuffleIndex
            AudioPlayerManager.shuffledList = result.updatedShuffledList
            AudioPlayerManager.currentShuffleIndex = result.updatedShuffleIndex
        }
        return Pair(result.nextFile, result.fromPriorityQueue)
    }

    fun syncPreparedNextTrack() {
        if (!state.isPlaying || state.currentTrack == null) {
            preloadCoordinator.cancelAndClear()
            return
        }
        val nextFile = getNextTrackFile(isAutoAdvance = true, consumeQueue = false).first
        preloadCoordinator.scheduleNextTrackPrepare(nextFile)
    }

    private fun blockPlaybackForDisconnectedDac(showNotice: Boolean, reason: String) {
        resumeJob?.cancel()
        resumeInFlight.set(false)
        trackLoader.cancelAll()
        preloadCoordinator.cancelAndClear()
        audioEngine.pauseAudio()
        state.isPlaying = false
        AudioPlayerManager.isPlaying = false
        PlaybackServiceBridge.syncForegroundServiceState(
            context = context,
            isPlaying = false,
            hasActiveTrack = state.currentTrack != null
        )
        if (showNotice) {
            state.showDacRequiredNoticeDialog = true
        }
        AppLogger.w("PLAYBACK", "$reason (USB DAC is disconnected)")
    }

    fun playTrack(
        file: File,
        isAutoAdvance: Boolean = false,
        recordHistory: Boolean = true,
        source: PlaybackSource? = null,
        playlistId: String? = state.activePlayingPlaylistId
            ?: AudioPlayerManager.activePlayingPlaylistId
            ?: libraryState.selectedPlaylistId?.ifEmpty { null },
        targetSource: PlaybackSource? = null,
        initialSeekSeconds: Double = -1.0,
        fromPriorityQueue: Boolean = false,
        expandNowPlaying: Boolean = false,
        queueContextFiles: List<File>? = null,
        shuffleOverride: Boolean? = null
    ) {
        if (!canProceedWithDacPlayback(AudioPlayerManager.isDacConnected)) {
            blockPlaybackForDisconnectedDac(showNotice = !isAutoAdvance, reason = "playTrack blocked for ${file.name}")
            return
        }
        playbackGeneration.incrementAndGet()
        resumeJob?.cancel()
        resumeInFlight.set(false)
        shuffleOverride?.let { state.isShuffleEnabled = it }
        val resolvedSource = targetSource ?: source ?: AudioPlayerManager.currentPlaybackSource
        val explicitPlaylistId = playlistId?.takeIf { it.isNotBlank() }
        val resolvedPlaylistId = explicitPlaylistId ?: if (resolvedSource == PlaybackSource.PLAYLIST) {
            (state.activePlayingPlaylistId ?: AudioPlayerManager.activePlayingPlaylistId ?: libraryState.selectedPlaylistId)?.takeIf { it.isNotBlank() }
        } else null
        val sourceChanged = resolvedSource != AudioPlayerManager.currentPlaybackSource
        val playlistChanged = resolvedSource == PlaybackSource.PLAYLIST && resolvedPlaylistId != null && resolvedPlaylistId != state.activePlayingPlaylistId

        AudioPlayerManager.currentPlaybackSource = resolvedSource
        state.currentPlaybackSourceStr = resolvedSource.name

        if (resolvedSource == PlaybackSource.PLAYLIST) {
            if (resolvedPlaylistId != null) {
                state.activePlayingPlaylistId = resolvedPlaylistId
                AudioPlayerManager.activePlayingPlaylistId = resolvedPlaylistId
                libraryState.allPlaylists.firstOrNull { it.id == resolvedPlaylistId }?.let {
                    AudioPlayerManager.playlistPaths = it.trackPaths
                }
            }
        } else {
            state.activePlayingPlaylistId = null
            AudioPlayerManager.activePlayingPlaylistId = null
        }

        val libraryContextChanged = if (resolvedSource == PlaybackSource.LIBRARY && !queueContextFiles.isNullOrEmpty()) {
            val changed = QueueHelper.hasFilePathListChanged(state.playbackLibraryFiles, queueContextFiles)
            state.playbackLibraryFiles = queueContextFiles
            AudioPlayerManager.playbackLibraryFiles = queueContextFiles
            changed
        } else {
            false
        }

        if (sourceChanged || playlistChanged || libraryContextChanged) {
            state.shuffledList = emptyList()
            state.currentShuffleIndex = -1
            AudioPlayerManager.shuffledList = emptyList()
            AudioPlayerManager.currentShuffleIndex = -1
            audioEngine.clearNextTrack()
        }

        if (resolvedSource == PlaybackSource.LIBRARY &&
            (state.playbackLibraryFiles.isEmpty() || state.playbackLibraryFiles.none { it.absolutePath == file.absolutePath })
        ) {
            val playable = libraryState.playableFiles
            if (playable.isNotEmpty()) {
                state.playbackLibraryFiles = playable
                AudioPlayerManager.playbackLibraryFiles = playable
            }
        }

        if (!fromPriorityQueue || state.sequenceAnchorTrackFile == null) {
            state.sequenceAnchorTrackFile = file
            AudioPlayerManager.sequenceAnchorTrackFile = file
        }
        if (recordHistory && state.currentTrack?.file != null && state.currentTrack?.file?.absolutePath != file.absolutePath) {
            state.playbackHistory.add(state.currentTrack!!.file)
            if (state.playbackHistory.size > 50) state.playbackHistory.removeAt(0)
        }

        val currentActiveList = getActiveTrackList(resolvedSource)
        if (state.isShuffleEnabled && !fromPriorityQueue) {
            val trackIdx = QueueHelper.indexOfTrack(state.shuffledList, file)
            if (state.shuffledList.size == currentActiveList.size && trackIdx != -1) {
                state.currentShuffleIndex = trackIdx
                AudioPlayerManager.currentShuffleIndex = trackIdx
            } else {
                val remaining = currentActiveList.filter { it.absolutePath != file.absolutePath }.shuffled()
                val newDeck = listOf(file) + remaining
                state.shuffledList = newDeck
                state.currentShuffleIndex = 0
                AudioPlayerManager.shuffledList = newDeck
                AudioPlayerManager.currentShuffleIndex = 0
            }
        }

        val isExpandingNow = expandNowPlaying && !isAutoAdvance && (!state.isNowPlayingExpanded || state.currentTrack == null)
        if (expandNowPlaying && !isAutoAdvance) {
            if (isExpandingNow) {
                val nowMs = SystemClock.uptimeMillis()
                lastNowPlayingExpandTimestampMs = nowMs
                state.lastExpandTimestampMs = nowMs
            }
            state.isNowPlayingExpanded = true
        }
        val slideUpBarrierUntilMs = if (isExpandingNow) lastNowPlayingExpandTimestampMs + 380L else 0L

        preloadCoordinator.precomputeBlurredBackdropAsync(file)
        val initialTrackObj = preloadCoordinator.buildOptimisticTrackInfo(
            file = file,
            cachedItem = libraryState.scannedItemsMap[file.absolutePath],
            fallbackDominantColor = state.currentTrack?.dominantColor
        )
        AppLogger.i("PLAYBACK", "playTrack: ${file.name} (source=$resolvedSource, auto=$isAutoAdvance)")
        state.isPlaying = true
        AudioPlayerManager.isPlaying = true
        state.currentTrack = initialTrackObj
        AudioPlayerManager.currentTrack = initialTrackObj
        state.playbackPositionHolder.forceSet(if (initialSeekSeconds > 0.0) initialSeekSeconds else 0.0)
        if (slideUpBarrierUntilMs == 0L) {
            PlaybackServiceBridge.syncForegroundServiceState(
                context = context,
                isPlaying = true,
                hasActiveTrack = true
            )
        }

        trackLoader.startPlaybackAndMetadata(
            file = file,
            initialSeekSeconds = initialSeekSeconds,
            isAutoAdvance = isAutoAdvance,
            slideUpBarrierUntilMs = slideUpBarrierUntilMs,
            onPreparedNextSync = ::syncPreparedNextTrack,
            onAutoAdvanceOnFormatError = { state.playNext(true) }
        )
    }

    fun playNext(isAutoAdvance: Boolean) {
        if (!canProceedWithDacPlayback(AudioPlayerManager.isDacConnected)) {
            blockPlaybackForDisconnectedDac(showNotice = !isAutoAdvance, reason = "playNext blocked")
            return
        }
        if (isAutoAdvance) {
            PlaybackActivityRecorder.onPlaybackStopped(completed = true)
        }
        val (nextFile, fromPriorityQueue) = getNextTrackFile(isAutoAdvance, consumeQueue = true)
        if (nextFile != null) {
            playTrack(file = nextFile, isAutoAdvance = isAutoAdvance, recordHistory = true, fromPriorityQueue = fromPriorityQueue)
        } else if (isAutoAdvance) {
            PlaybackActivityRecorder.onPlaybackStopped(completed = true)
            audioEngine.pauseAudio()
            state.isPlaying = false
            AudioPlayerManager.isPlaying = false
            PlaybackServiceBridge.syncForegroundServiceState(
                context = context,
                isPlaying = false,
                hasActiveTrack = state.currentTrack != null
            )
            stopEngineAsync()
        }
    }

    fun playPrev() {
        if (!canProceedWithDacPlayback(AudioPlayerManager.isDacConnected)) {
            blockPlaybackForDisconnectedDac(showNotice = true, reason = "playPrev blocked")
            return
        }
        val currentPos = if (audioEngine.isPlaying()) audioEngine.getPosition() else state.playbackPositionHolder.positionSeconds
        if (currentPos > 3.0) {
            state.playbackPositionHolder.forceSet(0.0)
            audioEngine.seekTo(0.0)
            return
        }
        val currentSource = AudioPlayerManager.currentPlaybackSource
        val result = QueueHelper.resolvePrevTrack(
            playbackHistory = state.playbackHistory,
            activeList = getActiveTrackList(currentSource),
            currentTrackFile = state.currentTrack?.file,
            isShuffleEnabled = state.isShuffleEnabled,
            shuffledList = state.shuffledList,
            currentShuffleIndex = state.currentShuffleIndex,
            repeatMode = state.repeatMode
        )
        state.currentShuffleIndex = result.updatedShuffleIndex
        AudioPlayerManager.currentShuffleIndex = result.updatedShuffleIndex
        if (result.prevFile != null) {
            playTrack(result.prevFile, isAutoAdvance = false, recordHistory = false, source = currentSource)
        } else {
            state.playbackPositionHolder.forceSet(0.0)
            audioEngine.seekTo(0.0)
        }
    }

    fun toggleShuffle() {
        val newState = !state.isShuffleEnabled
        state.isShuffleEnabled = newState
        coroutineScope.launch(Dispatchers.IO) { audioEngine.clearNextTrack() }
        if (newState) {
            ensureShuffleDeck(getActiveTrackList(state.currentPlaybackSource), state.currentTrack?.file)
        }
        syncPreparedNextTrack()
    }

    fun cycleRepeat() {
        state.repeatMode = when (state.repeatMode) {
            RepeatMode.OFF -> RepeatMode.ALL
            RepeatMode.ALL -> RepeatMode.ONE
            RepeatMode.ONE -> RepeatMode.OFF
        }
        coroutineScope.launch(Dispatchers.IO) { audioEngine.clearNextTrack() }
        syncPreparedNextTrack()
    }

    fun sharedOnTogglePlay() {
        if (state.isPlaying) {
            playbackGeneration.incrementAndGet()
            resumeJob?.cancel()
            resumeInFlight.set(false)
            trackLoader.invalidateActivePlayRequest()
            audioEngine.pauseAudio()
            state.playbackPositionHolder.forceSet(audioEngine.getPosition())
            state.isPlaying = false
            AudioPlayerManager.isPlaying = false
            state.pausedByTransientLoss = false
            PlaybackActivityRecorder.onPlaybackPaused()
            PlaybackServiceBridge.syncForegroundServiceState(
                context = context,
                isPlaying = false,
                hasActiveTrack = state.currentTrack != null
            )
        } else if (!canProceedWithDacPlayback(AudioPlayerManager.isDacConnected)) {
            blockPlaybackForDisconnectedDac(showNotice = true, reason = "Toggle play blocked")
        } else {
            resumeJob?.cancel()
            trackLoader.invalidateActivePlayRequest()
            val resumeGen = playbackGeneration.incrementAndGet()
            resumeInFlight.set(true)
            val dur = state.currentTrack?.durationSeconds ?: 0.0
            val savedResumePos = if (state.playbackPositionHolder.positionSeconds > 0.5 &&
                (dur <= 0.0 || state.playbackPositionHolder.positionSeconds < dur - 1.0)
            ) state.playbackPositionHolder.positionSeconds else -1.0

            resumeJob = coroutineScope.launch(Dispatchers.IO) {
                try {
                    if (playbackGeneration.get() != resumeGen) return@launch
                    val resumed = audioEngine.resumeAudio()
                    withContext(Dispatchers.Main) {
                        if (playbackGeneration.get() != resumeGen) return@withContext
                        if (resumed) {
                            state.isPlaying = true
                            AudioPlayerManager.isPlaying = true
                            PlaybackActivityRecorder.onPlaybackResumed(AudioPlayerManager.activeDacIdentity)
                            PlaybackServiceBridge.syncForegroundServiceState(
                                context = context,
                                isPlaying = true,
                                hasActiveTrack = state.currentTrack != null
                            )
                        } else {
                            state.currentTrack?.file?.let { file ->
                                playTrack(file = file, isAutoAdvance = false, source = state.currentPlaybackSource, initialSeekSeconds = savedResumePos)
                            }
                        }
                    }
                } finally {
                    if (playbackGeneration.get() == resumeGen) {
                        resumeInFlight.set(false)
                    }
                }
            }
        }
    }

    fun handleTracksDeleted(deletedFiles: List<File>) {
        if (deletedFiles.isEmpty()) return
        val deletedPaths = deletedFiles.map { it.absolutePath }.toSet()
        val activeTrackPath = state.currentTrack?.file?.absolutePath
        if (activeTrackPath != null && activeTrackPath in deletedPaths) {
            val remainingPlayable = libraryState.scannedLibraryItems
                .filterNot { it.file.absolutePath in deletedPaths }
                .filter { it.isSupported }
            if (remainingPlayable.isEmpty()) {
                audioEngine.pauseAudio()
                state.isPlaying = false
                AudioPlayerManager.isPlaying = false
                state.currentTrack = null
                AudioPlayerManager.currentTrack = null
                state.playbackPositionHolder.forceSet(0.0)
                PlaybackServiceBridge.syncForegroundServiceState(
                    context = context,
                    isPlaying = false,
                    hasActiveTrack = false
                )
                stopEngineAsync()
            } else {
                state.playNext(false)
            }
        }

        state.priorityQueue = state.priorityQueue.filterNot { it.absolutePath in deletedPaths }
        AudioPlayerManager.priorityQueue = state.priorityQueue
        state.shuffledList = state.shuffledList.filterNot { it.absolutePath in deletedPaths }
        AudioPlayerManager.shuffledList = state.shuffledList
        state.playbackHistory.removeAll { it.absolutePath in deletedPaths }
        state.playbackLibraryFiles = state.playbackLibraryFiles.filterNot { it.absolutePath in deletedPaths }
        AudioPlayerManager.playbackLibraryFiles = state.playbackLibraryFiles
        libraryState.scannedLibraryItems = libraryState.scannedLibraryItems.filterNot { it.file.absolutePath in deletedPaths }

        coroutineScope.launch(Dispatchers.IO) {
            MusicLibraryDatabaseHelper.getInstance(context)
                .saveTracksForRoot(libraryState.musicRootDirectory, emptyList(), deletedPaths)
        }
        Toast.makeText(
            context,
            "${deletedFiles.size} track${if (deletedFiles.size == 1) "" else "s"} deleted",
            Toast.LENGTH_SHORT
        ).show()
    }

    fun handleTrackTransition(path: String, onRedirectAutoNext: () -> Unit) {
        audioEngine.cleanGarbage()
        val nextFile = File(path)
        val activeTracks = getActiveTrackList(AudioPlayerManager.currentPlaybackSource)
        val matchesPath = { f: File -> f.absolutePath == path || f.canonicalPath == nextFile.canonicalPath }
        if (state.priorityQueue.none(matchesPath) && activeTracks.none(matchesPath)) {
            Log.w("PlaybackStateHolder", "Track transition leaked out of source ($path). Redirecting.")
            onRedirectAutoNext()
            return
        }

        if (state.currentTrack?.file != null && state.currentTrack?.file?.absolutePath != nextFile.absolutePath) {
            state.playbackHistory.add(state.currentTrack!!.file)
            if (state.playbackHistory.size > 50) state.playbackHistory.removeAt(0)
        }

        val isFromQueue = state.priorityQueue.isNotEmpty() && matchesPath(state.priorityQueue.first())
        if (isFromQueue) {
            state.priorityQueue = state.priorityQueue.drop(1)
            AudioPlayerManager.priorityQueue = state.priorityQueue
        } else {
            state.sequenceAnchorTrackFile = nextFile
            AudioPlayerManager.sequenceAnchorTrackFile = nextFile
            if (state.isShuffleEnabled && state.shuffledList.isNotEmpty()) {
                val idx = QueueHelper.indexOfTrack(state.shuffledList, nextFile)
                val effectiveIdx = if (idx != -1) idx else state.shuffledList.indexOfFirst(matchesPath)
                if (effectiveIdx != -1) {
                    state.currentShuffleIndex = effectiveIdx
                    AudioPlayerManager.currentShuffleIndex = effectiveIdx
                }
            }
        }

        // Bug #2 fix: blur calculation dispatched on Dispatchers.Default, never on Main thread.
        preloadCoordinator.precomputeBlurredBackdropAsync(nextFile)
        val cachedNext = libraryState.scannedItemsMap[nextFile.absolutePath]
        val initialTrackObj = preloadCoordinator.buildOptimisticTrackInfo(
            file = nextFile,
            cachedItem = cachedNext,
            fallbackDominantColor = state.currentTrack?.dominantColor
        )
        PlaybackActivityRecorder.onPlaybackStopped(completed = true)
        PlaybackActivityRecorder.onTrackPlaybackStarted(
            filePath = nextFile.absolutePath,
            title = initialTrackObj.title,
            artist = initialTrackObj.artist,
            album = initialTrackObj.album,
            albumArtist = initialTrackObj.albumArtist.ifBlank { cachedNext?.albumArtist.orEmpty() },
            formatLabel = initialTrackObj.codec,
            sampleRateHz = initialTrackObj.sampleRateHz,
            bitDepth = initialTrackObj.bitDepth,
            durationMs = (initialTrackObj.durationSeconds * 1000.0).toLong().coerceAtLeast(0L),
            dacIdentity = AudioPlayerManager.activeDacIdentity
        )
        state.isPlaying = true
        AudioPlayerManager.isPlaying = true
        state.currentTrack = initialTrackObj
        AudioPlayerManager.currentTrack = initialTrackObj
        state.playbackPositionHolder.forceSet(0.0)
        PlaybackServiceBridge.syncForegroundServiceState(
            context = context,
            isPlaying = true,
            hasActiveTrack = true
        )

        trackLoader.refreshTransitionMetadata(file = nextFile, onCommitted = ::syncPreparedNextTrack)
    }

    fun handleUsbStallFault() {
        PlaybackActivityRecorder.onPlaybackPaused()
        resumeJob?.cancel()
        resumeInFlight.set(false)
        trackLoader.invalidateActivePlayRequest()
        state.isPlaying = false
        AudioPlayerManager.isPlaying = false
        audioEngine.pauseAudio()
        PlaybackServiceBridge.syncForegroundServiceState(
            context = context,
            isPlaying = false,
            hasActiveTrack = state.currentTrack != null
        )
        if (AudioPlayerManager.isDacConnected) {
            coroutineScope.launch(Dispatchers.IO) {
                if (AudioPlayerManager.isDacConnected) {
                    AudioPlayerManager.usbAudioController.forceReconnectActiveDevice()
                }
            }
        }
    }
}
