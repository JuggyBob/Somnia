package com.example.data

import com.example.model.AmbientParameters
import com.example.model.BinauralSettings
import com.example.model.MixPreset
import com.example.model.PresetTag
import com.example.model.SoundLayer
import com.example.model.SoundType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.UUID

object BuiltInPresets {
    val all: List<MixPreset> = listOf(
        MixPreset(
            id = "builtin_midnight_rain",
            name = "Midnight Rain",
            description = "Steady rainfall layered over deep brown noise",
            isBuiltIn = true,
            tag = PresetTag.SLEEP,
            layers = listOf(
                SoundLayer(
                    id = "builtin_mr_rain",
                    type = SoundType.RAIN,
                    volume = 0.72f,
                    ambient = AmbientParameters(primary = 0.65f, secondary = 0.50f)
                ),
                SoundLayer(
                    id = "builtin_mr_brown",
                    type = SoundType.BROWN_NOISE,
                    volume = 0.42f,
                    ambient = AmbientParameters(primary = 0.50f, secondary = 0.5f)
                )
            ),
            createdAt = 1L
        ),
        MixPreset(
            id = "builtin_ocean_dusk",
            name = "Ocean Dusk",
            description = "Slow shoreline waves with soft pink noise",
            isBuiltIn = true,
            tag = PresetTag.SLEEP,
            layers = listOf(
                SoundLayer(
                    id = "builtin_od_ocean",
                    type = SoundType.OCEAN_WAVES,
                    volume = 0.75f,
                    ambient = AmbientParameters(primary = 0.52f, secondary = 0.46f)
                ),
                SoundLayer(
                    id = "builtin_od_pink",
                    type = SoundType.PINK_NOISE,
                    volume = 0.30f,
                    ambient = AmbientParameters(primary = 0.58f, secondary = 0.5f)
                )
            ),
            createdAt = 2L
        ),
        MixPreset(
            id = "builtin_warm_hearth",
            name = "Warm Hearth",
            description = "Gentle hearth fire paired with distant wind",
            isBuiltIn = true,
            tag = PresetTag.RELAX,
            layers = listOf(
                SoundLayer(
                    id = "builtin_wh_fire",
                    type = SoundType.FIRE,
                    volume = 0.74f,
                    ambient = AmbientParameters(primary = 0.50f, secondary = 0.68f)
                ),
                SoundLayer(
                    id = "builtin_wh_wind",
                    type = SoundType.WIND,
                    volume = 0.34f,
                    ambient = AmbientParameters(primary = 0.38f, secondary = 0.62f)
                )
            ),
            createdAt = 3L
        ),
        MixPreset(
            id = "builtin_calm_drift",
            name = "Calm Binaural Drift",
            description = "Soft pink noise and 5.5 Hz theta binaural tone",
            isBuiltIn = true,
            tag = PresetTag.SLEEP,
            layers = listOf(
                SoundLayer(
                    id = "builtin_cd_pink",
                    type = SoundType.PINK_NOISE,
                    volume = 0.48f,
                    ambient = AmbientParameters(primary = 0.56f, secondary = 0.5f)
                ),
                SoundLayer(
                    id = "builtin_cd_binaural",
                    type = SoundType.BINAURAL_BEATS,
                    volume = 0.36f,
                    binaural = BinauralSettings(leftHz = 180f, rightHz = 185.5f)
                )
            ),
            createdAt = 4L
        ),
        MixPreset(
            id = "builtin_quiet_focus",
            name = "Quiet Focus",
            description = "Brown noise with subtle 14 Hz binaural tone",
            isBuiltIn = true,
            tag = PresetTag.STUDY,
            layers = listOf(
                SoundLayer(
                    id = "builtin_qf_brown",
                    type = SoundType.BROWN_NOISE,
                    volume = 0.55f,
                    ambient = AmbientParameters(primary = 0.62f, secondary = 0.5f)
                ),
                SoundLayer(
                    id = "builtin_qf_binaural",
                    type = SoundType.BINAURAL_BEATS,
                    volume = 0.30f,
                    binaural = BinauralSettings(leftHz = 240f, rightHz = 254f)
                )
            ),
            createdAt = 5L
        )
    )
}

class PresetRepository(private val presetDao: PresetDao) {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val _deletedPresetIds = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val deletedPresetIds: SharedFlow<String> = _deletedPresetIds.asSharedFlow()

    val builtInPresets: List<MixPreset> = BuiltInPresets.all

    val userPresetsFlow: Flow<List<MixPreset>> = presetDao.observeAll().map { entities ->
        entities.map { entity ->
            val layers = runCatching { json.decodeFromString<List<SoundLayer>>(entity.layersJson) }
                .getOrDefault(emptyList())
            val tag = PresetTag.entries.firstOrNull { it.name == entity.tag } ?: PresetTag.GENERAL
            MixPreset(
                id = entity.id,
                name = entity.name,
                description = entity.description,
                isBuiltIn = false,
                layers = layers,
                createdAt = entity.createdAt,
                tag = tag,
                isPinned = entity.isPinned
            )
        }
    }

    suspend fun findPresetById(id: String): MixPreset? {
        builtInPresets.firstOrNull { it.id == id }?.let { return it }
        return userPresetsFlow.first().firstOrNull { it.id == id }
    }

    suspend fun savePreset(
        name: String,
        layers: List<SoundLayer>,
        fallbackName: String = "Custom Mix",
        tag: PresetTag = PresetTag.GENERAL,
        isPinned: Boolean = false
    ): MixPreset {
        val cleanName = name.trim().ifEmpty { fallbackName }
        val id = "user_${UUID.randomUUID()}"
        val cleanLayers = layers.map { it.copy(id = UUID.randomUUID().toString()) }
        val summary = if (cleanLayers.isEmpty()) {
            ""
        } else {
            cleanLayers.joinToString(" · ") { it.name }
        }
        val entity = PresetEntity(
            id = id,
            name = cleanName,
            description = summary,
            layersJson = json.encodeToString(cleanLayers),
            createdAt = System.currentTimeMillis(),
            tag = tag.name,
            isPinned = isPinned
        )
        presetDao.upsert(entity)
        return MixPreset(
            id = id,
            name = cleanName,
            description = summary,
            isBuiltIn = false,
            layers = cleanLayers,
            createdAt = entity.createdAt,
            tag = tag,
            isPinned = isPinned
        )
    }

    suspend fun renamePreset(id: String, newName: String) {
        val trimmed = newName.trim()
        if (trimmed.isNotEmpty()) {
            presetDao.rename(id, trimmed)
        }
    }

    suspend fun updatePresetTag(id: String, tag: PresetTag) {
        presetDao.updateTag(id, tag.name)
    }

    suspend fun setUserPresetPinned(id: String, isPinned: Boolean) {
        presetDao.updatePinned(id, isPinned)
    }

    suspend fun deletePreset(id: String) {
        presetDao.deleteById(id)
        _deletedPresetIds.emit(id)
    }
}
