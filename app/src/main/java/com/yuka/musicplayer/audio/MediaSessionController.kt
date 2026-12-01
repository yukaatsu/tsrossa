package com.yuka.musicplayer.audio

import android.content.Context
import android.os.Bundle
import android.support.v4.media.MediaMetadataCompat
import android.support.v4.media.session.MediaSessionCompat
import android.support.v4.media.session.PlaybackStateCompat
import com.yuka.musicplayer.core.logging.AppLogger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.yuka.musicplayer.R

/**
 * Owns [MediaSessionCompat], transport callbacks, 10s position heartbeat,
 * and rich metadata/playback state updates for Android SystemUI media controls.
 */
internal class MediaSessionController(
    context: Context,
    private val serviceScope: CoroutineScope,
    private val onStopRequested: () -> Unit
) {

    var cachedSeekPosSec: Double? = null
    private var positionHeartbeatJob: Job? = null

    private val mediaSessionCallback = object : MediaSessionCompat.Callback() {
        override fun onPlay() {
            cachedSeekPosSec = null
            AppLogger.i("PLAYBACK", "MediaSession: onPlay received")
            if (!AudioPlayerManager.isPlaying) {
                AudioPlayerManager.requestTogglePlay()
            }
        }

        override fun onPause() {
            AppLogger.i("PLAYBACK", "MediaSession: onPause received")
            if (AudioPlayerManager.isPlaying) {
                AudioPlayerManager.requestTogglePlay()
            }
        }

        override fun onSkipToNext() {
            cachedSeekPosSec = null
            AppLogger.i("PLAYBACK", "MediaSession: onSkipToNext received")
            AudioPlayerManager.requestPlayNext()
        }

        override fun onSkipToPrevious() {
            cachedSeekPosSec = null
            AppLogger.i("PLAYBACK", "MediaSession: onSkipToPrevious received")
            AudioPlayerManager.requestPlayPrev()
        }

        override fun onStop() {
            cachedSeekPosSec = null
            AppLogger.i("PLAYBACK", "MediaSession: onStop received")
            onStopRequested()
        }

        override fun onSeekTo(pos: Long) {
            val targetSec = (pos.coerceAtLeast(0L)) / 1000.0
            cachedSeekPosSec = targetSec
            AppLogger.i("PLAYBACK", "MediaSession: onSeekTo pos=${targetSec}s")
            AudioPlayerManager.requestSeekTo(targetSec)
            syncPlaybackState(AudioPlayerManager.isPlaying, targetSec)
        }

        override fun onCustomAction(action: String?, extras: Bundle?) {
            if (action == AudioServiceActions.CUSTOM_ACTION_CLOSE || action == AudioServiceActions.ACTION_STOP) {
                cachedSeekPosSec = null
                AppLogger.i("PLAYBACK", "MediaSession custom action: $action")
                onStopRequested()
            }
        }
    }

    val mediaSession: MediaSessionCompat = MediaSessionCompat(context, "tsrossaMediaSession").apply {
        setCallback(mediaSessionCallback)
        isActive = true
    }

    fun startPositionHeartbeat() {
        positionHeartbeatJob?.cancel()
        positionHeartbeatJob = serviceScope.launch {
            while (AudioPlayerManager.isPlaying || (AudioPlayerManager.isInitialized && AudioPlayerManager.audioEngine.isPlaying())) {
                syncPlaybackState(isPlaying = true)
                // Android SystemUI interpolates locally at speed=1.0f; 10s keeps it calibrated with low Binder overhead.
                delay(10000L)
            }
        }
    }

    fun stopPositionHeartbeat() {
        positionHeartbeatJob?.cancel()
        positionHeartbeatJob = null
    }

    fun syncMediaMetadata() {
        val track = AudioPlayerManager.currentTrack
        val isDac = AudioPlayerManager.isDacConnected

        val title = track?.title ?: "tsrossa Audiophile Player"
        val artist = if (track != null) {
            val dacLabel = if (isDac) "Bit-Perfect UAC2" else "Audio Ready"
            "${track.artist} • $dacLabel"
        } else {
            if (isDac) "USB DAC Connected" else "Standby"
        }
        val album = track?.album ?: "tsrossa"
        val durationMs = if (track != null && track.durationSeconds > 0) {
            (track.durationSeconds * 1000.0).toLong()
        } else {
            -1L
        }

        val metaBuilder = MediaMetadataCompat.Builder()
            .putString(MediaMetadataCompat.METADATA_KEY_TITLE, title)
            .putString(MediaMetadataCompat.METADATA_KEY_ARTIST, artist)
            .putString(MediaMetadataCompat.METADATA_KEY_ALBUM, album)
            .putLong(MediaMetadataCompat.METADATA_KEY_DURATION, durationMs)

        MediaNotificationHelper.getSafeCoverArt(track?.coverArt, track?.file?.absolutePath, maxDimension = 1024)?.let { safeArt ->
            metaBuilder.putBitmap(MediaMetadataCompat.METADATA_KEY_ALBUM_ART, safeArt)
            metaBuilder.putBitmap(MediaMetadataCompat.METADATA_KEY_ART, safeArt)
        }

        mediaSession.setMetadata(metaBuilder.build())
    }

    fun syncPlaybackState(isPlaying: Boolean, explicitPosSec: Double? = null) {
        val posSec = explicitPosSec ?: if (!isPlaying && cachedSeekPosSec != null) {
            cachedSeekPosSec!!
        } else if (AudioPlayerManager.isInitialized) {
            try {
                AudioPlayerManager.audioEngine.getPosition()
            } catch (_: Exception) {
                0.0
            }
        } else {
            0.0
        }
        val posMs = (posSec.coerceAtLeast(0.0) * 1000.0).toLong()

        val state = if (isPlaying) {
            PlaybackStateCompat.STATE_PLAYING
        } else {
            PlaybackStateCompat.STATE_PAUSED
        }
        val speed = if (isPlaying) 1.0f else 0.0f

        val actions = PlaybackStateCompat.ACTION_PLAY or
            PlaybackStateCompat.ACTION_PAUSE or
            PlaybackStateCompat.ACTION_PLAY_PAUSE or
            PlaybackStateCompat.ACTION_SKIP_TO_PREVIOUS or
            PlaybackStateCompat.ACTION_SKIP_TO_NEXT or
            PlaybackStateCompat.ACTION_STOP or
            PlaybackStateCompat.ACTION_SEEK_TO

        val stateBuilder = PlaybackStateCompat.Builder()
            .setActions(actions)
            .setState(state, posMs, speed)
            .addCustomAction(
                PlaybackStateCompat.CustomAction.Builder(
                    AudioServiceActions.CUSTOM_ACTION_CLOSE,
                    "Close",
                    R.drawable.ic_notif_close
                ).build()
            )

        mediaSession.setPlaybackState(stateBuilder.build())
    }

    fun release() {
        stopPositionHeartbeat()
        mediaSession.isActive = false
        mediaSession.release()
    }
}
