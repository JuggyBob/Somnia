package com.example.audio

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Build

internal data class AudioFocusDecision(
    val ducked: Boolean = false,
    val shouldPause: Boolean = false,
    val isTransientPause: Boolean = false,
    val shouldResume: Boolean = false
)

internal class AudioFocusTracker {
    var pausedByTransientFocusLoss: Boolean = false
        private set
    var hasAudioFocus: Boolean = false
        private set

    fun onFocusRequested(granted: Boolean) {
        hasAudioFocus = granted
        pausedByTransientFocusLoss = false
    }

    fun onFocusAbandoned(): Boolean {
        pausedByTransientFocusLoss = false
        val hadFocus = hasAudioFocus
        hasAudioFocus = false
        return hadFocus
    }

    fun onFocusChange(focusChange: Int): AudioFocusDecision = when (focusChange) {
        AudioManager.AUDIOFOCUS_LOSS -> {
            pausedByTransientFocusLoss = false
            hasAudioFocus = false
            AudioFocusDecision(
                ducked = false,
                shouldPause = true,
                isTransientPause = false,
                shouldResume = false
            )
        }

        AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
            pausedByTransientFocusLoss = true
            AudioFocusDecision(
                ducked = false,
                shouldPause = true,
                isTransientPause = true,
                shouldResume = false
            )
        }

        AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
            AudioFocusDecision(
                ducked = true,
                shouldPause = false,
                isTransientPause = false,
                shouldResume = false
            )
        }

        AudioManager.AUDIOFOCUS_GAIN -> {
            val shouldResume = pausedByTransientFocusLoss
            pausedByTransientFocusLoss = false
            hasAudioFocus = true
            AudioFocusDecision(
                ducked = false,
                shouldPause = false,
                isTransientPause = false,
                shouldResume = shouldResume
            )
        }

        else -> AudioFocusDecision()
    }
}

/**
 * Handles Android audio focus requests, transient ducking, and noisy output
 * (headphone disconnect) broadcasts.
 */
class AudioSessionCoordinator(
    private val context: Context,
    private val onFocusLostPause: (isTransient: Boolean) -> Unit,
    private val onFocusRegainedResume: () -> Unit,
    private val onDuckChanged: (ducked: Boolean) -> Unit,
    private val onHeadphonesDisconnected: () -> Unit
) {
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val focusTracker = AudioFocusTracker()
    private var noisyReceiverRegistered = false

    private val focusChangeListener = AudioManager.OnAudioFocusChangeListener { focusChange ->
        val decision = focusTracker.onFocusChange(focusChange)
        onDuckChanged(decision.ducked)
        when {
            decision.shouldPause -> {
                if (!decision.isTransientPause) {
                    unregisterNoisyReceiver()
                    abandonSystemFocus()
                }
                onFocusLostPause(decision.isTransientPause)
            }

            decision.shouldResume -> {
                onFocusRegainedResume()
            }
        }
    }

    private val focusRequest: AudioFocusRequest? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                .setAcceptsDelayedFocusGain(true)
                .setOnAudioFocusChangeListener(focusChangeListener)
                .build()
        } else {
            null
        }

    private val noisyReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            if (intent?.action == AudioManager.ACTION_AUDIO_BECOMING_NOISY) {
                onHeadphonesDisconnected()
            }
        }
    }

    fun requestFocusAndRegisterNoisy(): Boolean {
        val result = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && focusRequest != null) {
            audioManager.requestAudioFocus(focusRequest)
        } else {
            @Suppress("DEPRECATION")
            audioManager.requestAudioFocus(
                focusChangeListener,
                AudioManager.STREAM_MUSIC,
                AudioManager.AUDIOFOCUS_GAIN
            )
        }
        val granted = result == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        focusTracker.onFocusRequested(granted)
        if (granted) {
            registerNoisyReceiver()
        }
        return granted
    }

    fun abandonFocusAndUnregisterNoisy() {
        unregisterNoisyReceiver()
        onDuckChanged(false)
        val hadFocus = focusTracker.onFocusAbandoned()
        if (!hadFocus) return
        abandonSystemFocus()
    }

    private fun abandonSystemFocus() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && focusRequest != null) {
            audioManager.abandonAudioFocusRequest(focusRequest)
        } else {
            @Suppress("DEPRECATION")
            audioManager.abandonAudioFocus(focusChangeListener)
        }
    }

    private fun registerNoisyReceiver() {
        if (noisyReceiverRegistered) return
        val filter = IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.registerReceiver(noisyReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            context.registerReceiver(noisyReceiver, filter)
        }
        noisyReceiverRegistered = true
    }

    private fun unregisterNoisyReceiver() {
        if (!noisyReceiverRegistered) return
        runCatching { context.unregisterReceiver(noisyReceiver) }
        noisyReceiverRegistered = false
    }
}
