package com.yuka.musicplayer.audio

import android.app.Notification
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import com.yuka.musicplayer.core.logging.AppLogger
import com.yuka.musicplayer.util.AlbumArtThumbnailCache
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel

internal fun shouldPushNotificationUpdate(
    force: Boolean,
    trackPathChanged: Boolean,
    titleChanged: Boolean,
    coverChanged: Boolean,
    playingChanged: Boolean,
    elapsedMs: Long
): Boolean = force || trackPathChanged || titleChanged || coverChanged || playingChanged || elapsedMs >= 300L

class AudioForegroundService : Service() {

    private var wakeLock: PowerManager.WakeLock? = null
    private var focusController: AudioFocusController? = null
    private var mediaSessionController: MediaSessionController? = null
    private val serviceScope = CoroutineScope(Dispatchers.Main + Job())

    private var lastNotificationTime = 0L
    private var lastNotificationTrackPath: String? = null
    private var lastNotificationTrackTitle: String? = null
    private var lastNotificationCoverIdentity: Int = 0
    private var lastNotificationIsPlaying: Boolean? = null
    @Volatile
    private var isStopped = false

    override fun onCreate() {
        super.onCreate()
        focusController = AudioFocusController(this)

        try {
            android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_URGENT_AUDIO)
        } catch (_: Throwable) {}

        val powerManager = getSystemService(Context.POWER_SERVICE) as PowerManager
        wakeLock = powerManager.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "MusicPlayer::AudioIsochronousLock")
        wakeLock?.acquire(10 * 60 * 60 * 1000L /* 10 hours max */)

        mediaSessionController = MediaSessionController(
            context = this,
            serviceScope = serviceScope,
            onStopRequested = { handleStopRequest(releaseHardware = false) }
        )

        AudioPlayerManager.onNotificationUpdateRequired = {
            updateNotification()
        }

        MediaNotificationHelper.createNotificationChannel(this)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                buildNotification(),
                android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
            )
        } else {
            startForeground(NOTIFICATION_ID, buildNotification())
        }
    }

    private fun buildNotification(): Notification {
        val track = AudioPlayerManager.currentTrack
        val isPlaying = AudioPlayerManager.isPlaying ||
            (AudioPlayerManager.isInitialized && AudioPlayerManager.audioEngine.isPlaying())
        val isDac = AudioPlayerManager.isDacConnected

        mediaSessionController?.syncMediaMetadata()
        mediaSessionController?.syncPlaybackState(isPlaying)

        return MediaNotificationHelper.buildNotification(
            context = this,
            mediaSession = mediaSessionController?.mediaSession,
            track = track,
            isPlaying = isPlaying,
            isDac = isDac
        )
    }

    private fun updateNotification(force: Boolean = false) {
        val now = System.currentTimeMillis()
        val track = AudioPlayerManager.currentTrack
        val isPlaying = AudioPlayerManager.isPlaying ||
            (AudioPlayerManager.isInitialized && AudioPlayerManager.audioEngine.isPlaying())

        val trackPath = track?.file?.absolutePath
        val resolvedCover = track?.coverArt?.takeIf { !it.isRecycled }
            ?: trackPath?.let { path ->
                AlbumArtThumbnailCache.getHeroCoverBitmap(path)?.takeIf { !it.isRecycled }
                    ?: AlbumArtThumbnailCache.get(path)?.takeIf { !it.isRecycled }
            }
        val coverIdentity = resolvedCover?.let { System.identityHashCode(it) } ?: 0

        val trackPathChanged = trackPath != lastNotificationTrackPath
        val titleChanged = track?.title != lastNotificationTrackTitle
        val coverChanged = coverIdentity != lastNotificationCoverIdentity
        val playingChanged = isPlaying != lastNotificationIsPlaying

        if (trackPathChanged || titleChanged) {
            mediaSessionController?.cachedSeekPosSec = null
        }

        if (isPlaying) {
            mediaSessionController?.startPositionHeartbeat()
        } else {
            mediaSessionController?.stopPositionHeartbeat()
        }

        if (!shouldPushNotificationUpdate(
                force = force,
                trackPathChanged = trackPathChanged,
                titleChanged = titleChanged,
                coverChanged = coverChanged,
                playingChanged = playingChanged,
                elapsedMs = now - lastNotificationTime
            )
        ) {
            return
        }
        lastNotificationTime = now
        lastNotificationTrackPath = trackPath
        lastNotificationTrackTitle = track?.title
        lastNotificationCoverIdentity = coverIdentity
        lastNotificationIsPlaying = isPlaying

        val manager = getSystemService(NotificationManager::class.java)
        manager?.notify(NOTIFICATION_ID, buildNotification())
    }

    private fun handleStopRequest(releaseHardware: Boolean = false) {
        if (isStopped && !releaseHardware) {
            stopSelf()
            return
        }
        isStopped = true
        AudioPlayerManager.pauseImmediateForShutdown()
        mediaSessionController?.stopPositionHeartbeat()
        focusController?.abandonFocus()
        wakeLock?.let {
            if (it.isHeld) {
                it.release()
            }
        }
        if (releaseHardware) {
            // Full USB DAC + receiver + callback teardown ONLY on process/task exit (onTaskRemoved)
            AudioPlayerManager.release()
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } else {
            @Suppress("DEPRECATION")
            stopForeground(true)
        }
        stopSelf()
    }

    override fun onDestroy() {
        if (!isStopped) {
            isStopped = true
            // Idle service stop (e.g. MiniPlayer dismiss) stops foreground cleanly WITHOUT tearing
            // down USB DAC handle, BroadcastReceiver, or reverse callbacks while Activity is alive.
            if (AudioPlayerManager.isPlaying) {
                AudioPlayerManager.pauseImmediateForShutdown()
            }
        }
        mediaSessionController?.stopPositionHeartbeat()
        serviceScope.cancel()
        AudioPlayerManager.onNotificationUpdateRequired = null
        focusController?.abandonFocus()
        mediaSessionController?.release()
        mediaSessionController = null
        wakeLock?.let {
            if (it.isHeld) {
                it.release()
            }
        }
        super.onDestroy()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val act = intent?.action
        if (act != null) {
            AppLogger.i("PLAYBACK", "Service onStartCommand action: $act")
        }
        if (act != ACTION_STOP) {
            isStopped = false
        }
        when (act) {
            ACTION_PREV -> AudioPlayerManager.requestPlayPrev()
            ACTION_TOGGLE_PLAY -> AudioPlayerManager.requestTogglePlay()
            ACTION_NEXT -> AudioPlayerManager.requestPlayNext()
            ACTION_PLAY -> {
                // Zero AudioFlinger AudioTrack (0% OS resampling, #NOTE 2)
                focusController?.requestFocusIfAppropriate()
                if (wakeLock?.isHeld != true) wakeLock?.acquire(10 * 60 * 60 * 1000L)
                updateNotification()
            }
            ACTION_PAUSE -> {
                focusController?.abandonFocus()
                if (wakeLock?.isHeld == true) wakeLock?.release()
                updateNotification()
            }
            ACTION_UPDATE -> {
                if (AudioPlayerManager.isPlaying) {
                    focusController?.requestFocusIfAppropriate()
                } else {
                    focusController?.abandonFocus()
                }
                updateNotification()
            }
            ACTION_STOP -> handleStopRequest(releaseHardware = false)
        }
        return START_NOT_STICKY
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        super.onTaskRemoved(rootIntent)
        android.util.Log.i(
            "AudioForegroundService",
            "onTaskRemoved: App closed from Recents. Stopping playback, releasing DAC, and stopping service."
        )
        handleStopRequest(releaseHardware = true)
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val CHANNEL_ID = AudioServiceActions.CHANNEL_ID
        const val NOTIFICATION_ID = AudioServiceActions.NOTIFICATION_ID
        const val CUSTOM_ACTION_CLOSE = AudioServiceActions.CUSTOM_ACTION_CLOSE

        const val ACTION_PREV = AudioServiceActions.ACTION_PREV
        const val ACTION_TOGGLE_PLAY = AudioServiceActions.ACTION_TOGGLE_PLAY
        const val ACTION_NEXT = AudioServiceActions.ACTION_NEXT
        const val ACTION_PLAY = AudioServiceActions.ACTION_PLAY
        const val ACTION_PAUSE = AudioServiceActions.ACTION_PAUSE
        const val ACTION_UPDATE = AudioServiceActions.ACTION_UPDATE
        const val ACTION_STOP = AudioServiceActions.ACTION_STOP
    }
}
