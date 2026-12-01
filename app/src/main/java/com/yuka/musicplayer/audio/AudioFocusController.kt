package com.yuka.musicplayer.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Build
import com.yuka.musicplayer.core.logging.AppLogger

/**
 * Manages Android AudioFocus transitions while enforcing USB DAC coexistence:
 * when a USB DAC is attached, AudioFocus is not held and phone-speaker focus losses never pause DAC playback.
 */
internal class AudioFocusController(context: Context) {

    private val audioManager: AudioManager? =
        context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private var audioFocusRequest: AudioFocusRequest? = null
    private var pausedByTransientLoss = false

    private val focusChangeListener = AudioManager.OnAudioFocusChangeListener { focusChange ->
        if (PhoneSpeakerRoutingPolicy.shouldIgnoreAudioFocusLossWhenDacConnected(
                isDacConnected = AudioPlayerManager.isDacConnected,
                focusChange = focusChange
            ) && focusChange != AudioManager.AUDIOFOCUS_GAIN
        ) {
            android.util.Log.d(
                "AudioForegroundService",
                "AudioFocus change=$focusChange ignored while USB DAC is connected (phone speaker coexistence)."
            )
            return@OnAudioFocusChangeListener
        }
        when (focusChange) {
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                android.util.Log.d(
                    "AudioForegroundService",
                    "AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK: Ignoring to prevent gesture stutter."
                )
            }
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
                AppLogger.w("AUDIO", "AudioFocus: AUDIOFOCUS_LOSS_TRANSIENT")
                if (AudioPlayerManager.isPlaying) {
                    AudioPlayerManager.audioEngine.pauseAudio()
                    AudioPlayerManager.isPlaying = false
                    pausedByTransientLoss = true
                    AudioPlayerManager.notifyStateChanged()
                }
            }
            AudioManager.AUDIOFOCUS_LOSS -> {
                AppLogger.w("AUDIO", "AudioFocus: AUDIOFOCUS_LOSS")
                if (AudioPlayerManager.isPlaying) {
                    AudioPlayerManager.audioEngine.pauseAudio()
                    AudioPlayerManager.isPlaying = false
                    pausedByTransientLoss = false
                    AudioPlayerManager.notifyStateChanged()
                }
            }
            AudioManager.AUDIOFOCUS_GAIN -> {
                AppLogger.i("AUDIO", "AudioFocus: AUDIOFOCUS_GAIN (pausedByTransient=$pausedByTransientLoss)")
                if (pausedByTransientLoss) {
                    pausedByTransientLoss = false
                    if (AudioPlayerManager.isDacConnected) {
                        val resumed = AudioPlayerManager.audioEngine.resumeAudio()
                        if (resumed) {
                            AudioPlayerManager.isPlaying = true
                            AudioPlayerManager.notifyStateChanged()
                        }
                    }
                }
            }
        }
    }

    fun requestFocusIfAppropriate() {
        val am = audioManager ?: return
        // Coexistence (#NOTE 1 & #NOTE 2): Do not take Android AudioFocus while playing directly
        // to external USB DAC so other apps, notifications, and calls freely use the phone speaker.
        if (AudioPlayerManager.isDacConnected) {
            abandonFocus()
            return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            if (audioFocusRequest == null) {
                audioFocusRequest = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build()
                    )
                    .setAcceptsDelayedFocusGain(true)
                    .setWillPauseWhenDucked(false)
                    .setOnAudioFocusChangeListener(focusChangeListener)
                    .build()
            }
            am.requestAudioFocus(audioFocusRequest!!)
        } else {
            @Suppress("DEPRECATION")
            am.requestAudioFocus(focusChangeListener, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN)
        }
    }

    fun abandonFocus() {
        val am = audioManager ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            audioFocusRequest?.let { am.abandonAudioFocusRequest(it) }
        } else {
            @Suppress("DEPRECATION")
            am.abandonAudioFocus(focusChangeListener)
        }
    }
}
