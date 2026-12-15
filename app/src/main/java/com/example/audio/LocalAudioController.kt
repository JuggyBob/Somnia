package com.example.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.net.Uri
import com.example.R
import com.example.model.SoundLayer
import com.example.model.SoundType

/**
 * Manages looping MediaPlayer instances for user-selected local audio files.
 * Keeps individual layer volumes scaled by master gain/fade and reports playback
 * or permission errors gracefully without crashing the mix.
 */
class LocalAudioController(
    private val context: Context,
    private val onLayerUnavailable: (layerId: String, reasonRes: Int) -> Unit
) {
    private data class PlayerHolder(
        val uriString: String,
        val player: MediaPlayer,
        var isPrepared: Boolean = false,
        var targetVolume: Float = 0.65f,
        var currentVolume: Float = 0f
    )

    private val players = LinkedHashMap<String, PlayerHolder>()
    private var lastIsPlaying = false
    private var lastMasterGain = 1f

    @Synchronized
    fun sync(layers: List<SoundLayer>, isPlaying: Boolean, masterGain: Float) {
        lastIsPlaying = isPlaying
        lastMasterGain = masterGain

        if (players.isEmpty() && layers.none { it.type == SoundType.LOCAL_AUDIO && it.localTrack != null }) {
            return
        }

        val localLayers = layers.filter { it.type == SoundType.LOCAL_AUDIO && it.localTrack != null }
        val activeIds = localLayers.map { it.id }.toSet()

        // Release removed layers
        val toRemove = players.keys.filter { it !in activeIds }
        for (id in toRemove) {
            releaseHolder(players.remove(id))
        }

        // Create/update active local layers
        for (layer in localLayers) {
            val track = layer.localTrack ?: continue
            if (!track.isAccessible) {
                releaseHolder(players.remove(layer.id))
                continue
            }

            val existing = players[layer.id]
            if (existing != null && existing.uriString != track.uriString) {
                releaseHolder(players.remove(layer.id))
            }

            val holder = players[layer.id] ?: createPlayerHolder(layer.id, track.uriString)
            if (holder != null) {
                players[layer.id] = holder
                val effective = computeEffectiveLocalVolume(
                    layerVolume = layer.volume,
                    masterGain = masterGain,
                    isPlaying = isPlaying,
                    isMuted = layer.isMuted
                )
                holder.targetVolume = effective
                applyPlaybackState(holder, isPlaying && !layer.isMuted, effective)
            }
        }
    }

    @Synchronized
    fun updateMasterGain(masterGain: Float, isPlaying: Boolean, layers: List<SoundLayer>) {
        lastMasterGain = masterGain
        lastIsPlaying = isPlaying
        if (players.isEmpty()) return
        for (layer in layers) {
            if (layer.type != SoundType.LOCAL_AUDIO) continue
            val holder = players[layer.id] ?: continue
            val effective = computeEffectiveLocalVolume(
                layerVolume = layer.volume,
                masterGain = masterGain,
                isPlaying = isPlaying,
                isMuted = layer.isMuted
            )
            holder.targetVolume = effective
            applyPlaybackState(holder, isPlaying && !layer.isMuted, effective)
        }
    }

    private fun createPlayerHolder(layerId: String, uriString: String): PlayerHolder? {
        val player = MediaPlayer()
        val holder = PlayerHolder(uriString = uriString, player = player)
        return try {
            player.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
            )
            player.isLooping = true
            player.setOnPreparedListener { mp ->
                synchronized(this) {
                    holder.isPrepared = true
                    mp.isLooping = true
                    holder.currentVolume = holder.targetVolume
                    mp.setVolume(holder.targetVolume, holder.targetVolume)
                    if (lastIsPlaying && holder.targetVolume > 0f) {
                        runCatching { mp.start() }
                    }
                }
            }
            player.setOnErrorListener { _, _, _ ->
                synchronized(this) {
                    releaseHolder(players.remove(layerId))
                }
                onLayerUnavailable(layerId, R.string.local_audio_unsupported)
                true
            }
            player.setDataSource(context, Uri.parse(uriString))
            player.prepareAsync()
            holder
        } catch (_: Exception) {
            runCatching { player.release() }
            onLayerUnavailable(layerId, R.string.local_audio_unavailable)
            null
        }
    }

    private fun applyPlaybackState(holder: PlayerHolder, shouldPlay: Boolean, volume: Float) {
        if (!holder.isPrepared) return
        try {
            val clamped = volume.coerceIn(0f, 1f)
            if (kotlin.math.abs(clamped - holder.currentVolume) > 0.0005f) {
                holder.currentVolume = clamped
                holder.player.setVolume(clamped, clamped)
            }
            if (shouldPlay) {
                if (!holder.player.isPlaying) {
                    holder.player.start()
                }
            } else {
                if (holder.player.isPlaying) {
                    holder.player.pause()
                }
            }
        } catch (_: IllegalStateException) {
            // Ignore transient state errors during teardown
        }
    }

    private fun releaseHolder(holder: PlayerHolder?) {
        holder ?: return
        runCatching {
            if (holder.isPrepared && holder.player.isPlaying) {
                holder.player.stop()
            }
        }
        runCatching { holder.player.release() }
    }

    @Synchronized
    fun releaseAll() {
        val all = players.values.toList()
        players.clear()
        all.forEach { releaseHolder(it) }
    }
}

internal fun computeEffectiveLocalVolume(
    layerVolume: Float,
    masterGain: Float,
    isPlaying: Boolean,
    isMuted: Boolean
): Float {
    if (!isPlaying || isMuted) return 0f
    return (layerVolume.coerceIn(0f, 1f) * masterGain.coerceIn(0f, 1f)).coerceIn(0f, 1f)
}
