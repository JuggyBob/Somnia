package com.example.model

import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.example.R
import kotlinx.serialization.Serializable
import java.util.UUID
import kotlin.math.abs

@Serializable
enum class SoundCategory {
    NOISE,
    NATURE,
    COZY_AND_TRAVEL,
    MEDITATIVE,
    TONE,
    LOCAL
}

@Serializable
enum class SoundType(
    val category: SoundCategory,
    val defaultName: String,
    val shortDescription: String,
    @param:StringRes val titleRes: Int,
    @param:StringRes val descriptionRes: Int
) {
    // Color Noises (preserve existing enum names for saved preset compatibility)
    WHITE_NOISE(
        category = SoundCategory.NOISE,
        defaultName = "White Noise",
        shortDescription = "Even energy across frequencies for bright, steady masking",
        titleRes = R.string.sound_white_noise_name,
        descriptionRes = R.string.sound_white_noise_desc
    ),
    PINK_NOISE(
        category = SoundCategory.NOISE,
        defaultName = "Pink Noise",
        shortDescription = "Balanced, softer tone with gentle high-frequency roll-off",
        titleRes = R.string.sound_pink_noise_name,
        descriptionRes = R.string.sound_pink_noise_desc
    ),
    BROWN_NOISE(
        category = SoundCategory.NOISE,
        defaultName = "Brown Noise",
        shortDescription = "Deep, warm low-frequency rumble with muted highs",
        titleRes = R.string.sound_brown_noise_name,
        descriptionRes = R.string.sound_brown_noise_desc
    ),
    BLUE_NOISE(
        category = SoundCategory.NOISE,
        defaultName = "Blue Noise",
        shortDescription = "Crisp, airy texture leaning toward higher frequencies",
        titleRes = R.string.sound_blue_noise_name,
        descriptionRes = R.string.sound_blue_noise_desc
    ),
    VIOLET_NOISE(
        category = SoundCategory.NOISE,
        defaultName = "Violet Noise",
        shortDescription = "Bright, fine-grained hiss focused on upper treble frequencies",
        titleRes = R.string.sound_violet_noise_name,
        descriptionRes = R.string.sound_violet_noise_desc
    ),
    GRAY_NOISE(
        category = SoundCategory.NOISE,
        defaultName = "Gray Noise",
        shortDescription = "Even-loudness curve with warm lows and softened mid-range",
        titleRes = R.string.sound_gray_noise_name,
        descriptionRes = R.string.sound_gray_noise_desc
    ),
    GREEN_NOISE(
        category = SoundCategory.NOISE,
        defaultName = "Green Noise",
        shortDescription = "Approximate ambient mid-band texture centered around natural tones",
        titleRes = R.string.sound_green_noise_name,
        descriptionRes = R.string.sound_green_noise_desc
    ),

    // Nature & Weather Sounds (preserve existing enum names)
    RAIN(
        category = SoundCategory.NATURE,
        defaultName = "Steady Rain",
        shortDescription = "Continuous rainfall with gentle surface texture",
        titleRes = R.string.sound_rain_name,
        descriptionRes = R.string.sound_rain_desc
    ),
    LIGHT_RAIN(
        category = SoundCategory.NATURE,
        defaultName = "Light Rain",
        shortDescription = "Soft drizzle with occasional distinct water droplets",
        titleRes = R.string.sound_light_rain_name,
        descriptionRes = R.string.sound_light_rain_desc
    ),
    RAIN_ON_ROOF(
        category = SoundCategory.NATURE,
        defaultName = "Rain on Roof",
        shortDescription = "Muffled rainfall pattering softly against an overhead roof",
        titleRes = R.string.sound_rain_on_roof_name,
        descriptionRes = R.string.sound_rain_on_roof_desc
    ),
    HEAVY_DOWNPOUR(
        category = SoundCategory.NATURE,
        defaultName = "Heavy Downpour",
        shortDescription = "Dense, full-bodied rainfall wash for deep sound masking",
        titleRes = R.string.sound_heavy_downpour_name,
        descriptionRes = R.string.sound_heavy_downpour_desc
    ),
    DISTANT_THUNDER(
        category = SoundCategory.NATURE,
        defaultName = "Distant Thunder",
        shortDescription = "Soft rain bed with low rolling rumbles in the distance",
        titleRes = R.string.sound_distant_thunder_name,
        descriptionRes = R.string.sound_distant_thunder_desc
    ),
    OCEAN_WAVES(
        category = SoundCategory.NATURE,
        defaultName = "Ocean Waves",
        shortDescription = "Rolling shoreline swells and receding surf",
        titleRes = R.string.sound_ocean_waves_name,
        descriptionRes = R.string.sound_ocean_waves_desc
    ),
    FLOWING_STREAM(
        category = SoundCategory.NATURE,
        defaultName = "Flowing Stream",
        shortDescription = "Gentle brook with soft bubbling water ripples",
        titleRes = R.string.sound_flowing_stream_name,
        descriptionRes = R.string.sound_flowing_stream_desc
    ),
    WATERFALL(
        category = SoundCategory.NATURE,
        defaultName = "Waterfall",
        shortDescription = "Continuous foaming cascade with airy mist shimmer",
        titleRes = R.string.sound_waterfall_name,
        descriptionRes = R.string.sound_waterfall_desc
    ),
    WIND(
        category = SoundCategory.NATURE,
        defaultName = "Wind Through Trees",
        shortDescription = "Soft moving breeze with gradual passing gusts",
        titleRes = R.string.sound_wind_name,
        descriptionRes = R.string.sound_wind_desc
    ),
    BLIZZARD_WIND(
        category = SoundCategory.NATURE,
        defaultName = "Blizzard Wind",
        shortDescription = "Sweeping winter gusts layered over crisp sleet hiss",
        titleRes = R.string.sound_blizzard_wind_name,
        descriptionRes = R.string.sound_blizzard_wind_desc
    ),
    RUSTLING_LEAVES(
        category = SoundCategory.NATURE,
        defaultName = "Rustling Leaves",
        shortDescription = "Airy canopy foliage rustling gently in light wind",
        titleRes = R.string.sound_rustling_leaves_name,
        descriptionRes = R.string.sound_rustling_leaves_desc
    ),
    NIGHT_AMBIENCE(
        category = SoundCategory.NATURE,
        defaultName = "Night Ambience",
        shortDescription = "Quiet night air with soft, distant cricket chirps",
        titleRes = R.string.sound_night_ambience_name,
        descriptionRes = R.string.sound_night_ambience_desc
    ),
    POND_FROGS(
        category = SoundCategory.NATURE,
        defaultName = "Pond Frogs",
        shortDescription = "Soft low frog calls over calm nighttime water",
        titleRes = R.string.sound_pond_frogs_name,
        descriptionRes = R.string.sound_pond_frogs_desc
    ),
    SUMMER_CICADAS(
        category = SoundCategory.NATURE,
        defaultName = "Summer Cicadas",
        shortDescription = "Warm, shimmering evening chorus with gentle pulsing waves",
        titleRes = R.string.sound_summer_cicadas_name,
        descriptionRes = R.string.sound_summer_cicadas_desc
    ),

    // Cozy, Home & Travel Sounds (preserve existing enum names)
    FIRE(
        category = SoundCategory.COZY_AND_TRAVEL,
        defaultName = "Fireplace",
        shortDescription = "Warm hearth rumble with occasional ember crackles",
        titleRes = R.string.sound_fire_name,
        descriptionRes = R.string.sound_fire_desc
    ),
    PELLET_STOVE(
        category = SoundCategory.COZY_AND_TRAVEL,
        defaultName = "Pellet Stove",
        shortDescription = "Cozy stove warmth with periodic blower hum and dropping pellets",
        titleRes = R.string.sound_pellet_stove_name,
        descriptionRes = R.string.sound_pellet_stove_desc
    ),
    FAN_HUM(
        category = SoundCategory.COZY_AND_TRAVEL,
        defaultName = "Fan Hum",
        shortDescription = "Smooth, steady airflow and subtle motor drone",
        titleRes = R.string.sound_fan_hum_name,
        descriptionRes = R.string.sound_fan_hum_desc
    ),
    WASHING_MACHINE(
        category = SoundCategory.COZY_AND_TRAVEL,
        defaultName = "Washing Machine",
        shortDescription = "Steady low tumbling rhythm and warm drum drone",
        titleRes = R.string.sound_washing_machine_name,
        descriptionRes = R.string.sound_washing_machine_desc
    ),
    CLOCK_TICK(
        category = SoundCategory.COZY_AND_TRAVEL,
        defaultName = "Clock Tick",
        shortDescription = "Soft, unhurried wooden pendulum tick-tock",
        titleRes = R.string.sound_clock_tick_name,
        descriptionRes = R.string.sound_clock_tick_desc
    ),
    HEARTBEAT(
        category = SoundCategory.COZY_AND_TRAVEL,
        defaultName = "Heartbeat",
        shortDescription = "Deep, slow resting lub-dub pulse",
        titleRes = R.string.sound_heartbeat_name,
        descriptionRes = R.string.sound_heartbeat_desc
    ),
    TRAIN_CABIN(
        category = SoundCategory.COZY_AND_TRAVEL,
        defaultName = "Train Cabin",
        shortDescription = "Low interior cabin hum with gentle periodic rail rhythm",
        titleRes = R.string.sound_train_cabin_name,
        descriptionRes = R.string.sound_train_cabin_desc
    ),
    AIRPLANE_CABIN(
        category = SoundCategory.COZY_AND_TRAVEL,
        defaultName = "Airplane Cabin",
        shortDescription = "Pressurized cabin rumble paired with smooth overhead airflow",
        titleRes = R.string.sound_airplane_cabin_name,
        descriptionRes = R.string.sound_airplane_cabin_desc
    ),
    CAR_IN_RAIN(
        category = SoundCategory.COZY_AND_TRAVEL,
        defaultName = "Car in Rain",
        shortDescription = "Muffled highway hum with gentle rain on the windshield",
        titleRes = R.string.sound_car_in_rain_name,
        descriptionRes = R.string.sound_car_in_rain_desc
    ),
    SPACESHIP_HUM(
        category = SoundCategory.COZY_AND_TRAVEL,
        defaultName = "Spaceship Hum",
        shortDescription = "Deep sub-bass vessel drone with subtle harmonic shimmer",
        titleRes = R.string.sound_spaceship_hum_name,
        descriptionRes = R.string.sound_spaceship_hum_desc
    ),

    // Meditative & Harmonic Soundscapes
    SINGING_BOWL(
        category = SoundCategory.MEDITATIVE,
        defaultName = "Singing Bowl",
        shortDescription = "Slow resonant metallic bowl overtones with long decay",
        titleRes = R.string.sound_singing_bowl_name,
        descriptionRes = R.string.sound_singing_bowl_desc
    ),
    WIND_CHIMES(
        category = SoundCategory.MEDITATIVE,
        defaultName = "Wind Chimes",
        shortDescription = "Sparse pentatonic metallic chimes drifting in soft air",
        titleRes = R.string.sound_wind_chimes_name,
        descriptionRes = R.string.sound_wind_chimes_desc
    ),
    WARM_DRONE_PAD(
        category = SoundCategory.MEDITATIVE,
        defaultName = "Warm Drone Pad",
        shortDescription = "Slow-breathing harmonic chord bed for deep calm",
        titleRes = R.string.sound_warm_drone_pad_name,
        descriptionRes = R.string.sound_warm_drone_pad_desc
    ),

    // Tones & Local Audio
    BINAURAL_BEATS(
        category = SoundCategory.TONE,
        defaultName = "Binaural Beats",
        shortDescription = "Dual stereo sine tones designed for headphones",
        titleRes = R.string.sound_binaural_beats_name,
        descriptionRes = R.string.sound_binaural_beats_desc
    ),
    LOCAL_AUDIO(
        category = SoundCategory.LOCAL,
        defaultName = "Local Audio",
        shortDescription = "Play and mix an audio file from your device",
        titleRes = R.string.sound_local_audio_name,
        descriptionRes = R.string.sound_local_audio_desc
    )
}

@Composable
fun SoundType.localizedName(): String = stringResource(titleRes)

@Composable
fun SoundType.localizedDescription(): String = stringResource(descriptionRes)

@Serializable
data class BinauralSettings(
    val leftHz: Float = 200f,
    val rightHz: Float = 206f
) {
    val beatHz: Float
        get() = abs(rightHz - leftHz)

    fun clamped(): BinauralSettings = copy(
        leftHz = leftHz.coerceIn(MIN_FREQUENCY_HZ, MAX_FREQUENCY_HZ),
        rightHz = rightHz.coerceIn(MIN_FREQUENCY_HZ, MAX_FREQUENCY_HZ)
    )

    companion object {
        const val MIN_FREQUENCY_HZ = 40f
        const val MAX_FREQUENCY_HZ = 600f
        const val MIN_BEAT_HZ = 0.5f
        const val MAX_BEAT_HZ = 40f
    }
}

@Serializable
data class BinauralPreset(
    val id: String,
    val name: String,
    @param:StringRes val nameRes: Int? = null,
    val subtitle: String = "",
    val settings: BinauralSettings,
    val isBuiltIn: Boolean = false,
    val createdAt: Long = 0L
)

@Composable
fun BinauralPreset.localizedName(): String =
    nameRes?.let { stringResource(it) } ?: name

val BuiltInBinauralPresets = listOf(
    BinauralPreset(
        id = "delta",
        name = "Deep Rest",
        nameRes = R.string.binaural_preset_deep_rest,
        subtitle = "2.5 Hz difference · 160 / 162.5 Hz",
        settings = BinauralSettings(leftHz = 160f, rightHz = 162.5f),
        isBuiltIn = true
    ),
    BinauralPreset(
        id = "theta",
        name = "Calm Drift",
        nameRes = R.string.binaural_preset_calm_drift,
        subtitle = "5.5 Hz difference · 180 / 185.5 Hz",
        settings = BinauralSettings(leftHz = 180f, rightHz = 185.5f),
        isBuiltIn = true
    ),
    BinauralPreset(
        id = "alpha",
        name = "Soft Stillness",
        nameRes = R.string.binaural_preset_soft_stillness,
        subtitle = "10 Hz difference · 200 / 210 Hz",
        settings = BinauralSettings(leftHz = 200f, rightHz = 210f),
        isBuiltIn = true
    ),
    BinauralPreset(
        id = "beta",
        name = "Quiet Focus",
        nameRes = R.string.binaural_preset_quiet_focus,
        subtitle = "14 Hz difference · 240 / 254 Hz",
        settings = BinauralSettings(leftHz = 240f, rightHz = 254f),
        isBuiltIn = true
    )
)

@Serializable
data class AmbientParameters(
    val primary: Float = 0.6f,
    val secondary: Float = 0.5f
)

@Serializable
data class LocalAudioTrack(
    val uriString: String,
    val displayName: String,
    val durationMs: Long? = null,
    val dateAddedSec: Long? = null,
    val isAccessible: Boolean = true,
    val errorMessage: String? = null
)

@Serializable
data class SoundLayer(
    val id: String = UUID.randomUUID().toString(),
    val type: SoundType,
    val name: String = type.defaultName,
    val volume: Float = 0.65f,
    val isMuted: Boolean = false,
    val binaural: BinauralSettings = BinauralSettings(),
    val ambient: AmbientParameters = defaultAmbientParameters(type),
    val localTrack: LocalAudioTrack? = null,
    val pan: Float = 0f,
    val breathSync: Boolean = false
)

fun SoundLayer.localizedName(context: Context): String {
    if (type == SoundType.LOCAL_AUDIO) {
        val trackName = localTrack?.displayName
            ?.substringBeforeLast('.')
            ?.ifBlank { localTrack.displayName }
        return trackName ?: name.ifBlank { context.getString(type.titleRes) }
    }
    return context.getString(type.titleRes)
}

@Composable
fun SoundLayer.localizedName(): String {
    if (type == SoundType.LOCAL_AUDIO) {
        val trackName = localTrack?.displayName
            ?.substringBeforeLast('.')
            ?.ifBlank { localTrack.displayName }
        return trackName ?: name.ifBlank { stringResource(type.titleRes) }
    }
    return stringResource(type.titleRes)
}

fun defaultAmbientParameters(type: SoundType): AmbientParameters = when (type) {
    SoundType.WHITE_NOISE -> AmbientParameters(primary = 0.72f, secondary = 0.5f)
    SoundType.PINK_NOISE -> AmbientParameters(primary = 0.65f, secondary = 0.5f)
    SoundType.BROWN_NOISE -> AmbientParameters(primary = 0.55f, secondary = 0.5f)
    SoundType.BLUE_NOISE -> AmbientParameters(primary = 0.62f, secondary = 0.5f)
    SoundType.VIOLET_NOISE -> AmbientParameters(primary = 0.58f, secondary = 0.5f)
    SoundType.GRAY_NOISE -> AmbientParameters(primary = 0.60f, secondary = 0.5f)
    SoundType.GREEN_NOISE -> AmbientParameters(primary = 0.55f, secondary = 0.5f)
    SoundType.RAIN -> AmbientParameters(primary = 0.65f, secondary = 0.45f)
    SoundType.LIGHT_RAIN -> AmbientParameters(primary = 0.40f, secondary = 0.65f)
    SoundType.RAIN_ON_ROOF -> AmbientParameters(primary = 0.55f, secondary = 0.55f)
    SoundType.HEAVY_DOWNPOUR -> AmbientParameters(primary = 0.72f, secondary = 0.50f)
    SoundType.DISTANT_THUNDER -> AmbientParameters(primary = 0.45f, secondary = 0.55f)
    SoundType.OCEAN_WAVES -> AmbientParameters(primary = 0.45f, secondary = 0.50f)
    SoundType.FLOWING_STREAM -> AmbientParameters(primary = 0.55f, secondary = 0.55f)
    SoundType.WATERFALL -> AmbientParameters(primary = 0.60f, secondary = 0.52f)
    SoundType.WIND -> AmbientParameters(primary = 0.45f, secondary = 0.58f)
    SoundType.BLIZZARD_WIND -> AmbientParameters(primary = 0.58f, secondary = 0.45f)
    SoundType.RUSTLING_LEAVES -> AmbientParameters(primary = 0.52f, secondary = 0.58f)
    SoundType.NIGHT_AMBIENCE -> AmbientParameters(primary = 0.55f, secondary = 0.50f)
    SoundType.POND_FROGS -> AmbientParameters(primary = 0.55f, secondary = 0.50f)
    SoundType.SUMMER_CICADAS -> AmbientParameters(primary = 0.52f, secondary = 0.55f)
    SoundType.FIRE -> AmbientParameters(primary = 0.52f, secondary = 0.65f)
    SoundType.PELLET_STOVE -> AmbientParameters(primary = 0.58f, secondary = 0.55f)
    SoundType.FAN_HUM -> AmbientParameters(primary = 0.55f, secondary = 0.50f)
    SoundType.WASHING_MACHINE -> AmbientParameters(primary = 0.48f, secondary = 0.56f)
    SoundType.CLOCK_TICK -> AmbientParameters(primary = 0.45f, secondary = 0.62f)
    SoundType.HEARTBEAT -> AmbientParameters(primary = 0.42f, secondary = 0.60f)
    SoundType.TRAIN_CABIN -> AmbientParameters(primary = 0.50f, secondary = 0.60f)
    SoundType.AIRPLANE_CABIN -> AmbientParameters(primary = 0.58f, secondary = 0.48f)
    SoundType.CAR_IN_RAIN -> AmbientParameters(primary = 0.52f, secondary = 0.58f)
    SoundType.SPACESHIP_HUM -> AmbientParameters(primary = 0.56f, secondary = 0.45f)
    SoundType.SINGING_BOWL -> AmbientParameters(primary = 0.45f, secondary = 0.65f)
    SoundType.WIND_CHIMES -> AmbientParameters(primary = 0.48f, secondary = 0.60f)
    SoundType.WARM_DRONE_PAD -> AmbientParameters(primary = 0.50f, secondary = 0.58f)
    else -> AmbientParameters()
}

@Serializable
enum class PresetTag {
    GENERAL,
    SLEEP,
    STUDY,
    RELAX
}

@Serializable
data class MixPreset(
    val id: String,
    val name: String,
    val description: String,
    val isBuiltIn: Boolean,
    val layers: List<SoundLayer>,
    val createdAt: Long = System.currentTimeMillis(),
    val tag: PresetTag = PresetTag.GENERAL,
    val isPinned: Boolean = false
) {
    fun summaryText(): String {
        if (layers.isEmpty()) return "Empty mix"
        val names = layers.take(3).joinToString(" · ") { it.name }
        return if (layers.size > 3) "$names +${layers.size - 3} more" else names
    }
}

fun localizedPresetName(context: Context, presetId: String?, fallbackName: String): String {
    val resId = when (presetId) {
        "builtin_midnight_rain" -> R.string.preset_midnight_rain_name
        "builtin_ocean_dusk" -> R.string.preset_ocean_dusk_name
        "builtin_warm_hearth" -> R.string.preset_warm_hearth_name
        "builtin_calm_drift" -> R.string.preset_calm_drift_name
        "builtin_quiet_focus" -> R.string.preset_quiet_focus_name
        else -> null
    }
    return if (resId != null) context.getString(resId) else fallbackName
}

@Composable
fun MixPreset.localizedName(): String =
    localizedPresetName(LocalContext.current, id, name)

@Composable
fun MixPreset.localizedDescription(): String {
    val resId = when (id) {
        "builtin_midnight_rain" -> R.string.preset_midnight_rain_desc
        "builtin_ocean_dusk" -> R.string.preset_ocean_dusk_desc
        "builtin_warm_hearth" -> R.string.preset_warm_hearth_desc
        "builtin_calm_drift" -> R.string.preset_calm_drift_desc
        "builtin_quiet_focus" -> R.string.preset_quiet_focus_desc
        else -> null
    }
    return if (resId != null) stringResource(resId) else description
}

fun MixPreset.localizedSummaryText(context: Context): String {
    if (layers.isEmpty()) return context.getString(R.string.presets_empty_mix_summary)
    val names = layers.take(3).joinToString(" · ") { it.localizedName(context) }
    return if (layers.size > 3) {
        context.getString(R.string.presets_summary_more, names, layers.size - 3)
    } else {
        names
    }
}

@Composable
fun MixPreset.localizedSummaryText(): String =
    localizedSummaryText(LocalContext.current)

enum class SleepStage {
    STAGE_1,
    STAGE_2
}

enum class StageTransitionTarget {
    PRESET,
    BINAURAL_SHIFT
}

data class StagedSleepConfig(
    val stage1Minutes: Int = 20,
    val stage2Minutes: Int = 60, // 0 = continue playing Stage 2 until stopped
    val targetType: StageTransitionTarget = StageTransitionTarget.BINAURAL_SHIFT,
    val stage2PresetId: String? = null,
    val stage2BinauralLeftHz: Float = 160f,
    val stage2BinauralRightHz: Float = 162.5f
)

data class SleepTimerState(
    val isActive: Boolean = false,
    val totalDurationMs: Long = 0L,
    val remainingMs: Long = 0L,
    val isFadingOut: Boolean = false,
    val isStaged: Boolean = false,
    val currentStage: SleepStage = SleepStage.STAGE_1,
    val stageRemainingMs: Long = 0L,
    val stageTotalMs: Long = 0L,
    val stage2Label: String? = null
)

enum class TimerMode {
    SLEEP,
    FOCUS
}

enum class FocusPhase {
    FOCUS,
    BREAK
}

data class FocusConfig(
    val focusMinutes: Int = 25,
    val breakMinutes: Int = 5,
    val totalCycles: Int = 4, // 0 = continuous
    val playTransitionChime: Boolean = true,
    val pauseOnBreak: Boolean = true,
    val focusPresetId: String? = null,
    val breakPresetId: String? = null
)

data class FocusTimerState(
    val isActive: Boolean = false,
    val phase: FocusPhase = FocusPhase.FOCUS,
    val focusMinutes: Int = 25,
    val breakMinutes: Int = 5,
    val currentCycle: Int = 1,
    val totalCycles: Int = 4,
    val totalPhaseMs: Long = 0L,
    val remainingMs: Long = 0L,
    val playTransitionChime: Boolean = true,
    val pauseOnBreak: Boolean = true,
    val focusPresetId: String? = null,
    val breakPresetId: String? = null
)

enum class LocalAudioSortOrder {
    NAME_ASC,
    NAME_DESC,
    RECENT_FIRST,
    OLDEST_FIRST
}

enum class SessionInsightType {
    SLEEP,
    FOCUS
}

data class SessionInsightItem(
    val id: String,
    val type: SessionInsightType,
    val startedAtEpochMs: Long,
    val durationMinutes: Int,
    val mixLabel: String,
    val completedFully: Boolean
)

data class DailyInsightPoint(
    val dayEpochDay: Long,
    val sleepMinutes: Int,
    val focusMinutes: Int
)

data class MixUsageSummary(
    val mixLabel: String,
    val totalMinutes: Int,
    val sessionCount: Int
)

data class SleepFocusInsightsSummary(
    val weeklyTotalMinutes: Int = 0,
    val weeklySleepMinutes: Int = 0,
    val weeklyFocusMinutes: Int = 0,
    val totalSessionsCount: Int = 0,
    val currentStreakDays: Int = 0,
    val dailyPoints: List<DailyInsightPoint> = emptyList(),
    val topMixes: List<MixUsageSummary> = emptyList(),
    val recentSessions: List<SessionInsightItem> = emptyList()
)
