package com.wellnoted.sleeptimer.service

import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Handler
import android.os.SystemClock
import android.view.KeyEvent

/**
 * Stops whatever is playing: takes permanent media audio focus (well-behaved players pause on
 * AUDIOFOCUS_LOSS) and sends a media pause key to the active media session as a backup.
 */
class PlaybackStopper(private val audio: AudioManager, private val handler: Handler) {
    private var focusRequest: AudioFocusRequest? = null
    private var pending: Runnable? = null

    /** Calls [onDone] with true once playback has stopped, or false if it is still playing after the timeout. */
    fun stop(onDone: (stopped: Boolean) -> Unit) {
        val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build(),
            )
            .setOnAudioFocusChangeListener({ }, handler)
            .build()
        focusRequest = request
        audio.requestAudioFocus(request)
        sendPauseKey(audio)

        val startedAt = SystemClock.elapsedRealtime()
        var resent = false
        val check = object : Runnable {
            override fun run() {
                val elapsed = SystemClock.elapsedRealtime() - startedAt
                when {
                    !audio.isMusicActive -> {
                        // Give players a moment; some briefly report inactive while handling the pause.
                        pending = Runnable { onDone(!audio.isMusicActive) }.also { handler.postDelayed(it, SETTLE_MS) }
                    }
                    elapsed >= GIVE_UP_MS -> onDone(false)
                    else -> {
                        if (!resent && elapsed >= RESEND_MS) {
                            sendPauseKey(audio)
                            resent = true
                        }
                        pending = this.also { handler.postDelayed(it, POLL_MS) }
                    }
                }
            }
        }
        pending = check.also { handler.postDelayed(it, POLL_MS) }
    }

    fun release() {
        pending?.let(handler::removeCallbacks)
        pending = null
        focusRequest?.let(audio::abandonAudioFocusRequest)
        focusRequest = null
    }

    companion object {
        private const val POLL_MS = 250L
        private const val SETTLE_MS = 1_000L
        private const val RESEND_MS = 3_000L
        private const val GIVE_UP_MS = 10_000L

        fun sendPauseKey(audio: AudioManager) {
            val t = SystemClock.uptimeMillis()
            audio.dispatchMediaKeyEvent(KeyEvent(t, t, KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_MEDIA_PAUSE, 0))
            audio.dispatchMediaKeyEvent(KeyEvent(t, t, KeyEvent.ACTION_UP, KeyEvent.KEYCODE_MEDIA_PAUSE, 0))
        }
    }
}
