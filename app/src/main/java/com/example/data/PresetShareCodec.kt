package com.example.data

import com.example.model.AmbientParameters
import com.example.model.BinauralPreset
import com.example.model.BinauralSettings
import com.example.model.MixPreset
import com.example.model.PresetTag
import com.example.model.SoundLayer
import com.example.model.SoundType
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class ExportedMixLayer(
    val type: String,
    val volume: Float = 0.65f,
    val isMuted: Boolean = false,
    val binaural: BinauralSettings = BinauralSettings(),
    val ambient: AmbientParameters = AmbientParameters()
)

@Serializable
data class ExportedMixPreset(
    val name: String,
    val tag: String = PresetTag.GENERAL.name,
    val isPinned: Boolean = false,
    val layers: List<ExportedMixLayer> = emptyList()
)

@Serializable
data class ExportedBinauralPreset(
    val name: String,
    val leftHz: Float,
    val rightHz: Float
)

@Serializable
data class SomniaPresetBackup(
    val format: String = FORMAT_ID,
    val version: Int = 1,
    val mixPresets: List<ExportedMixPreset> = emptyList(),
    val binauralPresets: List<ExportedBinauralPreset> = emptyList()
) {
    companion object {
        const val FORMAT_ID = "somnia-presets-v1"
    }
}

data class DecodedPresetImport(
    val mixPresets: List<ExportedMixPreset>,
    val binauralPresets: List<ExportedBinauralPreset>
)

object PresetShareCodec {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = true
    }

    fun encodeBackup(
        mixPresets: List<MixPreset>,
        binauralPresets: List<BinauralPreset> = emptyList()
    ): String {
        val exportedMixes = mixPresets.mapNotNull { preset ->
            val layers = preset.layers
                .filter { it.type != SoundType.LOCAL_AUDIO }
                .map { layer ->
                    ExportedMixLayer(
                        type = layer.type.name,
                        volume = layer.volume.coerceIn(0f, 1f),
                        isMuted = layer.isMuted,
                        binaural = layer.binaural.clamped(),
                        ambient = AmbientParameters(
                            primary = layer.ambient.primary.coerceIn(0f, 1f),
                            secondary = layer.ambient.secondary.coerceIn(0f, 1f)
                        )
                    )
                }
            if (layers.isEmpty()) null else ExportedMixPreset(
                name = preset.name,
                tag = preset.tag.name,
                isPinned = preset.isPinned,
                layers = layers
            )
        }
        val exportedBinaurals = binauralPresets
            .filterNot { it.isBuiltIn }
            .map {
                val clamped = it.settings.clamped()
                ExportedBinauralPreset(
                    name = it.name,
                    leftHz = clamped.leftHz,
                    rightHz = clamped.rightHz
                )
            }
        return json.encodeToString(
            SomniaPresetBackup(
                mixPresets = exportedMixes,
                binauralPresets = exportedBinaurals
            )
        )
    }

    fun decodeBackup(rawJson: String): Result<DecodedPresetImport> {
        val trimmed = rawJson.trim()
        if (trimmed.isEmpty()) {
            return Result.failure(IllegalArgumentException("Empty backup text"))
        }
        return runCatching {
            val backup = json.decodeFromString<SomniaPresetBackup>(trimmed)
            if (backup.format != SomniaPresetBackup.FORMAT_ID) {
                throw IllegalArgumentException("Unrecognized preset backup format")
            }
            val validMixes = backup.mixPresets.filter { preset ->
                preset.name.isNotBlank() && preset.layers.any { resolveSoundType(it.type) != null }
            }
            val validBinaurals = backup.binauralPresets.filter { it.name.isNotBlank() }
            if (validMixes.isEmpty() && validBinaurals.isEmpty()) {
                throw IllegalArgumentException("No valid presets in backup")
            }
            DecodedPresetImport(
                mixPresets = validMixes,
                binauralPresets = validBinaurals
            )
        }
    }

    fun toSoundLayers(exported: ExportedMixPreset): List<SoundLayer> {
        return exported.layers.mapNotNull { spec ->
            val type = resolveSoundType(spec.type) ?: return@mapNotNull null
            SoundLayer(
                type = type,
                name = type.defaultName,
                volume = spec.volume.coerceIn(0f, 1f),
                isMuted = spec.isMuted,
                binaural = spec.binaural.clamped(),
                ambient = AmbientParameters(
                    primary = spec.ambient.primary.coerceIn(0f, 1f),
                    secondary = spec.ambient.secondary.coerceIn(0f, 1f)
                )
            )
        }
    }

    fun resolveTag(rawTag: String): PresetTag =
        PresetTag.entries.firstOrNull { it.name.equals(rawTag, ignoreCase = true) } ?: PresetTag.GENERAL

    private fun resolveSoundType(name: String): SoundType? =
        SoundType.entries.firstOrNull { it.name == name && it != SoundType.LOCAL_AUDIO }
}
