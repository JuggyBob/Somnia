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
    PULSED_PINK_NOISE(
        category = SoundCategory.NOISE,
        defaultName = "Pulsed Pink Noise",
        shortDescription = "Slow-wave modulated pink noise inspired by deep-sleep acoustic studies",
        titleRes = R.string.sound_pulsed_pink_noise_name,
        descriptionRes = R.string.sound_pulsed_pink_noise_desc
    ),
    DEEP_BROWN_RUMBLE(
        category = SoundCategory.NOISE,
        defaultName = "Deep Brown Rumble",
        shortDescription = "Ultra-deep sub-bass blanket that softens heavy traffic and low thuds",
        titleRes = R.string.sound_deep_brown_rumble_name,
        descriptionRes = R.string.sound_deep_brown_rumble_desc
    ),
    SOFT_VELVET_NOISE(
        category = SoundCategory.NOISE,
        defaultName = "Velvet Noise",
        shortDescription = "Silky low-fatigue ambient noise texture gentle on sensitive ears",
        titleRes = R.string.sound_soft_velvet_noise_name,
        descriptionRes = R.string.sound_soft_velvet_noise_desc
    ),
    WARM_AMBER_NOISE(
        category = SoundCategory.NOISE,
        defaultName = "Amber Noise",
        shortDescription = "Cozy mid-warm blend nestled softly between pink and brown noise",
        titleRes = R.string.sound_warm_amber_noise_name,
        descriptionRes = R.string.sound_warm_amber_noise_desc
    ),
    SLEEP_FAN_NOISE(
        category = SoundCategory.NOISE,
        defaultName = "Filtered Sleep Noise",
        shortDescription = "Rounded broadband masking curve with zero harsh treble hiss",
        titleRes = R.string.sound_sleep_fan_noise_name,
        descriptionRes = R.string.sound_sleep_fan_noise_desc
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
    RAIN_ON_TENT(
        category = SoundCategory.NATURE,
        defaultName = "Rain on Tent",
        shortDescription = "Hollow nylon patter over a taut canvas shelter",
        titleRes = R.string.sound_rain_on_tent_name,
        descriptionRes = R.string.sound_rain_on_tent_desc
    ),
    FOREST_MORNING(
        category = SoundCategory.NATURE,
        defaultName = "Forest Morning",
        shortDescription = "Soft woodland breeze with sparse gentle songbird whistles",
        titleRes = R.string.sound_forest_morning_name,
        descriptionRes = R.string.sound_forest_morning_desc
    ),
    MOUNTAIN_BREEZE(
        category = SoundCategory.NATURE,
        defaultName = "Mountain Breeze",
        shortDescription = "Wide high-altitude air sweeping across open pine ridges",
        titleRes = R.string.sound_mountain_breeze_name,
        descriptionRes = R.string.sound_mountain_breeze_desc
    ),
    UNDERWATER(
        category = SoundCategory.NATURE,
        defaultName = "Underwater Drift",
        shortDescription = "Deep muffled hydrophone wash with rising bubble pops",
        titleRes = R.string.sound_underwater_name,
        descriptionRes = R.string.sound_underwater_desc
    ),
    CAVE_DRIPPING(
        category = SoundCategory.NATURE,
        defaultName = "Cave Dripping",
        shortDescription = "Quiet cavernous air resonance with echoed water drops",
        titleRes = R.string.sound_cave_dripping_name,
        descriptionRes = R.string.sound_cave_dripping_desc
    ),
    CAMPFIRE_NIGHT(
        category = SoundCategory.NATURE,
        defaultName = "Campfire Night",
        shortDescription = "Crackling open-air fire blended with night breeze and crickets",
        titleRes = R.string.sound_campfire_night_name,
        descriptionRes = R.string.sound_campfire_night_desc
    ),
    THUNDERSTORM(
        category = SoundCategory.NATURE,
        defaultName = "Rolling Storm",
        shortDescription = "Steady rainfall with frequent wide stereo thunder rolls",
        titleRes = R.string.sound_thunderstorm_name,
        descriptionRes = R.string.sound_thunderstorm_desc
    ),
    RAIN_ON_LEAVES(
        category = SoundCategory.NATURE,
        defaultName = "Rain on Leaves",
        shortDescription = "Soft forest drizzle pattering gently across damp woodland foliage",
        titleRes = R.string.sound_rain_on_leaves_name,
        descriptionRes = R.string.sound_rain_on_leaves_desc
    ),
    RAIN_ON_WINDOW(
        category = SoundCategory.NATURE,
        defaultName = "Rain on Window",
        shortDescription = "Cozy indoor rain tapping softly against bedroom window glass",
        titleRes = R.string.sound_rain_on_window_name,
        descriptionRes = R.string.sound_rain_on_window_desc
    ),
    MISTY_WATERFALL(
        category = SoundCategory.NATURE,
        defaultName = "Misty Waterfall",
        shortDescription = "Distant valley cascade veiled in cool, soft mist without harsh hiss",
        titleRes = R.string.sound_misty_waterfall_name,
        descriptionRes = R.string.sound_misty_waterfall_desc
    ),
    GLACIER_STREAM(
        category = SoundCategory.NATURE,
        defaultName = "Glacier Stream",
        shortDescription = "Cool alpine meltwater gliding smoothly over rounded river stones",
        titleRes = R.string.sound_glacier_stream_name,
        descriptionRes = R.string.sound_glacier_stream_desc
    ),
    GENTLE_SURF(
        category = SoundCategory.NATURE,
        defaultName = "Gentle Surf",
        shortDescription = "Ultra-slow low-tide waves paced near calm resting breath cycles",
        titleRes = R.string.sound_gentle_surf_name,
        descriptionRes = R.string.sound_gentle_surf_desc
    ),
    NIGHT_FOREST(
        category = SoundCategory.NATURE,
        defaultName = "Night Forest",
        shortDescription = "Hushed nocturnal pine air with rare distant owl calls",
        titleRes = R.string.sound_night_forest_name,
        descriptionRes = R.string.sound_night_forest_desc
    ),
    DESERT_WIND(
        category = SoundCategory.NATURE,
        defaultName = "Desert Wind",
        shortDescription = "Smooth warm dusk breeze sweeping quietly across open dunes",
        titleRes = R.string.sound_desert_wind_name,
        descriptionRes = R.string.sound_desert_wind_desc
    ),
    CEDAR_GROVE(
        category = SoundCategory.NATURE,
        defaultName = "Cedar Grove",
        shortDescription = "Resonant evening air moving gently through tall evergreen pines",
        titleRes = R.string.sound_cedar_grove_name,
        descriptionRes = R.string.sound_cedar_grove_desc
    ),
    EVENING_MEADOW(
        category = SoundCategory.NATURE,
        defaultName = "Evening Meadow",
        shortDescription = "Warm grass breeze blended with sparse soft field crickets",
        titleRes = R.string.sound_evening_meadow_name,
        descriptionRes = R.string.sound_evening_meadow_desc
    ),
    SNOWFALL_NIGHT(
        category = SoundCategory.NATURE,
        defaultName = "Snowfall Night",
        shortDescription = "Deep winter hush with softly muffled drifting night air",
        titleRes = R.string.sound_snowfall_night_name,
        descriptionRes = R.string.sound_snowfall_night_desc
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
    CAT_PURRING(
        category = SoundCategory.COZY_AND_TRAVEL,
        defaultName = "Cat Purring",
        shortDescription = "Warm rhythmic inhale and exhale purr vibration",
        titleRes = R.string.sound_cat_purring_name,
        descriptionRes = R.string.sound_cat_purring_desc
    ),
    VINYL_CRACKLE(
        category = SoundCategory.COZY_AND_TRAVEL,
        defaultName = "Vinyl Crackle",
        shortDescription = "Warm analog surface hiss with sparse dusty pops",
        titleRes = R.string.sound_vinyl_crackle_name,
        descriptionRes = R.string.sound_vinyl_crackle_desc
    ),
    COFFEE_SHOP(
        category = SoundCategory.COZY_AND_TRAVEL,
        defaultName = "Cozy Cafe",
        shortDescription = "Soft low cafe murmur with rare distant ceramic clinks",
        titleRes = R.string.sound_coffee_shop_name,
        descriptionRes = R.string.sound_coffee_shop_desc
    ),
    SAILING_BOAT(
        category = SoundCategory.COZY_AND_TRAVEL,
        defaultName = "Sailboat Hull",
        shortDescription = "Gentle water lapping beside a softly creaking wooden hull",
        titleRes = R.string.sound_sailing_boat_name,
        descriptionRes = R.string.sound_sailing_boat_desc
    ),
    STEAM_RADIATOR(
        category = SoundCategory.COZY_AND_TRAVEL,
        defaultName = "Steam Radiator",
        shortDescription = "Warm gentle steam hiss with occasional cozy metal ticks",
        titleRes = R.string.sound_steam_radiator_name,
        descriptionRes = R.string.sound_steam_radiator_desc
    ),
    SUBWAY_HUM(
        category = SoundCategory.COZY_AND_TRAVEL,
        defaultName = "Night Subway",
        shortDescription = "Deep cushioned tunnel rumble with smooth track pulse",
        titleRes = R.string.sound_subway_hum_name,
        descriptionRes = R.string.sound_subway_hum_desc
    ),
    WOMB_AMBIENCE(
        category = SoundCategory.COZY_AND_TRAVEL,
        defaultName = "Womb Sanctuary",
        shortDescription = "Warm muffled intrauterine whoosh paired with a soft resting pulse",
        titleRes = R.string.sound_womb_ambience_name,
        descriptionRes = R.string.sound_womb_ambience_desc
    ),
    BOX_FAN(
        category = SoundCategory.COZY_AND_TRAVEL,
        defaultName = "Box Fan",
        shortDescription = "Classic smooth bedroom fan rush with warm cabinet resonance",
        titleRes = R.string.sound_box_fan_name,
        descriptionRes = R.string.sound_box_fan_desc
    ),
    AIR_PURIFIER(
        category = SoundCategory.COZY_AND_TRAVEL,
        defaultName = "Air Purifier",
        shortDescription = "Clean, steady HEPA whisper tailored for quiet overnight masking",
        titleRes = R.string.sound_air_purifier_name,
        descriptionRes = R.string.sound_air_purifier_desc
    ),
    SOFT_HUMIDIFIER(
        category = SoundCategory.COZY_AND_TRAVEL,
        defaultName = "Soft Humidifier",
        shortDescription = "Fine cool-mist vapor shimmer over a gentle low motor hum",
        titleRes = R.string.sound_soft_humidifier_name,
        descriptionRes = R.string.sound_soft_humidifier_desc
    ),
    LIBRARY_QUIET(
        category = SoundCategory.COZY_AND_TRAVEL,
        defaultName = "Quiet Library",
        shortDescription = "Warm still room tone with rare, distant soft page turns",
        titleRes = R.string.sound_library_quiet_name,
        descriptionRes = R.string.sound_library_quiet_desc
    ),
    SLEEPER_TRAIN(
        category = SoundCategory.COZY_AND_TRAVEL,
        defaultName = "Sleeper Train",
        shortDescription = "Deep cushioned night-car hum with unhurried muffled track sway",
        titleRes = R.string.sound_sleeper_train_name,
        descriptionRes = R.string.sound_sleeper_train_desc
    ),
    DISTANT_HARBOR(
        category = SoundCategory.COZY_AND_TRAVEL,
        defaultName = "Distant Harbor",
        shortDescription = "Calm bay water lapping timber with rare far-off mellow foghorn",
        titleRes = R.string.sound_distant_harbor_name,
        descriptionRes = R.string.sound_distant_harbor_desc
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
    GLASS_HARP(
        category = SoundCategory.MEDITATIVE,
        defaultName = "Glass Harp",
        shortDescription = "Ethereal bowed-glass fifth and octave harmonics",
        titleRes = R.string.sound_glass_harp_name,
        descriptionRes = R.string.sound_glass_harp_desc
    ),
    SOFT_FLUTE_DRONE(
        category = SoundCategory.MEDITATIVE,
        defaultName = "Soft Flute Drone",
        shortDescription = "Breathy wooden flute air over a warm sustained fifth",
        titleRes = R.string.sound_soft_flute_drone_name,
        descriptionRes = R.string.sound_soft_flute_drone_desc
    ),
    TEMPLE_BELLS(
        category = SoundCategory.MEDITATIVE,
        defaultName = "Temple Bells",
        shortDescription = "Deep sparse bronze bell strikes with long shimmering decay",
        titleRes = R.string.sound_temple_bells_name,
        descriptionRes = R.string.sound_temple_bells_desc
    ),
    DELTA_ISOCHRONIC(
        category = SoundCategory.MEDITATIVE,
        defaultName = "Delta Isochronic",
        shortDescription = "Soft cosine-pulsed 1–4 Hz delta tone effective even on speakers",
        titleRes = R.string.sound_delta_isochronic_name,
        descriptionRes = R.string.sound_delta_isochronic_desc
    ),
    THETA_ISOCHRONIC(
        category = SoundCategory.MEDITATIVE,
        defaultName = "Theta Isochronic",
        shortDescription = "Gentle 4–8 Hz rhythmic pulses to calm pre-sleep racing thoughts",
        titleRes = R.string.sound_theta_isochronic_name,
        descriptionRes = R.string.sound_theta_isochronic_desc
    ),
    SCHUMANN_RESONANCE(
        category = SoundCategory.MEDITATIVE,
        defaultName = "Earth Resonance",
        shortDescription = "Grounded warm drone softly pulsing around 7.83 Hz",
        titleRes = R.string.sound_schumann_resonance_name,
        descriptionRes = R.string.sound_schumann_resonance_desc
    ),
    BREATH_WAVE_PACER(
        category = SoundCategory.MEDITATIVE,
        defaultName = "Breath Wave Pacer",
        shortDescription = "Warm harmonic swell guiding slow coherent breathing into sleep",
        titleRes = R.string.sound_breath_wave_pacer_name,
        descriptionRes = R.string.sound_breath_wave_pacer_desc
    ),
    CELLO_DRONE(
        category = SoundCategory.MEDITATIVE,
        defaultName = "Warm Cello Drone",
        shortDescription = "Deep velvety bowed fifths with slow organic breath movement",
        titleRes = R.string.sound_cello_drone_name,
        descriptionRes = R.string.sound_cello_drone_desc
    ),
    TANPURA_DRONE(
        category = SoundCategory.MEDITATIVE,
        defaultName = "Tanpura Drone",
        shortDescription = "Hypnotic shimmering fifth and octave overtones for deep stillness",
        titleRes = R.string.sound_tanpura_drone_name,
        descriptionRes = R.string.sound_tanpura_drone_desc
    ),
    LOW_OM_HUM(
        category = SoundCategory.MEDITATIVE,
        defaultName = "Low Om Hum",
        shortDescription = "Warm resonant vocal-formant hum tuned near 136.1 Hz",
        titleRes = R.string.sound_low_om_hum_name,
        descriptionRes = R.string.sound_low_om_hum_desc
    ),
    SOLFEGGIO_DRIFT(
        category = SoundCategory.MEDITATIVE,
        defaultName = "Harmonic 528 Drift",
        shortDescription = "Pure soft rounded harmonic bloom drifting smoothly between 432 and 528 Hz",
        titleRes = R.string.sound_solfeggio_drift_name,
        descriptionRes = R.string.sound_solfeggio_drift_desc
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
    SoundType.RAIN_ON_TENT -> AmbientParameters(primary = 0.56f, secondary = 0.52f)
    SoundType.FOREST_MORNING -> AmbientParameters(primary = 0.48f, secondary = 0.55f)
    SoundType.MOUNTAIN_BREEZE -> AmbientParameters(primary = 0.52f, secondary = 0.48f)
    SoundType.UNDERWATER -> AmbientParameters(primary = 0.55f, secondary = 0.48f)
    SoundType.CAVE_DRIPPING -> AmbientParameters(primary = 0.52f, secondary = 0.62f)
    SoundType.CAMPFIRE_NIGHT -> AmbientParameters(primary = 0.56f, secondary = 0.50f)
    SoundType.THUNDERSTORM -> AmbientParameters(primary = 0.62f, secondary = 0.72f)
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
    SoundType.CAT_PURRING -> AmbientParameters(primary = 0.50f, secondary = 0.62f)
    SoundType.VINYL_CRACKLE -> AmbientParameters(primary = 0.54f, secondary = 0.46f)
    SoundType.COFFEE_SHOP -> AmbientParameters(primary = 0.52f, secondary = 0.45f)
    SoundType.SAILING_BOAT -> AmbientParameters(primary = 0.50f, secondary = 0.42f)
    SoundType.STEAM_RADIATOR -> AmbientParameters(primary = 0.52f, secondary = 0.50f)
    SoundType.SUBWAY_HUM -> AmbientParameters(primary = 0.56f, secondary = 0.48f)
    SoundType.SINGING_BOWL -> AmbientParameters(primary = 0.45f, secondary = 0.65f)
    SoundType.WIND_CHIMES -> AmbientParameters(primary = 0.48f, secondary = 0.60f)
    SoundType.WARM_DRONE_PAD -> AmbientParameters(primary = 0.50f, secondary = 0.58f)
    SoundType.GLASS_HARP -> AmbientParameters(primary = 0.48f, secondary = 0.60f)
    SoundType.SOFT_FLUTE_DRONE -> AmbientParameters(primary = 0.52f, secondary = 0.54f)
    SoundType.TEMPLE_BELLS -> AmbientParameters(primary = 0.42f, secondary = 0.68f)
    SoundType.PULSED_PINK_NOISE -> AmbientParameters(primary = 0.45f, secondary = 0.55f)
    SoundType.DEEP_BROWN_RUMBLE -> AmbientParameters(primary = 0.42f, secondary = 0.60f)
    SoundType.SOFT_VELVET_NOISE -> AmbientParameters(primary = 0.48f, secondary = 0.50f)
    SoundType.WARM_AMBER_NOISE -> AmbientParameters(primary = 0.52f, secondary = 0.45f)
    SoundType.SLEEP_FAN_NOISE -> AmbientParameters(primary = 0.50f, secondary = 0.48f)
    SoundType.RAIN_ON_LEAVES -> AmbientParameters(primary = 0.54f, secondary = 0.58f)
    SoundType.RAIN_ON_WINDOW -> AmbientParameters(primary = 0.56f, secondary = 0.52f)
    SoundType.MISTY_WATERFALL -> AmbientParameters(primary = 0.50f, secondary = 0.42f)
    SoundType.GLACIER_STREAM -> AmbientParameters(primary = 0.54f, secondary = 0.55f)
    SoundType.GENTLE_SURF -> AmbientParameters(primary = 0.40f, secondary = 0.45f)
    SoundType.NIGHT_FOREST -> AmbientParameters(primary = 0.46f, secondary = 0.52f)
    SoundType.DESERT_WIND -> AmbientParameters(primary = 0.44f, secondary = 0.55f)
    SoundType.CEDAR_GROVE -> AmbientParameters(primary = 0.48f, secondary = 0.52f)
    SoundType.EVENING_MEADOW -> AmbientParameters(primary = 0.46f, secondary = 0.50f)
    SoundType.SNOWFALL_NIGHT -> AmbientParameters(primary = 0.42f, secondary = 0.58f)
    SoundType.WOMB_AMBIENCE -> AmbientParameters(primary = 0.42f, secondary = 0.55f)
    SoundType.BOX_FAN -> AmbientParameters(primary = 0.52f, secondary = 0.50f)
    SoundType.AIR_PURIFIER -> AmbientParameters(primary = 0.46f, secondary = 0.48f)
    SoundType.SOFT_HUMIDIFIER -> AmbientParameters(primary = 0.48f, secondary = 0.45f)
    SoundType.LIBRARY_QUIET -> AmbientParameters(primary = 0.45f, secondary = 0.50f)
    SoundType.SLEEPER_TRAIN -> AmbientParameters(primary = 0.48f, secondary = 0.62f)
    SoundType.DISTANT_HARBOR -> AmbientParameters(primary = 0.50f, secondary = 0.45f)
    SoundType.DELTA_ISOCHRONIC -> AmbientParameters(primary = 0.45f, secondary = 0.52f)
    SoundType.THETA_ISOCHRONIC -> AmbientParameters(primary = 0.48f, secondary = 0.50f)
    SoundType.SCHUMANN_RESONANCE -> AmbientParameters(primary = 0.50f, secondary = 0.48f)
    SoundType.BREATH_WAVE_PACER -> AmbientParameters(primary = 0.45f, secondary = 0.55f)
    SoundType.CELLO_DRONE -> AmbientParameters(primary = 0.52f, secondary = 0.50f)
    SoundType.TANPURA_DRONE -> AmbientParameters(primary = 0.48f, secondary = 0.55f)
    SoundType.LOW_OM_HUM -> AmbientParameters(primary = 0.46f, secondary = 0.52f)
    SoundType.SOLFEGGIO_DRIFT -> AmbientParameters(primary = 0.50f, secondary = 0.55f)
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
