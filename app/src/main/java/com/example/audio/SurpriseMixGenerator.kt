package com.example.audio

import com.example.model.AmbientParameters
import com.example.model.BinauralSettings
import com.example.model.BuiltInBinauralPresets
import com.example.model.SoundLayer
import com.example.model.SoundType
import com.example.model.defaultAmbientParameters
import java.util.UUID
import kotlin.random.Random

/**
 * Generates balanced, non-clashing 2- to 3-layer soundscape combinations
 * so "Surprise me" mixes sound cohesive right out of the box.
 */
object SurpriseMixGenerator {

    private val primaryBeds = listOf(
        SoundType.RAIN,
        SoundType.LIGHT_RAIN,
        SoundType.RAIN_ON_ROOF,
        SoundType.RAIN_ON_TENT,
        SoundType.HEAVY_DOWNPOUR,
        SoundType.THUNDERSTORM,
        SoundType.OCEAN_WAVES,
        SoundType.FLOWING_STREAM,
        SoundType.WATERFALL,
        SoundType.UNDERWATER,
        SoundType.WIND,
        SoundType.BLIZZARD_WIND,
        SoundType.MOUNTAIN_BREEZE,
        SoundType.FOREST_MORNING,
        SoundType.FIRE,
        SoundType.CAMPFIRE_NIGHT,
        SoundType.PELLET_STOVE,
        SoundType.TRAIN_CABIN,
        SoundType.SUBWAY_HUM,
        SoundType.CAR_IN_RAIN,
        SoundType.AIRPLANE_CABIN,
        SoundType.SPACESHIP_HUM,
        SoundType.SAILING_BOAT,
        SoundType.COFFEE_SHOP,
        SoundType.RAIN_ON_LEAVES,
        SoundType.RAIN_ON_WINDOW,
        SoundType.MISTY_WATERFALL,
        SoundType.GLACIER_STREAM,
        SoundType.GENTLE_SURF,
        SoundType.NIGHT_FOREST,
        SoundType.DESERT_WIND,
        SoundType.CEDAR_GROVE,
        SoundType.SNOWFALL_NIGHT,
        SoundType.BOX_FAN,
        SoundType.AIR_PURIFIER,
        SoundType.SOFT_HUMIDIFIER,
        SoundType.SLEEPER_TRAIN,
        SoundType.DISTANT_HARBOR,
        SoundType.LIBRARY_QUIET
    )

    private val complementaryTextures = listOf(
        SoundType.PINK_NOISE,
        SoundType.BROWN_NOISE,
        SoundType.GREEN_NOISE,
        SoundType.GRAY_NOISE,
        SoundType.PULSED_PINK_NOISE,
        SoundType.DEEP_BROWN_RUMBLE,
        SoundType.SOFT_VELVET_NOISE,
        SoundType.WARM_AMBER_NOISE,
        SoundType.SLEEP_FAN_NOISE,
        SoundType.NIGHT_AMBIENCE,
        SoundType.EVENING_MEADOW,
        SoundType.RUSTLING_LEAVES,
        SoundType.POND_FROGS,
        SoundType.SUMMER_CICADAS,
        SoundType.DISTANT_THUNDER,
        SoundType.CAVE_DRIPPING,
        SoundType.CLOCK_TICK,
        SoundType.FAN_HUM,
        SoundType.WASHING_MACHINE,
        SoundType.CAT_PURRING,
        SoundType.VINYL_CRACKLE,
        SoundType.STEAM_RADIATOR
    )

    private val subtleAccents = listOf(
        SoundType.SINGING_BOWL,
        SoundType.WIND_CHIMES,
        SoundType.WARM_DRONE_PAD,
        SoundType.GLASS_HARP,
        SoundType.SOFT_FLUTE_DRONE,
        SoundType.TEMPLE_BELLS,
        SoundType.HEARTBEAT,
        SoundType.WOMB_AMBIENCE,
        SoundType.DELTA_ISOCHRONIC,
        SoundType.THETA_ISOCHRONIC,
        SoundType.SCHUMANN_RESONANCE,
        SoundType.BREATH_WAVE_PACER,
        SoundType.CELLO_DRONE,
        SoundType.TANPURA_DRONE,
        SoundType.LOW_OM_HUM,
        SoundType.SOLFEGGIO_DRIFT,
        SoundType.BINAURAL_BEATS
    )

    private fun collisionGroup(type: SoundType): String = when (type) {
        SoundType.RAIN, SoundType.LIGHT_RAIN, SoundType.RAIN_ON_ROOF,
        SoundType.RAIN_ON_TENT, SoundType.HEAVY_DOWNPOUR, SoundType.CAR_IN_RAIN,
        SoundType.THUNDERSTORM, SoundType.RAIN_ON_LEAVES, SoundType.RAIN_ON_WINDOW -> "rain"
        SoundType.WIND, SoundType.BLIZZARD_WIND, SoundType.MOUNTAIN_BREEZE,
        SoundType.DESERT_WIND, SoundType.CEDAR_GROVE, SoundType.SNOWFALL_NIGHT -> "wind"
        SoundType.FLOWING_STREAM, SoundType.WATERFALL, SoundType.OCEAN_WAVES,
        SoundType.UNDERWATER, SoundType.SAILING_BOAT, SoundType.MISTY_WATERFALL,
        SoundType.GLACIER_STREAM, SoundType.GENTLE_SURF, SoundType.DISTANT_HARBOR -> "water"
        SoundType.WHITE_NOISE, SoundType.PINK_NOISE, SoundType.BROWN_NOISE,
        SoundType.BLUE_NOISE, SoundType.VIOLET_NOISE, SoundType.GRAY_NOISE,
        SoundType.GREEN_NOISE, SoundType.PULSED_PINK_NOISE, SoundType.DEEP_BROWN_RUMBLE,
        SoundType.SOFT_VELVET_NOISE, SoundType.WARM_AMBER_NOISE, SoundType.SLEEP_FAN_NOISE -> "noise"
        SoundType.FAN_HUM, SoundType.WASHING_MACHINE, SoundType.TRAIN_CABIN,
        SoundType.SUBWAY_HUM, SoundType.AIRPLANE_CABIN, SoundType.SPACESHIP_HUM,
        SoundType.STEAM_RADIATOR, SoundType.BOX_FAN, SoundType.AIR_PURIFIER,
        SoundType.SOFT_HUMIDIFIER, SoundType.SLEEPER_TRAIN -> "cabin"
        SoundType.FIRE, SoundType.PELLET_STOVE, SoundType.CAMPFIRE_NIGHT -> "hearth"
        SoundType.HEARTBEAT, SoundType.WOMB_AMBIENCE -> "pulse"
        SoundType.DELTA_ISOCHRONIC, SoundType.THETA_ISOCHRONIC, SoundType.BINAURAL_BEATS -> "entrain"
        SoundType.NIGHT_AMBIENCE, SoundType.EVENING_MEADOW -> "meadow"
        else -> type.name
    }

    fun generate(
        avoidSameTypes: Set<SoundType> = emptySet(),
        random: Random = Random.Default
    ): List<SoundLayer> {
        repeat(16) { attempt ->
            val selected = pickTypes(random)
            if (attempt == 15 || selected.toSet() != avoidSameTypes) {
                return buildLayers(selected, random)
            }
        }
        return buildLayers(pickTypes(random), random)
    }

    private fun pickTypes(random: Random): List<SoundType> {
        val bed = primaryBeds[random.nextInt(primaryBeds.size)]
        val usedGroups = mutableSetOf(collisionGroup(bed))

        val textureCandidates = complementaryTextures.filter { candidate ->
            candidate != bed && collisionGroup(candidate) !in usedGroups
        }
        val texture = textureCandidates[random.nextInt(textureCandidates.size)]
        usedGroups += collisionGroup(texture)

        val result = mutableListOf(bed, texture)
        if (random.nextFloat() < 0.65f) {
            val accentCandidates = subtleAccents.filter { candidate ->
                candidate != bed && candidate != texture && collisionGroup(candidate) !in usedGroups
            }
            if (accentCandidates.isNotEmpty()) {
                result += accentCandidates[random.nextInt(accentCandidates.size)]
            }
        }
        return result
    }

    private fun buildLayers(types: List<SoundType>, random: Random): List<SoundLayer> {
        val baseSteps = listOf(0.55f, 0.60f, 0.65f, 0.70f)
        val textureSteps = listOf(0.30f, 0.35f, 0.40f, 0.45f)
        val accentSteps = listOf(0.25f, 0.30f, 0.35f)

        return types.mapIndexed { index, type ->
            val volume = when (index) {
                0 -> baseSteps[random.nextInt(baseSteps.size)]
                1 -> textureSteps[random.nextInt(textureSteps.size)]
                else -> accentSteps[random.nextInt(accentSteps.size)]
            }
            val defaults = defaultAmbientParameters(type)
            val ambient = AmbientParameters(
                primary = (defaults.primary + (random.nextFloat() - 0.5f) * 0.24f).coerceIn(0.25f, 0.80f),
                secondary = (defaults.secondary + (random.nextFloat() - 0.5f) * 0.24f).coerceIn(0.25f, 0.80f)
            )
            val binaural = if (type == SoundType.BINAURAL_BEATS) {
                BuiltInBinauralPresets[random.nextInt(BuiltInBinauralPresets.size)].settings
            } else {
                BinauralSettings()
            }
            SoundLayer(
                id = UUID.randomUUID().toString(),
                type = type,
                name = type.defaultName,
                volume = volume,
                ambient = ambient,
                binaural = binaural
            )
        }
    }
}
