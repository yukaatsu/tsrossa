package com.yuka.musicplayer.audio

/**
 * Shared service action, channel, and component identifiers breaking circular dependencies
 * between [AudioForegroundService] and [MediaNotificationHelper].
 */
object AudioServiceActions {
    const val SERVICE_CLASS_NAME = "com.yuka.musicplayer.audio.AudioForegroundService"
    const val CHANNEL_ID = "AUDIO_SERVICE_CHANNEL"
    const val NOTIFICATION_ID = 1
    const val CUSTOM_ACTION_CLOSE = "ACTION_CLOSE"

    const val ACTION_PREV = "com.yuka.musicplayer.ACTION_PREV"
    const val ACTION_TOGGLE_PLAY = "com.yuka.musicplayer.ACTION_TOGGLE_PLAY"
    const val ACTION_NEXT = "com.yuka.musicplayer.ACTION_NEXT"
    const val ACTION_PLAY = "com.yuka.musicplayer.ACTION_PLAY"
    const val ACTION_PAUSE = "com.yuka.musicplayer.ACTION_PAUSE"
    const val ACTION_UPDATE = "com.yuka.musicplayer.ACTION_UPDATE"
    const val ACTION_STOP = "com.yuka.musicplayer.ACTION_STOP"
}
