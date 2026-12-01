package com.example.data

import com.example.model.BinauralPreset
import com.example.model.BinauralSettings
import com.example.model.BuiltInBinauralPresets
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID

class BinauralPresetRepository(private val dao: BinauralPresetDao) {

    val builtInPresets: List<BinauralPreset> = BuiltInBinauralPresets

    val userPresetsFlow: Flow<List<BinauralPreset>> = dao.observeAll().map { entities ->
        entities.map { entity ->
            BinauralPreset(
                id = entity.id,
                name = entity.name,
                nameRes = null,
                subtitle = "",
                settings = BinauralSettings(
                    leftHz = entity.leftHz,
                    rightHz = entity.rightHz
                ).clamped(),
                isBuiltIn = false,
                createdAt = entity.createdAt
            )
        }
    }

    val allPresetsFlow: Flow<List<BinauralPreset>> = userPresetsFlow.map { userPresets ->
        builtInPresets + userPresets
    }

    suspend fun savePreset(
        name: String,
        settings: BinauralSettings,
        fallbackName: String = "Custom Beat"
    ): BinauralPreset {
        val cleanName = name.trim().ifEmpty { fallbackName }
        val clamped = settings.clamped()
        val id = "binaural_${UUID.randomUUID()}"
        val createdAt = System.currentTimeMillis()
        dao.upsert(
            BinauralPresetEntity(
                id = id,
                name = cleanName,
                leftHz = clamped.leftHz,
                rightHz = clamped.rightHz,
                createdAt = createdAt
            )
        )
        return BinauralPreset(
            id = id,
            name = cleanName,
            nameRes = null,
            subtitle = "",
            settings = clamped,
            isBuiltIn = false,
            createdAt = createdAt
        )
    }

    suspend fun deletePreset(id: String) {
        dao.deleteById(id)
    }
}
